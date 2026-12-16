package br.pucminas.hospeda.dominio;

import java.util.Set;

/** RN07: dates, room type and guests are changed by cancelling and booking again. */
public class AlteracaoNaoPermitida extends ExcecaoDeNegocio {

    private final Set<String> campos;

    public AlteracaoNaoPermitida(Set<String> campos) {
        super("Datas, tipo de quarto e número de adultos não se alteram: cancele e faça uma nova reserva. Campos: "
                + String.join(", ", campos) + ".");
        this.campos = Set.copyOf(campos);
    }

    public Set<String> campos() {
        return campos;
    }
}
