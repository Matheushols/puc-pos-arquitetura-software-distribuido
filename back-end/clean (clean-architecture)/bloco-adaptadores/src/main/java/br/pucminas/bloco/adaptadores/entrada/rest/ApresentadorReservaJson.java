package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro;
import br.pucminas.bloco.casosdeuso.reserva.RespostaReserva;
import br.pucminas.bloco.casosdeuso.reserva.SaidaReserva;
import br.pucminas.bloco.entidades.AreaComum;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.areaJaReservada;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.areaReservada;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.diaMes;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.moeda;

/** Section 15.5: 201 for the first family, 409 with the nearest free days for the second. */
public class ApresentadorReservaJson extends ApresentadorJson implements SaidaReserva {

    record ReservaJson(String id, String unidade, String area, LocalDate dia, String status, BigDecimal taxa,
                       String mensagem) {
    }

    @Override
    public void apresentar(RespostaReserva r) {
        responder(HttpStatus.CREATED, new ReservaJson(r.id().toString(), r.unidade(), r.area().name(), r.dia(),
                r.status().name(), valor(r.taxa()), areaReservada(r.area()) + " para " + diaMes(r.dia())
                + ". Taxa de " + moeda(r.taxa()) + " no próximo boleto"));
    }

    @Override
    public void areaIndisponivel(AreaComum area, LocalDate dia, List<LocalDate> datasLivres) {
        String sugestao = datasLivres.isEmpty() ? "Não há datas livres próximas"
                : "Datas livres próximas: " + datasLivres.stream().map(FormatoBrasileiro::diaMes)
                .collect(Collectors.joining(", "));
        responder(Problemas.de(HttpStatus.CONFLICT, "area-indisponivel",
                areaJaReservada(area) + " em " + diaMes(dia) + ". " + sugestao,
                Map.of("datasLivres", datasLivres)));
    }

    @Override
    public void antecedenciaInvalida(int minimaDias, int maximaDias) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "antecedencia-invalida",
                "Reservas são feitas com " + minimaDias + " a " + maximaDias + " dias de antecedência");
    }

    @Override
    public void limiteMensalAtingido(AreaComum area, YearMonth mes) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "limite-mensal-atingido",
                "A unidade já tem uma reserva de " + area.nome().toLowerCase() + " em " + mes);
    }
}
