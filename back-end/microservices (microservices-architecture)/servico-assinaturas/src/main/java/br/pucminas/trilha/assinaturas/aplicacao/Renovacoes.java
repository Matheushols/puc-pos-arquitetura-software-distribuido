package br.pucminas.trilha.assinaturas.aplicacao;

import br.pucminas.trilha.assinaturas.dominio.Assinatura;
import br.pucminas.trilha.assinaturas.dominio.TipoCobranca;
import br.pucminas.trilha.assinaturas.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeAssinaturas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCobrancas;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * RN03 and RN06: charges the renewals and the new attempts that are due, and closes cancelled subscriptions at the
 * end of the paid period. Each subscription in its own transaction: one failure does not stop the others.
 */
@Service
public class Renovacoes {

    private final RepositorioDeAssinaturas assinaturas;
    private final RepositorioDeCobrancas cobrancas;
    private final Assinaturas casos;
    private final Publicador publicador;
    private final Calendario calendario;
    private final TransactionTemplate transacao;

    public Renovacoes(RepositorioDeAssinaturas assinaturas, RepositorioDeCobrancas cobrancas, Assinaturas casos,
                      Publicador publicador, Calendario calendario, TransactionTemplate transacao) {
        this.assinaturas = assinaturas;
        this.cobrancas = cobrancas;
        this.casos = casos;
        this.publicador = publicador;
        this.calendario = calendario;
        this.transacao = transacao;
    }

    @Scheduled(cron = "${trilha.assinaturas.renovacao-cron:0 0 * * * *}", zone = "America/Sao_Paulo")
    public void executar() {
        for (UUID id : assinaturas.comCobrancaAte(calendario.hoje())) {
            transacao.executeWithoutResult(status -> processar(id));
        }
    }

    private void processar(UUID id) {
        Assinatura assinatura = assinaturas.buscarParaAlterar(id).orElseThrow();
        if (assinatura.encerrarSeVencida(calendario.hoje())) {
            assinaturas.salvar(assinatura);
            publicador.publicar(new AssinaturaSuspensa(assinatura.id(), assinatura.alunoId(), "CANCELAMENTO"));
            return;
        }
        if (assinatura.cobrancaVencida(calendario.hoje()) && !cobrancas.pendenteDaAssinatura(id)) {
            casos.cobrar(assinatura, TipoCobranca.RENOVACAO, null);
        }
    }
}
