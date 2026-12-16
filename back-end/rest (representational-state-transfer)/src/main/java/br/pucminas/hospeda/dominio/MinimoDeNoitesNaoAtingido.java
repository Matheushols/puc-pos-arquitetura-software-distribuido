package br.pucminas.hospeda.dominio;

import java.time.format.DateTimeFormatter;

public class MinimoDeNoitesNaoAtingido extends ExcecaoDeNegocio {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final int minimoNoites;

    public MinimoDeNoitesNaoAtingido(RegraMinimoNoites regra, Estadia estadia) {
        super("Estadias que incluem noites entre %s e %s exigem pelo menos %d noites. A estadia pedida tem %d."
                .formatted(regra.inicio().format(DIA_MES), regra.fim().format(DIA_MES), regra.minimo(),
                        estadia.noites()));
        this.minimoNoites = regra.minimo();
    }

    public int minimoNoites() {
        return minimoNoites;
    }
}
