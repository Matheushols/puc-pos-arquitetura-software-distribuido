package br.pucminas.martelo.aplicacao;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Compradores;
import br.pucminas.martelo.aplicacao.portas.Habilitacoes;
import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.Comprador;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.Habilitacao;
import br.pucminas.martelo.dominio.Leilao;

/** RF01 and RF02. */
@Service
public class GestaoDeHabilitacoes {

    private final Leiloes leiloes;
    private final Compradores compradores;
    private final Habilitacoes habilitacoes;

    GestaoDeHabilitacoes(Leiloes leiloes, Compradores compradores, Habilitacoes habilitacoes) {
        this.leiloes = leiloes;
        this.compradores = compradores;
        this.habilitacoes = habilitacoes;
    }

    /**
     * Asking twice keeps the first request, with whatever was already decided about it. The exception is another
     * document: the operator approved the previous one, so the approval no longer holds.
     */
    @Transactional
    public Habilitacao solicitar(String codigo, UUID usuarioId, String nome, String documento, String cidadeUf) {
        Leilao leilao = leilao(codigo);
        boolean outroDocumento = compradores.travarDocumento(usuarioId)
                .filter(anterior -> !anterior.equals(documento)).isPresent();
        Comprador comprador = compradores.salvar(usuarioId, nome, documento, cidadeUf);
        if (outroDocumento) {
            habilitacoes.devolverParaAnalise(comprador.id());
        }
        habilitacoes.incluir(Habilitacao.solicitar(comprador.id(), leilao.id()));
        return habilitacoes.buscar(comprador.id(), leilao.id()).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Habilitacao doUsuario(String codigo, UUID usuarioId) {
        Leilao leilao = leilao(codigo);
        return compradores.porUsuario(usuarioId)
                .flatMap(comprador -> habilitacoes.buscar(comprador.id(), leilao.id()))
                .orElseThrow(GestaoDeHabilitacoes::naoEncontrada);
    }

    @Transactional(readOnly = true)
    public List<HabilitacaoDoComprador> doLeilao(String codigo) {
        return habilitacoes.doLeilao(leilao(codigo).id());
    }

    @Transactional
    public Habilitacao aprovar(String codigo, UUID compradorId, BigDecimal limite, String operador) {
        return decidir(codigo, compradorId, operador, habilitacao -> habilitacao.aprovar(limite));
    }

    @Transactional
    public Habilitacao recusar(String codigo, UUID compradorId, String operador) {
        return decidir(codigo, compradorId, operador, Habilitacao::recusar);
    }

    @Transactional
    public Habilitacao suspender(String codigo, UUID compradorId, String operador) {
        return decidir(codigo, compradorId, operador, Habilitacao::suspender);
    }

    private Habilitacao decidir(String codigo, UUID compradorId, String operador, UnaryOperator<Habilitacao> decisao) {
        Habilitacao atual = habilitacoes.travar(compradorId, leilao(codigo).id())
                .orElseThrow(GestaoDeHabilitacoes::naoEncontrada);
        Habilitacao nova = decisao.apply(atual);
        habilitacoes.decidir(nova, operador);
        return nova;
    }

    private Leilao leilao(String codigo) {
        return leiloes.porCodigo(codigo).orElseThrow(() -> new ErroDePregao(CodigoErro.LEILAO_NAO_ENCONTRADO));
    }

    private static ErroDePregao naoEncontrada() {
        return new ErroDePregao(CodigoErro.HABILITACAO_NAO_ENCONTRADA);
    }
}
