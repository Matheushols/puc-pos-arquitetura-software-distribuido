package br.pucminas.bloco.adaptadores.entrada;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;

import java.util.Optional;

/** Who a token belongs to. The directory of tokens is a detail of the outer circle, which implements this. */
public interface AutenticadorDeToken {

    Optional<Solicitante> autenticar(String token);
}
