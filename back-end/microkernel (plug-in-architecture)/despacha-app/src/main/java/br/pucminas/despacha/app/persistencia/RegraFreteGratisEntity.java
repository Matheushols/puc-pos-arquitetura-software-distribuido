package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "regra_frete_gratis")
class RegraFreteGratisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long lojaId;
    private BigDecimal valorMinimo;
    @Enumerated(EnumType.STRING)
    private ModalidadeGratis modalidade;
    private boolean ativa;

    protected RegraFreteGratisEntity() {
    }

    RegraFreteGratisEntity(long lojaId) {
        this.lojaId = lojaId;
    }

    void atualizar(RegraFreteGratis regra) {
        valorMinimo = regra.valorMinimo();
        modalidade = regra.modalidade();
        ativa = regra.ativa();
    }

    RegraFreteGratis paraDominio() {
        return new RegraFreteGratis(valorMinimo, modalidade, ativa);
    }
}
