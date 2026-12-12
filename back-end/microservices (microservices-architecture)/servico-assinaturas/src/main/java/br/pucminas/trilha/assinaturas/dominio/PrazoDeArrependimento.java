package br.pucminas.trilha.assinaturas.dominio;

import br.pucminas.trilha.plataforma.erros.RegraVioladaException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** RN05: right of withdrawal of art. 49 of the CDC, 7 calendar days counted from the day of the contract. */
public final class PrazoDeArrependimento {

    public static final int DIAS = 7;

    private PrazoDeArrependimento() {
    }

    public static boolean dentro(LocalDate contratacao, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(contratacao, hoje);
        return dias >= 0 && dias <= DIAS;
    }

    static void exigir(LocalDate contratacao, LocalDate hoje) {
        if (!dentro(contratacao, hoje)) {
            throw new RegraVioladaException("O reembolso só pode ser pedido em até 7 dias da contratação (RN05).");
        }
    }
}
