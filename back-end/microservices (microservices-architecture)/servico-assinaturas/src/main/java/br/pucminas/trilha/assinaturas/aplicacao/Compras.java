package br.pucminas.trilha.assinaturas.aplicacao;

import br.pucminas.trilha.assinaturas.dominio.Cobranca;
import br.pucminas.trilha.assinaturas.dominio.CompraAvulsa;
import br.pucminas.trilha.assinaturas.eventos.Origem;
import br.pucminas.trilha.assinaturas.eventos.Reembolsado;
import br.pucminas.trilha.assinaturas.pagamento.GatewayDePagamento;
import br.pucminas.trilha.assinaturas.persistencia.CursosAVenda;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCobrancas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCompras;
import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.erros.ConflitoException;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** RF05 and RF06 for single purchases. */
@Service
public class Compras {

    private final RepositorioDeCompras compras;
    private final RepositorioDeCobrancas cobrancas;
    private final CursosAVenda cursos;
    private final GatewayDePagamento gateway;
    private final Publicador publicador;
    private final Calendario calendario;

    public Compras(RepositorioDeCompras compras, RepositorioDeCobrancas cobrancas, CursosAVenda cursos,
                   GatewayDePagamento gateway, Publicador publicador, Calendario calendario) {
        this.compras = compras;
        this.cobrancas = cobrancas;
        this.cursos = cursos;
        this.gateway = gateway;
        this.publicador = publicador;
        this.calendario = calendario;
    }

    /** The price is the one of the local copy of the Catalogo, never the one the client sends. */
    @Transactional
    public CompraAvulsa comprar(String alunoId, String cursoId, String cartao) {
        BigDecimal preco = cursos.precoSePublicado(cursoId)
                .orElseThrow(() -> new NaoEncontradoException("Curso não está à venda: " + cursoId));
        if (compras.existeVigente(alunoId, cursoId)) {
            throw new ConflitoException("O aluno já comprou este curso.");
        }
        CompraAvulsa compra = CompraAvulsa.nova(alunoId, cursoId, preco, calendario.agora());
        compras.salvar(compra);
        UUID cobrancaId = UUID.randomUUID();
        String idGateway = gateway.cobrar(cobrancaId, preco, cartao);
        cobrancas.salvar(Cobranca.daCompra(cobrancaId, compra, idGateway, calendario.agora()));
        return compra;
    }

    /** RN05 and the start of the saga of section 9.4. */
    @Transactional
    public CompraAvulsa reembolsar(UUID id, String alunoId) {
        CompraAvulsa compra = compras.buscarParaAlterar(id)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        if (!compra.alunoId().equals(alunoId)) {
            throw new AcessoNegadoException("A compra é de outro aluno.");
        }
        compra.reembolsar(calendario.agora(), Calendario.FUSO);
        Cobranca paga = cobrancas.aprovadaDaCompra(id)
                .orElseThrow(() -> new ConflitoException("A compra não tem cobrança aprovada."));
        gateway.estornar(paga.idGateway());
        paga.estornar();
        cobrancas.salvar(paga);
        compras.salvar(compra);
        publicador.publicar(new Reembolsado(alunoId, Origem.COMPRA, id, compra.cursoId(), compra.valor(),
                compra.pagaEm(), calendario.agora()));
        return compra;
    }

    public List<CompraAvulsa> doAluno(String alunoId) {
        return compras.doAluno(alunoId);
    }
}
