package br.pucminas.chave.locacao.dominio.anuncio;

import br.pucminas.chave.comum.AnuncioId;

import java.util.Optional;

/** The local copy of the ads, fed by AnuncioPublicado, AnuncioRetirado and ContratoAssinado. */
public interface AnunciosOfertados {

    Optional<AnuncioOfertado> porId(AnuncioId anuncioId);

    void gravar(AnuncioOfertado anuncio);

    void marcarIndisponivel(AnuncioId anuncioId);
}
