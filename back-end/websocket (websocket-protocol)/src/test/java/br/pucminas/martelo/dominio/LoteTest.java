package br.pucminas.martelo.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** RN01 to RN13 with the instants given by the test: no clock, no database. */
class LoteTest {

    private static final Instant ABERTURA = Instant.parse("2027-03-13T23:30:00Z");
    private static final UUID LEILAO = UUID.randomUUID();
    private static final String SEM_LIMITE = "1000000";

    private final Participante beatriz = participante("Beatriz · Goiânia/GO");
    private final Participante carlos = participante("Carlos · Campo Grande/MS");
    private final Participante antonio = participante("Antônio · Uberaba/MG");
    private final Lote lote = novoLote();

    @Test
    void t01_primeiroLancePodeSerIgualAoInicial() {
        lote.abrir(ABERTURA);

        assertThat(lancar(beatriz, "2800.00", ABERTURA.plusSeconds(5))).isInstanceOf(ResultadoLance.Aceito.class);
        assertThat(lote.estado().sequencia()).isEqualTo(2);
        assertThat(lote.estado().valorAtual()).isEqualByComparingTo("2800.00");
    }

    @Test
    void lanceAbaixoDoInicialEhInvalido() {
        lote.abrir(ABERTURA);

        assertThat(motivo(lancar(beatriz, "2750.00", ABERTURA))).isEqualTo(MotivoRecusa.VALOR_INVALIDO);
    }

    @Test
    void t02_valorForaDoIncremento() {
        beatrizLiderandoCom("3000.00");

        assertThat(motivo(lancar(carlos, "3020.00", ABERTURA))).isEqualTo(MotivoRecusa.VALOR_INVALIDO);
    }

    @Test
    void t03_saltoDeOnzeIncrementos() {
        beatrizLiderandoCom("3000.00");

        assertThat(motivo(lancar(carlos, "3550.00", ABERTURA))).isEqualTo(MotivoRecusa.SALTO_EXCESSIVO);
        assertThat(lancar(carlos, "3500.00", ABERTURA)).isInstanceOf(ResultadoLance.Aceito.class);
    }

    @Test
    void t04_liderNaoCobreASiMesmo() {
        beatrizLiderandoCom("3000.00");

        assertThat(motivo(lancar(beatriz, "3050.00", ABERTURA))).isEqualTo(MotivoRecusa.JA_E_O_LIDER);
    }

    @Test
    void rn04_mesmoValorDepoisDeOutroEhDesatualizadoEInformaOProximo() {
        beatrizLiderandoCom("3200.00");

        var recusado = (ResultadoLance.Recusado) lancar(carlos, "3200.00", ABERTURA);

        assertThat(recusado.motivo()).isEqualTo(MotivoRecusa.LANCE_DESATUALIZADO);
        assertThat(recusado.valorAtual()).isEqualByComparingTo("3200.00");
        assertThat(recusado.proximoValido()).isEqualByComparingTo("3250.00");
        assertThat(lote.estado().lider()).isEqualTo(beatriz);
    }

    @Test
    void t05_acimaDoLimiteDeCredito() {
        beatrizLiderandoCom("3350.00");

        assertThat(motivo(lancar(carlos, "3400.00", ABERTURA, "105000"))).isEqualTo(MotivoRecusa.LIMITE_DE_CREDITO);
        assertThat(motivo(lancar(carlos, "3400.00", ABERTURA, "107099.99")))
                .isEqualTo(MotivoRecusa.LIMITE_DE_CREDITO);
        assertThat(lancar(carlos, "3400.00", ABERTURA, "107100.00")).isInstanceOf(ResultadoLance.Aceito.class);
    }

    @Test
    void t06_dentroDoLimiteDeCredito() {
        beatrizLiderandoCom("3250.00");

        assertThat(lancar(carlos, "3300.00", ABERTURA, "105000")).isInstanceOf(ResultadoLance.Aceito.class);
    }

    @Test
    void t07_lanceNosUltimosTrintaSegundosProrroga() {
        beatrizLiderandoCom("3250.00");
        Instant agora = lote.estado().fimPrevisto().minusSeconds(12);

        var aceito = (ResultadoLance.Aceito) lancar(carlos, "3300.00", agora);

        assertThat(lote.estado().fimPrevisto()).isEqualTo(agora.plusSeconds(30));
        assertThat(aceito.evento().dados()).containsEntry("prorrogado", true)
                .containsEntry("fimPrevisto", agora.plusSeconds(30));
    }

    @Test
    void t08_lanceComTrintaEUmSegundosNaoProrroga() {
        beatrizLiderandoCom("3250.00");
        Instant fim = lote.estado().fimPrevisto();

        var aceito = (ResultadoLance.Aceito) lancar(carlos, "3300.00", fim.minusSeconds(31));

        assertThat(lote.estado().fimPrevisto()).isEqualTo(fim);
        assertThat(aceito.evento().dados()).containsEntry("prorrogado", false);
    }

    @Test
    void t18e19_umMilissegundoAntesValeENoInstanteDoFimJaEhTarde() {
        beatrizLiderandoCom("3000.00");
        Instant fim = lote.estado().fimPrevisto();

        assertThat(motivo(lancar(carlos, "3050.00", fim))).isEqualTo(MotivoRecusa.LOTE_ENCERRADO);
        assertThat(lancar(carlos, "3050.00", fim.minusMillis(1))).isInstanceOf(ResultadoLance.Aceito.class);
        assertThat(lote.vencido(fim)).isFalse();
    }

