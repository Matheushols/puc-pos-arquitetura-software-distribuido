package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioReservas;
import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Reserva;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusReserva;
import br.pucminas.bloco.entidades.UnidadeId;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class RepositorioReservasEmMemoria implements RepositorioReservas {

    private final Map<ReservaId, Reserva> reservas = new LinkedHashMap<>();

    @Override
    public synchronized boolean reservarSeLivre(Reserva reserva) {
        boolean ocupado = confirmadas().anyMatch(r -> r.condominio().equals(reserva.condominio())
                && r.area() == reserva.area() && r.dia().equals(reserva.dia()));
        if (ocupado) return false;
        reservas.put(reserva.id(), reserva);
        return true;
    }

    @Override
    public synchronized Optional<Reserva> porIdParaAtualizar(ReservaId id) {
        return Optional.ofNullable(reservas.get(id));
    }

    @Override
    public synchronized void atualizar(Reserva reserva) {
        reservas.put(reserva.id(), reserva);
    }

    @Override
    public synchronized boolean unidadeJaReservouNoMes(UnidadeId unidade, AreaComum area, YearMonth mes) {
        return confirmadas().anyMatch(r -> r.unidade().equals(unidade) && r.area() == area
                && YearMonth.from(r.dia()).equals(mes));
    }

    @Override
    public synchronized Set<LocalDate> diasOcupados(CondominioId condominio, AreaComum area, LocalDate de,
                                                    LocalDate ate) {
        return confirmadas().filter(r -> r.condominio().equals(condominio) && r.area() == area
                        && !r.dia().isBefore(de) && !r.dia().isAfter(ate))
                .map(Reserva::dia).collect(Collectors.toSet());
    }

    private java.util.stream.Stream<Reserva> confirmadas() {
        return reservas.values().stream().filter(r -> r.status() == StatusReserva.CONFIRMADA);
    }
}
