# Hospeda: API de reservas hoteleiras para parceiros (REST e plataforma de API)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 3 – Estilos arquiteturais de API e REST**
> Primeiro backend da Unidade 3. O domínio segue os gerenciadores de canais de hotelaria que já existem no mercado, como Omnibees e HBook: o hotel mantém estoque e tarifas num lugar só, e agências e sites de reserva consultam e reservam por uma API. O nome "Hospeda", a pousada, os parceiros e os valores deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Spring Boot, springdoc-openapi, PostgreSQL, Apache APISIX (gateway), Prometheus, WireMock (receptor de webhooks de teste), Mailpit e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#22-plano-de-implementação) estão concluídas, com 84 testes verdes e os casos T01 a T22 cobertos. O contrato revisado está em `openapi/hospeda-v1.yaml` e o build confere que o código o cumpre e que ele é compatível com a versão publicada; o estoque, a idempotência, o ETag e os webhooks são testados contra PostgreSQL de verdade (Testcontainers) e WireMock; e o roteiro da seção 21.6, junto com o exemplo da seção 17, foi repetido pelo gateway no Compose com `scripts/roteiro.sh`. Para rodar, veja [Como rodar](#26-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#27-decisões-de-implementação).

---

## English

**Hospeda** is a hotel booking API for travel agencies and booking sites. The hotel keeps rooms, prices and rules in one place, and each partner checks availability and makes reservations through the API. It is built as an API product, with versioning, usage plans, webhooks and interactive documentation.

**Tech stack:** Java 21, Spring Boot, OpenAPI 3.1, PostgreSQL, Apache APISIX, Prometheus, WireMock, Mailpit, ArchUnit, Testcontainers, k6, Docker Compose.

### Highlights

- **No overbooking:** in a test with 1,000 simultaneous requests for the last suite, exactly one reservation was created.
- **Safe retries:** creating and canceling a reservation are idempotent through the `Idempotency-Key` header.
- **Contract first:** the build checks the code against the reviewed OpenAPI contract and blocks changes that would break partners.
- **Signed webhooks** (HMAC) with an outbox, retries, a circuit breaker and SSRF protection.
- **Efficient and safe updates:** ETag caching, and `If-Match` to avoid overwriting someone else's change.
- **API gateway** with a key for each partner and rate limits for each plan.
- **Guest data encrypted** with AES-GCM and deleted two years after check-out.
- **84 automated tests.**

