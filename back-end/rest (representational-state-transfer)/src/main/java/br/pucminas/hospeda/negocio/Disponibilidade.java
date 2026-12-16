package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.TipoQuarto;

import java.util.List;

/** RF04: what a hotel has free for a stay, and how much each option costs. */
public record Disponibilidade(String hotelId, Estadia estadia, int adultos, List<Opcao> opcoes) {

    public record Opcao(TipoQuarto tipo, int livres, Preco preco) {
    }
}
