package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioReservas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.AntecedenciaInvalida;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.Reserva;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.Unidade;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

/**
 * RF07. The use case asks the port whether the day is free; how the port guarantees it with simultaneous
 * requests (a unique index in the database) is not its business (section 15.5). Being in arrears does not
 * prevent a booking (RN09), so nothing here looks at the charges.
 */
public final class ReservarAreaComum {

    private final RepositorioUnidades unidades;
    private final RepositorioReservas reservas;
    private final RepositorioCobrancas cobrancas;
    private final Relogio relogio;
    private final UnidadeDeTrabalho transacao;

    public ReservarAreaComum(RepositorioUnidades unidades, RepositorioReservas reservas,
                             RepositorioCobrancas cobrancas, Relogio relogio, UnidadeDeTrabalho transacao) {
        this.unidades = unidades;
        this.reservas = reservas;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    public void executar(PedidoReserva pedido, SaidaReserva saida) {
        Unidade unidade = unidades.porId(pedido.unidade()).orElse(null);
        if (unidade == null) {
            saida.naoEncontrado("unidade " + pedido.unidade());
            return;
        }
        if (!pedido.solicitante().podeAgirPela(unidade)) {
            saida.acessoNegado();
            return;
        }
        LocalDate hoje = relogio.hoje();
        Reserva reserva;
        try {
            reserva = Reserva.solicitar(ReservaId.novo(), unidade, pedido.area(), pedido.dia(), hoje,
                    relogio.agora());                                                              // RN10
        } catch (AntecedenciaInvalida e) {
            saida.antecedenciaInvalida(Reserva.ANTECEDENCIA_MINIMA_DIAS, Reserva.ANTECEDENCIA_MAXIMA_DIAS);
            return;
        }
        Transacao.executarEApresentar(transacao, () -> reservar(reserva, unidade, hoje, saida));
    }

    private Runnable reservar(Reserva reserva, Unidade unidade, LocalDate hoje, SaidaReserva saida) {
        YearMonth mes = YearMonth.from(reserva.dia());
        if (reservas.unidadeJaReservouNoMes(unidade.id(), reserva.area(), mes)) {
            return () -> saida.limiteMensalAtingido(reserva.area(), mes);                          // RN12
        }
        if (!reservas.reservarSeLivre(reserva)) {                                                  // RN11
            Set<LocalDate> ocupados = reservas.diasOcupados(unidade.condominio(), reserva.area(), reserva.dia(),
                    SugestaoDeDatas.ultimoDiaPermitido(hoje));
            List<LocalDate> livres = SugestaoDeDatas.proximasLivres(reserva.dia(), hoje, ocupados);
            return () -> saida.areaIndisponivel(reserva.area(), reserva.dia(), livres);
        }
        cobrancas.adicionarItemPendente(unidade.id(), ItemAdicional.taxaDeReserva(reserva));     // RN13
        RespostaReserva resposta = new RespostaReserva(reserva.id(), unidade.identificacao(), reserva.area(),
                reserva.dia(), reserva.status(), reserva.area().taxa());
        return () -> saida.apresentar(resposta);
    }
}
