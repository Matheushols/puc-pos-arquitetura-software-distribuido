package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.TipoLancamento;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.mensageria.consumo.EventoRejeitadoException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The statement entries caused by events. A held cashback ({@code CashbackRetido}) is still pending money, so it
 * creates no entry. Each entry remembers its source event, so a repeated event never credits twice (T06).
 */
@Service
public class ReacoesDaCarteira {

    private final LivroDeLancamentos livro;
    private final UsuarioRepository usuarios;

    public ReacoesDaCarteira(LivroDeLancamentos livro, UsuarioRepository usuarios) {
        this.livro = livro;
        this.usuarios = usuarios;
    }

    public void cashbackPendente(Envelope<CashbackPendenteCriado> evento) {
        CashbackPendenteCriado c = evento.dados();
        lancar(c.usuarioId(), TipoLancamento.CASHBACK_PENDENTE, c.valor(), c.cashbackId(), evento);
    }

    public void cashbackLiberado(Envelope<CashbackLiberado> evento) {
        CashbackLiberado c = evento.dados();
        lancar(c.usuarioId(), TipoLancamento.CASHBACK_LIBERADO, c.valor(), c.cashbackId(), evento);
    }

    public void cashbackEstornado(Envelope<CashbackEstornado> evento) {
        CashbackEstornado c = evento.dados();
        lancar(c.usuarioId(), TipoLancamento.CASHBACK_ESTORNADO, c.valor(), c.cashbackId(), evento);
    }

    /** RN14: one event, two entries, one per user. */
    public void bonusIndicacao(Envelope<BonusIndicacaoConcedido> evento) {
        BonusIndicacaoConcedido b = evento.dados();
        lancar(b.indicadorId(), TipoLancamento.BONUS_INDICACAO, b.valorIndicador(), b.compraId(), evento);
        lancar(b.indicadoId(), TipoLancamento.BONUS_INDICACAO, b.valorIndicado(), b.compraId(), evento);
    }

    private void lancar(UUID usuarioId, TipoLancamento tipo, BigDecimal valor, UUID referencia, Envelope<?> evento) {
        if (!usuarios.existsById(usuarioId)) {
            throw new EventoRejeitadoException("Usuário " + usuarioId + " não existe na Carteira.");
        }
        livro.lancar(new LivroDeLancamentos.NovoLancamento(usuarioId, tipo, valor, evento.tipo(), referencia,
                evento.eventoId()), Causa.de(evento));
    }
}
