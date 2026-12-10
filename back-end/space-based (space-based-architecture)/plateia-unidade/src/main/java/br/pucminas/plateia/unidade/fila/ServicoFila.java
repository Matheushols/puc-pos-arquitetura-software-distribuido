package br.pucminas.plateia.unidade.fila;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.EstadoFila;
import br.pucminas.plateia.modelo.PosicaoFila;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.grade.AtualizarPosicaoProcessor;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.grade.ReivindicarAdmissaoProcessor;
import br.pucminas.plateia.unidade.privacidade.Cpf;
import br.pucminas.plateia.unidade.privacidade.HasherCpf;
import br.pucminas.plateia.unidade.privacidade.Identificadores;
import com.hazelcast.query.Predicate;
import com.hazelcast.query.Predicates;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The virtual waiting room (RN01 to RN05). It lives only in the grid: it vanishes when the sale ends. */
public class ServicoFila {

    public static final double INGRESSOS_POR_COMPRA = 2.5;
    private static final String RITMO = "ritmo-admissao";
    private static final int LOTE = 1_000;
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH'h'mm").withZone(FUSO);
    private static final DateTimeFormatter HORA_EXATA = DateTimeFormatter.ofPattern("HH'h'mm'm'ss's'").withZone(FUSO);

    private final Grade grade;
    private final HasherCpf hasher;
    private final TokenAdmissao tokens;
    private final Clock relogio;
    private final Duration janela;
    private final int ritmoPadrao;
    private final SecureRandom sorteio = new SecureRandom();
    private final CacheCurto<Long> admitidos;
    private final CacheCurto<Estoque> estoques;
    private final CacheCurto<Integer> ritmos;

    /** Tickets still in play for the whole show. */
    record Estoque(int disponiveis, int reservados) {
        boolean esgotado() {
            return disponiveis + reservados == 0;
        }
    }

    public ServicoFila(Grade grade, HasherCpf hasher, TokenAdmissao tokens, Clock relogio, Duration janela,
                       int ritmoPorMinuto) {
        this.grade = grade;
        this.hasher = hasher;
        this.tokens = tokens;
        this.relogio = relogio;
        this.janela = janela;
        this.ritmoPadrao = ritmoPorMinuto;
        this.admitidos = new CacheCurto<>(Duration.ofMillis(500), relogio);
        this.estoques = new CacheCurto<>(Duration.ofSeconds(1), relogio);
        this.ritmos = new CacheCurto<>(Duration.ofSeconds(2), relogio);
    }

    // ---------------------------------------------------------------- entering and asking (RF02)

    /** RN05: one position per CPF and one per device. Asking again returns the same position. */
    public RespostaFila entrar(String showId, String cpf, String dispositivo) {
        grade.show(showId).orElseThrow(() -> Erros.naoEncontrado("Show " + showId + " não encontrado."));
        String hashCpf = hasher.hash(Cpf.normalizar(cpf));
        String novoToken = Identificadores.novo("F-", 20);

        String existente = grade.filaIndice().putIfAbsent(chaveCpf(showId, hashCpf), novoToken);
        if (existente != null) {
            return consultar(existente);
        }
        if (dispositivo != null && !dispositivo.isBlank()) {
            String doDispositivo = grade.filaIndice().putIfAbsent(chaveDispositivo(showId, dispositivo), novoToken);
            if (doDispositivo != null) {
                grade.filaIndice().remove(chaveCpf(showId, hashCpf), novoToken);
                return consultar(doDispositivo);
            }
        }
        grade.fila().set(novoToken, novaPosicao(novoToken, showId, hashCpf, dispositivo));
        return consultar(novoToken);
    }

    private PosicaoFila novaPosicao(String token, String showId, String hashCpf, String dispositivo) {
        Instant agora = relogio.instant();
        if (!sorteioFeito(showId)) {
            return new PosicaoFila(token, showId, hashCpf, dispositivo, 0, EstadoFila.ANTESSALA, agora, null);
        }
        long posicao = grade.sequenciaFila(showId).incrementAndGet();
        return new PosicaoFila(token, showId, hashCpf, dispositivo, posicao, EstadoFila.AGUARDANDO, agora, null);
    }

    public RespostaFila consultar(String tokenFila) {
        PosicaoFila posicao = buscar(tokenFila);
        Instant agora = relogio.instant();
        long admitidosAte = admitidos.obter(posicao.showId(), id -> grade.admitidosAte(id).get());
        if (mudaDeEstado(posicao, admitidosAte, agora)) {
            posicao = grade.fila().executeOnKey(tokenFila,
                    new AtualizarPosicaoProcessor(admitidosAte, agora, janela));
        }
        return responder(posicao, admitidosAte, estoque(posicao.showId()));
    }

    private static boolean mudaDeEstado(PosicaoFila posicao, long admitidosAte, Instant agora) {
        return (posicao.estado() == EstadoFila.AGUARDANDO && posicao.posicao() <= admitidosAte)
                || (posicao.estado() == EstadoFila.ADMITIDO && !agora.isBefore(posicao.admitidoAte()));
    }

