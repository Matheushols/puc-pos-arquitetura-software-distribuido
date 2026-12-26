# Garagem: marketplace de carros usados (GraphQL)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 3 – GraphQL**
> Terceiro backend da Unidade 3. O domínio segue os classificados de veículos que já existem no mercado, como Webmotors e OLX Autos: lojistas e pessoas físicas anunciam carros, e os compradores buscam, comparam, favoritam e fazem propostas. O nome "Garagem", as lojas, as pessoas e os valores de tabela deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21, Spring Boot, Spring for GraphQL, Federation JVM (MIT), PostgreSQL, Redis, Hive Gateway (MIT), GraphQL Mesh Compose (MIT), Keycloak, WireMock e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#23-plano-de-implementação) estão concluídas, com 175 testes verdes e os casos T01 a T24 cobertos. Os subgrafos são testados com PostgreSQL e Redis de verdade (Testcontainers), e o gateway com a pilha inteira do Compose, nos modos de desenvolvimento e de produção. O exemplo da seção 18 foi repetido com `scripts/roteiro.sh`: busca com 3 consultas SQL, página com custo 26, parcela de R$ 1.526,88, queda de preço entregue por *subscription*, proposta aceita, consultas maliciosas recusadas e resposta parcial com o Preços parado. Para rodar, veja [Como rodar](#27-como-rodar). As diferenças em relação ao texto da especificação e as escolhas feitas onde ela era omissa estão em [Decisões de implementação](#28-decisões-de-implementação).

---

## English

**Garagem** is a used-car marketplace with a single federated GraphQL API. Buyers search listings, compare prices with a reference table, simulate financing, save favorites and send offers. Four services (listings, sellers, prices and interactions) are combined into one graph by a gateway.

**Tech stack:** Java 21, Spring Boot, Spring for GraphQL, Hive Gateway, PostgreSQL, Redis, Keycloak, WireMock, Testcontainers, Docker Compose.

### Highlights

- **No N+1 queries:** a search that returns 20 listings runs only 3 SQL queries, thanks to DataLoader.
- **Protected API:** limits on query depth and cost, registered queries only in production, and field-level authorization.
- **Partial responses:** if one service is down, the rest of the page still loads.
- **Real-time price alerts** through GraphQL subscriptions (WebSocket or SSE).
- **Schema checks in CI** reject changes that would break the registered queries.
- **175 automated tests** across the services and the gateway.

### How to run

Requires JDK 21 and Docker. Node 24 is needed only for the gateway tools and tests.

```bash
cp .env.exemplo .env
docker compose up -d --build --wait
./scripts/roteiro.sh                    # end-to-end walkthrough
```

