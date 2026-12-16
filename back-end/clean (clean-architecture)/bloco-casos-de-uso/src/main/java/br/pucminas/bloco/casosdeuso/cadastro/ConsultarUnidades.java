package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.Condominio;

import java.util.Optional;

/** The units of a condominium and their fractions, for anyone who takes part in it. */
public final class ConsultarUnidades {

    private final RepositorioCondominios condominios;
    private final RepositorioUnidades unidades;

    public ConsultarUnidades(RepositorioCondominios condominios, RepositorioUnidades unidades) {
        this.condominios = condominios;
        this.unidades = unidades;
    }

    public void executar(PedidoConsultaUnidades pedido, SaidaConsultaUnidades saida) {
        if (!pedido.solicitante().participaDe(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Optional<Condominio> condominio = condominios.porId(pedido.condominio());
        if (condominio.isEmpty()) {
            saida.naoEncontrado("condomínio " + pedido.condominio());
            return;
        }
        saida.apresentar(new RespostaUnidades(condominio.get().id(), condominio.get().nome(),
                unidades.doCondominio(pedido.condominio()).stream()
                        .map(u -> new LinhaUnidade(u.id(), u.identificacao(), u.fracao())).toList()));
    }
}
