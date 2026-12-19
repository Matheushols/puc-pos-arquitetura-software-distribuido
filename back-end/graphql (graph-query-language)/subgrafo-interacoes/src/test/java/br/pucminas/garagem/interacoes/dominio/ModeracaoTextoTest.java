package br.pucminas.garagem.interacoes.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModeracaoTextoTest {

    private final ModeracaoTexto moderacao = new ModeracaoTexto(Set.of("ladrao", "golpe"));

    /** RN11. */
    @ParameterizedTest
    @ValueSource(strings = {"me liga 31 99999-0000", "(31) 99999 0000", "99999-0000", "3 1 9 9 9 9 9 0 0 0 0",
        "+55 31 3555-0101", "3555-0101", "larissa@exemplo.com", "larissa (at) exemplo.com.br", "Isto é golpe!",
        "LADRÃO", "   "})
    void recusa(String texto) {
        assertThat(moderacao.avaliar("texto", texto)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Aceita R$ 65.500,00 à vista?", "É modelo 2021-2022?", "Está com 38000 km, ano 2022?",
        "Final da placa 7?", "Aceita golpear o preço?", "Baixa de 68.900 para 66.900?"})
    void aceita(String texto) {
        assertThat(moderacao.avaliar("texto", texto)).isEmpty();
    }
}
