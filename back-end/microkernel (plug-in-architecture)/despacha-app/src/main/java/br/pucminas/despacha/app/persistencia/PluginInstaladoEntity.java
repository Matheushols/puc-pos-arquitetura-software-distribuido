package br.pucminas.despacha.app.persistencia;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Mirror of the in-memory registry, so active plugins and results can reference a plugin by foreign key. */
@Entity
@Table(name = "plugin_instalado")
class PluginInstaladoEntity {

    @Id
    private String id;
    private String nome;
    private String versao;
    private String versaoContrato;
    private Instant carregadoEm;

    protected PluginInstaladoEntity() {
    }

    PluginInstaladoEntity(String id, String nome, String versao, String versaoContrato, Instant carregadoEm) {
        this.id = id;
        this.nome = nome;
        this.versao = versao;
        this.versaoContrato = versaoContrato;
        this.carregadoEm = carregadoEm;
    }
}
