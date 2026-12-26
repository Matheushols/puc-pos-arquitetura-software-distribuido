# Bazar

**[Read this in English](#english)** · **[Ler em português](#português)**

Loja online instalável, que continua navegável sem conexão, com carrinho persistente e pagamento via Stripe.

O objetivo do projeto não é a loja: é demonstrar, em código executável, a **arquitetura de Progressive Web App (PWA)** — aquela em que uma aplicação web ganha instalação, funcionamento offline e comportamento de aplicativo nativo, sem deixar de ser um site.

É o sexto de uma série. Os anteriores tratam de onde, quando e por quem o HTML é produzido. Este trata do que acontece **quando a rede não está lá**.

---

## English

**Bazar** is an installable online store that keeps working without a connection. Customers can browse the products they have already visited, search the cached catalog and manage the cart offline. Payment uses Stripe Checkout in test mode and is clearly disabled until the connection returns.

**Tech stack:** React 19, Vite, TypeScript, Workbox (`vite-plugin-pwa`), IndexedDB, Express 5, Stripe Checkout, Vitest.

### Highlights

- **A caching strategy for each type of resource:** the app shell is precached, images are cache-first with a size limit, the catalog is revalidated in the background, and checkout is always network-only.
- **Persistent cart:** stored in IndexedDB, it survives closing the browser and is checked against the API when the connection returns.
- **Prices are recalculated on the server:** the client sends only product ids and quantities. An automated test confirms that a tampered price is ignored.
- **Reliable payment confirmation:** the paid order is recorded by a signature-verified Stripe webhook, not by the redirect back to the store.
- **Visible updates:** when a new version is available, the store shows a notice with a reload action.

### How to run

You need a Stripe test account. Each process needs its own terminal.

```bash
# API, on port 3001
cd servico
cp .env.example .env     # set STRIPE_SECRET_KEY and STRIPE_WEBHOOK_SECRET
npm install
npm run dev

# store, on http://localhost:5173
cd app
cp .env.example .env
npm install
npm run dev

# Stripe webhooks on your machine
stripe listen --forward-to localhost:3001/api/webhook
```

To test offline behavior, use the production build: `cd app && npm run build && npm run preview`. Both packages run their tests with `npm test`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [Autoria e política do repositório](#autoria-e-política-do-repositório)
- [O ponto principal da arquitetura](#o-ponto-principal-da-arquitetura)
- [A fronteira do offline](#a-fronteira-do-offline)
- [Por que um e-commerce](#por-que-um-e-commerce)
- [Arquitetura da aplicação](#arquitetura-da-aplicação)
- [Stack](#stack)
- [Fonte de dados](#fonte-de-dados)
- [Estratégias de cache](#estratégias-de-cache)
- [Carrinho e persistência](#carrinho-e-persistência)
- [Pagamento com Stripe](#pagamento-com-stripe)
- [Segurança](#segurança)
- [Convenções de nomenclatura](#convenções-de-nomenclatura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Rotas](#rotas)
- [Direção visual](#direção-visual)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Roteiro de testes no navegador](#roteiro-de-testes-no-navegador)
- [Resultados dos testes](#resultados-dos-testes)
- [Como comprovar que é um PWA](#como-comprovar-que-é-um-pwa)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Autoria e política do repositório

Este projeto é de autoria individual. O código precisa ser compreendido e defendido por quem assina o repositório — cada decisão registrada aqui deve ser explicável oralmente, sem consulta.

Regras que valem para todo o histórico:

- **Nenhuma coautoria de ferramenta de IA.** Commits não levam `Co-Authored-By` de assistente, nem rodapé de geração automática, nem menção a assistente em mensagem de commit, descrição de pull request, comentário de código ou documentação.
- **Nenhum crédito de ferramenta em metadados.** Se o editor inserir rodapé automático, remova antes de commitar. Confira com `git log --format='%B' -n 10`.
- **Nada entra sem ser entendido.** Trecho que você não saberia reescrever ou justificar não entra no repositório.
- **Nenhuma chave no repositório.** Chave do Stripe nunca é commitada, nem a publicável em arquivo versionado de produção. O `.env` fica no `.gitignore` desde o primeiro commit.

---

## O ponto principal da arquitetura

A frase a defender na apresentação:

> **Um PWA não é um site que virou aplicativo. É um site que decide, recurso por recurso, como se comportar quando a rede falha.**

O manifesto e o ícone na tela inicial são a parte visível e a menos interessante. O trabalho de arquitetura está no **service worker**, que se posiciona entre a aplicação e a rede e intercepta cada requisição. É ele que responde: isto vem do cache, isto vai à rede, isto tenta a rede e cai no cache, isto nunca pode vir do cache.

O material da disciplina descreve o service worker com precisão: código JavaScript que roda em segundo plano, associado a um domínio, que gerencia as páginas do seu escopo, **continua vivo depois que a página fecha**, responde a eventos e exige HTTPS, com exceção de `localhost`.

Essa última característica é a que mais confunde quem vem das arquiteturas anteriores. Nos outros cinco projetos, o código só existia enquanto a aba estava aberta. Aqui existe um processo com ciclo de vida próprio, que você precisa versionar, atualizar e, eventualmente, remover — e cujos erros persistem entre visitas.

Junto vem o padrão **App Shell**, também coberto pelo material: separar o esqueleto da interface, que é estável e cacheável para sempre, do conteúdo, que muda. O esqueleto vem do cache instantaneamente; o conteúdo chega depois. É o que faz a abertura parecer nativa.

---

## A fronteira do offline

Esta é a decisão de arquitetura mais importante do projeto, e a que o avaliador deve enxergar.

Um PWA não funciona offline por inteiro: **cada recurso precisa de uma decisão própria**, e algumas funcionalidades simplesmente não podem existir sem rede. Fingir o contrário produz uma loja que aceita um pedido que nunca será processado.

| Funcionalidade | Sem conexão | Como se comporta |
|---|---|---|
| Abrir a loja | Funciona | App Shell vem do cache |
| Navegar pelo catálogo já visitado | Funciona | Dados e imagens em cache |
| Abrir produto nunca visitado | Não funciona | Tela própria explicando, com o que está disponível offline |
| Buscar | Parcialmente | Busca sobre o que está em cache, avisando que o resultado é parcial |
| Adicionar ao carrinho | Funciona | Carrinho é estado local, nunca dependeu de rede |
| Alterar quantidade e remover | Funciona | Idem |
| Ver o carrinho e o total | Funciona | Cálculo é local |
| **Finalizar compra** | **Não funciona** | Botão desabilitado, com aviso claro: pagamento exige conexão |

A última linha é a mais importante e deve ser defendida assim: **o carrinho é promessa do usuário, o pagamento é compromisso com terceiro.** O primeiro pode esperar a rede voltar; o segundo não pode ser simulado. Um PWA honesto preserva a intenção do usuário e é explícito sobre o que não consegue fazer agora.

A tela de carrinho offline mostra o resumo completo e troca o botão de pagar por um aviso de que a compra será retomada quando a conexão voltar. Nada se perde.

---

## Por que um e-commerce

A escolha do domínio não é arbitrária: **o comércio eletrônico é onde o PWA tem o histórico mais documentado**. Os estudos de caso que consolidaram a tecnologia são quase todos de varejo e mídia — Alibaba, Lancôme, Flipkart, AliExpress, Twitter Lite —, com ganhos relatados em conversão e tempo até a interatividade.

Vale uma ressalva honesta, que também entra na apresentação: **esses números são de 2017 e 2018**, do auge do entusiasmo com a tecnologia. Cite-os com o ano, e não como se fossem recentes.

O motivo de o varejo ser o caso canônico é concreto. Loja é consultada em movimento, em conexão instável, por quem não vai instalar um aplicativo nativo para uma compra só. Cada segundo de carregamento custa conversão, e cada megabyte de app nativo custa instalação. O PWA ataca exatamente essas duas coisas.

---

## Arquitetura da aplicação

```
┌───────────────────────────────────────────────────────────────┐
│                        NAVEGADOR                              │
│                                                               │
│   ┌─────────────────────────────────────────────────────┐     │
│   │  Aplicação (React)                                  │     │
│   │    App Shell · catálogo · carrinho                  │     │
│   └───────────────────────┬─────────────────────────────┘     │
│                           │ toda requisição passa aqui        │
│   ┌───────────────────────▼─────────────────────────────┐     │
│   │  SERVICE WORKER                                     │     │
│   │    precache do shell · estratégias por tipo         │     │
│   │    página offline · atualização controlada          │     │
│   └───────┬───────────────────────────────┬─────────────┘     │
│           │                               │                   │
│   ┌───────▼────────┐              ┌───────▼────────┐          │
│   │  Cache Storage │              │  IndexedDB     │          │
│   │  shell, dados, │              │  carrinho      │          │
│   │  imagens       │              │                │          │
│   └────────────────┘              └────────────────┘          │
└───────────┬───────────────────────────────┬───────────────────┘
            │ rede                          │ rede, nunca cacheado
            ▼                               ▼
    ┌───────────────┐              ┌──────────────────────┐
    │  dummyjson    │              │  SERVIÇO (Express)   │
    │  catálogo     │              │  cria sessão Stripe  │
    └───────────────┘              │  recalcula o total   │
                                   └──────────┬───────────┘
                                              ▼
                                        api.stripe.com
```

O serviço em Express existe por uma razão só, e ela é incontornável: **a chave secreta do Stripe não pode estar no navegador**. Um PWA puramente estático consegue catálogo, carrinho e offline, mas não consegue cobrar. Reconhecer esse limite é parte do trabalho — e é um bom contraponto ao projeto em SPA, onde o mesmo tipo de restrição apareceu por outro motivo.

---

## Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Interface | React 19 + Vite | Base conhecida, e o foco do projeto é o service worker, não o framework |
| Service worker | `vite-plugin-pwa` com Workbox | Gera o manifesto e o service worker, e expressa estratégias de cache de forma declarativa |
| Estado do carrinho | Context com reducer, espelhado em IndexedDB | Fluxo unidirecional e persistência sem dependência extra |
| Serviço | Express 5 + TypeScript | Só o necessário para falar com o Stripe |
| Pagamento | Stripe Checkout, modo de teste | A sessão hospedada tira dado de cartão do nosso domínio |
| Estilo | CSS Modules com variáveis | Dois temas por troca de tokens, sem runtime |

Duas decisões que merecem justificativa na apresentação.

**Por que não Next.js.** Um e-commerce real precisa de SEO, e isso apontaria para renderização no servidor. Mas esse assunto já foi tratado no terceiro projeto da série, e misturá-lo aqui esconderia o tema deste. A limitação de indexação é reconhecida no documento em vez de contornada.

**Por que Stripe Checkout e não o formulário embutido.** Na sessão hospedada, o dado do cartão é digitado em domínio do Stripe e nunca passa pela nossa aplicação. Menos superfície de risco, menos exigência de conformidade e menos código. Para um projeto acadêmico com chave de teste, é a escolha responsável.

---

## Fonte de dados

**DummyJSON** — `https://dummyjson.com`

Pública, sem autenticação, com CORS liberado. Verificada: **194 produtos em 24 categorias**, com busca, paginação, ordenação e seleção de campos.

```
GET /products?limit=20&skip=0&sortBy=price&order=asc
GET /products/categories
GET /products/category/{slug}
GET /products/search?q=
GET /products/{id}
```

Campos usados:

| Campo | Uso |
|---|---|
| `title`, `description` | título e descrição |
| `price`, `discountPercentage` | preço e selo de desconto |
| `stock`, `availabilityStatus` | disponibilidade |
| `brand`, `category` | filtros e trilha de navegação |
| `rating`, `reviews` | avaliação e comentários |
| `thumbnail`, `images` | miniatura na grade e galeria na ficha |
| `shippingInformation`, `warrantyInformation` | informações de entrega e garantia |

Os preços vêm em dólar. Exiba em dólar mesmo, com formatação adequada — converter para real com taxa inventada seria dado falso numa tela de pagamento, e o Stripe precisa receber a mesma moeda que a loja mostra.

---

## Estratégias de cache

Cada tipo de recurso recebe uma estratégia, e a escolha de cada uma tem motivo. Esta tabela é o coração técnico do projeto.

| Recurso | Estratégia | Motivo |
|---|---|---|
| App Shell: HTML, JS, CSS | Precache na instalação | É o esqueleto. Precisa abrir instantaneamente, inclusive offline |
| Fontes | Cache primeiro, validade longa | Imutáveis e versionadas pela URL |
| Imagens de produto | Cache primeiro, com limite de entradas e validade | Pesadas e estáveis. O limite impede o cache crescer sem fim |
| Catálogo e busca | Revalida em segundo plano | Mostra o cache na hora e atualiza atrás. É o melhor equilíbrio para dado que muda pouco |
| Detalhe do produto | Revalida em segundo plano | Idem |
| `POST /api/checkout` | **Somente rede** | Jamais pode vir do cache: criaria sessão duplicada ou vencida |
| Domínios do Stripe | **Somente rede, sem interceptar** | Pagamento não se cacheia, e interferir ali quebra o fluxo |
| Navegação sem correspondência | Página offline própria | Em vez do dinossauro do navegador |

Três regras que evitam os erros mais comuns:

**O service worker não pode interceptar o redirecionamento para o Stripe nem o retorno dele.** Exclua `/api/` e as rotas de retorno do tratamento de navegação, ou o usuário volta do pagamento para uma página servida do cache, possivelmente desatualizada.

**O cache de imagens precisa de teto.** Sem limite de entradas e de idade, o armazenamento cresce até o navegador despejar tudo de uma vez, inclusive o shell.

**A atualização do service worker precisa ser visível.** Quando uma versão nova é instalada, mostre um aviso discreto com ação de recarregar. Atualização silenciosa deixa o usuário com uma versão antiga por tempo indeterminado, e é a causa número um de "mas eu já corrigi isso" em PWA.

---

## Carrinho e persistência

O carrinho é o único estado verdadeiramente da aplicação, e é onde o PWA se prova.

- **Fonte da verdade:** um reducer. Ações: adicionar, remover, alterar quantidade, limpar.
- **Persistência:** IndexedDB, espelhada a cada mudança. Sobrevive a fechar a aba, reiniciar o navegador e reiniciar o aparelho.
- **Por que não `localStorage`:** é síncrono e bloqueia a thread principal. Para um dado que grava a cada clique em uma loja, IndexedDB é a escolha correta. Vale dizer isso na defesa.
- **O carrinho guarda identificador e quantidade**, além de título, preço e miniatura apenas para exibir offline. **O preço guardado nunca é usado para cobrar.**
- **Reconciliação:** ao voltar a ter rede, revalide os itens contra a API. Produto sem estoque ou com preço alterado é sinalizado na tela do carrinho antes de o usuário seguir para o pagamento.

---

## Pagamento com Stripe

Tudo em **modo de teste**. Nenhuma transação real acontece neste projeto.

### Fluxo

```
Carrinho          Serviço (Express)            Stripe
   │                    │                         │
   │ POST /api/checkout │                         │
   │ [{id, quantidade}] │                         │
   ├───────────────────▶│                         │
   │                    │ busca cada produto na   │
   │                    │ API e RECALCULA o total │
   │                    │                         │
   │                    │ cria Checkout Session   │
   │                    ├────────────────────────▶│
   │                    │◀──── url da sessão ─────┤
   │◀─── url ───────────┤                         │
   │                                              │
   │ redireciona o navegador ────────────────────▶│
   │                                              │
   │◀──── retorna para /checkout/sucesso ─────────┤
   │                                              │
   │         webhook: checkout.session.completed  │
   │                    │◀────────────────────────┤
```

### A regra que não pode ser quebrada

**O cliente envia apenas identificador e quantidade. Nunca o preço.**

O serviço busca cada produto na API e calcula o total do lado dele. Se o preço vier do navegador, qualquer pessoa edita a requisição e compra um notebook por um centavo. É a falha mais comum em integração de pagamento feita por quem está aprendendo, e evitá-la explicitamente é um ponto forte na defesa do trabalho.

### Endpoints do serviço

| Rota | O que faz |
|---|---|
| `POST /api/checkout` | Recebe os itens, recalcula, cria a sessão e devolve a URL |
| `POST /api/webhook` | Recebe eventos do Stripe, com verificação de assinatura |
| `GET /api/checkout/sessao/:id` | Diz se a sessão foi concluída, para a tela de sucesso não limpar o carrinho de quem só digitou a URL |
| `GET /api/saude` | Verificação de disponibilidade |

### Retorno e confirmação

O redirecionamento de volta leva a `/checkout/sucesso`. **Essa volta não é prova de pagamento** — o usuário pode digitar a URL. A confirmação real vem do webhook `checkout.session.completed`, com a assinatura verificada. A tela de sucesso consulta a sessão no serviço e só limpa o carrinho quando o Stripe diz que ela foi concluída; o registro de que o pedido foi pago vem do webhook.

Localmente, use a CLI do Stripe para encaminhar os eventos para a sua máquina.

### Dados de teste

| Cenário | Cartão |
|---|---|
| Aprovado | `4242 4242 4242 4242` |
| Exige autenticação | `4000 0025 0000 3155` |
| Recusado | `4000 0000 0000 9995` |

Qualquer data futura de validade, qualquer CVC, qualquer CEP. Ambos os resultados, sucesso e recusa, devem ter tela própria — tratar só o caminho feliz é escopo incompleto.

---

## Segurança

- **Chaves.** `sk_test_` só no serviço, lida de variável de ambiente; o serviço recusa subir com uma chave que não seja de teste. A chave publicável não é usada: o redirecionamento vai para a URL da sessão devolvida pelo serviço, sem Stripe.js no cliente. Uma chave a menos no navegador é uma chave a menos para vazar. `.env` no `.gitignore` desde o primeiro commit, com um `.env.example` sem valores.
- **Se uma chave vazar para o histórico**, rotacione no painel do Stripe. Remover o arquivo num commit seguinte não resolve: o valor continua no histórico.
- **Webhook com assinatura verificada.** Endpoint de webhook sem verificação aceita qualquer requisição forjada.
- **Validação de entrada.** Quantidade inteira e positiva, com teto; identificador numérico; carrinho com limite de itens.
- **HTTPS obrigatório.** Service worker só registra em HTTPS, com exceção de `localhost`. Isso restringe onde o projeto pode ser publicado.
- **Nenhum dado de cartão toca a aplicação.** É consequência direta de usar a sessão hospedada.

---

## Convenções de nomenclatura

| Elemento | Regra | Exemplo |
|---|---|---|
| Rota | Português, minúsculas, sem acento | `/carrinho`, `/produto/:id` |
| Pasta de código | Português, minúsculas, plural quando coleção | `componentes/`, `paginas/`, `servicos/` |
| Arquivo de componente | PascalCase, igual ao componente | `CardProduto.tsx` |
| CSS Module | Mesmo nome do componente | `CardProduto.module.css` |
| Hook | `use` + nome em português | `useCarrinho.ts` |
| Função utilitária | camelCase | `formatarPreco.ts` |
| Variável e função | Português, camelCase | `itensDoCarrinho`, `calcularTotal` |
| Tipo e interface | PascalCase, sem prefixo | `Produto`, `ItemCarrinho` |
| Constante de módulo | SCREAMING_SNAKE_CASE | `LIMITE_ITENS_CARRINHO` |
| Booleano | Prefixo de estado | `estaOffline`, `temEstoque` |
| Chave de cache | `bazar-<tipo>-v<n>` | `bazar-imagens-v1` |
| Pasta raiz das aplicações | `app/` e `servico/` | — |

A versão no nome do cache não é detalhe: é o que permite invalidar um cache inteiro numa atualização. Subir o número é a forma mais simples e confiável de descartar conteúdo velho. Os nomes ficam em `app/src/pwa/nomesCache.ts`, compartilhados entre a configuração do service worker e a busca offline.

A exceção é o precache do shell, que o Workbox nomeia `bazar-precache-v2-<escopo>`: ali a invalidação é por arquivo, com o hash de revisão de cada entrada, e não precisa de número manual.

---

## Estrutura de pastas

```
bazar/
├── app/                                 # PWA em React
│   ├── public/
│   │   ├── manifest.webmanifest
│   │   ├── offline.html                 # fallback das rotas que exigem rede
│   │   └── icones/                      # 192, 512 e mascarável
│   ├── src/
│   │   ├── paginas/
│   │   │   ├── Inicio.tsx
│   │   │   ├── Categoria.tsx
│   │   │   ├── Produto.tsx
│   │   │   ├── Busca.tsx
│   │   │   ├── Carrinho.tsx
│   │   │   ├── Sucesso.tsx
│   │   │   ├── Cancelado.tsx
│   │   │   └── Offline.tsx
│   │   ├── componentes/
│   │   │   ├── CardProduto.tsx
│   │   │   ├── GradeProdutos.tsx
│   │   │   ├── TrilhoFiltros.tsx
│   │   │   ├── BarraBusca.tsx
│   │   │   ├── ResumoCarrinho.tsx
│   │   │   ├── SeloDesconto.tsx
│   │   │   ├── AvisoOffline.tsx
│   │   │   ├── AvisoAtualizacao.tsx
│   │   │   └── BotaoInstalar.tsx
│   │   ├── carrinho/
│   │   │   ├── CarrinhoContexto.tsx
│   │   │   ├── reducer.ts
│   │   │   └── persistencia.ts          # IndexedDB
│   │   ├── servicos/
│   │   │   ├── catalogo.ts              # DummyJSON
│   │   │   ├── cacheOffline.ts          # lê o Cache Storage para busca offline
│   │   │   └── pagamento.ts             # chama o serviço
│   │   ├── pwa/
│   │   │   └── nomesCache.ts            # nomes versionados dos caches
│   │   ├── hooks/
│   │   │   ├── useOnline.ts
│   │   │   └── useInstalacao.ts
│   │   ├── estilos/
│   │   │   ├── tokens.css               # midnight e claro
│   │   │   └── global.css
│   │   └── tipos/
│   │       └── dominio.ts
│   └── vite.config.ts                   # configuração do service worker
│
├── servico/                             # Express + Stripe
│   ├── src/
│   │   ├── indice.ts
│   │   ├── aplicacao.ts                 # monta o Express com dependências injetáveis
│   │   ├── rotas/
│   │   │   ├── checkout.ts
│   │   │   └── webhook.ts
│   │   ├── catalogo.ts                  # recalcula preços
│   │   ├── validacao.ts                 # esquema do pedido e limites
│   │   └── stripe.ts
│   └── .env.example
│
└── README.md
```

---

## Rotas

| Caminho | Página | Offline |
|---|---|---|
| `/` | Início: carrossel de destaques, promoções, prateleiras e atalhos de categoria | Sim, se já visitada |
| `/ofertas` | Todos os produtos com 15% ou mais de desconto | Sim, se o início já foi visitado |
| `/categoria/:slug` | Listagem com filtros | Sim, se já visitada |
| `/busca?q=` | Resultado da busca | Parcial, sobre o cache |
| `/produto/:id` | Ficha com galeria e compra | Sim, se já visitada |
| `/carrinho` | Itens, resumo e pagamento | Sim, com pagamento desabilitado |
| `/checkout/sucesso` | Confirmação e limpeza do carrinho | Não |
| `/checkout/cancelado` | Retorno sem pagar, carrinho intacto | Não |
| `/offline` | Explica o que está disponível | Sim |

---

## Direção visual

O pedido tem dois lados que parecem se contradizer e não se contradizem: **organização no espírito de um grande marketplace, com tema midnight**. A leitura adotada é esta — **a organização vem do marketplace, a cor não.**

O que se empresta de um marketplace consolidado é a **arquitetura de informação**, não a identidade visual: densidade alta sem parecer bagunça, grade de produtos escaneável, trilho de filtros à esquerda, preço como elemento mais pesado do card, selos curtos para desconto e frete, trilha de navegação sempre visível, busca em posição de destaque permanente. Nada de copiar paleta, logotipo ou aparência de marca existente — a identidade aqui é própria.

**Dois temas, midnight como padrão.** Os tokens são os mesmos; só os valores mudam. O tema claro existe porque densidade alta é mais confortável em claro para muita gente, e porque respeitar `prefers-color-scheme` é básico. A escolha do usuário fica em `localStorage`.

### Tema midnight (padrão)

| Token | Valor | Uso |
|---|---|---|
| `--fundo` | `#0E1117` | fundo da aplicação |
| `--superficie` | `#161B24` | cards e painéis |
| `--superficie-alta` | `#1E2531` | elementos sobrepostos, menus |
| `--borda` | `#2A3240` | divisórias de um pixel |
| `--texto` | `#E6EAF0` | texto principal |
| `--texto-suave` | `#94A0B2` | secundário e rótulos |

### Tema claro

| Token | Valor |
|---|---|
| `--fundo` | `#F4F6F9` |
| `--superficie` | `#FFFFFF` |
| `--superficie-alta` | `#FFFFFF` |
| `--borda` | `#DFE4EC` |
| `--texto` | `#0E1117` |
| `--texto-suave` | `#5A6578` |

### Cores funcionais

Valem nos dois temas. **Cada cor tem um significado único** — se uma delas aparecer sem esse significado, virou decoração e deve sair.

| Token | Valor | Significa |
|---|---|---|
| `--acao` | `#7C5CFF` | ação principal: comprar, pagar, foco de teclado |
| `--oferta` | `#FF5A5F` | desconto e urgência |
| `--entrega` | `#2ED47A` | frete grátis, em estoque, pedido confirmado |
| `--avaliacao` | `#FFB224` | estrelas |

### Tipografia

**Manrope**, uma família só, pesos 400, 500, 700 e 800.

A escolha tem motivo arquitetural, não só estético: num PWA, tudo que é precacheado conta no tamanho da instalação. Uma fonte variável em uma família só mantém o shell leve. Preços usam peso 800 com `font-variant-numeric: tabular-nums`, para que as colunas alinhem na grade e no carrinho.

### Layout

```
┌──────────────────────────────────────────────────────────────┐
│  Bazar   [ buscar produtos............... ]   ☾   🛒 3       │
├──────────────────────────────────────────────────────────────┤
│ Início › Eletrônicos                                         │
├──────────────┬───────────────────────────────────────────────┤
│  Categorias  │  ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ │
│  □ Beleza    │  │ imagem │ │ imagem │ │ imagem │ │ imagem │ │
│  □ Fragrância│  │        │ │  -20%  │ │        │ │        │ │
│  ☑ Eletrônic │  ├────────┤ ├────────┤ ├────────┤ ├────────┤ │
│              │  │ título │ │ título │ │ título │ │ título │ │
│  Preço       │  │ US$ 99 │ │ US$ 79 │ │ US$ 45 │ │ US$ 12 │ │
│  [——●———]    │  │ ★ 4,5  │ │ frete  │ │ ★ 4,1  │ │ ★ 3,9  │ │
│              │  └────────┘ └────────┘ └────────┘ └────────┘ │
└──────────────┴───────────────────────────────────────────────┘
```

A página inicial segue a mesma lógica: carrossel de destaques, faixa de vantagens, cards de promoção por categoria, prateleiras horizontais (ofertas do dia, entrega em 24 horas, mais bem avaliados, categorias) e atalhos de categoria com imagem. Tudo sai de uma única requisição com o resumo do catálogo inteiro (cerca de 60 KB), cortada em prateleiras no cliente. Como o service worker guarda essa resposta, a vitrine inteira também abre offline.

O carrossel não passa sozinho. Setas, pontos, toque e trackpad comandam a rolagem nativa com `scroll-snap`; movimento automático contrariaria a regra de movimento abaixo e atrapalharia teclado e leitor de tela.

Card sem canto arredondado exagerado e sem sombra difusa: borda de um pixel e separação por espaço. Em tema escuro, sombra não funciona — a separação tem que vir de borda e de diferença de superfície, e é por isso que `--superficie` existe separada de `--fundo`.

Na ficha do produto, galeria à esquerda e bloco de compra à direita, fixo na rolagem em telas largas, com preço, estoque, frete, garantia e o botão em `--acao`.

### Estados que não podem ser esquecidos

Numa loja offline-capaz, os estados são metade do trabalho:

- **Barra de offline**, fixa no topo, surgindo quando a conexão cai e sumindo quando volta.
- **Esqueletos** na grade e na ficha, nunca giradores centralizados.
- **Produto indisponível offline**, com caminho para o que está em cache.
- **Carrinho offline**, com resumo completo e pagamento desabilitado com explicação.
- **Aviso de atualização**, discreto, com ação de recarregar.
- **Convite para instalar**, mostrado uma vez e dispensável, nunca repetido a cada visita.

### Movimento

Um só: quando um item entra no carrinho, o contador no cabeçalho pulsa uma vez. Movimento que confirma ação do usuário tem função. `prefers-reduced-motion` desliga.

---

## Padrões de código

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Uma língua por identificador: nada de `buscarProducts` nem `getProdutos`.

**Funções e componentes**

- Uma responsabilidade cada. Se o nome precisa de "e", são duas.
- Retorno antecipado em vez de aninhar condições.
- No máximo três parâmetros; acima disso, um objeto nomeado.
- Componente acima de cerca de 150 linhas provavelmente contém outro dentro.

**Dinheiro**

- Valor monetário **nunca** em ponto flutuante na lógica de cobrança. O Stripe trabalha em centavos inteiros; converta na fronteira e trate inteiro daí em diante.
- Formatação só na exibição, com `Intl.NumberFormat`.
- O total exibido é calculado da mesma forma no cliente e no serviço, mas **só o do serviço cobra**.

**Service worker**

- Nenhuma lógica de negócio dentro dele. Ele decide origem de resposta, nada mais.
- Toda estratégia de cache comentada com o motivo da escolha.
- Nome de cache versionado.

**Comentários**

- Explicam **por que**, nunca **o que**.
- Nada de código comentado no repositório.

**Antes de cada commit**

- `npm run lint` e verificação de tipos sem erro, nos dois pacotes.
- Nenhum `console.log` esquecido.
- Nenhuma chave em arquivo versionado.
- A aplicação sobe e o service worker registra sem erro no console.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída**, com a aplicação funcionando antes e depois dele.

### Formato

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

Escopos: `catalogo`, `carrinho`, `pwa`, `pagamento`, `servico`, `ui`, `infra`, `docs`.

| Tipo | Quando |
|---|---|
| `feat` | funcionalidade visível |
| `fix` | correção de comportamento |
| `refactor` | muda estrutura sem mudar comportamento |
| `style` | formatação e CSS |
| `docs` | README e comentários |
| `chore` | configuração, dependências |
| `perf` | melhoria de desempenho medida |

Aceitáveis:

```
feat(pwa): adiciona service worker com precache do app shell
feat(carrinho): persiste itens em indexeddb
fix(pagamento): recalcula precos no servico ignorando o cliente
feat(ui): adiciona tema claro alternavel por token
docs(readme): registra a fronteira do offline por funcionalidade
```

Recusados:

```
ajustes                        → não diz nada
feat: carrinho e checkout      → não é atômico
WIP                            → não vai para o repositório
chore: adiciona chave stripe   → nunca
```

### Regras do histórico

- Mensagem em português, sem acento, no imperativo.
- Assunto sem ponto final e sem maiúscula depois do tipo.
- Corpo quando a decisão não for óbvia.
- **Nenhuma linha de coautoria ou crédito de ferramenta.**
- Nenhum commit que adicione arquivo com chave, nem para "testar rapidinho".

---

## Plano de tarefas

Cada linha é um commit. A ordem entrega uma loja navegável antes de entrar em PWA e pagamento.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Projeto em Vite com React e TypeScript, estrutura de pastas | `chore: inicializa aplicacao em vite com react` |
| 2 | Tokens dos dois temas e estilo global | `feat(ui): adiciona tokens de tema midnight e claro` |
| 3 | Camada de catálogo e tipos de domínio | `feat(catalogo): adiciona cliente da api de produtos` |
| 4 | Grade de produtos e card | `feat(catalogo): adiciona grade e card de produto` |
| 5 | Listagem por categoria com trilho de filtros | `feat(catalogo): adiciona filtros por categoria e preco` |
| 6 | Busca | `feat(catalogo): adiciona busca de produtos` |
| 7 | Ficha do produto com galeria | `feat(catalogo): adiciona ficha do produto` |
| 8 | Carrinho com reducer e contexto | `feat(carrinho): adiciona estado do carrinho com reducer` |
| 9 | Persistência em IndexedDB | `feat(carrinho): persiste itens em indexeddb` |
| 10 | Tela de carrinho com resumo | `feat(carrinho): adiciona tela de carrinho e resumo` |
| 11 | Alternador de tema | `feat(ui): adiciona alternancia entre os dois temas` |
| 12 | Manifesto e ícones | `feat(pwa): adiciona manifesto e icones de instalacao` |
| 13 | Service worker com precache do shell | `feat(pwa): adiciona service worker com precache do app shell` |
| 14 | Estratégias de cache por tipo de recurso | `feat(pwa): define estrategias de cache por tipo de recurso` |
| 15 | Página offline e detecção de conexão | `feat(pwa): adiciona pagina offline e aviso de conexao` |
| 16 | Aviso de atualização do service worker | `feat(pwa): avisa quando ha versao nova disponivel` |
| 17 | Convite de instalação | `feat(pwa): adiciona convite de instalacao dispensavel` |
| 18 | Serviço em Express com rota de saúde | `feat(servico): inicializa servico em express` |
| 19 | Criação da sessão de checkout com recálculo | `feat(pagamento): cria sessao de checkout recalculando precos` |
| 20 | Telas de sucesso e cancelamento | `feat(pagamento): adiciona telas de retorno do checkout` |
| 21 | Webhook com verificação de assinatura | `feat(pagamento): recebe webhook com assinatura verificada` |
| 22 | Carrinho offline com pagamento desabilitado | `feat(carrinho): desabilita pagamento sem conexao` |
| 23 | Reconciliação de preço e estoque ao voltar a rede | `feat(carrinho): revalida itens quando a conexao volta` |
| 24 | Acessibilidade nos dois temas | `fix(a11y): corrige foco, contraste e rotulos` |
| 25 | Testes no navegador e registro dos resultados | `docs(readme): registra resultados dos testes de ponta a ponta` |

As tarefas 13 a 17 são o núcleo da arquitetura. As 19 e 21 são as que mais rendem pergunta de banca.

---

## Como executar

```bash
git clone https://github.com/<usuario>/bazar-pwa.git
cd bazar-pwa
```

**Serviço:**

```bash
cd servico
cp .env.example .env     # preencha STRIPE_SECRET_KEY e STRIPE_WEBHOOK_SECRET
npm install
npm run dev              # porta 3001
```

**Aplicação:**

```bash
cd app
cp .env.example .env     # VITE_API_URL pode ficar vazio: dev e preview fazem proxy de /api
npm install
npm run dev              # porta 5173
```

**Webhook local:**

```bash
stripe listen --forward-to localhost:3001/api/webhook
```

O comando imprime o segredo de assinatura; é ele que vai em `STRIPE_WEBHOOK_SECRET`.

**Importante para testar o PWA:** em desenvolvimento, o service worker se comporta de forma diferente. Teste sempre sobre a build:

```bash
cd app && npm run build && npm run preview
```

`localhost` é a única origem sem HTTPS em que o service worker registra.

**Testes automatizados**, nos dois pacotes:

```bash
npm test             # vitest
npm run lint
npm run typecheck
```

Em produção, o host precisa servir `index.html` para rotas desconhecidas (inclusive `/checkout/*`, que o service worker deixa ir à rede) e encaminhar `/api` ao serviço.

---

## Roteiro de testes no navegador

Execute na build de produção servida localmente, com as ferramentas do desenvolvedor abertas.

**Instalação e manifesto**

1. Aba Application, seção Manifest: nome, ícones e cor de tema sem avisos.
2. Ícone de instalar na barra de endereços. Instale e confirme que abre em janela própria, sem barra do navegador.

**Service worker**

3. Aba Application, seção Service Workers: registrado e ativo.
4. Cache Storage com o shell precacheado.
5. Recarregue e confirme na aba Rede que os recursos do shell vêm do service worker.

**Offline**

6. Navegue por três categorias e abra dois produtos.
7. Marque Offline na aba Rede e recarregue: a loja abre, o catálogo visitado aparece, as imagens carregam.
8. Abra um produto nunca visitado: a tela de indisponível aparece, não um erro do navegador.
9. Adicione itens ao carrinho offline e confirme que somam.
10. Vá ao carrinho: resumo completo, botão de pagar desabilitado com explicação.
11. Volte a ficar online: a barra some e o pagamento reabilita.

**Persistência**

12. Com itens no carrinho, feche a janela e reabra: os itens continuam lá.

**Pagamento, modo de teste**

13. Com o `stripe listen` rodando, finalize a compra com `4242 4242 4242 4242`, validade futura e CVC qualquer.
14. Confirme o redirecionamento para `/checkout/sucesso` e o carrinho esvaziado.
15. Confirme no terminal do `stripe listen` o evento `checkout.session.completed` e, no log do serviço, a assinatura verificada.
16. Repita com `4000 0000 0000 9995` e confirme a tela de recusa com o carrinho preservado.
17. Repita com `4000 0025 0000 3155` e confirme o desafio de autenticação.
18. **Teste de fraude de preço:** intercepte a requisição de checkout, altere o preço no corpo e envie. O total cobrado não pode mudar. Registre este teste no README — é o mais relevante do conjunto.

**Atualização**

19. Altere algo visível, rode a build de novo e recarregue: o aviso de versão nova aparece e, após recarregar, o conteúdo novo é exibido.

---

## Resultados dos testes

Registro da execução de 29/11/2026, sobre a build de produção (`npm run build && npm run preview`) no Chrome.

### Automatizados

| Pacote | Suíte | Resultado |
|---|---|---|
| `app` | reducer do carrinho, reconciliação, filtros | 14 de 14 passam |
| `servico` | checkout e webhook | 7 de 7 passam |

**Teste de fraude de preço** (`servico/src/checkout.test.ts`): o corpo enviado é `{"itens":[{"id":78,"quantidade":1,"preco":0.01,"precoCentavos":1}]}`. A sessão criada no Stripe recebe `unit_amount: 199999`, o preço do catálogo. Os campos de preço são descartados pelo esquema antes de chegar ao cálculo. A mesma suíte cobre quantidade fracionada, negativa, identificador em texto, linhas repetidas somando acima do teto e estoque insuficiente.

**Webhook** (`servico/src/webhook.test.ts`): evento assinado com o segredo correto é aceito e registra o pedido pago; o mesmo evento assinado com outro segredo é recusado com 400.

### No navegador

| Verificação | Resultado |
|---|---|
| Service worker registrado e ativo | Ok |
| Shell no precache | 12 entradas, 374 KiB; fontes fora do precache, em cache próprio |
| Controle da página já na primeira visita | Ok, após a correção com `clientsClaim` |
| Catálogo, ficha e imagens entram nos caches `bazar-catalogo-v1`, `bazar-produtos-v1` e `bazar-imagens-v1` | Ok |
| Servidor da aplicação desligado: `/carrinho` abre do cache, com o item salvo | Ok |
| Servidor desligado: `/checkout/sucesso` mostra a página offline própria, não o erro do navegador | Ok |
| Carrinho em IndexedDB, sobrevivendo à recarga | Ok |
| Evento `offline`: barra no topo, pagamento desabilitado com explicação | Ok |
| Nova build com a aba aberta: aviso de versão nova; "Recarregar" ativa o worker novo e mantém o carrinho | Ok |
| Serviço sem chave do Stripe: botão de pagar mostra aviso e preserva o carrinho | Ok |
| Alternância de tema, gravada em `localStorage` | Ok |
| Contraste das cores funcionais nos dois temas | Medido; corrigido em `fix(a11y)` |

### Pagamento, modo de teste

Com `STRIPE_SECRET_KEY` de teste no serviço, pela interface da loja até o Checkout hospedado do Stripe.

| Cenário | Resultado |
|---|---|
| `4242 4242 4242 4242` | Volta para `/checkout/sucesso`; a tela confirma a sessão no serviço, mostra o total cobrado pelo Stripe (US$ 899,99) e esvazia o carrinho |
| `4000 0000 0000 9995` | O Stripe recusa no próprio formulário; ao voltar, `/checkout/cancelado` informa que nada foi cobrado e o carrinho continua com o item |
| `4000 0025 0000 3155` | O Stripe abre o desafio 3D Secure; após completar, a compra é confirmada como no primeiro cenário |
| Fraude de preço contra o Stripe real | `POST /api/checkout` com `"preco": 0.01` e `"precoCentavos": 1` criou a sessão com total recalculado de 199999 centavos, registrado no log do serviço |

### Pendentes de execução manual

Dependem de algo que a automação deste registro não tinha. Ficam para a demonstração:

- Passo 15 do roteiro (`checkout.session.completed` chegando pelo `stripe listen`): exige a CLI do Stripe. A verificação de assinatura está coberta pelo teste automatizado do webhook.
- Modo Offline da aba Rede das ferramentas do desenvolvedor, cortando também o DummyJSON. Acima, o corte foi do servidor da aplicação e o evento `offline` foi simulado na página.
- Instalação em janela própria e layout em 360 px, 768 px e 1440 px.

---

## Como comprovar que é um PWA

Roteiro curto para a defesa:

1. **Instale a loja** e mostre o ícone na área de trabalho, abrindo em janela própria sem barra de navegador.
2. **Desligue a rede e use a loja.** Catálogo visitado, carrinho e total funcionam. Nenhuma das cinco arquiteturas anteriores faz isso.
3. **Mostre a aba Application**, com service worker ativo e o que está em cache.
4. **Adicione itens offline, feche tudo, reabra.** Os itens continuam no carrinho.
5. **Mostre a tela de carrinho offline**, com o pagamento desabilitado e explicado. É a demonstração de que a fronteira foi projetada, não ignorada.
6. **Volte a ficar online** e conclua a compra com cartão de teste.
7. **Mostre a tentativa de alterar o preço** e o serviço ignorando o valor do cliente.

---

## Vantagens e custos desta arquitetura

**O que se ganha**

- **Funciona sem rede**, no limite que foi projetado.
- **Instalável**, sem loja de aplicativos e sem processo de aprovação.
- **Uma base de código** para navegador e para o ícone na tela inicial.
- **Abertura quase instantânea**, porque o shell vem do cache.
- **Atualização sem intervenção do usuário**, diferente de app nativo.

**O que se paga**

- **O service worker é um processo com vida própria.** Ele sobrevive à aba, e um erro nele persiste entre visitas. É a maior fonte de defeito difícil de reproduzir nesta arquitetura.
- **Cache envelhece.** Toda estratégia é uma aposta sobre o que pode estar velho.
- **Depuração mais difícil.** O que você vê pode vir do cache, da rede ou de uma versão antiga do service worker.
- **HTTPS obrigatório**, o que restringe hospedagem.
- **Nem tudo degrada bem.** Pagamento não funciona offline, e nenhuma engenharia muda isso.
- **SEO fraco**, herdado de ser uma aplicação de página única — limitação reconhecida, cuja solução é o assunto do terceiro projeto da série.

---

## Escopo

**Dentro**

- Catálogo com categorias, filtros, busca, paginação e ficha de produto
- Carrinho com persistência em IndexedDB
- Service worker com estratégia por tipo de recurso e página offline
- Manifesto, ícones e instalação
- Aviso de atualização de versão
- Checkout com Stripe em modo de teste, com recálculo no servidor
- Webhook com assinatura verificada
- Dois temas, midnight como padrão

**Fora**

- Autenticação e conta de usuário
- Histórico de pedidos e banco de dados
- Notificações push, que exigiriam serviço de push e chaves próprias
- Sincronização em segundo plano para enviar pedidos feitos offline
- Pagamento em produção, com dinheiro real
- Internacionalização e conversão de moeda

**Evoluções possíveis**

- Sincronização em segundo plano, enviando o pedido quando a conexão volta
- Notificações push para confirmação de pedido
- Medir o tamanho do precache e o tempo de abertura instalado contra o do navegador

---

## Critérios de pronto

- [ ] A loja instala e abre em janela própria
- [ ] Service worker ativo, com shell precacheado
- [ ] Catálogo visitado e imagens funcionam offline
- [ ] Produto não visitado mostra tela própria offline, não erro do navegador
- [ ] Carrinho funciona offline e sobrevive a fechar o navegador
- [ ] Pagamento desabilitado offline, com explicação visível
- [ ] Checkout conclui com `4242 4242 4242 4242` em modo de teste
- [ ] Recusa e autenticação adicional têm telas próprias
- [ ] Preço alterado pelo cliente não altera o valor cobrado, com teste registrado
- [ ] Webhook recebido com assinatura verificada
- [ ] Aviso de versão nova aparece após nova build
- [ ] Os dois temas passam em contraste, inclusive nas cores funcionais
- [ ] Layout íntegro em 360 px, 768 px e 1440 px
- [ ] Navegação por teclado completa, foco sempre visível
- [ ] Nenhuma chave do Stripe em arquivo versionado, em nenhum ponto do histórico
- [ ] Um commit por tarefa, no padrão definido, sem linha de coautoria de ferramenta

---

## Licença e créditos

Código sob licença MIT.

Dados de produto da API pública **DummyJSON**, usados para fins didáticos. Pagamentos processados pelo **Stripe** exclusivamente em modo de teste — nenhuma transação real ocorre neste projeto. Tipografia Manrope, sob SIL Open Font License. Projeto acadêmico, sem vínculo com as empresas citadas.
