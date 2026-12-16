package br.pucminas.bloco.adaptadores.entrada.agendador;

import br.pucminas.bloco.casosdeuso.cobranca.RespostaEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaEmissao;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ApresentadorEmissaoLog implements SaidaEmissao {

    private static final Logger LOG = LoggerFactory.getLogger(ApresentadorEmissaoLog.class);

    private final CondominioId condominio;

    public ApresentadorEmissaoLog(CondominioId condominio) {
        this.condominio = condominio;
    }

    @Override
    public void apresentar(RespostaEmissao r) {
        LOG.info("emissao condominio={} competencia={} resultado=EMITIDA boletos={} total={} vencimento={}",
                condominio, r.competencia(), r.cobrancas().size(), r.total(), r.vencimento());
    }

    @Override
    public void competenciaNaoFechada(Competencia competencia) {
        LOG.warn("emissao condominio={} competencia={} resultado=NAO_FECHADA", condominio, competencia);
    }

    @Override
    public void cobrancasJaEmitidas(Competencia competencia) {
        LOG.info("emissao condominio={} competencia={} resultado=JA_EMITIDA", condominio, competencia);
    }

    @Override
    public void acessoNegado() {
        LOG.error("emissao condominio={} resultado=ACESSO_NEGADO", condominio);
    }

    @Override
    public void naoEncontrado(String recurso) {
        LOG.error("emissao condominio={} resultado=NAO_ENCONTRADO recurso={}", condominio, recurso);
    }
}
