package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.Perfil;
import br.pucminas.navalha.modelo.excecoes.AcessoNegadoException;

/** Who is acting in the panel: the salon, and the professional when the profile is PROFISSIONAL (section 18). */
public record Operador(long salaoId, Long profissionalId, Perfil perfil) {

    public boolean gerente() {
        return perfil == Perfil.GERENTE;
    }

    public void exigirGerente() {
        if (!gerente()) {
            throw new AcessoNegadoException();
        }
    }

    /** A manager sees every professional of the salon; a professional only sees their own agenda. */
    public boolean podeAtuarSobre(long profissional) {
        return gerente() || Long.valueOf(profissional).equals(profissionalId);
    }
}
