package br.pucminas.chave.locacao.api;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.dominio.contrato.Caucao;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Reajuste;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** The lease as the parties see it. The guarantor's CPF and income are never sent back (section 20). */
record ContratoResposta(ContratoId id, PropostaId propostaId, AnuncioId anuncioId, String proprietario,
                        String inquilino, LocalDate inicio, LocalDate fim, long meses, Dinheiro aluguelInicial,
                        Dinheiro aluguelVigente, int diaVencimento, String indice, GarantiaResposta garantia,
                        int multaRescisoriaEmAlugueis, BigDecimal multaAtrasoPct, BigDecimal jurosMesPct,
                        List<ReajusteResposta> reajustes, List<String> assinaturasPendentes, String status,
                        RescisaoResposta rescisao) {

    record GarantiaResposta(String modalidade, Dinheiro caucao) {
    }

    record ReajusteResposta(LocalDate data, Dinheiro valorAnterior, Dinheiro novoValor, String indice,
                            BigDecimal percentual) {

        static ReajusteResposta de(Reajuste r) {
            return new ReajusteResposta(r.data(), r.valorAnterior(), r.novoValor(), r.indice().name(),
                    r.percentual().valor());
        }
    }

    record RescisaoResposta(LocalDate devolucao, String motivo, Dinheiro multa) {
    }

    static ContratoResposta de(Contrato c) {
        Dinheiro caucao = c.garantia() instanceof Caucao deposito ? deposito.valor() : null;
        return new ContratoResposta(c.id(), c.propostaId(), c.anuncioId(), c.partes().proprietario().toString(),
                c.partes().inquilino().toString(), c.vigencia().inicio(), c.vigencia().fim(), c.vigencia().meses(),
                c.aluguelInicial(), c.aluguelVigente(), c.diaVencimento(), c.indice().name(),
                new GarantiaResposta(c.garantia().modalidade().name(), caucao), c.multa().alugueis(),
                c.encargos().multaPct(), c.encargos().jurosMesPct(),
                c.reajustes().stream().map(ReajusteResposta::de).toList(),
                c.assinaturasPendentes().stream().map(Enum::name).sorted().toList(), c.status().name(),
                c.rescisao().map(r -> new RescisaoResposta(r.devolucao(), r.motivo().name(), r.multa())).orElse(null));
    }
}
