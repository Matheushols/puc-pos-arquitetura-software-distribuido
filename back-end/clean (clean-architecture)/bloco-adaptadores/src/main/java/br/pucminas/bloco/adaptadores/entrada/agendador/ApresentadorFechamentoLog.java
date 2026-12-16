package br.pucminas.bloco.adaptadores.entrada.agendador;

import br.pucminas.bloco.casosdeuso.fechamento.RespostaFechamento;
import br.pucminas.bloco.casosdeuso.fechamento.SaidaFechamento;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Razao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Section 9.3: the scheduler has no screen, so the result becomes one structured log line. */
public class ApresentadorFechamentoLog implements SaidaFechamento {

    private static final Logger LOG = LoggerFactory.getLogger(ApresentadorFechamentoLog.class);

    private final CondominioId condominio;

    public ApresentadorFechamentoLog(CondominioId condominio) {
        this.condominio = condominio;
    }

    @Override
    public void apresentar(RespostaFechamento r) {
        LOG.info("fechamento condominio={} competencia={} resultado=FECHADA despesas={} fundo={} total={} sobra={} "
                        + "cotas={}", condominio, r.competencia(), r.despesasOrdinarias(), r.fundoReserva(),
                r.totalRateado(), r.sobraParaFundo(), r.cotas().size());
    }

    @Override
    public void competenciaJaFechada(Competencia competencia) {
        LOG.info("fechamento condominio={} competencia={} resultado=JA_FECHADA", condominio, competencia);
    }

    @Override
    public void competenciaAindaNaoComecou(Competencia competencia) {
        LOG.warn("fechamento condominio={} competencia={} resultado=FUTURA", condominio, competencia);
    }

    @Override
    public void fracoesInvalidas(Razao soma) {
        LOG.error("fechamento condominio={} resultado=FRACOES_INVALIDAS soma={}", condominio, soma);
    }

    @Override
    public void acessoNegado() {
        LOG.error("fechamento condominio={} resultado=ACESSO_NEGADO", condominio);
    }

    @Override
    public void naoEncontrado(String recurso) {
        LOG.error("fechamento condominio={} resultado=NAO_ENCONTRADO recurso={}", condominio, recurso);
    }
}
