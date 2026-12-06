package br.pucminas.lastro.api.mapper;

import br.pucminas.lastro.api.dto.LancamentoResponse;
import br.pucminas.lastro.api.dto.LancamentoResumoResponse;
import br.pucminas.lastro.api.dto.ResumoMesResponse;
import br.pucminas.lastro.aplicacao.LancamentoDetalhado;
import br.pucminas.lastro.aplicacao.ResumoMes;
import br.pucminas.lastro.dominio.Lancamento;

public final class LancamentoMapper {

    private LancamentoMapper() {
    }

    public static LancamentoResumoResponse paraResumo(Lancamento lancamento) {
        Long tituloId = lancamento.getTitulo() == null ? null : lancamento.getTitulo().getId();
        return new LancamentoResumoResponse(lancamento.getId(), lancamento.getData(), lancamento.getValor(),
                lancamento.getHistorico(), lancamento.getCategoria(), lancamento.getStatus(), lancamento.getOrigem(),
                tituloId);
    }

    public static LancamentoResponse paraResponse(LancamentoDetalhado detalhado) {
        Lancamento lancamento = detalhado.lancamento();
        return new LancamentoResponse(lancamento.getId(), lancamento.getData(), lancamento.getValor(),
                lancamento.getHistorico(), lancamento.getCategoria(), lancamento.getStatus(), lancamento.getOrigem(),
                lancamento.getPontuacao(), titulo(detalhado.titulo()),
                detalhado.sugestoes().stream().map(sugestao -> new LancamentoResponse.SugestaoResponse(
                        sugestao.posicao(), sugestao.pontuacao(), titulo(sugestao.titulo()))).toList());
    }

    public static ResumoMesResponse paraResponse(ResumoMes resumo) {
        return new ResumoMesResponse(resumo.mes(), resumo.creditosConciliados(), resumo.debitosConciliados(),
                resumo.conciliados(), resumo.registradosSemTitulo(), resumo.sugestoes(), resumo.pendentes());
    }

    private static LancamentoResponse.TituloRef titulo(LancamentoDetalhado.TituloResumido titulo) {
        return titulo == null ? null : new LancamentoResponse.TituloRef(titulo.id(), titulo.descricao(),
                titulo.contato(), titulo.valor(), titulo.vencimento(), titulo.status(), titulo.dataPagamento());
    }
}
