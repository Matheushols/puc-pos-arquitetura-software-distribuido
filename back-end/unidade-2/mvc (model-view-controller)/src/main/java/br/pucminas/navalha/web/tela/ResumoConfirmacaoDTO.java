package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.ResumoConfirmacao;

/** Section 9.1, "Formulário de confirmação". */
public record ResumoConfirmacaoDTO(String slug, String salao, String servicoId, String servico, String duracao,
                                   String prof, String profissional, String inicio, String data, String hora,
                                   String preco, String sinalSeExigido, String percentualSinal) {

    public static ResumoConfirmacaoDTO de(ResumoConfirmacao r) {
        return new ResumoConfirmacaoDTO(r.slug(), r.salao(), String.valueOf(r.servicoId()), r.servico(),
                r.duracaoMin() + " min", r.profissionalId() == null ? "qualquer" : String.valueOf(r.profissionalId()),
                r.profissional(), r.inicio().toString(), Formatos.dataLonga(r.inicio().toLocalDate()),
                Formatos.hora(r.inicio()), Formatos.moeda(r.preco()), Formatos.moeda(r.sinalSeExigido()),
                r.percentualSinal() + "%");
    }
}
