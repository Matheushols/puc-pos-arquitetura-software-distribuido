# Arquiteturas de Front-end

**[Read this in English](#english)** · **[Ler em português](#português)**

Vitrine da série de projetos de arquitetura de front-end, construída em Gatsby com geração estática.

O objetivo do projeto não é a página em si: é demonstrar, em código executável, a **arquitetura de geração estática (SSG)** — aquela em que o HTML é produzido no momento da compilação, não no momento em que alguém acessa. O visitante recebe um arquivo pronto, e nenhum servidor executa código durante a visita.

É o quarto de uma série. Os três anteriores discutem *onde* o HTML é renderizado. Este desloca a pergunta para *quando*.

---

## English

This project is a **showcase site for the front-end series**, generated with Gatsby. The pages are written to disk at build time from Markdown files and GitHub API data, so no server code runs when someone visits.

**Tech stack:** Gatsby 5, React 18, GraphQL data layer, Markdown (`gatsby-transformer-remark`), CSS Modules, ESLint, GitHub Actions.

### Highlights

- **Custom data source:** the build reads repository data and the last commit of each project folder from the GitHub REST API, without a token.
- **Resilient build:** a network error or rate limit becomes a warning, and the page shows that the data is unavailable.
- **Self-hosted fonts,** so a visit does not depend on any third party.
- **CI** installs the dependencies, runs the linter and builds the site on every change.

### How to run

Requires Node 18 to 25.

```bash
npm install
npm run develop    # http://localhost:8000
npm run build      # generates public/
npm run serve      # serves the build on http://localhost:9000
```

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [Autoria e política do repositório](#autoria-e-política-do-repositório)
- [Por que geração estática aqui](#por-que-geração-estática-aqui)
- [A arquitetura em uma frase](#a-arquitetura-em-uma-frase)
- [Ciclo de vida: build e visita](#ciclo-de-vida-build-e-visita)
- [Fonte de dados](#fonte-de-dados)
- [Conteúdo em Markdown](#conteúdo-em-markdown)
- [Stack](#stack)
- [Convenções de nomenclatura](#convenções-de-nomenclatura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Direção visual](#direção-visual)
- [O herói: o gráfico das duas dimensões](#o-herói-o-gráfico-das-duas-dimensões)
- [Seções da página](#seções-da-página)
- [Decisões de implementação](#decisões-de-implementação)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Deploy](#deploy)
- [Como comprovar que é estática](#como-comprovar-que-é-estática)
- [Comparação entre as quatro arquiteturas](#comparação-entre-as-quatro-arquiteturas)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Autoria e política do repositório

Este projeto é de autoria individual. O código precisa ser compreendido e defendido por quem assina o repositório — cada decisão registrada aqui deve ser explicável oralmente, sem consulta.

Regras que valem para todo o histórico:

- **Nenhuma coautoria de ferramenta de IA.** Commits não levam `Co-Authored-By` de assistente, nem rodapé de geração automática, nem menção a assistente em mensagem de commit, descrição de pull request, comentário de código ou documentação.
- **Nenhum crédito de ferramenta em metadados.** Se o editor ou alguma extensão inserir rodapé automático, remova antes de commitar. Confira com `git log --format='%B' -n 5` depois dos primeiros commits.
- **Nada entra sem ser entendido.** Trecho que você não saberia reescrever ou justificar não entra no repositório.
- **O README acompanha o código.** Divergência entre documento e implementação é defeito.

---

## Por que geração estática aqui

Os três projetos anteriores respondem à mesma pergunta: onde o HTML é montado. No servidor, no cliente, ou nos dois. A geração estática responde outra: **quando**.

Aqui o HTML é montado antes de existir visitante. O `gatsby build` roda na sua máquina ou na esteira de publicação, consulta o que precisa consultar, escreve os arquivos e termina. O que vai ao ar é o resultado, não o programa que produz o resultado. Durante a visita, nada executa: nem no servidor, que não existe, nem lógica de montagem no cliente.

Para esta página, é a escolha certa por três motivos.

**O conteúdo é estável.** Uma vitrine de projetos muda quando você publica um projeto novo, não a cada minuto. Recalcular a mesma página a cada visita seria desperdício.

**Precisa ser rápida e indexável.** É a página que você vai linkar no currículo e no perfil do GitHub. Arquivo estático entregue por CDN é o limite inferior de latência possível — não existe arquitetura que carregue mais rápido, porque não há trabalho a fazer.

**Não tem interação que justifique servidor.** Não há busca, filtro de catálogo, formulário nem sessão. O pouco de interatividade que existe cabe no cliente.

E há o contraste que fecha o argumento da série: **esta página pode ser hospedada no GitHub Pages; o projeto em Next não pode.** A arquitetura determina onde o produto pode morar, e isso é verificável.

---

## A arquitetura em uma frase

> O HTML é escrito em disco durante a compilação, com os dados já embutidos; a publicação é uma cópia de arquivos, e a visita não executa nada além do navegador.

```
TEMPO DE BUILD — na sua máquina ou na esteira
┌───────────────────────────────────────────────────────────┐
│  gatsby build                                             │
│     │                                                     │
│     ├── lê Markdown do repositório ──┐                    │
│     │                                 ├──▶ camada GraphQL │
│     └── consulta a API do GitHub ────┘         │          │
│                        │                       ▼          │
│                        │              renderiza React     │
│                        │                  para HTML       │
│                        ▼                       │          │
│                 api.github.com                 ▼          │
│                                        public/*.html      │
└───────────────────────────────────────────────────────────┘
                              │
                      publicação: cópia de arquivos
                              ▼
TEMPO DE VISITA — nada executa do lado de lá
┌───────────────────────────────────────────────────────────┐
│  CDN entrega o .html pronto ──▶ navegador pinta           │
│  React hidrata para as partes interativas                 │
│  Nenhuma chamada à API do GitHub acontece aqui            │
└───────────────────────────────────────────────────────────┘
```

A linha divisória entre os dois blocos é o conceito inteiro. Tudo que depende de dado externo acontece acima dela.

---

## Ciclo de vida: build e visita

1. **`gatsby build` inicia.** O Gatsby monta uma camada de dados interna, alimentada por fontes.
2. **O Markdown do repositório é lido** e transformado em nós consultáveis.
3. **`gatsby-node.js` consulta a API do GitHub** e cria um nó por repositório, com estrelas, linguagem, descrição e data do último push.
4. **As páginas declaram suas consultas GraphQL.** O Gatsby resolve cada uma contra a camada de dados e injeta o resultado no componente.
5. **O React é renderizado para HTML em disco**, uma vez por página.
6. **A pasta `public/` fica pronta.** Dali em diante o projeto é um site estático comum.
7. **Na visita**, o navegador baixa o HTML, pinta, e em seguida o JavaScript hidrata a página para ativar as partes interativas.

O passo 3 é onde a arquitetura se define: **a consulta externa acontece uma vez por build, não uma vez por visitante.**

---

## Fonte de dados

**GitHub REST API** — `https://api.github.com`

Sem nenhuma credencial, o limite é de **60 requisições por hora por IP**.

**A série é um monorepo.** Os quatro projetos moram no mesmo repositório, `Matheushols/puc-pos-arquitetura-software-distribuido`, cada um numa pasta de `front-end/`. Por isso o build faz dois tipos de consulta:

```
GET https://api.github.com/repos/{usuario}/{repositorio}                         # uma vez
GET https://api.github.com/repos/{usuario}/{repositorio}/commits?path={pasta}&per_page=1   # uma por projeto
```

Campos utilizados:

| Campo | Origem | Uso na página |
|---|---|---|
| `full_name` | repositório | identificação |
| `description` | repositório | guardado no nó |
| `stargazers_count` | repositório | número exibido na faixa |
| `forks_count` | repositório | número exibido na faixa |
| `language` | repositório | guardado no nó |
| `html_url` e `default_branch` | repositório | link para a pasta do projeto |
| `commit.committer.date` | commits da pasta | data do último commit **daquele projeto**, formatada em português |

Estrelas e forks são do repositório inteiro, então se repetem nas quatro faixas; a data do último commit é por pasta. A etiqueta de linguagem vem do Markdown (`stack`), porque a linguagem que a API informa é a do monorepo inteiro, não a de cada projeto.

São cinco requisições por build — daria para rodar doze builds numa hora antes de esbarrar no limite. **Nenhum token é necessário**, e o projeto não tem `.env`. **O repositório precisa ser público**: privado, a API responde 404 e as faixas saem sem números.

Dois cuidados que entram no código, em `fontes/github.js`:

**O build não quebra por causa da API.** Erro de rede, tempo limite de 10 s, limite de requisições ou resposta não 2xx viram aviso no log (`reporter.warn`) e dado ausente. Cada pasta falha isoladamente. A faixa sem dados mostra "Dados do GitHub indisponíveis neste build". Build que falha por dependência externa é fragilidade desnecessária numa arquitetura cujo propósito é não depender de rede em produção.

**O cabeçalho `User-Agent` é obrigatório.** A API do GitHub recusa requisições sem ele.

---

## Conteúdo em Markdown

O texto da página — títulos, descrições de cada projeto, as linhas da tabela comparativa — fica em arquivos Markdown no próprio repositório, em `conteudo/`.

A separação é deliberada e vale explicar na defesa: **a API fornece dado, o Markdown fornece conteúdo.** Estrelas e data de commit são fatos que mudam sozinhos e precisam ser buscados. A descrição do que é a arquitetura MPA é texto autoral, versionado junto do código, revisável em pull request.

O Gatsby expõe as duas origens pela mesma camada GraphQL, e a página consulta as duas na mesma query sem saber de onde cada coisa veio. É a característica mais distintiva do Gatsby, e o material da disciplina a destaca.

A junção é declarada no schema, em `gatsby-node.js`: o campo `repositorio` do frontmatter aponta para o nó `RepositorioGithub` cuja `pasta` é igual à `pasta` do Markdown (`@link(by: "pasta", from: "pasta")`). Se a API falhou, o nó não existe e o campo vem `null`.

As linhas da tabela comparativa ficam no frontmatter de `conteudo/pagina/comparacao.md` como dado estruturado (`colunas` e `linhas`), e não como tabela Markdown, porque o destaque de coluna precisa saber a que coluna cada célula pertence.

---

## Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Gerador | Gatsby 5 | É o gerador estático que a disciplina ensina |
| Biblioteca | React 18 | Exigência do Gatsby 5 |
| Dados | `gatsby-node.js` com `fetch` nativo | Cria nós a partir da API no momento do build |
| Conteúdo | `gatsby-source-filesystem` e `gatsby-transformer-remark` | Lê `conteudo/` e expõe via GraphQL |
| Estilo | CSS Modules com variáveis | Sem dependência extra, escopo por componente |
| Fontes | `@fontsource/sora` e `@fontsource/inter`, só o subconjunto latino | Servidas pelo próprio site: a página funciona sem nenhuma rede externa na visita |
| Qualidade | ESLint 9 com regras de React e hooks | `npm run lint` antes de cada commit |
| Publicação | Nenhuma: o GitHub Actions só confere lint e build | O repositório é de estudo e testes; a arquitetura permitiria hospedagem estática, como no GitHub Pages |

Não há `gatsby-plugin-image`: a página não tem capturas de tela, e instalar o plugin sem imagem para processar seria dependência morta. Ele volta a fazer sentido junto da evolução "capturas de tela dos quatro projetos".

**Uma observação honesta sobre a escolha da ferramenta.** O Gatsby está em manutenção lenta: segue na versão 5, com publicação mais recente em junho de 2026, enquanto alternativas do mesmo nicho lançam versões a cada poucas semanas. A escolha aqui segue o material da disciplina, e isso é uma razão legítima num trabalho acadêmico. Saber dizer isso em voz alta na apresentação — que você conhece o estado do ecossistema e escolheu conscientemente — vale mais do que fingir que a questão não existe.

**Outra observação, sobre hidratação.** O Gatsby envia React ao navegador e hidrata a página, mesmo quando ela é quase toda estática. Existe suporte a hidratação parcial, mas confira o estado dele na documentação da versão instalada antes de contar com isso. Na prática, assuma que a página carrega JavaScript e mantenha a interatividade mínima — o que já é a decisão de escopo deste projeto.

---

## Convenções de nomenclatura

| Elemento | Regra | Exemplo |
|---|---|---|
| Rota | Português, minúsculas, sem acento | `/`, `/sobre` |
| Pasta de código | Português, minúsculas, plural quando coleção | `componentes/`, `estilos/`, `conteudo/` |
| Arquivos do Gatsby | Como o framework exige | `gatsby-config.js`, `gatsby-node.js`, `src/pages/index.js` |
| Arquivo de componente | PascalCase, igual ao componente exportado | `CardProjeto.jsx` |
| Função utilitária | camelCase | `formatarData.js` |
| CSS Module | Mesmo nome do componente | `CardProjeto.module.css` |
| Variável e função | Português, camelCase | `projetosOrdenados`, `buscarRepositorio` |
| Componente | Português, PascalCase | `GraficoEixos` |
| Constante de módulo | SCREAMING_SNAKE_CASE | `PASTAS_DA_SERIE` |
| Booleano | Prefixo que indique estado | `temDados`, `estaAtivo` |
| Tipo de nó no GraphQL | PascalCase, singular | `RepositorioGithub` |

Regra que resolve a maioria das dúvidas: **uma língua por identificador.** Nomes de domínio em português; nomes exigidos pelo Gatsby e pelas bibliotecas, como vêm. O que não se faz é `buscarRepoData` ou `getProjetos`.

---

## Estrutura de pastas

```
puc-pos-arquitetura-software-distribuido/       # o monorepo da série
├── .github/workflows/vitrine-ssg.yml           # na raiz, porque o GitHub só lê workflows dali
└── front-end/ssg (static-site-generation)/
    ├── conteudo/
    │   ├── projetos/
    │   │   ├── 01-mpa.md
    │   │   ├── 02-spa.md
    │   │   ├── 03-ssr.md
    │   │   └── 04-ssg.md
    │   └── pagina/
    │       ├── abertura.md
    │       └── comparacao.md                   # linhas da tabela no frontmatter
    ├── fontes/
    │   └── github.js                           # consultas à API, roda só no build
    ├── src/
    │   ├── pages/
    │   │   ├── index.jsx                       # a landing page e sua única consulta
    │   │   └── 404.jsx
    │   ├── componentes/
    │   │   ├── GraficoEixos.jsx                # o herói, SVG gerado no build
    │   │   ├── ArquiteturaNoGrafico.jsx        # ponto, rótulo e ligação de cada arquitetura
    │   │   ├── SecaoProjetos.jsx
    │   │   ├── CardProjeto.jsx
    │   │   ├── TabelaComparativa.jsx           # a única ilha interativa
    │   │   ├── FaixaAbertura.jsx
    │   │   ├── Cabecalho.jsx
    │   │   ├── Rodape.jsx
    │   │   └── Metadados.jsx                   # título, descrição e Open Graph
    │   ├── estilos/
    │   │   ├── tokens.css
    │   │   └── global.css
    │   └── utils/
    │       ├── formatarData.js
    │       └── eixos.js                        # posição de cada arquitetura, nas duas orientações
    ├── static/
    │   └── favicon.svg
    ├── gatsby-config.js
    ├── gatsby-node.js                          # schema e criação dos nós do GitHub
    ├── gatsby-browser.js                       # fontes e estilos globais
    ├── gatsby-ssr.js                           # lang="pt-BR" no HTML
    ├── eslint.config.mjs
    └── README.md
```

Convenção que organiza tudo: **`conteudo/` é editável sem tocar em código.** Mudar texto, descrição ou linha da tabela é editar Markdown e rodar o build. Acrescentar um quinto projeto pede, além do Markdown, duas linhas de código: a pasta em `PASTAS_DA_SERIE` (`gatsby-node.js`) e a posição do ponto em `POSICOES_POR_ARQUITETURA` (`utils/eixos.js`). As duas são deliberadas: a lista de pastas consultadas fica no código, e a geometria do gráfico não é conteúdo.

---

## Direção visual

O pedido é causar impacto positivo à primeira vista. A forma de conseguir isso não é acumular efeito, e sim ter **uma ideia visual forte derivada do próprio assunto** — e deixar todo o resto quieto em volta dela.

A ideia: a página inteira é organizada pela oposição **servidor e cliente**, representada por dois campos de cor que dividem a tela. Não é decoração; a cor carrega a informação que a página existe para comunicar.

### Paleta

| Token | Valor | Uso |
|---|---|---|
| `--noite` | `#161C30` | campo escuro, lado servidor |
| `--dia` | `#EDEFF2` | campo claro, lado cliente |
| `--tinta` | `#161C30` | texto sobre campo claro |
| `--tinta-clara` | `#E8EBF0` | texto sobre campo escuro |
| `--suave` | `#5F687C` | texto secundário sobre claro |
| `--suave-escuro` | `#8A93A8` | texto secundário sobre escuro |
| `--linha` | `#C9CFD8` | divisórias de um pixel sobre claro |
| `--linha-escura` | `#2C3550` | divisórias de um pixel sobre escuro |
| `--ouro` | `#F2A516` | acento único: estado atual, links, foco de teclado |

O ouro aparece pouco e sempre com função. Se houver mais de três ocorrências visíveis na mesma dobra, alguma delas é decoração e deve sair.

Contraste conferido pela fórmula do WCAG:

| Par | Razão |
|---|---|
| `--tinta` sobre `--dia` | 14,67 : 1 |
| `--tinta-clara` sobre `--noite` | 14,14 : 1 |
| `--suave` sobre `--dia` | 4,85 : 1 |
| `--suave-escuro` sobre `--noite` | 5,49 : 1 |
| `--ouro` sobre `--noite` | 8,18 : 1 |
| `--ouro` sobre `--dia` | 1,79 : 1 |

O `--suave` original, `#6B7489`, dava 4,06 : 1 e foi escurecido. O ouro sobre o campo claro não chega aos 3 : 1 exigidos de um indicador de foco, então ali ele nunca aparece sozinho: links são texto `--tinta` com sublinhado ouro, e o anel de foco ouro ganha um halo `--noite` em volta.

### Tipografia

Duas famílias com papéis claramente distintos:

- **Sora**, pesos 700 e 800, para títulos. Geométrica e técnica, combina com o assunto. Entrelinha curta e espaçamento negativo nos tamanhos grandes.
- **Inter**, pesos 400 e 500, para texto corrido, rótulos e tabela. Neutra, excelente em tamanho pequeno, com números tabulares ativados para as colunas numéricas.

Medida de linha abaixo de 70 caracteres. Nada em caixa alta.

### Layout

```
┌──────────────────────────────────────────────────────────────┐
│ ▓▓▓ campo escuro ▓▓▓                                         │
│                                                              │
│   Quatro arquiteturas                                        │
│   para o mesmo problema                                      │
│                                                              │
│   ┌────────────────────────────────────────────────┐         │
│   │                                                │         │
│   │        o gráfico das duas dimensões            │         │
│   │                                                │         │
│   └────────────────────────────────────────────────┘         │
├──────────────────────────────────────────────────────────────┤
│ ░░░ campo claro ░░░                                          │
│                                                              │
│   01 ─────────────────────────────┐                          │
│      MPA · PHP                    │  ★ 12   3 forks          │
│      Acervo                       │  último commit em        │
│      descrição em uma frase       │  12 de novembro de 2026  │
│                                   │  ver no repositório      │
│                                                              │
│   02 ─────────────────────────────┐                          │
│      SPA · React                  │  ★ 12   3 forks          │
│      ...                                                     │
├──────────────────────────────────────────────────────────────┤
│   tabela comparativa, largura total                          │
├──────────────────────────────────────────────────────────────┤
│ ▓▓▓ campo escuro ▓▓▓   rodapé                                │
└──────────────────────────────────────────────────────────────┘
```

Os cards de projeto não são caixas iguais com canto arredondado e sombra — esse é o visual genérico de qualquer página de produto. São **faixas de largura total**, numeradas porque a série tem ordem real, com uma régua separando o texto à esquerda dos dados do GitHub à direita. A numeração aqui é informação: os projetos foram feitos nesta sequência e um depende conceitualmente do anterior.

A data do último commit é absoluta ("em 12 de novembro de 2026"), não relativa ("há 3 dias"). Uma data relativa calculada no build ficaria errada a cada dia sem build novo — numa página estática, o texto não pode depender de quando é lido.

### Movimento

Um só momento, no carregamento: os eixos do gráfico se desenham e os quatro pontos aparecem em sequência, uma vez, em menos de um segundo. Nada mais na página se move sozinho. Transições existem apenas em resposta a clique ou foco. `prefers-reduced-motion` desliga a animação de entrada e mostra o gráfico já desenhado.

### Responsividade

Acima de 900 px, as faixas de projeto usam duas colunas ao lado da numeração (texto e dados do GitHub, separados por régua vertical) e o gráfico ocupa a largura do conteúdo. Abaixo disso, os dados descem para baixo do texto e o gráfico ganha uma versão vertical, com os eixos trocados: "quando" passa para a horizontal e "onde" para a vertical — não uma versão encolhida, que ficaria ilegível. As duas versões do SVG saem no HTML e uma media query escolhe qual mostrar, sem esperar JavaScript medir a tela. A tabela comparativa ganha rolagem horizontal, numa região focável pelo teclado.

Conferido em 360 px, 768 px e 1440 px.

---

## O herói: o gráfico das duas dimensões

É o elemento que precisa funcionar à primeira vista, e ele vem do conteúdo, não de efeito visual.

As quatro arquiteturas não se distinguem numa linha só. Distinguem-se em duas dimensões:

- **Onde** o HTML é produzido: servidor ou cliente.
- **Quando** é produzido: no build, na requisição, ou durante a navegação.

Dispostas num plano, elas ocupam posições distintas e a leitura é imediata:

```
         onde ──▶  servidor                    cliente
quando
  │
 build        ● SSG
  │           (Gatsby)
  │
 requisição   ● MPA            ● SSR
  │           (PHP)            (Next)
  │                                 ╲
 navegação                           ●───────● SPA
                                  (Next)   (React)
```

O SSR aparece duas vezes ligado por uma linha, porque é a única que ocupa dois pontos: renderiza no servidor na primeira visita e no cliente depois. Essa linha é o argumento da arquitetura híbrida, desenhado.

O SSG é o único acima da faixa de tempo de requisição — produzido antes de existir visitante. É o argumento deste projeto, desenhado.

Implementação: **SVG escrito à mão no componente**, com as posições vindas de `utils/eixos.js`. Gerado no build, sem JavaScript no cliente, sem biblioteca de gráfico. Cada ponto é um link âncora para a faixa do projeto correspondente, e o ponto do projeto atual recebe o ouro. Os rótulos (`SSG`, `Gatsby`) vêm do Markdown; só a geometria mora em `eixos.js`. A linha tracejada "o visitante chega aqui" separa o build do resto.

Acessibilidade: o SVG leva um `<title>` e um `<desc>` que descrevem a disposição em texto, e a mesma informação aparece na tabela comparativa logo abaixo, de modo que nada depende só do gráfico. O papel é `role="group"`, e não `role="img"`: `img` torna os filhos apresentacionais e esconderia os links dos pontos dos leitores de tela.

---

## Seções da página

A página é única. A ordem é esta:

1. **Abertura**, sobre campo escuro: título, uma frase de contexto e o gráfico.
2. **As quatro faixas de projeto**, sobre campo claro, em ordem. Cada uma traz nome, arquitetura, stack, uma frase do Markdown e os dados vindos do GitHub.
3. **Tabela comparativa**, largura total, com as linhas vindas do Markdown. É a única ilha interativa: permite destacar uma coluna para comparar.
4. **Rodapé**, sobre campo escuro: data do último build, licença e crédito dos dados.

A data do último build no rodapé não é detalhe decorativo: é a prova visível de que a página foi congelada num instante, e serve de gancho na apresentação.

---

## Decisões de implementação

### Criação dos nós a partir da API

Em `gatsby-node.js`, no gancho `sourceNodes`: busca o repositório da série uma vez, depois a data do último commit de cada pasta, e cria um nó `RepositorioGithub` por pasta. A lógica de rede fica em `fontes/github.js`, separada do gancho. Falha é tratada individualmente — uma pasta que não responde não derruba o build nem apaga os dados das outras.

O repositório e a lista de pastas são constantes no código (`REPOSITORIO_DA_SERIE` e `PASTAS_DA_SERIE`), não vêm de lugar nenhum. São quatro e são suas. Os tipos do schema são declarados explicitamente em `createSchemaCustomization`, para que a consulta continue válida mesmo num build em que a API não devolveu nada.

### Consultas GraphQL

A página faz **uma consulta** que traz, de uma vez, o Markdown dos projetos, o texto da abertura, a tabela comparativa, a data do build e os nós do GitHub, unidos pela pasta do projeto. Evite consulta por componente: fragmentar a consulta espalha a dependência de dados e dificulta enxergar o que a página precisa. A exceção é `Metadados.jsx`, que usa `useStaticQuery` para ler o `siteMetadata` porque é compartilhado pela página inicial e pela 404.

### A ilha interativa

A tabela comparativa é o único componente com estado. Mantenha-o pequeno e isolado: o resto da página não deve depender de nada que só exista depois da hidratação.

### Imagens

Se houver captura de tela dos projetos, use `gatsby-plugin-image`, que resolve dimensões e formatos no build. Nada de `<img>` apontando para arquivo grande sem dimensão declarada.

### Metadados

Título, descrição e endereço definidos no `siteMetadata` do `gatsby-config.js` e escritos no `<head>` pela Head API do Gatsby, em `Metadados.jsx`: título, descrição, canônico, favicon, Open Graph e cartão do Twitter. O `lang="pt-BR"` do documento vem do `gatsby-ssr.js`. Como tudo é estático, o que o buscador recebe é exatamente o que você escreveu — sem a ressalva que o projeto em SPA precisou fazer.

Não há `og:image`: a maioria das redes não aceita SVG como imagem de prévia, e a página não tem imagem rasterizada. Fica como evolução, junto das capturas de tela.

### Datas e hidratação

As datas são formatadas com fuso fixo, `America/Sao_Paulo`. A formatação roda duas vezes — no build e na hidratação, no navegador de quem visita —, e com o fuso do visitante as duas poderiam divergir, o que o React acusa como erro de hidratação.

---

## Padrões de código

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Se o nome precisa de comentário para ser entendido, troque o nome.

**Funções e componentes**

- Uma responsabilidade cada. Se o nome precisa de "e", são duas.
- Retorno antecipado em vez de aninhar condições.
- No máximo três parâmetros; acima disso, um objeto nomeado.
- Componente acima de cerca de 150 linhas provavelmente contém outro dentro.

**Valores**

- Nenhum número ou texto mágico na lógica: extraia para constante nomeada.
- As posições do gráfico vivem em `utils/eixos.js`, nunca embutidas no SVG.

**Comentários**

- Comentário explica **por que**, nunca **o que**.
- Decisão arquitetural merece comentário; operação óbvia, não.
- Nada de código comentado no repositório.

**Antes de cada commit**

- `npm run lint` sem erro.
- `gatsby build` conclui sem aviso novo.
- Nenhum `console.log` esquecido.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída.** Cada item do plano vira exatamente um commit, com o projeto buildando antes e depois dele.

### Formato

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

| Tipo | Quando |
|---|---|
| `feat` | funcionalidade visível |
| `fix` | correção de comportamento |
| `refactor` | muda estrutura sem mudar comportamento |
| `style` | formatação e CSS |
| `docs` | README, Markdown de conteúdo e comentários |
| `chore` | configuração, dependências, esteira |
| `perf` | melhoria de desempenho medida |

Aceitáveis:

```
feat(grafico): adiciona svg das duas dimensoes no heroi
fix(github): trata falha de requisicao sem derrubar o build
refactor(eixos): extrai posicoes das arquiteturas para modulo proprio
docs(conteudo): escreve a descricao do projeto em ssr
```

Recusados:

```
ajustes                   → não diz nada
feat: varias melhorias    → não é atômico
WIP                       → não vai para o repositório
```

### Regras do histórico

- Mensagem em português, sem acento, no imperativo: "adiciona", não "adicionado".
- Assunto sem ponto final e sem maiúscula depois do tipo.
- Corpo quando a decisão não for óbvia: explique o motivo e a alternativa descartada.
- **Nenhuma linha de coautoria ou crédito de ferramenta**, conforme a política do repositório.
- Trabalho direto na `main` é aceitável num projeto individual deste tamanho.

---

## Plano de tarefas

Cada linha é um commit. A ordem mantém o projeto buildando do início ao fim.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Criar o projeto Gatsby e limpar o template padrão | `chore: inicializa projeto gatsby` |
| 2 | Escrever os tokens de cor e tipografia e o estilo global | `feat(estilos): adiciona tokens e estilo global` |
| 3 | Criar `conteudo/` com os quatro Markdown de projeto | `docs(conteudo): adiciona descricao dos quatro projetos` |
| 4 | Configurar a leitura do Markdown e expor via GraphQL | `feat(conteudo): habilita leitura de markdown pela camada graphql` |
| 5 | Buscar os repositórios na API do GitHub no build | `feat(github): cria nos a partir da api no momento do build` |
| 6 | Tratar falha da API sem derrubar o build | `fix(github): trata falha de requisicao sem derrubar o build` |
| 7 | Montar o cabeçalho e a faixa de abertura | `feat(abertura): adiciona cabecalho e faixa de abertura` |
| 8 | Implementar o gráfico das duas dimensões em SVG | `feat(grafico): adiciona svg das duas dimensoes no heroi` |
| 9 | Montar as faixas de projeto com dados do GitHub | `feat(projetos): adiciona faixas com dados do repositorio` |
| 10 | Implementar a tabela comparativa como ilha interativa | `feat(comparacao): adiciona tabela comparativa interativa` |
| 11 | Rodapé com data do build e créditos | `feat(rodape): adiciona rodape com data do build` |
| 12 | Metadados, Open Graph e favicon | `feat(seo): adiciona metadados e open graph` |
| 13 | Responsividade e versão vertical do gráfico | `style(responsivo): adapta layout e grafico para telas estreitas` |
| 14 | Acessibilidade: foco, contraste, descrição do SVG | `fix(a11y): corrige foco, contraste e alternativa textual do grafico` |
| 15 | Esteira de publicação no GitHub Pages | `chore(deploy): publica no github pages via actions` |
| 16 | Medir Lighthouse e registrar a comparação final | `docs(readme): registra comparacao entre as quatro arquiteturas` |

---

## Como executar

```bash
git clone https://github.com/Matheushols/puc-pos-arquitetura-software-distribuido.git
cd "puc-pos-arquitetura-software-distribuido/front-end/ssg (static-site-generation)"

npm install
npm run develop
```

Abra `http://localhost:8000`. Requer Node 18 a 25. Não há `.env` nem chave a solicitar: a única exigência é acesso à internet durante o build, para alcançar a API do GitHub. Sem internet, o build conclui assim mesmo, com aviso, e as faixas saem sem números.

```bash
npm run build        # gera public/
npm run serve        # serve a pasta gerada em http://localhost:9000, que é o que vai ao ar
npm run build:pages  # build com o prefixo de caminho do GitHub Pages
npm run clean        # apaga .cache/ e public/
npm run lint
```

Meça desempenho sempre sobre `npm run serve`, nunca sobre o servidor de desenvolvimento.

Para enxergar a arquitetura com clareza, abra a pasta `public/` depois do build e leia o `index.html` num editor de texto. O conteúdo está todo ali, escrito em disco.

---

## Deploy

**Não há página publicada.** Este repositório é de estudo e testes, então nada vai ao ar no GitHub Pages. O workflow `.github/workflows/vitrine-ssg.yml`, na raiz do monorepo, só confere o projeto: a cada push ou pull request que toque a pasta, ele instala as dependências com `npm ci`, roda o lint e roda `npm run build`.

Se um dia a página for publicada no GitHub Pages:

- **Prefixo dos caminhos:** o repositório não é o repositório raiz do usuário, por isso o `gatsby-config.js` já define `pathPrefix: "/puc-pos-arquitetura-software-distribuido"`. Ele só é aplicado pelo `npm run build:pages` (`gatsby build --prefix-paths`).
- **Repositório:** precisa ser público. Também é preciso escolher **GitHub Actions** como fonte em *Settings → Pages*.
- **Workflow:** precisa ganhar o envio da pasta `public/` (`actions/upload-pages-artifact` e `actions/deploy-pages`).
- **Números do GitHub:** um build agendado é o que os atualizaria.

Vale registrar o contraste: o projeto em Next não poderia ser publicado num hospedeiro estático, porque precisa de um processo em execução. Esta página poderia, porque não precisa de nada.

---

## Como comprovar que é estática

Roteiro para a defesa:

1. **Rode `gatsby build` e abra `public/index.html` num editor.** O conteúdo está escrito no arquivo, inclusive os números vindos do GitHub. Nenhuma das outras três arquiteturas produz isso.
2. **Abra a aba Rede e carregue a página.** Não existe requisição para `api.github.com`. O dado já veio embutido.
3. **Desligue a internet e sirva a pasta `public/` localmente.** A página funciona inteira.
4. **Ganhe uma estrela num repositório e recarregue.** O número não muda. Rode o build de novo e aí sim ele muda. É a limitação central da arquitetura, demonstrada ao vivo.
5. **Veja a data do último build no rodapé.** Ela prova que a página é um instantâneo.
6. **Rode o Lighthouse.** O alvo é 100 em desempenho e SEO; não há trabalho em tempo de visita que impeça isso.
7. **Mostre que ela cabe num hospedeiro estático.** Basta servir a pasta `public/`, sem nenhum servidor de aplicação, o que o projeto em Next não permite.

---

## Comparação entre as quatro arquiteturas

Medições sobre build de produção, na mesma máquina. **Esta tabela é a conclusão da série.** As colunas MPA, SPA e Híbrida repetem os números registrados no README do projeto SSR; a coluna Estática foi medida para este projeto.

| Critério | MPA (PHP) | SPA (React) | Híbrida (Next) | Estática (Gatsby) |
|---|---|---|---|---|
| Quando o HTML é produzido | na requisição | na navegação | requisição e navegação | no build |
| Onde é produzido | servidor | cliente | ambos | máquina de build |
| Conteúdo no HTML inicial | sim | não | sim | sim |
| Navegação sem recarga | não | sim | sim | sim |
| Funciona sem JavaScript | sim | não | parcialmente | sim |
| Precisa de servidor em produção | sim | não | sim | não |
| Pode ir para o GitHub Pages | não | sim | não | sim |
| Dado sempre atualizado | sim | sim | sim | **não, até o próximo build** |
| Pode consumir API sem CORS | sim | não | sim | sim |
| Requisições à API durante a visita | a cada página | a cada consulta | a cada página no servidor | **nenhuma** |
| LCP | não medido¹ | 0,8 s | 1,1 s a 2,7 s | 56 ms² |
| JavaScript transferido | 0 KB³ | 463 KB | 161 KB | 71 KB |
| HTML do documento | não medido¹ | 1 KB | 15 a 24 KB | 6,7 KB (28 KB descomprimido) |
| Lighthouse Desempenho | não medido¹ | 71 | 96 a 100 | a medir⁴ |
| Lighthouse SEO | não medido¹ | 91 | 91 | a medir⁴ |

**Como foi medido, na coluna Estática.** `npm run build` seguido de `npm run serve`, rota `/`, Chrome em 27/11/2026. Bytes de transferência com compressão brotli, lidos da Resource Timing API com cache desligado. O JavaScript soma os quatro arquivos carregados: runtime do webpack (1,7 KB), framework React (45 KB), aplicação Gatsby (20 KB) e o componente da página (4,5 KB). A aba Rede confirma zero requisições a `api.github.com`.

1. O PHP não estava instalado na máquina da medição; ver o README do projeto SSR.
2. Medido no navegador sem estrangulamento de CPU e rede, por isso **não é comparável** aos números das outras colunas, que vêm do Lighthouse com emulação móvel. O elemento do LCP é o título da abertura, que já está no HTML.
3. O MPA não envia script algum, por construção.
4. Para completar: com `npm run serve` no ar, `npx lighthouse http://localhost:9000/ --view`. Use o mesmo modo das outras colunas, emulação móvel padrão.

**Leitura dos números.** Os 71 KB são quase todos piso fixo: 65 KB são React e o runtime do Gatsby, enviados para hidratar uma página cuja única parte interativa é a tabela. É o custo, registrado na seção [Stack](#stack), de usar um gerador baseado em React; um gerador que não hidrata entregaria esta mesma página com 0 KB, como o MPA.

A linha que mais ensina é a do dado atualizado. A geração estática ganha em quase tudo e perde exatamente onde importa decidir: **ela troca frescor por velocidade.** Para uma vitrine de projetos, é uma troca excelente. Para o painel sísmico, seria inaceitável. A mesma arquitetura, dois veredictos opostos — e saber explicar isso é o que o trabalho avalia.

---

## Vantagens e custos desta arquitetura

**O que se ganha**

- **Velocidade máxima possível.** Não há trabalho a fazer na visita, apenas entrega de arquivo.
- **Hospedagem trivial e barata.** Qualquer CDN ou hospedagem estática serve, inclusive gratuita.
- **Superfície de ataque mínima.** Não há código executando em produção para ser explorado.
- **Resiliência.** A página não cai porque a API caiu: a API só é consultada no build.
- **Indexação perfeita.** O conteúdo está no arquivo, sem ressalva.

**O que se paga**

- **O dado envelhece.** Entre builds, a página mostra o passado. É a limitação definidora.
- **Publicar exige rebuildar.** Mudança de conteúdo não é imediata; passa por uma esteira.
- **Não escala para catálogos grandes.** Gerar milhares de páginas a cada build custa tempo de compilação, e esse tempo cresce com o conteúdo.
- **Nada de personalização por visitante.** Todos recebem exatamente o mesmo arquivo.
- **Dependência da ferramenta em manutenção lenta**, no caso específico do Gatsby.

---

## Escopo

**Dentro**

- Página única, estática, com as quatro faixas de projeto
- Gráfico das duas dimensões em SVG gerado no build
- Dados dos repositórios buscados na API do GitHub durante a compilação
- Conteúdo autoral em Markdown versionado
- Tabela comparativa como única ilha interativa
- Build e lint conferidos pelo GitHub Actions, sem publicação (repositório só de testes)
- Metadados e Open Graph

**Fora**

- Qualquer servidor ou banco de dados
- Formulário, busca ou autenticação
- Blog ou segunda página de conteúdo
- Internacionalização
- Testes automatizados

**Evoluções possíveis**

- Capturas de tela dos quatro projetos, processadas no build
- Página por projeto, gerada programaticamente a partir do Markdown — o que exercitaria a criação de páginas em `gatsby-node.js`
- Incluir os números de Lighthouse de cada projeto na tabela, buscados de um arquivo versionado

---

## Critérios de pronto

- [ ] `public/index.html` contém o conteúdo e os números do GitHub, verificável em editor de texto (o conteúdo, sim; os números dependem de o repositório ser público)
- [x] Nenhuma requisição a `api.github.com` durante a visita, verificável na aba Rede
- [ ] A página funciona com a internet desligada, servida localmente (nenhum recurso externo é carregado; falta o teste com a rede desligada)
- [x] O build não quebra quando a API do GitHub falha
- [x] Data do último build visível no rodapé
- [x] Gráfico com alternativa textual e versão vertical em telas estreitas
- [x] Apenas um componente interativo em toda a página
- [x] Layout íntegro em 360 px, 768 px e 1440 px
- [x] Navegação por teclado completa, foco sempre visível em `--ouro`
- [x] Contraste conferido nos dois campos de cor
- [ ] `gatsby build` sem avisos; `npm run lint` sem erro (lint limpo; o build avisa enquanto o repositório for privado, e o Node 24 imprime um aviso de depreciação do `punycode` vindo de dependência do Gatsby)
- [x] Pronto para hospedagem estática, com `pathPrefix` correto (não publicado: o repositório é só de testes)
- [x] Um commit por tarefa, no padrão definido, sem linha de coautoria de ferramenta
- [ ] Tabela das quatro arquiteturas preenchida com medições próprias (falta o Lighthouse da coluna Estática)

---

## Licença e créditos

Código sob licença MIT.

Dados dos repositórios obtidos da API pública do GitHub. Tipografia Sora e Inter, sob SIL Open Font License. Projeto acadêmico.

Documentação da API: <https://docs.github.com/rest>
