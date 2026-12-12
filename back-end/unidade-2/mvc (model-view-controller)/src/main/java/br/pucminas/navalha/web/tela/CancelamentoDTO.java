package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.ResumoCancelamento;
import br.pucminas.navalha.modelo.valores.StatusAgendamento;

/** Section 9.1, "Cancelar": the summary and whether it is still free (RN07). */
public record CancelamentoDTO(boolean valido, String token, String salao, String slug, String servico,
                              String profissional, String data, String hora, boolean cancelavel, boolean semCusto,
                              boolean temSinal, String sinal, boolean cancelado, boolean virouFalta) {

    public static CancelamentoDTO de(ResumoCancelamento r) {
        if (!r.valido()) {
            return new CancelamentoDTO(false, r.token(), null, null, null, null, null, null, false, false, false,
                    null, false, false);
        }
        return new CancelamentoDTO(true, r.token(), r.salao(), r.slug(), r.servico(), r.profissional(),
                Formatos.dataLonga(r.inicio().toLocalDate()), Formatos.hora(r.inicio()), r.cancelavel(), r.semCusto(),
                r.sinal().signum() > 0, Formatos.moeda(r.sinal()), r.status() == StatusAgendamento.CANCELADO,
                r.status() == StatusAgendamento.FALTA);
    }
}
