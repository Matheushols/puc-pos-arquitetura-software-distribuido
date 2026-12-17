package br.pucminas.rotaviva.plataforma.seguranca;

import java.util.Arrays;
import java.util.Optional;

import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import io.grpc.Context;

/**
 * Who is calling, resolved by {@link InterceptorDeIdentidade} and available in the call's context.
 *
 * @param interno     a service of the internal network, identified by its certificate (no edge in between)
 * @param certificado common name of the client certificate presented at the edge (tracker, panel)
 * @param papel       role of the bearer token, when there is one
 * @param sujeito     operator name or driver id of the token
 */
public record Chamador(boolean interno, String certificado, Papel papel, String sujeito) {

    public static final Context.Key<Chamador> CHAVE = Context.key("rotaviva.chamador");

    private static final Chamador DESCONHECIDO = new Chamador(false, null, null, null);

    public static Chamador atual() {
        Chamador chamador = CHAVE.get();
        return chamador == null ? DESCONHECIDO : chamador;
    }

    public Optional<String> certificadoDaBorda() {
        return Optional.ofNullable(certificado);
    }

    /** Methods that only the internal services may call, such as AcompanharFrota (section 18). */
    public void exigirInterno() {
        if (!interno) {
            throw ErroRpc.permissaoNegada("metodo interno, nao disponivel pela borda");
        }
    }

    /** Internal services are trusted by their certificate; people need a token with one of the roles. */
    public void exigirPapel(Papel... aceitos) {
        if (interno) {
            return;
        }
        if (papel == null) {
            throw ErroRpc.naoAutenticado("token ausente: envie authorization: Bearer ...");
        }
        if (!Arrays.asList(aceitos).contains(papel)) {
            throw ErroRpc.permissaoNegada("papel " + papel + " nao pode chamar este metodo");
        }
    }

    public boolean tem(Papel umPapel) {
        return papel == umPapel;
    }

    /** Driver id of a MOTORISTA token. */
    public long motoristaId() {
        if (papel != Papel.MOTORISTA) {
            throw ErroRpc.permissaoNegada("so o app do motorista abre o canal");
        }
        return Long.parseLong(sujeito);
    }

    /** Name shown in audit fields (who acknowledged an alert, who sent an order). */
    public String nome() {
        if (sujeito != null) {
            return sujeito;
        }
        return interno ? "servico-interno" : String.valueOf(certificado);
    }
}
