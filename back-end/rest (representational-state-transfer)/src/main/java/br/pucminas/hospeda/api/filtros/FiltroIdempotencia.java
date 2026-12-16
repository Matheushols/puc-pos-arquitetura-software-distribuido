package br.pucminas.hospeda.api.filtros;

import br.pucminas.hospeda.api.erros.Problemas;
import br.pucminas.hospeda.api.erros.TipoDeProblema;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.persistencia.ChaveIdempotenciaRepository;
import br.pucminas.hospeda.persistencia.ChaveIdempotenciaRepository.Estado;
import br.pucminas.hospeda.persistencia.ChaveIdempotenciaRepository.Registro;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Section 9.4: {@code Idempotency-Key} on the creation of bookings and cancellations.
 * <ul>
 *   <li>New key: the request runs, and the booking and the stored response are committed in one transaction.</li>
 *   <li>Same key, same body: nothing runs again; the stored response comes back with
 *       {@code Idempotent-Replayed: true}.</li>
 *   <li>Same key, other body: 422. Same key still running: 409 with {@code Retry-After: 1}.</li>
 * </ul>
 * The key is taken in a short transaction of its own, so a concurrent retry sees it and gets the 409 at once
 * instead of waiting on a lock. Only 2xx responses are kept; after an error the key is freed for a new attempt.
 */
@Component
@Order(3)
class FiltroIdempotencia extends OncePerRequestFilter {

    static final String CABECALHO = "Idempotency-Key";
    static final String REPETIDA = "Idempotent-Replayed";

    private static final Pattern ROTAS = Pattern.compile("^/v1/reservas/?$|^/v1/reservas/[^/]+/cancelamento/?$");
    private static final List<String> CABECALHOS_GUARDADOS =
            List.of(HttpHeaders.LOCATION, HttpHeaders.ETAG, HttpHeaders.CONTENT_TYPE);
    private static final ObjectMapper JSON_ORDENADO = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();

    private final ChaveIdempotenciaRepository chaves;
    private final TransactionTemplate transacao;
    private final Problemas problemas;
    private final ObjectMapper json;
    private final Clock relogio;
    private final PropriedadesHospeda.Idempotencia config;

    FiltroIdempotencia(ChaveIdempotenciaRepository chaves, TransactionTemplate transacao, Problemas problemas,
                       ObjectMapper json, Clock relogio, PropriedadesHospeda propriedades) {
        this.chaves = chaves;
        this.transacao = transacao;
        this.problemas = problemas;
        this.json = json;
        this.relogio = relogio;
        this.config = propriedades.idempotencia();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !"POST".equals(req.getMethod()) || !ROTAS.matcher(req.getRequestURI()).matches();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        Parceiro parceiro = (Parceiro) req.getAttribute(FiltroEscopoParceiro.ATRIBUTO);
        Optional<UUID> chave = lerChave(req);
        if (parceiro == null || chave.isEmpty()) {
            problemas.escrever(resp, problemas.criar(TipoDeProblema.REQUISICAO_INVALIDA,
                    "O cabeçalho Idempotency-Key, com um UUID gerado por você, é obrigatório na criação de "
                            + "reservas e de cancelamentos. Use o mesmo UUID em todas as tentativas.", req));
            return;
        }
        byte[] corpo = req.getInputStream().readAllBytes();
        String hash = hash(req, corpo);
        Instant agora = relogio.instant().truncatedTo(ChronoUnit.MICROS);

        for (int tentativa = 0; tentativa < 3; tentativa++) {
            if (chaves.reservar(parceiro.id(), chave.get(), hash, agora, agora.plus(config.validade()))) {
                processar(new RequisicaoComCorpoLido(req, corpo), resp, cadeia, parceiro.id(), chave.get(), agora);
                return;
            }
            Optional<Registro> registro = chaves.buscar(parceiro.id(), chave.get());
            if (registro.isEmpty()) {
                continue;
            }
            if (vencida(registro.get(), agora)) {
                chaves.liberar(parceiro.id(), chave.get(), registro.get().iniciadaEm());
                continue;
            }
            responderComRegistro(registro.get(), hash, req, resp);
            return;
        }
        resp.setHeader(HttpHeaders.RETRY_AFTER, "1");
        problemas.escrever(resp, problemas.criar(TipoDeProblema.REQUISICAO_EM_ANDAMENTO,
                "Outra requisição com esta chave está em processamento.", req));
    }

