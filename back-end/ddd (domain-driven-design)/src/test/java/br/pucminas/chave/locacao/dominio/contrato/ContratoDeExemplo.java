package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

/** Section 21.3: builds the lease of the example, already in force, for the domain tests. */
public final class ContratoDeExemplo {

    private LocalDate inicio = LocalDate.of(2027, 1, 15);
    private LocalDate fim = LocalDate.of(2029, 7, 14);
    private Dinheiro aluguel = Dinheiro.de("2800.00");
    private int multaDeAlugueis = 3;
    private Garantia garantia = new Caucao(Dinheiro.de("5600.00"));
    private StatusContrato status = StatusContrato.AGUARDANDO_ASSINATURA;

    public static ContratoDeExemplo umContrato() {
        return new ContratoDeExemplo();
    }

    public ContratoDeExemplo vigencia(LocalDate inicio, LocalDate fim) {
        this.inicio = inicio;
        this.fim = fim;
        return this;
    }

    public ContratoDeExemplo aluguel(String valor) {
        this.aluguel = Dinheiro.de(valor);
        return this;
    }

    public ContratoDeExemplo multaDeAlugueis(int alugueis) {
        this.multaDeAlugueis = alugueis;
        return this;
    }

    public ContratoDeExemplo garantia(Garantia garantia) {
        this.garantia = garantia;
        return this;
    }

    public ContratoDeExemplo vigente() {
        this.status = StatusContrato.VIGENTE;
        return this;
    }

    public Contrato build() {
        var pendentes = status == StatusContrato.VIGENTE
                ? EnumSet.noneOf(Signatario.class) : Contrato.signatariosDe(garantia);
        return new Contrato(ContratoId.novo(), PropostaId.novo(), AnuncioId.novo(),
                new Partes(Pessoas.ANTONIO, Pessoas.CARLA), new Periodo(inicio, fim), aluguel, 10,
                IndiceReajuste.IPCA, garantia, new MultaRescisoriaPactuada(multaDeAlugueis),
                new EncargosPactuados(BigDecimal.TEN, BigDecimal.ONE), List.of(), pendentes,
                Instant.parse("2027-01-06T12:00:00Z"), null, null, null, status, 0);
    }
}
