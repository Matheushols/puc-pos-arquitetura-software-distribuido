package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.IntegracaoTest;
import br.pucminas.pulso.financeiro.agendamento.CobrancaJob;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RN16: the next fees come from matriculas.vw_matricula_vigente, read by the daily job. */
class GeracaoDeMensalidadesTest extends IntegracaoTest {

    private static final long MARINA = 1042;
    private static final long MATRICULA = 3001;
    private static final long TRIMESTRAL_REDE = 2;

    @Autowired
    private CobrancaJob job;
    @Autowired
    private MensalidadeRepository mensalidades;

    @BeforeEach
    void marinaMatriculadaEm10DeNovembro() throws Exception {
        matriculaNoEsquemaDoMatriculas(MARINA, MATRICULA, TRIMESTRAL_REDE, "2026-11-10", "ATIVA");
        mvc.perform(post("/interno/cobrancas").contentType(MediaType.APPLICATION_JSON).content("""
                        {"matriculaId":3001,"alunoId":1042,"valor":119.90,"vencimento":"2026-11-10"}"""))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Seção 15.1: a mensalidade 2, de 10/12, é gerada pelo agendador em 30/11, e não antes")
    void segundaGeradaDezDiasAntes() {
        rodarJobEm(LocalDate.of(2026, 11, 29));
        assertThat(mensalidades.count()).isEqualTo(1);

        rodarJobEm(LocalDate.of(2026, 11, 30));
        rodarJobEm(LocalDate.of(2026, 11, 30));

        assertThat(doAluno()).extracting(Mensalidade::getNumero, m -> m.getVencimento().toString(), m -> m.getStatus().name())
                .containsExactly(org.assertj.core.groups.Tuple.tuple(1, "2026-11-10", "PAGA"),
                        org.assertj.core.groups.Tuple.tuple(2, "2026-12-10", "ABERTA"));
    }

    @Test
    @DisplayName("Seção 15.1: a mensalidade 3 vence no domingo, 10/01/2027, e só atrasa a partir de 11/01")
    void terceiraNoDomingo() {
        rodarJobEm(LocalDate.of(2026, 12, 31));

        Mensalidade terceira = doAluno().get(2);
        assertThat(terceira.getVencimento()).isEqualTo("2027-01-10");
        assertThat(terceira.getInicioAtraso()).isEqualTo("2027-01-11");
    }

    @Test
    @DisplayName("T05 (lado do Financeiro): 15 dias congelados empurram a mensalidade aberta e as próximas")
    void congelamentoEmpurraAsAbertas() {
        rodarJobEm(LocalDate.of(2026, 11, 30));
        BANCO.executarComoAdmin("update matriculas.matricula set dias_congelados = 15 where id = " + MATRICULA);

        rodarJobEm(LocalDate.of(2026, 12, 1));

        Mensalidade segunda = doAluno().get(1);
        assertThat(segunda.getVencimento()).isEqualTo("2026-12-25");
        assertThat(segunda.getInicioAtraso()).isEqualTo("2026-12-28");
    }

    @Test
    @DisplayName("Matrícula cancelada antes do vencimento: a mensalidade aberta é cancelada")
    void canceladaAntesDoVencimento() {
        rodarJobEm(LocalDate.of(2026, 11, 30));
        BANCO.executarComoAdmin("update matriculas.matricula set status = 'CANCELADA' where id = " + MATRICULA);

        rodarJobEm(LocalDate.of(2026, 12, 2));

        assertThat(doAluno().get(1).getStatus().name()).isEqualTo("CANCELADA");
    }

    private List<Mensalidade> doAluno() {
        return mensalidades.findByAlunoIdOrderByVencimento(MARINA).stream()
                .sorted(Comparator.comparing(Mensalidade::getNumero))
                .toList();
    }

    private void rodarJobEm(LocalDate dia) {
        relogio.ajustar(dia.atTime(0, 10));
        job.executar();
    }
}
