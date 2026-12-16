package br.pucminas.bloco.entidades;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateioTest {

    private static final PoliticaFundo DEZ_POR_CENTO = new PoliticaFundo(BigDecimal.TEN);

    @Test
    void t03RateioDeDezembroDoIpeAmarelo() {
        List<Unidade> unidades = Exemplo.unidadesDoIpe();

        Rateio rateio = Rateio.calcular(Exemplo.DEZEMBRO, Exemplo.despesasDeDezembro(), unidades, DEZ_POR_CENTO);

        assertThat(rateio.despesasOrdinarias()).isEqualTo(Dinheiro.de("18600.00"));
        assertThat(rateio.fundoReserva()).isEqualTo(Dinheiro.de("1860.00"));
        assertThat(rateio.total()).isEqualTo(Dinheiro.de("20460.00"));
        assertThat(cotaDe(rateio, unidades, "101")).isEqualTo(Dinheiro.de("730.72"));
        assertThat(cotaDe(rateio, unidades, "1201")).isEqualTo(Dinheiro.de("1461.43"));
        assertThat(Dinheiro.somar(rateio.cotas().stream().map(Cota::valor))).isEqualTo(Dinheiro.de("20460.12"));
        assertThat(rateio.sobraParaFundo()).isEqualTo(Dinheiro.de("0.12"));
    }

    @Test
    void t04TotalQueDivideExatoNaoDeixaSobra() {
        // 25.480,00 + 10% = 28.028,00, and 28.028,00 / 28 = 1.001,00 exactly.
        List<Despesa> despesas = List.of(Exemplo.despesa(Categoria.PORTARIA, "25480.00"));
        List<Unidade> unidades = Exemplo.unidadesDoIpe();

        Rateio rateio = Rateio.calcular(Exemplo.DEZEMBRO, despesas, unidades, DEZ_POR_CENTO);

        assertThat(cotaDe(rateio, unidades, "101")).isEqualTo(Dinheiro.de("1001.00"));
        assertThat(cotaDe(rateio, unidades, "1201")).isEqualTo(Dinheiro.de("2002.00"));
        assertThat(rateio.sobraParaFundo()).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    void unidadesIguaisPagamIgualENuncaFaltaDinheiro() {
        List<Unidade> unidades = Exemplo.unidadesDoIpe();

        Rateio rateio = Rateio.calcular(Exemplo.DEZEMBRO, Exemplo.despesasDeDezembro(), unidades, DEZ_POR_CENTO);

        assertThat(rateio.cotas().subList(0, 20)).extracting(Cota::valor).containsOnly(Dinheiro.de("730.72"));
        assertThat(rateio.sobraParaFundo().valor().signum()).isNotNegative();
    }

    @Test
    void rateioComFracoesQueNaoSomamUmEhRecusado() {
        List<Unidade> unidades = Exemplo.unidadesDoIpe().subList(1, 24);

        assertThatThrownBy(() -> Rateio.calcular(Exemplo.DEZEMBRO, Exemplo.despesasDeDezembro(), unidades,
                DEZ_POR_CENTO)).isInstanceOf(FracoesInvalidas.class);
    }

    private static Dinheiro cotaDe(Rateio rateio, List<Unidade> unidades, String identificacao) {
        UnidadeId id = unidades.stream().filter(u -> u.identificacao().equals(identificacao)).findFirst()
                .orElseThrow().id();
        return rateio.cotas().stream().filter(c -> c.unidade().equals(id)).findFirst().orElseThrow().valor();
    }
}
