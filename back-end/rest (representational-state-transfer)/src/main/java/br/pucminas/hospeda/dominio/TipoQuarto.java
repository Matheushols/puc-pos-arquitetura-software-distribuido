package br.pucminas.hospeda.dominio;

public record TipoQuarto(String hotelId, String codigo, String nome, int capacidadeAdultos, int quantidade) {

    public boolean comporta(int adultos) {
        return adultos <= capacidadeAdultos;
    }
}
