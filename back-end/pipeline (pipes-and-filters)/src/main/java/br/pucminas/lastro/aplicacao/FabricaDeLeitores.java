package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.aplicacao.excecao.FormatoNaoSuportadoException;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.pipeline.filtros.DetectorFormato;
import br.pucminas.lastro.pipeline.filtros.IdentificacaoConta;
import br.pucminas.lastro.pipeline.filtros.LeitorExtrato;
import br.pucminas.lastro.pipeline.filtros.LeitorOfx;
import org.springframework.stereotype.Component;

/** Picks the producer by the file content (RN01). A new format means a new producer here. */
@Component
class FabricaDeLeitores {

    private final LastroProperties propriedades;

    FabricaDeLeitores(LastroProperties propriedades) {
        this.propriedades = propriedades;
    }

    LeitorExtrato abrir(ContaBancaria conta, byte[] conteudo) {
        int limite = propriedades.importacao().maxLancamentos();
        FormatoExtrato formato = DetectorFormato.detectar(conteudo);
        if (formato == FormatoExtrato.CSV) {
            throw new FormatoNaoSuportadoException();
        }
        return new LeitorOfx(conteudo, new IdentificacaoConta(conta.getCodigoBanco(), conta.getNumero()), limite);
    }
}
