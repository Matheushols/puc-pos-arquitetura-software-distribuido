package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.Analises;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The periodic tasks of Locação: proposals that expired (RN-L02), leases nobody signed, leases reaching their
 * end and income details past their retention (section 20). Each aggregate in its own transaction.
 */
@Service
public class Pendencias {

    public record Resultado(int propostasExpiradas, int contratosCancelados, int contratosEncerrando,
                            int rendasApagadas) {
    }

    private final Propostas propostas;
    private final Contratos contratos;
    private final Analises analises;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    Pendencias(Propostas propostas, Contratos contratos, Analises analises, ApplicationEventPublisher eventos,
               TransactionTemplate transacao, Clock relogio) {
        this.propostas = propostas;
        this.contratos = contratos;
        this.analises = analises;
        this.eventos = eventos;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 */15 * * * *", zone = "America/Sao_Paulo")
    public Resultado executar() {
        Instant agora = relogio.instant();
        LocalDate hoje = LocalDate.now(relogio);
        return new Resultado(expirarPropostas(agora), cancelarContratosSemAssinatura(agora),
                anunciarFimDoPrazo(hoje), apagarRendasVencidas(agora));
    }

    private int expirarPropostas(Instant agora) {
        int expiradas = 0;
        for (var id : propostas.comRodadaVencidaAte(agora)) {
            Boolean expirou = transacao.execute(status -> {
                Proposta proposta = propostas.porId(id).orElseThrow();
                boolean mudou = proposta.expirarSeVencida(agora);
                if (mudou) propostas.salvar(proposta);
                return mudou;
            });
            if (Boolean.TRUE.equals(expirou)) expiradas++;
        }
        return expiradas;
    }

    private int cancelarContratosSemAssinatura(Instant agora) {
        int cancelados = 0;
        for (var id : contratos.aguardandoAssinaturaCriadosAntesDe(agora.minus(Contrato.PRAZO_DE_ASSINATURA))) {
            Boolean cancelou = transacao.execute(status -> {
                Contrato contrato = contratos.porId(id).orElseThrow();
                boolean mudou = contrato.cancelarSeSemAssinaturaNoPrazo(agora);
                if (mudou) contratos.salvar(contrato);
                return mudou;
            });
            if (Boolean.TRUE.equals(cancelou)) cancelados++;
        }
        return cancelados;
    }

    private int anunciarFimDoPrazo(LocalDate hoje) {
        int encerrando = 0;
        for (var id : contratos.vigentesComFimAte(hoje.plusDays(Contrato.DIAS_DE_AVISO_DO_FIM_DO_PRAZO))) {
            Boolean anunciou = transacao.execute(status -> {
                Contrato contrato = contratos.porId(id).orElseThrow();
                var fim = contrato.iniciarEncerramentoSeNoFimDoPrazo(hoje);
                fim.ifPresent(evento -> {
                    contratos.salvar(contrato);
                    eventos.publishEvent(evento);
                });
                return fim.isPresent();
            });
            if (Boolean.TRUE.equals(anunciou)) encerrando++;
        }
        return encerrando;
    }

    private int apagarRendasVencidas(Instant agora) {
        int apagadas = 0;
        for (var id : analises.comRendasDecididasAntesDe(agora.minus(AnaliseInquilino.RETENCAO_DAS_RENDAS))) {
            Boolean apagou = transacao.execute(status -> {
                AnaliseInquilino analise = analises.daProposta(id).orElseThrow();
                boolean mudou = analise.apagarRendasSeVencidas(agora);
                if (mudou) analises.salvar(analise);
                return mudou;
            });
            if (Boolean.TRUE.equals(apagou)) apagadas++;
        }
        return apagadas;
    }
}
