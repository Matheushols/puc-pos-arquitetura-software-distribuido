package br.pucminas.largada.resultados.api;

import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.dados.ProvaCronometrada;
import br.pucminas.largada.cronometragem.regras.StatusResultado;
import br.pucminas.largada.plataforma.dados.ProtecaoDeDados;
import br.pucminas.largada.plataforma.erros.Problema;
import br.pucminas.largada.plataforma.seguranca.Canal;
import br.pucminas.largada.plataforma.seguranca.ExigeCanal;
import br.pucminas.largada.resultados.aplicacao.Classificacao;
import br.pucminas.largada.resultados.aplicacao.Resultados;
import br.pucminas.largada.resultados.eventos.Certificados;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** RF08. The live result is read every 10 s by the apps (section 7.3), so it is cached for a few seconds. */
@Tag(name = "Resultados", description = "Classificação pública, tiro de largada, revisões, oficialização e certificados.")
@RestController
@RequestMapping("/api/resultados/provas/{provaId}")
class ResultadosController {

    private final Resultados resultados;
    private final Classificacao classificacao;
    private final Certificados certificados;
    private final ProtecaoDeDados protecao;

    ResultadosController(Resultados resultados, Classificacao classificacao, Certificados certificados,
                         ProtecaoDeDados protecao) {
        this.resultados = resultados;
        this.classificacao = classificacao;
        this.certificados = certificados;
        this.protecao = protecao;
    }

    record Linha(Integer posicaoGeral, Integer posicaoCategoria, int numeroPeito, String nome, String categoria,
                 String tempoBruto, String tempoLiquido, StatusResultado status, String motivo) {
    }

    record Pagina(UUID provaId, String prova, boolean oficial, List<Linha> itens) {
    }

    @GetMapping
    ResponseEntity<Pagina> classificacao(@PathVariable UUID provaId, @RequestParam(required = false) String categoria,
                                         @RequestParam(defaultValue = "0") int pagina,
                                         @RequestParam(defaultValue = "50") int tamanho) {
        ProvaCronometrada prova = resultados.prova(provaId);
        List<Linha> itens = classificacao.pagina(provaId, prova.oficializada(), categoria, Math.max(pagina, 0),
                Math.clamp(tamanho, 1, 500)).stream().map(this::linha).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(5, TimeUnit.SECONDS).cachePublic())
                .body(new Pagina(provaId, prova.nome(), prova.oficializada(), itens));
    }

    record DoCorredor(Linha resultado, String certificado) {
    }

    @GetMapping("/peito/{numero}")
    DoCorredor doCorredor(@PathVariable UUID provaId, @PathVariable int numero) {
        ProvaCronometrada prova = resultados.prova(provaId);
        Participante participante = resultados.participante(provaId, numero);
        Linha linha = classificacao.doCorredor(provaId, prova.oficializada(), participante.inscricaoId()).map(this::linha)
                .orElseThrow(() -> Problema.naoEncontrado("Sem passagem registrada ainda."));
        String certificado = prova.oficializada() && linha.status() == StatusResultado.OFICIAL
                ? "/api/resultados/provas/" + provaId + "/peito/" + numero + "/certificado" : null;
        return new DoCorredor(linha, certificado);
    }

    /** RF10: the PDF itself comes from the storage, by a signed address. */
    @GetMapping("/peito/{numero}/certificado")
    @ApiResponse(responseCode = "302", description = "Redireciona para o PDF, por um endereço assinado")
    ResponseEntity<Void> certificado(@PathVariable UUID provaId, @PathVariable int numero) {
        Participante participante = resultados.participante(provaId, numero);
        return certificados.endereco(provaId, participante.inscricaoId())
                .map(url -> ResponseEntity.status(302).location(URI.create(url)).<Void>build())
                .orElseThrow(() -> Problema.naoEncontrado("Certificado ainda não gerado: só existe depois do resultado oficial."));
    }

    record Tiro(@NotNull Instant instante) {
    }

    @PostMapping("/largada")
    @ExigeCanal(Canal.CRONOMETRISTA)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void tiro(@PathVariable UUID provaId, @Valid @RequestBody Tiro tiro) {
        resultados.registrarTiro(provaId, tiro.instante());
    }

    @GetMapping("/verificar")
    @ExigeCanal(Canal.ORGANIZADOR)
    List<Linha> aVerificar(@PathVariable UUID provaId) {
        return classificacao.aVerificar(provaId).stream().map(this::linha).toList();
    }

    record Revisao(@NotNull Resultados.Decisao decisao) {
    }

    @PostMapping("/revisoes/{numero}")
    @ExigeCanal(Canal.ORGANIZADOR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revisar(@PathVariable UUID provaId, @PathVariable int numero, @Valid @RequestBody Revisao revisao) {
        resultados.revisar(provaId, numero, revisao.decisao());
    }

    record Oficializacao(int certificadosPedidos) {
    }

    @PostMapping("/oficializacao")
    @ExigeCanal(Canal.ORGANIZADOR)
    Oficializacao oficializar(@PathVariable UUID provaId) {
        return new Oficializacao(resultados.oficializar(provaId));
    }

    @GetMapping("/certificados")
    @ExigeCanal(Canal.ORGANIZADOR)
    Map<String, Long> situacaoDosCertificados(@PathVariable UUID provaId) {
        return certificados.situacao(provaId);
    }

    /** The runner may choose to appear only by number (section 20). */
    private Linha linha(Classificacao.Linha l) {
        String nome = l.nomePublico() ? protecao.decifrar(l.nomeCifrado()) : "Corredor nº " + l.numeroPeito();
        return new Linha(l.posicaoGeral(), l.posicaoCategoria(), l.numeroPeito(), nome, l.categoria(),
                tempo(l.brutoMs()), tempo(l.liquidoMs()), l.status(), l.motivo());
    }

    static String tempo(Integer ms) {
        if (ms == null) {
            return null;
        }
        Duration d = Duration.ofMillis(ms);
        return "%d:%02d:%02d".formatted(d.toHours(), d.toMinutesPart(), d.toSecondsPart());
    }
}
