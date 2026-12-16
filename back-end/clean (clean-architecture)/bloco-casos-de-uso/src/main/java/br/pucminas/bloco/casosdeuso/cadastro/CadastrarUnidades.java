package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.FracoesInvalidas;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** RF01: registers all the units of a condominium at once, so the fractions can be checked to add up to 1. */
public final class CadastrarUnidades {

    private final RepositorioCondominios condominios;
    private final RepositorioUnidades unidades;
    private final UnidadeDeTrabalho transacao;

    public CadastrarUnidades(RepositorioCondominios condominios, RepositorioUnidades unidades,
                             UnidadeDeTrabalho transacao) {
        this.condominios = condominios;
        this.unidades = unidades;
        this.transacao = transacao;
    }

    public void executar(PedidoCadastro pedido, SaidaCadastro saida) {
        if (!pedido.solicitante().gere(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Optional<String> repetida = identificacaoRepetida(pedido.unidades());
        if (repetida.isPresent()) {
            saida.identificacaoRepetida(repetida.get());
            return;
        }
        try {
            FracaoIdeal.exigirSomaUm(pedido.unidades().stream().map(NovaUnidade::fracao).toList());     // RN01
        } catch (FracoesInvalidas e) {
            saida.fracoesInvalidas(e.soma());
            return;
        }
        Transacao.executarEApresentar(transacao, () -> cadastrar(pedido, saida));
    }

    private Runnable cadastrar(PedidoCadastro pedido, SaidaCadastro saida) {
        Optional<Condominio> existente = condominios.porId(pedido.condominio());
        if (existente.isPresent() && !unidades.doCondominio(pedido.condominio()).isEmpty()) {
            return () -> saida.unidadesJaCadastradas(pedido.condominio());
        }
        Condominio condominio = existente.orElseGet(() -> {
            Condominio novo = Condominio.comRegrasPadrao(pedido.condominio(), pedido.nome(), pedido.cidade());
            condominios.salvar(novo);
            return novo;
        });
        List<Unidade> novas = pedido.unidades().stream()
                .map(u -> new Unidade(UnidadeId.novo(), condominio.id(), u.identificacao(), u.fracao()))
                .toList();
        unidades.salvarTodas(novas);
        RespostaUnidades resposta = new RespostaUnidades(condominio.id(), condominio.nome(),
                novas.stream().map(u -> new LinhaUnidade(u.id(), u.identificacao(), u.fracao())).toList());
        return () -> saida.apresentar(resposta);
    }

    private static Optional<String> identificacaoRepetida(List<NovaUnidade> novas) {
        Set<String> vistas = new HashSet<>();
        return novas.stream().map(u -> u.identificacao().strip()).filter(id -> !vistas.add(id)).findFirst();
    }
}
