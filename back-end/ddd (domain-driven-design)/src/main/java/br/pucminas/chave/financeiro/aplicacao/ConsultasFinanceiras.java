package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import br.pucminas.chave.financeiro.dominio.ContaCaucao;
import br.pucminas.chave.financeiro.dominio.ContasCaucao;
import br.pucminas.chave.financeiro.dominio.ContratoFinanceiro;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.financeiro.dominio.Repasse;
import br.pucminas.chave.financeiro.dominio.Repasses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** What the parties see of the money of their lease (section 20: nobody sees another person's). */
@Service
@Transactional(readOnly = true)
public class ConsultasFinanceiras {

    private final ContratosFinanceiros contratos;
    private final Cobrancas cobrancas;
    private final Repasses repasses;
    private final ContasCaucao contas;

    ConsultasFinanceiras(ContratosFinanceiros contratos, Cobrancas cobrancas, Repasses repasses, ContasCaucao contas) {
        this.contratos = contratos;
        this.cobrancas = cobrancas;
        this.repasses = repasses;
        this.contas = contas;
    }

    public List<Cobranca> cobrancasDoContrato(ContratoId id, PessoaId solicitante) {
        contratoDaParte(id, solicitante);
        return cobrancas.doContrato(id);
    }

    public Cobranca cobranca(CobrancaId id, PessoaId solicitante) {
        Cobranca cobranca = cobrancas.porId(id).orElseThrow(() -> new NaoEncontrado("Cobrança", id));
        contratoDaParte(cobranca.contratoId(), solicitante);
        return cobranca;
    }

    public List<Repasse> repassesDoProprietario(PessoaId proprietario, PessoaId solicitante) {
        if (!proprietario.equals(solicitante)) throw new AcessoNegado("Cada proprietário vê só os seus repasses");
        return repasses.doProprietario(proprietario);
    }

    public ContaCaucao contaDaCaucao(ContratoId id, PessoaId solicitante) {
        contratoDaParte(id, solicitante);
        return contas.porId(id).orElseThrow(() -> new NaoEncontrado("Conta da caução", id));
    }

    private ContratoFinanceiro contratoDaParte(ContratoId id, PessoaId solicitante) {
        ContratoFinanceiro contrato = contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
        contrato.exigirParte(solicitante);
        return contrato;
    }
}
