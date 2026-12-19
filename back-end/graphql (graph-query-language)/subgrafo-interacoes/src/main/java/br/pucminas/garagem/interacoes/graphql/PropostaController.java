package br.pucminas.garagem.interacoes.graphql;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.interacoes.dominio.AcaoProposta;
import br.pucminas.garagem.interacoes.dominio.CodigoErro;
import br.pucminas.garagem.interacoes.dominio.GestaoDePropostas;
import br.pucminas.garagem.interacoes.dominio.GestaoDePropostas.Autor;
import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.interacoes.dominio.Propostas;
import br.pucminas.garagem.interacoes.dominio.Resultado;
import br.pucminas.garagem.interacoes.dominio.Violacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Controller
class PropostaController {

    private final GestaoDePropostas gestao;
    private final Propostas propostas;

    PropostaController(GestaoDePropostas gestao, Propostas propostas) {
        this.gestao = gestao;
        this.propostas = propostas;
    }

    record EnviarPropostaInput(String anuncioId, BigDecimal valor) {
    }

    record ResponderPropostaInput(String propostaId, AcaoProposta acao, BigDecimal valor) {
    }

    record PropostaPayload(Proposta proposta, List<Violacao> erros) {

        static PropostaPayload de(Resultado<Proposta> resultado) {
            return new PropostaPayload(resultado.valor(), resultado.violacoes());
        }
    }

    @QueryMapping
    Conexao<Proposta, UUID> minhasPropostas(@Argument int first, @Argument String after,
            @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        Pagina pagina = Pagina.de(first, after);
        return Conexao.montar(propostas.doComprador(comprador, pagina), pagina,
                proposta -> new Cursor(proposta.criadaEm(), proposta.id()), comprador);
    }

    @SchemaMapping(typeName = "PropostaConnection")
    int totalCount(Conexao<Proposta, UUID> conexao) {
        return propostas.contarDoComprador(conexao.contagem());
    }

    @MutationMapping
    PropostaPayload enviarProposta(@Argument EnviarPropostaInput input, @ContextValue Identidade identidade) {
        Autor comprador = autor(identidade);
        return PropostaPayload.de(Id.ANUNCIO.ler(input.anuncioId())
                .map(id -> gestao.enviar(comprador, id, input.valor()))
                .orElseGet(() -> Resultado.recusado(Violacao.em("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL,
                        "Anúncio não encontrado"))));
    }

    @MutationMapping
    PropostaPayload responderProposta(@Argument ResponderPropostaInput input, @ContextValue Identidade identidade) {
        Autor autor = autor(identidade);
        return PropostaPayload.de(Id.PROPOSTA.ler(input.propostaId())
                .map(id -> gestao.responder(autor, id, input.acao(), input.valor()))
                .orElseGet(() -> Resultado.recusado(Violacao.em("propostaId", CodigoErro.NAO_ENCONTRADO,
                        "Proposta não encontrada"))));
    }

    @SchemaMapping
    String id(Proposta proposta) {
        return Id.PROPOSTA.publicar(proposta.id());
    }

    @SchemaMapping
    Anuncio anuncio(Proposta proposta) {
        return new Anuncio(proposta.anuncioId());
    }

    private static Autor autor(Identidade identidade) {
        return new Autor(identidade.exigirLogin(), identidade.vendedorId());
    }
}
