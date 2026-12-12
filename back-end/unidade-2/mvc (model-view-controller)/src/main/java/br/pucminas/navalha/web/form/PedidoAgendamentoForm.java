package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.DadosCliente;
import br.pucminas.navalha.modelo.dados.PedidoAgendamento;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Section 10.4: what arrives from the confirmation form, checked for format only. It has only the allowed fields,
 * so a request with {@code status=CONCLUIDO} sets nothing (section 18, mass assignment).
 */
public class PedidoAgendamentoForm {

    @NotNull
    private Long servico;

    private String prof = ParametroProfissional.QUALQUER;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime inicio;

    @NotBlank(message = "Informe o seu nome.")
    @Size(min = 2, max = 80, message = "O nome precisa ter de 2 a 80 caracteres.")
    private String nome;

    @NotBlank(message = "Informe o seu e-mail.")
    @Email(message = "Informe um e-mail válido.")
    @Size(max = 160, message = "O e-mail pode ter até 160 caracteres.")
    private String email;

    @NotBlank(message = "Informe o seu telefone.")
    @Pattern(regexp = "^\\D*(\\d\\D*){10,11}$", message = "Informe o telefone com DDD, 10 ou 11 dígitos.")
    private String telefone;

    public PedidoAgendamento paraPedido(String slug) {
        return new PedidoAgendamento(slug, servico, ParametroProfissional.paraId(prof), inicio,
                new DadosCliente(nome, email, telefone));
    }

    public Long getServico() {
        return servico;
    }

    public void setServico(Long servico) {
        this.servico = servico;
    }

    public String getProf() {
        return prof;
    }

    public void setProf(String prof) {
        this.prof = prof;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public void setInicio(LocalDateTime inicio) {
        this.inicio = inicio;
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
