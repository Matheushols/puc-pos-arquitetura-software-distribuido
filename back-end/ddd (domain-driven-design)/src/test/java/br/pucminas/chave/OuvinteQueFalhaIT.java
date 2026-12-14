package br.pucminas.chave;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * T20: when a listener of Financeiro fails, the event stays in the publication registry, incomplete, and is
 * delivered again on resubmission (the application also does it on restart, section 22.5).
 */
class OuvinteQueFalhaIT extends TesteDeIntegracao {

    private static final String OUVINTE_DA_PROJECAO = "%ProjecaoDosContratos.criarProjecao%";

    @MockitoSpyBean
    private ContratosFinanceiros contratosFinanceiros;

    @Autowired
    private ApplicationEventPublisher eventos;

    @Autowired
    private TransactionTemplate transacao;

    @Autowired
    private IncompleteEventPublications incompletas;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void t20EventoFicaPendenteEEhReprocessado() {
        doThrow(new TransientDataAccessResourceException("banco do Financeiro indisponível"))
                .doCallRealMethod()
                .when(contratosFinanceiros).salvar(any());
        ContratoAssinado assinado = ContratoAssinadoDoExemplo.para(AnuncioId.novo());

        transacao.executeWithoutResult(status -> eventos.publishEvent(assinado));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(pendentesDaProjecao()).isEqualTo(1));
        assertThat(contratosFinanceiros.porId(assinado.contratoId())).isEmpty();

        incompletas.resubmitIncompletePublications(publicacao -> publicacao instanceof TargetEventPublication alvo
                && alvo.getTargetIdentifier().getValue().contains("ProjecaoDosContratos.criarProjecao"));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(contratosFinanceiros.porId(assinado.contratoId())).isPresent();
            assertThat(pendentesDaProjecao()).isZero();
        });
    }

    private int pendentesDaProjecao() {
        return jdbc.sql("""
                        SELECT count(*) FROM modulith.event_publication
                         WHERE listener_id LIKE ? AND completion_date IS NULL""")
                .param(OUVINTE_DA_PROJECAO).query(Integer.class).single();
    }
}
