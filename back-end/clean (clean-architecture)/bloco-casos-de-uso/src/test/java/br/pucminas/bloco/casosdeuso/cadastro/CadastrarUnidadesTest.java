package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.Papel;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.Razao;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CadastrarUnidadesTest {

    private static final CondominioId JATOBA = new CondominioId("jatoba");
    private final Cenario cenario = new Cenario();
    private final Espiao<SaidaCadastro> espiao = Espiao.de(SaidaCadastro.class);

    @Test
    void t01CondominioNovoComFracoesSomandoUm() {
        cenario.cadastrarUnidades().executar(pedido(Cenario.ADMINISTRADORA, ipeAmarelo()), espiao.saida());

        RespostaUnidades resposta = espiao.resposta(RespostaUnidades.class);
        assertThat(resposta.unidades()).hasSize(24);
        assertThat(resposta.nome()).isEqualTo("Edifício Jatobá");
        assertThat(cenario.unidades.doCondominio(JATOBA)).hasSize(24);
        assertThat(cenario.condominios.porId(JATOBA)).isPresent();
    }

    @Test
    void t02FracoesSomando27Avos28SaoRecusadas() {
        List<NovaUnidade> unidades = new ArrayList<>(ipeAmarelo());
        unidades.removeFirst();

        cenario.cadastrarUnidades().executar(pedido(Cenario.ADMINISTRADORA, unidades), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("fracoesInvalidas");
        assertThat(espiao.argumento(0)).isEqualTo(new Razao(27, 28));
        assertThat(cenario.unidades.doCondominio(JATOBA)).isEmpty();
    }

    @Test
    void identificacaoRepetidaEhRecusada() {
        List<NovaUnidade> unidades = List.of(new NovaUnidade("101", FracaoIdeal.de("1/2")),
                new NovaUnidade("101", FracaoIdeal.de("1/2")));

        cenario.cadastrarUnidades().executar(pedido(Cenario.ADMINISTRADORA, unidades), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("identificacaoRepetida");
    }

    @Test
    void unidadesSoSaoCadastradasUmaVez() {
        cenario.cadastrarUnidades().executar(new PedidoCadastro(Cenario.SINDICO, Cenario.IPE, null, null,
                ipeAmarelo()), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("unidadesJaCadastradas");
    }

    @Test
    void condominoNaoCadastraUnidades() {
        Solicitante morador = new Solicitante("m", Papel.CONDOMINO, JATOBA, "101");

        cenario.cadastrarUnidades().executar(pedido(morador, ipeAmarelo()), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("acessoNegado");
    }

    private static PedidoCadastro pedido(Solicitante solicitante, List<NovaUnidade> unidades) {
        return new PedidoCadastro(solicitante, JATOBA, "Edifício Jatobá", "Belo Horizonte", unidades);
    }

    private static List<NovaUnidade> ipeAmarelo() {
        return Cenario.unidadesDoIpe().stream().map(u -> new NovaUnidade(u.identificacao(), u.fracao())).toList();
    }
}