The hotel, partners and prices are fictional.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify          # all tests
cp .env.exemplo .env   # then change the password and generate the key: openssl rand -base64 32
docker compose up --build
./scripts/roteiro.sh   # end-to-end walkthrough through the gateway
```

| Interface | Address |
|---|---|
| API (requires the `apikey` header) | `http://localhost:9080/v1/...` |
| Swagger UI | `http://localhost:9080/docs` |
| Prometheus | `http://localhost:9090` |
| Test mailbox | `http://localhost:8025` |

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
6. [APIs como estilo arquitetural](#6-apis-como-estilo-arquitetural)
7. [A agenda do arquiteto para a API Hospeda](#7-a-agenda-do-arquiteto-para-a-api-hospeda)
8. [Plataforma e arquitetura de referência](#8-plataforma-e-arquitetura-de-referência)
9. [REST](#9-rest)
10. [Visão arquitetural da solução](#10-visão-arquitetural-da-solução)
11. [Contrato da API](#11-contrato-da-api)
12. [Táticas de API](#12-táticas-de-api)
13. [Atributos de qualidade](#13-atributos-de-qualidade)
14. [ADR-U3-01: REST com gateway Apache APISIX](#14-adr-u3-01-rest-com-gateway-apache-apisix)
15. [Estrutura de pacotes](#15-estrutura-de-pacotes)
16. [Ciclos de vida](#16-ciclos-de-vida)
17. [Exemplo completo: Corpus Christi em Tiradentes](#17-exemplo-completo-corpus-christi-em-tiradentes)
18. [Tratamento de erros](#18-tratamento-de-erros)
19. [Segurança](#19-segurança)
20. [Estratégia de testes](#20-estratégia-de-testes)
21. [Como rodar com Docker](#21-como-rodar-com-docker)
22. [Plano de implementação](#22-plano-de-implementação)
23. [Ponte para os próximos protocolos](#23-ponte-para-os-próximos-protocolos)
24. [Glossário](#24-glossário)
25. [Referências](#25-referências)
26. [Como rodar](#26-como-rodar)
27. [Decisões de implementação](#27-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma pousada vende os mesmos quartos por vários canais ao mesmo tempo: agências de viagem, sites de reserva, o próprio site e o telefone. Sem um lugar único de estoque, acontece o *overbooking*: o último quarto é vendido duas vezes, e o hóspede chega sem ter onde dormir. Cada canal também precisa ver os mesmos preços e as mesmas regras (mínimo de noites no feriado, política de cancelamento).

### 1.2 Proposta

A **Hospeda** é um **gerenciador de canais**: o hotel mantém tipos de quarto, estoque por noite, tarifas e regras num lugar só, e **cada canal é um parceiro** que consulta disponibilidade e faz reservas pela **API Hospeda**. A API é o produto: ela é documentada, versionada, tem planos de uso e um portal para os desenvolvedores dos parceiros.

### 1.3 O que vem do mercado

| Funcionalidade comum em gerenciadores de canais | Na Hospeda (MVP) |
|---|---|
| Estoque único por tipo de quarto e noite | Sim |
| Tarifas por noite, com tarifas especiais em feriados | Sim |
| Mínimo de noites (*minimum stay*) | Sim |
| Reserva pela API, com garantia contra *overbooking* | Sim |
| Política de cancelamento | Sim |
| Avisos aos parceiros quando uma reserva muda (webhooks) | Sim |
| Chave de API e limites por plano | Sim, no gateway |
| Documentação interativa | Sim (OpenAPI e Swagger UI) |
| Pagamento, faturamento ao parceiro, comissões | Não |
| Integração com o sistema interno do hotel (PMS) | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Hotel** | Cadastra tipos de quarto, estoque, tarifas e regras. Vê e altera reservas |
| **Parceiro** (agência, site de reservas) | Consulta disponibilidade, faz, altera e cancela reservas. Recebe webhooks |
| **Desenvolvedor do parceiro** | Lê a documentação, testa no ambiente de testes, gera a sua chave |
| **Operação da Hospeda** | Cadastra parceiros, define planos, acompanha uso e erros |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- API REST versionada para parceiros (`/v1`) e para hotéis (`/v1/gestao`)
- Gateway Apache APISIX com chave por parceiro, limite de requisições por plano, CORS e métricas
- Documentação OpenAPI gerada do código e servida num portal
- Webhooks assinados para os parceiros
- Os conceitos da Unidade 3 aplicados: tipos de API, agenda do arquiteto, plataforma, arquitetura de referência e táticas

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Pagamento da reserva | O parceiro cobra o hóspede. A Hospeda só registra a garantia |
| Integração com PMS do hotel | Outra API (interna). Fica como exemplo de API de integração |
| GraphQL, gRPC e WebSocket | São os próximos três backends da unidade |

---

## 4. Requisitos funcionais

| ID | Requisito | Quem usa |
|---|---|---|
| RF01 | Cadastrar hotel, tipos de quarto e quantidade de cada tipo | Hotel |
| RF02 | Definir tarifas por tipo de quarto e noite, e regras (mínimo de noites, fechamento de vendas) | Hotel |
| RF03 | Listar hotéis disponíveis para o parceiro, com paginação e filtros | Parceiro |
| RF04 | Consultar disponibilidade e preço de um período | Parceiro |
| RF05 | Criar reserva de forma idempotente | Parceiro |
| RF06 | Consultar, alterar dados do hóspede e cancelar reserva | Parceiro e hotel |
| RF07 | Receber webhooks de reserva criada, alterada e cancelada | Parceiro |
| RF08 | Ver a documentação e testar no ambiente de testes | Desenvolvedor do parceiro |
| RF09 | Acompanhar uso por parceiro (requisições, erros, latência) | Operação |

---

## 5. Regras de negócio

- **RN01: estoque por noite.** Cada tipo de quarto tem, para cada noite, uma quantidade total e uma quantidade vendida. Uma reserva de N noites consome uma unidade em **cada** uma das N noites.
- **RN02: sem *overbooking*.** Uma reserva só é criada se **todas** as noites tiverem unidade livre. É tudo ou nada.
- **RN03: tarifa por noite.** O preço de uma estadia é a soma das tarifas de cada noite, mais a **taxa de serviço** do hotel (10% na pousada do exemplo).
- **RN04: mínimo de noites.** Em períodos marcados pelo hotel (feriados), uma reserva que **inclua** qualquer noite do período precisa ter pelo menos o mínimo de noites configurado.
- **RN05: preço congelado.** O preço é calculado e gravado na criação da reserva. Mudanças posteriores na tarifa não alteram reservas existentes.
- **RN06: cancelamento.** Grátis até **7 dias antes** da data de chegada (até 23:59 do 7º dia antes, no fuso do hotel). Depois disso, cobra-se a **primeira diária com a taxa de serviço**. *No-show* (não comparecimento) cobra o total.
- **RN07: alteração.** O parceiro pode alterar dados do hóspede (nome, telefone, horário previsto de chegada, observações). **Datas e tipo de quarto não se alteram**: a mudança é feita cancelando e reservando de novo, para que as regras de estoque e preço valham por inteiro.
- **RN08: reserva por parceiro.** Um parceiro só vê e altera as reservas que ele criou. O hotel vê todas as suas.

---

## 6. APIs como estilo arquitetural

As aulas 1 e 2 da Unidade 3 tratam a API como **estilo arquitetural**: uma forma de organizar a comunicação entre sistemas com um **contrato explícito** entre quem oferece e quem consome. Esta seção aplica esses conceitos à Hospeda.

### 6.1 Tipos de API na Hospeda

| Classificação | Tipo | Na Hospeda |
|---|---|---|
| **Por público** | **Privada (interna)** | Entre os módulos da Hospeda (não há no MVP, que é um serviço só) |
| | **De parceiros** | `/v1/...`: agências e sites de reserva, com contrato, chave e plano. **É o produto principal** |
| | **Pública (aberta)** | `/v1/publico/hoteis/{id}`: dados de vitrine, sem preço, com limite baixo |
| **Por finalidade** | **De dados** | Hotéis, tipos de quarto, tarifas |
| | **De processo** | Reserva, cancelamento |
| | **De experiência** | (seria uma camada para um app específico; ver GraphQL no backend 15) |
| **Por interação** | **Síncrona** (requisição e resposta) | Toda a API REST |
| | **Assíncrona** (eventos) | Webhooks de reserva |

### 6.2 API como produto

A API de parceiros tem **clientes**, e não só "outros sistemas". Isso muda as prioridades:

| Visão de projeto interno | Visão de API como produto |
|---|---|
| A API muda quando o time precisa | A API muda com versão e aviso, porque quebrar um parceiro custa vendas |
| Documentação é opcional | Documentação é parte do produto |
| Erros são para o time ler | Erros são para o desenvolvedor do parceiro entender e corrigir sozinho |
| Sem medição de uso | Uso, erros e latência medidos por parceiro |
| Acesso livre | Planos, chaves e limites |

---

## 7. A agenda do arquiteto para a API Hospeda

A aula 3 trata da **agenda do arquiteto para APIs**: as decisões que precisam ser tomadas de propósito, e não por acaso. Para a Hospeda:

| Tema da agenda | Decisão | Onde está |
|---|---|---|
| **Estilo de API** | REST sobre HTTP, com JSON | Seção 9 |
| **Abordagem de projeto** | **Contrato primeiro** (*design-first*): o OpenAPI é revisado com dois parceiros piloto antes de codificar, e o código é verificado contra ele | Seção 11 |
| **Modelagem de recursos** | Recursos do domínio (hotéis, quartos, disponibilidade, reservas), não de telas nem de tabelas | Seção 9.2 |
| **Versionamento** | Na URL (`/v1`), com política de vida útil | Seção 9.6 |
| **Segurança** | Chave de API por parceiro no gateway, escopo por parceiro na aplicação, webhooks assinados | Seção 19 |
| **Consistência e concorrência** | Idempotência na criação, ETag na alteração, estoque atômico | Seções 9.4 e 9.5 |
| **Desempenho** | Cache da disponibilidade com validação condicional | Seção 9.7 |
| **Erros** | *Problem Details* (RFC 9457) com tipos documentados | Seção 18 |
| **Governança** | Guia de estilo da API, revisão de mudanças, teste de compatibilidade no build | Seção 11.3 |
| **Plataforma** | Gateway, portal, métricas por parceiro | Seção 8 |
| **Experiência do desenvolvedor** | Portal com documentação interativa, ambiente de testes (*sandbox*), exemplos de código, erros explicativos | Seção 8.3 |
| **Acordo de nível de serviço** | Disponibilidade de 99,5% ao mês, p95 abaixo de 300 ms na consulta de disponibilidade | Seção 13 |

---

## 8. Plataforma e arquitetura de referência

### 8.1 Arquitetura de referência de APIs

A aula 5 apresenta uma **arquitetura de referência**: as peças que uma plataforma de APIs costuma ter, independentemente do produto. A Hospeda a instancia assim:

```mermaid
flowchart TB
    subgraph consumidores [Consumidores]
        p1([Agência Viaje Minas])
        p2([Site Reserva Já])
        h([Painel do hotel])
        dev([Desenvolvedor do parceiro])
    end

    subgraph borda ["Camada de borda (gateway)"]
        gw["Apache APISIX<br/>autenticação por chave, limite por plano,<br/>CORS, ID de requisição, métricas, logs"]
    end

    subgraph portal ["Experiência do desenvolvedor"]
        doc["Portal: Swagger UI + OpenAPI<br/>guia de início, erros, changelog"]
        sb["Ambiente de testes (sandbox)<br/>mesmo contrato, dados fictícios"]
    end

    subgraph servicos ["Camada de serviços"]
        api["API Hospeda (Spring Boot)<br/>recursos REST, regras, idempotência"]
        wh["Despachante de webhooks"]
    end

    subgraph dados ["Camada de dados"]
        pg[(PostgreSQL)]
    end

    subgraph obs ["Observabilidade e gestão"]
        prom[(Prometheus)]
        reg["Registro de parceiros e planos<br/>(consumidores do gateway)"]
    end

    p1 & p2 & h -->|"HTTPS + chave"| gw
    dev --> doc
    dev --> sb
    gw --> api
    gw --> sb
    api --> pg
    api --> wh
    wh -->|"HTTPS assinado"| p1 & p2
    gw -.->|métricas| prom
    api -.->|métricas| prom
    reg -.-> gw
```

| Camada da arquitetura de referência | Responsabilidade | Peça na Hospeda |
|---|---|---|
| Consumidores | Quem usa a API | Parceiros, painel do hotel |
| Borda (gateway) | Ponto único de entrada: identidade, limites, roteamento, observabilidade | Apache APISIX |
| Experiência do desenvolvedor | Descobrir, entender e testar a API | Portal com OpenAPI, *sandbox* |
| Serviços | Regras e recursos | API Hospeda, despachante de webhooks |
| Dados | Persistência | PostgreSQL |
| Observabilidade e gestão | Uso, saúde, planos | Prometheus, registro de consumidores do APISIX |

### 8.2 O que fica no gateway e o que fica na aplicação

| Responsabilidade | Gateway (APISIX) | Aplicação |
|---|---|---|
| Validar a chave de API e identificar o parceiro | ✅ | — |
| Limitar requisições por plano | ✅ | — |
| CORS, cabeçalho de ID da requisição | ✅ | — |
| Métricas por parceiro e rota | ✅ | métricas de negócio |
| **Regras de negócio** (estoque, preço, cancelamento) | ❌ | ✅ |
| **Autorização por recurso** (o parceiro só vê as próprias reservas) | ❌ | ✅ |
| Idempotência | ❌ | ✅ (precisa do banco, na mesma transação da reserva) |

O gateway passa à aplicação o cabeçalho `X-Consumer-Username` com o parceiro identificado. A aplicação **confia nele só porque** a porta da aplicação não é acessível de fora do Docker: todo tráfego passa pelo gateway.

### 8.3 Planos de uso

| Plano | Limite | Cota diária | Para quem |
|---|---|---|---|
| **Sandbox** | 30 req/min | 5.000 | Todos os desenvolvedores, no ambiente de testes |
| **Básico** | 60 req/min | 50.000 | Agências pequenas |
| **Profissional** | 600 req/min | 1.000.000 | Sites de reserva |

Os limites ficam em **grupos de consumidores** do APISIX: o parceiro pertence a um grupo, e o grupo tem o plugin `limit-count`. Mudar o plano de um parceiro é mudar o grupo, sem publicar nada.

---

## 9. REST

### 9.1 O estilo

**REST** (*Representational State Transfer*) foi descrito por Roy Fielding em 2000 como o estilo arquitetural da própria web. As suas restrições:

| Restrição | O que significa | Na Hospeda |
|---|---|---|
| **Cliente-servidor** | Interface separada do armazenamento | Parceiros não conhecem o banco |
| **Sem estado** (*stateless*) | Cada requisição traz tudo o que o servidor precisa | Chave em cada requisição. Nenhuma sessão no servidor |
| **Cache** | Respostas dizem se podem ser guardadas e por quanto tempo | Disponibilidade com `Cache-Control` e `ETag` |
| **Interface uniforme** | Recursos identificados por URI, manipulados por representações, mensagens autodescritivas, hipermídia | URIs de recursos, JSON, códigos HTTP, *Problem Details*, links |
| **Sistema em camadas** | O cliente não sabe se fala com o servidor final ou com um intermediário | O gateway fica no meio, invisível ao parceiro |
| **Código sob demanda** (opcional) | O servidor pode enviar código executável | Não usado |

### 9.2 Recursos

| Recurso | URI | Observação |
|---|---|---|
| Hotéis | `/v1/hoteis` | Coleção com paginação e filtros |
| Hotel | `/v1/hoteis/{hotelId}` | |
| Tipos de quarto | `/v1/hoteis/{hotelId}/tipos-quarto` | |
| Disponibilidade | `/v1/hoteis/{hotelId}/disponibilidade?chegada=&saida=&adultos=` | Recurso **calculado**, só leitura, com cache |
| Reservas | `/v1/reservas` | Coleção das reservas do parceiro |
| Reserva | `/v1/reservas/{codigo}` | |
| Cancelamento | `/v1/reservas/{codigo}/cancelamento` | Um **recurso** criado por `POST`, e não um verbo na URI |
| Assinaturas de webhook | `/v1/webhooks` | Onde o parceiro cadastra a URL e os eventos |

**Substantivos, não verbos.** Nada de `/v1/criarReserva` ou `/v1/cancelarReserva`. Ações que não cabem em `GET`, `PUT`, `PATCH` ou `DELETE` viram **recursos** (`cancelamento`), o que também deixa um registro consultável do cancelamento (`GET /v1/reservas/{codigo}/cancelamento`).

### 9.3 Verbos e códigos

| Operação | Método | Sucesso | Idempotente? | Seguro? |
|---|---|---|---|---|
| Listar hotéis | `GET /v1/hoteis` | 200 | sim | sim |
| Consultar disponibilidade | `GET .../disponibilidade` | 200 ou **304** | sim | sim |
| Criar reserva | `POST /v1/reservas` | **201** + `Location` | **não por natureza**, sim com `Idempotency-Key` | não |
| Consultar reserva | `GET /v1/reservas/{codigo}` | 200 (com `ETag`) | sim | sim |
| Alterar hóspede | `PATCH /v1/reservas/{codigo}` | 200 | sim, com `If-Match` | não |
| Cancelar | `POST /v1/reservas/{codigo}/cancelamento` | **201** | sim, com `Idempotency-Key` | não |
| Cadastrar webhook | `POST /v1/webhooks` | 201 | não | não |
| Remover webhook | `DELETE /v1/webhooks/{id}` | **204** | sim | não |

### 9.4 Idempotência na criação

**O problema:** a agência envia `POST /v1/reservas`, a resposta se perde por queda de rede, e a agência não sabe se a reserva foi criada. Se ela enviar de novo, pode criar **duas** reservas e consumir dois quartos.

**A solução:** o parceiro envia um cabeçalho `Idempotency-Key` com um UUID gerado por ele, **o mesmo** em todas as tentativas daquela reserva.

| Situação | Comportamento |
|---|---|
| Chave nova | Processa, grava a reserva **e** a chave com a resposta, na mesma transação |
| Chave repetida, mesmo corpo | **Não processa de novo.** Devolve a mesma resposta (201 e corpo), com o cabeçalho `Idempotent-Replayed: true` |
| Chave repetida, corpo diferente | 422: a chave já foi usada para outra requisição |
| Chave repetida enquanto a primeira ainda está em processamento | 409, com `Retry-After: 1` |
| Validade da chave | 24 horas |
| `POST` sem `Idempotency-Key` | 400: a chave é obrigatória na criação de reservas e cancelamentos |

O corpo é comparado por um *hash* SHA-256 do JSON normalizado.

### 9.5 Concorrência na alteração: ETag e `If-Match`

Toda reserva tem uma **versão**. O `GET` devolve `ETag: "v3"`. Para alterar, o parceiro envia `If-Match: "v3"`. Se outra alteração tiver acontecido no meio (o hotel atualizou o horário de chegada), a versão é `"v4"`, e o servidor responde **412 Precondition Failed**. O parceiro relê e tenta de novo. Ninguém sobrescreve, sem saber, a alteração de outro.

`PATCH` sem `If-Match` recebe **428 Precondition Required**.

### 9.6 Versionamento e evolução

| Mudança | Compatível? | O que fazer |
|---|---|---|
| Acrescentar campo na resposta | Sim | Publica na mesma versão. Parceiros devem ignorar campos desconhecidos (está no guia) |
| Acrescentar parâmetro opcional | Sim | Mesma versão |
| Acrescentar novo recurso | Sim | Mesma versão |
| Remover ou renomear campo, mudar tipo, tornar obrigatório | **Não** | Nova versão (`/v2`) |
| Mudar significado de um código de status | **Não** | Nova versão |

**Política de vida útil:** uma versão substituída continua no ar por **12 meses**. Nesse período, as respostas da versão antiga trazem os cabeçalhos `Deprecation` e `Sunset` com a data de desligamento, e o portal mostra quais parceiros ainda a usam (dados do gateway).

### 9.7 Cache da disponibilidade

A disponibilidade é o recurso **mais consultado** (os sites de reserva pesquisam o tempo todo) e muda pouco a cada segundo.

| Cabeçalho na resposta | Valor | Efeito |
|---|---|---|
| `Cache-Control` | `private, max-age=30` | O parceiro pode reutilizar a resposta por 30 s |
| `ETag` | *hash* da disponibilidade e dos preços | Depois dos 30 s, o parceiro pergunta "mudou?" |

Com `If-None-Match`, se nada mudou, a resposta é **304 Not Modified**, sem corpo.

**A disponibilidade em cache pode estar desatualizada**, e isso é aceitável: a **criação da reserva** confere o estoque na hora e, se o quarto acabou, responde 409. A consulta é uma vitrine, e a reserva é a verdade.

### 9.8 Hipermídia: até onde ir

No modelo de maturidade de Richardson, a Hospeda está no **nível 2** (recursos e verbos HTTP), com **links** nas respostas principais para facilitar a navegação:

```json
"_links": {
  "self":         { "href": "/v1/reservas/HSP-7K3QX9" },
  "cancelamento": { "href": "/v1/reservas/HSP-7K3QX9/cancelamento", "method": "POST" },
  "hotel":        { "href": "/v1/hoteis/pousada-serra-sao-jose" }
}
```

O link `cancelamento` **só aparece** quando a reserva ainda pode ser cancelada. Os parceiros não são obrigados a usar os links (nível 3 completo), mas eles evitam que o parceiro monte URIs à mão.

---

## 10. Visão arquitetural da solução

### 10.1 Componentes

```mermaid
flowchart LR
    par([Parceiro])
    gw[APISIX]

    subgraph app ["API Hospeda (Spring Boot)"]
        direction TB
        subgraph web [Camada REST]
            ctl["Controllers<br/>HoteisController, DisponibilidadeController,<br/>ReservasController, CancelamentoController,<br/>WebhooksController, GestaoController"]
            filt["Filtros<br/>Idempotencia, EscopoDoParceiro,<br/>EtagCondicional"]
            prob["ApiExceptionHandler<br/>Problem Details"]
        end
        subgraph neg [Negócio]
            svc["ServicoDisponibilidade<br/>ServicoReserva<br/>PoliticaCancelamento<br/>CalculadoraTarifa"]
        end
        subgraph per [Persistência]
            rep["Repositórios<br/>Inventario, Tarifa, Reserva,<br/>ChaveIdempotencia, Webhook"]
        end
        subgraph async [Assíncrono]
            out["Outbox de webhooks"]
            desp["DespachanteWebhooks<br/>(novas tentativas)"]
        end
    end

    pg[(PostgreSQL)]
    rec([URL do parceiro])

    par -->|HTTPS| gw -->|"X-Consumer-Username"| filt --> ctl --> svc --> rep --> pg
    svc --> out --> pg
    desp --> out
    desp -->|"POST assinado"| rec
    ctl -.-> prob
```

### 10.2 Diagrama de entidades do domínio

```mermaid
classDiagram
    direction LR

    class Hotel {
        +String id
        +String nome
        +String cidade
        +ZoneId fuso
        +BigDecimal taxaServicoPct
        +int diasCancelamentoGratis
    }
    class TipoQuarto {
        +String codigo
        +String nome
        +int capacidadeAdultos
        +int quantidade
    }
    class NoiteInventario {
        +LocalDate noite
        +int total
        +int vendidos
        +boolean vendasFechadas
        +livres() int
    }
    class Tarifa {
        +LocalDate noite
        +BigDecimal valor
    }
    class RegraMinimoNoites {
        +LocalDate inicio
        +LocalDate fim
        +int minimo
        +aplicaA(LocalDate chegada, LocalDate saida) boolean
    }
    class Reserva {
        +String codigo
        +String parceiro
        +LocalDate chegada
        +LocalDate saida
        +int adultos
        +Hospede hospede
        +List~DiariaReservada~ diarias
        +BigDecimal subtotal
        +BigDecimal taxaServico
        +BigDecimal total
        +StatusReserva status
        +long versao
        +noites() int
        +podeCancelarSemCusto(Instant agora) boolean
        +cancelar(Instant agora, PoliticaCancelamento) Cancelamento
        +alterarHospede(Hospede, long versaoEsperada)
    }
    class DiariaReservada {
        <<value>>
        +LocalDate noite
        +BigDecimal tarifa
    }
    class Hospede {
        <<value>>
        +String nome
        +String email
        +String telefone
        +LocalTime chegadaPrevista
        +String observacoes
    }
    class Cancelamento {
        +Instant em
        +BigDecimal multa
        +String motivo
    }
    class ChaveIdempotencia {
        +String parceiro
        +String chave
        +String hashRequisicao
        +int statusResposta
        +String corpoResposta
        +Instant expiraEm
    }
    class AssinaturaWebhook {
        +UUID id
        +String parceiro
        +URI url
        +Set~String~ eventos
        +String segredo
    }
    class EntregaWebhook {
        +UUID id
        +String evento
        +int tentativas
        +Instant proximaTentativa
        +StatusEntrega status
    }

    Hotel "1" *-- "*" TipoQuarto
    TipoQuarto "1" *-- "*" NoiteInventario
    TipoQuarto "1" *-- "*" Tarifa
    Hotel "1" *-- "*" RegraMinimoNoites
    Reserva "*" --> "1" TipoQuarto
    Reserva *-- Hospede
    Reserva *-- "1..*" DiariaReservada
    Reserva "1" *-- "0..1" Cancelamento
    AssinaturaWebhook "1" --> "*" EntregaWebhook
```

### 10.3 Diagrama de entidades persistidas

```mermaid
erDiagram
    HOTEL ||--|{ TIPO_QUARTO : oferece
    TIPO_QUARTO ||--|{ INVENTARIO : "tem por noite"
    TIPO_QUARTO ||--|{ TARIFA : "custa por noite"
    HOTEL ||--o{ REGRA_MINIMO_NOITES : define
    TIPO_QUARTO ||--o{ RESERVA : "é reservado em"
    RESERVA ||--|{ DIARIA_RESERVADA : compõe
    RESERVA ||--o| CANCELAMENTO : tem
    PARCEIRO ||--o{ RESERVA : cria
    PARCEIRO ||--o{ CHAVE_IDEMPOTENCIA : usa
    PARCEIRO ||--o{ ASSINATURA_WEBHOOK : cadastra
    ASSINATURA_WEBHOOK ||--o{ ENTREGA_WEBHOOK : recebe

    HOTEL {
        varchar id PK
        varchar nome
        varchar cidade
        varchar fuso
        decimal taxa_servico_pct
        smallint dias_cancelamento_gratis
    }
    TIPO_QUARTO {
        varchar hotel_id PK,FK
        varchar codigo PK
        varchar nome
        smallint capacidade_adultos
        smallint quantidade
    }
    INVENTARIO {
        varchar hotel_id PK,FK
        varchar tipo PK,FK
        date noite PK
        smallint total
        smallint vendidos
        boolean vendas_fechadas
    }
    TARIFA {
        varchar hotel_id PK,FK
        varchar tipo PK,FK
        date noite PK
        decimal valor
    }
    REGRA_MINIMO_NOITES {
        bigint id PK
        varchar hotel_id FK
        date inicio
        date fim
        smallint minimo
    }
    PARCEIRO {
        varchar id PK
        varchar nome
        varchar plano
    }
    RESERVA {
        char codigo PK
        varchar parceiro_id FK
        varchar hotel_id
        varchar tipo
        date chegada
        date saida
        smallint adultos
        varchar hospede_nome_cifrado
        varchar hospede_email_cifrado
        varchar hospede_telefone_cifrado
        time chegada_prevista
        decimal subtotal
        decimal taxa_servico
        decimal total
        varchar status
        bigint versao
        timestamptz criada_em
    }
    DIARIA_RESERVADA {
        char reserva_codigo PK,FK
        date noite PK
        decimal tarifa
    }
    CANCELAMENTO {
        char reserva_codigo PK,FK
        timestamptz em
        decimal multa
        varchar motivo
    }
    CHAVE_IDEMPOTENCIA {
        varchar parceiro_id PK,FK
        varchar chave PK
        char hash_requisicao
        varchar estado
        smallint status_resposta
        jsonb corpo_resposta
        timestamptz expira_em
    }
    ASSINATURA_WEBHOOK {
        uuid id PK
        varchar parceiro_id FK
        varchar url
        varchar eventos
        varchar segredo_cifrado
    }
    ENTREGA_WEBHOOK {
        uuid id PK
        uuid assinatura_id FK
        varchar evento
        jsonb corpo
        smallint tentativas
        timestamptz proxima_tentativa
        varchar status
        smallint ultimo_status_http
    }
```

**Restrições e garantias:**

- `INVENTARIO`: `CHECK (vendidos <= total)`. Mesmo um erro de código não consegue vender além do total.
- `CHAVE_IDEMPOTENCIA`: chave `(parceiro_id, chave)`. Dois parceiros podem usar o mesmo UUID sem conflito.
- `RESERVA.versao`: base do `ETag` e do bloqueio otimista.
- `ENTREGA_WEBHOOK`: gravada na mesma transação da reserva (outbox), para que nenhum aviso se perca.

### 10.4 Reserva atômica, sem *overbooking*

A reserva de N noites tenta consumir uma unidade em cada noite com **uma única instrução**:

```sql
UPDATE inventario
   SET vendidos = vendidos + 1
 WHERE hotel_id = :hotel AND tipo = :tipo
   AND noite >= :chegada AND noite < :saida
   AND vendidos < total
   AND NOT vendas_fechadas;
```

Se o número de linhas afetadas for **menor que N** (alguma noite estava cheia), a transação é desfeita e a resposta é 409. Duas requisições simultâneas pelo último quarto **disputam as mesmas linhas**: o PostgreSQL trava a linha na primeira atualização, a segunda espera, relê `vendidos < total` já com o valor novo e não afeta a linha.

### 10.5 Sequência: criar reserva com idempotência

```mermaid
sequenceDiagram
    autonumber
    participant P as Parceiro
    participant G as APISIX
    participant F as Filtro de idempotência
    participant S as ServicoReserva
    participant DB as PostgreSQL

    P->>G: POST /v1/reservas<br/>apikey, Idempotency-Key: 7f1c...
    G->>G: valida chave, limite do plano
    G->>F: + X-Consumer-Username: viaje-minas
    F->>DB: INSERT chave_idempotencia (EM_PROCESSAMENTO)
    alt chave nova
        F->>S: criar(pedido)
        S->>DB: UPDATE inventario (N noites)
        S->>DB: INSERT reserva, diárias, entrega_webhook
        F->>DB: UPDATE chave_idempotencia (CONCLUIDA, 201, corpo)
        Note over F,DB: tudo numa transação
        F-->>P: 201 Created + Location + ETag
    else chave já concluída, mesmo hash
        F-->>P: 201 (resposta guardada) + Idempotent-Replayed: true
    else chave já usada com outro corpo
        F-->>P: 422
    end
```

---

## 11. Contrato da API

### 11.1 Contrato primeiro

1. O arquivo `openapi/hospeda-v1.yaml` é escrito e revisado com dois parceiros piloto.
2. O código é escrito para cumprir o contrato.
3. No build, um teste compara o OpenAPI **gerado do código** (springdoc) com o contrato revisado. Diferença sem nova revisão quebra o build.
4. Um teste de compatibilidade compara o contrato novo com o da última versão publicada e **falha se houver mudança incompatível** sem mudar a versão (regras da seção 9.6).

### 11.2 Trecho do contrato

```yaml
openapi: 3.1.0
info:
  title: API Hospeda para parceiros
  version: 1.4.0
servers:
  - url: https://api.hospeda.exemplo/v1
paths:
  /reservas:
    post:
      summary: Cria uma reserva
      parameters:
        - in: header
          name: Idempotency-Key
          required: true
          schema: { type: string, format: uuid }
      requestBody:
        required: true
        content:
          application/json:
            schema: { $ref: '#/components/schemas/NovaReserva' }
      responses:
        '201':
          description: Reserva criada
          headers:
            Location: { schema: { type: string } }
            ETag:     { schema: { type: string } }
          content:
            application/json:
              schema: { $ref: '#/components/schemas/Reserva' }
        '409': { $ref: '#/components/responses/SemDisponibilidade' }
        '422': { $ref: '#/components/responses/RegraViolada' }
        '429': { $ref: '#/components/responses/LimiteExcedido' }
```

`info.version` é a versão do **documento** (1.4.0, com acréscimos compatíveis), enquanto `/v1` é a versão da **API** (só muda com quebra de compatibilidade).

### 11.3 Guia de estilo da API (governança)

| Regra | Exemplo |
|---|---|
| URIs no plural, em minúsculas, com hífen | `/tipos-quarto`, nunca `/tipoQuarto` |
| Campos em `camelCase` | `chegadaPrevista` |
| Datas em ISO 8601. Datas de estadia sem hora (`2027-05-27`) | |
| Dinheiro como número com 2 casas, com campo `moeda` | `"total": 2574.00, "moeda": "BRL"` |
| Coleções sempre paginadas (`limite`, `cursor`) | `?limite=20&cursor=eyJ...` |
| Erros sempre em *Problem Details*, com `type` documentado no portal | |
| Campos desconhecidos devem ser ignorados pelo cliente | Regra que permite evoluir sem quebrar |
| Nenhum dado pessoal em URI ou *query string* | Nunca `?email=...` |

---

## 12. Táticas de API

A aula 6 trata das **táticas**: decisões de projeto que favorecem um atributo de qualidade específico.

| Tática | Atributo favorecido | Onde | Na Hospeda |
|---|---|---|---|
| **Limite de requisições** (*rate limiting*) | Disponibilidade, justiça entre parceiros | Gateway | Por plano (seção 8.3), com resposta 429 e `Retry-After` |
| **Cota** | Custo, justiça | Gateway | Cota diária por plano |
| **Cache com validação** | Desempenho, custo | Aplicação e parceiro | Disponibilidade (seção 9.7) |
| **Idempotência** | Confiabilidade | Aplicação | Criação e cancelamento (seção 9.4) |
| **Controle de concorrência otimista** | Consistência | Aplicação | ETag e `If-Match` (seção 9.5) |
| **Tempo limite** | Disponibilidade | Gateway e aplicação | 5 s no gateway, 2 s nas consultas ao banco |
| **Disjuntor** (*circuit breaker*) | Disponibilidade | Despachante de webhooks | URL de parceiro que falha 10 vezes seguidas é suspensa por 10 min |
| **Novas tentativas com espera crescente** | Confiabilidade | Despachante de webhooks | 1 min, 5 min, 30 min, 2 h, 12 h, 24 h, depois desiste e avisa o parceiro por e-mail |
| **Isolamento de recursos** (*bulkhead*) | Disponibilidade | Aplicação | Pool de conexões separado para o despachante de webhooks, para que parceiros lentos não esgotem as conexões da API |
| **Paginação por cursor** | Desempenho | Aplicação | Listas de hotéis e reservas |
| **Compressão** | Desempenho | Gateway | `gzip` para respostas acima de 1 KB |
| **Versionamento** | Modificabilidade | Contrato | `/v1`, `Deprecation`, `Sunset` |
| **Observabilidade por consumidor** | Operabilidade | Gateway | Métricas com o rótulo do parceiro |

---

## 13. Atributos de qualidade

### 13.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Consistência: o último quarto**

| Parte | Valor |
|---|---|
| Fonte | Dois parceiros |
| Estímulo | Reservam o último quarto de um tipo no mesmo instante |
| Artefato | Estoque |
| Ambiente | Pico de feriado |
| Resposta | Um recebe 201, o outro 409 |
| Medida | Zero *overbooking* em teste de carga com 1.000 disputas |

**Confiabilidade: rede instável do parceiro**

| Parte | Valor |
|---|---|
| Fonte | Parceiro |
| Estímulo | Reenvia a mesma reserva 3 vezes por perder as respostas |
| Artefato | Criação de reserva |
| Ambiente | Operação normal |
| Resposta | Uma reserva, três respostas iguais |
| Medida | Zero reservas duplicadas |

**Disponibilidade: um parceiro abusa**

| Parte | Valor |
|---|---|
| Fonte | Parceiro com integração mal feita |
| Estímulo | 5.000 requisições por minuto |
| Artefato | Plataforma |
| Ambiente | Operação normal |
| Resposta | O gateway recusa o excesso com 429. Os outros parceiros não percebem |
| Medida | p95 dos outros parceiros inalterado |

**Modificabilidade: evoluir sem quebrar**

| Parte | Valor |
|---|---|
| Fonte | Time da Hospeda |
| Estímulo | Acrescenta o campo `criancas` na disponibilidade |
| Artefato | Contrato |
| Ambiente | Produção, com 40 parceiros integrados |
| Resposta | Publicado em `/v1`, porque é compatível |
| Medida | Zero parceiros quebrados. O teste de compatibilidade aprova a mudança |

### 13.2 Acordo de nível de serviço

| Indicador | Objetivo |
|---|---|
| Disponibilidade mensal da API | 99,5% |
| p95 da disponibilidade | abaixo de 300 ms |
| p95 da criação de reserva | abaixo de 500 ms |
| Webhook entregue (primeira tentativa) | 95% em menos de 10 s |

---

## 14. ADR-U3-01: REST com gateway Apache APISIX

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-16 |
| **Contexto** | A API é consumida por dezenas de parceiros externos, com linguagens e níveis técnicos variados. Precisa ser fácil de adotar, estável por anos, protegida contra abuso e medida por parceiro. A regra do projeto exige ferramentas gratuitas e de código aberto. |
| **Decisão** | REST sobre HTTP com JSON, contrato primeiro em OpenAPI 3.1, versionamento na URL, idempotência por `Idempotency-Key`, concorrência por ETag, cache condicional na disponibilidade, webhooks assinados com outbox. **Apache APISIX** (Apache 2.0) como gateway, em modo autônomo com configuração declarativa. |
| **Alternativas consideradas** | **GraphQL:** flexível para o consumidor, mas mais difícil de colocar em cache e de limitar por custo. Bom para apps próprios, menos para parceiros externos variados (é o backend 15). **gRPC:** eficiente, mas exige ferramentas específicas e não roda direto no navegador. Bom para comunicação interna (é o backend 14). **Kong Gateway:** muito usado, mas parte das funções de gestão fica na edição comercial. **Spring Cloud Gateway:** gratuito e conhecido da série, mas o APISIX traz limite por grupo de consumidores, cotas e métricas por consumidor prontos, sem código. |
| **Consequências** | (+) Qualquer parceiro integra com ferramentas comuns. Contrato estável e verificado. Abuso contido na borda. (−) Respostas às vezes maiores do que o parceiro precisa (sem escolha de campos). Mais idas e voltas para montar telas ricas. A configuração do gateway é mais uma peça para versionar. |

---

## 15. Estrutura de pacotes

```
hospeda/
├── openapi/hospeda-v1.yaml                 (contrato revisado)
├── docker/
│   ├── apisix/config.yaml, apisix.yaml     (gateway em modo autônomo)
│   ├── prometheus/prometheus.yml
│   └── wiremock/mappings/                  (receptor de webhooks)
└── src/main/java/br/pucminas/hospeda
    ├── api/
    │   ├── v1/          HoteisController, DisponibilidadeController, ReservasController,
    │   │                CancelamentoController, WebhooksController
    │   ├── gestao/      GestaoController (hotéis)
    │   ├── dto/         NovaReservaDTO, ReservaDTO, DisponibilidadeDTO, links
    │   ├── filtros/     FiltroIdempotencia, FiltroEscopoParceiro, FiltroEtag
    │   └── erros/       ApiExceptionHandler, TiposDeProblema
    ├── negocio/         ServicoDisponibilidade, ServicoReserva, CalculadoraTarifa,
    │                    PoliticaCancelamento, PoliticaMinimoNoites
    ├── dominio/         Hotel, TipoQuarto, Reserva, Hospede, DiariaReservada, Cancelamento
    ├── persistencia/    repositórios, InventarioRepository (atualização atômica)
    └── webhooks/        OutboxWebhooks, DespachanteWebhooks, AssinadorHmac
```

---

## 16. Ciclos de vida

### 16.1 Reserva

```mermaid
stateDiagram-v2
    [*] --> CONFIRMADA: POST /v1/reservas
    CONFIRMADA --> CONFIRMADA: PATCH (dados do hóspede)
    CONFIRMADA --> CANCELADA: POST .../cancelamento
    CONFIRMADA --> HOSPEDADA: check-in (pelo hotel)
    CONFIRMADA --> NO_SHOW: dia seguinte à chegada sem check-in
    HOSPEDADA --> ENCERRADA: check-out
    CANCELADA --> [*]
    NO_SHOW --> [*]
    ENCERRADA --> [*]
```

### 16.2 Entrega de webhook

```mermaid
stateDiagram-v2
    [*] --> PENDENTE: gravada com a reserva (outbox)
    PENDENTE --> ENTREGUE: parceiro respondeu 2xx
    PENDENTE --> AGUARDANDO_NOVA_TENTATIVA: erro ou tempo esgotado
    AGUARDANDO_NOVA_TENTATIVA --> PENDENTE: hora da próxima tentativa
    AGUARDANDO_NOVA_TENTATIVA --> DESISTIDA: 6 tentativas sem sucesso
    ENTREGUE --> [*]
    DESISTIDA --> [*]
```

---

## 17. Exemplo completo: Corpus Christi em Tiradentes

### 17.1 O cenário

A **Pousada Serra de São José**, em Tiradentes (MG), usa a Hospeda. Corpus Christi em 2027 cai na **quinta-feira, 27/05**, e o feriado prolongado vai até domingo.

**Tipos de quarto**

| Código | Tipo | Quantidade | Tarifa regular | Tarifa de feriado (27, 28 e 29/05) |
|---|---|---|---|---|
| `STD` | Standard | 6 | R$ 320,00 | R$ 420,00 |
| `SUP` | Superior | 4 | R$ 420,00 | R$ 560,00 |
| `SUI` | Suíte com hidromassagem | 2 | R$ 600,00 | R$ 780,00 |

**Regras da pousada:** taxa de serviço de 10%. Mínimo de **3 noites** para estadias que incluam qualquer noite entre 27 e 29/05. Cancelamento grátis até 7 dias antes da chegada.

**Parceiros**

| Parceiro | Tipo | Plano |
|---|---|---|
| Viaje Minas | Agência | Básico (60 req/min) |
| Reserva Já | Site de reservas | Básico (60 req/min) |
| Rota Turismo | Agência | Profissional (600 req/min) |

### 17.2 Consulta de disponibilidade

Na segunda-feira, 10/05/2027, a Viaje Minas consulta:

```http
GET /v1/hoteis/pousada-serra-sao-jose/disponibilidade?chegada=2027-05-27&saida=2027-05-30&adultos=2
apikey: <chave-viaje-minas>
```

```http
HTTP/1.1 200 OK
Cache-Control: private, max-age=30
ETag: "d-9a41c2"
```

```json
{
  "chegada": "2027-05-27",
  "saida": "2027-05-30",
  "noites": 3,
  "moeda": "BRL",
  "opcoes": [
    { "tipo": "SUI", "nome": "Suíte com hidromassagem", "livres": 1,
      "diarias": [ { "noite": "2027-05-27", "tarifa": 780.00 },
                   { "noite": "2027-05-28", "tarifa": 780.00 },
                   { "noite": "2027-05-29", "tarifa": 780.00 } ],
      "subtotal": 2340.00, "taxaServico": 234.00, "total": 2574.00 }
  ]
}
```

(A resposta real traz também os outros tipos. O trecho mostra a suíte, que tem **1** unidade livre: a outra já foi vendida pelo site da pousada.)

**Conta da suíte (RN03):** 3 × 780,00 = 2.340,00. Taxa de serviço de 10% = 234,00. **Total = 2.574,00.**

Quarenta segundos depois, a Viaje Minas consulta de novo, com `If-None-Match: "d-9a41c2"`. Nada mudou: **304 Not Modified**, sem corpo.

### 17.3 Mínimo de noites

A Reserva Já tenta reservar um Standard de **28 a 30/05** (2 noites):

```json
{
  "type": "https://api.hospeda.exemplo/problemas/minimo-de-noites",
  "title": "Estadia abaixo do mínimo de noites",
  "status": 422,
  "detail": "Estadias que incluem noites entre 27/05 e 29/05 exigem pelo menos 3 noites. A estadia pedida tem 2.",
  "minimoNoites": 3,
  "instance": "/v1/reservas"
}
```

Uma estadia de **26 a 30/05** (4 noites, entrando na quarta-feira) é aceita, com tarifas diferentes por noite:

| Noite | Tarifa |
|---|---|
| 26/05 (quarta, regular) | 320,00 |
| 27/05 (feriado) | 420,00 |
| 28/05 (feriado) | 420,00 |
| 29/05 (feriado) | 420,00 |
| **Subtotal** | **1.580,00** |
| Taxa de serviço (10%) | 158,00 |
| **Total** | **1.738,00** |

### 17.4 A última suíte, duas agências

Às 14:02:31 de 10/05, a **Viaje Minas** e a **Rota Turismo** enviam `POST /v1/reservas` para a última suíte, de 27 a 30/05.

| Instante | Viaje Minas | Rota Turismo |
|---|---|---|
| 14:02:31.418 | `UPDATE inventario` afeta 3 linhas (27, 28 e 29). Reserva `HSP-7K3QX9` criada | Espera a trava das mesmas linhas |
| 14:02:31.431 | **201 Created** | `UPDATE` afeta 0 linhas (`vendidos < total` agora é falso). Transação desfeita |
| 14:02:31.433 | — | **409 Conflict**, tipo `sem-disponibilidade`, com a sugestão de 2 Superiores livres |

A Rota Turismo tinha recebido, minutos antes, uma disponibilidade **em cache** mostrando 1 suíte livre. Isso não gerou *overbooking*: a reserva é a fonte da verdade (seção 9.7).

### 17.5 A rede da Viaje Minas cai

Logo depois, a Viaje Minas faz uma reserva Standard de 27 a 30/05 com `Idempotency-Key: 7f1c2e9a-...`. A conexão cai antes da resposta chegar, e o sistema dela tenta de novo duas vezes, com a **mesma chave**.

| Tentativa | Resultado no servidor | Resposta |
|---|---|---|
| 1ª (14:05:02) | Reserva `HSP-2M8RW4` criada, chave gravada com a resposta | 201 (perdida na rede) |
| 2ª (14:05:12) | Chave encontrada, mesmo *hash*: **nada processado** | 201 com o mesmo corpo e `Idempotent-Replayed: true` |
| 3ª (14:05:32) | Igual à anterior | 201, igual |

**Uma** reserva e **um** quarto consumido. Sem a chave, seriam três quartos Standard bloqueados no feriado.

Valor da reserva Standard (3 noites de feriado): 3 × 420,00 = 1.260,00, mais 126,00 de taxa, total **1.386,00**.

### 17.6 Alteração com ETag

O hotel atualiza o horário previsto de chegada da reserva `HSP-7K3QX9` (versão passa de `"v1"` a `"v2"`). Em seguida, a Viaje Minas tenta corrigir o telefone do hóspede com `If-Match: "v1"`, que ela tinha guardado:

```http
HTTP/1.1 412 Precondition Failed
ETag: "v2"
```

A Viaje Minas relê a reserva, vê o novo horário, e envia o telefone com `If-Match: "v2"`: **200**. Nenhuma das duas alterações se perdeu.

### 17.7 Cancelamentos

| Reserva | Pedido de cancelamento | Prazo grátis até | Resultado (RN06) |
|---|---|---|---|
| `HSP-2M8RW4` (Standard) | Sábado, 15/05 | 20/05, 23:59 | **Sem multa** |
| `HSP-7K3QX9` (Suíte) | Segunda, 24/05 | 20/05, 23:59 | **Multa da 1ª diária com taxa:** 780,00 × 1,10 = **858,00** |

O link `cancelamento` some da representação da reserva depois do cancelamento (seção 9.8), e cada cancelamento gera um webhook `reserva.cancelada` para o parceiro dono da reserva.

### 17.8 Um parceiro estoura o plano

Na véspera do feriado, uma atualização mal feita no sistema da **Reserva Já** passa a consultar a disponibilidade em laço, sem respeitar o cache: **90 requisições num minuto**, no plano Básico de 60 por minuto.

| Requisições no minuto | Resposta do gateway |
|---|---|
| 1ª a 60ª | Encaminhadas à API |
| 61ª a 90ª | **429 Too Many Requests**, sem chegar à API |

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 18
X-RateLimit-Limit: 60
X-RateLimit-Remaining: 0
```

A Viaje Minas e a Rota Turismo não percebem nada: os limites são por consumidor. No painel do Prometheus, a operação vê o pico de 429 com o rótulo `consumer="reserva-ja"` e avisa o parceiro.

### 17.9 Webhooks

Quando a reserva `HSP-7K3QX9` é cancelada, o despachante envia à URL da Viaje Minas:

```http
POST https://viajeminas.exemplo/hooks/hospeda
Hospeda-Evento: reserva.cancelada
Hospeda-Entrega: 3c9e...
Hospeda-Assinatura: t=1811163600,v1=5f2a...
```

```json
{ "evento": "reserva.cancelada", "reserva": "HSP-7K3QX9", "multa": 858.00, "ocorridoEm": "2027-05-24T13:00:00Z" }
```

A assinatura é um HMAC-SHA256 de `t.corpo` com o segredo da assinatura do parceiro. O parceiro confere a assinatura e recusa carimbos de tempo com mais de 5 minutos.

---

## 18. Tratamento de erros

Todos os erros seguem o *Problem Details* (RFC 9457), com `type` apontando para uma página do portal que explica o erro e como corrigir.

| HTTP | `type` | Quando |
|---|---|---|
| 400 | `requisicao-invalida` | JSON malformado, campo obrigatório ausente, `Idempotency-Key` ausente |
| 401 | (gateway) | Chave de API ausente ou inválida |
| 403 | `fora-do-escopo` | Parceiro acessando reserva de outro parceiro |
| 404 | `recurso-inexistente` | Hotel ou reserva que não existe **para aquele parceiro** |
| 409 | `sem-disponibilidade` | Alguma noite sem unidade livre |
| 409 | `requisicao-em-andamento` | Mesma `Idempotency-Key` ainda em processamento |
| 410 | `versao-desligada` | Versão da API após a data de `Sunset` |
| 412 | `versao-desatualizada` | `If-Match` diferente da versão atual |
| 422 | `minimo-de-noites` | RN04 |
| 422 | `chave-reutilizada` | Mesma `Idempotency-Key` com corpo diferente |
| 422 | `alteracao-nao-permitida` | Tentativa de mudar datas ou tipo (RN07) |
| 428 | `precondicao-obrigatoria` | `PATCH` sem `If-Match` |
| 429 | (gateway) | Limite do plano |
| 503 | `indisponivel-temporariamente` | Manutenção, com `Retry-After` |

**Reserva de outro parceiro responde 404, e não 403.** Responder 403 confirmaria que o código existe, o que ajuda quem tenta adivinhar códigos. O 403 fica para os casos em que o recurso é público, mas a ação não é permitida.

---

## 19. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01, e com o **OWASP API Security Top 10**, específico para APIs.

| Risco (OWASP API Security) | Como aparece na Hospeda | Tratamento |
|---|---|---|
| **API1: Broken Object Level Authorization** | Parceiro troca o código na URL e lê a reserva de outro | Toda consulta filtra por `parceiro_id` do consumidor identificado pelo gateway. Resposta 404 |
| **API2: Broken Authentication** | Chave vazada | Chaves por parceiro, rotacionáveis no portal. O gateway aceita duas chaves por parceiro durante a troca |
| **API3: Broken Object Property Level Authorization** | Parceiro altera `total` ou `status` num `PATCH` | O DTO de alteração só tem os campos de hóspede. Campos desconhecidos no `PATCH` geram 400 |
| **API4: Unrestricted Resource Consumption** | Consultas sem fim, períodos enormes | Limite por plano, cota diária, período máximo de 30 noites na disponibilidade, `limite` máximo de 100 por página |
| **API5: Broken Function Level Authorization** | Parceiro chama rotas de gestão do hotel | Rotas `/v1/gestao/**` em outro grupo de consumidores do gateway, só para hotéis |
| **API6: Unrestricted Access to Sensitive Business Flows** | Robô reservando e cancelando para bloquear estoque | Taxa de cancelamento por parceiro monitorada. Alerta acima de 30% num dia |
| **API7: Server Side Request Forgery** | URL de webhook apontando para a rede interna | URLs de webhook só `https`, e o despachante recusa endereços privados e de *loopback* depois de resolver o DNS |
| **API8: Security Misconfiguration** | Porta da aplicação acessível sem gateway | A aplicação não publica porta no host. Só o gateway é exposto |
| **API9: Improper Inventory Management** | Versão antiga esquecida e sem correções | Política de `Sunset` e inventário de versões e consumidores no portal |
| **API10: Unsafe Consumption of APIs** | — | A Hospeda não consome APIs de terceiros no MVP |
| **Dados pessoais (LGPD)** | Nome, e-mail e telefone de hóspedes | Cifrados no banco. Nunca em URL nem em log. Apagados 2 anos depois do check-out |

---

## 20. Estratégia de testes

### 20.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Tarifa, mínimo de noites, política de cancelamento | JUnit puro |
| Controller | Códigos HTTP, cabeçalhos, *Problem Details* | `@WebMvcTest` |
| **Contrato** | OpenAPI do código igual ao revisado | Teste que compara os dois documentos |
| **Compatibilidade** | Nova versão do contrato contra a anterior | Ferramenta de *diff* de OpenAPI (openapi-diff, Apache 2.0) no build |
| Integração | Estoque atômico, idempotência, ETag | Testcontainers com PostgreSQL |
| Gateway | Chave, limite, rotas | Compose com APISIX, chamadas reais |
| Carga | Disputa pelo último quarto | k6 (AGPL, gratuito) com 1.000 requisições simultâneas |

### 20.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Suíte, 27 a 30/05 | subtotal 2.340,00, taxa 234,00, total 2.574,00 |
| T02 | Standard, 26 a 30/05 | 1.580,00 + 158,00 = 1.738,00 |
| T03 | Standard, 28 a 30/05 | 422 `minimo-de-noites` |
| T04 | Estadia de 01 a 03/06 (fora do feriado) | aceita com 2 noites |
| T05 | 1.000 reservas simultâneas para 1 unidade | 1 × 201, 999 × 409 |
| T06 | Mesma `Idempotency-Key` 3 vezes | 1 reserva, 3 respostas iguais, 2 com `Idempotent-Replayed` |
| T07 | Mesma chave, corpo diferente | 422 |
| T08 | `POST /reservas` sem chave | 400 |
| T09 | `GET` disponibilidade com `If-None-Match` igual | 304 |
| T10 | `PATCH` com `If-Match` antigo | 412 |
| T11 | `PATCH` sem `If-Match` | 428 |
| T12 | `PATCH` mudando a data de chegada | 422 |
| T13 | Cancelar em 15/05 (chegada 27/05) | multa 0,00 |
| T14 | Cancelar em 24/05 a suíte | multa 858,00 |
| T15 | Link `cancelamento` numa reserva cancelada | ausente |
| T16 | Parceiro A lê reserva do parceiro B | 404 |
| T17 | Parceiro chama `/v1/gestao/...` | 403 no gateway |
| T18 | 90 requisições em 1 min no plano Básico | 30 respostas 429 com `Retry-After` |
| T19 | Webhook com parceiro fora do ar | 6 tentativas com espera crescente, depois `DESISTIDA` e e-mail |
| T20 | URL de webhook `https://10.0.0.5/...` | recusada |
| T21 | Campo removido do contrato sem mudar `/v1` | build falha no teste de compatibilidade |
| T22 | Resposta da `/v1` depois da data de `Sunset` | 410 |

---

## 21. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

### 21.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `apisix` | `apache/apisix:3.11.0-debian` | **9080** | Gateway: única entrada da API |
| `api` | build local | não | API Hospeda (só acessível pelo gateway) |
| `postgres` | `postgres:16-alpine` | não | Banco |
| `parceiro-webhook` | `wiremock/wiremock:3.9.1` | **8089** | Finge ser o sistema do parceiro e guarda os webhooks recebidos |
| `prometheus` | `prom/prometheus:v3.0.1` | **9090** | Métricas do gateway e da API |
| `mailpit` | `axllent/mailpit:v1.21` | **8025** | E-mails de aviso aos parceiros |

A documentação (Swagger UI do springdoc) é servida pela própria API e publicada **pelo gateway** em `http://localhost:9080/docs`, sem chave.

### 21.2 `docker-compose.yml`

```yaml
name: hospeda

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: hospeda
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d hospeda"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  api:
    build: .
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://postgres:5432/hospeda
      DB_USER: ${DB_USER}
      DB_PASSWORD: ${DB_PASSWORD}
      CHAVE_CIFRA_DADOS: ${CHAVE_CIFRA_DADOS}
      SMTP_HOST: mailpit
      SMTP_PORT: "1025"
    depends_on:
      postgres: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 12
      start_period: 40s
    restart: unless-stopped
    networks: [interna]

  apisix:
    image: apache/apisix:3.11.0-debian
    environment:
      CHAVE_VIAJE_MINAS: ${CHAVE_VIAJE_MINAS}
      CHAVE_RESERVA_JA: ${CHAVE_RESERVA_JA}
      CHAVE_ROTA_TURISMO: ${CHAVE_ROTA_TURISMO}
      CHAVE_POUSADA_SERRA: ${CHAVE_POUSADA_SERRA}
      CHAVE_OPERACAO: ${CHAVE_OPERACAO}
    volumes:
      - ./docker/apisix/config.yaml:/usr/local/apisix/conf/config.yaml:ro
      - ./docker/apisix/apisix.yaml:/usr/local/apisix/conf/apisix.yaml:ro
    depends_on:
      api: { condition: service_healthy }
    ports:
      - "9080:9080"
    networks: [interna, publica]

  parceiro-webhook:
    image: wiremock/wiremock:3.9.1
    command: ["--disable-banner"]
    volumes:
      - ./docker/wiremock:/home/wiremock:ro
    ports:
      - "8089:8080"
    networks: [interna, publica]

  prometheus:
    image: prom/prometheus:v3.0.1
    volumes:
      - ./docker/prometheus/prometheus.yml:/etc/prometheus/prometheus.yml:ro
    ports:
      - "9090:9090"
    networks: [interna]

  mailpit:
    image: axllent/mailpit:v1.21
    ports:
      - "8025:8025"
    networks: [interna]

volumes:
  pg-dados:

networks:
  interna:
  publica:
```

**Duas redes:** a `interna` liga gateway, API, banco e ferramentas. A `publica` representa o mundo de fora. A API **não publica porta** e só está na rede interna, então só se chega a ela pelo gateway (API8 da seção 19).

**O receptor de webhooks** (`parceiro-webhook`) finge ser o sistema de um parceiro. Para a API conseguir entregar os avisos a ele, o receptor está nas duas redes. Como ele tem um nome interno, e a proteção contra SSRF da seção 19 recusaria esse endereço, o perfil `docker` libera **só esse nome** com a propriedade `hospeda.webhooks.hosts-liberados: parceiro-webhook`. Em produção essa lista fica vazia, e só URLs `https` públicas são aceitas.

### 21.3 Gateway: `docker/apisix/config.yaml`

```yaml
deployment:
  role: data_plane
  role_data_plane:
    config_provider: yaml

apisix:
  node_listen: 9080

nginx_config:
  envs:                       # variáveis lidas na configuração declarativa
    - CHAVE_VIAJE_MINAS
    - CHAVE_RESERVA_JA
    - CHAVE_ROTA_TURISMO
    - CHAVE_POUSADA_SERRA
    - CHAVE_OPERACAO

plugin_attr:
  prometheus:
    export_addr:
      ip: 0.0.0.0
      port: 9091
```

### 21.4 Gateway: `docker/apisix/apisix.yaml` (configuração declarativa)

```yaml
consumer_groups:
  - id: basico
    plugins:
      limit-count: { count: 60, time_window: 60, rejected_code: 429, key_type: var, key: consumer_name, show_limit_quota_header: true }
  - id: profissional
    plugins:
      limit-count: { count: 600, time_window: 60, rejected_code: 429, key_type: var, key: consumer_name, show_limit_quota_header: true }
  - id: hotel
    plugins:
      limit-count: { count: 300, time_window: 60, rejected_code: 429, key_type: var, key: consumer_name, show_limit_quota_header: true }

consumers:
  - username: viaje_minas
    group_id: basico
    plugins:
      key-auth: { key: "${{CHAVE_VIAJE_MINAS}}" }
  - username: reserva_ja
    group_id: basico
    plugins:
      key-auth: { key: "${{CHAVE_RESERVA_JA}}" }
  - username: rota_turismo
    group_id: profissional
    plugins:
      key-auth: { key: "${{CHAVE_ROTA_TURISMO}}" }
  - username: pousada_serra
    group_id: hotel
    plugins:
      key-auth: { key: "${{CHAVE_POUSADA_SERRA}}" }

upstreams:
  - id: api-hospeda
    nodes: { "api:8080": 1 }
    timeout: { connect: 2, send: 5, read: 5 }

routes:
  - id: gestao-hoteis
    uri: /v1/gestao/*
    priority: 10                 # avaliada antes da rota geral /v1/*
    upstream_id: api-hospeda
    plugins:
      key-auth: {}
      consumer-restriction: { whitelist: [pousada_serra], rejected_code: 403 }
      request-id: { header_name: X-Request-Id }
      prometheus: {}
  - id: parceiros-v1
    uri: /v1/*
    upstream_id: api-hospeda
    plugins:
      key-auth: {}
      request-id: { header_name: X-Request-Id }
      prometheus: {}
      cors: { allow_origins: "**", allow_methods: "GET,POST,PATCH,DELETE" }
  - id: documentacao
    uris: [/docs, /docs/*, /v3/api-docs, /v3/api-docs/*]
    upstream_id: api-hospeda
#END
```

O `#END` no fim é exigido pelo APISIX em modo autônomo. As chaves vêm de variáveis de ambiente (`${{...}}`), definidas no `.env`, e não ficam no arquivo. O plugin `key-auth` remove a chave antes de encaminhar e acrescenta `X-Consumer-Username` com o nome do parceiro.

### 21.5 `.env.exemplo`

```dotenv
DB_USER=hospeda
DB_PASSWORD=troque-esta-senha
CHAVE_CIFRA_DADOS=troque-por-uma-chave-de-32-bytes-em-base64
CHAVE_VIAJE_MINAS=chave-teste-viaje-minas
CHAVE_RESERVA_JA=chave-teste-reserva-ja
CHAVE_ROTA_TURISMO=chave-teste-rota-turismo
CHAVE_POUSADA_SERRA=chave-teste-pousada-serra
CHAVE_OPERACAO=chave-teste-operacao
RELOGIO_INICIO=2027-05-10T14:00:00-03:00
```

Na rota de gestão, só o consumidor da pousada passa. Um parceiro com chave válida recebe **403 no próprio gateway** (T17). Num cenário com muitos hotéis, a lista de permitidos daria lugar a uma checagem por grupo de consumidores.

### 21.6 Roteiro de teste depois de subir

Os dados de exemplo criam a Pousada Serra de São José, os três tipos de quarto, as tarifas e a regra de mínimo de noites, e já vendem uma das duas suítes no feriado.

```bash
# 1. documentação
#    http://localhost:9080/docs

# 2. sem chave: o gateway recusa
curl -i localhost:9080/v1/hoteis                                     # 401

# 3. disponibilidade e cache condicional
curl -i "localhost:9080/v1/hoteis/pousada-serra-sao-jose/disponibilidade?chegada=2027-05-27&saida=2027-05-30&adultos=2" \
     -H "apikey: chave-teste-viaje-minas"                            # 200 + ETag
curl -i "...mesma URL..." -H "apikey: chave-teste-viaje-minas" -H 'If-None-Match: "<etag>"'   # 304

# 4. a última suíte, duas agências ao mesmo tempo
./scripts/disputa-ultima-suite.sh                                    # um 201, um 409

# 5. idempotência: a mesma reserva 3 vezes
K=$(uuidgen); for i in 1 2 3; do
  curl -s -o /dev/null -w "%{http_code} " -X POST localhost:9080/v1/reservas \
    -H "apikey: chave-teste-viaje-minas" -H "Idempotency-Key: $K" \
    -H "Content-Type: application/json" -d @scripts/exemplos/reserva-standard.json
done                                                                 # 201 201 201 (uma reserva)

# 6. limite do plano
for i in $(seq 1 90); do curl -s -o /dev/null -w "%{http_code}\n" \
  -H "apikey: chave-teste-reserva-ja" "localhost:9080/v1/hoteis"; done | sort | uniq -c
#   60 200
#   30 429

# 7. webhooks recebidos pelo "parceiro"
curl -s localhost:8089/__admin/requests | jq '.requests[].request.headers["Hospeda-Evento"]'

# 8. métricas por parceiro
#    http://localhost:9090  →  apisix_http_status{consumer="reserva_ja",code="429"}
```

---

## 22. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Contrato OpenAPI revisado e guia de estilo | Revisão com os parceiros piloto |
| 2 | Domínio: tarifa, mínimo de noites, cancelamento | T01–T04, T13, T14 verdes |
| 3 | Estoque atômico | T05 verde |
| 4 | Controllers, *Problem Details*, links | Contrato do código igual ao revisado |
| 5 | Idempotência | T06–T08 verdes |
| 6 | ETag, cache condicional | T09–T12 verdes |
| 7 | Escopo por parceiro | T16 verde |
| 8 | Gateway APISIX, planos e métricas | T17 e T18 verdes |
| 9 | Webhooks com outbox, disjuntor e assinatura | T19 e T20 verdes |
| 10 | Compatibilidade e *Sunset* | T21 e T22 verdes |

---

## 23. Ponte para os próximos protocolos

| Próximo | O que ele resolve melhor que o REST da Hospeda |
|---|---|
| **14: RPC (gRPC)** | Comunicação **interna**, entre serviços, com contrato binário fortemente tipado, alto desempenho e *streaming*. Por exemplo, a sincronização do estoque com o sistema interno do hotel |
| **15: GraphQL** | Um app próprio com telas ricas, que precisa juntar hotel, quartos, fotos, avaliações e disponibilidade numa chamada só, escolhendo os campos |
| **16: WebSocket** | Comunicação **em tempo real nos dois sentidos**, como o painel da recepção vendo reservas chegarem na hora, sem consultar de tempos em tempos |

---

## 24. Glossário

| Termo | Significado |
|---|---|
| API de parceiros | API oferecida a empresas com contrato, chave e plano |
| Gateway de API | Ponto de entrada que autentica, limita, roteia e mede as chamadas |
| Gerenciador de canais | Sistema que distribui estoque e tarifas de um hotel para vários canais de venda |
| *Overbooking* | Vender mais unidades do que existem |
| Recurso | Coisa identificada por uma URI, manipulada por representações |
| Idempotente | Operação que, repetida, produz o mesmo efeito que uma vez só |
| `Idempotency-Key` | Cabeçalho com que o cliente identifica uma operação para que repetições não a dupliquem |
| ETag | Identificador da versão de uma representação |
| Requisição condicional | Requisição com `If-Match` ou `If-None-Match`, que só tem efeito se a versão bater |
| Webhook | Chamada HTTP que o servidor faz ao cliente para avisar um evento |
| Outbox | Tabela onde o aviso é gravado junto com o dado, para ser enviado depois com segurança |
| *Sunset* | Data em que uma versão da API será desligada |
| *Problem Details* | Formato padrão de erro em APIs HTTP (RFC 9457) |
| Modelo de maturidade de Richardson | Escala de 0 a 3 de aderência ao REST: recursos, verbos e hipermídia |
| Contrato primeiro (*design-first*) | Escrever e revisar o contrato da API antes de implementar |

---

## 25. Referências

**Bibliografia do Módulo 02 (Unidade 3)**

- GOUGH, J.; BRYANT, D.; AUBURN, M. *Mastering API Architecture*, capítulos 1 a 3 (estilos e tipos de API, gateways, plataformas, arquitetura de referência).
- MASSE, M. *REST API Design Rulebook*, capítulos 1 a 3 (URIs, métodos, códigos, representações).
- JIN, B.; SAHNI, S.; SHEVAT, A. *Designing Web APIs*, capítulos 2, 3 e 6 (API como produto, experiência do desenvolvedor, escalabilidade e limites).
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- FIELDING, R. *Architectural Styles and the Design of Network-based Software Architectures* (2000), capítulo 5 (REST).

**Normas e documentação**

- RFC 9110, *HTTP Semantics* (métodos, códigos, requisições condicionais): https://www.rfc-editor.org/rfc/rfc9110
- RFC 9111, *HTTP Caching*: https://www.rfc-editor.org/rfc/rfc9111
- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- RFC 8594, *The Sunset HTTP Header Field*: https://www.rfc-editor.org/rfc/rfc8594
- IETF, rascunho do cabeçalho `Idempotency-Key`: https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/
- OpenAPI 3.1: https://spec.openapis.org/oas/v3.1.0
- Apache APISIX: https://apisix.apache.org/docs/
- springdoc-openapi: https://springdoc.org/
- OWASP API Security Top 10 (2023): https://owasp.org/API-Security/

---

## 26. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem o PostgreSQL com Testcontainers, na mesma imagem do Compose). O Maven vem pelo *wrapper*.

```bash
./mvnw verify          # 84 testes: unitários, controller, contrato, compatibilidade, integração e arquitetura
cp .env.exemplo .env   # depois troque a senha e gere a chave: openssl rand -base64 32
docker compose up --build
./scripts/roteiro.sh   # o roteiro da seção 21.6 e o exemplo da seção 17, com o esperado ao lado do obtido
```

| Endereço | O quê |
|---|---|
| `http://localhost:9080/v1/...` | API, sempre pelo gateway, com o cabeçalho `apikey` |
| `http://localhost:9080/docs` | Swagger UI, sem chave, com o contrato revisado e o gerado do código |
| `http://localhost:9080/openapi/hospeda-v1.yaml` | Contrato revisado (OpenAPI 3.1); a versão publicada anterior e o *changelog* estão em `openapi/` |
| `http://localhost:9080/v1/publico/hoteis/pousada-serra-sao-jose` | Vitrine pública, sem chave e sem preço |
| `http://localhost:8089/__admin/requests` | Webhooks recebidos pelo "parceiro" (WireMock) |
| `http://localhost:9090` | Prometheus: métricas do gateway (`apisix_*`) e da API (`hospeda_*`), e alertas |
| `http://localhost:8025` | Mailpit: aviso de webhook abandonado |

A API e o banco não publicam porta no host. O roteiro reserva a última suíte do feriado, então rode-o com o banco vazio (`docker compose down -v` antes de subir de novo) e espere um minuto entre duas execuções, para a cota da Reserva Já zerar.

| Consumidor no gateway | Parceiro na API | Grupo (plano) | Usa para |
|---|---|---|---|
| `viaje_minas` | `viaje-minas` | `basico` (60/min) | Agência do exemplo |
| `reserva_ja` | `reserva-ja` | `basico` (60/min) | Site de reservas; estoura o plano no passo 10 |
| `rota_turismo` | `rota-turismo` | `profissional` (600/min) | A outra agência na disputa pela suíte |
| `pousada_serra` | `pousada-serra` | `hotel` (300/min) | Única que passa em `/v1/gestao/*` |
| `operacao` | `operacao` | sem limite | `/admin/*`: relógio e tarefas diárias sob demanda |

O relógio da aplicação começa em `RELOGIO_INICIO` (no exemplo, 10/05/2027 às 14:00) e anda normalmente; no perfil `docker`, `POST /admin/relogio` com `{"agora": "2027-05-24T10:00:00-03:00"}` muda a data. As tarefas rodam sozinhas e também sob demanda:

| *Endpoint* | Tarefa |
|---|---|
| `POST /admin/tarefas/no-show` | Reservas confirmadas cuja chegada passou sem *check-in* viram `NO_SHOW`, com multa do total |
| `POST /admin/tarefas/webhooks` | Uma rodada do despachante de webhooks (normalmente a cada segundo) |
| `POST /admin/tarefas/lgpd` | Apaga os dados do hóspede 2 anos depois do *check-out* e as chaves de idempotência vencidas |

| Variável | Para quê |
|---|---|
| `DB_USER`, `DB_PASSWORD` | Usuário do PostgreSQL |
| `CHAVE_CIFRA_DADOS` | Chave AES-256 (base64) dos dados do hóspede e dos segredos dos webhooks |
| `CHAVE_VIAJE_MINAS`, `CHAVE_RESERVA_JA`, `CHAVE_ROTA_TURISMO`, `CHAVE_POUSADA_SERRA`, `CHAVE_OPERACAO` | Chaves de API conferidas pelo gateway |
| `RELOGIO_INICIO` | Instante em que o relógio começa; vazio usa o relógio real |

A carga da seção 20.1 (T05 com k6, 1.000 reservas simultâneas para a última unidade) roda contra a API na rede interna, como o gateway faz, porque pelo gateway os limites dos planos responderiam 429 antes de o banco ser testado:

```bash
docker run --rm -i --network hospeda_interna -e NOITE=2027-06-14 grafana/k6:0.55.0 run - \
  < scripts/carga/disputa-ultima-suite.js      # reservas_criadas 1, reservas_sem_disponibilidade 999
```

Para rodar fora do Docker, suba só o banco e o Mailpit com as portas publicadas e use `./mvnw spring-boot:run` com as mesmas variáveis, mais `DB_URL`; sem o gateway, envie `X-Consumer-Username: viaje-minas` no lugar da chave.

## 27. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Persistência | `JdbcClient` com SQL escrito à mão, sem JPA; o estoque é consumido por um `UPDATE inventario SET vendidos = vendidos + 1 WHERE ... AND vendidos < total AND NOT vendas_fechadas`, e se menos linhas que noites forem afetadas a transação é desfeita (409) | É o mecanismo da seção 10, sem travas no código Java; um `CHECK (vendidos <= total)` no banco é a última defesa |
| Idempotência | A chave é gravada numa transação própria antes do processamento (uma segunda chamada simultânea vê a chave e recebe 409 `requisicao-em-andamento` com `Retry-After: 1`); o processamento e a resposta são gravados numa segunda transação. Só respostas 2xx ficam guardadas: um erro libera a chave, e uma chave abandonada há mais de 1 minuto pode ser retomada | Reenviar depois de um 409 `sem-disponibilidade` ou de um 400 precisa tentar de novo, e não repetir o erro. O corpo é guardado como texto, para a repetição ser idêntica byte a byte |
| *Hash* do pedido | SHA-256 de método, caminho e JSON normalizado (chaves em ordem) | A mesma reserva com campos em outra ordem não é "corpo diferente" (T07) |
| ETag da reserva | `"v<versao>"`, com a versão incrementada a cada alteração; a disponibilidade usa `"d-"` mais 6 dígitos hexadecimais de um *hash* da resposta | A versão é a do bloqueio otimista do banco, então o 412 também protege contra a corrida entre ler e gravar |
| Hotel e reservas | O hotel lê e altera as reservas do próprio hotel por `/v1/reservas` (RN08), e só *check-in*, *check-out* e estoque ficam em `/v1/gestao` | A seção 17.6 mostra o hotel alterando a reserva pelo mesmo recurso que o parceiro |
| Hotel e operação criando reserva | 403 `fora-do-escopo` | Reserva pela API é coisa de canal; o hotel vende no balcão pelo próprio sistema |
| Tipos de problema a mais | `nao-autenticado` (401 da API, se o gateway não identificar o consumidor), `metodo-nao-suportado` (405), `midia-nao-suportada` (415), `capacidade-excedida`, `transicao-nao-permitida` e `url-nao-permitida` (422), `erro-interno` (500) | Toda resposta de erro da API sai em *Problem Details*, inclusive rota desconhecida (404 `recurso-inexistente`). Os 401 e 429 do gateway saem no formato do APISIX, como diz a seção 18 |
| Nomes de consumidor no APISIX | `viaje_minas`, `reserva_ja`, ...; o filtro da API troca `_` por `-` | O APISIX 3.11 só aceita letras, números e `_` no `username`, e a especificação usa hífen nos parceiros. O rótulo da métrica fica `consumer="reserva_ja"` |
| `APISIX_STAND_ALONE` | Fora do Compose; o modo autônomo vem do `config.yaml` | Com a variável, o *entrypoint* da imagem reescreve o `config.yaml`, que está montado só para leitura, e o contêiner não sobe |
| Sem gzip no gateway | A rota `/v1/*` não usa o plugin `gzip` | O nginx transforma o ETag forte em fraco (`W/"v1"`) quando comprime, e o `If-Match` compara de forma forte: um cliente que devolvesse o ETag recebido levaria 412 para sempre. As respostas são pequenas |
| `Retry-After` no 429 | `response-rewrite` na rota `/v1/*` copia `X-RateLimit-Reset` para `Retry-After` | O `limit-count` não envia `Retry-After`, e o T18 pede o cabeçalho |
| Vitrine pública e documentação | Rotas sem `key-auth`, com `proxy-rewrite` removendo `X-Consumer-Username`; a vitrine tem limite de 120/min por IP | Sem isso, quem chamasse a rota pública poderia forjar o cabeçalho de consumidor |
| Operação | Consumidor `operacao` no gateway e rotas `/admin/*` restritas a ele | O relógio de demonstração e as tarefas sob demanda não podem ficar abertos |
| Cota diária e *sandbox* | Não implementados | O APISIX aplica um `limit-count` por conjunto de plugins (o do grupo); a cota diária pediria uma segunda instância do plugin ou outro gateway. O *sandbox* é um ambiente, não código |
| Tentativas de webhook | 1 entrega e 6 novas tentativas (1 min, 5 min, 30 min, 2 h, 12 h, 24 h), depois `DESISTIDA` e e-mail ao contato técnico | São as esperas da seção 12; o T19 conta as 6 novas tentativas |
| Disjuntor dos webhooks | 10 falhas seguidas numa URL suspendem as entregas dela por 10 minutos, sem gastar tentativas | Um parceiro fora do ar não esgota as tentativas de todas as entregas de uma vez |
| *Bulkhead* dos webhooks | O despachante usa um *pool* próprio de 2 conexões e *timeouts* de 2 s e 5 s | Um parceiro lento não tira conexões das reservas |
| Corpo do webhook | Evento, código da reserva, status, datas, tipo, total e multa; sem nome, e-mail ou telefone do hóspede | O parceiro consulta a reserva se precisar; dado pessoal fora da fila e dos logs |
| Dados de exemplo | Suíte e duas Superiores já vendidas no feriado, mais um segundo hotel (`pousada-largo-do-rosario`, Ouro Preto) | A seção 17.4 sugere "2 Superiores livres" como alternativa; o segundo hotel testa o isolamento entre hotéis |
| *No-show* | Multa do total da reserva, gravada em `reserva.multa_no_show` | A política de cancelamento não diz nada sobre quem não aparece; o total é a regra mais comum do mercado |
| Servidores do contrato | `/v1` (este ambiente, pelo gateway) antes de `https://api.hospeda.exemplo/v1` | O "Try it out" do Swagger UI em `/docs` chama a própria stack, e não o endereço de produção |
| Contrato e código | O teste compara operações e parâmetros do OpenAPI gerado (springdoc) com o contrato revisado, e não o documento inteiro | Os dois documentos nunca seriam iguais byte a byte (descrições, exemplos); o que quebra o parceiro é operação ou parâmetro diferente |
| Compatibilidade | `openapi-diff` (Apache 2.0) no teste, comparando `openapi/hospeda-v1.yaml` (1.4.0) com `openapi/publicadas/hospeda-v1-1.3.0.yaml`; o T21 remove `total` da reserva e confere que o *diff* acusa quebra | A versão 1.4.0 acrescenta a vitrine pública e `cancelamentoGratisAte`, mudanças compatíveis |
| Cifra | AES-256-GCM, com IV aleatório por valor, para nome, e-mail, telefone e observações do hóspede e para o segredo dos webhooks | A seção 19 pede dados pessoais cifrados; o segredo do webhook precisa ser recuperável para assinar |
| Carga (k6) | Script em `scripts/carga`, rodado por `docker run grafana/k6` contra a API na rede interna | O k6 não entra no Compose padrão, e pelo gateway os limites dos planos atrapalhariam o teste |
