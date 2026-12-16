package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.DiariaReservada;
import br.pucminas.hospeda.negocio.Disponibilidade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Section 17.2: free units and price per room type for a stay. */
public record DisponibilidadeDTO(LocalDate chegada, LocalDate saida, int noites, String moeda,
                                 List<OpcaoDTO> opcoes) {

    public record OpcaoDTO(String tipo, String nome, int livres, List<DiariaDTO> diarias, BigDecimal subtotal,
                           BigDecimal taxaServico, BigDecimal total) {
    }

    public record DiariaDTO(LocalDate noite, BigDecimal tarifa) {

        public static DiariaDTO de(DiariaReservada diaria) {
            return new DiariaDTO(diaria.noite(), diaria.tarifa());
        }
    }

    public static DisponibilidadeDTO de(Disponibilidade disponibilidade) {
        List<OpcaoDTO> opcoes = disponibilidade.opcoes().stream()
                .map(o -> new OpcaoDTO(o.tipo().codigo(), o.tipo().nome(), o.livres(),
                        o.preco().diarias().stream().map(DiariaDTO::de).toList(), o.preco().subtotal(),
                        o.preco().taxaServico(), o.preco().total()))
                .toList();
        return new DisponibilidadeDTO(disponibilidade.estadia().chegada(), disponibilidade.estadia().saida(),
                disponibilidade.estadia().noites(), "BRL", opcoes);
    }
}