    private void processar(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia, String parceiroId,
                           UUID chave, Instant iniciadaEm) throws IOException {
        ContentCachingResponseWrapper resposta = new ContentCachingResponseWrapper(resp);
        boolean concluida = false;
        try {
            concluida = Boolean.TRUE.equals(transacao.execute(status -> {
                executar(cadeia, req, resposta);
                if (resposta.getStatus() / 100 != 2) {
                    status.setRollbackOnly();
                    return false;
                }
                chaves.concluir(parceiroId, chave, resposta.getStatus(), cabecalhos(resposta),
                        new String(resposta.getContentAsByteArray(), StandardCharsets.UTF_8));
                return true;
            }));
        } finally {
            if (!concluida) {
                chaves.liberar(parceiroId, chave, iniciadaEm);
            }
        }
        resposta.copyBodyToResponse();
    }

    private void responderComRegistro(Registro registro, String hash, HttpServletRequest req,
                                      HttpServletResponse resp) throws IOException {
        if (!registro.hashRequisicao().equals(hash)) {
            problemas.escrever(resp, problemas.criar(TipoDeProblema.CHAVE_REUTILIZADA,
                    "Esta Idempotency-Key já foi usada numa requisição diferente. Gere uma chave nova para "
                            + "uma operação nova.", req));
            return;
        }
        if (registro.estado() == Estado.EM_PROCESSAMENTO) {
            resp.setHeader(HttpHeaders.RETRY_AFTER, "1");
            problemas.escrever(resp, problemas.criar(TipoDeProblema.REQUISICAO_EM_ANDAMENTO,
                    "A primeira requisição com esta chave ainda está em processamento.", req));
            return;
        }
        resp.setStatus(registro.statusResposta());
        lerCabecalhos(registro.cabecalhosResposta()).forEach(resp::setHeader);
        resp.setHeader(REPETIDA, "true");
        byte[] corpo = registro.corpoResposta().getBytes(StandardCharsets.UTF_8);
        resp.setContentLength(corpo.length);
        resp.getOutputStream().write(corpo);
    }

    private boolean vencida(Registro registro, Instant agora) {
        boolean expirou = !agora.isBefore(registro.expiraEm());
        boolean abandonada = registro.estado() == Estado.EM_PROCESSAMENTO
                && !agora.isBefore(registro.iniciadaEm().plus(config.abandono()));
        return expirou || abandonada;
    }

    private static void executar(FilterChain cadeia, HttpServletRequest req, HttpServletResponse resp) {
        try {
            cadeia.doFilter(req, resp);
        } catch (IOException | ServletException e) {
            throw new IllegalStateException(e);
        }
    }

    private String cabecalhos(HttpServletResponse resp) {
        Map<String, String> guardados = new LinkedHashMap<>();
        for (String nome : CABECALHOS_GUARDADOS) {
            String valor = HttpHeaders.CONTENT_TYPE.equals(nome) ? resp.getContentType() : resp.getHeader(nome);
            if (valor != null) {
                guardados.put(nome, valor);
            }
        }
        try {
            return json.writeValueAsString(guardados);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, String> lerCabecalhos(String guardados) throws IOException {
        return guardados == null ? Map.of() : json.readValue(guardados, new TypeReference<>() {
        });
    }

    private static Optional<UUID> lerChave(HttpServletRequest req) {
        String valor = req.getHeader(CABECALHO);
        try {
            return valor == null ? Optional.empty() : Optional.of(UUID.fromString(valor.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** SHA-256 of the route and the normalized JSON: key order and spacing do not make a body "different". */
    private static String hash(HttpServletRequest req, byte[] corpo) {
        byte[] normalizado;
        try {
            normalizado = corpo.length == 0 ? corpo
                    : JSON_ORDENADO.writeValueAsBytes(JSON_ORDENADO.readValue(corpo, Object.class));
        } catch (IOException e) {
            normalizado = corpo;
        }
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update((req.getMethod() + " " + req.getRequestURI() + "\n").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(sha.digest(normalizado));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
