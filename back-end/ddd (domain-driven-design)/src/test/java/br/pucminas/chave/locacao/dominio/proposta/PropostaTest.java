package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.dominio.anuncio.AnuncioOfertado;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static br.pucminas.chave.TesteDeIntegracao.em;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropostaTest {

    private static final AnuncioOfertado ANUNCIO = new AnuncioOfertado(AnuncioId.novo(), Pessoas.ANTONIO,
            Dinheiro.de("2950.00"), true);
    private static final Instant SEGUNDA = em("2027-01-04T09:00");

    private Proposta propostaDaCarla() {
        return Proposta.abrir(ANUNCIO, Pessoas.CARLA, Dinheiro.de("2700.00"), LocalDate.of(2027, 1, 15), SEGUNDA);
    }

    @Test
    void negociacaoDoExemploTerminaEm2800() {
        Proposta proposta = propostaDaCarla();
        proposta.contrapropor(Lado.PROPRIETARIO, Dinheiro.de("2800.00"), em("2027-01-05T10:00"));

        var aceita = proposta.aceitar(Lado.INTERESSADO, em("2027-01-05T18:00"));

        assertThat(proposta.status()).isEqualTo(StatusProposta.ACEITA);
        assertThat(aceita.valorAcordado()).isEqualTo(Dinheiro.de("2800.00"));
        assertThat(proposta.rodadas()).extracting(RodadaNegociacao::autor)
                .containsExactly(Lado.INTERESSADO, Lado.PROPRIETARIO);
    }

    @Test
    void t02SextaRodadaEhRecusada() {
        Proposta proposta = propostaDaCarla();
        Instant agora = SEGUNDA;
        Lado vez = Lado.PROPRIETARIO;
        for (int rodada = 2; rodada <= 5; rodada++) {
            agora = agora.plus(Duration.ofHours(1));
            proposta.contrapropor(vez, Dinheiro.de("2750.00"), agora);
            vez = vez.outro();
        }
        Lado sexta = vez;
        Instant depois = agora.plus(Duration.ofHours(1));

        assertThatThrownBy(() -> proposta.contrapropor(sexta, Dinheiro.de("2760.00"), depois))
                .isInstanceOf(LimiteDeRodadasAtingido.class);
    }

    @Test
    void t03RespostaQuarentaENoveHorasDepoisExpira() {
        Proposta proposta = propostaDaCarla();

        assertThatThrownBy(() -> proposta.aceitar(Lado.PROPRIETARIO, SEGUNDA.plus(Duration.ofHours(49))))
                .isInstanceOf(PropostaExpirada.class);
    }

    @Test
    void quemFezAOfertaNaoRespondeASiMesmo() {
        Proposta proposta = propostaDaCarla();

        assertThatThrownBy(() -> proposta.aceitar(Lado.INTERESSADO, SEGUNDA.plusSeconds(60)))
                .isInstanceOf(NaoEhSuaVez.class);
    }

    @Test
    void jobExpiraSoDepoisDeQuarentaEOitoHoras() {
        Proposta proposta = propostaDaCarla();

        assertThat(proposta.expirarSeVencida(SEGUNDA.plus(Duration.ofHours(48)))).isFalse();
        assertThat(proposta.expirarSeVencida(SEGUNDA.plus(Duration.ofHours(48)).plusSeconds(1))).isTrue();
        assertThat(proposta.status()).isEqualTo(StatusProposta.EXPIRADA);
    }

    @Test
    void anuncioAlugadoNaoAceitaProposta() {
        var alugado = new AnuncioOfertado(ANUNCIO.anuncioId(), Pessoas.ANTONIO, Dinheiro.de("2950.00"), false);

        assertThatThrownBy(() -> Proposta.abrir(alugado, Pessoas.BRUNO, Dinheiro.de("2900.00"),
                LocalDate.of(2027, 2, 1), SEGUNDA)).isInstanceOf(AnuncioIndisponivelParaPropostas.class);
    }

    @Test
    void proprietarioNaoPropoeNoProprioAnuncio() {
        assertThatThrownBy(() -> Proposta.abrir(ANUNCIO, Pessoas.ANTONIO, Dinheiro.de("2900.00"),
                LocalDate.of(2027, 2, 1), SEGUNDA)).isInstanceOf(PropostaNoProprioAnuncio.class);
    }

    @Test
    void terceiroNaoTemLadoNaNegociacao() {
        assertThatThrownBy(() -> propostaDaCarla().ladoDe(Pessoas.BRUNO)).isInstanceOf(AcessoNegado.class);
    }

    @Test
    void rn03OutraPropostaAceitaEncerraEstaSeAindaEmNegociacao() {
        Proposta proposta = propostaDaCarla();

        proposta.encerrarPorOutraAceita();

        assertThat(proposta.status()).isEqualTo(StatusProposta.ENCERRADA);
    }
}
