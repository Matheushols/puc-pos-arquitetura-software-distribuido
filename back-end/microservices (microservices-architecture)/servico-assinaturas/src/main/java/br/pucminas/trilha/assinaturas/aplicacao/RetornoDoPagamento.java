package br.pucminas.trilha.assinaturas.aplicacao;

import br.pucminas.trilha.assinaturas.dominio.Assinatura;
import br.pucminas.trilha.assinaturas.dominio.Cobranca;
import br.pucminas.trilha.assinaturas.dominio.CompraAvulsa;
import br.pucminas.trilha.assinaturas.eventos.AcessoConcedido;
import br.pucminas.trilha.assinaturas.eventos.AssinaturaCobrada;
import br.pucminas.trilha.assinaturas.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.assinaturas.eventos.Origem;
import br.pucminas.trilha.assinaturas.eventos.PagamentoFalhou;
import br.pucminas.trilha.assinaturas.eventos.VendaAvulsaConfirmada;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeAssinaturas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCobrancas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCompras;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What an approved or refused charge means (sections 15.1 and 18). A repeated webhook finds the charge decided and
 * changes nothing: the unique {@code id_gateway} and the row lock make it idempotent.
 */
@Service
public class RetornoDoPagamento {

    private final RepositorioDeCobrancas cobrancas;
    private final RepositorioDeAssinaturas assinaturas;
    private final RepositorioDeCompras compras;
    private final Publicador publicador;
    private final Calendario calendario;

    public RetornoDoPagamento(RepositorioDeCobrancas cobrancas, RepositorioDeAssinaturas assinaturas,
                              RepositorioDeCompras compras, Publicador publicador, Calendario calendario) {
        this.cobrancas = cobrancas;
        this.assinaturas = assinaturas;
        this.compras = compras;
        this.publicador = publicador;
        this.calendario = calendario;
    }

    /** @return false if the webhook was a repeat */
    @Transactional
    public boolean registrar(String idGateway, boolean aprovada, String motivo) {
        Cobranca cobranca = cobrancas.porIdDoGatewayParaAlterar(idGateway)
                .orElseThrow(() -> new NaoEncontradoException("Cobrança desconhecida: " + idGateway));
        if (!cobranca.decidir(aprovada, calendario.agora())) {
            return false;
        }
        cobrancas.salvar(cobranca);
        if (cobranca.compraId() != null) {
            decidirCompra(cobranca, aprovada, motivo);
        } else {
            decidirAssinatura(cobranca, aprovada, motivo);
        }
        return true;
    }

    private void decidirCompra(Cobranca cobranca, boolean aprovada, String motivo) {
        CompraAvulsa compra = compras.buscarParaAlterar(cobranca.compraId()).orElseThrow();
        if (aprovada) {
            compra.confirmar(calendario.agora());
            publicador.publicar(new VendaAvulsaConfirmada(compra.id(), compra.alunoId(), compra.cursoId(),
                    compra.valor(), compra.pagaEm()));
            publicador.publicar(new AcessoConcedido(compra.alunoId(), Origem.COMPRA, compra.id(), compra.cursoId()));
        } else {
            compra.recusar();
            publicador.publicar(new PagamentoFalhou(compra.alunoId(), cobranca.id(), Origem.COMPRA, compra.id(), 0,
                    motivoOuPadrao(motivo)));
        }
        compras.salvar(compra);
    }

    private void decidirAssinatura(Cobranca cobranca, boolean aprovada, String motivo) {
        Assinatura assinatura = assinaturas.buscarParaAlterar(cobranca.assinaturaId()).orElseThrow();
        switch (cobranca.tipo()) {
            case PRIMEIRA -> primeira(assinatura, cobranca, aprovada, motivo);
            case RENOVACAO -> renovacao(assinatura, cobranca, aprovada, motivo);
            case REATIVACAO -> reativacao(assinatura, cobranca, aprovada, motivo);
            case AVULSA -> throw new IllegalStateException("Cobrança avulsa sem compra.");
        }
        assinaturas.salvar(assinatura);
    }

    private void primeira(Assinatura assinatura, Cobranca cobranca, boolean aprovada, String motivo) {
        if (aprovada) {
            assinatura.ativar(calendario.hoje());
            cobrada(assinatura, cobranca);
            acessoPorAssinatura(assinatura);
        } else {
            assinatura.recusarPrimeiraCobranca();
            falhou(assinatura, cobranca, 0, motivo);
        }
    }

    /** RN06: refused renewals are retried; the third new refusal suspends. */
    private void renovacao(Assinatura assinatura, Cobranca cobranca, boolean aprovada, String motivo) {
        if (aprovada) {
            assinatura.renovar();
            cobrada(assinatura, cobranca);
            return;
        }
        boolean suspensa = assinatura.recusarRenovacao();
        falhou(assinatura, cobranca, assinatura.tentativas(), motivo);
        if (suspensa) {
            publicador.publicar(new AssinaturaSuspensa(assinatura.id(), assinatura.alunoId(), "INADIMPLENCIA"));
        }
    }

    private void reativacao(Assinatura assinatura, Cobranca cobranca, boolean aprovada, String motivo) {
        if (aprovada) {
            assinatura.reativar(calendario.hoje());
            cobrada(assinatura, cobranca);
            acessoPorAssinatura(assinatura);
        } else {
            falhou(assinatura, cobranca, 0, motivo);
        }
    }

    private void cobrada(Assinatura assinatura, Cobranca cobranca) {
        publicador.publicar(new AssinaturaCobrada(assinatura.id(), cobranca.id(), assinatura.alunoId(),
                cobranca.valor(), cobranca.decididaEm()));
    }

    private void acessoPorAssinatura(Assinatura assinatura) {
        publicador.publicar(new AcessoConcedido(assinatura.alunoId(), Origem.ASSINATURA, assinatura.id(), null));
    }

    private void falhou(Assinatura assinatura, Cobranca cobranca, int tentativa, String motivo) {
        publicador.publicar(new PagamentoFalhou(assinatura.alunoId(), cobranca.id(), Origem.ASSINATURA,
                assinatura.id(), tentativa, motivoOuPadrao(motivo)));
    }

    private static String motivoOuPadrao(String motivo) {
        return motivo == null || motivo.isBlank() ? "Pagamento recusado" : motivo;
    }
}
