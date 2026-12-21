package br.pucminas.largada.certificado;

import br.pucminas.largada.plataforma.dados.ProtecaoDeDados;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * One CloudEvent br.largada.resultado.oficializado, one PDF. The key is fixed per runner, so a retry overwrites the
 * same file.
 */
@RestController
class GeracaoDoCertificado {

    private static final String BALDE = "certificados";

    private final Armazenamento armazenamento;
    private final ProtecaoDeDados protecao;
    private final Timer duracao;

    GeracaoDoCertificado(Armazenamento armazenamento, ProtecaoDeDados protecao, MeterRegistry metricas) {
        this.armazenamento = armazenamento;
        this.protecao = protecao;
        this.duracao = Timer.builder("largada.certificado.geracao").publishPercentileHistogram().register(metricas);
    }

    record Pedido(UUID inscricaoId, UUID provaId, String prova, String cidade, String data, int distanciaM,
                  int numeroPeito, String nomeCifrado, String categoria, Integer tempoBrutoMs, Integer tempoLiquidoMs,
                  Integer posicaoGeral, Integer posicaoCategoria, String chave) {
    }

    @PostMapping("/")
    ResponseEntity<Void> gerar(@RequestBody Pedido p) {
        byte[] pdf = duracao.record(() -> Certificado.gerar(new Certificado.Dados(p.prova(), p.cidade(), p.data(),
                p.distanciaM(), p.numeroPeito(), protecao.decifrar(p.nomeCifrado()), p.categoria(), p.tempoBrutoMs(),
                p.tempoLiquidoMs(), p.posicaoGeral(), p.posicaoCategoria())));
        armazenamento.colocar(BALDE, p.chave(), pdf, "application/pdf");
        return ResponseEntity.accepted().build();
    }
}
