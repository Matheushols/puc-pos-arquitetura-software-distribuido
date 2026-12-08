package br.pucminas.pulso.matriculas.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatriculaTest {

    static final Plano TRIMESTRAL = new Plano("Trimestral Rede", new BigDecimal("119.90"), 3, Abrangencia.REDE,
            FaixaHorario.LIVRE, Set.of(1L, 2L));
    static final Plano MENSAL = new Plano("Mensal Unidade", new BigDecimal("129.90"), 0, Abrangencia.UNIDADE,
            FaixaHorario.LIVRE, Set.of(1L));

    @Test
    @DisplayName("Nasce aguardando a cobrança, com o fim da fidelidade da seção 15")
    void nasceAguardandoCobranca() {
        Matricula matricula = Matricula.nova(1042L, TRIMESTRAL, 1L, LocalDate.of(2026, 11, 10));

        assertThat(matricula.getStatus()).isEqualTo(StatusMatricula.AGUARDANDO_COBRANCA);
        assertThat(matricula.getDiaVencimento()).isEqualTo(10);
        assertThat(matricula.getFimFidelidade()).isEqualTo("2027-02-10");
    }

    @Test
    @DisplayName("Plano sem fidelidade não tem fim de fidelidade")
    void semFidelidade() {
        assertThat(Matricula.nova(1L, MENSAL, 1L, LocalDate.of(2026, 11, 10)).getFimFidelidade()).isNull();
    }

    @Test
    @DisplayName("T05: congelamento de 15 dias empurra os vencimentos e o fim da fidelidade em 15 dias")
    void t05CongelamentoEmpurraAsDatas() {
        Matricula matricula = ativa(LocalDate.of(2026, 11, 10));
        List<Periodo> congelamentos = List.of(new Periodo(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 4)));

        matricula.iniciarCongelamento(15);

        assertThat(matricula.getStatus()).isEqualTo(StatusMatricula.CONGELADA);
        assertThat(matricula.getFimFidelidade()).isEqualTo("2027-02-25");
        assertThat(matricula.vencimentoDaMensalidade(2, congelamentos)).isEqualTo("2026-12-25");
        assertThat(matricula.vencimentoDaMensalidade(3, congelamentos)).isEqualTo("2027-01-25");
    }

    @Test
    @DisplayName("Descongelar antes devolve os dias não usados")
    void descongelarAntes() {
        Matricula matricula = ativa(LocalDate.of(2026, 11, 10));
        matricula.iniciarCongelamento(15);

        matricula.descongelarAntes(10);

        assertThat(matricula.getStatus()).isEqualTo(StatusMatricula.ATIVA);
        assertThat(matricula.getDiasCongelados()).isEqualTo(5);
        assertThat(matricula.getFimFidelidade()).isEqualTo("2027-02-15");
    }

    @Test
    @DisplayName("Só matrícula ativa pode ser cancelada")
    void soAtivaCancela() {
        Matricula matricula = Matricula.nova(1L, MENSAL, 1L, LocalDate.of(2026, 11, 10));

        assertThatThrownBy(() -> matricula.cancelar(LocalDate.of(2026, 11, 11), BigDecimal.ZERO))
                .isInstanceOf(TransicaoInvalidaException.class);
    }

    static Matricula ativa(LocalDate inicio) {
        Matricula matricula = Matricula.nova(1042L, TRIMESTRAL, 1L, inicio);
        matricula.ativar();
        return matricula;
    }
}
