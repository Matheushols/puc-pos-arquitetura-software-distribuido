package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoliticaAnaliseInquilinoTest {

    private static final Dinheiro ALUGUEL = Dinheiro.de("2800.00");
    private static final Cpf CARLA = new Cpf("529.982.247-25");
    private static final Cpf IRMAO = new Cpf("111.444.777-35");
    private static final Instant AGORA = Instant.parse("2027-01-06T12:00:00Z");

    private final PoliticaAnaliseInquilino politica = new PoliticaAnaliseInquilino(3);

    private AnaliseInquilino analisar(Renda... rendas) {
        return politica.analisar(PropostaId.novo(), ALUGUEL, List.of(rendas), Pessoas.CARLA, AGORA);
    }

    @Test
    void rendaDaCarlaEhAprovada() {
        AnaliseInquilino analise = analisar(new Renda(TitularDaRenda.INQUILINO, CARLA, Dinheiro.de("9500.00")));

        assertThat(analise.rendaTotal()).isEqualTo(Dinheiro.de("9500.00"));
    }

    @Test
    void t04RendaUmCentavoAbaixoDeTresAlugueisEhRecusada() {
        assertThatThrownBy(() -> analisar(new Renda(TitularDaRenda.INQUILINO, CARLA, Dinheiro.de("8399.99"))))
                .isInstanceOf(RendaInsuficiente.class);
    }

    @Test
    void somaComUmCorresponsavel() {
        AnaliseInquilino analise = analisar(
                new Renda(TitularDaRenda.INQUILINO, CARLA, Dinheiro.de("5000.00")),
                new Renda(TitularDaRenda.CORRESPONSAVEL, IRMAO, Dinheiro.de("3400.00")));

        assertThat(analise.rendaTotal()).isEqualTo(Dinheiro.de("8400.00"));
    }

    @Test
    void naoSomaDoisCorresponsaveis() {
        assertThatThrownBy(() -> analisar(
                new Renda(TitularDaRenda.INQUILINO, CARLA, Dinheiro.de("3000.00")),
                new Renda(TitularDaRenda.CORRESPONSAVEL, IRMAO, Dinheiro.de("3000.00")),
                new Renda(TitularDaRenda.CORRESPONSAVEL, IRMAO, Dinheiro.de("3000.00"))))
                .isInstanceOf(CorresponsaveisDemais.class);
    }

    @Test
    void rendasSaoApagadasNoventaDiasDepoisDaDecisao() {
        AnaliseInquilino analise = analisar(new Renda(TitularDaRenda.INQUILINO, CARLA, Dinheiro.de("9500.00")));

        assertThat(analise.apagarRendasSeVencidas(AGORA.plus(Duration.ofDays(89)))).isFalse();
        assertThat(analise.apagarRendasSeVencidas(AGORA.plus(Duration.ofDays(90)))).isTrue();
        assertThat(analise.rendas()).isEmpty();
        assertThat(analise.rendaTotal()).isEqualTo(Dinheiro.de("9500.00"));
    }
}
