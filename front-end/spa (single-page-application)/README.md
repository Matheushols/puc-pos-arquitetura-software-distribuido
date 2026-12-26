# Epicentro

**[Read this in English](#english)** · **[Ler em português](#português)**

Painel de monitoramento sísmico em tempo real, construído como Single Page Application em React.

O objetivo do projeto não é o painel em si: é demonstrar, em código executável, a **arquitetura Single Page Application (SPA)** — aquela em que o navegador carrega a aplicação uma única vez, assume o roteamento e passa a reescrever apenas partes da tela, sem nunca recarregar o documento.

O domínio foi escolhido para que a arquitetura fosse a resposta certa, e não uma preferência. Os dados mudam de minuto em minuto enquanto a pessoa observa, e a sessão acumula estado que uma recarga destruiria.

---

## English

**Epicentro** is a near-real-time earthquake monitoring dashboard, built as a Single Page Application in React. It polls the USGS feed and updates the map, list and charts without reloading, so the user keeps the filters, map position and selected event.

**Tech stack:** React 18, TypeScript (strict), Vite, React Router 7, TanStack Query, MapLibre GL JS, Recharts, CSS Modules, Vitest.

### Highlights

- **Server state and client state kept apart:** TanStack Query handles polling, caching and revalidation, while a small Flux-style store holds filters and alert thresholds.
- **Shareable filters:** they are written to the query string and validated when read back.
- **Typed API boundary** that handles the nullable fields in the USGS GeoJSON.
- **38 unit tests** for the reducer, API parsing, filters and utilities.
- **Ready for static hosting,** with the route fallback set up for Netlify, Vercel, GitHub Pages and Nginx.

### How to run

Requires Node 20 or later. No API key is needed.

```bash
npm install
npm run dev        # http://localhost:5173
npm test
npm run build
```

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [Por que uma SPA aqui](#por-que-uma-spa-aqui)
- [A arquitetura em uma frase](#a-arquitetura-em-uma-frase)
- [Ciclo de uma navegação](#ciclo-de-uma-navegação)
- [Onde cada estado mora](#onde-cada-estado-mora)
- [Fonte de dados](#fonte-de-dados)
- [Stack](#stack)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Rotas](#rotas)
- [Contratos da API](#contratos-da-api)
- [Decisões de implementação](#decisões-de-implementação)
- [Direção visual](#direção-visual)
- [O problema de SEO, sem disfarce](#o-problema-de-seo-sem-disfarce)
- [Acessibilidade](#acessibilidade)
- [Como executar](#como-executar)
- [Testes](#testes)
- [Deploy](#deploy)
- [Como comprovar que é uma SPA](#como-comprovar-que-é-uma-spa)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Por que uma SPA aqui

Escolher SPA sem justificar é o erro mais comum em trabalho de arquitetura. Três perguntas decidem, e este domínio responde sim às três.

**A sessão acumula estado?** Sim. Quem usa o painel aplica um filtro de magnitude, enquadra o mapa numa região, abre um evento no painel lateral e salva limiares de alerta. Isso é trabalho acumulado ao longo da visita.

**O dado muda enquanto a pessoa olha?** Sim. O feed do USGS é regenerado continuamente. Um painel de monitoramento precisa incorporar eventos novos sem interromper quem está olhando. Numa aplicação de múltiplas páginas, atualizar significaria recarregar — e recarregar jogaria fora tudo do parágrafo anterior: o enquadramento do mapa, o filtro, o item aberto.

**SEO é irrelevante?** Sim. Isto é uma ferramenta, não conteúdo a ser encontrado por buscador. A maior desvantagem da SPA simplesmente não se aplica, o que torna a escolha honesta em vez de conveniente.

É a diferença entre usar a arquitetura e demonstrá-la: aqui a renderização no cliente não é estilo, é requisito funcional.

### Requisitos que o projeto atende

| Requisito | Como é atendido |
|---|---|
| Consumir uma API externa | USGS Earthquake Hazards Program, chamada direto do navegador |
| API sem autenticação | Feeds GeoJSON públicos: sem cadastro, sem chave, com CORS liberado |
| Demonstrar bem a arquitetura SPA | Roteamento no cliente, divisão de código por rota, atualização parcial sob polling, estado de sessão preservado |
| Projeto não muito complexo | Três rotas, uma fonte de dados, nenhum back-end próprio |
| Visual profissional | Design system próprio, descrito na direção visual |

---

## A arquitetura em uma frase

> O navegador baixa a aplicação uma vez, assume o controle da URL e, a partir daí, troca apenas os pedaços da tela que mudaram — buscando dados quando precisa, sem jamais pedir outro documento ao servidor.

```
PRIMEIRA VISITA
┌──────────┐   GET /                      ┌──────────────┐
│ Navegador│ ───────────────────────────▶ │ Hospedagem    │
│          │ ◀─────────────────────────── │ (arquivos     │
│          │   index.html + JS + CSS      │  estáticos)   │
└──────────┘                              └──────────────┘
     │
     │ a aplicação inicializa e assume o roteamento
     ▼
NAVEGAÇÕES SEGUINTES — o servidor de origem não é mais consultado
┌─────────────────────────────────────────────────────────┐
│  History API  ──▶  React Router  ──▶  componente da rota │
│                                            │             │
│                                            ▼             │
│                                      TanStack Query      │
│                                       │         │        │
│                             cache ◀───┘         └──▶ fetch ──▶ earthquake.usgs.gov
│                                                          │
│  Store Flux (filtros, limiares, preferências)            │
│         │                                                │
│         ▼                                                │
│   re-render parcial: só o que mudou é repintado          │
└─────────────────────────────────────────────────────────┘
```

Compare com o projeto em PHP: lá, cada clique era uma requisição de documento e uma página inteira nova. Aqui, depois do primeiro carregamento, o que trafega é JSON.

---

## Ciclo de uma navegação

Tomando um clique em um evento da lista, que leva a `/evento/us7000abcd`:

1. **Clique** em um `<Link>` do React Router. O evento padrão do navegador é cancelado — nenhuma requisição de documento sai.
2. **History API** — `pushState` troca a URL na barra de endereços. O histórico do navegador é alimentado manualmente, para que voltar e avançar continuem funcionando.
3. **Router** — casa a nova URL com a rota `/evento/:id` e decide qual componente montar. A rota é aninhada dentro do layout do painel, então o mapa e os filtros **não são desmontados**: só o painel lateral troca.
4. **Suspense** — se o pedaço de código daquela rota ainda não foi baixado, o navegador o busca agora e exibe o estado de carregamento enquanto isso.
5. **TanStack Query** — o componente pede os dados do evento. Se a resposta já está em cache e ainda é considerada fresca, a tela pinta na hora e nenhuma requisição sai.
6. **Render parcial** — o React compara a árvore e repinta apenas o painel lateral. O enquadramento do mapa e o filtro aplicado permanecem exatamente como estavam.

O passo 6 é o ponto do projeto inteiro. É o que a arquitetura de múltiplas páginas não consegue fazer.

---

## Onde cada estado mora

Numa SPA, decidir onde guardar cada pedaço de estado é a principal decisão de arquitetura — e é onde a maioria dos projetos erra, jogando tudo num store global ou tudo em `useState`.

| Estado | Onde mora | Por quê |
|---|---|---|
| Lista de sismos, detalhe de um evento | TanStack Query | Isto é **cache de dados do servidor**, não estado da aplicação. Tem validade, precisa revalidar, pode ser recarregado a qualquer momento. Tratar como estado é a origem clássica de dado velho na tela. |
| Evento selecionado | Parâmetro de rota (`/evento/:id`) | Precisa ser compartilhável por link e sobreviver ao botão voltar. |
| Filtros: magnitude mínima, janela temporal, busca por local | Query string (`useSearchParams`) | Mesma razão. O link precisa reproduzir a tela inteira. |
| Enquadramento do mapa | Estado local do componente de mapa | Só interessa a ele, e persistir viewport em URL geraria ruído a cada arrasto. |
| Limiares de alerta, unidades, regiões monitoradas | Store Flux + `localStorage` | Pertencem ao usuário, atravessam rotas e precisam sobreviver ao fechamento da aba. |

Duas consequências que valem destaque na defesa do trabalho:

**O estado de interface precisa ser recolocado na URL de propósito.** No projeto em PHP, filtros moravam na query string porque não havia outro lugar possível — a arquitetura dava isso de graça. Aqui, se você guardar o filtro em `useState`, o link deixa de ser compartilhável e o botão voltar quebra. Usar `useSearchParams` é uma decisão deliberada de reconquistar uma propriedade que a outra arquitetura entregava sem esforço.

**Separar estado de servidor de estado de cliente é o que dá função real ao Flux.** O store não administra a lista de sismos — isso é trabalho do Query. Ele administra o que é genuinamente do usuário. Um store que apenas guarda resposta de API é cerimônia sem conteúdo, e é fácil de identificar numa avaliação.

---

## Fonte de dados

**USGS Earthquake Hazards Program** — `https://earthquake.usgs.gov/earthquakes/feed/v1.0/`

Escolhida por quatro motivos: é pública sem cadastro nem chave, libera CORS (o que é pré-requisito quando quem chama é o navegador), é atualizada continuamente, e entrega GeoJSON pronto para um mapa.

- Os feeds são regenerados de minuto em minuto. O campo `metadata.generated` informa o instante da geração.
- Volume típico: algumas centenas de eventos nas últimas 24 horas, poucas unidades na última hora.
- Cada evento traz magnitude, local descrito em texto, profundidade, horário, significância, nível de alerta, indicação de tsunami e relatos de percepção da população.

> Nota de arquitetura que vale um parágrafo no trabalho: **CORS é uma restrição que só existe nesta arquitetura.** No projeto MPA, quem chamava a API era o servidor, e política de mesma origem não se aplica a servidor. Ao mover a chamada para o cliente, a SPA herda uma classe inteira de problema — CORS, chave de API exposta no bundle, e dependência de o terceiro cooperar. Vale checar isso antes de escolher qualquer API para uma SPA: nem toda API pública aceita chamada de navegador.

### Mapa

**MapLibre GL JS** com estilo vetorial da **OpenFreeMap** (`https://tiles.openfreemap.org/styles/dark`), que serve tiles sem chave e sem cadastro. Alternativa mais leve, se quiser evitar a dependência do MapLibre: Leaflet com tiles raster da CARTO.

Os dados de base vêm do OpenStreetMap e exigem atribuição visível no mapa.

---

## Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Framework | React 18 | É o exemplo adotado pela própria disciplina e o de maior presença no mercado |
| Build | Vite 8 | Servidor de desenvolvimento instantâneo e divisão de código por rota sem configuração |
| Linguagem | TypeScript 7, modo `strict` | O GeoJSON do USGS tem campos nuláveis e opcionais; tipar a fronteira com a API é onde a tipagem mais se paga |
| Roteamento | React Router 7, modo declarativo | O React não é um framework de SPA por si: precisa de biblioteca externa para roteamento, o que o próprio material da disciplina destaca. A versão 6 tem avisos de segurança abertos no `npm audit`; a 7 mantém a mesma API declarativa e suporta React 18 |
| Estado de servidor | TanStack Query | Polling, cache, revalidação e deduplicação de requisições sem escrever infraestrutura |
| Estado de cliente | Context + `useReducer` | Implementa o ciclo Flux — ação, reducer, store — sem trazer Redux para administrar cinco campos |
| Mapa | MapLibre GL JS 6 | Vetorial, com fonte de tiles gratuita e sem chave |
| Gráficos | Recharts 2 | Histograma temporal |
| Estilo | CSS Modules | Escopo por componente sem runtime nem dependência extra |
| Fonte | IBM Plex Sans via `@fontsource` | Servida junto com a build, sem depender de CDN de terceiros |
| Testes | Vitest | Mesmo pipeline do Vite; roda a lógica pura sem navegador |

Nenhuma dependência exige conta, chave ou plano pago.

### Sobre Redux

A ementa cobra arquitetura Flux. Context com `useReducer` **é** Flux: ação despachada, reducer puro, store único, fluxo unidirecional. Redux acrescenta middleware, devtools e ecossistema — valiosos num aplicativo grande, desproporcionais para cinco campos de preferência.

Se quiser o nome no currículo, trocar por Redux Toolkit custa pouco e não muda a arquitetura. O que importa documentar é **por que** o store existe e o que ele não administra.

### Sobre WebAssembly

Não entra aqui, e vale registrar o motivo. WebAssembly resolve gargalo de CPU: jogos 3D, realidade aumentada, edição de imagem e vídeo. Este painel é dominado por rede e por manipulação de DOM, e o WASM ainda depende de interoperação com JavaScript para tocar o DOM — o que adicionaria custo em vez de removê-lo. Usar WASM aqui seria pagar o preço sem receber o benefício, e justamente nas métricas que este README discute.

---

## Estrutura de pastas

```
spa (single-page-application)/
├── index.html                      # único documento HTML do projeto inteiro
├── vite.config.ts
├── tsconfig.json                   # referências para tsconfig.app.json e tsconfig.node.json
├── vercel.json                     # fallback de rotas na Vercel
├── deploy/
│   ├── nginx.conf                  # fallback de rotas e cache no Nginx
│   └── copiar-404.mjs              # index.html -> 404.html para o GitHub Pages
├── public/
│   ├── favicon.svg
│   └── _redirects                  # fallback de rotas no Netlify
├── src/
│   ├── main.tsx                    # ponto de entrada: providers e render
│   ├── App.tsx                     # árvore de rotas e limite de erro
│   ├── routes/
│   │   ├── PainelLayout.tsx        # layout persistente: mapa, filtros, lista
│   │   ├── PainelIndex.tsx         # estado vazio do painel lateral
│   │   ├── EventoDetalhe.tsx       # rota aninhada /evento/:id
│   │   ├── Sobre.tsx               # carregada sob demanda
│   │   └── NaoEncontrado.tsx
│   ├── api/
│   │   ├── usgs.ts                 # busca, montagem de URL e normalização
│   │   └── tipos.ts                # tipos do GeoJSON do USGS e objeto de domínio
│   ├── hooks/
│   │   ├── useSismos.ts            # useQuery com polling e recuo progressivo
│   │   ├── useEvento.ts            # detalhe, semeado pelo cache do feed
│   │   ├── useFiltrosUrl.ts        # leitura e escrita dos filtros na query string
│   │   ├── useNovidades.ts         # eventos que chegaram desde o último polling
│   │   ├── useAlertasUsuario.ts    # eventos acima do limiar nas regiões monitoradas
│   │   ├── useTituloEFoco.ts       # document.title e foco a cada troca de rota
│   │   └── useAgora.ts             # relógio para "há 14 s"
│   ├── store/
│   │   ├── PreferenciasContext.tsx # provider, com estado e dispatch em contextos separados
│   │   ├── reducer.ts              # reducer puro, testável isoladamente
│   │   ├── acoes.ts                # criadores de ação tipados
│   │   └── persistencia.ts         # ponte com localStorage, com saneamento
│   ├── componentes/
│   │   ├── Mapa/                   # MapLibre, camadas e conversão para GeoJSON
│   │   ├── ListaEventos/
│   │   ├── FiltroBarra/
│   │   ├── Preferencias/           # controles que despacham ações para o store
│   │   ├── IndicadorAoVivo/
│   │   ├── Histograma/
│   │   ├── Cabecalho/
│   │   ├── LimiteErro/             # ErrorBoundary
│   │   └── ui/                     # botão, faixa de aviso, selo de magnitude, esqueleto
│   ├── utils/
│   │   ├── magnitude.ts            # faixas, cores e rótulos
│   │   ├── formato.ts              # data, profundidade, coordenadas
│   │   ├── filtro.ts               # filtragem no cliente
│   │   └── geo.ts                  # regiões monitoradas
│   └── estilos/
│       ├── tokens.css              # variáveis de cor, tipografia e espaço
│       └── global.css
└── README.md
```

Repare em `index.html` na raiz: **o projeto inteiro tem um único documento**. É o contraste mais direto com o projeto em PHP, onde cada rota produzia um documento diferente.

---

## Rotas

| Caminho | Componente | Observação |
|---|---|---|
| `/` | `PainelLayout` + `PainelIndex` | Mapa, filtros e lista. Painel lateral em estado vazio. |
| `/evento/:id` | `PainelLayout` + `EventoDetalhe` | Rota aninhada: o layout **não** remonta, só o painel lateral troca. |
| `/sobre` | `Sobre` | Carregada sob demanda, com `lazy` e `Suspense`. |
| `*` | `NaoEncontrado` | 404 resolvido no cliente. |

Parâmetros de consulta aceitos em qualquer rota do painel, todos refletidos na interface e preservados na navegação:

| Parâmetro | Valores | Padrão |
|---|---|---|
| `mag` | número de 0 a 10 | `2.5` |
| `janela` | `hora`, `dia`, `semana` | `dia` |
| `q` | texto livre, casado contra o campo de local | vazio |
| `alerta` | `1` para mostrar só eventos com alerta emitido | ausente |

O aninhamento de `/evento/:id` dentro do layout do painel não é detalhe de organização: é o mecanismo que garante que abrir um evento não recarrege o mapa. Vale deixar isso explícito na apresentação.

---

## Contratos da API

### Feeds de resumo

```
GET https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/{magnitude}_{periodo}.geojson
```

`magnitude` aceita `all`, `1.0`, `2.5`, `4.5` ou `significant`. `periodo` aceita `hour`, `day`, `week` ou `month`.

O painel mapeia a janela temporal escolhida para o feed correspondente e aplica o filtro de magnitude no cliente, o que evita refazer a requisição a cada ajuste do controle deslizante.

```jsonc
{
  "metadata": { "generated": 1764123932000, "count": 198, "status": 200 },
  "features": [
    {
      "id": "ci41263456",
      "properties": {
        "mag": 1.01,
        "place": "3 km WNW of Irwindale, CA",
        "time": 1764120000000,      // epoch em milissegundos, UTC
        "updated": 1764120300000,
        "url": "https://earthquake.usgs.gov/earthquakes/eventpage/ci41263456",
        "detail": "https://earthquake.usgs.gov/.../ci41263456.geojson",
        "felt": null,               // relatos da população
        "cdi": null,                // intensidade percebida
        "mmi": null,                // intensidade instrumental
        "alert": null,              // green | yellow | orange | red | null
        "status": "automatic",
        "tsunami": 0,
        "sig": 16,                  // significância, 0 a 1000
        "magType": "ml",
        "title": "M 1.0 - 3 km WNW of Irwindale, CA"
      },
      "geometry": {
        "type": "Point",
        "coordinates": [-117.96583, 34.11417, 9.56]  // longitude, latitude, profundidade em km
      }
    }
  ]
}
```

### Detalhe de um evento

Cada feature traz em `properties.detail` a URL do GeoJSON completo daquele evento. Use esse campo em vez de montar a URL por conta própria: ele já vem pronto e continua válido se o USGS mudar o formato.

### Armadilhas desta API

Vale tipar e tratar cada uma destas, porque todas aparecem em dados reais:

- **`mag` pode ser `null`** em eventos muito pequenos. Qualquer formatação ou comparação precisa lidar com isso.
- **`alert` é `null` na maioria dos eventos.** Só sismos significativos recebem classificação.
- **A ordem das coordenadas é `[longitude, latitude]`**, não o contrário. É o erro número um de quem trabalha com GeoJSON, e o sintoma é um mapa com marcadores no oceano.
- **O terceiro elemento é profundidade em quilômetros**, não altitude.
- **`time` é epoch em milissegundos no fuso UTC.** Converter para o fuso local é decisão de interface, e o store guarda a preferência.
- **`status` pode ser `automatic`**, ou seja, o evento ainda não foi revisado por um sismólogo e seus números podem mudar. Vale sinalizar isso na interface — é informação honesta e mostra leitura atenta da documentação.

### Polling educado

O feed é regenerado de minuto em minuto, então consultar a cada 60 segundos é o intervalo adequado. Três cuidados:

1. Compare `metadata.generated` com o valor anterior e descarte a atualização se nada mudou, evitando re-render inútil.
2. Pause o polling quando a aba está em segundo plano, com `document.visibilityState`. O TanStack Query faz isso por padrão, e vale manter.
3. Em caso de erro, recue progressivamente em vez de insistir no mesmo intervalo.

---

## Decisões de implementação

### Divisão de código por rota

```tsx
const Sobre = lazy(() => import('./routes/Sobre'));
```

O custo do bundle é o calcanhar de Aquiles da SPA. Fatiar por rota e envolver em `Suspense` é a mitigação mais básica, e deixar isso visível na aba Rede — um arquivo novo baixado ao entrar em `/sobre` — é uma boa demonstração durante a apresentação.

### Estados de carregamento, erro e vazio

A aplicação de múltiplas páginas não tem tela intermediária: ou a página chegou, ou não chegou. A SPA transfere essa responsabilidade para você, e projetar o tempo vazio passa a ser trabalho de arquitetura.

| Situação | Tratamento |
|---|---|
| Primeira carga da lista | Esqueleto com a forma da tabela, não um spinner centralizado |
| Revalidação em segundo plano | Dado anterior permanece na tela; o indicador "ao vivo" pulsa |
| Falha de rede | Faixa discreta informando que o feed não respondeu, mantendo o último dado visível e indicando a hora da última atualização bem-sucedida |
| Filtro sem resultado | Mensagem que diz o que fazer, com ação para limpar o filtro |
| Rota inexistente | Página 404 própria, com caminho de volta ao painel |

Um detalhe que diferencia: em falha de rede, **não limpe a tela**. Mostrar o último dado conhecido com a hora de validade é mais útil do que um erro em tela cheia, e é o comportamento esperado de uma ferramenta de monitoramento.

### Limite de erro

Um `ErrorBoundary` em volta da árvore de rotas evita que uma exceção em um componente derrube a aplicação inteira para tela branca. Numa SPA esse risco é real e não existe no MPA, onde cada página é um processo isolado no servidor.

### Tipagem da fronteira

Tipos escritos à mão em `api/tipos.ts`, com campos opcionais marcados como tal, e uma função de normalização que converte a resposta crua em um objeto de domínio da aplicação. Nenhum componente deve tocar no GeoJSON original: assim, uma mudança na API se resolve em um arquivo.

### Performance

- Memoize a lista filtrada com `useMemo`: o filtro de magnitude roda a cada movimento do controle deslizante.
- Se a lista passar de algumas centenas de linhas, vale virtualizar.
- Os marcadores do mapa devem ser atualizados por diferença, não recriados a cada ciclo de polling.
- Meça com o React DevTools Profiler e registre o resultado no README. Um número medido vale mais que uma afirmação.

### O que foi feito, e o que foi medido

- **Divisão do bundle.** Além de `/sobre`, o mapa e o histograma também são carregados com `lazy`, para que a tabela pinte antes de o MapLibre terminar de baixar. Tamanhos medidos na build de produção, com gzip: bundle principal 77 KB, mapa 293 KB, histograma 102 KB, rota `/sobre` 1,3 KB. O worker do MapLibre (551 KB sem compressão) é um arquivo à parte.
- **Polling.** Intervalo de 60 s. Se `metadata.generated` não mudou, o hook devolve a mesma referência e nada re-renderiza. A cada ciclo que falha, o intervalo dobra (1, 2, 4 e 8 min) e volta a 60 s no primeiro sucesso.
- **Lista longa.** Em vez de virtualizar, a tabela pagina de 150 em 150 linhas. Uma semana com todas as magnitudes chega a alguns milhares de eventos; paginar mantém a tabela semântica e navegável por teclado, sem outra dependência.
- **Mapa.** Uma única fonte GeoJSON atualizada com `setData`, sem recriar marcadores. A seleção é uma camada filtrada pelo id: abrir um evento desenha um anel no marcador sem mover a câmera.
- **Worker do MapLibre.** A versão 6 localiza o worker a partir do próprio arquivo, o que quebra quando o Vite pré-empacota a dependência. A URL é informada com `setWorkerUrl` e um import `?url`, que funciona em desenvolvimento e na build.
- **Histograma em uma cor só.** Validadas como paleta categórica sobre o fundo escuro, as cores `--m-alta` e `--m-severa` ficam próximas demais (ΔE 11,8, abaixo do mínimo de 15). Empilhar as faixas por cor seria ilegível; o histograma usa uma série neutra, e o tooltip mostra a maior magnitude de cada intervalo. As cores de magnitude continuam onde a cor sempre vem acompanhada do número e do tamanho do marcador.
- **Histórico do navegador.** Mudanças contínuas (controle deslizante, texto) substituem a entrada do histórico; escolhas discretas (janela, alerta) criam uma entrada nova. Assim o botão voltar desfaz decisões, e não cada pixel arrastado.
- **Profiler.** A medição com o React DevTools Profiler ainda não foi registrada.

---

## Direção visual

A escolha é um painel escuro, e ela é funcional antes de ser estética: mapas e dados densos têm leitura melhor sobre fundo escuro, e é o vernáculo das ferramentas de monitoramento, que costumam ficar abertas por horas.

**Paleta.** O fundo é ardósia azulada, não preto, para que as superfícies elevadas se distingam sem precisar de sombra.

| Token | Valor | Uso |
|---|---|---|
| `--fundo` | `#0F1A21` | plano de fundo da aplicação |
| `--painel` | `#16242D` | superfícies elevadas, barra lateral, cartões |
| `--linha` | `#243744` | divisórias de um pixel |
| `--texto` | `#E8EEF1` | texto principal |
| `--texto-suave` | `#8FA3AE` | rótulos e metadados |
| `--acento` | `#4BA3C7` | controles, links e foco de teclado |

**A cor da magnitude carrega informação**, e é a única cor saturada da interface. Nada mais no painel compete com ela.

| Faixa | Token | Valor |
|---|---|---|
| menor que 2.5 | `--m-baixa` | `#6E8A99` |
| 2.5 a 4 | `--m-media` | `#E0B84C` |
| 4 a 6 | `--m-alta` | `#E07A3C` |
| 6 ou mais | `--m-severa` | `#D1453B` |

Como cor sozinha não é acessível, a magnitude aparece sempre acompanhada do número, e o raio do marcador no mapa também cresce com ela.

**Tipografia.** IBM Plex Sans, uma família só, desenhada para contexto técnico. Números com `font-variant-numeric: tabular-nums`, de modo que as colunas de magnitude, profundidade e horário alinhem sem recorrer a fonte monoespaçada. Títulos em peso 600; corpo em 400; nada em caixa alta.

**Layout.**

```
┌──────────────────────────────────────────────────────────────┐
│ Epicentro          ● ao vivo · atualizado há 14 s            │
├────────────────┬─────────────────────────────────────────────┤
│  magnitude ≥   │                                             │
│  [———●——————]  │                 mapa                        │
│                │                                             │
│  janela        │                                             │
│  ( ) hora      ├─────────────────────────────────────────────┤
│  (•) dia       │  198 eventos · últimas 24 h                 │
│  ( ) semana    │  ──────────────────────────────────────────  │
│                │  M 4.2   32 km S de Hualien, TW    há 6 min │
│  [ buscar  ]   │  M 1.0   3 km WNW de Irwindale, CA há 9 min │
│                │  M 2.8   Islândia                  há 12 min│
└────────────────┴─────────────────────────────────────────────┘
```

Ao abrir um evento, uma terceira coluna entra à direita em telas largas; em telas estreitas ela cobre a lista, e o mapa encolhe para uma faixa no topo.

**Movimento.** Um só: o ponto do indicador "ao vivo" pulsa quando chega dado novo, e a linha do evento recém-inserido acende por um instante. Movimento que responde a uma mudança real tem função; transição em tudo que se move é ruído. `prefers-reduced-motion` desliga ambos.

---

## O problema de SEO, sem disfarce

Abra o código-fonte desta aplicação com `Ctrl+U`. Você verá aproximadamente isto:

```html
<div id="root"></div>
<script type="module" src="/assets/index-a1b2c3.js"></script>
```

Nenhum dado. Um rastreador que não execute JavaScript não encontra nada para indexar. Esta é a desvantagem estrutural da arquitetura, e o projeto a exibe em vez de escondê-la — inclusive porque o repositório do painel em PHP mostra o oposto no mesmo exercício.

O que **não** resolve: inserir `<title>` e meta tags dinamicamente via JavaScript. Isso ajuda quando o rastreador executa scripts, e não faz diferença quando ele não executa.

O que resolve, em ordem de custo: pré-renderização na build para rotas conhecidas; renderização no servidor com um framework como o Next.js; ou geração estática. Todas deslocam trabalho de volta para o servidor — que é, precisamente, o assunto da Unidade 3 da disciplina.

Neste projeto a limitação é aceita conscientemente, porque uma ferramenta de monitoramento não depende de busca orgânica. Registrar essa decisão, com o motivo, é mais valioso do que contorná-la.

---

## Acessibilidade

Uma SPA quebra por padrão coisas que o navegador resolvia sozinho. Cada item abaixo existe para consertar algo que a troca de página dava de graça:

- **Foco ao trocar de rota.** O navegador não move o foco numa navegação de cliente. Mova-o para o título da nova visão, ou o teclado continua preso onde estava.
- **Anúncio da mudança.** Use uma região `aria-live="polite"` para informar a chegada de eventos novos sem interromper a leitura em curso.
- **Título do documento.** Atualize `document.title` a cada rota, ou o histórico do navegador fica ilegível.
- **A lista é uma tabela de verdade**, com cabeçalhos associados, não uma pilha de `div`.
- **O mapa precisa de alternativa textual.** A lista ao lado cumpre esse papel, e isso deve estar declarado: toda informação do mapa está disponível em forma de texto.
- **Contraste conferido** em todos os pares de cor, inclusive nas quatro cores de magnitude sobre o fundo escuro.
- **Navegação completa por teclado**, com foco sempre visível em `--acento`.
- **`prefers-reduced-motion` respeitado** no indicador ao vivo e no destaque de linha nova.

---

## Como executar

Requer Node.js 20 ou superior.

```bash
cd "front-end/spa (single-page-application)"

npm install
npm run dev
```

Abra `http://localhost:5173`. Não há `.env` para preencher nem chave para solicitar: a única exigência é acesso à internet, para alcançar o feed do USGS e os tiles do mapa.

```bash
npm run build      # gera a pasta dist/ com os arquivos estáticos
npm run preview    # serve a build localmente, já com o fallback de rotas
npm run typecheck  # checagem de tipos sem gerar arquivos
```

---

## Testes

```bash
npm test
```

38 testes unitários em Vitest cobrem a lógica pura, onde mora o risco de regressão silenciosa:

| Arquivo | O que cobre |
|---|---|
| `src/store/reducer.test.ts` | cada ação do reducer, imutabilidade do estado anterior, saneamento do `localStorage` |
| `src/api/usgs.test.ts` | ordem `[longitude, latitude, profundidade]`, `mag` e `alert` nulos, `status`, URLs dos feeds, validação do id da rota |
| `src/utils/filtro.test.ts` | filtro por magnitude, texto sem acento e alerta; ida e volta dos filtros pela query string; valores inválidos na URL |
| `src/utils/utils.test.ts` | faixas de magnitude, formatação, regiões que cruzam o antimeridiano, recuo do polling e agrupamento do histograma |

Testes de interface ficam fora do escopo, como previsto. O comportamento de SPA foi verificado no navegador, pelo roteiro de [Como comprovar que é uma SPA](#como-comprovar-que-é-uma-spa).

---

## Deploy

A build produz arquivos estáticos. Qualquer hospedagem serve — mas há uma exigência que não é opcional e que é o espelho exato do projeto em PHP.

No MPA, o servidor reescrevia todos os caminhos para `index.php`. Aqui ele precisa reescrever todos os caminhos para `index.html`. Sem isso, abrir `/evento/us7000abcd` direto na barra de endereços devolve 404: esse caminho não existe como arquivo, e só o roteador no cliente sabe o que ele significa.

| Hospedagem | Configuração |
|---|---|
| Netlify | `public/_redirects` com a linha `/*  /index.html  200` (já incluído) |
| Vercel | `vercel.json` com uma regra de rewrite de `/(.*)` para `/index.html` (já incluído) |
| GitHub Pages | `npm run build:pages` copia `index.html` para `404.html`; defina também `base` no `vite.config.ts` se for repositório de projeto |
| Nginx | `try_files $uri $uri/ /index.html;` (ver `deploy/nginx.conf`) |

Que esta configuração seja necessária é, por si, uma evidência da arquitetura. Vale uma linha no README e uma menção na apresentação.

---

## Como comprovar que é uma SPA

Roteiro para a defesa, e o motivo de o projeto existir:

1. **Abra a aba Rede e navegue entre as rotas.** Nenhuma requisição do tipo `document` aparece. Só chamadas de dados. No projeto em PHP, cada clique gerava um documento novo.
2. **Veja o código-fonte** com `Ctrl+U`: uma `div` vazia. Coloque ao lado do código-fonte de uma página do painel em PHP, onde o conteúdo está todo presente. É a mesma comparação que a disciplina faz entre as arquiteturas, feita com dois projetos seus.
3. **Desative o JavaScript** e recarregue: tela branca. O inverso exato do MPA, que continuava funcionando por inteiro.
4. **Deixe o painel aberto por alguns minutos.** Eventos novos entram na lista sozinhos, enquanto o enquadramento do mapa, o filtro aplicado e o evento aberto permanecem intactos. Este é o comportamento que a arquitetura de múltiplas páginas não consegue entregar.
5. **Abra um evento** e observe que o mapa não pisca nem se reposiciona: a rota aninhada troca apenas o painel lateral.
6. **Entre em `/sobre`** e veja na aba Rede o pedaço de código daquela rota sendo baixado naquele instante — a divisão de código em funcionamento.
7. **Copie a URL** com filtro e evento abertos, cole em outra janela e confirme que a tela se reproduz. Prova de que o estado relevante vive na URL, e não na memória da aplicação.
8. **Desligue a rede** com o painel aberto. O último dado permanece na tela com a hora da última atualização, em vez de a aplicação quebrar.

---

## Vantagens e custos desta arquitetura

Apresentar os dois lados é parte do trabalho de arquitetura. O que existe é adequação ao problema, não superioridade abstrata.

**O que se ganha**

- **Atualização sem perder contexto.** Dado novo entra na tela enquanto filtro, enquadramento e seleção permanecem. É o requisito que motivou a escolha.
- **Navegação sem recarga.** Depois do primeiro carregamento, trocar de visão custa o tempo de renderizar, não o de buscar um documento.
- **Menos tráfego por interação.** Trafega JSON, não HTML completo com cabeçalho, menu e rodapé repetidos a cada clique.
- **Carga mínima no servidor.** A hospedagem só entrega arquivos estáticos. Não há renderização por requisição, o que torna o custo de infraestrutura quase independente do número de usuários.
- **Trabalho pesado no cliente é viável.** Filtrar, ordenar e agregar centenas de eventos acontece na máquina do usuário, sem ida e volta.

**O que se paga**

- **Indexação.** O conteúdo não existe no HTML entregue. Para um produto que dependesse de busca orgânica, isso seria eliminatório.
- **Tempo até a interatividade.** Antes do primeiro pixel útil, o navegador baixa, interpreta e inicializa a aplicação. O primeiro carregamento é mais lento que o de uma página renderizada no servidor.
- **Carga na máquina do usuário.** Quem renderiza é o navegador. Em dispositivo modesto, isso se nota.
- **Complexidade transferida para você.** Estados de carregamento, limites de erro, foco ao trocar de rota, título do documento, estado na URL: tudo isso o navegador resolvia sozinho e agora é código seu.
- **Dependência de CORS.** A SPA só consome APIs que aceitem chamada de navegador. A API usada no projeto anterior, por exemplo, não serviria aqui.
- **Fragilidade.** Sem JavaScript, não há aplicação. Uma exceção não capturada pode derrubar a tela inteira.

A conclusão prática: para uma ferramenta de monitoramento, de sessão longa, dado vivo e sem necessidade de busca orgânica, a SPA é a escolha certa. Para um catálogo público que precisa ser encontrado por buscadores, não seria — e é por isso que o projeto anterior foi construído na arquitetura oposta.

---

## Escopo

**Dentro**

- Três rotas com roteamento no cliente e rota aninhada para o detalhe
- Mapa interativo com marcadores dimensionados por magnitude
- Filtros de magnitude, janela temporal, texto e alerta, todos refletidos na URL
- Polling a cada 60 segundos, com pausa em aba inativa e recuo progressivo em erro
- Store Flux com limiares, unidades e regiões monitoradas, persistido em `localStorage`
- Histograma temporal dos eventos do período
- Divisão de código por rota
- Estados de carregamento, erro, vazio e offline

**Fora**

- Autenticação e qualquer área logada
- Back-end próprio ou banco de dados
- Renderização no servidor (é justamente o que o projeto não faz)
- Notificações push e service worker
- Testes automatizados de interface

**Evoluções possíveis**, em ordem de proveito para a disciplina:

- Medir Lighthouse nos dois projetos e tabelar LCP, TTI e bytes transferidos. A comparação entre as duas arquiteturas, com número, é a melhor conclusão que este par de repositórios pode produzir.
- Transformar em PWA com service worker, exibindo o último dado conhecido offline — conteúdo da Unidade 4.
- Reimplementar a rota do painel com renderização no servidor e comparar o primeiro carregamento — conteúdo da Unidade 3.

---

## Critérios de pronto

Marcados os itens verificados no navegador, com a build de produção servida por `npm run preview`. Os demais estão implementados, mas ainda não foram observados: eventos novos chegando por polling, a aba em segundo plano, um percurso completo só com teclado e o deploy em hospedagem real.

- [x] Navegar entre todas as rotas sem gerar nenhuma requisição do tipo `document`
- [x] Abrir um evento não remonta o mapa nem perde o enquadramento
- [x] Filtro e evento selecionado sobrevivem a recarga e são compartilháveis por link
- [x] Botão voltar e avançar do navegador funcionam em todas as transições
- [ ] Polling incorpora eventos novos sem piscar a tela nem perder o estado de sessão
- [ ] Aba em segundo plano não dispara requisição
- [x] Rede desligada mantém o último dado visível, com a hora da última atualização
- [x] Rota de `/sobre` baixa seu código sob demanda, verificável na aba Rede
- [x] Foco move para o título a cada troca de rota e `document.title` acompanha
- [x] Nenhum erro ou aviso no console em uso normal
- [x] Layout íntegro em 360 px, 768 px e 1440 px
- [ ] Navegação completa por teclado, com foco sempre visível
- [x] Nenhum `any` no código TypeScript
- [ ] Fallback de rotas configurado na hospedagem e link direto para `/evento/:id` funcionando em produção
- [x] Atribuição do OpenStreetMap visível no mapa

---

## Licença e créditos

Código sob licença MIT.

Dados sísmicos do **United States Geological Survey**, de domínio público. Mapa base da **OpenFreeMap**, com dados do **OpenStreetMap** e de seus colaboradores, sob ODbL — a atribuição deve permanecer visível na interface. Projeto acadêmico, sem vínculo com nenhuma das instituições.

Documentação dos feeds: <https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php>
