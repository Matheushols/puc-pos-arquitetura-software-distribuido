package br.pucminas.martelo.tempo_real.protocolo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;

class LeitorMensagensTest {

    private final LeitorMensagens leitor = new LeitorMensagens(new ObjectMapper());

    @Test
    void lanceDaSecaoOito() {
        assertThat(leitor.ler("""
                { "tipo": "DAR_LANCE", "leilao": "le_9a1", "lote": 14,
                  "dados": { "valor": "3250.00", "idCliente": "b-41", "seqConhecida": 10 } }
                """)).isEqualTo(new MensagemCliente.DarLance("le_9a1", 14, new BigDecimal("3250.00"), "b-41", 10L));
    }

    @Test
    void entradaComESemRecuperacao() {
        assertThat(leitor.ler("{\"tipo\":\"ENTRAR\",\"leilao\":\"le_9a1\"}"))
                .isEqualTo(new MensagemCliente.Entrar("le_9a1", Map.of()));
        assertThat(leitor.ler("{\"tipo\":\"ENTRAR\",\"leilao\":\"le_9a1\",\"dados\":{\"ultimaSequencia\":{\"14\":6}}}"))
                .isEqualTo(new MensagemCliente.Entrar("le_9a1", Map.of(14, 6L)));
    }

    @Test
    void camposDesconhecidosSaoIgnorados() {
        assertThat(leitor.ler("{\"tipo\":\"ABRIR_LOTE\",\"leilao\":\"le_9a1\",\"lote\":14,\"novo\":1}"))
                .isEqualTo(new MensagemCliente.Conduzir(MensagemCliente.Comando.ABRIR_LOTE, "le_9a1", 14));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "não é json", "[]", "{}", "null",
        "{\"tipo\":\"APAGAR_TUDO\",\"leilao\":\"le_9a1\"}",
        "{\"tipo\":\"ENTRAR\",\"leilao\":\"le_*\"}",
        "{\"tipo\":\"ENTRAR\",\"leilao\":\"le_9a1\"} {}",
        "{\"tipo\":\"ENTRAR\",\"leilao\":\"le_9a1\",\"dados\":{\"ultimaSequencia\":{\"x\":6}}}",
        "{\"tipo\":\"ENTRAR\",\"leilao\":\"le_9a1\",\"dados\":{\"ultimaSequencia\":{\"14\":-6}}}",
        "{\"tipo\":\"ABRIR_LOTE\",\"leilao\":\"le_9a1\",\"lote\":\"14\"}",
        "{\"tipo\":\"DAR_LANCE\",\"leilao\":\"le_9a1\",\"lote\":14,\"dados\":{\"valor\":3250.0,\"idCliente\":\"a\"}}",
        "{\"tipo\":\"DAR_LANCE\",\"leilao\":\"le_9a1\",\"lote\":14,\"dados\":{\"valor\":\"3250.001\",\"idCliente\":\"a\"}}",
        "{\"tipo\":\"DAR_LANCE\",\"leilao\":\"le_9a1\",\"lote\":14,\"dados\":{\"valor\":\"-50.00\",\"idCliente\":\"a\"}}",
        "{\"tipo\":\"DAR_LANCE\",\"leilao\":\"le_9a1\",\"lote\":14,\"dados\":{\"valor\":\"3250.00\"}}"
    })
    void mensagemInvalida(String texto) {
        assertThatThrownBy(() -> leitor.ler(texto)).isInstanceOfSatisfying(ErroDePregao.class,
                erro -> assertThat(erro.codigo()).isEqualTo(CodigoErro.MENSAGEM_INVALIDA));
    }
}
