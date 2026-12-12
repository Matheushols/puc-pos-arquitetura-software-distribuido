package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.dados.DadosProfissional;
import br.pucminas.navalha.modelo.dados.ProfissionalCadastrado;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** RF03. */
public class ProfissionalForm {

    @NotBlank(message = "Informe o nome.")
    @Size(max = 80, message = "O nome pode ter até 80 caracteres.")
    private String nome;

    @NotNull(message = "Informe o percentual de comissão.")
    @DecimalMin(value = "0", message = "O percentual vai de 0 a 100.")
    @DecimalMax(value = "100", message = "O percentual vai de 0 a 100.")
    @Digits(integer = 3, fraction = 2, message = "Use no máximo duas casas decimais.")
    private BigDecimal percentualComissao;

    private boolean ativo = true;

    private Set<Long> servicos = new HashSet<>();

    public static ProfissionalForm de(ProfissionalCadastrado p) {
        ProfissionalForm form = new ProfissionalForm();
        form.nome = p.nome();
        form.percentualComissao = p.percentualComissao();
        form.ativo = p.ativo();
        form.servicos = new HashSet<>(p.servicoIds());
        return form;
    }

    public DadosProfissional paraDados() {
        return new DadosProfissional(nome.strip(), percentualComissao, ativo, Set.copyOf(servicos));
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public BigDecimal getPercentualComissao() {
        return percentualComissao;
    }

    public void setPercentualComissao(BigDecimal percentualComissao) {
        this.percentualComissao = percentualComissao;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Set<Long> getServicos() {
        return servicos;
    }

    public void setServicos(Set<Long> servicos) {
        this.servicos = servicos == null ? new HashSet<>() : servicos;
    }
}
