package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.ComissaoProfissional;

import java.util.List;

/** One line of the commission report (section 16.6). */
public record ComissaoDTO(String profissional, List<Long> quantidades, String concluidos, String sinaisRetidos,
                          String base, String percentual, String comissao) {

    public static ComissaoDTO de(ComissaoProfissional c) {
        return new ComissaoDTO(c.profissional(), c.quantidades(), Formatos.moeda(c.concluidos()),
                c.sinaisRetidos().signum() == 0 ? "—" : Formatos.moeda(c.sinaisRetidos()), Formatos.moeda(c.base()),
                Formatos.numero(c.percentual()) + "%", Formatos.moeda(c.comissao()));
    }
}
