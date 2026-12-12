package br.pucminas.trilha.notificacoes.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class TextosTest {

    private static final Destinatario BEATRIZ = new Destinatario("b", "Beatriz", "beatriz@trilha.local");

    @Test
    void valoresEmReais() {
        assertThat(Textos.reais(new BigDecimal("3989.94"))).isEqualTo("R$ 3.989,94");
    }

    @Test
    void certificadoComLinkDeVerificacao() {
        Mensagem mensagem = Textos.certificadoEmitido(BEATRIZ, "Docker do zero", "TRL-7K2M-9QXA",
                "http://localhost:8080");
        assertThat(mensagem.para()).isEqualTo("beatriz@trilha.local");
        assertThat(mensagem.assunto()).isEqualTo("Parabéns, seu certificado está pronto");
        assertThat(mensagem.corpo()).contains("http://localhost:8080/api/v1/certificados/verificar/TRL-7K2M-9QXA");
    }

    @Test
    void suspensaoExplicaOMotivo() {
        assertThat(Textos.assinaturaSuspensa(BEATRIZ, "INADIMPLENCIA").corpo()).contains("três novas tentativas");
        assertThat(Textos.assinaturaSuspensa(BEATRIZ, "CANCELAMENTO").corpo()).contains("cancelamento");
    }
}
