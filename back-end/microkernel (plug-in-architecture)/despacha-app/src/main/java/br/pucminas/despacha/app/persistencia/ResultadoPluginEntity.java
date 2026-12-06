package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.ResultadoPlugin;
import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "resultado_plugin")
class ResultadoPluginEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "cotacao_id")
    private CotacaoEntity cotacao;
    private String pluginId;
    @Enumerated(EnumType.STRING)
    private StatusResultado status;
    private String motivo;
    private int duracaoMs;

    protected ResultadoPluginEntity() {
    }

    static ResultadoPluginEntity de(ResultadoPlugin resultado, CotacaoEntity cotacao) {
        ResultadoPluginEntity entidade = new ResultadoPluginEntity();
        entidade.cotacao = cotacao;
        entidade.pluginId = resultado.pluginId();
        entidade.status = resultado.status();
        entidade.motivo = resultado.motivo();
        entidade.duracaoMs = (int) Math.min(Integer.MAX_VALUE, resultado.duracaoMs());
        return entidade;
    }

    Long id() {
        return id;
    }

    ResultadoPlugin paraDominio() {
        return new ResultadoPlugin(pluginId, status, motivo, duracaoMs);
    }
}
