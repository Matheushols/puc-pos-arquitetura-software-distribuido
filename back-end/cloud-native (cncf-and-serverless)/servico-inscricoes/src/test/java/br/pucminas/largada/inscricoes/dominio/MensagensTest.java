package br.pucminas.largada.inscricoes.dominio;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MensagensTest {

    @Test
    void a_versao_corrigida_aceita_apostrofo() {
        assertThat(new Mensagens(false).listaDeEspera("Ana D'Ávila", 3)).startsWith("Ana, as vagas esgotaram").contains("posição 3");
    }

    @Test
    void a_versao_com_erro_quebra_com_apostrofo_e_so_com_ele() {
        Mensagens comErro = new Mensagens(true);

        assertThat(comErro.vagaReservada("Bruno Lima")).contains("Bruno");
        assertThatThrownBy(() -> comErro.listaDeEspera("Carla D'Ávila", 1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cartao_confirmado_nao_pede_pagamento_e_mostra_o_peito() {
        String mensagem = new Mensagens(false).inscricaoConfirmada("Conceição D'Ávila", 7);

        assertThat(mensagem).isEqualTo("Inscrição confirmada, Conceição! Seu número de peito é 7.").doesNotContain("Pague");
    }

    @Test
    void cartao_ainda_em_confirmacao_nao_fala_em_prazo_de_pagamento() {
        assertThat(new Mensagens(false).cartaoEmConfirmacao("Bruno Lima"))
                .startsWith("Vaga reservada, Bruno!").contains("cartão").doesNotContain("15 minutos");
    }
}
