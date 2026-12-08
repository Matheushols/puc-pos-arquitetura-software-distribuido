package br.pucminas.volta.eventos;

import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.carteira.SaldoAtualizado;
import br.pucminas.volta.eventos.carteira.SaqueFalhou;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.carteira.SaqueSolicitado;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.cashback.CashbackRetido;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;

import java.util.Arrays;
import java.util.Optional;

/**
 * The event catalog of section 9.2: the topic and the current version of every event.
 * Publishing an event that is not here fails, so the catalog cannot fall behind the code.
 */
public enum TipoEvento {
    CompraRegistrada(Topico.COMPRAS, CompraRegistrada.class, 1),
    CompraConfirmada(Topico.COMPRAS, CompraConfirmada.class, 1),
    CompraCancelada(Topico.COMPRAS, CompraCancelada.class, 1),
    CompraAvaliada(Topico.ANTIFRAUDE, CompraAvaliada.class, 1),
    AnaliseConcluida(Topico.ANTIFRAUDE, AnaliseConcluida.class, 1),
    CashbackPendenteCriado(Topico.CASHBACK, CashbackPendenteCriado.class, 1),
    CashbackRetido(Topico.CASHBACK, CashbackRetido.class, 1),
    CashbackLiberado(Topico.CASHBACK, CashbackLiberado.class, 1),
    CashbackEstornado(Topico.CASHBACK, CashbackEstornado.class, 1),
    UsuarioCadastrado(Topico.CARTEIRA, UsuarioCadastrado.class, 1),
    SaldoAtualizado(Topico.CARTEIRA, SaldoAtualizado.class, 1),
    SaqueSolicitado(Topico.CARTEIRA, SaqueSolicitado.class, 1),
    SaquePago(Topico.CARTEIRA, SaquePago.class, 1),
    SaqueFalhou(Topico.CARTEIRA, SaqueFalhou.class, 1),
    NivelAlterado(Topico.ENGAJAMENTO, NivelAlterado.class, 1),
    BonusIndicacaoConcedido(Topico.ENGAJAMENTO, BonusIndicacaoConcedido.class, 1);

    private final Topico topico;
    private final Class<? extends Evento> classe;
    private final int versao;

    TipoEvento(Topico topico, Class<? extends Evento> classe, int versao) {
        this.topico = topico;
        this.classe = classe;
        this.versao = versao;
    }

    public static TipoEvento de(Evento evento) {
        return Arrays.stream(values())
                .filter(tipo -> tipo.classe.equals(evento.getClass()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        evento.getClass().getSimpleName() + " não está no catálogo de eventos."));
    }

    public static Optional<TipoEvento> porNome(String nome) {
        return Arrays.stream(values()).filter(tipo -> tipo.name().equals(nome)).findFirst();
    }

    public Topico topico() {
        return topico;
    }

    public Class<? extends Evento> classe() {
        return classe;
    }

    public int versao() {
        return versao;
    }
}
