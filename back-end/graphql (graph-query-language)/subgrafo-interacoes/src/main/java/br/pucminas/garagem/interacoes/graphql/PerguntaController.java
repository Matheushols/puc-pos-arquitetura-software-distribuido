package br.pucminas.garagem.interacoes.graphql;

import java.util.List;
import java.util.UUID;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.interacoes.dominio.CodigoErro;
import br.pucminas.garagem.interacoes.dominio.GestaoDePerguntas;
import br.pucminas.garagem.interacoes.dominio.Pergunta;
import br.pucminas.garagem.interacoes.dominio.Resultado;
import br.pucminas.garagem.interacoes.dominio.Violacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Id;

@Controller
class PerguntaController {

    private final GestaoDePerguntas gestao;

    PerguntaController(GestaoDePerguntas gestao) {
        this.gestao = gestao;
    }

    record PerguntarInput(String anuncioId, String texto) {
    }

    record ResponderPerguntaInput(String perguntaId, String resposta) {
    }

    record PerguntarPayload(Pergunta pergunta, List<Violacao> erros) {

        static PerguntarPayload de(Resultado<Pergunta> resultado) {
            return new PerguntarPayload(resultado.valor(), resultado.violacoes());
        }
    }

    @MutationMapping
    PerguntarPayload perguntar(@Argument PerguntarInput input, @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        return PerguntarPayload.de(Id.ANUNCIO.ler(input.anuncioId())
                .map(id -> gestao.perguntar(comprador, id, input.texto()))
                .orElseGet(() -> Resultado.recusado(Violacao.em("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL,
                        "Anúncio não encontrado"))));
    }

    @MutationMapping
    PerguntarPayload responderPergunta(@Argument ResponderPerguntaInput input, @ContextValue Identidade identidade) {
        UUID vendedor = identidade.exigirVendedor();
        return PerguntarPayload.de(Id.PERGUNTA.ler(input.perguntaId())
                .map(id -> gestao.responder(vendedor, id, input.resposta()))
                .orElseGet(() -> Resultado.recusado(Violacao.em("perguntaId", CodigoErro.NAO_ENCONTRADO,
                        "Pergunta não encontrada"))));
    }

    @SchemaMapping
    String id(Pergunta pergunta) {
        return Id.PERGUNTA.publicar(pergunta.id());
    }
}
