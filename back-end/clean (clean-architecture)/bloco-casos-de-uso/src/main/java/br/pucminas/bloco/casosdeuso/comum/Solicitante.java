package br.pucminas.bloco.casosdeuso.comum;

import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Unidade;

import java.util.Objects;

/**
 * Who calls a use case, as the input adapter identified them. The permission is checked by the use case, so the
 * same rule holds for the API, the command line and the scheduler (section 17).
 *
 * @param condominio the condominium of a síndico or a condômino; empty for the administrator and the scheduler,
 *                   who act on every condominium
 * @param unidade    the identification of the unit of a condômino ("302")
 */
public record Solicitante(String login, Papel papel, CondominioId condominio, String unidade) {

    public Solicitante {
        Objects.requireNonNull(login, "login");
        Objects.requireNonNull(papel, "papel");
        if ((papel == Papel.SINDICO || papel == Papel.CONDOMINO) && condominio == null) {
            throw new IllegalArgumentException(papel + " precisa de um condomínio");
        }
        if (papel == Papel.CONDOMINO && unidade == null) {
            throw new IllegalArgumentException("condômino precisa de uma unidade");
        }
    }

    public static Solicitante agendador() {
        return new Solicitante("agendador", Papel.SISTEMA, null, null);
    }

    /** Síndico of this condominium, the administrator or the scheduler. */
    public boolean gere(CondominioId alvo) {
        return switch (papel) {
            case ADMINISTRADORA, SISTEMA -> true;
            case SINDICO -> condominio.equals(alvo);
            case CONDOMINO -> false;
        };
    }

    /** Manages the condominium or lives in it. */
    public boolean participaDe(CondominioId alvo) {
        return gere(alvo) || (papel == Papel.CONDOMINO && condominio.equals(alvo));
    }

    /** Manages the condominium of the unit or lives in that very unit. */
    public boolean podeAgirPela(Unidade alvo) {
        return gere(alvo.condominio()) || moraEm(alvo);
    }

    private boolean moraEm(Unidade alvo) {
        return papel == Papel.CONDOMINO && condominio.equals(alvo.condominio())
                && unidade.equals(alvo.identificacao());
    }
}
