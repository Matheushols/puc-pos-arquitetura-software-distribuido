package br.pucminas.trilha.plataforma.http;

/** The token a service presents in its own calls (section 19.2: internal calls do not reuse the user's token). */
@FunctionalInterface
public interface FornecedorDeToken {

    String token();
}
