package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.linguagem.locacao.AluguelReajustado;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.contrato.PercentualAcumulado;
import br.pucminas.chave.locacao.dominio.portas.FonteIndices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * RF10 and section 18.6: the job finds the leases with a review due, asks the index source for the 12 months
 * before the anniversary and asks each lease to review itself, one lease per transaction.
 */
@Service
public class Reajustes {

    private static final Logger LOG = LoggerFactory.getLogger(Reajustes.class);

    private final Contratos contratos;
    private final FonteIndices fonteIndices;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    Reajustes(Contratos contratos, FonteIndices fonteIndices, ApplicationEventPublisher eventos,
              TransactionTemplate transacao, Clock relogio) {
        this.contratos = contratos;
        this.fonteIndices = fonteIndices;
        this.eventos = eventos;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** AplicarReajustesDoDia. Reviews missed while the job did not run are applied in order. */
    @Scheduled(cron = "0 0 6 * * *", zone = "America/Sao_Paulo")
    public List<AluguelReajustado> aplicarDoDia() {
        LocalDate hoje = LocalDate.now(relogio);
        List<AluguelReajustado> aplicados = new ArrayList<>();
        for (ContratoId id : contratos.vigentesComAniversarioAte(hoje)) {
            try {
                aplicados.addAll(transacao.execute(status -> reajustarAniversariosAte(id, hoje)));
            } catch (RuntimeException e) {
                LOG.warn("Reajuste do contrato {} não aplicado: {}", id, e.getMessage());
            }
        }
        return aplicados;
    }

    /** A review asked by hand for today: the aggregate refuses it if 12 months have not passed. */
    public AluguelReajustado reajustarHoje(ContratoId id) {
        LocalDate hoje = LocalDate.now(relogio);
        return transacao.execute(status -> {
            Contrato contrato = carregar(id);
            return aplicar(contrato, hoje);
        });
    }

    private List<AluguelReajustado> reajustarAniversariosAte(ContratoId id, LocalDate hoje) {
        Contrato contrato = carregar(id);
        List<AluguelReajustado> aplicados = new ArrayList<>();
        while (!contrato.proximoAniversario().isAfter(hoje)) {
            aplicados.add(aplicar(contrato, contrato.proximoAniversario()));
        }
        return aplicados;
    }

    private AluguelReajustado aplicar(Contrato contrato, LocalDate data) {
        PercentualAcumulado percentual = fonteIndices.acumulado12Meses(contrato.indice(),
                YearMonth.from(data).minusMonths(1));
        AluguelReajustado reajustado = contrato.reajustar(data, percentual);
        contratos.salvar(contrato);
        eventos.publishEvent(reajustado);
        return reajustado;
    }

    private Contrato carregar(ContratoId id) {
        return contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
    }
}
