package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.fechamento.RespostaFechamento;
import br.pucminas.bloco.casosdeuso.fechamento.SaidaFechamento;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Razao;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

/** Section 15.3: the same closing, as the app reads it. */
public class ApresentadorFechamentoJson extends ApresentadorJson implements SaidaFechamento {

    public record CotaJson(String unidade, String fracao, BigDecimal valor) {
    }

    public record FechamentoJson(String competencia, String status, BigDecimal despesasOrdinarias,
                                 BigDecimal fundoReserva, BigDecimal totalRateado, BigDecimal sobraParaFundo,
                                 List<CotaJson> cotas) {
    }

    private FechamentoJson modelo;

    @Override
    public void apresentar(RespostaFechamento r) {
        modelo = new FechamentoJson(r.competencia().toString(), "FECHADA", valor(r.despesasOrdinarias()),
                valor(r.fundoReserva()), valor(r.totalRateado()), valor(r.sobraParaFundo()),
                r.cotas().stream().map(c -> new CotaJson(c.unidade(), c.fracao().toString(), valor(c.valor())))
                        .toList());
        responder(HttpStatus.CREATED, modelo);
    }

    @Override
    public void competenciaJaFechada(Competencia competencia) {
        problema(HttpStatus.CONFLICT, "competencia-ja-fechada",
                "Competência " + competencia.rotulo() + " já está fechada");
    }

    @Override
    public void competenciaAindaNaoComecou(Competencia competencia) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "competencia-futura",
                "A competência " + competencia.rotulo() + " ainda não começou");
    }

    @Override
    public void fracoesInvalidas(Razao soma) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "fracoes-invalidas",
                "As frações ideais das unidades somam " + soma + ", e precisam somar 1");
    }

    /** The view model, for T19. */
    public FechamentoJson modelo() {
        return modelo;
    }
}
