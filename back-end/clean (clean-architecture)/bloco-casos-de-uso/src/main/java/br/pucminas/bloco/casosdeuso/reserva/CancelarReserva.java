package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioReservas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.Reserva;
import br.pucminas.bloco.entidades.ReservaNaoCancelavel;
import br.pucminas.bloco.entidades.ResultadoCancelamento;
import br.pucminas.bloco.entidades.Unidade;

/**
 * RF08. A free cancellation drops the fee from the next charge or, when it was billed already, credits it back on
 * the following one.
 */
public final class CancelarReserva {

    private final RepositorioReservas reservas;
    private final RepositorioUnidades unidades;
    private final RepositorioCobrancas cobrancas;
    private final Relogio relogio;
    private final UnidadeDeTrabalho transacao;

    public CancelarReserva(RepositorioReservas reservas, RepositorioUnidades unidades,
                           RepositorioCobrancas cobrancas, Relogio relogio, UnidadeDeTrabalho transacao) {
        this.reservas = reservas;
        this.unidades = unidades;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    public void executar(PedidoCancelamento pedido, SaidaCancelamento saida) {
        Transacao.executarEApresentar(transacao, () -> cancelar(pedido, saida));
    }

    private Runnable cancelar(PedidoCancelamento pedido, SaidaCancelamento saida) {
        Reserva reserva = reservas.porIdParaAtualizar(pedido.reserva()).orElse(null);
        if (reserva == null) {
            return () -> saida.naoEncontrado("reserva " + pedido.reserva());
        }
        Unidade unidade = unidades.porId(reserva.unidade()).orElseThrow();
        if (!pedido.solicitante().podeAgirPela(unidade)) {
            return saida::acessoNegado;
        }
        ResultadoCancelamento resultado;
        try {
            resultado = reserva.cancelar(relogio.agora(), relogio.fuso());                        // RN14
        } catch (ReservaNaoCancelavel e) {
            return () -> saida.reservaNaoCancelavel(reserva.statusEm(relogio.hoje()));
        }
        reservas.atualizar(reserva);
        boolean estorno = false;
        if (resultado == ResultadoCancelamento.SEM_CUSTO && !cobrancas.removerItemPendenteDaReserva(reserva.id())) {
            cobrancas.adicionarItemPendente(unidade.id(), ItemAdicional.estornoDaTaxa(reserva));
            estorno = true;
        }
        RespostaCancelamento resposta = new RespostaCancelamento(reserva.id(), reserva.area(), reserva.dia(),
                reserva.status(), resultado == ResultadoCancelamento.TAXA_MANTIDA ? reserva.area().taxa()
                : Dinheiro.ZERO, estorno);
        return () -> saida.apresentar(resposta);
    }
}
