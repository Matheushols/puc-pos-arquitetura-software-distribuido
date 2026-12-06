package br.pucminas.despacha.nucleo.loja;

import br.pucminas.despacha.nucleo.Cenario;
import br.pucminas.despacha.nucleo.PluginFalso;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.erros.CepNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.ConfiguracaoDePluginInvalidaException;
import br.pucminas.despacha.nucleo.erros.LojaJaCadastradaException;
import br.pucminas.despacha.nucleo.erros.PluginNaoInstaladoException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicoLojasTest {

    private final PluginFalso plugin = PluginFalso.com("falso", "Falsa");

    @Test
    void cadastraLojaComCepDeOrigemResolvido() {
        try (Cenario cenario = new Cenario()) {
            Loja loja = cenario.lojas.cadastrar(" Loja Nova ", "11222333000144", "30130-000");

            assertThat(loja.id()).isNotNull();
            assertThat(loja.nome()).isEqualTo("Loja Nova");
            assertThat(loja.cepOrigem()).isEqualTo("30130000");
            assertThat(cenario.lojas.buscar(loja.id())).isEqualTo(loja);
            assertThatThrownBy(() -> cenario.lojas.cadastrar("Outra", "11222333000144", "30130000"))
                    .isInstanceOf(LojaJaCadastradaException.class);
            assertThatThrownBy(() -> cenario.lojas.cadastrar("Outra", "99888777000166", "99999999"))
                    .isInstanceOf(CepNaoEncontradoException.class);
            assertThatThrownBy(() -> cenario.lojas.buscar(1)).isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    @Test
    void configuracaoRecusadaPeloPluginImpedeAAtivacao() { // T24
        try (Cenario cenario = new Cenario(plugin)) {
            cenario.lojas.desativarPlugin(cenario.lojaId, "falso");

            assertThatThrownBy(() -> cenario.lojas.ativarPlugin(cenario.lojaId, "falso", Map.of()))
                    .isInstanceOf(ConfiguracaoDePluginInvalidaException.class)
                    .hasMessage("Falsa: O campo token é obrigatório.");
            assertThat(cenario.registro.ativosDaLoja(cenario.lojaId)).isEmpty();
        }
    }

    @Test
    void ativaAtualizaEDesativaNoMesmoRegistro() { // RF03, RF04
        try (Cenario cenario = new Cenario(plugin)) {
            PluginAtivo atualizado = cenario.lojas.ativarPlugin(cenario.lojaId, "falso", Map.of("token", "novo"));
            PluginAtivo original = cenario.repositorios.ativos.buscar(cenario.lojaId, "falso").orElseThrow();
            assertThat(atualizado.id()).isEqualTo(original.id());
            assertThat(atualizado.configuracao()).containsEntry("token", "novo");

            cenario.lojas.desativarPlugin(cenario.lojaId, "falso");
            cenario.lojas.desativarPlugin(cenario.lojaId, "falso");

            assertThat(cenario.repositorios.ativos.buscar(cenario.lojaId, "falso").orElseThrow().ativo()).isFalse();
            assertThatThrownBy(() -> cenario.lojas.ativarPlugin(cenario.lojaId, "nao-existe", Map.of()))
                    .isInstanceOf(PluginNaoInstaladoException.class);
            assertThatThrownBy(() -> cenario.lojas.desativarPlugin(cenario.lojaId, "nao-existe"))
                    .isInstanceOf(PluginNaoInstaladoException.class);
        }
    }

    @Test
    void defineERelARegraDeFreteGratis() { // RF05
        try (Cenario cenario = new Cenario()) {
            assertThat(cenario.lojas.regraFreteGratis(cenario.lojaId)).isEmpty();

            cenario.lojas.definirRegraFreteGratis(cenario.lojaId, new BigDecimal("200.00"), ModalidadeGratis.DOMICILIO);

            assertThat(cenario.lojas.regraFreteGratis(cenario.lojaId)).contains(
                    new RegraFreteGratis(new BigDecimal("200.00"), ModalidadeGratis.DOMICILIO, true));
        }
    }
}
