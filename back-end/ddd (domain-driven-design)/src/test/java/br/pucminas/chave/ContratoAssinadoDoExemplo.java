package br.pucminas.chave;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The event of section 18.4, as Locação publishes it when Carla signs. */
final class ContratoAssinadoDoExemplo {

    private ContratoAssinadoDoExemplo() {
    }

    static ContratoAssinado para(AnuncioId anuncio) {
        return new ContratoAssinado(ContratoId.novo(), anuncio, Pessoas.ANTONIO, Pessoas.CARLA,
                LocalDate.of(2027, 1, 15), LocalDate.of(2029, 7, 14), Dinheiro.de("2800.00"), 10,
                BigDecimal.TEN, BigDecimal.ONE, "CAUCAO", Dinheiro.de("5600.00"),
                TesteDeIntegracao.em("2027-01-12T14:00"));
    }
}
