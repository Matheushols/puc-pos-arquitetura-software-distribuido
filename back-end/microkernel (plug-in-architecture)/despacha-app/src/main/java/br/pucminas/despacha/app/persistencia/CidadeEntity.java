package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.cep.CidadeCep;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "cidade")
class CidadeEntity {

    @Id
    private Long id;
    private String nome;
    private String uf;
    private boolean capital;
    private BigDecimal latitude;
    private BigDecimal longitude;

    protected CidadeEntity() {
    }

    String nome() {
        return nome;
    }

    String uf() {
        return uf;
    }

    CidadeCep paraDominio() {
        return new CidadeCep(nome, uf, capital, latitude, longitude);
    }
}
