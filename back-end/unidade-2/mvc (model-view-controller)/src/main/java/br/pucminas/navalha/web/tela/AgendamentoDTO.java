package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.ResumoAgendamento;

/** Section 9.1, "Pagar sinal" and "Confirmado". */
public record AgendamentoDTO(long id, String slug, String salao, String servico, String profissional, String cliente,
                             String email, String data, String hora, String preco, boolean temSinal, String sinal,
                             String aPagarNoSalao, boolean aguardaSinal, boolean confirmado, String prazoSinal,
                             String idPix, String statusRotulo) {

    public static AgendamentoDTO de(ResumoAgendamento r) {
        return new AgendamentoDTO(r.id(), r.slug(), r.salao(), r.servico(), r.profissional(), r.cliente(), r.email(),
                Formatos.dataLonga(r.inicio().toLocalDate()), Formatos.hora(r.inicio()), Formatos.moeda(r.preco()),
                r.sinal().signum() > 0, Formatos.moeda(r.sinal()), Formatos.moeda(r.aPagarNoSalao()),
                r.aguardaSinal(), r.status().name().equals("CONFIRMADO"),
                r.prazoDoSinal() == null ? null : Formatos.hora(r.prazoDoSinal()), r.idPix(),
                Rotulos.status(r.status()));
    }
}
