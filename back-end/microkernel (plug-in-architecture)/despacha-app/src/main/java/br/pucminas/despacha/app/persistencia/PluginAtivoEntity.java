package br.pucminas.despacha.app.persistencia;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "plugin_ativo")
class PluginAtivoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    long lojaId;
    String pluginId;
    boolean ativo;
    String configuracaoJson;
    Instant ativadoEm;
}
