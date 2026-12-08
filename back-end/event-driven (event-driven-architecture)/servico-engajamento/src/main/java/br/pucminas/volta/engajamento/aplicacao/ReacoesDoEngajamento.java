package br.pucminas.volta.engajamento.aplicacao;

import br.pucminas.volta.engajamento.dominio.CompraConfirmadaLocal;
import br.pucminas.volta.engajamento.dominio.Indicacao;
import br.pucminas.volta.engajamento.dominio.PerfilEngajamento;
import br.pucminas.volta.engajamento.persistencia.CompraConfirmadaLocalRepository;
import br.pucminas.volta.engajamento.persistencia.IndicacaoRepository;
import br.pucminas.volta.engajamento.persistencia.PerfilRepository;
import br.pucminas.volta.engajamento.persistencia.TravaDoUsuario;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.mensageria.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * RN13-RN15. The sign-up and the purchases of one user come from different topics, so either may arrive first:
 * the referral is decided by whichever of them finds both the referral and a confirmed purchase.
 */
@Service
public class ReacoesDoEngajamento {

    private static final int MESES_DA_JANELA = 12;

    private final PerfilRepository perfis;
    private final IndicacaoRepository indicacoes;
    private final CompraConfirmadaLocalRepository compras;
    private final TravaDoUsuario trava;
    private final RankingMensal ranking;
    private final Publicador publicador;
    private final Clock relogio;
    private final Indicacao.Bonus bonus;

    public ReacoesDoEngajamento(PerfilRepository perfis, IndicacaoRepository indicacoes,
                                CompraConfirmadaLocalRepository compras, TravaDoUsuario trava, RankingMensal ranking,
                                Publicador publicador, Clock relogio, EngajamentoProperties propriedades) {
        this.perfis = perfis;
        this.indicacoes = indicacoes;
        this.compras = compras;
        this.trava = trava;
        this.ranking = ranking;
        this.publicador = publicador;
        this.relogio = relogio;
        this.bonus = new Indicacao.Bonus(propriedades.compraMinimaIndicacao(), propriedades.bonusIndicador(),
                propriedades.bonusIndicado());
    }

    public void usuarioCadastrado(Envelope<UsuarioCadastrado> evento) {
        UsuarioCadastrado cadastro = evento.dados();
        trava.travar(cadastro.usuarioId());
        perfil(cadastro.usuarioId());
        if (cadastro.indicadoPor() != null && !indicacoes.existsById(cadastro.usuarioId())) {
            indicacoes.save(new Indicacao(cadastro.usuarioId(), cadastro.indicadoPor()));
        }
        decidirIndicacao(cadastro.usuarioId(), Causa.de(evento));
    }

    public void compraConfirmada(Envelope<CompraConfirmada> evento) {
        CompraConfirmada compra = evento.dados();
        trava.travar(compra.usuarioId());
        if (compras.existsById(compra.compraId())) {
            return;
        }
        compras.save(new CompraConfirmadaLocal(compra.compraId(), compra.usuarioId(), compra.valor(),
                compra.confirmadaEm()));
        Causa causa = Causa.de(evento);
        recalcularNivel(compra.usuarioId(), causa);
        decidirIndicacao(compra.usuarioId(), causa);
        ranking.somarDepoisDoCommit(compra.usuarioId(), compra.valor(), compra.confirmadaEm());
    }

    /** RN13. Also used by the nightly job, when old purchases leave the 12-month window. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recalcularNivel(UUID usuarioId, Causa causa) {
        Instant agora = relogio.instant();
        Instant desde = agora.atZone(relogio.getZone()).minusMonths(MESES_DA_JANELA).toInstant()
                .truncatedTo(ChronoUnit.MILLIS);
        perfil(usuarioId).recalcular(compras.totalDesde(usuarioId, desde), agora)
                .ifPresent(alterado -> publicador.publicar(alterado, causa));
    }

    private void decidirIndicacao(UUID usuarioId, Causa causa) {
        indicacoes.findById(usuarioId)
                .filter(indicacao -> !indicacao.decidida())
                .ifPresent(indicacao -> compras.findFirstByUsuarioIdOrderByConfirmadaEmAscCompraIdAsc(usuarioId)
                        .flatMap(primeira -> indicacao.decidir(primeira.compraId(), primeira.valor(), bonus,
                                relogio.instant()))
                        .ifPresent(concedido -> publicador.publicar(concedido, causa)));
    }

    private PerfilEngajamento perfil(UUID usuarioId) {
        return perfis.findById(usuarioId)
                .orElseGet(() -> perfis.save(PerfilEngajamento.novo(usuarioId, relogio.instant())));
    }
}
