package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.NovoBloqueio;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** RF05: a block in the salon's local time, possibly over several days. */
public class BloqueioForm {

    @NotNull(message = "Escolha o profissional.")
    private Long profissional;

    @NotNull(message = "Informe o início.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime inicio;

    @NotNull(message = "Informe o fim.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fim;

    @NotBlank(message = "Informe o motivo.")
    @Size(max = 120, message = "O motivo pode ter até 120 caracteres.")
    private String motivo;

    public NovoBloqueio paraDados() {
        return new NovoBloqueio(profissional, inicio, fim, motivo.strip());
    }

    public Long getProfissional() {
        return profissional;
    }

    public void setProfissional(Long profissional) {
        this.profissional = profissional;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public void setInicio(LocalDateTime inicio) {
        this.inicio = inicio;
    }

    public LocalDateTime getFim() {
        return fim;
    }

    public void setFim(LocalDateTime fim) {
        this.fim = fim;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