Open the graph at `http://localhost:4000/graphql`. Run the service tests with `./mvnw verify`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [Atores](#2-atores)
3. [Escopo do MVP](#3-escopo-do-mvp)
4. [Requisitos funcionais](#4-requisitos-funcionais)
5. [Regras de negócio](#5-regras-de-negócio)
6. [O estilo GraphQL](#6-o-estilo-graphql)
7. [Visão arquitetural da solução](#7-visão-arquitetural-da-solução)
8. [O esquema](#8-o-esquema)
9. [O problema N+1 e o DataLoader](#9-o-problema-n1-e-o-dataloader)
10. [Federação: um grafo, quatro subgrafos](#10-federação-um-grafo-quatro-subgrafos)
11. [Proteções específicas do GraphQL](#11-proteções-específicas-do-graphql)
12. [Cache](#12-cache)
13. [Evolução do esquema sem versões](#13-evolução-do-esquema-sem-versões)
14. [Atributos de qualidade](#14-atributos-de-qualidade)
15. [ADR-U3-03: GraphQL federado para as telas do marketplace](#15-adr-u3-03-graphql-federado-para-as-telas-do-marketplace)
16. [Estrutura de repositório e pacotes](#16-estrutura-de-repositório-e-pacotes)
17. [Ciclos de vida](#17-ciclos-de-vida)
18. [Exemplo completo: um hatch em Belo Horizonte](#18-exemplo-completo-um-hatch-em-belo-horizonte)
19. [Tratamento de erros](#19-tratamento-de-erros)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para o próximo protocolo](#24-ponte-para-o-próximo-protocolo)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

A página de um carro anunciado junta informações de lugares diferentes:

| Informação | De onde vem |
|---|---|
| Título, preço, quilometragem, opcionais, fotos | Cadastro de anúncios |
| Nome, cidade e reputação do vendedor | Cadastro de vendedores |
| Preço de referência da tabela FIPE | Serviço externo de preços |
| Simulação de financiamento | Serviço externo do banco parceiro |
| Perguntas e respostas, favoritos, propostas | Interações dos usuários |

E cada tela precisa de um **pedaço diferente** disso:

| Tela | O que precisa |
|---|---|
| Lista de resultados no app | Título, preço, cidade, foto de capa, selo "abaixo da FIPE" |
| Página completa no site | Tudo: fotos, opcionais, vendedor, FIPE, simulação, perguntas |
| Comparador | Os mesmos 10 campos de 2 a 4 carros |
| Painel do lojista | Seus anúncios com visualizações, favoritos e propostas |

Com REST, há dois caminhos ruins. Endpoints genéricos fazem o app pedir **dados demais** (*over-fetching*) ou fazer **várias chamadas** para montar uma tela (*under-fetching*). Endpoints sob medida para cada tela (o padrão BFF) obrigam o backend a mudar toda vez que uma tela muda.

### 1.2 Proposta

O **Garagem** expõe **um único grafo GraphQL**. Cada tela escreve a consulta com **exatamente os campos de que precisa** e recebe tudo numa chamada. Por trás, quatro serviços cuidam cada um do seu domínio, e um *gateway* de federação junta as partes.

### 1.3 O que vem do mercado

| Funcionalidade comum em classificados de veículos | No Garagem (MVP) |
|---|---|
| Busca com filtros (marca, modelo, preço, ano, km, cidade) | Sim |
| Página do anúncio com fotos e opcionais | Sim |
| Comparação com a tabela FIPE | Sim (FIPE simulada) |
| Simulação de financiamento | Sim (banco simulado) |
| Favoritos e alerta de queda de preço | Sim, em tempo real |
| Perguntas públicas ao vendedor | Sim |
| Proposta de compra | Sim |
| Painel do lojista com métricas | Sim |
| Pagamento, vistoria, laudo cautelar, transferência | Não |
| Moderação de fotos com IA | Não (Unidade 4) |

---

## 2. Atores

| Ator | Canal | Responsabilidades |
|---|---|---|
| **Visitante** | App e site | Busca e vê anúncios, sem login |
| **Comprador** | App e site, logado | Favorita, pergunta, faz propostas, recebe alertas |
| **Vendedor particular** | App | Anuncia até 2 carros, responde perguntas e propostas |
| **Lojista** | Painel web | Anuncia em volume, acompanha métricas |
| **Moderador** | Painel interno | Suspende anúncios irregulares |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Quatro **subgrafos**: Anúncios, Vendedores, Preços e Interações
- Um **gateway** de federação (Hive Gateway) com um grafo único
- *Queries*, *mutations* e *subscriptions*
- DataLoader em todos os campos que buscam dados relacionados
- Paginação por cursor no padrão Relay
- Limites de profundidade e de custo, *persisted documents*, introspecção desligada em produção
- Autorização por campo
- Docker Compose com FIPE e banco simulados

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Telas do app e do site | O repositório é só de backend |
| Upload de fotos | Vai direto para um armazenamento de objetos por URL assinada. O GraphQL recebe só a referência |
| Busca textual avançada (OpenSearch) | O MVP filtra no PostgreSQL. Fica como evolução |
| Pagamento e transferência | Outro domínio, com regras próprias |

---

## 4. Requisitos funcionais

| ID | Requisito | Subgrafo | Operação |
|---|---|---|---|
| RF01 | Buscar anúncios com filtros e paginação | Anúncios | `query anuncios` |
| RF02 | Ver um anúncio completo | Anúncios + todos | `query anuncio` |
| RF03 | Publicar, editar preço, pausar e vender um anúncio | Anúncios | `mutation` |
| RF04 | Ver vendedor e reputação | Vendedores | campo `Anuncio.vendedor` |
| RF05 | Mostrar preço FIPE e diferença | Preços | campo `Anuncio.precoReferencia` |
| RF06 | Simular financiamento | Preços | campo `Anuncio.simularFinanciamento` |
| RF07 | Favoritar e desfavoritar | Interações | `mutation` |
| RF08 | Perguntar e responder | Interações | `mutation` |
| RF09 | Enviar e responder proposta | Interações | `mutation` |
| RF10 | Avisar queda de preço de favorito | Interações | `subscription precoAlterado` |
| RF11 | Avisar o vendedor de proposta recebida | Interações | `subscription propostaRecebida` |
| RF12 | Painel do lojista com métricas | Anúncios + Interações | `query meusAnuncios` |

---

## 5. Regras de negócio

### Anúncios

- **RN01: limite do particular.** Um vendedor particular tem no máximo **2 anúncios ativos**. Lojistas não têm limite.
- **RN02: preço.** O preço fica entre **R$ 5.000 e R$ 5.000.000**. A edição de preço é registrada no histórico do anúncio.
- **RN03: fotos.** Mínimo de **3** e máximo de **20** fotos. A primeira é a capa.
- **RN04: placa.** A placa é guardada, mas **nunca exposta** no grafo. O grafo mostra só o **final da placa** (último dígito), que importa para o rodízio de algumas cidades.

### Preços

- **RN05: selo FIPE.** O selo **"abaixo da FIPE"** aparece quando o preço está **3% ou mais** abaixo do valor de referência do mesmo modelo e ano.
- **RN06: cache da FIPE.** A tabela de referência muda uma vez por mês. O valor fica em cache por **24 horas**.
- **RN07: simulação.** A simulação usa entrada mínima de **20%** e prazo de **12 a 60 meses**. A taxa vem do banco parceiro e é informada como **simulação, sem garantia de aprovação**.

### Interações

- **RN08: telefone do vendedor.** Só aparece para **comprador logado** e conta como "contato revelado" nas métricas do lojista.
- **RN09: proposta.** Valor mínimo de **70% do preço anunciado**. Uma proposta aberta por comprador e anúncio. Ela expira em **48 horas**.
- **RN10: alerta de queda de preço.** Quem favoritou é avisado quando o preço **cai**. Aumentos não geram aviso.
- **RN11: perguntas.** São públicas, moderadas por lista de palavras proibidas, e não podem conter telefone ou e-mail (para manter o contato dentro da plataforma).

---

## 6. O estilo GraphQL

### 6.1 A ideia

O GraphQL foi criado no Facebook em 2012 para o app móvel e aberto em 2015. Hoje é mantido pela GraphQL Foundation, na Linux Foundation. Três ideias o definem:

1. **Um esquema tipado** descreve todos os dados e operações disponíveis.
2. **O cliente escreve a consulta**, dizendo quais campos quer, inclusive de objetos relacionados.
3. **Um único endereço** (`POST /graphql`) atende todas as operações.

### 6.2 Os três tipos de operação

| Operação | Para quê | No Garagem |
|---|---|---|
| `query` | Ler | Buscar anúncios, ver um anúncio |
| `mutation` | Alterar | Publicar, favoritar, enviar proposta |
| `subscription` | Receber eventos ao vivo | Queda de preço, proposta recebida |

### 6.3 Comparação com os estilos anteriores

| | REST (Hospeda) | gRPC (Rota Viva) | **GraphQL (Garagem)** |
|---|---|---|---|
| Quem escolhe os campos | Servidor | Servidor | **Cliente** |
| Endereços | Um por recurso | Um por método | **Um só** |
| Contrato | OpenAPI | `.proto` | **Esquema SDL** |
| Formato | JSON | Binário | **JSON** |
| Cache HTTP | Nativo (`GET`, `ETag`) | Não | **Difícil** (seção 12) |
| Versionamento | `/v1`, `/v2` | Pacote `v1`, `v2` | **Sem versões: evolução e `@deprecated`** |
| Códigos de erro | Status HTTP | Status gRPC | **Quase sempre HTTP 200, erros no corpo** |
| Ponto fraco típico | Muitas chamadas por tela | Navegador | **N+1, consultas caras, cache** |

### 6.4 Os resolvers

No servidor, cada **campo** do esquema tem uma função que o resolve (*resolver*). A consulta é executada como uma árvore: primeiro os campos de cima, depois os de baixo, para cada objeto. É isso que dá a flexibilidade, e é também a origem do problema N+1 (seção 9).

---

## 7. Visão arquitetural da solução

### 7.1 Topologia

```mermaid
flowchart LR
    app([App])
    site([Site])
    painel([Painel do lojista])

    subgraph borda [Borda]
        gw["Hive Gateway<br/>grafo federado<br/>profundidade, custo, persisted documents<br/>JWT, cache de respostas"]
    end

    kc["Keycloak<br/>login (OIDC)"]

    subgraph subgrafos [Subgrafos Spring for GraphQL]
        an["Anúncios"]
        ve["Vendedores"]
        pr["Preços"]
        it["Interações<br/>(subscriptions)"]
    end

    pg[("PostgreSQL<br/>um schema por subgrafo")]
    rd[("Redis<br/>cache FIPE, Streams de eventos")]
    fipe["FIPE<br/>(WireMock)"]
    banco["Banco parceiro<br/>(WireMock)"]

    app & site & painel -->|"POST /graphql<br/>WebSocket / SSE"| gw
    app & site & painel -.->|login| kc
    gw -.->|JWKS| kc
    gw --> an & ve & pr & it
    an --> pg
    ve --> pg
    it --> pg
    pr --> rd
    pr --> fipe & banco
    an -->|"outbox → Stream precos"| rd
    rd -->|"consumer group"| it
```

**Pontos principais:**

- Os clientes só conhecem o **gateway**. Ele recebe a consulta, monta um **plano de execução** e chama os subgrafos necessários.
- Cada subgrafo é dono de um pedaço do grafo e do seu schema no banco, como nos microsserviços da Trilha.
- O subgrafo **Preços** não tem banco: busca a FIPE e o banco parceiro e guarda em cache no Redis.
- Uma mudança de preço sai do Anúncios por **outbox** para um **Redis Stream**. O Interações consome o *stream* e dispara as *subscriptions*.

### 7.2 Diagrama de entidades: o grafo (tipos GraphQL)

```mermaid
classDiagram
    direction LR

    class Query {
        <<root>>
        +anuncios(filtro, first, after) AnuncioConnection
        +anuncio(id) Anuncio
        +meusAnuncios(first, after) AnuncioConnection
        +meusFavoritos(first, after) AnuncioConnection
    }
    class Mutation {
        <<root>>
        +publicarAnuncio(input) PublicarAnuncioPayload
        +alterarPreco(input) AlterarPrecoPayload
        +favoritar(anuncioId) FavoritarPayload
        +perguntar(input) PerguntarPayload
        +enviarProposta(input) EnviarPropostaPayload
        +responderProposta(input) ResponderPropostaPayload
    }
    class Subscription {
        <<root>>
        +precoAlterado() PrecoAlterado
        +propostaRecebida() Proposta
    }
    class Anuncio {
        <<entity @key id>>
        +ID id
        +String titulo
        +Dinheiro preco
        +Int ano
        +Int quilometragem
        +Cambio cambio
        +String cidade
        +Int finalPlaca
        +Foto fotoCapa
        +fotos(first) [Foto]
        +[String] opcionais
        +StatusAnuncio status
    }
    class Vendedor {
        <<entity @key id>>
        +ID id
        +String nome
        +TipoVendedor tipo
        +Reputacao reputacao
        +String telefone (@authenticated)
        +anuncios(first, after) AnuncioConnection
    }
    class PrecoReferencia {
        <<Preços>>
        +String codigoFipe
        +Dinheiro valor
        +String mesReferencia
        +Float diferencaPercentual
        +Boolean abaixoDaFipe
    }
    class SimulacaoFinanciamento {
        <<Preços>>
        +Dinheiro entrada
        +Int parcelas
        +Float taxaMensal
        +Dinheiro valorParcela
        +Dinheiro totalPago
    }
    class Proposta {
        <<Interações>>
        +ID id
        +Dinheiro valor
        +StatusProposta status
        +DateTime expiraEm
    }
    class Pergunta {
        <<Interações>>
        +ID id
        +String texto
        +String resposta
    }

    Query ..> Anuncio
    Anuncio --> Vendedor : vendedor
    Anuncio --> PrecoReferencia : precoReferencia
    Anuncio --> SimulacaoFinanciamento : simularFinanciamento(entrada, parcelas)
    Anuncio --> "*" Pergunta : perguntas
    Anuncio --> "*" Proposta : propostas (só o dono)
    Vendedor --> "*" Anuncio : anuncios
```

**Como ler:** `Anuncio` e `Vendedor` são **entidades federadas** (`@key(fields: "id")`). Cada subgrafo acrescenta campos ao tipo que pertence a outro: o Preços acrescenta `precoReferencia` e `simularFinanciamento` ao `Anuncio`, e o Interações acrescenta `perguntas`, `favoritado` e `propostas`. Para o cliente, é tudo um único tipo `Anuncio`.

### 7.3 Diagrama de entidades do domínio (por subgrafo)

```mermaid
classDiagram
    direction LR

    class AnuncioDominio {
        <<Anúncios>>
        +UUID id
        +UUID vendedorId
        +String codigoFipe
        +BigDecimal preco
        +StatusAnuncio status
        +alterarPreco(BigDecimal) EventoPrecoAlterado
        +pausar()
        +marcarVendido()
    }
    class Foto {
        <<Anúncios>>
        +UUID id
        +UUID anuncioId
        +int ordem
        +String url
    }
    class VendedorDominio {
        <<Vendedores>>
        +UUID id
        +TipoVendedor tipo
        +String nome
        +String telefone
        +podePublicar(int ativos) boolean
    }
    class CalculadoraFinanciamento {
        <<Preços>>
        +simular(preco, entrada, parcelas, taxa) Simulacao
    }
    class ClienteFipe {
        <<Preços>>
        +valores(Set~String~ codigos) Map
    }
    class PropostaDominio {
        <<Interações>>
        +UUID id
        +UUID anuncioId
        +UUID compradorId
        +BigDecimal valor
        +StatusProposta status
        +Instant expiraEm
        +aceitar()
        +recusar()
        +expirar()
    }
    class Favorito {
        <<Interações>>
        +UUID compradorId
        +UUID anuncioId
        +BigDecimal precoQuandoFavoritou
    }

    AnuncioDominio "1" *-- "3..20" Foto
    AnuncioDominio ..> VendedorDominio : vendedorId (referência)
    CalculadoraFinanciamento ..> ClienteFipe
    PropostaDominio ..> AnuncioDominio : anuncioId (referência)
    Favorito ..> AnuncioDominio : anuncioId (referência)
```

Entre subgrafos só há **referências por identificador**. Nenhum subgrafo lê a tabela de outro: quem junta os dados é o gateway.

### 7.4 Diagrama de entidades persistidas

```mermaid
erDiagram
    ANUNCIO ||--|{ FOTO : tem
    ANUNCIO ||--o{ HISTORICO_PRECO : registra
    ANUNCIO ||--o{ OUTBOX : publica
    VENDEDOR ||--o{ AVALIACAO : recebe
    FAVORITO }o--|| ANUNCIO_REF : aponta
    PROPOSTA }o--|| ANUNCIO_REF : aponta
    PERGUNTA }o--|| ANUNCIO_REF : aponta

    ANUNCIO {
        uuid id PK
        uuid vendedor_id
        varchar codigo_fipe
        varchar titulo
        numeric preco
        smallint ano
        int quilometragem
        varchar cambio
        varchar cidade
        varchar placa_cifrada
        smallint final_placa
        varchar status
        timestamptz publicado_em
    }
    FOTO {
        uuid id PK
        uuid anuncio_id FK
        smallint ordem
        varchar url
    }
    HISTORICO_PRECO {
        bigint id PK
        uuid anuncio_id FK
        numeric preco_anterior
        numeric preco_novo
        timestamptz alterado_em
    }
    OUTBOX {
        bigint id PK
        uuid anuncio_id
        varchar tipo
        jsonb dados
        timestamptz criado_em
        timestamptz publicado_em
    }
    VENDEDOR {
        uuid id PK
        varchar tipo
        varchar nome
        varchar telefone_cifrado
        varchar cidade
        uuid usuario_keycloak UK
    }
    AVALIACAO {
        bigint id PK
        uuid vendedor_id FK
        smallint nota
        varchar comentario
    }
    ANUNCIO_REF {
        uuid id PK
        uuid vendedor_id
        numeric preco_atual
        varchar status
    }
    FAVORITO {
        uuid comprador_id PK
        uuid anuncio_id PK
        numeric preco_quando_favoritou
        timestamptz criado_em
    }
    PROPOSTA {
        uuid id PK
        uuid anuncio_id
        uuid comprador_id
        numeric valor
        varchar status
        timestamptz expira_em
    }
    PERGUNTA {
        uuid id PK
        uuid anuncio_id
        uuid comprador_id
        varchar texto
        varchar resposta
        timestamptz criada_em
    }
```

**Restrições e observações:**

- Schemas separados: `anuncios` (ANUNCIO, FOTO, HISTORICO_PRECO, OUTBOX), `vendedores` (VENDEDOR, AVALIACAO) e `interacoes` (ANUNCIO_REF, FAVORITO, PROPOSTA, PERGUNTA). Cada subgrafo tem usuário próprio no banco, com acesso só ao seu schema.
- `ANUNCIO_REF` é uma **cópia mínima** mantida pelo Interações a partir dos eventos do Anúncios, para validar propostas (RN09) sem chamar outro subgrafo.
- Índice parcial em `ANUNCIO (cidade, preco) WHERE status = 'ATIVO'` para a busca principal.
- `PROPOSTA`: índice único parcial `(anuncio_id, comprador_id) WHERE status = 'ABERTA'` para a RN09.

### 7.5 Sequência: uma consulta federada

```mermaid
sequenceDiagram
    autonumber
    participant C as App
    participant G as Hive Gateway
    participant A as Anúncios
    participant V as Vendedores
    participant P as Preços
    participant R as Redis
    participant F as FIPE

    C->>G: query BuscaCelular (hash do persisted document)
    G->>G: valida profundidade e custo, monta o plano
    G->>A: anuncios(filtro, first: 20) { id titulo preco fotoCapa vendedor { id } }
    A-->>G: 20 anúncios (2 SQL: anúncios + capas em lote)
    par em paralelo
        G->>V: _entities(20 representações Vendedor)
        V-->>G: nomes (1 SQL com IN)
    and
        G->>P: _entities(20 representações Anuncio) { precoReferencia }
        P->>R: MGET de 14 códigos FIPE
        R-->>P: 11 encontrados
        P->>F: 3 códigos que faltavam
        P-->>G: selos
    end
    G-->>C: uma resposta JSON montada
```

### 7.6 Sequência: queda de preço até a subscription

```mermaid
sequenceDiagram
    autonumber
    participant L as Lojista
    participant G as Gateway
    participant A as Anúncios
    participant DB as PostgreSQL
    participant R as Redis Stream
    participant I as Interações
    participant C as Comprador (app aberto)

    C->>G: subscription { precoAlterado { ... } } (WebSocket)
    G->>I: repassa a assinatura
    L->>G: mutation alterarPreco(66900)
    G->>A: alterarPreco
    A->>DB: UPDATE anuncio + INSERT historico + INSERT outbox (mesma transação)
    A-->>G: payload com o novo preço
    A->>R: publicador do outbox: XADD garagem:precos
    R-->>I: XREADGROUP
    I->>DB: favoritos do anúncio, atualiza ANUNCIO_REF
    I-->>G: evento para cada assinante que favoritou
    G-->>C: precoAlterado { de: 68900, para: 66900 }
```

---

## 8. O esquema

### 8.1 Organização

Cada subgrafo tem o seu arquivo `.graphqls`. O gateway compõe o **supergrafo** a partir deles.

```
subgrafo-anuncios/src/main/resources/graphql/anuncios.graphqls
subgrafo-vendedores/src/main/resources/graphql/vendedores.graphqls
subgrafo-precos/src/main/resources/graphql/precos.graphqls
subgrafo-interacoes/src/main/resources/graphql/interacoes.graphqls
```

### 8.2 Subgrafo Anúncios (trecho)

```graphql
extend schema @link(url: "https://specs.apollo.dev/federation/v2.5",
                    import: ["@key", "@shareable", "@authenticated", "@requiresScopes", "@cost", "@listSize"])

scalar DateTime
scalar Dinheiro      # decimal com 2 casas, em reais, serializado como string "68900.00"

type Query {
  "Busca de anúncios ativos. Paginação por cursor."
  anuncios(filtro: FiltroAnuncios, first: Int = 20, after: String): AnuncioConnection!
    @listSize(slicingArguments: ["first"], sizedFields: ["edges"])
  anuncio(id: ID!): Anuncio
  meusAnuncios(first: Int = 20, after: String): AnuncioConnection! @authenticated
}

type Mutation {
  publicarAnuncio(input: PublicarAnuncioInput!): PublicarAnuncioPayload! @authenticated
  alterarPreco(input: AlterarPrecoInput!): AlterarPrecoPayload! @authenticated
}

type Anuncio @key(fields: "id") {
  id: ID!
  titulo: String!
  preco: Dinheiro!
  ano: Int!
  quilometragem: Int!
  cambio: Cambio!
  cidade: String!
  finalPlaca: Int!
  fotoCapa: Foto!
  fotos(first: Int = 20): [Foto!]! @listSize(slicingArguments: ["first"])
  opcionais: [String!]!
  status: StatusAnuncio!
  vendedor: Vendedor!
  publicadoEm: DateTime!
}

type Vendedor @key(fields: "id", resolvable: false) {
  id: ID!
}

input FiltroAnuncios {
  marca: String
  modelo: String
  precoMaximo: Dinheiro
  anoMinimo: Int
  quilometragemMaxima: Int
  cidade: String
  cambio: Cambio
}

type AnuncioConnection {
  edges: [AnuncioEdge!]!
  pageInfo: PageInfo!
  totalCount: Int!
}
type AnuncioEdge { cursor: String!  node: Anuncio! }
type PageInfo { hasNextPage: Boolean!  endCursor: String }

input AlterarPrecoInput { anuncioId: ID!  novoPreco: Dinheiro! }

type AlterarPrecoPayload {
  anuncio: Anuncio
  erros: [ErroDeUsuario!]!
}

type ErroDeUsuario {
  campo: [String!]
  codigo: CodigoErro!
  mensagem: String!
}

enum Cambio { MANUAL AUTOMATICO }
enum StatusAnuncio { RASCUNHO ATIVO PAUSADO VENDIDO SUSPENSO }
enum CodigoErro { PRECO_FORA_DA_FAIXA LIMITE_DE_ANUNCIOS NAO_E_DONO FOTOS_INSUFICIENTES PROPOSTA_ABAIXO_DO_MINIMO PROPOSTA_JA_ABERTA ANUNCIO_INDISPONIVEL }
```

### 8.3 Subgrafo Preços: estendendo um tipo de outro subgrafo

```graphql
type Anuncio @key(fields: "id") {
  id: ID!
  codigoFipe: String! @external
  preco: Dinheiro! @external
  ano: Int! @external
  precoReferencia: PrecoReferencia @requires(fields: "codigoFipe preco ano")
  simularFinanciamento(entrada: Dinheiro!, parcelas: Int!): SimulacaoFinanciamento
    @requires(fields: "preco")
}
```

O `@requires` diz ao gateway: "para resolver `precoReferencia`, busque antes `codigoFipe`, `preco` e `ano` no subgrafo dono". O cliente não precisa pedir esses campos: o gateway inclui no plano. (`codigoFipe` é marcado `@inaccessible` no Anúncios: existe no supergrafo, mas não aparece para os clientes.)

### 8.4 Subgrafo Interações (trecho)

```graphql
type Anuncio @key(fields: "id") {
  id: ID!
  perguntas(first: Int = 5, after: String): PerguntaConnection!
  favoritado: Boolean! @authenticated
  totalFavoritos: Int!
  propostas(first: Int = 20): [Proposta!]! @authenticated    # só o dono do anúncio (verificado no resolver)
}

type Mutation {
  favoritar(anuncioId: ID!): FavoritarPayload! @authenticated
  enviarProposta(input: EnviarPropostaInput!): EnviarPropostaPayload! @authenticated
  responderProposta(input: ResponderPropostaInput!): ResponderPropostaPayload! @authenticated
  perguntar(input: PerguntarInput!): PerguntarPayload! @authenticated
}

type Subscription {
  "Quedas de preço dos anúncios que o usuário favoritou."
  precoAlterado: PrecoAlterado! @authenticated
  "Propostas recebidas nos anúncios do usuário."
  propostaRecebida: Proposta! @authenticated
}

type PrecoAlterado {
  anuncio: Anuncio!
  precoAnterior: Dinheiro!
  precoNovo: Dinheiro!
  alteradoEm: DateTime!
}
```

### 8.5 Convenções do esquema

| Convenção | Por quê |
|---|---|
| Uma *mutation* recebe um único `input` e devolve um `Payload` | O formato pode crescer sem quebrar clientes |
| Erros de regra de negócio vão em `payload.erros`, tipados | O cliente trata cada `CodigoErro` na tela. O campo `errors` do GraphQL fica para falhas técnicas (seção 19) |
| Listas que podem crescer são *connections* com cursor | Paginação estável mesmo com anúncios entrando e saindo |
| Campos não nulos (`!`) só quando sempre existem | Um campo nulo indevido "sobe" e anula o objeto pai |
| Dinheiro como escalar próprio, em string | Evita erro de arredondamento de ponto flutuante em JSON |
| Nomes em português, `camelCase` para campos, `PascalCase` para tipos | Coerência com a série |

---

## 9. O problema N+1 e o DataLoader

### 9.1 O problema

A busca do app pede 20 anúncios com a capa, o nome do vendedor e o selo da FIPE:

```graphql
query BuscaCelular($filtro: FiltroAnuncios) {
  anuncios(filtro: $filtro, first: 20) {
    edges {
      node {
        id titulo preco ano quilometragem cidade
        fotoCapa { url }
        vendedor { nome }
        precoReferencia { abaixoDaFipe }
      }
    }
    pageInfo { hasNextPage endCursor }
  }
}
```

Com *resolvers* ingênuos, cada campo relacionado é resolvido **um anúncio por vez**:

| Etapa | Operações |
|---|---|
| Buscar os 20 anúncios | 1 consulta |
| `fotoCapa` de cada anúncio | 20 consultas |
| `vendedor` de cada anúncio | 20 consultas |
| `precoReferencia` de cada anúncio | 20 buscas de FIPE |
| **Total** | **61 operações** |

É o **N+1**: 1 consulta para a lista e mais N para cada campo relacionado.

### 9.2 A solução: DataLoader

O **DataLoader** junta, dentro de uma mesma execução, todos os pedidos de um mesmo tipo de dado e faz **uma única busca em lote**. Também remove chaves repetidas. No Spring for GraphQL, isso é o `@BatchMapping` (ou um `DataLoader` registrado no `BatchLoaderRegistry`).

| Etapa | Operações com DataLoader |
|---|---|
| Buscar os 20 anúncios | 1 consulta |
| Capas dos 20 anúncios | 1 consulta (`WHERE anuncio_id IN (...) AND ordem = 1`) |
| 20 vendedores (são 9 diferentes) | 1 consulta com 9 chaves |
| FIPE de 20 anúncios (14 códigos diferentes) | 1 `MGET` no Redis com 14 chaves + só os que faltam na FIPE |
| **Total** | **4 operações** (mais as chamadas à FIPE que não estavam em cache) |

### 9.3 Com federação

Com o grafo dividido em subgrafos, o DataLoader trabalha em dois níveis:

- **No gateway:** cada subgrafo recebe **uma** chamada `_entities` com as 20 representações, e não 20 chamadas.
- **Em cada subgrafo:** a resolução das 20 representações usa DataLoader para virar uma consulta.

Na busca do exemplo, isso dá **3 chamadas HTTP** do gateway (Anúncios, depois Vendedores e Preços em paralelo), **3 consultas SQL** e **1 `MGET`** no Redis.

**Regra do projeto:** todo campo que busca um objeto relacionado usa `@BatchMapping`. Um teste de arquitetura com ArchUnit falha se um `@SchemaMapping` chamar um repositório para um tipo relacionado sem passar por um DataLoader, e um teste de integração conta as consultas SQL de cada operação (seção 21).

---

## 10. Federação: um grafo, quatro subgrafos

### 10.1 Por que federar

| Alternativa | Problema |
|---|---|
| Um único servidor GraphQL monolítico | Um time só para tudo. Qualquer mudança passa pelo mesmo deploy |
| *Schema stitching* manual | O gateway precisa conhecer as regras de junção de cada tipo |
| **Federação** | Cada subgrafo declara o que possui (`@key`) e o que acrescenta. A composição é automática e verificada |

### 10.2 Composição

1. Cada subgrafo publica o seu SDL com as diretivas de federação.
2. A ferramenta de composição (GraphQL Mesh Compose, MIT) junta tudo num **supergrafo** e **falha** se houver conflito, como dois subgrafos definindo o mesmo campo sem `@shareable`.
3. O Hive Gateway carrega o supergrafo e passa a planejar as consultas.

No pipeline de CI, a composição roda a cada mudança de esquema. No Docker Compose, roda num contêiner de uma só execução antes do gateway subir (seção 22).

### 10.3 Quem é dono do quê

| Tipo ou campo | Dono | Outros subgrafos |
|---|---|---|
| `Anuncio` (dados do carro, fotos, status) | Anúncios | — |
| `Anuncio.precoReferencia`, `simularFinanciamento` | Preços | usa `@requires` |
| `Anuncio.perguntas`, `favoritado`, `propostas`, `totalFavoritos` | Interações | — |
| `Vendedor` | Vendedores | Anúncios referencia por `id` |
| `Vendedor.anuncios` | Anúncios | — |
| `Subscription` | Interações | — |

### 10.4 Falha parcial

Se o subgrafo Preços estiver fora, a busca **ainda funciona**: `precoReferencia` volta `null`, e o motivo aparece em `errors` com o caminho do campo. A tela esconde o selo. Por isso `precoReferencia` é **anulável** no esquema: um `!` ali derrubaria o anúncio inteiro por causa de um selo.

---

## 11. Proteções específicas do GraphQL

A flexibilidade do GraphQL tem um custo: **o cliente monta a consulta**, então um cliente mal-intencionado pode montar uma consulta caríssima com um único pedido.

### 11.1 Limite de profundidade

`Anuncio.vendedor.anuncios.vendedor.anuncios...` é válido no esquema, e cada nível multiplica o trabalho. O gateway recusa consultas com **profundidade acima de 8**.

### 11.2 Limite de custo (*demand control*)

Profundidade não basta: uma consulta rasa pode pedir 100 anúncios com 50 fotos cada. O gateway calcula o **custo estimado** antes de executar:

| Regra | Valor |
|---|---|
| Cada objeto retornado | custo 1 |
| Lista com `first: N` (`@listSize`) | multiplica o custo dos filhos por N |
| Escalares | custo 0 |
| Campos com chamada externa (`simularFinanciamento`) | custo 5 (`@cost(weight: 5)`) |
| **Custo máximo por operação** | **1.000** |

| Consulta | Custo estimado |
|---|---|
| Busca do celular (20 anúncios com capa e vendedor) | 20 × (1 + 1 + 1) = **60** |
| Página completa de um anúncio (seção 18.3) | **26** |
| 100 anúncios com 50 fotos cada | 100 × (1 + 50) = **5.100 → recusada** |

### 11.3 *Persisted documents* (consultas registradas)

Em produção, o app e o site **não enviam o texto da consulta**: enviam só o **hash** de uma consulta registrada no build do cliente. O gateway tem a lista das consultas permitidas e **recusa qualquer texto novo** de clientes públicos.

| Ganho | Por quê |
|---|---|
| Segurança | Um atacante não consegue mandar uma consulta inventada |
| Desempenho | Pedido menor. Consulta já validada e com plano em cache |
| Observabilidade | Métricas por nome de operação conhecida |

O painel do lojista e o ambiente de desenvolvimento aceitam consultas livres, sempre com os limites de profundidade e custo.

### 11.4 Outras proteções

| Proteção | Configuração |
|---|---|
| Introspecção | Desligada em produção (o esquema não fica exposto a curiosos) |
| Sugestões de campo ("você quis dizer...?") | Desligadas em produção |
| Tamanho da consulta | Máximo de 1.000 *tokens* |
| *Aliases* repetidos | Máximo de 15 por consulta (impede pedir o mesmo campo caro 1.000 vezes com nomes diferentes) |
| *Batching* de várias operações num pedido | Desligado |
| Limite de taxa | 120 operações por minuto por usuário ou IP, no gateway |
| *Subscriptions* | Máximo de 5 por conexão |

---

## 12. Cache

### 12.1 Por que é mais difícil que no REST

No Hospeda, cada recurso tem uma URL e o cache HTTP (`Cache-Control`, `ETag`) funciona em navegadores, CDNs e *proxies*. No GraphQL, tudo é `POST /graphql` com corpos diferentes: o cache HTTP comum não sabe o que guardar.

### 12.2 As camadas de cache do Garagem

| Camada | O que guarda | Validade |
|---|---|---|
| **Cliente** (cache normalizado no app, por `__typename` + `id`) | Objetos já vistos | Até ser invalidado por uma *mutation* |
| **Persisted documents por GET** | Busca pública como `GET /graphql?documentId=...&variables=...` | `Cache-Control: public, max-age=60` na CDN |
| **Cache de respostas no gateway** | Resultado de consultas públicas (sem login) | 60 s, invalidado quando uma *mutation* altera um `Anuncio` com aquele `id` |
| **Redis no subgrafo Preços** | Valor FIPE por código e mês | 24 horas (RN06) |
| **DataLoader** | Objetos dentro de **uma** execução | Só aquela consulta |

Respostas com dados de usuário logado (`favoritado`, `telefone`) **nunca** entram no cache compartilhado.

---

## 13. Evolução do esquema sem versões

O GraphQL não usa `/v1` e `/v2`. Como cada cliente pede só os campos que usa, o servidor pode **acrescentar** campos sem afetar ninguém. Para remover, usa-se `@deprecated`:

```graphql
type Anuncio @key(fields: "id") {
  km: Int @deprecated(reason: "Use quilometragem. Remoção prevista para 2027-09-01.")
  quilometragem: Int!
}
```

| Mudança | Segura? |
|---|---|
| Acrescentar tipo, campo ou argumento opcional | Sim |
| Acrescentar valor de `enum` | Cuidado: clientes que tratam todos os valores precisam de um caso padrão |
| Tornar um campo anulável em não nulo | Sim para clientes |
| Tornar um campo não nulo em anulável | **Não**: clientes podem quebrar com o `null` |
| Remover campo | Só depois de `@deprecated` e de as métricas mostrarem **zero uso** por 30 dias |
| Acrescentar argumento obrigatório | **Não** |

Como as consultas são registradas (*persisted documents*), o gateway sabe **exatamente** quais operações usam cada campo. A ferramenta de verificação de esquema compara o esquema novo com o publicado e falha o build se uma mudança quebrar alguma operação registrada.

---

## 14. Atributos de qualidade

### 14.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Desempenho: busca no celular**

| Parte | Valor |
|---|---|
| Fonte | Comprador no app, rede 4G |
| Estímulo | Busca com filtros, 20 resultados |
| Artefato | Gateway e subgrafos |
| Ambiente | Pico de sábado de manhã, 300 buscas por segundo |
| Resposta | Uma chamada, só os campos da lista |
| Medida | p95 abaixo de 300 ms. No máximo 4 operações de dados por busca |

**Modificabilidade: tela nova sem mudar o backend**

| Parte | Valor |
|---|---|
| Fonte | Time do app |
| Estímulo | Novo cartão de anúncio mostrando "favoritado por N pessoas" |
| Artefato | Esquema |
| Ambiente | Desenvolvimento |
| Resposta | O app pede `totalFavoritos`, que já existe |
| Medida | Zero alteração e zero deploy no backend |

**Disponibilidade: subgrafo fora**

| Parte | Valor |
|---|---|
| Fonte | Falha |
| Estímulo | Subgrafo Preços fora do ar |
| Artefato | Gateway |
| Ambiente | Operação normal |
| Resposta | Busca e página do anúncio respondem sem o selo e sem a simulação |
| Medida | Nenhuma busca falha por causa do Preços |

**Segurança: consulta abusiva**

| Parte | Valor |
|---|---|
| Fonte | Robô |
| Estímulo | Consulta com profundidade 12 ou custo 5.100 |
| Artefato | Gateway |
| Ambiente | Produção |
| Resposta | Recusada antes de chegar aos subgrafos |
| Medida | Zero consultas SQL executadas |

### 14.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Latência da subscription | Queda de preço no app em até 3 s depois da *mutation* |
| Observabilidade | Rastreamento distribuído do gateway até cada subgrafo, métricas por operação |
| Interoperabilidade | Qualquer cliente GraphQL comum (o app usa um cliente com cache normalizado) |

---

## 15. ADR-U3-03: GraphQL federado para as telas do marketplace

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-18 |
| **Contexto** | Várias telas (app, site, comparador, painel do lojista) montam combinações diferentes de dados de quatro domínios. As telas mudam toda semana. Os domínios têm times diferentes. Só ferramentas gratuitas e de código aberto. |
| **Decisão** | GraphQL como API das telas, com **federação**: quatro subgrafos em Spring for GraphQL com Federation JVM (MIT) e **Hive Gateway** (MIT) como gateway, composição com GraphQL Mesh Compose (MIT). DataLoader obrigatório, paginação Relay, limites de profundidade e custo, *persisted documents* e introspecção desligada em produção. *Subscriptions* por WebSocket (`graphql-transport-ws`) com SSE como alternativa. |
| **Alternativas consideradas** | **REST com um BFF por tela:** simples de cachear, mas cada mudança de tela exige mudança e deploy no backend, e os BFFs duplicam lógica de junção. **gRPC (como o Rota Viva):** ótimo entre serviços, mas o navegador precisa de tradução e o servidor fixa as mensagens. **Um servidor GraphQL monolítico:** mais simples, mas todos os times no mesmo código e deploy. **Apollo Router e GraphOS:** referência de mercado em federação, mas o Router usa a Elastic License v2, que **não é código aberto**, e recursos como o registro de esquemas ficam em planos pagos. Descartado pela regra de licença da série. **WunderGraph Cosmo Router (Apache 2.0):** alternativa válida e gratuita. Ficou o Hive Gateway por já trazer, no mesmo pacote, *persisted documents*, *demand control* e cache de respostas. |
| **Consequências** | (+) Telas evoluem sem mudar o backend. Uma chamada por tela. Times independentes por subgrafo. Esquema tipado e autodocumentado. (−) Cache HTTP mais difícil. Risco de N+1 e de consultas caras, que exige disciplina (DataLoader, limites). Erros vêm com HTTP 200, o que confunde monitoramento ingênuo. Mais uma peça na borda (gateway). |

---

## 16. Estrutura de repositório e pacotes

```
garagem/
├── docker-compose.yml
├── pom.xml                                   (projeto pai Maven)
├── subgrafo-anuncios/
│   └── br/pucminas/garagem/anuncios
│       ├── graphql/       AnuncioController (@QueryMapping, @MutationMapping, @BatchMapping)
│       │                  AnuncioEntityResolver (resolução de _entities)
│       ├── dominio/       Anuncio, Foto, RegrasPublicacao
│       ├── persistencia/  AnuncioRepository, FotoRepository (consultas em lote)
│       └── outbox/        PublicadorOutbox (Redis Stream)
├── subgrafo-vendedores/
│   └── br/pucminas/garagem/vendedores
│       ├── graphql/       VendedorController, autorização do campo telefone
│       ├── dominio/
│       └── persistencia/
├── subgrafo-precos/
│   └── br/pucminas/garagem/precos
│       ├── graphql/       PrecoController (@BatchMapping em precoReferencia)
│       ├── fipe/          ClienteFipe, CacheFipe (Redis MGET/SETEX)
│       └── financiamento/ CalculadoraFinanciamento, ClienteBancoParceiro
├── subgrafo-interacoes/
│   └── br/pucminas/garagem/interacoes
│       ├── graphql/       FavoritoController, PropostaController, SubscriptionController (Flux)
│       ├── eventos/       ConsumidorPrecos (Redis Stream, consumer group)
│       ├── dominio/       Proposta, Favorito, Pergunta, ModeracaoTexto
│       └── persistencia/
├── gateway/
│   ├── gateway.config.ts                     (Hive Gateway: segurança, JWT, cache)
│   ├── mesh.config.ts                        (composição do supergrafo)
│   └── documentos-permitidos.json            (persisted documents)
└── docker/
    ├── Dockerfile
    ├── db/init/01_schemas.sh
    ├── keycloak/garagem-realm.json
    └── wiremock/{fipe,banco}/mappings/*.json
```

**Regras de dependência:**

- Dentro de cada subgrafo: `graphql → dominio ← persistencia`. O domínio não conhece GraphQL nem banco.
- Nenhum subgrafo importa código de outro. A ligação entre eles é **só o esquema** (federação) e os eventos.

---

## 17. Ciclos de vida

### 17.1 Anúncio

```mermaid
stateDiagram-v2
    [*] --> RASCUNHO: publicarAnuncio sem fotos suficientes
    [*] --> ATIVO: publicarAnuncio válido
    RASCUNHO --> ATIVO: 3 fotos ou mais
    ATIVO --> PAUSADO: vendedor pausa
    PAUSADO --> ATIVO: vendedor reativa
    ATIVO --> VENDIDO: vendedor marca como vendido
    ATIVO --> SUSPENSO: moderador suspende
    SUSPENSO --> ATIVO: moderador libera
    VENDIDO --> [*]
```

### 17.2 Proposta

```mermaid
stateDiagram-v2
    [*] --> ABERTA: enviarProposta (≥ 70% do preço)
    ABERTA --> ACEITA: vendedor aceita
    ABERTA --> RECUSADA: vendedor recusa
    ABERTA --> CONTRAPROPOSTA: vendedor sugere outro valor
    CONTRAPROPOSTA --> ACEITA: comprador aceita
    CONTRAPROPOSTA --> RECUSADA: comprador recusa
    ABERTA --> EXPIRADA: 48 h sem resposta
    CONTRAPROPOSTA --> EXPIRADA: 48 h sem resposta
    ABERTA --> CANCELADA: anúncio vendido ou pausado
    ACEITA --> [*]
    RECUSADA --> [*]
    EXPIRADA --> [*]
    CANCELADA --> [*]
```

---

## 18. Exemplo completo: um hatch em Belo Horizonte

> Os valores de tabela, taxa e preços deste exemplo são **fictícios**, escolhidos para a conta.

### 18.1 O cenário

No **sábado, 06/03/2027**, às 09:40, **Larissa** abre o app do Garagem em Belo Horizonte. Ela procura um hatch automático até **R$ 70.000**, ano 2021 ou mais novo.

### 18.2 A busca no celular

O app envia o *persisted document* `BuscaCelular` (seção 9.1), só com o hash e as variáveis:

```json
{
  "documentId": "sha256:9f2c...e41a",
  "variables": {
    "filtro": { "cidade": "Belo Horizonte", "precoMaximo": "70000.00", "anoMinimo": 2021, "cambio": "AUTOMATICO" }
  }
}
```

**O que acontece:**

| Passo | Detalhe |
|---|---|
| Gateway | Reconhece o hash, profundidade 5, custo 60. Monta o plano |
| Anúncios | 20 anúncios + capas: **2 consultas SQL** |
| Vendedores | `_entities` com 20 representações, 9 vendedores diferentes: **1 consulta SQL** |
| Preços | `_entities` com 20 representações, 14 códigos FIPE diferentes: **1 `MGET`**, 11 no cache, **3 chamadas à FIPE** (que entram no cache por 24 h) |
| Total | 3 chamadas do gateway, 3 consultas SQL, 1 `MGET`. Sem DataLoader seriam **61** operações |

Um dos resultados:

```json
{
  "node": {
    "id": "an_7Hq2",
    "titulo": "Hyundai HB20 1.0 Platinum Turbo Automático",
    "preco": "68900.00",
    "ano": 2022,
    "quilometragem": 38000,
    "cidade": "Belo Horizonte",
    "fotoCapa": { "url": "https://img.garagem.exemplo/an_7Hq2/1.jpg" },
    "vendedor": { "nome": "Auto Center Pampulha" },
    "precoReferencia": { "abaixoDaFipe": true }
  }
}
```

O selo aparece porque a referência fictícia do modelo é **R$ 71.200** e o anúncio está **3,23%** abaixo: (71.200 − 68.900) ÷ 71.200 = 3,23%, acima dos 3% da RN05.

### 18.3 A página completa

Larissa toca no anúncio. O app envia outra consulta registrada:

```graphql
query PaginaAnuncio($id: ID!) {
  anuncio(id: $id) {
    titulo preco ano quilometragem cambio cidade finalPlaca opcionais
    fotos(first: 12) { url }
    vendedor {
      nome tipo
      reputacao { nota totalAvaliacoes }
      telefone
    }
    precoReferencia { valor mesReferencia diferencaPercentual abaixoDaFipe }
    simularFinanciamento(entrada: "20000.00", parcelas: 48) {
      valorParcela taxaMensal totalPago
    }
    perguntas(first: 5) { edges { node { texto resposta } } }
    favoritado
  }
}
```

**Custo estimado:** anúncio 1 + 12 fotos + vendedor 1 + reputação 1 + preço de referência 1 + simulação 5 + 5 perguntas = **26**.

**A simulação** (taxa fictícia de 1,79% ao mês, pela tabela Price):

| Item | Valor |
|---|---|
| Preço | R$ 68.900,00 |
| Entrada | R$ 20.000,00 (29%, acima do mínimo de 20% da RN07) |
| Valor financiado | R$ 48.900,00 |
| 48 parcelas de | **R$ 1.526,88** |
| Total pago nas parcelas | R$ 73.290,03 |
| Juros | R$ 24.390,03 |

A parcela segue a fórmula da tabela Price: parcela = valor × taxa ÷ (1 − (1 + taxa)^−n).

**O telefone:** Larissa está logada, então o campo `telefone` vem preenchido, e o Vendedores registra um "contato revelado" (RN08). Para um visitante sem login, o campo volta `null` com um erro `UNAUTHENTICATED` no caminho `anuncio.vendedor.telefone`, e o resto da página aparece normalmente.

### 18.4 Favoritar e receber a queda de preço

| Hora | Ação | Operação |
|---|---|---|
| 09:46 | Larissa favorita o HB20 | `mutation favoritar(anuncioId: "an_7Hq2")`. O Interações guarda `preco_quando_favoritou = 68900` |
| 09:46 | O app já mantém a assinatura `precoAlterado` aberta por WebSocket | `subscription` |
| 10:15 | O lojista baixa o preço para **R$ 66.900** | `mutation alterarPreco` |
| 10:15:01 | O Anúncios grava o anúncio, o histórico e o outbox na mesma transação | |
| 10:15:02 | O publicador do outbox faz `XADD garagem:precos`. O Interações lê, acha 37 favoritos, atualiza `ANUNCIO_REF` | |
| 10:15:02 | O app da Larissa recebe o evento | |

```json
{
  "data": {
    "precoAlterado": {
      "anuncio": { "id": "an_7Hq2", "titulo": "Hyundai HB20 1.0 Platinum Turbo Automático" },
      "precoAnterior": "68900.00",
      "precoNovo": "66900.00",
      "alteradoEm": "2027-03-06T13:15:01Z"
    }
  }
}
```

Agora o anúncio está **6,04%** abaixo da referência, e a parcela da mesma simulação (entrada de R$ 20.000, 48 meses) cai para **R$ 1.464,43**, com R$ 46.900 financiados.

### 18.5 A proposta

| Hora | Ação | Resultado |
|---|---|---|
| 10:22 | Larissa propõe **R$ 45.000** | `payload.erros: [{ codigo: PROPOSTA_ABAIXO_DO_MINIMO, campo: ["input", "valor"] }]`. O mínimo é 70% de 66.900 = **R$ 46.830** (RN09) |
| 10:23 | Larissa propõe **R$ 64.000** | Proposta `ABERTA`, expira em 08/03/2027 às 10:23 |
| 10:23 | O painel do lojista, com a assinatura `propostaRecebida` aberta, recebe a proposta na hora | |
| 10:41 | O lojista faz **contraproposta de R$ 65.500** | Estado `CONTRAPROPOSTA` |
| 10:58 | Larissa aceita | Estado `ACEITA`. A negociação segue fora da plataforma (visita e vistoria) |

### 18.6 As consultas maliciosas

Na mesma manhã, um robô tenta raspar o catálogo com consultas livres:

**Consulta muito profunda:**

```graphql
{ anuncios(first: 50) { edges { node { vendedor { anuncios(first: 50) { edges { node {
    vendedor { anuncios(first: 50) { edges { node { titulo } } } } } } } } } } } }
```

Profundidade **12**, acima do limite de 8. O custo seria 50 × (1 + 1 × (1 + 50 × (1 + 1 × (1 + 50)))) = **130.100**. Mas a consulta nem chega a esse cálculo: como é texto livre num cliente público, já é recusada pelos *persisted documents*. Mesmo no painel, que aceita texto livre, seria recusada pela profundidade.

**Consulta rasa e larga, no painel:**

```graphql
{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }
```

Profundidade 5, mas custo **5.100**, acima de 1.000: recusada.

Nos dois casos, **nenhuma consulta SQL** é executada.

---

## 19. Tratamento de erros

### 19.1 Dois tipos de erro

| Tipo | Onde aparece | Exemplo |
|---|---|---|
| **Erro de regra de negócio** (o usuário pode corrigir) | `payload.erros`, tipado com `CodigoErro` | Proposta abaixo do mínimo |
| **Erro técnico ou de acesso** | Lista `errors` do GraphQL, com `path` e `extensions.code` | Subgrafo fora, campo sem permissão, consulta inválida |

Erro de negócio como **dado** do esquema deixa o cliente tratar cada caso com tipos gerados. A lista `errors` fica para o que o usuário não resolve sozinho.

### 19.2 A lista `errors`

```json
{
  "data": { "anuncio": { "titulo": "Hyundai HB20 ...", "precoReferencia": null } },
  "errors": [{
    "message": "Serviço de preços indisponível",
    "path": ["anuncio", "precoReferencia"],
    "extensions": { "code": "SUBGRAFO_INDISPONIVEL", "subgrafo": "precos" }
  }]
}
```

### 19.3 Códigos usados

| `extensions.code` | Quando | Status HTTP |
|---|---|---|
| `GRAPHQL_PARSE_FAILED` | Consulta com erro de sintaxe | 400 |
| `GRAPHQL_VALIDATION_FAILED` | Campo inexistente, tipo errado | 400 |
| `PERSISTED_DOCUMENT_NOT_FOUND` | Hash desconhecido | 400 |
| `MAX_DEPTH_EXCEEDED`, `COST_ESTIMATED_TOO_EXPENSIVE` | Limites da seção 11 | 400 |
| `UNAUTHENTICATED` | Campo `@authenticated` sem login | 200 (campo nulo) ou 401 (operação toda) |
| `FORBIDDEN` | Ver propostas de anúncio de outro vendedor | 200, campo nulo |
| `SUBGRAFO_INDISPONIVEL` | Subgrafo fora | 200, campo nulo |
| `RATE_LIMITED` | Acima de 120 operações por minuto | 429 |
| `INTERNAL_SERVER_ERROR` | Erro inesperado (sem detalhes internos na mensagem) | 200 ou 500 |

O gateway segue a especificação *GraphQL over HTTP* com `application/graphql-response+json`: erros que impedem a execução voltam com 4xx, e erros parciais voltam com 200 e `data` preenchido. O monitoramento conta **erros por operação e por código**, e não só status HTTP, porque um 200 pode carregar erros.

---

## 20. Segurança e LGPD

Esta seção liga com o OWASP Top Ten, visto no Módulo 01, e com o OWASP API Security Top 10.

| Risco | Como aparece no Garagem | Tratamento |
|---|---|---|
| **API1 BOLA** | Ver propostas do anúncio de outro vendedor | O resolver de `propostas` confere se o usuário do *token* é o dono do anúncio |
| **API3 BOPLA** (propriedade exposta) | Telefone do vendedor e placa | `telefone` só com `@authenticated` e registrado como contato. A placa não existe no grafo, só `finalPlaca` (RN04) |
| **API4 Consumo irrestrito** | Consultas profundas, largas, *aliases* repetidos | Profundidade, custo, *tokens*, *aliases*, limite de taxa, *persisted documents* (seção 11) |
| **API2 Autenticação** | *Token* falso | Gateway valida o JWT pelo JWKS do Keycloak e repassa aos subgrafos só os dados verificados (`sub`, papéis) num cabeçalho interno. Os subgrafos não ficam expostos |
| **API5 Autorização por função** | Comprador chamando `suspenderAnuncio` | `@requiresScopes(scopes: [["moderador"]])` no esquema, conferido no gateway e de novo no subgrafo |
| **API8 Má configuração** | Introspecção e sugestões revelando o esquema | Desligadas em produção |
| **API9 Inventário** | Subgrafos acessíveis diretamente | Subgrafos só na rede interna. Só o gateway publica porta |
| **Injeção** | Filtros de busca | Variáveis tipadas e consultas parametrizadas. Nunca concatenar texto em SQL |
| **Dados pessoais (LGPD)** | Telefone, perguntas, propostas | Telefone cifrado no banco. Perguntas sem dados de contato (RN11). Propostas visíveis só para as duas partes. Retenção de 2 anos depois do anúncio encerrado |

---

## 21. Estratégia de testes

### 21.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Regras (RN01–RN11), `CalculadoraFinanciamento` | JUnit puro |
| Subgrafo | Cada subgrafo isolado | `@GraphQlTest` e `GraphQlTester` do Spring for GraphQL |
| Contagem de consultas | N+1 | Teste de integração que conta as consultas SQL de cada operação registrada |
| Persistência | Repositórios em lote | Testcontainers com PostgreSQL |
| Composição | Supergrafo | Composição no CI: falha com conflito entre subgrafos |
| Compatibilidade | Mudanças de esquema | Verificação contra o esquema publicado e as operações registradas |
| Integração | Gateway + subgrafos | Compose com WireMock |
| Arquitetura | Regras de dependência | ArchUnit |

### 21.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | `BuscaCelular` com 20 resultados | 3 consultas SQL no total (2 no Anúncios, 1 no Vendedores) |
| T02 | Mesma busca com 20 anúncios de 9 vendedores | Vendedores recebe 1 consulta com 9 chaves |
| T03 | Preço 68.900 com referência 71.200 | `abaixoDaFipe: true`, diferença 3,23% |
| T04 | Preço 69.300 com referência 71.200 (2,67%) | `abaixoDaFipe: false` |
| T05 | Simulação 48.900 a 1,79% em 48 meses | parcela 1.526,88 |
| T06 | Entrada de 10% | erro de validação (RN07) |
| T07 | Proposta de 45.000 para preço 66.900 | `PROPOSTA_ABAIXO_DO_MINIMO` |
| T08 | Proposta de 46.830 para preço 66.900 | aceita (exatamente 70%) |
| T09 | Segunda proposta aberta do mesmo comprador | `PROPOSTA_JA_ABERTA` |
| T10 | Particular publicando o 3º anúncio | `LIMITE_DE_ANUNCIOS` |
| T11 | `telefone` sem login | campo `null`, erro `UNAUTHENTICATED`, resto da resposta presente |
| T12 | `propostas` de anúncio de outro vendedor | campo `null`, erro `FORBIDDEN` |
| T13 | Subgrafo Preços parado | busca responde, `precoReferencia: null` com erro no caminho |
| T14 | Consulta com profundidade 12 | `MAX_DEPTH_EXCEEDED`, zero SQL |
| T15 | Consulta com custo 5.100 | `COST_ESTIMATED_TOO_EXPENSIVE`, zero SQL |
| T16 | Texto livre de cliente público | `PERSISTED_DOCUMENT_NOT_FOUND` |
| T17 | Introspecção em produção | recusada |
| T18 | Queda de preço com assinatura aberta | evento em até 3 s |
| T19 | Aumento de preço | nenhum evento (RN10) |
| T20 | Interações reiniciado durante a queda de preço | evento entregue depois (consumer group retoma do último lido) |
| T21 | Remover campo ainda usado por operação registrada | verificação de esquema falha |
| T22 | Dois subgrafos definindo o mesmo campo sem `@shareable` | composição falha |
| T23 | Busca pública repetida em 60 s | segunda resposta do cache do gateway, zero chamadas aos subgrafos |
| T24 | Busca com usuário logado | não usa o cache compartilhado |

---

## 22. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

### 22.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `postgres` | `postgres:16-alpine` | não | Um schema por subgrafo |
| `redis` | `redis:7.4-alpine` | não | Cache FIPE e Stream de eventos |
| `keycloak` | `quay.io/keycloak/keycloak:26.0` | **8180** | Login (realm `garagem` importado) |
| `fipe`, `banco` | `wiremock/wiremock:3.9.1` | não | Serviços externos simulados |
| `anuncios`, `vendedores`, `precos`, `interacoes` | build local | não | Subgrafos na porta 8080 |
| `composicao` | `node:22-alpine` | — | Compõe o supergrafo e termina |
| `gateway` | `ghcr.io/graphql-hive/gateway:1` | **4000** | Grafo federado |

### 22.2 `docker-compose.yml`

```yaml
name: garagem

x-subgrafo: &subgrafo
  restart: unless-stopped
  networks: [interna]
  depends_on:
    postgres: { condition: service_healthy }
    redis: { condition: service_healthy }
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
    interval: 10s
    timeout: 3s
    retries: 12
    start_period: 40s

x-banco: &banco
  SPRING_PROFILES_ACTIVE: docker
  DB_URL: jdbc:postgresql://postgres:5432/garagem
  REDIS_HOST: redis

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: garagem
      POSTGRES_USER: ${DB_ADMIN_USER}
      POSTGRES_PASSWORD: ${DB_ADMIN_PASSWORD}
      ANUNCIOS_DB_PASSWORD: ${ANUNCIOS_DB_PASSWORD}
      VENDEDORES_DB_PASSWORD: ${VENDEDORES_DB_PASSWORD}
      INTERACOES_DB_PASSWORD: ${INTERACOES_DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_ADMIN_USER} -d garagem"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--appendonly", "yes", "--requirepass", "${REDIS_PASSWORD}"]
    volumes:
      - redis-dados:/data
    healthcheck:
      test: ["CMD-SHELL", "redis-cli -a \"$$REDIS_PASSWORD\" --no-auth-warning ping | grep PONG"]
      interval: 5s
      timeout: 3s
      retries: 20
    environment:
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    networks: [interna]

  keycloak:
    image: quay.io/keycloak/keycloak:26.0
    command: ["start-dev", "--import-realm", "--http-port=8180", "--health-enabled=true"]
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: ${KEYCLOAK_ADMIN}
      KC_BOOTSTRAP_ADMIN_PASSWORD: ${KEYCLOAK_ADMIN_PASSWORD}
      KC_HOSTNAME: http://localhost:8180
      KC_HOSTNAME_BACKCHANNEL_DYNAMIC: "true"
    volumes:
      - ./docker/keycloak:/opt/keycloak/data/import:ro
    ports:
      - "8180:8180"
    healthcheck:
      test: ["CMD-SHELL", "exec 3<>/dev/tcp/localhost/9000 && printf 'GET /health/ready HTTP/1.1\\r\\nHost: localhost\\r\\nConnection: close\\r\\n\\r\\n' >&3 && grep -q UP <&3"]
      interval: 10s
      timeout: 5s
      retries: 30
    networks: [interna]

  fipe:
    image: wiremock/wiremock:3.9.1
    command: ["--global-response-templating"]
    volumes:
      - ./docker/wiremock/fipe:/home/wiremock:ro
    healthcheck:
      test: ["CMD", "curl", "-fs", "http://localhost:8080/__admin/health"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  banco:
    image: wiremock/wiremock:3.9.1
    volumes:
      - ./docker/wiremock/banco:/home/wiremock:ro
    healthcheck:
      test: ["CMD", "curl", "-fs", "http://localhost:8080/__admin/health"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  anuncios:
    <<: *subgrafo
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: subgrafo-anuncios } }
    environment:
      <<: *banco
      DB_USER: anuncios
      DB_PASSWORD: ${ANUNCIOS_DB_PASSWORD}
      REDIS_PASSWORD: ${REDIS_PASSWORD}

  vendedores:
    <<: *subgrafo
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: subgrafo-vendedores } }
    environment:
      <<: *banco
      DB_USER: vendedores
      DB_PASSWORD: ${VENDEDORES_DB_PASSWORD}
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      CHAVE_CIFRA_TELEFONE: ${CHAVE_CIFRA_TELEFONE}

  precos:
    <<: *subgrafo
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: subgrafo-precos } }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      FIPE_URL: http://fipe:8080
      BANCO_URL: http://banco:8080
    depends_on:
      redis: { condition: service_healthy }
      fipe: { condition: service_healthy }
      banco: { condition: service_healthy }

  interacoes:
    <<: *subgrafo
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: subgrafo-interacoes } }
    environment:
      <<: *banco
      DB_USER: interacoes
      DB_PASSWORD: ${INTERACOES_DB_PASSWORD}
      REDIS_PASSWORD: ${REDIS_PASSWORD}

  composicao:
    image: node:22-alpine
    working_dir: /gateway
    command: ["sh", "-c", "npm install --no-save @graphql-mesh/compose-cli@1 && npx mesh-compose -o /supergrafo/supergraph.graphql"]
    volumes:
      - ./gateway/mesh.config.ts:/gateway/mesh.config.ts:ro
      - supergrafo:/supergrafo
    depends_on:
      anuncios: { condition: service_healthy }
      vendedores: { condition: service_healthy }
      precos: { condition: service_healthy }
      interacoes: { condition: service_healthy }
    restart: "no"
    networks: [interna]

  gateway:
    image: ghcr.io/graphql-hive/gateway:1
    command: ["supergraph", "/supergrafo/supergraph.graphql"]
    environment:
      JWKS_URI: http://keycloak:8180/realms/garagem/protocol/openid-connect/certs
      JWT_ISSUER: http://localhost:8180/realms/garagem
      MODO: ${GATEWAY_MODO}
    volumes:
      - ./gateway/gateway.config.ts:/gateway/gateway.config.ts:ro
      - ./gateway/documentos-permitidos.json:/gateway/documentos-permitidos.json:ro
      - supergrafo:/supergrafo:ro
    working_dir: /gateway
    depends_on:
      composicao: { condition: service_completed_successfully }
      keycloak: { condition: service_healthy }
    ports:
      - "4000:4000"
    networks: [interna]

volumes:
  pg-dados:
  redis-dados:
  supergrafo:

networks:
  interna:
```

**Observação:** o emissor (`JWT_ISSUER`) usa `localhost:8180`, que é o endereço que aparece nos *tokens* emitidos para quem faz login pelo navegador. As chaves (`JWKS_URI`) são buscadas pelo nome interno `keycloak`. É a mesma solução da Trilha.

### 22.3 `docker/Dockerfile`

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S garagem && adduser -S garagem -G garagem
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER garagem
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 22.4 `gateway/mesh.config.ts` (composição)

```ts
import { defineConfig, loadGraphQLHTTPSubgraph } from '@graphql-mesh/compose-cli';

export const composeConfig = defineConfig({
  subgraphs: [
    { sourceHandler: loadGraphQLHTTPSubgraph('anuncios',   { endpoint: 'http://anuncios:8080/graphql' }) },
    { sourceHandler: loadGraphQLHTTPSubgraph('vendedores', { endpoint: 'http://vendedores:8080/graphql' }) },
    { sourceHandler: loadGraphQLHTTPSubgraph('precos',     { endpoint: 'http://precos:8080/graphql' }) },
    { sourceHandler: loadGraphQLHTTPSubgraph('interacoes', { endpoint: 'http://interacoes:8080/graphql' }) },
  ],
});
```

Os subgrafos expõem o SDL de federação (`_service { sdl }`) só na rede interna. A composição falha, e o gateway não sobe, se houver conflito entre subgrafos.

### 22.5 `gateway/gateway.config.ts` (trecho)

```ts
import { defineConfig, createInlineSigningKeyProvider, createRemoteJwksSigningKeyProvider } from '@graphql-hive/gateway';
import documentos from './documentos-permitidos.json' with { type: 'json' };

const producao = process.env.MODO === 'producao';

export const gatewayConfig = defineConfig({
  port: 4000,

  // Autenticação: valida o JWT do Keycloak e repassa os dados verificados aos subgrafos
  jwt: {
    signingKeyProviders: [createRemoteJwksSigningKeyProvider({ jwksUri: process.env.JWKS_URI! })],
    tokenVerification: { issuer: process.env.JWT_ISSUER, algorithms: ['RS256'] },
    reject: { missingToken: false, invalidToken: true },
    forward: { payload: true },
  },
  genericAuth: { mode: 'protect-granular' },          // @authenticated e @requiresScopes por campo

  // Proteções da seção 11
  maxDepth: 8,
  maxTokens: 1000,
  maxAliases: 15,
  blockFieldSuggestions: producao,
  disableIntrospection: producao,
  demandControl: { maxCost: 1000, includeExtensionMetadata: !producao },
  persistedDocuments: {
    getPersistedOperation: (id) => documentos[id] ?? null,
    allowArbitraryDocuments: (req) => !producao || req.headers.get('x-cliente') === 'painel-lojista',
  },
  rateLimiting: [{ type: 'Query', field: '*', max: 120, window: '1m', identifyFn: (ctx) => ctx.jwt?.payload?.sub ?? ctx.request.headers.get('x-forwarded-for') }],

  // Cache de respostas públicas (seção 12)
  responseCaching: {
    session: (req) => req.headers.get('authorization') ?? null,   // usuário logado: sem cache compartilhado
    ttl: 60_000,
    ttlPerType: { Vendedor: 300_000 },
  },

  // Subscriptions: clientes por WebSocket ou SSE, subgrafo Interações por WebSocket
  transportEntries: {
    interacoes: { options: { subscriptions: { kind: 'ws', location: '/graphql' } } },
  },
});
```

O ambiente local sobe com `GATEWAY_MODO=desenvolvimento`, com introspecção ligada e consultas livres, sempre com os limites de profundidade e custo. Para testar o comportamento de produção, basta trocar para `producao` no `.env`.

### 22.6 `docker/db/init/01_schemas.sh`

```sh
#!/bin/sh
# Arquivo .sh dentro de docker-entrypoint-initdb.d: lê as senhas do ambiente
set -e
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d garagem <<SQL
CREATE ROLE anuncios   LOGIN PASSWORD '${ANUNCIOS_DB_PASSWORD}';
CREATE ROLE vendedores LOGIN PASSWORD '${VENDEDORES_DB_PASSWORD}';
CREATE ROLE interacoes LOGIN PASSWORD '${INTERACOES_DB_PASSWORD}';
CREATE SCHEMA anuncios   AUTHORIZATION anuncios;
CREATE SCHEMA vendedores AUTHORIZATION vendedores;
CREATE SCHEMA interacoes AUTHORIZATION interacoes;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
SQL
```

O arquivo é `.sh` (e não `.sql`) para poder ler as senhas das variáveis de ambiente. As tabelas de cada schema são criadas pelo Flyway de cada subgrafo.

### 22.7 `.env.exemplo`

```dotenv
DB_ADMIN_USER=garagem
DB_ADMIN_PASSWORD=troque-esta-senha
ANUNCIOS_DB_PASSWORD=troque-esta-senha
VENDEDORES_DB_PASSWORD=troque-esta-senha
INTERACOES_DB_PASSWORD=troque-esta-senha
REDIS_PASSWORD=troque-esta-senha
KEYCLOAK_ADMIN=admin
KEYCLOAK_ADMIN_PASSWORD=troque-esta-senha
CHAVE_CIFRA_TELEFONE=gere-com-openssl-rand-base64-32
GATEWAY_MODO=desenvolvimento
```

### 22.8 Roteiro de teste depois de subir

```bash
# 1. subir
docker compose up -d --build

# 2. busca pública (sem login)
curl -s localhost:4000/graphql -H 'content-type: application/json' -d '{
  "query": "{ anuncios(filtro: {cidade: \"Belo Horizonte\", precoMaximo: \"70000.00\"}, first: 3) { edges { node { titulo preco precoReferencia { abaixoDaFipe } vendedor { nome } } } } }"
}'

# 3. ver o custo calculado (modo desenvolvimento devolve em extensions)
#    e contar as consultas SQL nos logs dos subgrafos
docker compose logs anuncios vendedores | grep "consultas SQL"

# 4. telefone sem login: campo null com UNAUTHENTICATED
curl -s localhost:4000/graphql -H 'content-type: application/json' \
  -d '{"query":"{ anuncio(id: \"an_7Hq2\") { titulo vendedor { telefone } } }"}'

# 5. login da compradora de teste (realm garagem) e consulta com token
TOKEN=$(curl -s -d grant_type=password -d client_id=garagem-app -d username=larissa -d password=larissa \
  localhost:8180/realms/garagem/protocol/openid-connect/token | jq -r .access_token)

# 6. subscription por SSE (Ctrl+C para encerrar), em outro terminal
curl -N localhost:4000/graphql -H "authorization: Bearer $TOKEN" -H 'accept: text/event-stream' \
  -H 'content-type: application/json' \
  -d '{"query":"subscription { precoAlterado { precoAnterior precoNovo anuncio { titulo } } }"}'

# 7. consulta larga: recusada por custo
curl -s localhost:4000/graphql -H 'content-type: application/json' \
  -d '{"query":"{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }"}'

# 8. parar o subgrafo Preços e ver a resposta parcial
docker compose stop precos
curl -s localhost:4000/graphql -H 'content-type: application/json' \
  -d '{"query":"{ anuncio(id: \"an_7Hq2\") { titulo precoReferencia { valor } } }"}'
docker compose start precos
```

A senha `larissa` do usuário de teste existe só no `garagem-realm.json` de desenvolvimento.

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Subgrafo Anúncios com busca, paginação e DataLoader de fotos | T01 verde |
| 2 | Subgrafo Vendedores e federação de `Anuncio.vendedor` | Composição sem erro, T02 verde |
| 3 | Subgrafo Preços com cache FIPE e simulação | T03–T06 verdes |
| 4 | Subgrafo Interações: favoritos, perguntas, propostas | T07–T10 verdes |
| 5 | Keycloak, JWT no gateway e autorização por campo | T11 e T12 verdes |
| 6 | Outbox, Redis Stream e *subscriptions* | T18–T20 verdes |
| 7 | Proteções: profundidade, custo, *persisted documents*, introspecção | T14–T17 verdes |
| 8 | Cache de respostas | T23 e T24 verdes |
| 9 | Falha parcial e verificação de esquema no CI | T13, T21 e T22 verdes |
| 10 | Roteiro completo | Exemplo da seção 18 reproduzido |

---

## 24. Ponte para o próximo protocolo

| | REST (Hospeda) | gRPC (Rota Viva) | **GraphQL (Garagem)** | WebSocket (próximo) |
|---|---|---|---|---|
| Melhor para | Parceiros externos | Serviços internos e dispositivos | **Telas que juntam dados de vários domínios** | Tempo real no navegador |
| Quem escolhe os campos | Servidor | Servidor | **Cliente** | — |
| Tempo real | Webhooks | *Streaming* | ***Subscriptions*** (por cima de WebSocket ou SSE) | Nativo |

As *subscriptions* do Garagem já usam **WebSocket** por baixo, mas escondido atrás do GraphQL. O backend 16 trata o WebSocket **diretamente**: conexões abertas com milhares de navegadores, mensagens nos dois sentidos, salas, presença, reconexão e escala horizontal de conexões com estado.

---

## 25. Glossário

| Termo | Significado |
|---|---|
| GraphQL | Linguagem de consulta e ambiente de execução para APIs, em que o cliente escolhe os campos |
| Esquema (SDL) | Descrição tipada dos dados e operações, na linguagem de definição do GraphQL |
| *Query*, *mutation*, *subscription* | Leitura, alteração e recebimento de eventos ao vivo |
| *Resolver* | Função que obtém o valor de um campo |
| N+1 | Uma consulta para a lista mais uma para cada item ao resolver um campo relacionado |
| DataLoader | Mecanismo que junta pedidos do mesmo tipo numa busca em lote e remove repetidos |
| *Connection* (Relay) | Padrão de paginação por cursor com `edges`, `node` e `pageInfo` |
| Federação | Divisão de um grafo em subgrafos, cada um dono de uma parte, juntados por um gateway |
| Subgrafo | Serviço GraphQL que contribui com uma parte do grafo federado |
| Supergrafo | Esquema composto a partir de todos os subgrafos |
| Entidade (`@key`) | Tipo que pode ser referenciado e estendido por outros subgrafos |
| *Persisted document* | Consulta registrada antes, enviada só pelo seu identificador |
| *Demand control* | Cálculo do custo estimado de uma consulta antes de executá-la |
| Introspecção | Recurso que permite consultar o próprio esquema |
| *Over-fetching* / *under-fetching* | Receber dados demais / precisar de várias chamadas para montar uma tela |
| Tabela FIPE | Tabela mensal de preços médios de veículos usada como referência no Brasil |
| Tabela Price | Sistema de financiamento com parcelas iguais |

---

## 26. Referências

**Bibliografia do Módulo 02 (Unidade 3)**

- PORCELLO, E.; BANKS, A. *Learning GraphQL: Declarative Data Fetching for Modern Web Apps*. O'Reilly.
- GOUGH, J.; BRYANT, D.; AUBURN, M. *Mastering API Architecture* (estilos de API e gateways).
- JIN, B.; SAHNI, S.; SHEVAT, A. *Designing Web APIs* (comparação de paradigmas).
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).

**Documentação**

- Especificação GraphQL: https://spec.graphql.org/
- GraphQL over HTTP: https://graphql.github.io/graphql-over-http/
- Relay, especificação de *connections*: https://relay.dev/graphql/connections.htm
- Spring for GraphQL (inclui `@BatchMapping` e federação): https://docs.spring.io/spring-graphql/reference/
- Federation JVM: https://github.com/apollographql/federation-jvm
- Hive Gateway: https://the-guild.dev/graphql/hive/docs/gateway
- GraphQL Mesh Compose: https://the-guild.dev/graphql/mesh
- Diretivas de federação v2: https://www.apollographql.com/docs/graphos/schema-design/federated-schemas/reference/directives
- Elastic License v2 (motivo do descarte do Apollo Router): https://www.elastic.co/licensing/elastic-license
- OWASP API Security Top 10: https://owasp.org/API-Security/
- OWASP GraphQL Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/GraphQL_Cheat_Sheet.html

---

## 27. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem PostgreSQL e Redis com Testcontainers). O Maven vem pelo *wrapper*. O Node 24 só é necessário para as ferramentas e os testes do gateway.

```bash
cp .env.exemplo .env                    # para uso real, troque as senhas e as chaves (openssl rand -base64 32)
docker compose up -d --build --wait     # tudo com um comando
./scripts/roteiro.sh                    # o roteiro da seção 22.8 e o exemplo da seção 18, só com curl
```

O grafo fica em <http://localhost:4000/graphql>. No modo de desenvolvimento, esse endereço aberto no navegador mostra o GraphiQL. Para ver o comportamento de produção, troque `GATEWAY_MODO` para `producao` no `.env` e rode `docker compose up -d` de novo. O login fica em <http://localhost:8180>, no realm `garagem`.

| Usuário (a senha é igual ao nome) | Papel | Cliente |
|---|---|---|
| `larissa`, `bruno` | Compradores | `garagem-app` |
| `renato` | Particular, com anúncios próprios | `garagem-app` |
| `pampulha`, `savassi` | Lojistas | `garagem-painel` |
| `helena` | Moderação | `garagem-app` |

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=garagem-app -d username=larissa -d password=larissa \
  localhost:8180/realms/garagem/protocol/openid-connect/token | sed -E 's/.*"access_token":"([^"]+)".*/\1/')
curl -s localhost:4000/graphql -H 'content-type: application/json' -H "authorization: Bearer $TOKEN" \
  -d '{"query":"{ anuncio(id: \"an_7Hq2\") { titulo vendedor { nome telefone } } }"}'
```

No WebSocket (`ws://localhost:4000/graphql`, protocolo `graphql-transport-ws`), o *token* vai no `connection_init`: `{"authorization": "Bearer ..."}`.

### Testes

```bash
./mvnw verify                           # 129 testes dos quatro subgrafos e das regras de dependência
cd gateway && npm ci
npm test                                # 25 testes: custo, profundidade, plugins, composição e compatibilidade
npm run test:integracao                 # 21 testes contra a pilha de teste, que precisa estar de pé (abaixo)
```

```bash
# na raiz do projeto: o gateway de desenvolvimento sem limite de taxa e outro em modo de produção, na porta 4001
docker compose -f docker-compose.yml -f docker-compose.testes.yml up -d --build --wait
```

Os testes de integração param e religam os contêineres `precos` e `interacoes` (T13 e T20) e desfazem as mudanças de preço que fazem.

### Mudar o esquema ou uma consulta

Na pasta `gateway`:

| Comando | Quando usar |
|---|---|
| `npm run compor` | Compõe o supergrafo a partir dos `.graphqls` do repositório, sem subir nada (T22) |
| `npm run verificar` | Compara com `esquema-publicado.graphql` e com as operações registradas (T21). Falha se algo quebrar |
| `npm run publicar` | Grava o novo esquema publicado, se ele for compatível |
| `npm run registrar` | Recalcula os hashes de `documentos-permitidos.json` a partir de `operacoes/` |

O CI (`.github/workflows/garagem-graphql.yml`) roda os mesmos passos. Depois de mudar um subgrafo no Compose, rode `docker compose up -d --build --wait` e `docker compose restart gateway`.

## 28. Decisões de implementação

Pontos em que a especificação era omissa, ou em que a versão real das ferramentas pediu outra forma:

| Ponto | Escolha | Por quê |
|---|---|---|
| Módulos | Além dos quatro subgrafos, `garagem-plataforma`: identidade, erros, paginação, cifra, contagem de SQL e federação | É uma biblioteca técnica, sem regra de negócio. Nenhum subgrafo depende de outro, e o ArchUnit confere |
| Proteções do gateway | *Plugins* próprios em `gateway/plugins`, no lugar de `maxDepth`, `maxAliases`, `demandControl`, `persistedDocuments` e `rateLimiting` da seção 22.5 | O custo embutido é medido por chamada a subgrafo e conta `Connection`, `Edge` e `PageInfo`, então não chega aos números da seção 11. Os próprios recusam antes de qualquer SQL, com os códigos da seção 19 |
| Custo da `BuscaCelular` | **80**, e não 60 | Os 60 da especificação contam anúncio, capa e vendedor. A consulta da seção 9.1 também pede `precoReferencia`, que é mais um objeto por anúncio. Sem ele, o cálculo dá 60. A página (26), a consulta larga (5.100) e a profunda (130.100) batem com o texto |
| Nulabilidade | Campos que vêm de outro subgrafo ou exigem login são anuláveis, assim como `fotoCapa` | Um campo `!` que falha anula o pai. A falha parcial (seção 10.4) e o telefone sem login (T11) só funcionam com o campo anulável |
| Campos recusados | O nulo e o caminho do erro são escritos pelo nosso tradutor de erros, e não pelo *plugin* de autorização | O *plugin* da versão 1.16 erra o lugar do nulo dentro de listas e transforma um anúncio inexistente em `[]`. Em listas, o caminho do erro não traz o índice, porque o campo é retirado antes da execução |
| HTTP 401 | Só quando a operação inteira foi recusada. Resposta parcial é 200 | O cliente precisa da página com o que pôde ser lido |
| Erros dos subgrafos | Só `code` e `subgrafo` chegam ao cliente. Falha de rede e prazo esgotado viram `SUBGRAFO_INDISPONIVEL` | O erro original traz o endereço interno e o corpo da chamada |
| Prazo | 3 s por chamada a subgrafo. *Subscriptions* não têm prazo | Uma assinatura fica aberta. Além disso, na 1.16 o prazo numa assinatura por WebSocket derruba o processo do gateway |
| Identidade | O gateway verifica o *token* e repassa só `x-garagem-usuario`, `x-garagem-papeis` e `x-garagem-vendedor`. Cabeçalhos do cliente nunca são repassados | Os subgrafos não precisam do *token*, e ninguém forja a identidade de fora. Os subgrafos não publicam porta |
| Vendedor do usuário | Atributo `vendedor_id` do Keycloak, editável só pelo administrador | Se o próprio usuário pudesse mudá-lo, editaria os anúncios de outra loja |
| Painel em produção | Texto livre exige o cabeçalho `x-cliente: painel-lojista` **e** um *token* emitido para `garagem-painel` | O cabeçalho sozinho pode ser escrito por qualquer um. Os limites continuam valendo |
| WebSocket | Só *subscriptions*, no máximo cinco por conexão. Em produção, só textos registrados | Consultas por WebSocket escapariam do cache e do limite de taxa do HTTP |
| Limite de taxa | Em memória, por usuário ou, sem login, pelo endereço da conexão. O `x-forwarded-for` só vale com `ATRAS_DE_PROXY=true` | Sem *proxy* na frente, o cabeçalho é livre para o cliente inventar. Com mais de uma réplica do gateway, o contador teria de ir para o Redis |
| `MODO` | Qualquer valor diferente de `desenvolvimento` liga a configuração fechada | Um erro de digitação não abre a introspecção |
| Cache | Só visitantes leem e gravam, por 60 s. Uma *mutation* de qualquer usuário remove do cache as respostas com os objetos alterados. Consulta registrada por GET sai com `Cache-Control: public, max-age=60`, e o resto com `no-store` | É a T24 sem deixar um visitante com o preço velho no próprio gateway. Uma CDN ainda pode servir o preço antigo por até 60 s |
| Composição | No Compose, pelo `_service { sdl }` de cada subgrafo, que devolve o texto do `.graphqls`. No CI, pelos arquivos. O arquivo do supergrafo é trocado de uma vez, com `mv` | O SDL montado pela biblioteca repete as definições da federação, e o compositor recusa. Um arquivo lido pela metade derrubava o gateway |
| Versão da federação | `v2.9`, e não `v2.5` | É a que define `@cost` e `@listSize`, usados pelo cálculo de custo |
| Proposta única | Vale para `ABERTA` e `CONTRAPROPOSTA`. A contraproposta renova as 48 horas. Se o anúncio deixa de estar `ATIVO`, as propostas são canceladas | Uma negociação em contraproposta ainda está em andamento |
| Publicação sem fotos | O anúncio é gravado como `RASCUNHO` e a resposta traz `FOTOS_INSUFICIENTES` | O vendedor não perde o que digitou |
| `totalPago` | Parcela sem arredondar × número de parcelas | É o que dá os R$ 73.290,03 da seção 18.3. Com a parcela arredondada daria R$ 73.290,24 |
| Avisos de queda de preço | Os que não foram entregues ficam guardados e saem quando o comprador reconecta | O *consumer group* cobre o Interações parado (T20), mas não o celular desligado |
| Identificadores | Prefixo e base62 (`an_7Hq2`) | Não revelam a quantidade de anúncios nem misturam tipos |
| Placa | Cifrada com chave própria (`CHAVE_CIFRA_PLACA`). O grafo só tem `finalPlaca` | A especificação só previa a chave do telefone |
| Rastreamento | O gateway continua ou cria o `traceparent` e o repassa. Cada operação gera uma linha JSON no log, com custo, duração e códigos de erro | Com o identificador, os testes contam o SQL de cada consulta nos logs dos subgrafos (T01, T14 e T23) |
