package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Loja;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "loja")
class LojaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nome;
    private String cnpj;
    private String cepOrigem;

    protected LojaEntity() {
    }

    static LojaEntity de(Loja loja) {
        LojaEntity entidade = new LojaEntity();
        entidade.id = loja.id();
        entidade.nome = loja.nome();
        entidade.cnpj = loja.cnpj();
        entidade.cepOrigem = loja.cepOrigem();
        return entidade;
    }

    Loja paraDominio() {
        return new Loja(id, nome, cnpj, cepOrigem);
    }
}
