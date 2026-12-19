package br.pucminas.garagem.plataforma.erros;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.validation.BindException;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;

/** Turns exceptions into GraphQL errors with a code. Unexpected ones hide the details and go to the log. */
public final class ResolvedorDeErros extends DataFetcherExceptionResolverAdapter {

    private static final Logger LOG = LoggerFactory.getLogger(ResolvedorDeErros.class);

    @Override
    protected GraphQLError resolveToSingleError(Throwable erro, DataFetchingEnvironment ambiente) {
        if (erro instanceof ErroDeOperacao conhecido) {
            return erro(ambiente, conhecido.getMessage(), conhecido.codigo());
        }
        if (erro instanceof BindException) {
            return erro(ambiente, "Entrada inválida", "BAD_USER_INPUT");
        }
        LOG.error("erro inesperado em {}", ambiente.getExecutionStepInfo().getPath(), erro);
        return erro(ambiente, "Erro interno", "INTERNAL_SERVER_ERROR");
    }

    private static GraphQLError erro(DataFetchingEnvironment ambiente, String mensagem, String codigo) {
        return GraphqlErrorBuilder.newError(ambiente)
                .message("%s", mensagem)
                .extensions(Map.of("code", codigo))
                .build();
    }
}
