package br.pucminas.trilha.notificacoes.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** T24 for Notificações, consumer side: every example it reads becomes its own class. */
class ContratoDosEventosTest {

    @Test
    void leTodosOsEventosQueConsome() {
        assertThat(ContratoDeEventos.lerExemplo(AssinaturaCobrada.class).alunoId()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(VendaAvulsaConfirmada.class).valor()).isPositive();
        assertThat(ContratoDeEventos.lerExemplo(PagamentoFalhou.class).motivo()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(AssinaturaSuspensa.class).motivo()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(Reembolsado.class).valor()).isPositive();
        assertThat(ContratoDeEventos.lerExemplo(CursoConcluido.class).tituloCurso()).isEqualTo("Docker do zero");
        assertThat(ContratoDeEventos.lerExemplo(CertificadoEmitido.class).codigo()).matches("TRL-.{4}-.{4}");
        assertThat(ContratoDeEventos.lerExemplo(CertificadoRevogado.class).codigo()).isNotBlank();
        assertThat(ContratoDeEventos.lerExemplo(RepasseFechado.class).total()).isPositive();
    }
}
