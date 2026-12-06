package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.StatusEnvio;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "envio")
class EnvioEntity {

    /** Reserved from envio_seq before the carrier is called. */
    @Id
    private Long id;
    private long cotacaoId;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "opcao_id")
    private OpcaoFreteEntity opcao;
    private String numeroPedidoLoja;
    private String codigoRastreio;
    private String etiqueta;
    @Enumerated(EnumType.STRING)
    private StatusEnvio status;
    private Instant criadoEm;
    private Instant canceladoEm;

    protected EnvioEntity() {
    }

    static EnvioEntity de(Envio envio, OpcaoFreteEntity opcao) {
        EnvioEntity entidade = new EnvioEntity();
        entidade.id = envio.id();
        entidade.cotacaoId = envio.cotacaoId();
        entidade.opcao = opcao;
        entidade.numeroPedidoLoja = envio.numeroPedidoLoja();
        entidade.codigoRastreio = envio.codigoRastreio();
        entidade.etiqueta = envio.etiqueta();
        entidade.atualizar(envio);
        entidade.criadoEm = envio.criadoEm();
        return entidade;
    }

    void atualizar(Envio envio) {
        status = envio.status();
        canceladoEm = envio.canceladoEm();
    }

    Envio paraDominio() {
        return new Envio(id, cotacaoId, opcao.paraDominio(), numeroPedidoLoja, codigoRastreio, etiqueta, status, criadoEm,
                canceladoEm);
    }
}
