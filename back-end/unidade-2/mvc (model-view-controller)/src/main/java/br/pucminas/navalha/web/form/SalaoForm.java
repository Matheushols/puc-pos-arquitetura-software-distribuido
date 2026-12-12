package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.DadosSalao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** RF01: the salon, the address of its public page and its time zone. */
public class SalaoForm {

    @NotBlank(message = "Informe o nome do salão.")
    @Size(max = 120, message = "O nome pode ter até 120 caracteres.")
    private String nome;

    @NotBlank(message = "Informe o endereço.")
    @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "Use letras minúsculas, números e hífens.")
    @Size(min = 3, max = 40, message = "O endereço precisa ter de 3 a 40 caracteres.")
    private String slug;

    @NotBlank(message = "Informe o fuso horário.")
    private String fuso;

    @NotNull(message = "Informe a antecedência mínima.")
    @Min(value = 0, message = "A antecedência não pode ser negativa.")
    @Max(value = 1440, message = "A antecedência máxima é de 1440 minutos.")
    private Integer antecedenciaMinimaMin;

    @NotNull(message = "Informe a janela de agendamento.")
    @Min(value = 1, message = "A janela mínima é de 1 dia.")
    @Max(value = 365, message = "A janela máxima é de 365 dias.")
    private Integer janelaDias;

    public static SalaoForm de(DadosSalao dados) {
        SalaoForm form = new SalaoForm();
        form.nome = dados.nome();
        form.slug = dados.slug();
        form.fuso = dados.fuso();
        form.antecedenciaMinimaMin = dados.antecedenciaMinimaMin();
        form.janelaDias = dados.janelaDias();
        return form;
    }

    public DadosSalao paraDados() {
        return new DadosSalao(nome.strip(), slug, fuso.strip(), antecedenciaMinimaMin, janelaDias);
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getFuso() {
        return fuso;
    }

    public void setFuso(String fuso) {
        this.fuso = fuso;
    }

    public Integer getAntecedenciaMinimaMin() {
        return antecedenciaMinimaMin;
    }

    public void setAntecedenciaMinimaMin(Integer antecedenciaMinimaMin) {
        this.antecedenciaMinimaMin = antecedenciaMinimaMin;
    }

    public Integer getJanelaDias() {
        return janelaDias;
    }

    public void setJanelaDias(Integer janelaDias) {
        this.janelaDias = janelaDias;
    }
}
