package br.pucminas.trilha.repasses.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** T24 for Repasses. */
class ContratoDosEventosTest {

    @Test
    void repasseFechadoSegueOContrato() {
        ContratoDeEventos.verificarPublicacao(new RepasseFechado("5f1c2a9e-3b7d-4c8a-9e21-7a4b6d0c1f01", "2026-12",
                new BigDecimal("3989.94")));
    }

    @Test
    void leOsEventosQueConsome() {
        assertThat(ContratoDeEventos.lerExemplo(CursoPublicado.class).instrutorId()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(CursoAtualizado.class).instrutorId()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(VendaAvulsaConfirmada.class).valor()).isEqualByComparingTo("197.00");
        assertThat(ContratoDeEventos.lerExemplo(AssinaturaCobrada.class).cobrancaId()).isNotNull();
        assertThat(ContratoDeEventos.lerExemplo(Reembolsado.class).referenciaId()).isNotNull();
        assertThat(ContratoDeEventos.lerExemplo(MinutosAssistidosDoDia.class).segundos()).isPositive();
    }
}
