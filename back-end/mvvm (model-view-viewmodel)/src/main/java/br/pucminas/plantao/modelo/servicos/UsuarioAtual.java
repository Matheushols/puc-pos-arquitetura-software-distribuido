package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.Operador;

/** Who is acting now. The model asks; the security package answers from the signed-in session. */
public interface UsuarioAtual {

    Operador atual();
}
