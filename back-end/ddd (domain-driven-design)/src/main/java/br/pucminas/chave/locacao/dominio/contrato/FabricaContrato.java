package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.AnalisePendente;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaNaoAceita;
import org.jmolecules.ddd.annotation.Factory;

import java.time.Instant;
import java.util.List;

/**
 * RN-L07: a lease is born only from an accepted proposal, an approved analysis and a valid guarantee, so it is
 * already valid when it exists. It also applies the platform's defaults (penalty and late charges).
 */
@Factory
public class FabricaContrato {

    private final int maximoCaucaoEmAlugueis;
    private final MultaRescisoriaPactuada multaPadrao;
    private final EncargosPactuados encargosPadrao;

    public FabricaContrato(int maximoCaucaoEmAlugueis, MultaRescisoriaPactuada multaPadrao,
                           EncargosPactuados encargosPadrao) {
        this.maximoCaucaoEmAlugueis = maximoCaucaoEmAlugueis;
        this.multaPadrao = multaPadrao;
        this.encargosPadrao = encargosPadrao;
    }

    public Contrato aPartirDe(Proposta proposta, AnaliseInquilino analise, Garantia garantia, Periodo vigencia,
                              IndiceReajuste indice, int diaVencimento, Instant agora) {
        if (!proposta.aceita()) throw new PropostaNaoAceita();
        if (analise == null || !analise.propostaId().equals(proposta.id())) throw new AnalisePendente();
        if (diaVencimento < 1 || diaVencimento > 28) throw new DiaDeVencimentoInvalido(diaVencimento);
        Dinheiro aluguel = proposta.valorAcordado();
        if (garantia instanceof Caucao caucao) {
            Dinheiro maximo = aluguel.vezes(maximoCaucaoEmAlugueis);
            if (caucao.valor().maiorQue(maximo)) throw new CaucaoAcimaDoLimite(caucao.valor(), maximo);   // RN-L06
        }
        return new Contrato(ContratoId.novo(), proposta.id(), proposta.anuncioId(),
                new Partes(proposta.proprietario(), proposta.interessado()), vigencia, aluguel, diaVencimento,
                indice, garantia, multaPadrao, encargosPadrao, List.of(), Contrato.signatariosDe(garantia), agora,
                null, null, null, StatusContrato.AGUARDANDO_ASSINATURA, 0);
    }
}
