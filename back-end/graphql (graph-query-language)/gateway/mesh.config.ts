import { defineConfig, loadGraphQLHTTPSubgraph } from '@graphql-mesh/compose-cli';

// Where each subgraph's SDL comes from:
// - in the Docker Compose, from the running subgraph itself (_service { sdl });
// - with ESQUEMAS set (CI and tests), from the .graphqls files of the repository, with nothing running.
const ARQUIVOS: Record<string, string> = {
  anuncios: 'subgrafo-anuncios/src/main/resources/graphql/anuncios.graphqls',
  vendedores: 'subgrafo-vendedores/src/main/resources/graphql/vendedores.graphqls',
  precos: 'subgrafo-precos/src/main/resources/graphql/precos.graphqls',
  interacoes: 'subgrafo-interacoes/src/main/resources/graphql/interacoes.graphqls',
};
const raiz = process.env.ESQUEMAS;

export const composeConfig = defineConfig({
  subgraphs: Object.entries(ARQUIVOS).map(([nome, arquivo]) => ({
    sourceHandler: loadGraphQLHTTPSubgraph(nome, {
      endpoint: `http://${nome}:8080/graphql`,
      federation: true,
      ...(raiz ? { source: `${raiz}/${arquivo}` } : {}),
    }),
  })),
});
