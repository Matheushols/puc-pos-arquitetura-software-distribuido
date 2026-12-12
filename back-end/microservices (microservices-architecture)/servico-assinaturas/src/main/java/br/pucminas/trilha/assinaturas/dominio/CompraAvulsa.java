package br.pucminas.trilha.assinaturas.dominio;

import br.pucminas.trilha.plataforma.erros.ConflitoException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** RN04: one course bought once, lifetime access. RN05: refundable within 7 days. */
public final class CompraAvulsa {

    private final UUID id;
    private final String alunoId;
    private final String cursoId;
    private final BigDecimal valor;
    private final Instant criadaEm;
    private Instant pagaEm;
    private StatusCompra status;

    public CompraAvulsa(UUID id, String alunoId, String cursoId, BigDecimal valor, Instant criadaEm, Instant pagaEm,
                        StatusCompra status) {
        this.id = id;
        this.alunoId = alunoId;
        this.cursoId = cursoId;
        this.valor = valor;
        this.criadaEm = criadaEm;
        this.pagaEm = pagaEm;
        this.status = status;
    }

    public static CompraAvulsa nova(String alunoId, String cursoId, BigDecimal preco, Instant agora) {
        return new CompraAvulsa(UUID.randomUUID(), alunoId, cursoId, preco, agora, null, StatusCompra.PENDENTE);
    }

    public void confirmar(Instant agora) {
        exigir(StatusCompra.PENDENTE);
        status = StatusCompra.PAGA;
        pagaEm = agora;
    }

    public void recusar() {
        exigir(StatusCompra.PENDENTE);
        status = StatusCompra.RECUSADA;
    }

    public void reembolsar(Instant agora, ZoneId fuso) {
        exigir(StatusCompra.PAGA);
        PrazoDeArrependimento.exigir(LocalDate.ofInstant(pagaEm, fuso), LocalDate.ofInstant(agora, fuso));
        status = StatusCompra.REEMBOLSADA;
    }

    private void exigir(StatusCompra esperado) {
        if (status != esperado) {
            throw new ConflitoException("A compra está " + status + ", não " + esperado + ".");
        }
    }

    public UUID id() {
        return id;
    }

    public String alunoId() {
        return alunoId;
    }

    public String cursoId() {
        return cursoId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant pagaEm() {
        return pagaEm;
    }

    public StatusCompra status() {
        return status;
    }
}