    @Test
    void rn10_pausaParaOCronometroEVoltaComOQueFaltava() {
        lote.abrir(ABERTURA);
        lote.pausar(ABERTURA.plusSeconds(50));

        assertThat(motivo(lancar(carlos, "2800.00", ABERTURA.plusSeconds(51)))).isEqualTo(MotivoRecusa.LOTE_PAUSADO);
        assertThat(lote.vencido(ABERTURA.plusSeconds(500))).isFalse();

        Instant volta = ABERTURA.plusSeconds(600);
        lote.retomar(volta);
        assertThat(lote.estado().fimPrevisto()).isEqualTo(volta.plusSeconds(70));
    }

    @Test
    void rn10_retomadaComNoMinimoTrintaSegundos() {
        lote.abrir(ABERTURA);
        lote.pausar(ABERTURA.plusSeconds(115));
        lote.retomar(ABERTURA.plusSeconds(200));

        assertThat(lote.estado().fimPrevisto()).isEqualTo(ABERTURA.plusSeconds(230));
    }

    @Test
    void rn11e12_arremateComComissao() {
        beatrizLiderandoCom("3350.00");

        Encerramento encerramento = lote.encerrar(ABERTURA.plusSeconds(155), habilitacao(beatriz, "120000"));

        Arremate arremate = encerramento.arremate().orElseThrow();
        assertThat(arremate.totalLote()).isEqualByComparingTo("100500.00");
        assertThat(arremate.comissao()).isEqualByComparingTo("5025.00");
        assertThat(arremate.totalComprador()).isEqualByComparingTo("105525.00");
        assertThat(encerramento.evento().dados()).doesNotContainKeys("comissao", "totalComprador");
        assertThat((BigDecimal) encerramento.evento().reservado().dados().get("limiteDisponivel"))
                .isEqualByComparingTo("14475.00");
    }

    @Test
    void rn11_semLancesFicaSemArremateEPodeSerRepassado() {
        lote.abrir(ABERTURA);
        assertThat(lote.encerrar(ABERTURA.plusSeconds(120), null).arremate()).isEmpty();
        assertThat(lote.estado().status()).isEqualTo(StatusLote.SEM_ARREMATE);

        lote.repassar();

        assertThat(lote.abrir(ABERTURA.plusSeconds(900)).sequencia()).isEqualTo(3);
    }

    @Test
    void rn13_loteArrematadoNaoAceitaMaisNada() {
        beatrizLiderandoCom("3000.00");
        lote.encerrar(ABERTURA.plusSeconds(60), habilitacao(beatriz, SEM_LIMITE));

        assertThat(motivo(lancar(carlos, "3050.00", ABERTURA))).isEqualTo(MotivoRecusa.LOTE_ENCERRADO);
        assertThatThrownBy(() -> lote.abrir(ABERTURA)).isInstanceOf(ErroDePregao.class);
        assertThatThrownBy(lote::repassar).isInstanceOf(ErroDePregao.class);
    }

    @Test
    void lanceAntesDaAbertura() {
        assertThat(motivo(lancar(carlos, "2800.00", ABERTURA))).isEqualTo(MotivoRecusa.LOTE_NAO_ABERTO);
    }

    /** Antônio and Carlos take turns until one increment below, and then Beatriz takes the lead. */
    private void beatrizLiderandoCom(String valor) {
        lote.abrir(ABERTURA);
        BigDecimal alvo = new BigDecimal(valor);
        boolean vezDoAntonio = true;
        while (lote.proximoValido().compareTo(alvo) < 0) {
            lancar(vezDoAntonio ? antonio : carlos, lote.proximoValido().toPlainString(), ABERTURA);
            vezDoAntonio = !vezDoAntonio;
        }
        assertThat(lancar(beatriz, valor, ABERTURA)).isInstanceOf(ResultadoLance.Aceito.class);
    }

    private ResultadoLance lancar(Participante quem, String valor, Instant agora) {
        return lancar(quem, valor, agora, SEM_LIMITE);
    }

    private ResultadoLance lancar(Participante quem, String valor, Instant agora, String limite) {
        Lance lance = new Lance(UUID.randomUUID(), "t-1", quem, new BigDecimal(valor), null, agora, "teste");
        return lote.receber(lance, habilitacao(quem, limite), agora);
    }

    private static MotivoRecusa motivo(ResultadoLance resultado) {
        return ((ResultadoLance.Recusado) resultado).motivo();
    }

    private static Habilitacao habilitacao(Participante quem, String limite) {
        return Habilitacao.solicitar(quem.compradorId(), LEILAO).aprovar(new BigDecimal(limite));
    }

    private static Participante participante(String apelido) {
        return new Participante(UUID.randomUUID(), UUID.randomUUID(), apelido);
    }

    private static Lote novoLote() {
        Leilao leilao = new Leilao(LEILAO, "le_9a1", "Nelore de Primavera", ABERTURA, new BigDecimal("5.00"),
                StatusLeilao.EM_ANDAMENTO);
        return new Lote(UUID.randomUUID(), leilao, new CadastroLote(14, "30 novilhas nelore", 30,
                new BigDecimal("2800.00"), new BigDecimal("50.00"), Duration.ofMinutes(2)), EstadoPregao.inicial());
    }
}
