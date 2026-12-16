package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The {@link UnidadeDeTrabalho} port on Spring's transactions: the use case says where the transaction is, and only
 * this outer circle knows how it is done (section 7.3, T20).
 */
public class TransacaoSpring implements UnidadeDeTrabalho {

    private final TransactionTemplate transacao;

    public TransacaoSpring(PlatformTransactionManager gerenciador) {
        this.transacao = new TransactionTemplate(gerenciador);
    }

    @Override
    public void executar(Runnable acao) {
        transacao.executeWithoutResult(status -> acao.run());
    }
}
