package br.pucminas.volta.antifraude.dominio.regras;

import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.dominio.Historico;

import java.util.Optional;

/** One automatic rule of RN08. It returns its own name when it fires. */
public interface RegraFraude {

    Optional<String> avaliar(CompraEmAvaliacao compra, Historico historico);
}
