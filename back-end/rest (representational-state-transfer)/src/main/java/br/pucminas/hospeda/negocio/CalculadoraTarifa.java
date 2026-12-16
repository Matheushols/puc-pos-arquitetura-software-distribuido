package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.DiariaReservada;
import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.Tarifa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** RN03: the price of a stay is the sum of each night's rate plus the service fee. */
public final class CalculadoraTarifa {

    /** Empty when some night of the stay has no rate yet: that room type is not on sale for the stay. */
    public Optional<Preco> calcular(Estadia estadia, List<Tarifa> tarifas, BigDecimal taxaServicoPct) {
        Map<LocalDate, BigDecimal> porNoite = tarifas.stream()
                .collect(Collectors.toMap(Tarifa::noite, Tarifa::valor, (a, b) -> b));
        List<DiariaReservada> diarias = new ArrayList<>();
        for (LocalDate noite : estadia.listaDeNoites()) {
            BigDecimal valor = porNoite.get(noite);
            if (valor == null) {
                return Optional.empty();
            }
            diarias.add(new DiariaReservada(noite, valor));
        }
        return Optional.of(Preco.de(diarias, taxaServicoPct));
    }
}
