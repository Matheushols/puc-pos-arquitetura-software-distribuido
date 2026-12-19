package br.pucminas.garagem.plataforma.identidade;

import java.util.Set;
import java.util.UUID;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;

/** Who is calling, from the token the gateway verified. A visitor has no user id. */
public record Identidade(UUID usuarioId, Set<String> papeis, UUID vendedorId) {

    public static final Identidade VISITANTE = new Identidade(null, Set.of(), null);

    public static final String LOJISTA = "lojista";
    public static final String MODERADOR = "moderador";

    public boolean logado() {
        return usuarioId != null;
    }

    public boolean temPapel(String papel) {
        return papeis.contains(papel);
    }

    public boolean eOVendedor(UUID vendedor) {
        return vendedorId != null && vendedorId.equals(vendedor);
    }

    public UUID exigirLogin() {
        if (!logado()) {
            throw ErroDeOperacao.semLogin();
        }
        return usuarioId;
    }

    public UUID exigirVendedor() {
        exigirLogin();
        if (vendedorId == null) {
            throw ErroDeOperacao.semPermissao("Apenas vendedores podem fazer isto");
        }
        return vendedorId;
    }

    public void exigirPapel(String papel) {
        exigirLogin();
        if (!temPapel(papel)) {
            throw ErroDeOperacao.semPermissao("Operação restrita ao papel " + papel);
        }
    }
}
