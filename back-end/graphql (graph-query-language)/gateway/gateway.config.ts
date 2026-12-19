import { createRemoteJwksSigningKeyProvider, defineConfig, extractFromHeader } from '@graphql-hive/gateway';
import documentos from './documentos-permitidos.json' with { type: 'json' };
import { limitarAssinaturas } from './plugins/assinaturas.ts';
import { cacheDeRespostas, cacheHttp } from './plugins/cache.ts';
import { documentosRegistrados } from './plugins/documentos.ts';
import { traduzirErros } from './plugins/erros.ts';
import { autorizacaoPorCampo, CABECALHOS_INTERNOS, IDENTIDADE_NA_CONEXAO, identificar, tokenDaConexao } from './plugins/identidade.ts';
import { limitar } from './plugins/limites.ts';
import { acompanharPedido } from './plugins/pedido.ts';
import { registrarOperacoes } from './plugins/registro.ts';
import { limitarTaxa } from './plugins/taxa.ts';

// Anything other than an explicit "desenvolvimento" gets the closed configuration.
const producao = process.env.MODO !== 'desenvolvimento';
const operacoesPorMinuto = Number(process.env.OPERACOES_POR_MINUTO ?? 120);

export const gatewayConfig = defineConfig({
  host: '0.0.0.0',
  port: 4000,

  // Keycloak's token, in the header or, over WebSocket, in connection_init
  jwt: {
    tokenLookupLocations: [extractFromHeader({ name: 'authorization', prefix: 'Bearer' }), tokenDaConexao],
    signingKeyProviders: [createRemoteJwksSigningKeyProvider({ jwksUri: process.env.JWKS_URI! })],
    tokenVerification: { issuer: process.env.JWT_ISSUER, algorithms: ['RS256'] },
    reject: { missingToken: false, invalidToken: true },
    forward: { payload: false, token: false }, // the subgraphs receive only CABECALHOS_INTERNOS
  },
  genericAuth: autorizacaoPorCampo,

  // section 11
  maxTokens: 1000,
  blockFieldSuggestions: producao,
  disableIntrospection: producao,
  batching: false,
  graphiql: !producao,
  landingPage: false,

  // section 12
  cache: { type: 'localforage', driver: ['LOCALSTORAGE'] },
  responseCaching: cacheDeRespostas,

  // A subscription stays open. With a deadline, it would also bring the gateway down: in 1.16 the timer of an
  // answer that is not a promise is never cleared, and it ends in an unhandled rejection.
  upstreamTimeout: ({ executionRequest }) => (executionRequest?.operationType === 'subscription' ? undefined : 3_000),
  transportEntries: {
    '*.http': { headers: CABECALHOS_INTERNOS },
    interacoes: {
      headers: CABECALHOS_INTERNOS,
      options: {
        subscriptions: { kind: 'ws', location: '/graphql', options: { connectionParams: IDENTIDADE_NA_CONEXAO } },
      },
    },
  },

  plugins: () => [
    acompanharPedido(),
    limitarTaxa(operacoesPorMinuto, { atrasDeProxy: process.env.ATRAS_DE_PROXY === 'true' }),
    documentosRegistrados(documentos, { textoLivre: !producao }),
    identificar(),
    traduzirErros(),
    limitar({ custo: 1000, profundidade: 8, apelidos: 15 }, { mostrarCusto: !producao }),
    limitarAssinaturas(5),
    cacheHttp(),
    registrarOperacoes(),
  ],
});