    private PosicaoFila buscar(String tokenFila) {
        // The index can point to a position written a few milliseconds later by a concurrent request.
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            PosicaoFila posicao = grade.fila().get(tokenFila);
            if (posicao != null) {
                return posicao;
            }
            dormir(20);
        }
        throw Erros.naoEncontrado("Posição na fila não encontrada.");
    }

    private RespostaFila responder(PosicaoFila posicao, long admitidosAte, Estoque estoque) {
        EstadoFila estado = posicao.estado();
        boolean esperando = estado == EstadoFila.ANTESSALA || estado == EstadoFila.AGUARDANDO;
        if (esperando && estoque.esgotado()) {
            return new RespostaFila(posicao.tokenFila(), EstadoFila.ENCERRADO, null, null, null, 0,
                    RespostaFila.Aviso.ESGOTADO, "Os ingressos esgotaram. A fila foi encerrada.", null, null);
        }
        return switch (estado) {
            case ANTESSALA -> new RespostaFila(posicao.tokenFila(), estado, null, null, null,
                    estoque.disponiveis(), null, "A venda abre às %s. Na abertura, todos da antessala recebem uma posição sorteada."
                    .formatted(HORA.format(abertura(posicao.showId()))), null, null);
            case AGUARDANDO -> aguardando(posicao, admitidosAte, estoque);
            case ADMITIDO -> new RespostaFila(posicao.tokenFila(), estado, posicao.posicao(), 0L, 0L,
                    estoque.disponiveis(), null, "É a sua vez! Você tem até %s para reservar."
                    .formatted(HORA_EXATA.format(posicao.admitidoAte())), tokens.emitir(posicao),
                    posicao.admitidoAte());
            case CONCLUIDO -> simples(posicao, "Você já fez a sua reserva.", estoque);
            case PERDEU_A_VEZ -> simples(posicao, "O tempo para escolher os lugares acabou.", estoque);
            case ENCERRADO -> simples(posicao, "Os ingressos esgotaram. A fila foi encerrada.", estoque);
        };
    }

    /** RN04: when the tickets left, divided by 2.5 per purchase, are fewer than the people ahead, say so. */
    private RespostaFila aguardando(PosicaoFila posicao, long admitidosAte, Estoque estoque) {
        long aFrente = Math.max(0, posicao.posicao() - admitidosAte - 1);
        long minutos = Math.round((double) aFrente / ritmoPorMinuto(posicao.showId()));
        boolean provavelEsgotar = estoque.disponiveis() / INGRESSOS_POR_COMPRA < aFrente;
        return new RespostaFila(posicao.tokenFila(), EstadoFila.AGUARDANDO, posicao.posicao(), aFrente, minutos,
                estoque.disponiveis(), provavelEsgotar ? RespostaFila.Aviso.PROVAVEL_ESGOTAR_ANTES : null,
                provavelEsgotar
                        ? "Há mais pessoas à sua frente do que ingressos restantes. Você pode continuar na fila."
                        : "Você está na fila. Mantenha esta página aberta.",
                null, null);
    }

    private static RespostaFila simples(PosicaoFila posicao, String mensagem, Estoque estoque) {
        return new RespostaFila(posicao.tokenFila(), posicao.estado(), posicao.posicao(), null, null,
                estoque.disponiveis(), null, mensagem, null, null);
    }

    private Instant abertura(String showId) {
        return grade.show(showId).map(Show::abertura).orElse(relogio.instant());
    }

    Estoque estoque(String showId) {
        return estoques.obter(showId, id -> {
            List<String> setores = grade.setoresDo(id).stream().map(Setor::setorId).toList();
            Map<String, ContadorSetor> contadores = grade.contadores().getAll(new java.util.HashSet<>(setores));
            return new Estoque(contadores.values().stream().mapToInt(ContadorSetor::disponiveis).sum(),
                    contadores.values().stream().mapToInt(ContadorSetor::reservados).sum());
        });
    }

    // ---------------------------------------------------------------- admission (RN02, RN03, section 17)

    /** Holds the admission for one reservation attempt. The reservation gives it back if it fails. */
    public PosicaoFila reivindicar(String tokenAdmissao, String dispositivo) {
        Instant agora = relogio.instant();
        TokenAdmissao.Dados dados = validar(tokenAdmissao, dispositivo, agora);
        PosicaoFila posicao = grade.fila().executeOnKey(dados.tokenFila(),
                new ReivindicarAdmissaoProcessor(agora, false));
        if (posicao == null) {
            throw Erros.aguardeSuaVez("A sua admissão não está mais ativa: cada admissão vale uma reserva.");
        }
        return posicao;
    }

    public void devolver(PosicaoFila posicao) {
        grade.fila().executeOnKey(posicao.tokenFila(), new ReivindicarAdmissaoProcessor(relogio.instant(), true));
    }

    /** For the availability map: an admitted person inside the window. */
    public PosicaoFila exigirAdmitido(String tokenAdmissao, String dispositivo) {
        Instant agora = relogio.instant();
        TokenAdmissao.Dados dados = validar(tokenAdmissao, dispositivo, agora);
        PosicaoFila posicao = grade.fila().get(dados.tokenFila());
        if (posicao == null || (posicao.estado() != EstadoFila.ADMITIDO && posicao.estado() != EstadoFila.CONCLUIDO)) {
            throw Erros.aguardeSuaVez("A sua admissão não está ativa.");
        }
        return posicao;
    }

    private TokenAdmissao.Dados validar(String tokenAdmissao, String dispositivo, Instant agora) {
        if (tokenAdmissao == null || tokenAdmissao.isBlank()) {
            throw Erros.aguardeSuaVez("Envie o token de admissão no cabeçalho Authorization.");
        }
        TokenAdmissao.Dados dados = tokens.validar(tokenAdmissao, agora);
        if (dados.dispositivo() != null && !Objects.equals(dados.dispositivo(), dispositivo)) {
            throw Erros.aguardeSuaVez("O token de admissão pertence a outro dispositivo.");
        }
        return dados;
    }

    // ---------------------------------------------------------------- the periodic work of the owner of the show key

    /** Run every second by the unit that owns the show key: draws the waiting room, then admits at the set pace. */
    public void avancar(Show show) {
        if (!show.abriu(relogio.instant())) {
            return;
        }
        if (!sorteioFeito(show.showId())) {
            sortear(show.showId());
        } else {
            posicionarRetardatarios(show.showId());
        }
        admitir(show.showId());
    }

    /** RN01: everyone in the waiting room gets a random position among themselves, not by connection speed. */
    void sortear(String showId) {
        List<String> tokensAntessala = new ArrayList<>(grade.fila().keySet(naAntessala(showId)));
        Collections.shuffle(tokensAntessala, sorteio);
        long base = grade.sequenciaFila(showId).getAndAdd(tokensAntessala.size());
        posicionar(tokensAntessala, base);
        grade.controle().set(chaveSorteio(showId), Integer.toString(tokensAntessala.size()));
    }

    /** People who arrived around the opening, while the draw ran, go to the end of the line in arrival order. */
    void posicionarRetardatarios(String showId) {
        Collection<PosicaoFila> retardatarios = grade.fila().values(naAntessala(showId));
        if (retardatarios.isEmpty()) {
            return;
        }
        List<String> porChegada = retardatarios.stream()
                .sorted(Comparator.comparing(PosicaoFila::chegouEm))
                .map(PosicaoFila::tokenFila)
                .toList();
        long base = grade.sequenciaFila(showId).getAndAdd(porChegada.size());
        posicionar(porChegada, base);
    }

    private void posicionar(List<String> tokensEmOrdem, long base) {
        for (int inicio = 0; inicio < tokensEmOrdem.size(); inicio += LOTE) {
            List<String> lote = tokensEmOrdem.subList(inicio, Math.min(inicio + LOTE, tokensEmOrdem.size()));
            Map<String, PosicaoFila> atuais = grade.fila().getAll(new java.util.HashSet<>(lote));
            Map<String, PosicaoFila> posicionadas = new LinkedHashMap<>();
            for (int i = 0; i < lote.size(); i++) {
                PosicaoFila atual = atuais.get(lote.get(i));
                if (atual != null) {
                    posicionadas.put(atual.tokenFila(), atual.comPosicao(base + inicio + i + 1));
                }
            }
            grade.fila().putAll(posicionadas);
        }
    }

    /** RN02: moves the admission line forward, never past the last position given. */
    void admitir(String showId) {
        long porSegundo = Math.max(1, ritmoPorMinuto(showId) / 60);
        long atual = grade.admitidosAte(showId).get();
        long ultimaPosicao = grade.sequenciaFila(showId).get();
        long novo = Math.min(atual + porSegundo, ultimaPosicao);
        if (novo > atual) {
            grade.admitidosAte(showId).compareAndSet(atual, novo);
        }
    }

    public boolean sorteioFeito(String showId) {
        return grade.controle().containsKey(chaveSorteio(showId));
    }

    /** RN02: the operation can change the pace live; every unit sees it within two seconds. */
    public void definirRitmo(int porMinuto) {
        if (porMinuto < 60) {
            throw Erros.pedidoInvalido("O ritmo mínimo é de 60 pessoas por minuto.");
        }
        grade.controle().set(RITMO, Integer.toString(porMinuto));
        ritmos.esquecer();
    }

    public int ritmoPorMinuto(String showId) {
        return ritmos.obter(RITMO, chave -> {
            String valor = grade.controle().get(chave);
            return valor == null ? ritmoPadrao : Integer.parseInt(valor);
        });
    }

    private static Predicate<String, PosicaoFila> naAntessala(String showId) {
        return Predicates.and(Predicates.equal("showId", showId), Predicates.equal("estado", EstadoFila.ANTESSALA));
    }

    private static String chaveSorteio(String showId) {
        return "sorteio:" + showId;
    }

    private static String chaveCpf(String showId, String hashCpf) {
        return showId + ":cpf:" + hashCpf;
    }

    private static String chaveDispositivo(String showId, String dispositivo) {
        return showId + ":dispositivo:" + dispositivo;
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
