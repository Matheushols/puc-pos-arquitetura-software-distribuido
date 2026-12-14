package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.locacao.dominio.analise.Analises;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.contrato.FabricaContrato;
import br.pucminas.chave.locacao.dominio.contrato.Garantia;
import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import br.pucminas.chave.locacao.dominio.contrato.PropostaJaTemContrato;
import br.pucminas.chave.locacao.dominio.contrato.Signatario;
import br.pucminas.chave.locacao.dominio.portas.ProvedorAssinatura;
import br.pucminas.chave.locacao.dominio.proposta.Lado;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** RF04 and RF05: choose the guarantee, generate the lease and collect the signatures. */
@Service
public class Contratacao {

    private final Propostas propostas;
    private final Analises analises;
    private final Contratos contratos;
    private final FabricaContrato fabrica;
    private final ProvedorAssinatura provedorAssinatura;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    Contratacao(Propostas propostas, Analises analises, Contratos contratos, FabricaContrato fabrica,
                ProvedorAssinatura provedorAssinatura, ApplicationEventPublisher eventos, Clock relogio) {
        this.propostas = propostas;
        this.analises = analises;
        this.contratos = contratos;
        this.fabrica = fabrica;
        this.provedorAssinatura = provedorAssinatura;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional
    public Contrato gerarContrato(PropostaId propostaId, PessoaId solicitante, Garantia garantia, LocalDate inicio,
                                  int meses, IndiceReajuste indice, int diaVencimento) {
        Proposta proposta = propostas.porId(propostaId).orElseThrow(() -> new NaoEncontrado("Proposta", propostaId));
        if (proposta.ladoDe(solicitante) != Lado.INTERESSADO) {
            throw new AcessoNegado("Quem escolhe a garantia é o inquilino");
        }
        if (contratos.existeParaProposta(propostaId)) throw new PropostaJaTemContrato();
        Contrato contrato = fabrica.aPartirDe(proposta, analises.daProposta(propostaId).orElse(null), garantia,
                Periodo.deMeses(inicio, meses), indice, diaVencimento, relogio.instant());
        contratos.salvar(contrato);
        provedorAssinatura.enviarParaAssinatura(contrato.id(), contrato.assinaturasPendentes());
        return contrato;
    }

    /** Section 11.6: one transaction changes the lease; the other contexts react to ContratoAssinado later. */
    @Transactional
    public void registrarAssinatura(ContratoId contratoId, Signatario signatario) {
        Contrato contrato = contratos.porId(contratoId).orElseThrow(() -> new NaoEncontrado("Contrato", contratoId));
        var assinado = contrato.registrarAssinatura(signatario, relogio.instant());
        contratos.salvar(contrato);
        assinado.ifPresent(eventos::publishEvent);
    }
}
