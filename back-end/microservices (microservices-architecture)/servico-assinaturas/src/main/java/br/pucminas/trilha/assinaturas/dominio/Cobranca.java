package br.pucminas.trilha.assinaturas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * One charge at the payment gateway. {@code idGateway} is unique: a repeated webhook finds the charge already decided
 * and changes nothing (section 18).
 */
public final class Cobranca {

    /** Fee of the payment method (RN15). Recorded per charge; Repasses applies it to its own totals. */
    public static final BigDecimal TAXA_DO_MEIO_DE_PAGAMENTO = new BigDecimal("0.04");

    private final UUID id;
    private final UUID assinaturaId;
    private final UUID compraId;
    private final TipoCobranca tipo;
    private final BigDecimal valor;
    private final String idGateway;
    private StatusCobranca status;
    private final Instant criadaEm;
    private Instant decididaEm;

    public Cobranca(UUID id, UUID assinaturaId, UUID compraId, TipoCobranca tipo, BigDecimal valor, String idGateway,
                    StatusCobranca status, Instant criadaEm, Instant decididaEm) {
        this.id = id;
        this.assinaturaId = assinaturaId;
        this.compraId = compraId;
        this.tipo = tipo;
        this.valor = valor;
        this.idGateway = idGateway;
        this.status = status;
        this.criadaEm = criadaEm;
        this.decididaEm = decididaEm;
    }

    public static Cobranca daAssinatura(UUID id, Assinatura assinatura, TipoCobranca tipo, String idGateway,
                                        Instant agora) {
        return new Cobranca(id, assinatura.id(), null, tipo, assinatura.valor(), idGateway, StatusCobranca.PENDENTE,
                agora, null);
    }

    public static Cobranca daCompra(UUID id, CompraAvulsa compra, String idGateway, Instant agora) {
        return new Cobranca(id, null, compra.id(), TipoCobranca.AVULSA, compra.valor(), idGateway,
                StatusCobranca.PENDENTE, agora, null);
    }

    /** @return false if the charge had already been decided: a repeated webhook has no effect */
    public boolean decidir(boolean aprovada, Instant agora) {
        if (status != StatusCobranca.PENDENTE) {
            return false;
        }
        status = aprovada ? StatusCobranca.APROVADA : StatusCobranca.RECUSADA;
        decididaEm = agora;
        return true;
    }

    public void estornar() {
        status = StatusCobranca.ESTORNADA;
    }

    public BigDecimal taxa() {
        return valor.multiply(TAXA_DO_MEIO_DE_PAGAMENTO).setScale(2, RoundingMode.HALF_UP);
    }

    public UUID id() {
        return id;
    }

    public UUID assinaturaId() {
        return assinaturaId;
    }

    public UUID compraId() {
        return compraId;
    }

    public TipoCobranca tipo() {
        return tipo;
    }

    public BigDecimal valor() {
        return valor;
    }

    public String idGateway() {
        return idGateway;
    }

    public StatusCobranca status() {
        return status;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant decididaEm() {
        return decididaEm;
    }
}
