package br.pucminas.trilha.assinaturas.aplicacao;

import br.pucminas.trilha.assinaturas.dominio.Assinatura;
import br.pucminas.trilha.assinaturas.dominio.Cobranca;
import br.pucminas.trilha.assinaturas.dominio.TipoCobranca;
import br.pucminas.trilha.assinaturas.eventos.Origem;
import br.pucminas.trilha.assinaturas.eventos.Reembolsado;
import br.pucminas.trilha.assinaturas.pagamento.GatewayDePagamento;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeAssinaturas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCobrancas;
import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.erros.ConflitoException;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** RF04 and RF06 for the monthly plan. The charge result arrives later through {@link RetornoDoPagamento}. */
@Service
public class Assinaturas {

    private final RepositorioDeAssinaturas assinaturas;
    private final RepositorioDeCobrancas cobrancas;
    private final GatewayDePagamento gateway;
    private final Publicador publicador;
    private final Calendario calendario;

    public Assinaturas(RepositorioDeAssinaturas assinaturas, RepositorioDeCobrancas cobrancas,
                       GatewayDePagamento gateway, Publicador publicador, Calendario calendario) {
        this.assinaturas = assinaturas;
        this.cobrancas = cobrancas;
        this.gateway = gateway;
        this.publicador = publicador;
        this.calendario = calendario;
    }

    @Transactional
    public Assinatura assinar(String alunoId, String cartao) {
        if (assinaturas.vigenteDo(alunoId).isPresent()) {
            throw new ConflitoException("O aluno já tem uma assinatura vigente.");
        }
        Assinatura assinatura = Assinatura.nova(alunoId, calendario.agora());
        assinaturas.salvar(assinatura);
        cobrar(assinatura, TipoCobranca.PRIMEIRA, cartao);
        return assinatura;
    }

    @Transactional
    public Assinatura cancelar(UUID id, String alunoId) {
        Assinatura assinatura = doAluno(id, alunoId);
        assinatura.cancelar();
        assinaturas.salvar(assinatura);
        return assinatura;
    }

    /** The student updated the card: a new charge, and the plan comes back when it is approved. */
    @Transactional
    public Assinatura reativar(UUID id, String alunoId, String cartao) {
        Assinatura assinatura = doAluno(id, alunoId);
        assinatura.exigirSuspensa();
        if (cobrancas.pendenteDaAssinatura(id)) {
            throw new ConflitoException("Já existe uma cobrança aguardando o gateway de pagamento.");
        }
        cobrar(assinatura, TipoCobranca.REATIVACAO, cartao);
        return assinatura;
    }

    /** RN05 and the start of the saga of section 9.4. */
    @Transactional
    public Assinatura reembolsar(UUID id, String alunoId) {
        Assinatura assinatura = doAluno(id, alunoId);
        assinatura.reembolsar(calendario.hoje());
        Cobranca paga = cobrancas.primeiraAprovadaDaAssinatura(id)
                .orElseThrow(() -> new ConflitoException("A assinatura não tem cobrança aprovada."));
        gateway.estornar(paga.idGateway());
        paga.estornar();
        cobrancas.salvar(paga);
        assinaturas.salvar(assinatura);
        publicador.publicar(new Reembolsado(alunoId, Origem.ASSINATURA, id, null, paga.valor(), paga.decididaEm(),
                calendario.agora()));
        return assinatura;
    }

    public Assinatura doAluno(String alunoId) {
        return assinaturas.maisRecenteDo(alunoId)
                .orElseThrow(() -> new NaoEncontradoException("O aluno não tem assinatura."));
    }

    void cobrar(Assinatura assinatura, TipoCobranca tipo, String cartao) {
        UUID cobrancaId = UUID.randomUUID();
        String idGateway = gateway.cobrar(cobrancaId, assinatura.valor(), cartao);
        cobrancas.salvar(Cobranca.daAssinatura(cobrancaId, assinatura, tipo, idGateway, calendario.agora()));
    }

    private Assinatura doAluno(UUID id, String alunoId) {
        Assinatura assinatura = assinaturas.buscarParaAlterar(id)
                .orElseThrow(() -> new NaoEncontradoException("Assinatura não encontrada."));
        if (!assinatura.alunoId().equals(alunoId)) {
            throw new AcessoNegadoException("A assinatura é de outro aluno.");
        }
        return assinatura;
    }
}
