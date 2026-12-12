package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.PaginaSalao;

import java.util.List;

/** Section 9.1, "Página do salão": the salon and its options, ready to show. */
public record PaginaSalaoDTO(String slug, String nome, List<OpcaoDTO> servicos, List<OpcaoDTO> profissionais,
                             String primeiroDia, String ultimoDia) {

    public static PaginaSalaoDTO de(PaginaSalao pagina) {
        return new PaginaSalaoDTO(pagina.slug(), pagina.nome(),
                pagina.servicos().stream()
                        .map(s -> new OpcaoDTO(String.valueOf(s.id()),
                                s.nome() + " (" + s.duracaoMin() + " min, " + Formatos.moeda(s.preco()) + ")"))
                        .toList(),
                pagina.profissionais().stream().map(p -> new OpcaoDTO(String.valueOf(p.id()), p.nome())).toList(),
                pagina.primeiroDia().toString(), pagina.ultimoDia().toString());
    }
}
