package br.pucminas.chave.locacao.infraestrutura.acl.assinatura;

import br.pucminas.chave.locacao.dominio.contrato.Signatario;

import java.util.Optional;

/** The provider names the parties "locador", "locatario" and "fiador"; the domain says Signatario. */
final class PapelNoProvedor {

    private PapelNoProvedor() {
    }

    static String de(Signatario signatario) {
        return switch (signatario) {
            case PROPRIETARIO -> "locador";
            case INQUILINO -> "locatario";
            case FIADOR -> "fiador";
        };
    }

    static Optional<Signatario> paraSignatario(String papel) {
        return switch (papel == null ? "" : papel.toLowerCase()) {
            case "locador" -> Optional.of(Signatario.PROPRIETARIO);
            case "locatario" -> Optional.of(Signatario.INQUILINO);
            case "fiador" -> Optional.of(Signatario.FIADOR);
            default -> Optional.empty();
        };
    }
}
