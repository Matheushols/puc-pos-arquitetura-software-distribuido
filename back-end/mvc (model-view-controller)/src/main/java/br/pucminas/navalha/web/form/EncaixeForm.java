package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.DadosCliente;
import br.pucminas.navalha.modelo.dados.PedidoEncaixe;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/** RF12: the fit-in form of the day's agenda. */
public class EncaixeForm {

    @NotNull(message = "Escolha o profissional.")
    private Long profissional;

    @NotNull(message = "Escolha o serviço.")
    private Long servico;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dia;

    @NotNull(message = "Informe a hora.")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime hora;

    @NotBlank(message = "Informe o nome do cliente.")
    @Size(min = 2, max = 80, message = "O nome precisa ter de 2 a 80 caracteres.")
    private String nome;

    @NotBlank(message = "Informe o e-mail do cliente.")
    @Email(message = "Informe um e-mail válido.")
    private String email;

    @NotBlank(message = "Informe o telefone do cliente.")
    @Pattern(regexp = "^\\D*(\\d\\D*){10,11}$", message = "Informe o telefone com DDD, 10 ou 11 dígitos.")
    private String telefone;

    public PedidoEncaixe paraPedido() {
        return new PedidoEncaixe(profissional, servico, dia.atTime(hora), new DadosCliente(nome, email, telefone));
    }

    public Long getProfissional() {
        return profissional;
    }

    public void setProfissional(Long profissional) {
        this.profissional = profissional;
    }

    public Long getServico() {
        return servico;
    }

    public void setServico(Long servico) {
        this.servico = servico;
    }

    public LocalDate getDia() {
        return dia;
    }

    public void setDia(LocalDate dia) {
        this.dia = dia;
    }

    public LocalTime getHora() {
        return hora;
    }

    public void setHora(LocalTime hora) {
        this.hora = hora;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }
}
