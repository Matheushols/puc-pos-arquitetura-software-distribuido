package br.pucminas.plantao.modelo.entidades;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 8.2: the panel shows first name and initials, or the social name, never the full name. */
class PacienteTest {

    @Test
    void primeiroNomeEIniciaisSemParticulas() {
        assertThat(paciente("Maria da Silva Costa", null).nomeExibicao()).isEqualTo("Maria S. C.");
        assertThat(paciente("Ana Souza", null).nomeExibicao()).isEqualTo("Ana S.");
        assertThat(paciente("Pelé", null).nomeExibicao()).isEqualTo("Pelé");
    }

    @Test
    void nomeSocialTemPrioridade() {
        assertThat(paciente("João Carlos Prado", "Joana Prado").nomeExibicao()).isEqualTo("Joana P.");
    }

    private static Paciente paciente(String nome, String nomeSocial) {
        return new Paciente(nome, nomeSocial, null, null, null, null);
    }
}
