package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.aplicacao.excecao.ArquivoGrandeDemaisException;
import br.pucminas.lastro.aplicacao.excecao.ExtratoRejeitadoException;
import br.pucminas.lastro.aplicacao.excecao.ExtratoRejeitadoException.Motivo;
import br.pucminas.lastro.aplicacao.excecao.FormatoNaoSuportadoException;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.dominio.LayoutCsv;
import br.pucminas.lastro.pipeline.filtros.DetectorFormato;
import br.pucminas.lastro.pipeline.filtros.ExtratoDeOutraContaException;
import br.pucminas.lastro.pipeline.filtros.ExtratoGrandeDemaisException;
import br.pucminas.lastro.pipeline.filtros.ExtratoInvalidoException;
import br.pucminas.lastro.pipeline.filtros.IdentificacaoConta;
import br.pucminas.lastro.pipeline.filtros.LayoutDoArquivo;
import br.pucminas.lastro.pipeline.filtros.LeitorCsv;
import br.pucminas.lastro.pipeline.filtros.LeitorExtrato;
import br.pucminas.lastro.pipeline.filtros.LeitorOfx;
import org.springframework.stereotype.Component;

import java.nio.charset.Charset;

/** Picks the producer by the file content (RN01). A new format means a new producer here. */
@Component
class FabricaDeLeitores {

    private final LastroProperties propriedades;

    FabricaDeLeitores(LastroProperties propriedades) {
        this.propriedades = propriedades;
    }

    /** Translates the reader's refusals, so the API never depends on the pipeline. */
    LeitorExtrato abrir(ContaBancaria conta, byte[] conteudo) {
        try {
            return escolher(conta, conteudo);
        } catch (ExtratoGrandeDemaisException e) {
            throw new ArquivoGrandeDemaisException(e.getMessage());
        } catch (ExtratoDeOutraContaException e) {
            throw new ExtratoRejeitadoException(Motivo.OUTRA_CONTA, e.getMessage(), e);
        } catch (ExtratoInvalidoException e) {
            throw new ExtratoRejeitadoException(Motivo.CONTEUDO_INVALIDO, e.getMessage(), e);
        }
    }

    private LeitorExtrato escolher(ContaBancaria conta, byte[] conteudo) {
        int limite = propriedades.importacao().maxLancamentos();
        if (DetectorFormato.detectar(conteudo) != FormatoExtrato.CSV) {
            return new LeitorOfx(conteudo, new IdentificacaoConta(conta.getCodigoBanco(), conta.getNumero()), limite);
        }
        if (conta.getLayoutCsv() == null) {
            throw new FormatoNaoSuportadoException();
        }
        return new LeitorCsv(conteudo, layout(conta.getLayoutCsv()), limite);
    }

    private static LayoutDoArquivo layout(LayoutCsv layout) {
        try {
            return new LayoutDoArquivo(layout.separador().charAt(0), layout.linhasIgnoradas(), layout.colunaData(),
                    layout.colunaHistorico(), layout.colunaValor(), layout.formatoData(),
                    Charset.forName(layout.codificacao()));
        } catch (IllegalArgumentException e) {
            throw new FormatoNaoSuportadoException();
        }
    }
}
