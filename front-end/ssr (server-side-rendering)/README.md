# Acervo SSR

Catálogo do acervo do Art Institute of Chicago, construído em Next.js com renderização híbrida.

O objetivo do projeto não é o catálogo em si: é demonstrar, em código executável, a **arquitetura de renderização híbrida (SSR)** — aquela em que o servidor entrega a primeira visita já renderizada, com o conteúdo dentro do HTML, e o cliente assume a navegação a partir daí, trocando apenas partes da tela.

É o terceiro de uma série. O primeiro projeto renderizava tudo no servidor e recarregava a cada clique. O segundo renderizava tudo no cliente e nunca recarregava. Este busca ficar com as duas vantagens, e o documento registra o que isso custa.

---

## Sumário

- [Autoria e política do repositório](#autoria-e-política-do-repositório)
- [Por que renderização híbrida aqui](#por-que-renderização-híbrida-aqui)
- [A arquitetura em uma frase](#a-arquitetura-em-uma-frase)
- [Ciclo de uma requisição](#ciclo-de-uma-requisição)
- [A fronteira servidor/cliente](#a-fronteira-servidorcliente)
- [Onde cada estado mora](#onde-cada-estado-mora)
- [Fonte de dados](#fonte-de-dados)
- [Stack](#stack)
- [O que mudou no Next 16](#o-que-mudou-no-next-16)
- [Convenções de nomenclatura](#convenções-de-nomenclatura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Rotas](#rotas)
- [Contratos da API](#contratos-da-api)
- [Estratégia de cache](#estratégia-de-cache)
- [Decisões de implementação](#decisões-de-implementação)
- [Direção visual](#direção-visual)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Deploy](#deploy)
- [Como comprovar que é híbrida](#como-comprovar-que-é-híbrida)
- [Comparação entre as três arquiteturas](#comparação-entre-as-três-arquiteturas)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Autoria e política do repositório

Este projeto é de autoria individual. O código precisa ser compreendido e defendido por quem assina o repositório — o que significa que cada decisão registrada aqui deve ser capaz de ser explicada oralmente, sem consulta.

Regras que valem para todo o histórico do repositório:

- **Nenhuma coautoria de ferramenta de IA.** Commits não levam `Co-Authored-By` de assistente, nem rodapé de geração automática, nem menção a assistente em mensagem de commit, descrição de pull request, comentário de código ou documentação.
- **Nenhum crédito de ferramenta em metadados.** Se o editor ou alguma extensão inserir rodapé automático, remova antes de commitar. Vale conferir com `git log --format='%B' -n 5` depois dos primeiros commits.
- **Nada entra sem ser entendido.** Trecho que você não saberia reescrever ou justificar não entra no repositório.
- **O README é parte do entregável.** Ele registra a arquitetura e precisa acompanhar o código; divergência entre documento e implementação é defeito.

---

## Por que renderização híbrida aqui

Os dois projetos anteriores são as posições extremas, e cada um resolve o problema do outro criando um novo.

No projeto em PHP, o servidor montava a página inteira a cada requisição. O conteúdo chegava no HTML, então buscadores indexavam e o primeiro pixel vinha cedo — mas todo clique descartava a página e montava outra, e a fluidez não existia.

No painel em React, o navegador assumia tudo depois do primeiro carregamento. A navegação ficou instantânea e o estado sobrevivia entre telas — mas o código-fonte entregue é uma `div` vazia, e quem não executa JavaScript não vê nada.

Um catálogo público precisa das duas coisas ao mesmo tempo. Precisa ser encontrado por buscador, porque é conteúdo. E precisa navegar com fluidez, porque as pessoas percorrem dezenas de obras numa sessão. É exatamente o vão que a arquitetura híbrida ocupa: **o servidor renderiza, o cliente assume**.

O domínio foi mantido igual ao do primeiro projeto de propósito. Mesmo produto, mesma API, mesmas URLs, mesmo visual. Com isso, a comparação final entre as arquiteturas tem uma variável só, e qualquer diferença medida é atribuível à arquitetura, não ao conteúdo.

### Requisitos que o projeto atende

| Requisito | Como é atendido |
|---|---|
| Consumir uma API externa | Art Institute of Chicago, chamada a partir do servidor |
| API sem autenticação | Feeds públicos: sem cadastro, sem chave |
| Demonstrar a arquitetura híbrida | Componentes de servidor, streaming, hidratação parcial, navegação no cliente |
| Projeto não muito complexo | Quatro rotas, uma fonte de dados, nenhum banco |
| Visual profissional | O mesmo sistema de design do projeto em PHP, para permitir comparação |

---

## A arquitetura em uma frase

> A primeira visita chega renderizada pelo servidor, com o conteúdo dentro do HTML; a partir daí o cliente assume o roteamento e busca apenas a descrição da árvore que mudou, sem nunca pedir outro documento.

```
PRIMEIRA VISITA — servidor
┌──────────┐  GET /obras/16568     ┌────────────────────────────────┐
│ Navegador│ ────────────────────▶ │ Servidor Next                  │
│          │                       │   componentes de servidor      │
│          │                       │     buscam na API ────────────────▶ api.artic.edu
│          │                       │   renderizam para HTML         │
│          │ ◀──── HTML em fluxo ── │   streaming progressivo        │
│          │                       └────────────────────────────────┘
│          │
│  conteúdo visível e indexável já aqui, antes de qualquer JS
│          │
│          │ ◀──── JS dos componentes de cliente
│          │       hidratação: só as ilhas interativas
└──────────┘

NAVEGAÇÕES SEGUINTES — cliente
┌─────────────────────────────────────────────────────────────┐
│  <Link> ──▶ roteador no cliente ──▶ busca o payload RSC      │
│                                      (descrição da árvore,   │
│                                       não HTML, não JSON)    │
│                                              │               │
│                                              ▼               │
│   troca parcial: o layout permanece, só o conteúdo muda      │
└─────────────────────────────────────────────────────────────┘
```

Repare no que trafega em cada momento. Na primeira visita, HTML. Nas seguintes, a descrição serializada da árvore de componentes — nem o documento completo do projeto em PHP, nem o JSON cru do painel em React. É uma terceira coisa, e entender isso é metade do trabalho.

---

## Ciclo de uma requisição

Tomando `GET /obras?q=monet&pagina=2` numa primeira visita:

1. **O servidor recebe a requisição.** Não há documento estático a servir: a rota corresponde a um componente de servidor que precisa executar.
2. **O componente de servidor lê os parâmetros de busca** e chama a camada de dados. Esse código roda apenas no servidor e nunca é enviado ao navegador — a chave de API, se houvesse, ficaria segura aqui.
3. **A camada de dados consulta a API.** Como quem faz a requisição é o servidor, não há política de mesma origem no caminho.
4. **O servidor renderiza e transmite em fluxo.** O layout e o cabeçalho saem primeiro; os trechos que dependem de dados lentos são enviados quando ficam prontos, substituindo o esqueleto exibido no lugar. O navegador começa a pintar antes de a resposta terminar.
5. **O HTML chega completo em conteúdo.** Título, obras, metadados: tudo presente no código-fonte, como no projeto em PHP.
6. **A hidratação acontece apenas nas ilhas interativas.** O JavaScript enviado cobre só os componentes marcados como de cliente, não a página inteira.
7. **A partir daqui, o roteador do cliente assume.** O próximo clique não gera requisição de documento.

Os passos 4 e 6 são os que nenhuma das duas arquiteturas anteriores executa, e são o ponto do projeto.

---

## A fronteira servidor/cliente

Esta é a principal decisão de arquitetura do projeto, e é onde a maioria dos projetos em Next erra — marcando tudo como componente de cliente por hábito e perdendo justamente o que a arquitetura oferece.

A regra: **componente de servidor é o padrão; componente de cliente é exceção justificada.** Só vira cliente o que precisa de estado, de evento do navegador ou de API do navegador.

| Parte | Onde roda | Por quê |
|---|---|---|
| Página da listagem, página da obra, página inicial | Servidor | Buscam dados e produzem conteúdo indexável. Zero JavaScript enviado. |
| Grade de obras, ficha de metadados, cabeçalho, rodapé | Servidor | São marcação a partir de dados. Não têm interação. |
| Campo de busca e filtro de departamento | Servidor, dentro de um `<form>` | O formulário navega por `GET`, exatamente como no projeto em PHP. Não precisa de JavaScript. |
| Botão de alternar densidade da grade | Cliente | Guarda preferência e reage a clique. |
| Visualizador de imagem ampliada | Cliente | Precisa de teclado, foco e gesto. |
| Indicador de navegação em curso | Cliente | Depende do estado de transição do roteador. |

Repare numa consequência interessante: o formulário de busca continua sendo um `<form method="GET">` comum, igual ao do projeto em PHP. A diferença é que o roteador intercepta a navegação resultante e troca só o conteúdo. **O mesmo HTML, comportamento diferente** — e ele continua funcionando se o JavaScript falhar, o que o painel em React não conseguia.

---

## Onde cada estado mora

| Estado | Onde mora | Por quê |
|---|---|---|
| Dados das obras | Servidor, no momento da renderização | Não existe "estado" de dados no cliente: a página é recalculada no servidor quando os parâmetros mudam |
| Busca, departamento, página | Query string, lida pelo componente de servidor | O servidor precisa dela para renderizar. Guardar no cliente quebraria a renderização inicial |
| Obra selecionada | Segmento de rota (`/obras/[id]`) | Precisa de URL própria, indexável e compartilhável |
| Densidade da grade | Estado local do componente de cliente, com persistência | Preferência visual, irrelevante para o servidor |

Compare com o painel em React, onde havia uma camada inteira de cache de dados no cliente. Aqui ela desaparece: **o servidor é a fonte da verdade e o cache dele é explícito**. Essa é a simplificação mais subestimada da arquitetura híbrida, e vale destacar na defesa.

---

## Fonte de dados

**Art Institute of Chicago API** — `https://api.artic.edu/api/v1`

A mesma do primeiro projeto. Pública, sem cadastro e sem chave, com metadados em CC0 e imagens servidas por um servidor IIIF próprio. A documentação pede que o cliente se identifique no cabeçalho `AIC-User-Agent`.

> **Um achado que vale um parágrafo no trabalho.** Esta API funciona quando chamada por um servidor e falha quando chamada pelo navegador: ela não libera CORS e tem verificação de bot na frente. Foi o que impediu reaproveitá-la no projeto em SPA, que precisou trocar de fonte. Aqui ela volta a servir, porque a requisição parte do servidor outra vez.
>
> A restrição nunca foi da API: era de onde a requisição parte. É um caso concreto de arquitetura determinando quais integrações são possíveis, e é o tipo de consequência de segunda ordem que um trabalho de arquitetura deve saber apontar. Antes de escolher qualquer API para um front-end, pergunte de onde ela será chamada.

---

## Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Framework | Next.js 16 com App Router | A implementação de referência da arquitetura híbrida |
| Biblioteca | React 19 | Componentes de servidor são um recurso do React, exposto pelo framework |
| Linguagem | TypeScript | Mantida do projeto anterior, para que a arquitetura seja a única variável que muda |
| Estilo | CSS Modules com variáveis | Mesmos tokens do projeto em PHP, o que torna a comparação visual honesta |
| Dados | `fetch` nativo em componentes de servidor | Não há necessidade de biblioteca de cliente para dados: quem busca é o servidor |
| Bundler | Turbopack | Padrão e estável no Next 16 |

Nenhuma dependência exige conta, chave ou plano pago.

O que **não** entra, e o motivo: biblioteca de estado global, porque não há estado global; biblioteca de cache de dados no cliente, porque o cache é do servidor e explícito; biblioteca de requisição, porque `fetch` basta. Remover camadas que o projeto anterior precisava é resultado da arquitetura, não economia — e vale dizer isso em voz alta na apresentação.

---

## O que mudou no Next 16

**Leia esta seção antes de procurar tutorial na internet.** A maior parte do material disponível descreve o Next 14 ou 15, e os pontos abaixo mudaram de forma incompatível. Seguir tutorial antigo é a principal fonte de confusão neste projeto.

- **Cache explícito.** O App Router cacheava por padrão e você desligava quando queria dado fresco. Agora é o contrário: busca fresca por padrão, e o cache é opt-in pela diretiva `'use cache'`. Toda explicação antiga sobre `revalidate` e comportamento implícito de `fetch` precisa ser lida com desconfiança.
- **`proxy.ts` no lugar de `middleware.ts`.** Se você não precisa de lógica no nível da requisição, não precisa de nenhum dos dois — mas saiba que o arquivo mudou de nome.
- **Turbopack estável e padrão.** Não há mais configuração de Webpack a fazer.
- **O gerador de projeto mudou os padrões.** `create-next-app` hoje entrega App Router, TypeScript, Tailwind e ESLint. Este projeto **recusa o Tailwind** e usa CSS Modules, para manter os mesmos tokens visuais do projeto em PHP — responda de acordo no assistente de criação.
- **Compilador do React disponível.** Ele memoriza componentes automaticamente. Ative e registre no README se notar diferença; não otimize à mão antes de medir.

Quando precisar de referência, use a documentação oficial da versão instalada, não artigos de blog.

---

## Convenções de nomenclatura

No App Router, **o nome da pasta é a URL**. Nomear pasta deixa de ser organização interna e passa a ser decisão de arquitetura, com efeito público e permanente. Daí esta seção existir, e daí as regras serem estritas.

| Elemento | Regra | Exemplo |
|---|---|---|
| Segmento de rota | Português, minúsculas, sem acento, hífen entre palavras | `app/obras/`, `app/sobre/` |
| Parâmetro dinâmico | Colchetes, nome curto em português | `app/obras/[id]/` |
| Arquivos do framework | Como o framework exige, sem variação | `page.tsx`, `layout.tsx`, `loading.tsx`, `error.tsx`, `not-found.tsx` |
| Pastas de código | Português, minúsculas, plural quando coleção | `componentes/`, `tipos/`, `estilos/` |
| Arquivo de componente | PascalCase, igual ao nome do componente exportado | `GradeObras.tsx` |
| Arquivo de função utilitária | camelCase | `formatarData.ts` |
| CSS Module | Mesmo nome do componente | `GradeObras.module.css` |
| Componente, variável, função | Português, camelCase ou PascalCase conforme o caso | `obrasFiltradas`, `FichaObra` |
| Tipo e interface | PascalCase, sem prefixo húngaro | `Obra`, `ResultadoBusca` — nunca `IObra` |
| Constante de módulo | SCREAMING_SNAKE_CASE | `CAMPOS_LISTA` |
| Variável booleana | Prefixo que indique estado | `estaCarregando`, `temImagem` |

Duas regras que resolvem a maioria das dúvidas:

**As URLs são idênticas às do projeto em PHP.** `/obras`, `/obras/16568`, `/sobre`. Isso não é detalhe: é o que permite comparar as duas implementações rota por rota, inclusive medindo a mesma URL nas duas e colocando os números lado a lado.

**Uma língua por camada, sem mistura na mesma linha.** Identificadores de domínio em português, porque o domínio é descrito em português no trabalho. Nomes exigidos pelo framework e pelas bibliotecas ficam como são. O que não se faz é `getObrasList` ou `buscarArtworks` — escolha a língua e mantenha dentro do identificador inteiro.

---

## Estrutura de pastas

```
acervo-ssr/
├── app/
│   ├── layout.tsx                   # layout raiz: html, head, cabeçalho, rodapé
│   ├── page.tsx                     # rota /
│   ├── globals.css
│   ├── loading.tsx                  # esqueleto global de carregamento
│   ├── error.tsx                    # limite de erro do cliente
│   ├── not-found.tsx                # 404
│   ├── obras/
│   │   ├── page.tsx                 # rota /obras — lista, busca, paginação
│   │   ├── loading.tsx              # esqueleto específico da grade
│   │   └── [id]/
│   │       ├── page.tsx             # rota /obras/[id] — ficha da obra
│   │       └── not-found.tsx        # obra inexistente
│   └── sobre/
│       └── page.tsx                 # rota /sobre — a arquitetura explicada
├── componentes/
│   ├── GradeObras.tsx               # servidor
│   ├── CartaoObra.tsx               # servidor
│   ├── FormularioBusca.tsx          # servidor, <form method="GET">
│   ├── Paginacao.tsx                # servidor
│   ├── FichaMetadados.tsx           # servidor
│   ├── Cabecalho.tsx                # servidor
│   ├── Rodape.tsx                   # servidor
│   ├── IndicadorNavegacao.tsx       # cliente
│   ├── AlternadorDensidade.tsx      # cliente
│   ├── VisualizadorImagem.tsx       # cliente
│   └── esqueletos/
│       ├── EsqueletoGrade.tsx
│       └── EsqueletoFicha.tsx
├── lib/
│   ├── artic.ts                     # busca na API e normalização
│   ├── imagem.ts                    # montagem de URL do IIIF
│   └── departamentos.ts             # lista fechada para o filtro
├── tipos/
│   ├── api.ts                       # formato cru da resposta da API
│   └── dominio.ts                   # Obra, ResultadoBusca
├── estilos/
│   └── tokens.css                   # mesmos tokens do projeto em PHP
├── public/
│   └── favicon.svg
├── next.config.ts
├── tsconfig.json
├── eslint.config.mjs
└── README.md
```

Convenção que organiza tudo: **a pasta `app` contém apenas roteamento e composição.** Lógica de dados vive em `lib`, marcação reutilizável em `componentes`, formatos em `tipos`. Um `page.tsx` que passe de umas poucas dezenas de linhas provavelmente está acumulando responsabilidade que pertence a outro lugar.

---

## Rotas

| Caminho | Tipo | Observação |
|---|---|---|
| `/` | Servidor | Obra em destaque e entradas recentes |
| `/obras` | Servidor | Busca, filtro e paginação por query string |
| `/obras/[id]` | Servidor | Ficha completa, com metadados gerados por obra |
| `/sobre` | Servidor | A arquitetura explicada dentro do produto |
| qualquer outro | — | 404 |

Parâmetros de consulta aceitos em `/obras`, idênticos aos do projeto em PHP:

| Parâmetro | Valores | Padrão |
|---|---|---|
| `q` | texto livre, recortado em 80 caracteres | vazio |
| `departamento` | um dos valores da lista fechada | vazio |
| `pagina` | inteiro de 1 a 40 | `1` |

Cada rota exporta `generateMetadata`, de modo que título, descrição e Open Graph sejam montados no servidor a partir dos dados reais da obra ou da busca. É isso que devolve ao projeto a indexação que o painel em React havia perdido — e, diferente de inserir meta tags por JavaScript, funciona para rastreador que não executa script.

---

## Contratos da API

### Listagem e busca

```
GET /artworks/search
```

| Parâmetro | Valor |
|---|---|
| `q` | termo digitado, omitido quando vazio |
| `page` | número da página, base 1 |
| `limit` | 12 |
| `fields` | `id,title,artist_title,date_display,image_id,thumbnail` |
| `query[bool][must][0][exists][field]` | `image_id` |
| `query[bool][must][1][term][department_title.keyword]` | departamento, quando houver filtro |

Resposta:

```jsonc
{
  "pagination": { "total": 2338, "limit": 12, "current_page": 1, "total_pages": 195 },
  "data": [
    {
      "id": 16568,
      "title": "Water Lilies",
      "artist_title": "Claude Monet",
      "date_display": "1906",
      "image_id": "3c27b499-af56-f0d5-93b5-a7f2f1ad5813",
      "thumbnail": { "width": 4000, "height": 4063, "alt_text": "...", "lqip": "data:image/gif;base64,..." }
    }
  ]
}
```

**Os colchetes de `query[...]` precisam chegar literais ao servidor da API.** Montar a query string codificando as chaves inteiras quebra o filtro em silêncio, e o sintoma é a listagem voltar a trazer obras sem imagem. Codifique apenas os valores.

### Detalhe

```
GET /artworks/{id}?fields=id,title,artist_title,artist_display,date_display,place_of_origin,
                          medium_display,dimensions,credit_line,department_title,
                          classification_title,style_title,is_public_domain,
                          image_id,thumbnail,term_titles,description
```

Devolve `{ "data": { ... } }`. O campo `description` vem em HTML e precisa ser limpo antes de exibir.

### Imagens

```
https://www.artic.edu/iiif/2/{image_id}/full/{largura},/0/default.jpg
```

Peça 400 px na grade e 1200 px na ficha. O campo `thumbnail.lqip` traz uma miniatura embutida em base64, útil como fundo enquanto a imagem carrega.

Configure os domínios de imagem em `next.config.ts` para poder usar o componente de imagem do framework, que cuida de dimensionamento e carregamento diferido.

---

## Estratégia de cache

No Next 16 nada é cacheado sem que você peça. Esta é a decisão de cache do projeto, e ela deve ser documentada porque é onde a arquitetura híbrida ganha ou perde.

| Dado | Tratamento | Justificativa |
|---|---|---|
| Ficha de uma obra | Cache longo, da ordem de horas | Metadados de acervo mudam raramente. É o caso mais claro de cache. |
| Listagem sem busca | Cache curto, da ordem de minutos | Muda pouco, mas não é imutável. |
| Listagem com termo de busca | Sem cache | O espaço de combinações é grande demais para valer armazenamento. |
| Lista de departamentos | Constante no código | Lista fechada, não justifica requisição. |

Duas observações que valem registro no trabalho:

**O cache aqui é do servidor e é compartilhado entre visitantes.** No painel em React, o cache ficava na memória de cada navegador e morria ao fechar a aba. A diferença de eficiência é grande e é consequência direta da arquitetura.

**Cacheie no nível certo.** Cachear a função que consulta a API é diferente de cachear a página inteira: a primeira reaproveita o dado entre rotas distintas, a segunda evita até o trabalho de renderizar. Escolha conscientemente e explique a escolha.

---

## Decisões de implementação

### Streaming e Suspense

O layout e o cabeçalho não dependem de dado externo, então não há motivo para a página inteira esperar a API. Envolva a grade e a ficha em `Suspense`, com os esqueletos de `componentes/esqueletos/`, e o navegador pinta a estrutura antes de a resposta terminar.

Isto é o que nenhuma das duas arquiteturas anteriores faz. O projeto em PHP esperava a API para então enviar a página inteira de uma vez; o painel em React enviava uma página vazia e preenchia depois. Aqui a página chega em partes, em ordem de importância.

### Tratamento de erro

| Situação | Tratamento |
|---|---|
| Obra inexistente | `notFound()` na página, que renderiza `not-found.tsx` com status 404 |
| API fora do ar ou lenta demais | `error.tsx` do segmento, mantendo cabeçalho e navegação utilizáveis |
| Rota inexistente | `not-found.tsx` da raiz |

Defina um tempo limite explícito na chamada à API. Sem ele, uma API lenta prende a renderização no servidor e a página não chega.

### Validação de entrada

Os parâmetros de consulta vêm da URL e são entrada não confiável, mesmo num projeto sem autenticação. Página convertida para inteiro e limitada ao intervalo; departamento conferido contra a lista fechada antes de ir para a API; termo recortado em comprimento.

### Tipagem da fronteira

`tipos/api.ts` descreve a resposta crua, com campos opcionais marcados como tal. `tipos/dominio.ts` descreve o que a aplicação usa. Uma função de normalização em `lib/artic.ts` converte entre os dois. Nenhum componente deve tocar no formato cru: assim, mudança na API se resolve em um arquivo.

Nenhum `any` no projeto. Quando o tipo não for conhecido, use `unknown` e estreite.

---

## Direção visual

**Idêntica à do projeto em PHP, de propósito.** Mesmos tokens, mesma tipografia, mesmo layout. Se o visual mudasse, a comparação de desempenho entre as arquiteturas perderia o sentido: não daria para saber se a diferença veio da arquitetura ou de uma imagem a mais.

Referência: o modernismo de Chicago, do New Bauhaus e do Institute of Design. Grade firme, cantos vivos, cor como sinalização e não decoração.

| Token | Valor | Uso |
|---|---|---|
| `--papel` | `#ECEDE8` | fundo, cinza-esverdeado frio |
| `--tinta` | `#1B2B34` | texto e faixas sólidas |
| `--tinta-suave` | `#5D6B72` | metadados e texto secundário |
| `--linha` | `#CDD0C8` | bordas de um pixel |
| `--cobalto` | `#1F4FD8` | links, botões e foco de teclado |
| `--sinal` | `#C8372A` | item ativo do menu e filtro aplicado |

Tipografia: **Archivo**, uma família só, explorada no eixo de largura — títulos em `font-stretch` de 112 a 125% com peso 800, corpo na largura normal com peso 400.

Layout: herói com passe-partout assimétrico na página inicial; grade em colunas, sem cartão e sem canto arredondado, preservando a proporção real de cada imagem; ficha em duas colunas assimétricas.

Copie `estilos/tokens.css` do projeto em PHP sem alteração. Divergência de valor entre os dois repositórios é defeito.

---

## Padrões de código

O objetivo não é seguir regra por seguir: é que qualquer trecho possa ser lido uma vez e compreendido.

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar. `obrasFiltradas`, não `obrsF`.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Nome revela intenção; se precisa de comentário para explicar o nome, troque o nome.

**Funções e componentes**

- Uma responsabilidade cada. Se o nome precisa de "e" para descrever, são duas.
- Retorno antecipado em vez de aninhar condições.
- No máximo três parâmetros; acima disso, passe um objeto nomeado.
- Componente que passa de cerca de 150 linhas provavelmente contém outro componente dentro.

**Valores**

- Nenhum número ou texto mágico no meio da lógica: extraia para constante nomeada.
- Nada de encadeamento opcional usado para esconder dado que nunca deveria faltar — trate a ausência explicitamente.

**Comentários**

- Comentário explica **por que**, nunca **o que**. Se descreve o que a linha faz, apague a linha de comentário ou reescreva o código.
- Decisão arquitetural merece comentário; operação óbvia, não.
- Nada de código comentado no repositório. O histórico do Git existe para isso.

**Estrutura**

- Importações agrupadas: biblioteca, depois projeto, depois estilo.
- Um componente exportado por arquivo.
- Nada de lógica de dados dentro de componente: ela vive em `lib`.

**Antes de abrir um commit**

- `npm run lint` e `npx tsc --noEmit` sem erro.
- Nenhum `console.log` esquecido.
- Nenhum `any`.
- Nenhum `TODO` sem tarefa correspondente registrada.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída.** Cada item do plano de tarefas vira exatamente um commit, com a aplicação funcionando antes e depois dele. Nada de acumular um dia de trabalho num commit só, e nada de commit que deixa o projeto quebrado.

### Formato da mensagem

Padrão Conventional Commits:

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

Tipos usados neste projeto:

| Tipo | Quando |
|---|---|
| `feat` | funcionalidade visível para quem usa |
| `fix` | correção de comportamento errado |
| `refactor` | muda estrutura sem mudar comportamento |
| `style` | formatação, CSS, espaçamento |
| `docs` | README e comentários |
| `chore` | configuração, dependências, scripts |
| `perf` | melhoria de desempenho mensurada |
| `test` | testes |

Exemplos aceitáveis:

```
feat(obras): adiciona paginacao preservando filtros na url
fix(artic): codifica apenas valores na query string do filtro
refactor(lib): extrai normalizacao da resposta para funcao propria
perf(imagem): reduz largura solicitada ao iiif na grade
docs(readme): registra estrategia de cache por tipo de dado
```

Exemplos recusados, e o motivo:

```
ajustes                      → não diz nada
feat: varias melhorias       → não é atômico
fix: corrigido o bug         → qual bug, e por quê
WIP                          → não vai para o repositório
```

### Regras do histórico

- **Mensagem em português**, sem acento, no imperativo: "adiciona", não "adicionado" nem "adicionando".
- **Assunto sem ponto final** e sem letra maiúscula inicial depois do tipo.
- **Corpo quando a decisão não for óbvia.** Explique o motivo e a alternativa descartada.
- **Nenhuma linha de coautoria ou de crédito de ferramenta**, conforme a política do repositório. Confira com `git log --format='%B'` depois dos primeiros commits.
- **Trabalho direto na `main`** é aceitável num projeto individual deste tamanho. Se preferir ramos, use `feat/<assunto-curto>` e integre com merge sem fast-forward, para que o histórico mostre o agrupamento.

---

## Plano de tarefas

Cada linha é um commit. A ordem importa: ela mantém o projeto executável do início ao fim, e cada etapa tem algo visível a mostrar.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Criar o projeto com App Router e TypeScript, recusando Tailwind | `chore: inicializa projeto next com app router e typescript` |
| 2 | Copiar tokens do projeto em PHP e montar o layout raiz | `feat(layout): adiciona layout raiz com cabecalho e rodape` |
| 3 | Escrever os tipos da API e do domínio | `feat(tipos): define contratos da api e do dominio` |
| 4 | Implementar a camada de dados com busca e detalhe | `feat(lib): implementa consulta ao acervo do art institute` |
| 5 | Página da listagem renderizada no servidor | `feat(obras): renderiza listagem no servidor` |
| 6 | Formulário de busca e filtro por departamento | `feat(obras): adiciona busca e filtro por departamento` |
| 7 | Paginação preservando os filtros na URL | `feat(obras): adiciona paginacao preservando filtros na url` |
| 8 | Página de detalhe da obra | `feat(obras): adiciona ficha completa da obra` |
| 9 | Metadados por rota com `generateMetadata` | `feat(seo): gera metadados por rota no servidor` |
| 10 | Esqueletos e limites de Suspense | `feat(ui): adiciona streaming com esqueletos de carregamento` |
| 11 | Páginas de erro e de não encontrado | `feat(erro): adiciona tratamento de 404 e falha de api` |
| 12 | Estratégia de cache por tipo de dado | `perf(cache): define cache explicito por tipo de dado` |
| 13 | Componentes de cliente: densidade da grade e visualizador | `feat(ui): adiciona interacoes no cliente` |
| 14 | Página `/sobre` com a arquitetura | `docs(sobre): adiciona pagina explicando a arquitetura` |
| 15 | Acessibilidade: foco, contraste, navegação por teclado | `fix(a11y): corrige foco e contraste em toda a aplicacao` |
| 16 | Medição comparativa e registro no README | `docs(readme): registra comparacao entre as tres arquiteturas` |

---

## Como executar

```bash
git clone https://github.com/<usuario>/acervo-ssr-next.git
cd acervo-ssr-next

npm install
npm run dev
```

Abra `http://localhost:3000`. Não há `.env` para preencher nem chave para solicitar: a única exigência é acesso à internet.

```bash
npm run build      # build de produção
npm start          # executa a build, que é como se deve medir desempenho
npm run lint
npx tsc --noEmit
```

Meça sempre sobre `npm start`, nunca sobre o servidor de desenvolvimento: ele não representa o comportamento de produção.

---

## Deploy

Diferente dos dois projetos anteriores, este precisa de um **ambiente de execução Node** — não basta hospedagem de arquivos estáticos, porque há renderização por requisição.

| Hospedagem | Observação |
|---|---|
| Vercel | Caminho mais curto: detecta o framework e configura sozinho |
| Contêiner | `next build` e `next start` atrás de um proxy reverso |
| Node em servidor próprio | Processo persistente com gerenciador de processos |

GitHub Pages **não serve**, porque só entrega arquivos estáticos. Se você quiser hospedagem estática, precisaria exportar o site inteiro como estático — o que elimina a renderização por requisição e transforma o projeto em outra arquitetura, a geração estática.

Que essa limitação exista é informação arquitetural, e vale registrar: **a renderização híbrida devolve o servidor para a equação.** Foi exatamente o custo que a SPA havia eliminado.

---

## Como comprovar que é híbrida

Roteiro para a defesa. A graça é que ela passa nos dois testes que separavam os projetos anteriores.

1. **Veja o código-fonte** com `Ctrl+U` numa página de obra. Título, artista, técnica e dimensões estão presentes — **igual ao projeto em PHP**, e ao contrário do painel em React, que mostrava uma `div` vazia.
2. **Abra a aba Rede e clique em um link** da grade. Não aparece requisição de documento: aparece a busca do payload da rota. **Igual ao painel em React**, e ao contrário do projeto em PHP.
3. **Desative o JavaScript** e navegue. As páginas continuam carregando e a busca continua funcionando, porque o formulário é um `form` comum. A navegação perde a fluidez e volta a recarregar — degradação graciosa, que nenhum dos dois extremos oferecia.
4. **Observe o carregamento com rede lenta**, no estrangulamento do navegador. O cabeçalho e a estrutura aparecem antes da grade, que entra depois no lugar do esqueleto. É o streaming em funcionamento.
5. **Compare o JavaScript transferido** com o do painel em React, na aba Rede. A diferença vem de só as ilhas interativas serem hidratadas.
6. **Recarregue duas vezes uma ficha de obra** e compare o tempo de resposta do servidor. A segunda deve ser mais rápida, pelo cache explícito.
7. **Rode o Lighthouse** nas mesmas URLs dos três projetos e monte a tabela da próxima seção.

---

## Comparação entre as três arquiteturas

Preencha com medições suas, sobre build de produção, na mesma máquina e na mesma condição de rede. **Esta tabela é a conclusão do conjunto** — vale mais que qualquer parágrafo de opinião.

| Critério | MPA (PHP) | SPA (React) | Híbrida (Next) |
|---|---|---|---|
| Conteúdo no HTML inicial | sim | não | sim |
| Navegação sem recarga | não | sim | sim |
| Funciona sem JavaScript | sim | não | parcialmente |
| Precisa de servidor | sim | não | sim |
| Pode consumir API sem CORS | sim | não | sim |
| Onde roda a renderização | servidor | cliente | ambos |
| Onde fica o cache de dados | servidor | navegador | servidor |
| LCP | medir | medir | medir |
| TTI | medir | medir | medir |
| JavaScript transferido | medir | medir | medir |
| Lighthouse SEO | medir | medir | medir |

Ao analisar, resista a declarar um vencedor absoluto. A conclusão defensável é condicional: para conteúdo público que precisa de indexação e de fluidez, a híbrida domina as outras duas; para uma ferramenta de sessão longa sem necessidade de busca orgânica, a SPA continua mais simples e mais barata de hospedar; para um site de conteúdo sem interação relevante, o MPA entrega quase o mesmo resultado com uma fração da complexidade.

---

## Vantagens e custos desta arquitetura

**O que se ganha**

- **Indexação e fluidez ao mesmo tempo**, que era o vão entre as duas arquiteturas anteriores.
- **Menos JavaScript no cliente**, porque componentes de servidor não são enviados ao navegador.
- **Streaming**, que permite pintar a estrutura antes de os dados chegarem.
- **Acesso a APIs que o navegador não alcança**, por CORS ou por proteção contra bot.
- **Segredos ficam no servidor**, o que torna viável consumir API com chave sem expô-la — limitação que a SPA não contorna.
- **Cache compartilhado entre visitantes**, em vez de um cache por navegador.

**O que se paga**

- **O servidor volta.** Há custo por requisição e infraestrutura a manter, que a SPA havia eliminado.
- **Modelo mental mais difícil.** Saber o que roda no servidor, o que roda no cliente e o que atravessa a fronteira é a maior fonte de erro em projetos Next, e não tem equivalente nas outras duas arquiteturas.
- **Hidratação não é de graça.** O navegador ainda precisa reconciliar o HTML recebido com os componentes interativos.
- **Depuração em duas metades.** Um erro pode estar no servidor, no cliente, ou na serialização entre eles.
- **Acoplamento ao framework.** O código em componentes de servidor é específico do Next de um jeito que uma SPA em React não é.

---

## Escopo

**Dentro**

- Quatro rotas renderizadas no servidor, com navegação no cliente
- Busca, filtro e paginação por query string, idênticos aos do projeto em PHP
- Metadados por rota gerados no servidor
- Streaming com esqueletos
- Cache explícito por tipo de dado
- Poucos componentes de cliente, cada um justificado
- Páginas de erro e de não encontrado
- Medição comparativa registrada no README

**Fora**

- Autenticação e área logada
- Banco de dados
- Ações de servidor e escrita de dados
- Testes automatizados
- Internacionalização

**Evoluções possíveis**

- Geração estática das fichas mais acessadas, comparando com a renderização por requisição
- `sitemap.xml` dinâmico, que só faz sentido porque as páginas são indexáveis
- Transformar em PWA, assunto da Unidade 4

---

## Critérios de pronto

- [ ] O código-fonte de `/obras/[id]` contém o conteúdo da obra, verificável com `Ctrl+U`
- [ ] Navegar pela grade não gera requisição de documento
- [ ] Com JavaScript desativado, as páginas carregam e a busca funciona
- [ ] Estrutura aparece antes dos dados em rede estrangulada
- [ ] Filtros e página sobrevivem a recarga e são compartilháveis por link
- [ ] `generateMetadata` ativo em todas as rotas, com título e descrição reais
- [ ] Todo componente de cliente tem justificativa escrita em comentário
- [ ] Cache definido por tipo de dado e documentado
- [ ] 404 e falha de API com páginas próprias, testadas
- [ ] `npm run lint` e `npx tsc --noEmit` sem erro, nenhum `any`
- [ ] Layout íntegro em 360 px, 768 px e 1440 px
- [ ] Navegação por teclado completa, foco sempre visível
- [ ] Tokens visuais idênticos aos do projeto em PHP
- [ ] Um commit por tarefa, no padrão definido, sem linha de coautoria de ferramenta
- [ ] Tabela comparativa preenchida com medições próprias

---

## Licença e créditos

Código sob licença MIT.

Dados e imagens pertencem ao **Art Institute of Chicago** e são acessados por sua API pública. Metadados sob CC0; o campo `description` sob CC BY 4.0. Projeto acadêmico, sem vínculo com a instituição.

Documentação da API: <https://api.artic.edu/docs/>
