package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.JornadaDia;
import br.pucminas.navalha.modelo.dados.JornadaSemana;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;

/** RF04: the seven days of the week, each worked or off, with an optional pause. */
public class JornadaForm {

    @Valid
    private List<Dia> dias = new ArrayList<>();

    public static JornadaForm de(JornadaSemana semana) {
        JornadaForm form = new JornadaForm();
        for (JornadaDia d : semana.dias()) {
            Dia dia = new Dia();
            dia.dia = d.dia();
            dia.trabalha = d.trabalha();
            dia.inicio = d.inicio();
            dia.fim = d.fim();
            dia.pausaInicio = d.pausaInicio();
            dia.pausaFim = d.pausaFim();
            form.dias.add(dia);
        }
        return form;
    }

    public List<JornadaDia> paraDados() {
        return dias.stream()
                .map(d -> d.trabalha
                        ? new JornadaDia(d.dia, d.inicio, d.fim, d.pausaInicio, d.pausaFim)
                        : new JornadaDia(d.dia, null, null, null, null))
                .toList();
    }

    public List<Dia> getDias() {
        return dias;
    }

    public void setDias(List<Dia> dias) {
        this.dias = dias;
    }

    public static class Dia {

        private DayOfWeek dia;
        private boolean trabalha;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime inicio;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime fim;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime pausaInicio;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime pausaFim;

        @AssertTrue(message = "Informe o início e o fim da jornada.")
        public boolean isHorarioCompleto() {
            return !trabalha || (inicio != null && fim != null);
        }

        public String getNome() {
            return dia.getDisplayName(TextStyle.FULL, java.util.Locale.of("pt", "BR"));
        }

        public DayOfWeek getDia() {
            return dia;
        }

        public void setDia(DayOfWeek dia) {
            this.dia = dia;
        }

        public boolean isTrabalha() {
            return trabalha;
        }

        public void setTrabalha(boolean trabalha) {
            this.trabalha = trabalha;
        }

        public LocalTime getInicio() {
            return inicio;
        }

        public void setInicio(LocalTime inicio) {
            this.inicio = inicio;
        }

        public LocalTime getFim() {
            return fim;
        }

        public void setFim(LocalTime fim) {
            this.fim = fim;
        }

        public LocalTime getPausaInicio() {
            return pausaInicio;
        }

        public void setPausaInicio(LocalTime pausaInicio) {
            this.pausaInicio = pausaInicio;
        }

        public LocalTime getPausaFim() {
            return pausaFim;
        }

        public void setPausaFim(LocalTime pausaFim) {
            this.pausaFim = pausaFim;
        }
    }
}
