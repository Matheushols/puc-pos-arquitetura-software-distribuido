package br.pucminas.volta.engajamento.dominio;

import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * RN14: only the first confirmed purchase of the referred user counts. Once decided, with or without a bonus, it is
 * never decided again (T18, T19).
 */
@Entity
@Table(name = "indicacao")
public class Indicacao {

    @Id
    @Column(name = "indicado_id")
    private UUID indicadoId;
    @Column(name = "indicador_id")
    private UUID indicadorId;
    @Column(name = "bonus_pago")
    private boolean bonusPago;
    @Column(name = "primeira_compra_id")
    private UUID primeiraCompraId;
    @Column(name = "decidida_em")
    private Instant decididaEm;

    protected Indicacao() {
    }

    public Indicacao(UUID indicadoId, UUID indicadorId) {
        this.indicadoId = indicadoId;
        this.indicadorId = indicadorId;
    }

    public record Bonus(BigDecimal minimo, BigDecimal indicador, BigDecimal indicado) {
    }

    public Optional<BonusIndicacaoConcedido> decidir(UUID compraId, BigDecimal valor, Bonus regra, Instant agora) {
        if (decidida()) {
            return Optional.empty();
        }
        primeiraCompraId = compraId;
        decididaEm = agora;
        if (valor.compareTo(regra.minimo()) < 0) {
            return Optional.empty();
        }
        bonusPago = true;
        return Optional.of(new BonusIndicacaoConcedido(indicadorId, indicadoId, regra.indicador(), regra.indicado(),
                compraId));
    }

    public boolean decidida() {
        return primeiraCompraId != null;
    }

    public boolean bonusPago() {
        return bonusPago;
    }

    public UUID indicadorId() {
        return indicadorId;
    }
}
