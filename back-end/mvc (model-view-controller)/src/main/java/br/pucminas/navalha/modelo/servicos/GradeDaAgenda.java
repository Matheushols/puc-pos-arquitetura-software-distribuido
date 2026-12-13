package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.modelo.dados.CelulaAgenda;
import br.pucminas.navalha.modelo.dados.ColunaAgenda;
import br.pucminas.navalha.modelo.dados.LinhaAgenda;
import br.pucminas.navalha.modelo.dados.TipoCelula;
import br.pucminas.navalha.modelo.entidades.Agendamento;
import br.pucminas.navalha.modelo.entidades.Bloqueio;
import br.pucminas.navalha.modelo.entidades.Profissional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static br.pucminas.navalha.modelo.servicos.CalculadoraHorarios.GRADE_MINUTOS;

/**
 * Section 9.1: the day's agenda as columns of 10-minute cells. The model decides what each cell is, so the
 * template only paints it.
 */
final class GradeDaAgenda {

    private final LocalDate dia;
    private final ZoneId zona;
    private final Instant agora;

    GradeDaAgenda(LocalDate dia, ZoneId zona, Instant agora) {
        this.dia = dia;
        this.zona = zona;
        this.agora = agora;
    }

    /** The rows go from the earliest journey or booking of the day to the latest one. */
    List<LocalTime> horas(List<Profissional> profissionais, List<Agendamento> agendamentos) {
        List<Integer> limites = new ArrayList<>();
        for (Profissional p : profissionais) {
            ServicoAgenda.jornadaDoDia(p, dia).ifPresent(j -> {
                limites.add(minuto(j.inicio()));
                limites.add(minutoFinal(j.fim()));
            });
        }
        for (Agendamento a : agendamentos) {
            limites.add(minutoNoDia(a.getInicio()));
            limites.add(minutoNoDia(a.getFim()));
        }
        if (limites.isEmpty()) {
            return List.of();
        }
        int primeiro = limites.stream().min(Integer::compare).orElseThrow() / GRADE_MINUTOS * GRADE_MINUTOS;
        int ultimo = limites.stream().max(Integer::compare).orElseThrow();
        return IntStream.iterate(primeiro, m -> m < ultimo, m -> m + GRADE_MINUTOS)
                .mapToObj(m -> LocalTime.ofSecondOfDay(m * 60L))
                .toList();
    }

    ColunaAgenda coluna(Profissional profissional, List<LocalTime> horas, List<Agendamento> agendamentos,
                        List<Bloqueio> bloqueios) {
        Optional<JornadaDoDia> jornada = ServicoAgenda.jornadaDoDia(profissional, dia);
        List<Agendamento> doProfissional = agendamentos.stream()
                .filter(a -> a.getProfissional().getId().equals(profissional.getId())).toList();
        List<Bloqueio> bloqueiosDele = bloqueios.stream()
                .filter(b -> b.getProfissional().getId().equals(profissional.getId())).toList();
        List<CelulaAgenda> celulas = horas.stream()
                .map(h -> celula(h, jornada, doProfissional, bloqueiosDele))
                .toList();
        return new ColunaAgenda(profissional.getId(), profissional.getNome(), jornada.isPresent(), celulas);
    }

    LinhaAgenda linha(Agendamento a) {
        return new LinhaAgenda(a.getId(), LocalTime.ofInstant(a.getInicio(), zona), LocalTime.ofInstant(a.getFim(), zona),
                a.getCliente().primeiroNome(), a.getServico().getNome(), a.getStatus(),
                a.podeMarcarFalta(agora), a.podeConcluir(agora));
    }

    private CelulaAgenda celula(LocalTime hora, Optional<JornadaDoDia> jornada, List<Agendamento> agendamentos,
                                List<Bloqueio> bloqueios) {
        Intervalo fatia = new Intervalo(instante(hora), instante(hora).plusSeconds(GRADE_MINUTOS * 60L));
        List<Agendamento> queCruzam = agendamentos.stream()
                .filter(a -> fatia.cruza(new Intervalo(a.getInicio(), a.getFim()))).toList();
        if (!queCruzam.isEmpty()) {
            List<LinhaAgenda> comecamAqui = queCruzam.stream()
                    .filter(a -> !a.getInicio().isBefore(fatia.inicio()) && a.getInicio().isBefore(fatia.fim()))
                    .map(this::linha).toList();
            return new CelulaAgenda(TipoCelula.OCUPADO, comecamAqui, null);
        }
        Optional<Bloqueio> bloqueio = bloqueios.stream()
                .filter(b -> fatia.cruza(new Intervalo(b.getInicio(), b.getFim()))).findFirst();
        if (bloqueio.isPresent()) {
            return new CelulaAgenda(TipoCelula.BLOQUEIO, List.of(), bloqueio.get().getMotivo());
        }
        return new CelulaAgenda(tipoPelaJornada(hora, jornada), List.of(), null);
    }

    private static TipoCelula tipoPelaJornada(LocalTime hora, Optional<JornadaDoDia> jornada) {
        if (jornada.isEmpty() || minuto(hora) < minuto(jornada.get().inicio())
                || minuto(hora) >= minutoFinal(jornada.get().fim())) {
            return TipoCelula.FORA_DA_JORNADA;
        }
        JornadaDoDia j = jornada.get();
        boolean naPausa = j.temPausa() && minuto(hora) >= minuto(j.pausaInicio()) && minuto(hora) < minuto(j.pausaFim());
        return naPausa ? TipoCelula.PAUSA : TipoCelula.LIVRE;
    }

    private Instant instante(LocalTime hora) {
        return dia.atTime(hora).atZone(zona).toInstant();
    }

    /** Minutes since the start of the day, clamped to the day for bookings that cross midnight. */
    private int minutoNoDia(Instant instante) {
        Instant inicioDoDia = dia.atStartOfDay(zona).toInstant();
        Instant fimDoDia = dia.plusDays(1).atStartOfDay(zona).toInstant();
        Instant limitado = Stream.of(inicioDoDia, instante).max(Instant::compareTo).orElseThrow();
        limitado = Stream.of(fimDoDia, limitado).min(Instant::compareTo).orElseThrow();
        return (int) ((limitado.getEpochSecond() - inicioDoDia.getEpochSecond()) / 60);
    }

    private static int minuto(LocalTime hora) {
        return hora.toSecondOfDay() / 60;
    }

    private static int minutoFinal(LocalTime fim) {
        return fim.equals(LocalTime.MIDNIGHT) ? 24 * 60 : minuto(fim);
    }
}
