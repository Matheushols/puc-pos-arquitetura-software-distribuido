package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.cep.FaixaCep;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "faixa_cep")
class FaixaCepEntity {

    @Id
    private Long id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cidade_id")
    private CidadeEntity cidade;
    private String cepInicio;
    private String cepFim;

    protected FaixaCepEntity() {
    }

    CidadeEntity cidade() {
        return cidade;
    }

    FaixaCep paraDominio() {
        return new FaixaCep(cepInicio, cepFim, cidade.nome() + "/" + cidade.uf());
    }
}
