package br.pucminas.lastro.api.mapper;

import br.pucminas.lastro.api.dto.ContaRequest;
import br.pucminas.lastro.api.dto.ContaResponse;
import br.pucminas.lastro.api.dto.ContatoRequest;
import br.pucminas.lastro.api.dto.ContatoResponse;
import br.pucminas.lastro.api.dto.LayoutCsvDto;
import br.pucminas.lastro.api.dto.RegraRequest;
import br.pucminas.lastro.api.dto.RegraResponse;
import br.pucminas.lastro.api.dto.TituloRequest;
import br.pucminas.lastro.api.dto.TituloResponse;
import br.pucminas.lastro.aplicacao.comando.NovaConta;
import br.pucminas.lastro.aplicacao.comando.NovaRegra;
import br.pucminas.lastro.aplicacao.comando.NovoContato;
import br.pucminas.lastro.aplicacao.comando.NovoTitulo;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.LayoutCsv;
import br.pucminas.lastro.dominio.RegraCategorizacao;
import br.pucminas.lastro.dominio.Titulo;

public final class CadastroMapper {

    private CadastroMapper() {
    }

    public static NovaConta paraComando(ContaRequest request) {
        return new NovaConta(request.apelido(), request.codigoBanco(), request.agencia(), request.numero(),
                layout(request.layoutCsv()));
    }

    public static NovoContato paraComando(ContatoRequest request) {
        return new NovoContato(request.nome(), request.tipo(), request.nomesNoExtrato());
    }

    public static NovoTitulo paraComando(TituloRequest request) {
        return new NovoTitulo(request.contatoId(), request.tipo(), request.descricao(), request.categoria(),
                request.valor(), request.vencimento());
    }

    public static NovaRegra paraComando(RegraRequest request) {
        return new NovaRegra(request.texto(), request.sentido(), request.categoria(), request.prioridade(),
                request.registrarSemTitulo());
    }

    public static ContaResponse paraResponse(ContaBancaria conta) {
        return new ContaResponse(conta.getId(), conta.getApelido(), conta.getCodigoBanco(), conta.getAgencia(),
                conta.getNumero(), layout(conta.getLayoutCsv()));
    }

    public static ContatoResponse paraResponse(Contato contato) {
        return new ContatoResponse(contato.getId(), contato.getNome(), contato.getTipo(), contato.getNomesNoExtrato());
    }

    public static TituloResponse paraResponse(Titulo titulo) {
        Contato contato = titulo.getContato();
        return new TituloResponse(titulo.getId(), new TituloResponse.ContatoRef(contato.getId(), contato.getNome()),
                titulo.getTipo(), titulo.getDescricao(), titulo.getCategoria(), titulo.getValor(),
                titulo.getVencimento(), titulo.getStatus(), titulo.getDataPagamento());
    }

    public static RegraResponse paraResponse(RegraCategorizacao regra) {
        return new RegraResponse(regra.getId(), regra.getTexto(), regra.getSentido(), regra.getCategoria(),
                regra.getPrioridade(), regra.isRegistrarSemTitulo());
    }

    private static LayoutCsv layout(LayoutCsvDto dto) {
        return dto == null ? null : new LayoutCsv(dto.separador(), dto.linhasIgnoradas(), dto.colunaData(),
                dto.colunaHistorico(), dto.colunaValor(), dto.formatoData(), dto.codificacao());
    }

    private static LayoutCsvDto layout(LayoutCsv layout) {
        return layout == null ? null : new LayoutCsvDto(layout.separador(), layout.linhasIgnoradas(),
                layout.colunaData(), layout.colunaHistorico(), layout.colunaValor(), layout.formatoData(),
                layout.codificacao());
    }
}
