package br.pucminas.volta.engajamento.agendamento;

import br.pucminas.volta.engajamento.aplicacao.ReacoesDoEngajamento;
import br.pucminas.volta.engajamento.dominio.PerfilEngajamento;
import br.pucminas.volta.engajamento.persistencia.PerfilRepository;
import br.pucminas.volta.engajamento.persistencia.TravaDoUsuario;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.engajamento.Nivel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * RN13 also moves levels down: a purchase leaves the 12-month window without any event. Every night the users above
 * Bronze are recalculated; a new purchase already recalculates on its own.
 */
@Component
public class RecalculoDiarioDeNiveis {

    private final PerfilRepository perfis;
    private final ReacoesDoEngajamento reacoes;
    private final TravaDoUsuario trava;
    private final TransactionTemplate transacao;

    public RecalculoDiarioDeNiveis(PerfilRepository perfis, ReacoesDoEngajamento reacoes, TravaDoUsuario trava,
                                   TransactionTemplate transacao) {
        this.perfis = perfis;
        this.reacoes = reacoes;
        this.trava = trava;
        this.transacao = transacao;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "America/Sao_Paulo")
    public void recalcular() {
        for (PerfilEngajamento perfil : perfis.findByNivelNot(Nivel.BRONZE)) {
            transacao.executeWithoutResult(status -> {
                trava.travar(perfil.usuarioId());
                reacoes.recalcularNivel(perfil.usuarioId(), Causa.inicial());
            });
        }
    }
}
