package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.dominio.Compra;
import br.pucminas.volta.compras.dominio.LojaParceira;
import br.pucminas.volta.compras.persistencia.CompraRepository;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/** Each notice is one transaction: the purchase and its event in the outbox are written together (section 10.1). */
@Service
public class ComprasDaLoja {

    private final CompraRepository compras;
    private final Publicador publicador;
    private final Clock relogio;

    public ComprasDaLoja(CompraRepository compras, Publicador publicador, Clock relogio) {
        this.compras = compras;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Transactional
    public ResultadoDoAviso registrar(LojaParceira loja, AvisoDaLoja aviso) {
        var existente = compras.findByLojaIdAndPedidoLoja(loja.id(), aviso.pedido());
        if (existente.isPresent()) {
            return ResultadoDoAviso.semEfeito(existente.get());
        }
        Compra compra = Compra.registrar(loja, aviso.pedido(), aviso.usuarioId(), aviso.valor(),
                aviso.compradoEm() == null ? relogio.instant() : aviso.compradoEm());
        compras.saveAndFlush(compra);
        publicador.publicar(compra.registrada(loja), Causa.daCorrelacao(compra.correlacaoId()));
        return ResultadoDoAviso.aplicado(compra);
    }

    /** Used after a lost race on the unique (store, order) pair: the other request already registered it. */
    @Transactional(readOnly = true)
    public ResultadoDoAviso jaRegistrada(LojaParceira loja, String pedido) {
        return ResultadoDoAviso.semEfeito(buscar(loja.id(), pedido));
    }

    @Transactional
    public ResultadoDoAviso confirmar(LojaParceira loja, AvisoDaLoja aviso) {
        Compra compra = buscar(loja.id(), aviso.pedido());
        return compra.confirmar(relogio.instant(), false)
                .map(evento -> {
                    publicador.publicar(evento, Causa.daCorrelacao(compra.correlacaoId()));
                    return ResultadoDoAviso.aplicado(compra);
                })
                .orElseGet(() -> ResultadoDoAviso.semEfeito(compra));
    }

    @Transactional
    public ResultadoDoAviso cancelar(LojaParceira loja, AvisoDaLoja aviso) {
        Compra compra = buscar(loja.id(), aviso.pedido());
        return compra.cancelar(aviso.motivo(), relogio.instant())
                .map(evento -> {
                    publicador.publicar(evento, Causa.daCorrelacao(compra.correlacaoId()));
                    return ResultadoDoAviso.aplicado(compra);
                })
                .orElseGet(() -> ResultadoDoAviso.semEfeito(compra));
    }

    /** RN03: the store did not decide within the deadline, so the platform confirms. */
    @Transactional
    public void confirmarAutomaticamente(UUID compraId) {
        compras.findById(compraId).ifPresent(compra -> compra.confirmar(relogio.instant(), true)
                .ifPresent(evento -> publicador.publicar(evento, Causa.daCorrelacao(compra.correlacaoId()))));
    }

    private Compra buscar(UUID lojaId, String pedido) {
        return compras.findByLojaIdAndPedidoLoja(lojaId, pedido)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido " + pedido + " não encontrado nesta loja."));
    }
}
