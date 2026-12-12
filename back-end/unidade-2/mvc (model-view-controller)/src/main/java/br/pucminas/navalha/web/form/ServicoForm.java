package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.DadosServico;
import br.pucminas.navalha.modelo.dados.ServicoCadastrado;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** RF02. */
public class ServicoForm {

    @NotBlank(message = "Informe o nome do serviço.")
    @Size(max = 80, message = "O nome pode ter até 80 caracteres.")
    private String nome;

    @NotNull(message = "Informe a duração.")
    @Min(value = 10, message = "A duração mínima é 10 minutos.")
    @Max(value = 480, message = "A duração máxima é 480 minutos.")
    private Integer duracaoMin;

    @NotNull(message = "Informe o preço.")
    @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.")
    @Digits(integer = 8, fraction = 2, message = "Use no máximo duas casas decimais.")
    private BigDecimal preco;

    private boolean ativo = true;

    public static ServicoForm de(ServicoCadastrado s) {
        ServicoForm form = new ServicoForm();
        form.nome = s.nome();
        form.duracaoMin = s.duracaoMin();
        form.preco = s.preco();
        form.ativo = s.ativo();
        return form;
    }

    /** RN01: services last a multiple of the 10-minute grid. */
    @AssertTrue(message = "A duração precisa ser múltipla de 10 minutos.")
    public boolean isDuracaoNaGrade() {
        return duracaoMin == null || duracaoMin % 10 == 0;
    }

    public DadosServico paraDados() {
        return new DadosServico(nome.strip(), duracaoMin, preco, ativo);
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Integer getDuracaoMin() {
        return duracaoMin;
    }

    public void setDuracaoMin(Integer duracaoMin) {
        this.duracaoMin = duracaoMin;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        this.preco = preco;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
