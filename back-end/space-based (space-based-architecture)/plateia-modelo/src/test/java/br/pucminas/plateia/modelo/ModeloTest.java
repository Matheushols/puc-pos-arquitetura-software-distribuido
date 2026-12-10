package br.pucminas.plateia.modelo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ModeloTest {

    private final Setor cadeiraInferior = new Setor("CI", "turne-horizonte", "Cadeira Inferior", TipoSetor.NUMERADO,
            new BigDecimal("520.00"), 15_000, List.of(new Bloco("C", 50, 30)));

    @Test
    void meiaCustaMetadeDaInteira() {
        assertThat(cadeiraInferior.precoMeia()).isEqualByComparingTo("260.00");
    }

    @Test
    void cotaDeMeiaEhQuarentaPorCentoDaLotacao() {
        assertThat(Show.cotaMeiaPara(60_000)).isEqualTo(24_000);
    }

    @Test
    void calculaOsLugaresDeUmaFilaSemConsultarAGrade() {
        assertThat(cadeiraInferior.lugaresDaFila("C-12")).hasSize(30).contains("CI-C-12-18");
        assertThat(cadeiraInferior.lugaresDaFila("C-51")).isEmpty();
        assertThat(cadeiraInferior.lugaresDaFila("Z-1")).isEmpty();
    }

    @Test
    void numeraOsIngressosDePistaEmSequencia() {
        Setor pista = new Setor("PISTA", "turne-horizonte", "Pista", TipoSetor.PISTA, new BigDecimal("380.00"),
                30_000, List.of());
        assertThat(pista.idLugarPista(1)).isEqualTo("PISTA-000001");
    }

    @Test
    void mudancaVaiEVoltaPeloJsonComOEstadoInteiro() {
        Lugar lugar = Lugar.disponivel("CI-C-12-18", "CI", "C-12", 18).reservar("R-1");
        Mudanca mudanca = Mudanca.de(lugar, Instant.parse("2026-12-12T13:00:41.207Z"));

        Mudanca lida = Mudanca.deJson(mudanca.paraJson());

        assertThat(lida.entidade()).isEqualTo(Entidade.LUGAR);
        assertThat(lida.versao()).isEqualTo(2);
        assertThat(lida.estadoComo(Lugar.class)).isEqualTo(lugar);
    }
}
