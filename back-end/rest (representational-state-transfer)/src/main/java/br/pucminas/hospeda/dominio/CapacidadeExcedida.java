package br.pucminas.hospeda.dominio;

public class CapacidadeExcedida extends ExcecaoDeNegocio {

    public CapacidadeExcedida(TipoQuarto tipo, int adultos) {
        super("O tipo %s acomoda até %d adultos; o pedido tem %d."
                .formatted(tipo.codigo(), tipo.capacidadeAdultos(), adultos));
    }
}
