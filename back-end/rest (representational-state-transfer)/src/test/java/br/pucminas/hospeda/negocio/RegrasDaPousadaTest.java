package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.EstadiaInvalida;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.MinimoDeNoitesNaoAtingido;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.RegraMinimoNoites;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.dominio.Tarifa;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 17 with the rules of Pousada Serra de São José, without Spring or a database. */
class RegrasDaPousadaTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Hotel POUSADA = new Hotel("pousada-serra-sao-jose", "Pousada Serra de São José",
            "Tiradentes", "MG", FUSO, new BigDecimal("10.00"), 7);
    private static final List<RegraMinimoNoites> CORPUS_CHRISTI =
            List.of(new RegraMinimoNoites(1L, data("2027-05-27"), data("2027-05-29"), 3));

    private final CalculadoraTarifa calculadora = new CalculadoraTarifa();
    private final PoliticaMinimoNoites minimoNoites = new PoliticaMinimoNoites();
    private final PoliticaCancelamento cancelamento = new PoliticaCancelamento();

    @Test
    void t01SuiteNoFeriado() {
        Preco preco = preco(estadia("2027-05-27", "2027-05-30"), 600, 780);

        assertThat(preco.subtotal()).isEqualByComparingTo("2340.00");
        assertThat(preco.taxaServico()).isEqualByComparingTo("234.00");
        assertThat(preco.total()).isEqualByComparingTo("2574.00");
    }

    @Test
    void t02StandardEntrandoNaQuartaFeira() {
        Preco preco = preco(estadia("2027-05-26", "2027-05-30"), 320, 420);

        assertThat(preco.diarias()).extracting(d -> d.tarifa().intValue()).containsExactly(320, 420, 420, 420);
        assertThat(preco.subtotal()).isEqualByComparingTo("1580.00");
        assertThat(preco.taxaServico()).isEqualByComparingTo("158.00");
        assertThat(preco.total()).isEqualByComparingTo("1738.00");
    }

    @Test
    void t03DuasNoitesNoFeriadoFicamAbaixoDoMinimo() {
        assertThatThrownBy(() -> minimoNoites.verificar(estadia("2027-05-28", "2027-05-30"), CORPUS_CHRISTI))
                .isInstanceOf(MinimoDeNoitesNaoAtingido.class)
                .hasMessage("Estadias que incluem noites entre 27/05 e 29/05 exigem pelo menos 3 noites. "
                        + "A estadia pedida tem 2.");
    }

    @Test
    void t04DuasNoitesForaDoFeriadoSaoAceitas() {
        assertThatCode(() -> minimoNoites.verificar(estadia("2027-06-01", "2027-06-03"), CORPUS_CHRISTI))
                .doesNotThrowAnyException();
    }

    @Test
    void aRegraValeParaQuemSaiNoPrimeiroDiaDoFeriadoSoSeDormirNele() {
        assertThatCode(() -> minimoNoites.verificar(estadia("2027-05-25", "2027-05-27"), CORPUS_CHRISTI))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> minimoNoites.verificar(estadia("2027-05-29", "2027-05-30"), CORPUS_CHRISTI))
                .isInstanceOf(MinimoDeNoitesNaoAtingido.class);
    }

    @Test
    void semTarifaEmAlgumaNoiteOTipoNaoEstaAVenda() {
        List<Tarifa> soDuasNoites = List.of(new Tarifa(data("2027-05-27"), new BigDecimal("420.00")),
                new Tarifa(data("2027-05-28"), new BigDecimal("420.00")));

        assertThat(calculadora.calcular(estadia("2027-05-27", "2027-05-30"), soDuasNoites, BigDecimal.TEN))
                .isEmpty();
    }

    @Test
    void saidaAntesDaChegadaNaoEEstadia() {
        assertThatThrownBy(() -> estadia("2027-05-30", "2027-05-30")).isInstanceOf(EstadiaInvalida.class);
    }

    @Test
    void t13CancelarComMaisDeSeteDiasNaoTemMulta() {
        Reserva standard = reserva(estadia("2027-05-27", "2027-05-30"), 320, 420);

        assertThat(cancelamento.multa(standard, POUSADA, em("2027-05-15T10:00"))).isEqualByComparingTo("0.00");
    }

    @Test
    void t14CancelarASuiteEm24DeMaioCobraAPrimeiraDiariaComTaxa() {
        Reserva suite = reserva(estadia("2027-05-27", "2027-05-30"), 600, 780);

        assertThat(cancelamento.multa(suite, POUSADA, em("2027-05-24T10:00"))).isEqualByComparingTo("858.00");
    }

    @Test
    void oPrazoGratuitoVaiAte2359DoSetimoDiaAntesNoFusoDoHotel() {
        Reserva suite = reserva(estadia("2027-05-27", "2027-05-30"), 600, 780);

        assertThat(cancelamento.multa(suite, POUSADA, em("2027-05-20T23:59"))).isEqualByComparingTo("0.00");
        assertThat(cancelamento.multa(suite, POUSADA, em("2027-05-21T00:00"))).isEqualByComparingTo("858.00");
    }

    @Test
    void noShowCobraOTotal() {
        Reserva suite = reserva(estadia("2027-05-27", "2027-05-30"), 600, 780);

        suite.marcarNoShow();

        assertThat(suite.multaNoShow()).isEqualByComparingTo("2574.00");
    }

    private Preco preco(Estadia estadia, int tarifaRegular, int tarifaFeriado) {
        return calculadora.calcular(estadia, tarifasDeMaio(tarifaRegular, tarifaFeriado), POUSADA.taxaServicoPct())
                .orElseThrow();
    }

    private Reserva reserva(Estadia estadia, int tarifaRegular, int tarifaFeriado) {
        return Reserva.nova("HSP-TESTE1", "viaje-minas", POUSADA.id(), "SUI", estadia, 2,
                new Hospede("Ana Prado", "ana@exemplo.com", null, null, null),
                preco(estadia, tarifaRegular, tarifaFeriado), em("2027-05-10T14:02"));
    }

    /** May 2027: regular rate, except 27 to 29, the Corpus Christi long weekend. */
    private static List<Tarifa> tarifasDeMaio(int regular, int feriado) {
        List<Tarifa> tarifas = new ArrayList<>();
        for (LocalDate noite = data("2027-05-01"); noite.isBefore(data("2027-06-30")); noite = noite.plusDays(1)) {
            boolean corpusChristi = !noite.isBefore(data("2027-05-27")) && !noite.isAfter(data("2027-05-29"));
            tarifas.add(new Tarifa(noite, BigDecimal.valueOf(corpusChristi ? feriado : regular).setScale(2)));
        }
        return tarifas;
    }

    private static Estadia estadia(String chegada, String saida) {
        return new Estadia(data(chegada), data(saida));
    }

    private static LocalDate data(String iso) {
        return LocalDate.parse(iso);
    }

    private static java.time.Instant em(String dataHoraLocal) {
        return LocalDateTime.parse(dataHoraLocal).atZone(FUSO).toInstant();
    }
}
