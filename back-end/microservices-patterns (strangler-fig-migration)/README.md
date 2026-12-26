# Balcão: a migração de uma rede de farmácias (padrões de microsserviços)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 4 – Arquiteturas de Serviços**
> Primeiro backend da Unidade 4. Cobre **padrões arquiteturais de microsserviços**, **gestão descentralizada de dados** e **governança técnica descentralizada**. O domínio segue as grandes redes de farmácias do mercado brasileiro, como Drogasil e Pague Menos, que vendem pelo app com retirada na loja. O nome "Balcão", a rede, as lojas, as pessoas, os produtos e os preços deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21 e Kotlin com Spring Boot, PostgreSQL, OpenSearch, Redis, Apache Kafka, Debezium, Apache APISIX, Resilience4j, Pact, OpenTelemetry, Jaeger, WireMock e Docker Compose.

**Status:** implementado. As etapas 1 a 9 do [plano](#23-plano-de-implementação) estão concluídas, com 174 testes verdes cobrindo os casos T01 a T22 junto com o roteiro de ponta a ponta. Os serviços rodam contra PostgreSQL, OpenSearch, Redis e Kafka de verdade (Testcontainers), o CDC é testado com o Debezium e os mesmos conectores do Compose, e os contratos Pact são verificados no build de cada provedor. O exemplo da seção 18 foi reproduzido inteiro no Compose, com o PBM fora, a volta do desconto na retirada e um rastreamento só. Para rodar, veja [Como rodar](#27-como-rodar). Onde a implementação difere da especificação, ou onde ela era omissa, está em [Decisões de implementação](#28-decisões-de-implementação).

> **Aviso regulatório:** as regras sobre medicamentos controlados e antimicrobianos deste documento são **simplificações didáticas** inspiradas na Portaria SVS/MS 344/1998 e nas normas da Anvisa sobre dispensação e venda remota. Uma implementação real precisa de validação regulatória e de um farmacêutico responsável.

---

## English

**Balcão** shows how to migrate a pharmacy chain from a 12-year-old monolith to microservices without stopping the stores. Product search, stock availability and "buy in the app, pick up in 1 hour" move to new services step by step, while the monolith keeps running.

**Tech stack:** Java 21, Kotlin, Spring Boot, PostgreSQL, OpenSearch, Redis, Apache Kafka, Debezium, Apache APISIX, Resilience4j, Pact, OpenTelemetry, Jaeger, WireMock, Docker Compose.

### Highlights

- **Gradual traffic shift (Strangler Fig):** the gateway sends a percentage of customers to the new services, and each customer always stays on the same side.
- **Change data capture:** Debezium streams stock changes from the old database, and they reach the new API in less than 2 seconds in the integration test.
- **Anti-corruption layer** checked against 2,400 products recorded from the monolith.
- **Pickup order saga** with a transactional outbox and compensation at every step.
- **Resilient discounts:** if the external discount program is down, the order continues with a fallback.
- **Contract tests with Pact** and 174 automated tests in total.

The pharmacy chain is fictional, and the rules for controlled medicines are simplified.

### How to run

Requires JDK 21 and Docker with about 8 GB of free memory.

```bash
./mvnw verify                    # all tests
cp .env.exemplo .env
docker compose up --build -d
./scripts/roteiro.sh             # end-to-end walkthrough
```

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [O ponto de partida: o monólito](#2-o-ponto-de-partida-o-monólito)
3. [Atores](#3-atores)
4. [Escopo do MVP](#4-escopo-do-mvp)
5. [Requisitos funcionais](#5-requisitos-funcionais)
6. [Regras de negócio](#6-regras-de-negócio)
7. [Os padrões, um a um](#7-os-padrões-um-a-um)
8. [O plano de migração: a figueira estranguladora](#8-o-plano-de-migração-a-figueira-estranguladora)
9. [Visão arquitetural da solução](#9-visão-arquitetural-da-solução)
10. [Gestão descentralizada de dados](#10-gestão-descentralizada-de-dados)
11. [A saga do "retire em 1 hora"](#11-a-saga-do-retire-em-1-hora)
12. [Resiliência](#12-resiliência)
13. [Governança técnica descentralizada](#13-governança-técnica-descentralizada)
14. [Atributos de qualidade](#14-atributos-de-qualidade)
15. [ADRs](#15-adrs)
16. [Estrutura de repositório](#16-estrutura-de-repositório)
17. [Ciclos de vida](#17-ciclos-de-vida)
18. [Exemplo completo: Dia do Consumidor em Fortaleza](#18-exemplo-completo-dia-do-consumidor-em-fortaleza)
19. [Tratamento de erros](#19-tratamento-de-erros)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para os próximos backends](#24-ponte-para-os-próximos-backends)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

A rede **Balcão** tem 86 lojas no Ceará, no Rio Grande do Norte e na Paraíba. Há 12 anos, um único sistema faz tudo: caixa das lojas, estoque, cadastro de produtos, preços, promoções, convênios e, há 4 anos, o site e o app.

O que está doendo:

| Sintoma | Causa |
|---|---|
| Em dia de campanha, o **caixa das lojas fica lento** | O site e o app consultam o mesmo banco que o caixa usa |
| A busca do app é ruim ("dipirona" não acha "Dipirona Sódica") | A busca é um `LIKE` no banco relacional |
| "Disponível na loja" mostra produto que já acabou | O app lê o estoque com até 15 minutos de atraso, por uma réplica noturna mais uma tarefa periódica |
| Uma mudança na tela do app leva 3 semanas | Todo deploy é do sistema inteiro, numa janela de madrugada, uma vez por quinzena |
| Quando o serviço de desconto dos laboratórios (PBM) cai, **o caixa trava** | A chamada é síncrona, sem tempo limite, dentro da transação da venda |

O negócio quer fortalecer o **"compre pelo app e retire na loja em 1 hora"**, que cresce 8% ao mês. A rede **não pode parar** as lojas para reescrever o sistema.

### 1.2 Proposta

Migrar **aos poucos**, começando pelo que mais dói e menos arrisca, com o monólito funcionando o tempo todo. A cada etapa, um pedaço sai do monólito para um serviço próprio, com banco próprio, deploy próprio e time próprio. O monólito encolhe até sobrar só o que não vale a pena tirar.

### 1.3 O que vem do mercado

| Funcionalidade comum em redes de farmácias | No Balcão (MVP) |
|---|---|
| Busca de produtos por nome, princípio ativo e sintoma | Sim (OpenSearch) |
| Disponibilidade por loja próxima | Sim |
| Compre pelo app e retire na loja | Sim, com prazo de 1 hora |
| Desconto de programa de laboratório (PBM) | Sim (PBM simulado) |
| Medicamento com retenção de receita | Sim, com regras próprias |
| Programa de fidelidade com CPF | Não (fica no monólito nesta fase) |
| Entrega em casa | Não |
| Caixa (PDV) e emissão fiscal | Continuam no monólito (seção 8) |

---

## 2. O ponto de partida: o monólito

### 2.1 Como ele é hoje

```mermaid
flowchart LR
    pdv([Caixas das 86 lojas])
    app([App e site])
    adm([Retaguarda])

    subgraph mono ["Monólito Balcão (Java 8, Spring 3, um único deploy)"]
        m1[PDV e fiscal]
        m2[Estoque]
        m3[Catálogo e preços]
        m4[Promoções e convênios]
        m5[Pedidos do app]
        m6[Integração PBM]
    end

    db[("Banco único<br/>412 tabelas")]
    pbm["PBM dos laboratórios"]

    pdv & app & adm --> mono
    mono --> db
    m6 --> pbm
```

### 2.2 O que se aprende antes de mexer

Antes da primeira linha de código novo, o time levantou:

| Pergunta | Resposta |
|---|---|
| Quais tabelas cada módulo **escreve**? | `PRODUTO` e `PRECO`: retaguarda. `ESTOQUE_LOJA`: PDV e recebimento de mercadoria. `PEDIDO_WEB`: só o app |
| Quais tabelas cada módulo **lê**? | Todo mundo lê `PRODUTO`. O app lê `ESTOQUE_LOJA` e `PRECO` |
| O que tem mais mudança pedida? | App, busca e promoções |
| O que tem mais risco? | PDV e fiscal (para a loja, perde venda e tem multa) |
| Onde estão as regras escondidas? | Coluna `TP_CONTROLE` em `PRODUTO` (`N`, `A`, `C`) que decide, em 37 lugares do código, se o produto exige receita |

Essa última linha importa: ao tirar o catálogo do monólito, **a regra da receita precisa ir junto**, mesmo sem estar escrita em lugar nenhum além do código antigo. É o que a **camada anticorrupção** resolve (seção 7.2).

---

## 3. Atores

| Ator | Canal | Responsabilidades |
|---|---|---|
| **Cliente** | App e site | Busca, compra, retira na loja |
| **Balconista** | Tablet da loja | Separa os pedidos do app |
| **Farmacêutico** | Tablet da loja | Confere receita na retirada de produtos que exigem |
| **Operador de caixa** | PDV (monólito) | Vende no balcão. Não muda nada para ele |
| **Retaguarda** | Sistema do monólito | Cadastra produtos e preços |
| **PBM dos laboratórios** | Serviço externo | Autoriza descontos por CPF e produto |
| **Times de produto** | — | Cada um dono de um ou mais serviços |

---

## 4. Escopo do MVP

### 4.1 Dentro do escopo

- Gateway na frente do monólito, roteando aos poucos para os serviços novos
- Serviços novos: **Catálogo**, **Estoque**, **Pedidos**, **Pagamentos**, **Descontos** (em Kotlin), **Lojas** e o **BFF do app**
- *Change Data Capture* do banco do monólito com Debezium
- Saga coreografada do "retire em 1 hora"
- Modelo de leitura de disponibilidade por loja (CQRS)
- Resiliência na integração com o PBM
- Regras mínimas de governança, testes de contrato e rastreamento distribuído
- Docker Compose com um **monólito simulado** e o banco legado

### 4.2 Fora do escopo

| Item | Por quê |
|---|---|
| Tirar o PDV e o fiscal do monólito | Maior risco e menor ganho. Fica por último, se ficar (seção 8.3) |
| Kubernetes, malha de serviços, escala automática | Backend 18 (plataforma CNCF) |
| Telas | O repositório é só de backend |
| Entrega em casa | Outro fluxo logístico |

---

## 5. Requisitos funcionais

| ID | Requisito | Serviço |
|---|---|---|
| RF01 | Buscar produtos por nome, princípio ativo, marca e sintoma, tolerando erro de digitação | Catálogo |
| RF02 | Mostrar as lojas próximas com o produto disponível | Estoque (leitura) + Lojas |
| RF03 | Criar pedido para retirada | Pedidos |
| RF04 | Reservar estoque na loja escolhida | Estoque |
| RF05 | Calcular desconto do PBM | Descontos |
| RF06 | Pré-autorizar o pagamento e capturar na retirada | Pagamentos |
| RF07 | Enviar o pedido para separação na loja e controlar o prazo de 1 hora | Lojas |
| RF08 | Registrar a retirada, com conferência de receita quando exigida | Lojas |
| RF09 | Cancelar pedido não retirado e desfazer reserva e pagamento | Pedidos, Estoque, Pagamentos |
| RF10 | Uma chamada do app para montar a tela do produto | BFF |

---

## 6. Regras de negócio

### Produtos e receita

- **RN01: classificação.** Todo produto tem uma classe de dispensação: `LIVRE`, `RECEITA_SIMPLES`, `ANTIMICROBIANO` ou `CONTROLE_ESPECIAL`.
- **RN02: controle especial não é vendido pelo app.** Produtos de `CONTROLE_ESPECIAL` aparecem na busca com a informação de preço e disponibilidade, mas **sem botão de compra**: a venda é só no balcão.
- **RN03: antimicrobiano exige receita retida.** O pedido pode ser feito pelo app, mas o pagamento é **só na retirada**, depois que o farmacêutico confere e retém a receita.
- **RN04: receita simples.** Pode ser pago pelo app. O farmacêutico confere a receita na retirada. Se a receita não for apresentada, o item é retirado do pedido e o valor dele não é capturado.

### Estoque e disponibilidade

- **RN05: disponível para o app.** Disponível = estoque físico − reservas do app − **estoque de segurança de 1 unidade**. A unidade de segurança cobre a venda no balcão que ainda não chegou ao serviço novo (seção 10.4).
- **RN06: validade da reserva.** A reserva dura até a retirada, com prazo máximo de **3 dias** depois de o pedido ficar pronto.
- **RN07: raio de busca.** A disponibilidade mostra lojas num raio de **5 km**, das mais próximas para as mais distantes.

### Pedido e retirada

- **RN08: prazo de 1 hora.** Pedidos pagos até 21:00 ficam prontos em até **60 minutos**. Depois disso, no dia seguinte, a partir da abertura da loja.
- **RN09: pré-autorização.** O pagamento pelo app é **pré-autorizado** no valor do pedido e **capturado na retirada**, pelo valor final.
- **RN10: retirada.** Na retirada, a cliente apresenta o código do pedido e um documento. Quem retira pode ser outra pessoa, se indicada no pedido.

### Descontos (PBM)

- **RN11: desconto por CPF.** O PBM informa, por CPF e produto, se há desconto e de quanto. O desconto vale só para os produtos do programa do laboratório.
- **RN12: PBM fora do ar.** Se o PBM não responder, o pedido **segue sem o desconto**, marcado como **"desconto pendente"**. A pré-autorização é do valor cheio. Na retirada, o sistema tenta o PBM de novo: se der certo, captura o valor com desconto. Se não, captura o valor cheio, e a cliente é avisada **antes** de pagar.

---

## 7. Os padrões, um a um

A tabela resume os padrões e onde cada um aparece. As seções seguintes detalham.

| Padrão | Problema que resolve | No Balcão |
|---|---|---|
| **Figueira estranguladora** (*strangler fig*) | Trocar um sistema sem parar | Gateway roteia rota por rota (seção 8) |
| **Camada anticorrupção** | Não herdar o modelo do legado | Tradutores entre o banco do monólito e os modelos novos |
| ***Change Data Capture*** | Tirar dados do legado sem mexer no código dele | Debezium lê o log do banco do monólito |
| **Banco por serviço** | Serviços acoplados pelo banco | Cada serviço só acessa o seu banco (seção 10) |
| **Persistência poliglota** | Um banco não serve para tudo | PostgreSQL, OpenSearch, Redis |
| ***Transactional outbox*** | Gravar e publicar evento sem perder nenhum | Tabela `outbox` lida pelo Debezium |
| **Saga coreografada** | Transação entre vários serviços | Pedido, reserva, pagamento, separação (seção 11) |
| **CQRS** | Leitura com forma e volume diferentes da escrita | Disponibilidade por loja |
| **Composição de API** | Tela que precisa de dados de vários serviços | BFF do app |
| **BFF** (*Backend for Frontend*) | Cada cliente tem necessidades diferentes | Um BFF para o app |
| ***Circuit breaker***, ***bulkhead***, tempo limite, novas tentativas | Uma dependência lenta derruba todo mundo | Chamadas ao PBM (seção 12) |
| **Consumidor idempotente** | Eventos entregues mais de uma vez | Todos os consumidores Kafka |
| **Rastreamento distribuído** | Seguir uma requisição entre serviços | OpenTelemetry e Jaeger |
| **Testes de contrato orientados ao consumidor** | Quebrar um serviço ao mudar outro | Pact (seção 13) |

### 7.1 Figueira estranguladora

O nome vem de uma figueira que cresce em volta de uma árvore e, com os anos, a substitui. No software:

1. Coloca-se um **intermediário** (o gateway) na frente do sistema antigo. Nada muda para os clientes.
2. Uma funcionalidade é reescrita num serviço novo.
3. O gateway passa a mandar **aquela rota** para o serviço novo, às vezes só uma parte do tráfego no começo.
4. Quando o serviço novo está estável, o código antigo daquela funcionalidade é **desligado**.
5. Repete-se até o sistema antigo não ter mais o que fazer, ou só sobrar o que não compensa tirar.

O plano completo está na seção 8.

### 7.2 Camada anticorrupção

O banco do monólito tem nomes e códigos que só fazem sentido para quem o escreveu:

| No monólito | No serviço novo |
|---|---|
| `PRODUTO.TP_CONTROLE = 'N'` | `ClasseDispensacao.LIVRE` |
| `PRODUTO.TP_CONTROLE = 'A'` | `ClasseDispensacao.ANTIMICROBIANO` |
| `PRODUTO.TP_CONTROLE = 'C'` | `ClasseDispensacao.CONTROLE_ESPECIAL` |
| `PRODUTO.TP_CONTROLE = 'N'` com `FL_RECEITA = 'S'` | `ClasseDispensacao.RECEITA_SIMPLES` |
| `ESTOQUE_LOJA.QT_ATUAL` em **caixas** para alguns produtos e **unidades** para outros, conforme `PRODUTO.FL_FRACIONADO` | Sempre em **unidades de venda** |
| `PRECO.VL_PRECO` com 4 casas decimais | `Dinheiro` com 2 casas, arredondado para cima no centavo (regra da retaguarda) |

Cada serviço que consome dados do monólito tem um pacote `legado` com os **tradutores**, e o resto do serviço só vê o modelo novo. Quando o monólito sumir, só esse pacote muda.

A regra do `FL_RECEITA`, por exemplo, estava espalhada em 37 pontos do código antigo. Ela foi descoberta por testes de **caracterização**: o time gravou o comportamento do monólito para 2.400 produtos reais e escreveu o tradutor até ele dar o mesmo resultado em todos.

### 7.3 *Change Data Capture* (CDC)

O **Debezium** lê o **log de transações** do PostgreSQL do monólito (*write-ahead log*, por replicação lógica) e publica cada `INSERT`, `UPDATE` e `DELETE` como um evento no Kafka. Vantagens:

- **o código do monólito não muda** (ninguém quer mexer nele);
- cada mudança chega em cerca de **1 segundo**, em vez dos 15 minutos da réplica noturna;
- nada se perde: o Debezium guarda a posição no log e continua de onde parou depois de uma queda.

Custo: os eventos têm o **formato das tabelas antigas**, e por isso passam pela camada anticorrupção antes de virar modelo novo.

### 7.4 CQRS na disponibilidade

A pergunta "quais lojas a até 5 km têm este produto agora?" é a mais feita do app: cerca de **40 vezes** mais que a criação de pedidos. Ela junta estoque (que muda o tempo todo), reservas e localização das lojas.

O serviço Estoque tem **dois lados**:

| Lado | Banco | Faz |
|---|---|---|
| **Comandos** | PostgreSQL | Reservar, liberar, receber movimentos do monólito. Garante as regras (RN05, RN06) |
| **Consulta** | Redis | Uma chave por produto com o disponível de cada loja e as coordenadas, pronta para responder em milissegundos |

Cada mudança no lado dos comandos gera um evento interno que atualiza o lado da consulta. A consulta pode ficar **atrás por alguns milissegundos**, o que é aceitável para mostrar disponibilidade: a reserva, que é o que importa, é sempre validada no lado dos comandos.

---

## 8. O plano de migração: a figueira estranguladora

### 8.1 As etapas

A ordem segue um critério simples: **primeiro o que dá mais ganho com menos risco**. Leitura antes de escrita. App antes de loja.

| Etapa | O que muda | Rotas que saem do monólito | Risco | Como reverter |
|---|---|---|---|---|
| **0. Gateway** | APISIX na frente de tudo. Todas as rotas vão para o monólito | nenhuma | Muito baixo | Apontar o DNS de volta |
| **1. Observabilidade** | Rastreamento e métricas no gateway e no monólito (agente OpenTelemetry, sem mudar código) | nenhuma | Muito baixo | Desligar o agente |
| **2. Catálogo e busca** | Debezium publica `PRODUTO` e `PRECO`. O Catálogo indexa no OpenSearch | `GET /api/produtos/**`, `GET /api/busca` | Baixo (só leitura) | Gateway volta a rota ao monólito |
| **3. Disponibilidade** | Debezium publica `ESTOQUE_LOJA`. O Estoque monta o modelo de leitura | `GET /api/disponibilidade/**` | Baixo (só leitura) | Idem |
| **4. Retire em 1 hora** | Pedidos, Estoque (reservas), Pagamentos, Lojas e BFF. O monólito para de receber pedidos novos do app | `POST /api/pedidos`, `/api/app/**` | **Médio**: primeira escrita fora do monólito | Gateway com divisão de tráfego (10%, 50%, 100%) e volta a 0% se necessário |
| **5. Descontos** | O Descontos (Kotlin) assume o PBM para o app. O monólito continua chamando o PBM no caixa, mas já com tempo limite | consulta de PBM do app | Médio | Idem |
| **6. Promoções** | Regras de promoção para o app e, depois, para o caixa | a definir | Alto | — |
| **7. PDV e fiscal** | Avaliar **se vale a pena** | — | Muito alto | — |

### 8.2 Divisão de tráfego na etapa 4

A etapa 4 é a primeira em que o serviço novo **escreve** dados. O gateway manda só uma parte dos pedidos novos para o caminho novo:

| Semana | Pedidos do app no caminho novo | Critério para avançar |
|---|---|---|
| 1 | 10% | Erros iguais ou menores que no monólito. Nenhum pedido perdido |
| 2 | 50% | Prazo de 1 hora cumprido em 95% dos pedidos |
| 3 | 100% | Duas semanas sem incidente |
| 5 | Código de pedidos do app **removido** do monólito | — |

Durante a divisão, um pedido começa e termina no mesmo caminho: o gateway decide pelo **CPF** (de forma estável), e não sorteando a cada requisição.

**E a reserva de estoque nas semanas de divisão?** O monólito, para os pedidos que ainda passam por ele, grava a reserva em `ESTOQUE_LOJA.QT_RESERVADA_WEB`. O Debezium publica essa coluna, e o Estoque novo a soma às suas reservas ao calcular o disponível. Assim os dois caminhos nunca vendem a mesma unidade.

### 8.3 O que sobra no monólito

| Depois da etapa | Monólito ainda faz | Já saiu |
|---|---|---|
| 0 e 1 | Tudo | — |
| 2 | Tudo, menos a busca do app | Catálogo e busca |
| 3 | Tudo, menos busca e disponibilidade do app | + Disponibilidade |
| 4 | PDV, fiscal, estoque físico, retaguarda, promoções, convênios, PBM do caixa | + Pedidos do app, reservas, pagamento do app, separação |
| 5 | PDV, fiscal, estoque físico, retaguarda, promoções, convênios | + Descontos do app |

**O estoque físico continua no monólito**: quem vende no balcão e quem recebe mercadoria é o monólito. O Estoque novo é **dono das reservas do app** e **leitor** do estoque físico via CDC. É uma divisão de propriedade explícita (seção 10.2), e não um banco compartilhado.

**Talvez o PDV nunca saia.** Ele funciona, muda pouco e tem alto risco. A figueira estranguladora não exige matar o sistema antigo inteiro: exige parar de **depender** dele para o que precisa mudar rápido.

### 8.4 A figueira em diagrama

```mermaid
flowchart LR
    subgraph clientes [Clientes]
        app([App])
        pdv([PDV das lojas])
    end

    gw["APISIX<br/>roteamento por rota<br/>divisão de tráfego por CPF"]

    subgraph novos [Serviços novos]
        bff[BFF do app]
        cat[Catálogo]
        est[Estoque]
        ped[Pedidos]
        pag[Pagamentos]
        des["Descontos (Kotlin)"]
        loj[Lojas]
    end

    mono["Monólito<br/>(encolhendo)"]
    dbl[("Banco legado")]
    dbz["Debezium<br/>(CDC)"]
    k[["Kafka"]]

    app --> gw
    pdv --> mono
    gw -->|"/api/busca, /api/produtos"| cat
    gw -->|"/api/disponibilidade"| est
    gw -->|"/api/app/**"| bff
    gw -->|"todo o resto"| mono
    bff --> cat & est & ped & des
    mono --> dbl
    dbl -.->|"log de transações"| dbz
    dbz --> k
    k --> cat & est
    ped & est & pag & loj <--> k
```

O PDV fala **direto** com o monólito, como sempre falou. O gateway é só para o app, o site e as novas integrações.

---

## 9. Visão arquitetural da solução

### 9.1 Topologia completa (depois da etapa 5)

```mermaid
flowchart TB
    app([App e site])
    tab([Tablet da loja])
    pdv([PDV])

    gw["APISIX"]

    subgraph svc [Serviços]
        bff["BFF do app<br/>Java"]
        cat["Catálogo<br/>Java"]
        est["Estoque<br/>Java (comandos + consulta)"]
        ped["Pedidos<br/>Java"]
        pag["Pagamentos<br/>Java"]
        des["Descontos<br/>Kotlin"]
        loj["Lojas<br/>Java"]
    end

    subgraph dados [Dados de cada serviço]
        os[("OpenSearch<br/>catálogo")]
        pge[("PostgreSQL<br/>estoque")]
        rde[("Redis<br/>disponibilidade")]
        pgp[("PostgreSQL<br/>pedidos")]
        pgg[("PostgreSQL<br/>pagamentos")]
        pgd[("PostgreSQL<br/>descontos")]
        pgl[("PostgreSQL<br/>lojas")]
    end

    mono["Monólito"]
    dbl[("PostgreSQL legado")]
    dbz["Kafka Connect + Debezium"]
    k[["Kafka"]]
    pbm["PBM (WireMock)"]
    gpg["Gateway de pagamento (WireMock)"]
    jg["Jaeger"]

    app --> gw --> bff & cat & est
    gw --> mono
    tab --> gw
    gw --> loj
    pdv --> mono --> dbl
    bff --> cat & est & ped & des
    cat --> os
    est --> pge & rde
    ped --> pgp
    pag --> pgg
    des --> pgd
    loj --> pgl
    des --> pbm
    pag --> gpg
    dbl -.-> dbz
    pgp & pge & pgg & pgl -.->|outbox| dbz
    dbz --> k
    k --> cat & est & ped & pag & loj
    svc -.->|OTLP| jg
```

O mesmo Debezium faz **duas coisas**: lê as tabelas do banco legado (CDC) e lê as tabelas `outbox` dos serviços novos (*transactional outbox*). Um só mecanismo para publicar eventos, seja do sistema antigo, seja dos novos.

### 9.2 Quem é dono de quê

| Serviço | Dono de | Linguagem | Banco | Time |
|---|---|---|---|---|
| Catálogo | Produtos para o app, busca | Java | OpenSearch | Descoberta |
| Estoque | Reservas do app, modelo de disponibilidade | Java | PostgreSQL + Redis | Disponibilidade |
| Pedidos | Pedidos do app e a saga | Java | PostgreSQL | Compra |
| Pagamentos | Pré-autorização, captura, estorno | Java | PostgreSQL | Compra |
| Descontos | Integração com o PBM, cache de elegibilidade | **Kotlin** | PostgreSQL | Descontos |
| Lojas | Cadastro e localização das lojas, separação, retirada, prazo de 1 hora | Java | PostgreSQL | Loja |
| BFF do app | Composição para as telas do app | Java | nenhum | Compra |
| **Monólito** | PDV, fiscal, estoque físico, retaguarda, promoções, convênios | Java 8 | PostgreSQL legado | Plataforma de lojas |

### 9.3 Diagrama de entidades do domínio (por serviço)

```mermaid
classDiagram
    direction LR

    class Produto {
        <<Catálogo>>
        +String sku
        +String nome
        +String principioAtivo
        +String marca
        +ClasseDispensacao classe
        +Dinheiro preco
        +boolean vendivelPeloApp()
    }
    class ClasseDispensacao {
        <<enum>>
        LIVRE
        RECEITA_SIMPLES
        ANTIMICROBIANO
        CONTROLE_ESPECIAL
    }
    class SaldoLoja {
        <<Estoque, comandos>>
        +String sku
        +int lojaId
        +int fisico
        +int reservadoApp
        +int reservadoLegado
        +int seguranca
        +disponivel() int
        +reservar(UUID pedido, int qtd) Reserva
    }
    class Reserva {
        <<Estoque>>
        +UUID pedidoId
        +String sku
        +int lojaId
        +int quantidade
        +StatusReserva status
        +Instant validaAte
    }
    class Pedido {
        <<Pedidos>>
        +UUID id
        +String codigoRetirada
        +UUID clienteId
        +int lojaId
        +List~ItemPedido~ itens
        +Dinheiro total
        +boolean descontoPendente
        +StatusPedido status
        +aplicar(Evento)
    }
    class ItemPedido {
        <<Pedidos>>
        +String sku
        +int quantidade
        +Dinheiro precoUnitario
        +Dinheiro desconto
        +ClasseDispensacao classe
    }
    class Pagamento {
        <<Pagamentos>>
        +UUID pedidoId
        +Dinheiro autorizado
        +Dinheiro capturado
        +StatusPagamento status
    }
    class Elegibilidade {
        <<Descontos>>
        +String cpfHash
        +String sku
        +Percentual desconto
        +Instant consultadaEm
    }
    class Separacao {
        <<Lojas>>
        +UUID pedidoId
        +int lojaId
        +Instant recebidaEm
        +Instant prazo
        +Instant prontaEm
        +Instant retiradaEm
        +boolean receitaConferida
    }

    Produto --> ClasseDispensacao
    SaldoLoja "1" --> "*" Reserva
    Pedido "1" *-- "1..*" ItemPedido
    Pedido ..> Reserva : pedidoId
    Pagamento ..> Pedido : pedidoId
    Separacao ..> Pedido : pedidoId
```

Entre serviços há só **referências por identificador** (`pedidoId`, `sku`, `lojaId`). Nenhum serviço lê o banco de outro.

### 9.4 Diagrama de entidades persistidas (serviços novos)

```mermaid
erDiagram
    SALDO_LOJA ||--o{ RESERVA : tem
    PEDIDO ||--|{ ITEM_PEDIDO : contem
    PEDIDO ||--o{ OUTBOX_PEDIDOS : publica
    PAGAMENTO ||--o{ MOVIMENTO_PAGAMENTO : registra
    LOJA ||--o{ SEPARACAO : executa

    SALDO_LOJA {
        varchar sku PK
        int loja_id PK
        int fisico
        int reservado_app
        int reservado_legado
        int seguranca
        bigint versao_cdc
        timestamptz atualizado_em
    }
    RESERVA {
        uuid pedido_id PK
        varchar sku PK
        int loja_id
        int quantidade
        varchar status
        timestamptz valida_ate
    }
    PEDIDO {
        uuid id PK
        varchar codigo_retirada UK
        uuid cliente_id
        int loja_id
        numeric total
        boolean desconto_pendente
        varchar status
        timestamptz criado_em
        timestamptz prazo_pronto
    }
    ITEM_PEDIDO {
        uuid pedido_id PK,FK
        varchar sku PK
        int quantidade
        numeric preco_unitario
        numeric desconto
        varchar classe
    }
    OUTBOX_PEDIDOS {
        uuid id PK
        varchar aggregate_type
        varchar aggregate_id
        varchar type
        jsonb payload
        timestamptz criado_em
    }
    PAGAMENTO {
        uuid pedido_id PK
        varchar id_transacao_externa UK
        numeric autorizado
        numeric capturado
        varchar status
    }
    MOVIMENTO_PAGAMENTO {
        bigint id PK
        uuid pedido_id FK
        varchar tipo
        numeric valor
        timestamptz instante
    }
    LOJA {
        int id PK
        varchar nome
        varchar cidade_uf
        numeric latitude
        numeric longitude
        time abertura
        time fechamento
    }
    SEPARACAO {
        uuid pedido_id PK
        int loja_id FK
        timestamptz recebida_em
        timestamptz prazo
        timestamptz pronta_em
        timestamptz retirada_em
        varchar farmaceutico_crf
        boolean receita_retida
    }
    EVENTO_PROCESSADO {
        varchar consumidor PK
        uuid evento_id PK
        timestamptz processado_em
    }
```

**Observações:**

- Cada grupo está num **banco separado**, com usuário próprio. `EVENTO_PROCESSADO` existe em cada serviço que consome eventos (consumidor idempotente).
- `OUTBOX_PEDIDOS` segue o formato do **Outbox Event Router** do Debezium (`aggregate_type`, `aggregate_id`, `type`, `payload`). Os outros serviços têm a sua `outbox` no mesmo formato.
- `SALDO_LOJA.versao_cdc` guarda a posição do último evento do legado aplicado, para descartar eventos atrasados fora de ordem.
- O catálogo fica no **OpenSearch**, com um índice `produtos` (nome com análise em português, sinônimos como "AAS" → "ácido acetilsalicílico", tolerância a erro de digitação). Não há tabela relacional de produto nos serviços novos.

---

## 10. Gestão descentralizada de dados

### 10.1 Por que cada serviço tem o seu banco

| Com banco compartilhado (o monólito hoje) | Com banco por serviço |
|---|---|
| O site deixa o caixa lento | A carga de um não afeta o outro |
| Mudar uma coluna exige avisar todo mundo | Cada time muda o seu esquema |
| Uma `JOIN` resolve tudo | Juntar dados exige composição de API ou eventos |
| Uma transação garante tudo | Consistência entre serviços é **eventual**, com sagas |

O ganho é **autonomia**. O custo é ter de lidar com **consistência eventual** e com dados **copiados** entre serviços.

### 10.2 Dono, leitor e cópia

Cada dado tem **um único dono**, que é o único que o altera. Os outros têm, no máximo, uma **cópia de leitura**, atualizada por eventos.

| Dado | Dono | Quem tem cópia | Para quê |
|---|---|---|---|
| Produto e preço | Monólito (retaguarda) | Catálogo (OpenSearch), Pedidos (preço no item) | Busca. Preço do pedido congelado na criação |
| Estoque físico | Monólito (PDV e recebimento) | Estoque (`SALDO_LOJA.fisico`) | Disponibilidade e reserva |
| Reserva do app | **Estoque** | Monólito (via evento, para o relatório da loja) | — |
| Loja (endereço, horário, coordenadas) | **Lojas** | Estoque (coordenadas no modelo de leitura) | Raio de 5 km |
| Pedido | **Pedidos** | Lojas (itens para separar) | Separação |
| Elegibilidade PBM | PBM (externo) | **Descontos** (cache de 10 min) | Não chamar o PBM a cada tela |

### 10.3 Persistência poliglota

| Necessidade | Banco | Por quê |
|---|---|---|
| Busca com relevância, sinônimos, erro de digitação | **OpenSearch** (Apache 2.0) | É um motor de busca. O `LIKE` do banco relacional não resolve |
| Reservas com regras e concorrência | **PostgreSQL** | Transação e travas |
| "Tem nesta loja?" milhares de vezes por segundo | **Redis** | Leitura em memória, estrutura pronta |
| Pedidos, pagamentos, separações | **PostgreSQL** | Transação, integridade, auditoria |

O **Elasticsearch** ficou de fora porque sua licença atual não é a mesma de código aberto que o OpenSearch mantém. O OpenSearch é a opção Apache 2.0, conforme a regra de licença da série.

### 10.4 A janela da consistência eventual

Entre uma venda no caixa e o Estoque novo saber dela, passa cerca de **1 segundo** (o tempo do CDC). Nesse intervalo, o app pode mostrar uma unidade que acabou de ser vendida no balcão.

Duas defesas:

1. **Estoque de segurança de 1 unidade** (RN05): o app nunca vende a última unidade da loja.
2. **Reconciliação**: se, depois de um evento do CDC, o disponível ficar negativo (o balcão vendeu mais do que a segurança cobria), o Estoque publica `ReservaEmRisco`. A loja é avisada para separar primeiro esse pedido, e, se não houver mesmo o produto, o pedido segue o caminho de falta (seção 11.4).

### 10.5 Consultas que juntam dados

"Meus pedidos com o nome da loja e o status da separação" junta Pedidos e Lojas. Opções:

| Opção | Quando |
|---|---|
| **Composição de API** no BFF: chama Pedidos e depois Lojas | Telas com poucos itens. É o caso do Balcão |
| **Cópia por eventos**: Pedidos guarda o nome da loja | Quando a junção é muito frequente |
| ~~`JOIN` entre bancos~~ | Nunca: recria o acoplamento que se quis tirar |

---

## 11. A saga do "retire em 1 hora"

### 11.1 Coreografia, e não orquestração

No **Aval** (backend 07), a saga do empréstimo era **orquestrada**: o Temporal comandava cada passo. Aqui ela é **coreografada**: cada serviço reage aos eventos dos outros e publica os seus. Não há um coordenador central.

| | Orquestração (Aval) | **Coreografia (Balcão)** |
|---|---|---|
| Quem conhece o fluxo inteiro | O orquestrador | **Ninguém sozinho**. Cada serviço conhece a sua parte |
| Acoplamento | Todos dependem do orquestrador | Cada serviço depende só dos **eventos** que consome |
| Visibilidade do fluxo | Fácil (o histórico do orquestrador) | Mais difícil: precisa de rastreamento e de um painel que junte os eventos |
| Bom para | Fluxos longos, com muitas regras e prazos | **Fluxos curtos**, com poucos participantes e times independentes |

A escolha está na ADR-02 (seção 15). O ponto mais importante: o fluxo tem **4 participantes e 6 eventos principais**. Com o dobro disso, valeria reconsiderar a orquestração.

### 11.2 Os eventos

| Evento | Publicado por | Consumido por |
|---|---|---|
| `PedidoCriado` | Pedidos | Estoque, Pagamentos, Lojas |
| `CancelamentoSolicitado` | Pedidos | Lojas |
| `EstoqueReservado` | Estoque | Pedidos, Pagamentos |
| `EstoqueIndisponivel` | Estoque | Pedidos, Lojas |
| `ReservaEmRisco` | Estoque | Lojas |
| `PagamentoPreAutorizado` / `PagamentoNaRetirada` | Pagamentos | Pedidos, Lojas |
| `PagamentoRecusado` | Pagamentos | Pedidos, Estoque, Lojas |
| `PedidoEmSeparacao` | Lojas | Pedidos |
| `PedidoProntoParaRetirada` | Lojas | Pedidos, Estoque |
| `ItemSemProduto` | Lojas | Pedidos, Estoque, Pagamentos |
| `PedidoRetirado` | Lojas | Pedidos, Pagamentos, Estoque |
| `PedidoExpirado` / `PedidoCancelado` | Lojas | Pedidos, Pagamentos, Estoque |
| `PedidoDevolvido` | Lojas | Pagamentos |
| `PagamentoCapturado` / `PagamentoEstornado` | Pagamentos | Pedidos |

Todos passam pelo **outbox** de quem publica (gravados na mesma transação da mudança) e chegam pelo Kafka. O tópico é por tipo de agregado (`balcao.pedidos`, `balcao.estoque`...), com a **chave do pedido** como chave da mensagem, para manter a ordem dos eventos de um mesmo pedido.

### 11.3 Caminho feliz

```mermaid
sequenceDiagram
    autonumber
    participant App
    participant BFF
    participant Ped as Pedidos
    participant Est as Estoque
    participant Pag as Pagamentos
    participant Loj as Lojas
    participant K as Kafka

    App->>BFF: POST /api/app/pedidos
    BFF->>Ped: criar pedido
    Ped->>Ped: grava pedido + outbox (PedidoCriado)
    Ped-->>App: 202 Aceito, código de retirada
    K-->>Est: PedidoCriado
    Est->>Est: reserva (SELECT FOR UPDATE no saldo)
    Est->>K: EstoqueReservado
    K-->>Pag: EstoqueReservado
    Pag->>Pag: pré-autoriza no gateway de pagamento
    Pag->>K: PagamentoPreAutorizado
    K-->>Ped: PagamentoPreAutorizado (status CONFIRMADO)
    K-->>Loj: PagamentoPreAutorizado (entra na fila de separação, prazo 60 min)
    Loj->>K: PedidoProntoParaRetirada
    K-->>Ped: status PRONTO (notifica a cliente)
    Note over App,Loj: a cliente vai à loja
    Loj->>K: PedidoRetirado
    K-->>Pag: captura o valor final
    K-->>Est: baixa a reserva (o PDV dá baixa no físico)
    Pag->>K: PagamentoCapturado
    K-->>Ped: status CONCLUIDO
```

### 11.4 Compensações

| Falha | Quem percebe | Compensação |
|---|---|---|
| Sem estoque na reserva | Estoque → `EstoqueIndisponivel` | Pedidos cancela e avisa a cliente. Nada a desfazer |
| Pagamento recusado | Pagamentos → `PagamentoRecusado` | Estoque **libera a reserva**. Pedidos cancela |
| Produto não encontrado na prateleira | Lojas → `ItemSemProduto` | Pedidos tira o item. Estoque libera a reserva do item. Pagamentos ajusta a pré-autorização. A cliente escolhe se mantém o resto |
| Cliente não retira em 3 dias | Lojas → `PedidoExpirado` | Estoque libera a reserva. Pagamentos **cancela a pré-autorização**. Pedidos marca `EXPIRADO` |
| Receita não apresentada (RN04) | Lojas, na retirada | O item com receita sai do pedido. A captura é só do restante |

Compensações são **ações de negócio novas**, e não um "desfazer" de banco: a reserva liberada e a pré-autorização cancelada ficam registradas.

### 11.5 Garantias

| Garantia | Como |
|---|---|
| Evento nunca perdido | *Transactional outbox* + Debezium |
| Evento processado uma vez | Consumidor idempotente (`EVENTO_PROCESSADO`) |
| Ordem por pedido | Chave da mensagem = `pedidoId` |
| Fluxo travado é descoberto | Pedidos tem um verificador: pedido em `CRIADO` há mais de 2 minutos gera alerta. O rastreamento mostra onde parou |

---

## 12. Resiliência

### 12.1 O problema do PBM

No monólito, a chamada ao PBM fica **dentro da transação da venda**, sem tempo limite. Em campanha, o PBM dos laboratórios fica lento, as *threads* do monólito ficam presas esperando, e o caixa das lojas trava.

### 12.2 As defesas no serviço Descontos

| Defesa | Configuração (Resilience4j) | Efeito |
|---|---|---|
| **Tempo limite** | 2 s por chamada | Ninguém espera para sempre |
| ***Bulkhead*** (compartimento) | Máximo de **20 chamadas simultâneas** ao PBM | Se o PBM ficar lento, só 20 *threads* ficam presas. O resto do serviço continua atendendo |
| **Novas tentativas** | 1 nova tentativa, só para erro de rede, com espera de 200 ms | Cobre falhas passageiras sem multiplicar a carga |
| ***Circuit breaker*** | Janela das últimas **20 chamadas**. Abre com **50%** de falhas (erros ou tempo limite). Fica aberto **30 s**. Meio-aberto testa com **5 chamadas** | Com o PBM fora, para de chamar e responde na hora com o plano B |
| **Plano B** (*fallback*) | `Elegibilidade` em cache de 10 min. Sem cache: "desconto pendente" (RN12) | A compra segue |
| **Cache** | Elegibilidade por CPF e produto por 10 min | Menos chamadas ao PBM |

### 12.3 Os estados do *circuit breaker*

```mermaid
stateDiagram-v2
    [*] --> FECHADO
    FECHADO --> ABERTO: 50% de falhas nas últimas 20 chamadas
    ABERTO --> MEIO_ABERTO: depois de 30 s
    MEIO_ABERTO --> FECHADO: 5 chamadas de teste com menos de 50% de falha
    MEIO_ABERTO --> ABERTO: 50% ou mais de falha nos testes
```

| Estado | O que acontece com uma chamada |
|---|---|
| **Fechado** | Vai ao PBM normalmente |
| **Aberto** | **Não vai** ao PBM. Plano B na hora, sem esperar os 2 s |
| **Meio-aberto** | Só 5 chamadas vão ao PBM para testar. As outras usam o plano B |

### 12.4 Resiliência no resto do sistema

| Ponto | Defesa |
|---|---|
| BFF → serviços | Tempo limite de 800 ms. Se o Catálogo falhar, a tela mostra só o que veio dos outros |
| Pagamentos → gateway de pagamento | Tempo limite 5 s. Chave de idempotência na pré-autorização, para não cobrar duas vezes numa nova tentativa |
| Consumidores Kafka | Erro passageiro: nova tentativa com espera. Erro permanente: tópico de mensagens com erro (*dead letter*) e alerta |
| Monólito → PBM (no caixa) | Na etapa 5, ganha **só** um tempo limite de 3 s via configuração do cliente HTTP. É a menor mudança possível no código antigo |

---

## 13. Governança técnica descentralizada

### 13.1 A ideia

Em microsserviços, cada time escolhe **como** construir o seu serviço. Em troca, todos seguem algumas **regras mínimas**, que existem para que os serviços **convivam**, e não para padronizar tudo.

### 13.2 O que é livre e o que é obrigatório

| Livre para o time | Obrigatório para todos |
|---|---|
| Linguagem (dentro do radar de tecnologias) | Contrato publicado: **OpenAPI** para REST, **AsyncAPI** para eventos |
| Banco (dentro do radar) | **Testes de contrato** com os consumidores (Pact) |
| Bibliotecas e estrutura interna | **OpenTelemetry**: rastreamento propagado (`traceparent`), métricas, logs em JSON com `trace_id` |
| Ritmo de deploy | `/health/live` e `/health/ready` |
| Modelo de domínio | Autenticação: validar o JWT do gateway |
| | Eventos com envelope comum (CloudEvents) e evolução compatível |
| | Imagem de contêiner sem *root*, sem segredos dentro |
| | Uma ADR para cada decisão que afete outros times |
| | **Só ferramentas gratuitas e de código aberto** |

### 13.3 O radar de tecnologias

| Situação | Itens |
|---|---|
| **Adotar** | Java 21, Kotlin, Spring Boot, PostgreSQL, Redis, Kafka, OpenSearch, Resilience4j |
| **Experimentar** | Quarkus, Go para ferramentas internas |
| **Avaliar** | Banco de grafos para recomendação |
| **Evitar** | Banco compartilhado entre serviços, chamadas síncronas em cadeia com mais de 2 saltos, ferramentas com licença paga ou não aberta |

Um time pode propor mudar um item do radar com uma ADR, revisada pelo grupo de arquitetura, que **aconselha, mas não manda**.

### 13.4 Um serviço em Kotlin

O time de Descontos escolheu **Kotlin**: o domínio de regras de desconto ficou mais curto com classes de dados e expressões `when`, e o time já conhecia a linguagem. Nada muda para os outros serviços: o contrato é o mesmo OpenAPI, os eventos são os mesmos, a observabilidade é a mesma. É a governança descentralizada na prática: **liberdade dentro do contrato**.

### 13.5 Testes de contrato orientados ao consumidor

O BFF (consumidor) escreve o que espera do Descontos (provedor):

> "Quando eu pedir `GET /descontos?cliente=...&skus=7891000100103`, espero `200` com uma lista de `{ sku, percentual, origem }`."

Esse **pacto** vai para o **Pact Broker**. No build do Descontos, os pactos de todos os consumidores são verificados contra o serviço. Se o time de Descontos mudar o nome de um campo, **o build dele falha** antes de quebrar o BFF em produção. O mesmo vale para os eventos (Pact para mensagens).

### 13.6 A lei de Conway

Os serviços seguem os **times**, e não o contrário. O Balcão tem 5 times de produto, e os 7 serviços se dividem entre eles (seção 9.2). Um serviço que dependesse de dois times para qualquer mudança seria sinal de fronteira errada.

---

## 14. Atributos de qualidade

### 14.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Disponibilidade: o PBM cai em campanha**

| Parte | Valor |
|---|---|
| Fonte | PBM dos laboratórios |
| Estímulo | Tempo limite em 60% das chamadas |
| Artefato | Descontos |
| Ambiente | Dia do Consumidor, pico de pedidos |
| Resposta | *Circuit breaker* abre. Pedidos seguem com "desconto pendente" |
| Medida | Zero pedidos perdidos. Tempo de resposta do Descontos abaixo de 50 ms com o circuito aberto |

**Desempenho: caixa isolado do app**

| Parte | Valor |
|---|---|
| Fonte | App |
| Estímulo | Pico de 300 buscas por segundo |
| Artefato | Catálogo e Estoque (leitura) |
| Ambiente | Campanha |
| Resposta | Busca e disponibilidade atendidas pelos serviços novos |
| Medida | Tempo médio de venda no caixa das lojas **inalterado** |

**Modificabilidade: mudança na tela do app**

| Parte | Valor |
|---|---|
| Fonte | Time de Compra |
| Estímulo | Novo campo "pronto em X minutos" na tela do pedido |
| Artefato | BFF e Pedidos |
| Ambiente | Desenvolvimento |
| Resposta | Deploy só do BFF e do Pedidos |
| Medida | Em produção no mesmo dia, sem janela de madrugada |

**Implantabilidade: etapa de migração revertida**

| Parte | Valor |
|---|---|
| Fonte | Time de Compra |
| Estímulo | Erro no caminho novo com 10% do tráfego |
| Artefato | Gateway |
| Ambiente | Etapa 4 |
| Resposta | Divisão de tráfego volta a 0% |
| Medida | Reversão em menos de 1 minuto, sem deploy |

### 14.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Consistência | Atraso do CDC (venda no caixa até o Estoque novo) abaixo de 2 s no p95 |
| Prazo | 95% dos pedidos prontos em até 60 min |
| Observabilidade | Todo pedido rastreável de ponta a ponta no Jaeger, do app até a captura |

---

## 15. ADRs

### ADR-U4-01: migrar pela figueira estranguladora com CDC

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Monólito de 12 anos, crítico para as lojas, com regras escondidas no código. O app precisa evoluir rápido. A rede não pode parar. |
| **Decisão** | Migração incremental com APISIX na frente, uma funcionalidade por vez, leitura antes de escrita. Dados do monólito chegam aos serviços novos por CDC (Debezium), passando por camadas anticorrupção. Divisão de tráfego estável por CPF nas etapas com escrita. |
| **Alternativas** | **Reescrita total** ("big bang"): anos sem entregar valor, alto risco de esquecer regras escondidas. **Modularizar o monólito antes** (como o Chave, com Spring Modulith): bom caminho, mas não resolve a carga do app no banco das lojas, que é a dor principal. **Integração pelo banco** (serviços novos lendo as tabelas do monólito): rápido, mas mantém o acoplamento que se quer tirar. **Gravação dupla no código do monólito**: exige mudar o código antigo em muitos pontos e arrisca inconsistência. |
| **Consequências** | (+) Valor entregue desde a etapa 2. Cada etapa reversível. Monólito quase intocado. (−) Período longo com dois sistemas. Eventos do CDC têm o formato das tabelas antigas. O banco legado precisa de replicação lógica habilitada. |

### ADR-U4-02: saga coreografada para o "retire em 1 hora"

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Fluxo com 4 participantes (Pedidos, Estoque, Pagamentos, Lojas), de 4 times diferentes. Poucos passos e poucas regras de tempo. |
| **Decisão** | Coreografia por eventos no Kafka, com *transactional outbox* via Debezium, consumidores idempotentes e chave por pedido. Rastreamento distribuído e um verificador de pedidos parados. |
| **Alternativas** | **Orquestração com Temporal (como o Aval):** fluxo visível num lugar só, mas cria um ponto central de que todos os times dependem. Reavaliar se o fluxo passar de 6 participantes ou ganhar muitas regras de prazo. **Chamadas síncronas em cadeia:** simples, mas um serviço fora derruba o pedido, e não há como compensar de forma confiável. |
| **Consequências** | (+) Times independentes. Nenhum ponto central. (−) O fluxo completo não está escrito em um lugar só: fica documentado nesta especificação (seção 11) e nos contratos AsyncAPI. Depuração depende do rastreamento. |

### ADR-U4-03: ferramentas

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | APISIX (Apache 2.0) como gateway. Debezium (Apache 2.0) no Kafka Connect. OpenSearch (Apache 2.0) para busca. Resilience4j (Apache 2.0). Pact e Pact Broker (MIT). Jaeger (Apache 2.0). |
| **Alternativas descartadas pela regra de licença** | **Elasticsearch** (licença atual não equivalente à Apache 2.0 do OpenSearch). **Confluent Platform** com recursos pagos (o Kafka Apache e o Kafka Connect com Debezium bastam). **Pactflow** (versão paga do Pact Broker). **Kong Enterprise**. |

---

## 16. Estrutura de repositório

Um repositório por serviço é o mais comum em microsserviços. Para a série, tudo fica num repositório só, com uma pasta por serviço e **nenhum código compartilhado entre eles** além dos contratos.

```
balcao/
├── docker-compose.yml
├── contratos/
│   ├── openapi/          catalogo, estoque, pedidos, pagamentos, descontos, lojas, bff-app (.yaml)
│   ├── asyncapi/         pedidos.yaml, estoque.yaml, pagamentos.yaml, lojas.yaml
│   ├── pacts/            os contratos Pact, um arquivo por par consumidor-provedor
│   └── caracterizacao/   produtos.csv, o que o monólito responde para 2.400 produtos
├── servico-catalogo/       (Java)  legado/ (tradutor PRODUTO/PRECO), busca/, api/
├── servico-estoque/        (Java)  legado/ (tradutor ESTOQUE_LOJA), comandos/, consulta/, eventos/
├── servico-pedidos/        (Java)  dominio/, api/, eventos/, outbox/
├── servico-pagamentos/     (Java)
├── servico-descontos/      (Kotlin) pbm/ (cliente com Resilience4j), elegibilidade/, api/
├── servico-lojas/          (Java)  separacao/, retirada/, prazos/
├── bff-app/                (Java)  composição, sem banco
├── monolito-simulado/      (Java)  versão mínima do legado: PDV de teste e tabelas antigas
├── scripts/                 roteiro.sh, migracao.sh, publicar-contratos.sh
└── docker/
    ├── Dockerfile                      (Java e Kotlin, mesmo modelo)
    ├── apisix/apisix.yaml
    ├── debezium/conectores/*.json
    ├── db/legado/                      esquema antigo e dados de exemplo
    ├── db/servicos/01_bancos.sh
    ├── kafka/topicos.sh
    └── wiremock/{pbm,pagamento}/
```

O **monólito simulado** existe só para a série: um serviço pequeno com as tabelas antigas, um "PDV de teste" que registra vendas no balcão e o comportamento do pedido antigo, para mostrar as etapas da migração.

---

## 17. Ciclos de vida

### 17.1 Pedido

```mermaid
stateDiagram-v2
    [*] --> CRIADO
    CRIADO --> RESERVADO: EstoqueReservado
    CRIADO --> CANCELADO: EstoqueIndisponivel
    RESERVADO --> CONFIRMADO: PagamentoPreAutorizado
    RESERVADO --> AGUARDANDO_RECEITA: só antimicrobiano (paga na loja)
    RESERVADO --> CANCELADO: PagamentoRecusado
    CONFIRMADO --> PRONTO: PedidoProntoParaRetirada
    AGUARDANDO_RECEITA --> PRONTO: PedidoProntoParaRetirada
    PRONTO --> RETIRADO: PedidoRetirado
    PRONTO --> EXPIRADO: 3 dias sem retirada
    RETIRADO --> CONCLUIDO: PagamentoCapturado
    CONCLUIDO --> [*]
    CANCELADO --> [*]
    EXPIRADO --> [*]
```

### 17.2 Reserva

```mermaid
stateDiagram-v2
    [*] --> ATIVA: reservada
    ATIVA --> BAIXADA: PedidoRetirado
    ATIVA --> LIBERADA: pagamento recusado, item sem produto, pedido expirado
    BAIXADA --> [*]
    LIBERADA --> [*]
```

### 17.3 Pagamento

```mermaid
stateDiagram-v2
    [*] --> PRE_AUTORIZADO
    [*] --> RECUSADO
    PRE_AUTORIZADO --> CAPTURADO: retirada (valor final ≤ autorizado)
    PRE_AUTORIZADO --> CANCELADO: pedido expirado ou cancelado
    CAPTURADO --> ESTORNADO: devolução
    CAPTURADO --> [*]
    CANCELADO --> [*]
    RECUSADO --> [*]
    ESTORNADO --> [*]
```

---

## 18. Exemplo completo: Dia do Consumidor em Fortaleza

> Produtos, preços, percentuais e lojas são **fictícios**.

### 18.1 O cenário

**Segunda-feira, 15/03/2027, Dia do Consumidor.** A rede faz campanha no app. A migração está na **etapa 5**: busca, disponibilidade, pedidos do app e descontos já estão nos serviços novos.

**Juliana** mora na Aldeota, em Fortaleza. Ela toma **Arteris 50 mg** (anti-hipertensivo fictício, receita simples, participa do programa do laboratório) e quer aproveitar para comprar um protetor solar.

| Produto | Classe | Preço |
|---|---|---|
| Arteris 50 mg, 30 comprimidos | `RECEITA_SIMPLES` | R$ 89,90 |
| Protetor solar FPS 50, 200 ml | `LIVRE` | R$ 49,90 |

### 18.2 Busca e disponibilidade (09:58)

Juliana digita "arteris 50" (com erro: "arteiris 50"). O OpenSearch encontra pela tolerância a erro de digitação. Em seguida, o app chama a disponibilidade a partir da localização dela:

| Loja | Distância | Físico | Reservas app | Segurança | **Disponível** |
|---|---|---|---|---|---|
| Aldeota | 1,2 km | 7 | 1 | 1 | **5** |
| Varjota | 2,1 km | 1 | 0 | 1 | 0 (não aparece) |
| Meireles | 2,8 km | 4 | 0 | 1 | **3** |
| Papicu | 3,9 km | 13 | 0 | 1 | **12** |

Três lojas aparecem. A Varjota tem uma caixa na prateleira, mas é a unidade de segurança (RN05). A resposta veio do **Redis** do Estoque em 4 ms. Nenhuma consulta chegou ao banco das lojas.

### 18.3 O PBM cai (10:00 a 10:20)

Às 10:00, a campanha começa em todas as redes do país, e o PBM dos laboratórios fica lento.

| Hora | No serviço Descontos |
|---|---|
| 10:00 | Chamadas começam a passar de 2 s (tempo limite) |
| 10:02:10 | **12 das últimas 20** chamadas falharam: 60%, acima de 50%. **Circuito abre** |
| 10:02:10 a 10:02:40 | Nenhuma chamada vai ao PBM. Respostas com o plano B em menos de 5 ms |
| 10:02:40 | Meio-aberto: 5 chamadas de teste, 4 falham. **Volta a abrir** |
| ... | O ciclo se repete a cada 30 s |
| 10:20:10 | Meio-aberto: 5 testes, 5 sucessos. **Circuito fecha** |

Durante todo o período, o *bulkhead* manteve **no máximo 20 chamadas** presas no PBM. O resto do Descontos, e todos os outros serviços, seguiram normalmente.

**E o caixa das lojas?** Na etapa 5, o monólito também ganhou um tempo limite de 3 s para o PBM. As vendas no balcão com desconto de laboratório ficaram mais lentas nesse período, mas **o caixa não travou**, como acontecia antes.

### 18.4 O pedido (10:03 a 10:04)

Às **10:03**, Juliana fecha o pedido na loja **Aldeota**. O BFF pede o desconto ao Descontos:

- não há elegibilidade em cache para o CPF dela;
- o circuito está **aberto**;
- o plano B responde em 3 ms: **desconto pendente** (RN12).

O app mostra:

> "O desconto do programa do laboratório está indisponível agora. Seu pedido segue pelo valor cheio, e vamos tentar aplicar o desconto na retirada. Você só paga o valor final."

| | Valor |
|---|---|
| Arteris 50 mg | R$ 89,90 |
| Protetor solar | R$ 49,90 |
| **Pré-autorização** | **R$ 139,80** |

**A saga:**

| Hora | Evento | Serviço |
|---|---|---|
| 10:03:12 | `PedidoCriado` (código de retirada `K7M-42`) | Pedidos |
| 10:03:12 | `EstoqueReservado` (Aldeota: Arteris disponível 5 → 4, protetor reservado) | Estoque |
| 10:03:14 | `PagamentoPreAutorizado` R$ 139,80 | Pagamentos |
| 10:03:14 | Pedido `CONFIRMADO`. Separação recebida pela loja, **prazo 11:03:14** | Pedidos, Lojas |

### 18.5 A venda no balcão no mesmo segundo

Às **10:03:12**, enquanto o pedido da Juliana era reservado, uma cliente comprou **2 caixas de Arteris no balcão** da Aldeota, pelo PDV do monólito.

| Hora | O que acontece |
|---|---|
| 10:03:12,3 | Estoque novo reserva 1 para Juliana: físico 7, reservas 2, disponível 4 |
| 10:03:12,6 | PDV grava a venda no banco legado: `QT_ATUAL` de 7 para 5 |
| 10:03:13,4 | Evento do CDC chega ao Estoque: físico 5, reservas 2, segurança 1, **disponível 2** |

O disponível nunca ficou negativo: a ordem dos fatos não importou, porque o estoque de segurança e a margem de 5 unidades absorveram a janela de 1,1 s (seção 10.4).

### 18.6 Separação e retirada (10:31 e 10:44)

| Hora | O que acontece |
|---|---|
| 10:31 | Balconista separa os dois itens. `PedidoProntoParaRetirada`. Juliana recebe a notificação (28 min, dentro do prazo de 60) |
| 10:44 | Juliana chega à loja com o código `K7M-42`, o documento e a **receita** do Arteris (RN04). A farmacêutica confere a receita |
| 10:44 | Lojas publica `PedidoRetirado` com `descontoPendente: true` |
| 10:44 | Pagamentos pede ao Descontos o desconto **antes de capturar**. O circuito está **fechado** desde 10:20:10, e o PBM responde: **35%** no Arteris para o CPF da Juliana |

| Valor final | |
|---|---|
| Arteris: 89,90 − 35% | R$ 58,44 |
| Protetor solar | R$ 49,90 |
| **Capturado** | **R$ 108,34** |
| Pré-autorização liberada (não cobrada) | R$ 31,46 |

| Hora | Evento |
|---|---|
| 10:44 | `PagamentoCapturado` R$ 108,34. Estoque dá **baixa** nas reservas (o PDV do monólito registra a saída física pela integração de retirada) |
| 10:44 | Pedido `CONCLUIDO`. **41 minutos** do pedido à retirada |

### 18.7 O rastreamento

No Jaeger, o identificador de rastreamento do pedido mostra, numa só linha do tempo, o caminho App → APISIX → BFF → Descontos (plano B, circuito aberto) → Pedidos, e depois os eventos consumidos por Estoque, Pagamentos e Lojas, até a captura. Cada evento leva o `traceparent` no cabeçalho da mensagem do Kafka, então a saga coreografada aparece **inteira**, mesmo sem um orquestrador.

---

## 19. Tratamento de erros

As APIs REST usam **Problem Details** (RFC 9457), como no Hospeda.

| Situação | Onde | Resposta |
|---|---|---|
| Produto de controle especial no pedido | Pedidos | `422`, tipo `/problemas/venda-somente-no-balcao` |
| Item sem disponível na loja escolhida | Pedidos (síncrono, antes de criar) | `409`, com as lojas próximas que têm o produto |
| Reserva falhou depois (concorrência) | Estoque → `EstoqueIndisponivel` | Pedido `CANCELADO`, notificação à cliente |
| Pagamento recusado | Pagamentos → `PagamentoRecusado` | Pedido `CANCELADO`, reserva liberada |
| PBM indisponível | Descontos | `200` com `descontoPendente: true` (não é erro para o cliente) |
| Serviço do BFF fora | BFF | Resposta parcial com o campo `indisponivel` na parte que faltou |
| Evento com formato inválido | Qualquer consumidor | Tópico de mensagens com erro, alerta ao time dono |
| Evento repetido | Qualquer consumidor | Ignorado (`EVENTO_PROCESSADO`) |
| Atraso do CDC acima de 30 s | Estoque | Alerta. A disponibilidade passa a mostrar "consulte a loja" para evitar promessas erradas |

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| **Dados de saúde** (LGPD art. 11, dado sensível): o que a pessoa compra revela doenças | Pedidos guardam o SKU, e não a indicação. Acesso ao histórico só pela própria cliente e pela loja do pedido. Retenção de 5 anos para fins fiscais, e depois anonimização |
| **CPF no PBM** | O Descontos guarda só o **hash** do CPF na elegibilidade. O CPF em claro vai só na chamada ao PBM, por TLS |
| **Receita** | A imagem ou dados da receita não passam pelo app no MVP: a conferência é presencial. O registro guarda só o CRF da farmacêutica e o fato de que a receita foi retida |
| **CDC expõe tabelas inteiras** | O conector do Debezium publica **só** as tabelas e colunas necessárias (`table.include.list`, `column.exclude.list`). Colunas como CPF do cliente do PDV ficam de fora |
| **Acesso entre serviços** | Cada serviço com usuário próprio no banco, sem acesso ao banco dos outros. Usuário do Debezium no banco legado com permissão só de replicação e leitura |
| **API1 BOLA** | Pedido consultado só pela dona ou pela loja do pedido |
| **API4 Consumo** | Limite por usuário no APISIX. Busca com limite de 50 resultados por página |
| **API10 Consumo inseguro de APIs** | Respostas do PBM validadas (percentual entre 0 e 90%). Tempo limite e *circuit breaker* |

---

## 21. Estratégia de testes

### 21.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Regras (RN01–RN12), `SaldoLoja`, `Pedido` | JUnit e, no Descontos, Kotest |
| Caracterização | Tradutores da camada anticorrupção | Mesmo resultado que o monólito para a amostra de 2.400 produtos |
| Contrato | BFF ↔ serviços, eventos entre serviços | Pact (HTTP e mensagens) com Pact Broker |
| Componente | Cada serviço com seus bancos | Testcontainers (PostgreSQL, OpenSearch, Redis, Kafka) |
| Resiliência | Descontos com PBM lento | WireMock com atraso e falhas, conferindo os estados do circuito |
| CDC | Banco legado → Kafka → Estoque | Testcontainers com PostgreSQL legado e Debezium |
| Ponta a ponta | Saga completa | Compose, poucos cenários |
| Arquitetura | Nenhuma dependência entre serviços | ArchUnit e verificação de que nenhum serviço tem credencial de outro banco |

### 21.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | `TP_CONTROLE='N'` e `FL_RECEITA='S'` | `RECEITA_SIMPLES` |
| T02 | `QT_ATUAL = 2` em caixas de 10 (fracionado) | 20 unidades de venda |
| T03 | Busca "arteiris 50" | encontra Arteris 50 mg |
| T04 | Físico 1, reservas 0 | disponível 0 (segurança) |
| T05 | Físico 7, reservas 1 | disponível 5 |
| T06 | Pedido com produto de controle especial | `422` |
| T07 | Antimicrobiano | pedido sem pré-autorização, `AGUARDANDO_RECEITA` |
| T08 | 12 de 20 chamadas ao PBM com falha | circuito abre |
| T09 | Circuito aberto | resposta do plano B sem chamar o PBM |
| T10 | 25 chamadas simultâneas ao PBM lento | 20 em andamento, 5 recusadas pelo *bulkhead* com plano B |
| T11 | Retirada com desconto pendente e PBM de volta | captura 108,34 |
| T12 | Retirada com desconto pendente e PBM ainda fora | captura 139,80, com aviso antes |
| T13 | Pagamento recusado | reserva liberada |
| T14 | Item sem produto na prateleira | item removido, pré-autorização ajustada |
| T15 | 3 dias sem retirada | reserva liberada, pré-autorização cancelada |
| T16 | Mesmo evento entregue duas vezes | processado uma vez |
| T17 | Venda no PDV e reserva no app no mesmo segundo | disponível nunca negativo |
| T18 | Evento do CDC mais antigo chega depois de um mais novo | descartado (`versao_cdc`) |
| T19 | Pedido via monólito na etapa 4 (`QT_RESERVADA_WEB`) | somado às reservas do Estoque novo |
| T20 | Divisão de tráfego 10% por CPF | mesmo CPF sempre no mesmo caminho |
| T21 | Descontos muda o nome de um campo | verificação do Pact falha no build do Descontos |
| T22 | Rastreamento do exemplo da seção 18 | um único rastreamento do app até a captura |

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
| `legado-db` | `postgres:16-alpine` (com `wal_level=logical`) | não | Banco do monólito |
| `monolito` | build local | não | Monólito simulado |
| `servicos-db` | `postgres:16-alpine` | não | Um banco por serviço (mesma instância só no ambiente local) |
| `opensearch` | `opensearchproject/opensearch:2.18.0` | não | Busca |
| `redis` | `redis:7.4-alpine` | não | Disponibilidade e cache |
| `kafka` | `apache/kafka:3.9.0` | não | Eventos |
| `connect` | `quay.io/debezium/connect:3.0` | não | Kafka Connect com Debezium |
| `topicos` | `apache/kafka:3.9.0` | — | Cria os tópicos e termina |
| `conectores` | `curlimages/curl:8.11.0` | — | Registra os conectores, espera rodarem e termina |
| `catalogo`, `estoque`, `pedidos`, `pagamentos`, `descontos`, `lojas`, `bff` | build local | não | Serviços |
| `pbm`, `pagamento-externo` | `wiremock/wiremock:3.9.1` | não | Externos simulados |
| `jaeger` | `jaegertracing/all-in-one:1.62.0` | **16686** (interface) | Rastreamento |
| `apisix` | `apache/apisix:3.11.0-debian` | **9080** | Gateway (a figueira) |
| `pact-broker` + `pact-db` (perfil `contratos`) | `pactfoundation/pact-broker:2.124.0-pactbroker2.112.0` | **9292** | Contratos |

### 22.2 `docker-compose.yml`

```yaml
name: balcao

x-java: &java
  restart: unless-stopped
  networks: [interna]
  mem_limit: 768m
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8080/health/ready"]
    interval: 10s
    timeout: 3s
    retries: 30
    start_period: 60s

x-otel: &otel
  OTEL_EXPORTER_OTLP_ENDPOINT: http://jaeger:4318
  OTEL_TRACES_EXPORTER: otlp
  OTEL_METRICS_EXPORTER: none
  OTEL_LOGS_EXPORTER: none
  # A consumer works on one event at a time, so its span continues the trace of that event (section 18.7).
  OTEL_INSTRUMENTATION_MESSAGING_EXPERIMENTAL_RECEIVE_TELEMETRY_ENABLED: "false"

x-servico-db: &servico-db
  servicos-db: { condition: service_healthy }
  topicos: { condition: service_completed_successfully }

services:
  # ---------- legado ----------
  legado-db:
    image: postgres:16-alpine
    command: ["postgres", "-c", "wal_level=logical", "-c", "max_replication_slots=4", "-c", "max_wal_senders=4"]
    environment:
      POSTGRES_DB: balcao_legado
      POSTGRES_USER: ${LEGADO_DB_USER}
      POSTGRES_PASSWORD: ${LEGADO_DB_PASSWORD}
      DEBEZIUM_DB_PASSWORD: ${DEBEZIUM_DB_PASSWORD}
    volumes:
      - legado-dados:/var/lib/postgresql/data
      - ./docker/db/legado:/docker-entrypoint-initdb.d:ro
    healthcheck:
      # Over TCP: while the initialization scripts run, the server answers only on the socket.
      test: ["CMD-SHELL", "pg_isready -h localhost -U ${LEGADO_DB_USER} -d balcao_legado"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  monolito:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: monolito-simulado } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: monolito
      DB_URL: jdbc:postgresql://legado-db:5432/balcao_legado
      DB_USER: ${LEGADO_DB_USER}
      DB_PASSWORD: ${LEGADO_DB_PASSWORD}
      PBM_URL: http://pbm:8080
      PBM_TEMPO_LIMITE_MS: "3000"
      CPF_HASH_SEGREDO: ${CPF_HASH_SEGREDO}
      CPF_CIFRA_SEGREDO: ${CPF_CIFRA_SEGREDO}
    depends_on:
      legado-db: { condition: service_healthy }
      pbm: { condition: service_healthy }

  # ---------- infraestrutura dos serviços novos ----------
  servicos-db:
    image: postgres:16-alpine
    command: ["postgres", "-c", "wal_level=logical", "-c", "max_replication_slots=8", "-c", "max_wal_senders=8"]
    environment:
      POSTGRES_USER: ${SERVICOS_DB_ADMIN}
      POSTGRES_PASSWORD: ${SERVICOS_DB_ADMIN_PASSWORD}
      ESTOQUE_DB_PASSWORD: ${ESTOQUE_DB_PASSWORD}
      PEDIDOS_DB_PASSWORD: ${PEDIDOS_DB_PASSWORD}
      PAGAMENTOS_DB_PASSWORD: ${PAGAMENTOS_DB_PASSWORD}
      DESCONTOS_DB_PASSWORD: ${DESCONTOS_DB_PASSWORD}
      LOJAS_DB_PASSWORD: ${LOJAS_DB_PASSWORD}
      DEBEZIUM_DB_PASSWORD: ${DEBEZIUM_DB_PASSWORD}
    volumes:
      - servicos-dados:/var/lib/postgresql/data
      - ./docker/db/servicos:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -h localhost -U ${SERVICOS_DB_ADMIN}"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  opensearch:
    image: opensearchproject/opensearch:2.18.0
    environment:
      discovery.type: single-node
      DISABLE_SECURITY_PLUGIN: "true"
      DISABLE_INSTALL_DEMO_CONFIG: "true"
      OPENSEARCH_JAVA_OPTS: -Xms512m -Xmx512m
    volumes:
      - opensearch-dados:/usr/share/opensearch/data
    healthcheck:
      test: ["CMD-SHELL", "curl -fs http://localhost:9200/_cluster/health | grep -qE '\"status\":\"(green|yellow)\"'"]
      interval: 10s
      timeout: 5s
      retries: 30
    networks: [interna]

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--requirepass", "${REDIS_PASSWORD}"]
    environment:
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "redis-cli -a \"$$REDIS_PASSWORD\" --no-auth-warning ping | grep PONG"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  kafka:
    image: apache/kafka:3.9.0
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_LISTENERS: PLAINTEXT://:9092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"     # the topics are created by docker/kafka/topicos.sh
      KAFKA_LOG_DIRS: /var/lib/kafka/data
    volumes:
      - kafka-dados:/var/lib/kafka/data
    healthcheck:
      test: ["CMD-SHELL", "/opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092 >/dev/null 2>&1"]
      interval: 10s
      timeout: 10s
      retries: 20
    networks: [interna]

  topicos:
    image: apache/kafka:3.9.0
    entrypoint: ["/bin/bash", "/topicos.sh"]
    volumes:
      - ./docker/kafka/topicos.sh:/topicos.sh:ro
    depends_on:
      kafka: { condition: service_healthy }
    restart: "no"
    networks: [interna]

  connect:
    image: quay.io/debezium/connect:3.0
    environment:
      BOOTSTRAP_SERVERS: kafka:9092
      GROUP_ID: balcao-connect
      CONFIG_STORAGE_TOPIC: _connect_configs
      OFFSET_STORAGE_TOPIC: _connect_offsets
      STATUS_STORAGE_TOPIC: _connect_status
      CONFIG_STORAGE_REPLICATION_FACTOR: 1
      OFFSET_STORAGE_REPLICATION_FACTOR: 1
      STATUS_STORAGE_REPLICATION_FACTOR: 1
      HEAP_OPTS: -Xms256m -Xmx768m
      # The connectors carry ${env:DEBEZIUM_DB_PASSWORD}: the password stays out of the Connect API and topics.
      CONNECT_CONFIG_PROVIDERS: env
      CONNECT_CONFIG_PROVIDERS_ENV_CLASS: org.apache.kafka.common.config.provider.EnvVarConfigProvider
      DEBEZIUM_DB_PASSWORD: ${DEBEZIUM_DB_PASSWORD}
    depends_on:
      topicos: { condition: service_completed_successfully }
      legado-db: { condition: service_healthy }
      servicos-db: { condition: service_healthy }
    healthcheck:
      test: ["CMD-SHELL", "curl -fs http://localhost:8083/connectors"]
      interval: 10s
      timeout: 5s
      retries: 30
    networks: [interna]

  conectores:
    image: curlimages/curl:8.11.0
    entrypoint: ["/bin/sh", "/conectores/registrar.sh"]
    volumes:
      - ./docker/debezium/conectores:/conectores:ro
    depends_on:
      connect: { condition: service_healthy }
      pedidos: { condition: service_healthy }      # the migrations create the outbox and its publication
      estoque: { condition: service_healthy }
      pagamentos: { condition: service_healthy }
      lojas: { condition: service_healthy }
    restart: "no"
    networks: [interna]

  # ---------- serviços novos ----------
  catalogo:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-catalogo } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: catalogo
      OPENSEARCH_URL: http://opensearch:9200
      KAFKA_BOOTSTRAP: kafka:9092
    depends_on:
      opensearch: { condition: service_healthy }
      topicos: { condition: service_completed_successfully }

  estoque:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-estoque } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: estoque
      DB_URL: jdbc:postgresql://servicos-db:5432/estoque
      DB_USER: estoque
      DB_PASSWORD: ${ESTOQUE_DB_PASSWORD}
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      LOJAS_URL: http://lojas:8080
      MONOLITO_URL: http://monolito:8080
    depends_on:
      <<: *servico-db
      redis: { condition: service_healthy }

  pedidos:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-pedidos } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: pedidos
      DB_URL: jdbc:postgresql://servicos-db:5432/pedidos
      DB_USER: pedidos
      DB_PASSWORD: ${PEDIDOS_DB_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      ESTOQUE_URL: http://estoque:8080
    depends_on: *servico-db

  pagamentos:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-pagamentos } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: pagamentos
      DB_URL: jdbc:postgresql://servicos-db:5432/pagamentos
      DB_USER: pagamentos
      DB_PASSWORD: ${PAGAMENTOS_DB_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      GATEWAY_PAGAMENTO_URL: http://pagamento-externo:8080
      DESCONTOS_URL: http://descontos:8080
    depends_on:
      <<: *servico-db
      pagamento-externo: { condition: service_healthy }

  descontos:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-descontos } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: descontos
      DB_URL: jdbc:postgresql://servicos-db:5432/descontos
      DB_USER: descontos
      DB_PASSWORD: ${DESCONTOS_DB_PASSWORD}
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      PBM_URL: http://pbm:8080
      CPF_HASH_SEGREDO: ${CPF_HASH_SEGREDO}
      CPF_CIFRA_SEGREDO: ${CPF_CIFRA_SEGREDO}
    depends_on:
      servicos-db: { condition: service_healthy }
      redis: { condition: service_healthy }
      pbm: { condition: service_healthy }

  lojas:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-lojas } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: lojas
      DB_URL: jdbc:postgresql://servicos-db:5432/lojas
      DB_USER: lojas
      DB_PASSWORD: ${LOJAS_DB_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      PAGAMENTOS_URL: http://pagamentos:8080
    depends_on: *servico-db

  bff:
    <<: *java
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: bff-app } }
    environment:
      <<: *otel
      OTEL_SERVICE_NAME: bff-app
      CATALOGO_URL: http://catalogo:8080
      ESTOQUE_URL: http://estoque:8080
      PEDIDOS_URL: http://pedidos:8080
      DESCONTOS_URL: http://descontos:8080
      LOJAS_URL: http://lojas:8080
    depends_on:
      catalogo: { condition: service_healthy }
      estoque: { condition: service_healthy }
      pedidos: { condition: service_healthy }
      descontos: { condition: service_healthy }

  # ---------- externos simulados ----------
  pbm:
    image: wiremock/wiremock:3.9.1
    command: ["--disable-banner"]
    volumes:
      - ./docker/wiremock/pbm/mappings:/home/wiremock/mappings:ro
    healthcheck:
      test: ["CMD", "curl", "-fs", "http://localhost:8080/__admin/health"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  pagamento-externo:
    image: wiremock/wiremock:3.9.1
    command: ["--disable-banner"]
    volumes:
      - ./docker/wiremock/pagamento/mappings:/home/wiremock/mappings:ro
    healthcheck:
      test: ["CMD", "curl", "-fs", "http://localhost:8080/__admin/health"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  # ---------- observabilidade e borda ----------
  jaeger:
    image: jaegertracing/all-in-one:1.62.0
    environment:
      COLLECTOR_OTLP_ENABLED: "true"
    ports:
      - "127.0.0.1:16686:16686"
    networks: [interna]

  apisix:
    image: apache/apisix:3.11.0-debian
    # Standalone mode comes from config.yaml (config_provider: yaml); APISIX_STAND_ALONE would make the
    # entrypoint rewrite the read-only config.yaml.
    volumes:
      - ./docker/apisix/apisix.yaml:/usr/local/apisix/conf/apisix.yaml:ro
      - ./docker/apisix/config.yaml:/usr/local/apisix/conf/config.yaml:ro
    depends_on:
      monolito: { condition: service_healthy }
      bff: { condition: service_healthy }
      lojas: { condition: service_healthy }
    ports:
      - "9080:9080"
    networks: [interna]

  # ---------- contratos (opcional) ----------
  pact-db:
    image: postgres:16-alpine
    profiles: [contratos]
    environment:
      POSTGRES_DB: pact
      POSTGRES_USER: pact
      POSTGRES_PASSWORD: ${PACT_DB_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -h localhost -U pact -d pact"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  pact-broker:
    image: pactfoundation/pact-broker:2.124.0-pactbroker2.112.0
    profiles: [contratos]
    environment:
      PACT_BROKER_DATABASE_URL: postgres://pact:${PACT_DB_PASSWORD}@pact-db/pact
      PACT_BROKER_BASIC_AUTH_USERNAME: ${PACT_BROKER_USER}
      PACT_BROKER_BASIC_AUTH_PASSWORD: ${PACT_BROKER_PASSWORD}
    depends_on:
      pact-db: { condition: service_healthy }
    ports:
      - "127.0.0.1:9292:9292"
    networks: [interna]

volumes:
  legado-dados:
  servicos-dados:
  opensearch-dados:
  kafka-dados:

networks:
  interna:
```

**Observação:** no ambiente local, os bancos dos serviços novos ficam numa **mesma instância** do PostgreSQL, com **bancos e usuários separados** (um não enxerga o outro). Em produção, cada serviço teria a sua instância. A separação lógica já garante a regra "nenhum serviço lê o banco de outro".

### 22.3 `docker/Dockerfile`

```dockerfile
# One build for all the modules: the stage does not depend on MODULO, so the eight images share it.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
# The same build serves Java and Kotlin (kotlin-maven-plugin in the pom of Descontos).
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S balcao && adduser -S balcao -G balcao
ADD --chmod=644 --checksum=sha256:d05f6e36fac8db629263a6aaec2841cc934d064d7b19bfe38425b604b8b54926 https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v2.10.0/opentelemetry-javaagent.jar /opt/opentelemetry-javaagent.jar
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*-exec.jar /app/app.jar
USER balcao
EXPOSE 8080
ENTRYPOINT ["java", "-javaagent:/opt/opentelemetry-javaagent.jar", "-XX:MaxRAMPercentage=50", "-jar", "/app/app.jar"]
```

O **agente do OpenTelemetry** instrumenta o monólito simulado e os serviços **sem mudar código**. É o que permite a etapa 1 da migração (observabilidade) no monólito real.

### 22.4 Conectores do Debezium

`docker/debezium/conectores/legado.json` (CDC do monólito):

```json
{
  "connector.class": "io.debezium.connector.postgresql.PostgresConnector",
  "plugin.name": "pgoutput",
  "database.hostname": "legado-db",
  "database.port": "5432",
  "database.user": "debezium",
  "database.password": "${env:DEBEZIUM_DB_PASSWORD}",
  "database.dbname": "balcao_legado",
  "topic.prefix": "legado",
  "slot.name": "balcao_legado_cdc",
  "publication.name": "balcao_legado_pub",
  "publication.autocreate.mode": "disabled",
  "table.include.list": "public.produto,public.preco,public.estoque_loja",
  "column.exclude.list": "public.produto.cd_fornecedor_interno",
  "snapshot.mode": "initial",
  "decimal.handling.mode": "string",
  "tombstones.on.delete": "false",
  "heartbeat.interval.ms": "5000",
  "poll.interval.ms": "100",
  "key.converter": "org.apache.kafka.connect.json.JsonConverter",
  "key.converter.schemas.enable": "false",
  "value.converter": "org.apache.kafka.connect.json.JsonConverter",
  "value.converter.schemas.enable": "false"
}
```

`docker/debezium/conectores/outbox-pedidos.json` (um por serviço que publica eventos):

```json
{
  "connector.class": "io.debezium.connector.postgresql.PostgresConnector",
  "plugin.name": "pgoutput",
  "database.hostname": "servicos-db",
  "database.port": "5432",
  "database.user": "debezium",
  "database.password": "${env:DEBEZIUM_DB_PASSWORD}",
  "database.dbname": "pedidos",
  "topic.prefix": "outbox-pedidos",
  "slot.name": "outbox_pedidos",
  "publication.name": "outbox_pub",
  "publication.autocreate.mode": "disabled",
  "table.include.list": "public.outbox",
  "snapshot.mode": "initial",
  "tombstones.on.delete": "false",
  "heartbeat.interval.ms": "10000",
  "poll.interval.ms": "100",
  "key.converter": "org.apache.kafka.connect.storage.StringConverter",
  "value.converter": "org.apache.kafka.connect.storage.StringConverter",
  "transforms": "outbox",
  "transforms.outbox.type": "io.debezium.transforms.outbox.EventRouter",
  "transforms.outbox.predicate": "daOutbox",
  "transforms.outbox.route.by.field": "aggregate_type",
  "transforms.outbox.route.topic.replacement": "balcao.${routedByValue}",
  "transforms.outbox.table.field.event.key": "aggregate_id",
  "transforms.outbox.table.fields.additional.placement": "type:header:tipo,traceparent:header:traceparent",
  "predicates": "daOutbox",
  "predicates.daOutbox.type": "org.apache.kafka.connect.transforms.predicates.TopicNameMatches",
  "predicates.daOutbox.pattern": ".*\\.public\\.outbox"
}
```

`docker/debezium/conectores/registrar.sh`:

```sh
#!/bin/sh
# PUT creates the connector or updates it, so this can run again at any time.
set -eu
CONNECT=http://connect:8083/connectors

registrar() {
  curl -fsS -X PUT -H "Content-Type: application/json" --data "@$1" "$CONNECT/$2/config" >/dev/null
}

# A wrong password or a missing publication only shows up in the state of the task.
esperar() {
  tentativa=0
  until estado=$(curl -fsS "$CONNECT/$1/status") && [ "$(echo "$estado" | grep -o RUNNING | wc -l)" -eq 2 ]; do
    tentativa=$((tentativa + 1))
    if [ "$tentativa" -ge 30 ]; then
      echo "conector $1 não iniciou: $estado" >&2
      exit 1
    fi
    sleep 1
  done
}

for arquivo in /conectores/*.json; do
  nome=$(basename "$arquivo" .json)
  registrar "$arquivo" "$nome"
  esperar "$nome"
  echo "conector $nome rodando"
done
```

O `PUT .../config` cria o conector se não existir e atualiza se existir, então o script pode rodar várias vezes. A tabela `outbox` de cada serviço tem uma coluna `traceparent`, que vira cabeçalho da mensagem: é assim que o rastreamento atravessa a saga (seção 18.7).

### 22.5 `docker/apisix/apisix.yaml` (a figueira no fim da etapa 4)

```yaml
# The strangler fig (section 8). Each step of the migration is a route added here, above the one of the monolith.
plugin_configs:
  # Section 13.2: the signature is checked here and again in each service. The monolith still issues the tokens.
  - id: com-token
    plugins:
      openid-connect:
        client_id: gateway
        client_secret: nao-usado-com-bearer-only
        discovery: http://monolito:8080/.well-known/openid-configuration
        bearer_only: true
        use_jwks: true
        token_signing_alg_values_expected: RS256
        set_userinfo_header: false
        set_id_token_header: false
        set_access_token_header: false
      # Per customer, or per address for the staff, whose tokens carry no CPF.
      limit-count: { count: 300, time_window: 60, rejected_code: 429, key_type: var, key: http_x_cliente_cpf_hash }

routes:
  # Step 2: search and products.
  - id: catalogo
    uris: ["/api/busca", "/api/produtos/*"]
    priority: 10
    upstream: { type: roundrobin, nodes: { "catalogo:8080": 1 } }

  # Step 3: availability.
  - id: disponibilidade
    uri: /api/disponibilidade/*
    priority: 10
    upstream: { type: roundrobin, nodes: { "estoque:8080": 1 } }

  # Step 4: new orders, split by customer. The group comes from the global rule below.
  - id: app-pedidos
    uri: /api/app/pedidos
    priority: 10
    plugin_config_id: com-token
    plugins:
      traffic-split:
        rules:
          - match:
              - vars: [["http_x_grupo_migracao", "==", "novo"]]
            weighted_upstreams:
              - upstream: { type: roundrobin, nodes: { "bff:8080": 1 } }
                weight: 1
    upstream: { type: roundrobin, nodes: { "monolito:8080": 1 } }

  # An order ends on the side where it started, even when the percentage changes in between.
  - id: app-pedido-do-monolito
    uri: /api/app/pedidos/W-*
    priority: 20
    plugin_config_id: com-token
    upstream: { type: roundrobin, nodes: { "monolito:8080": 1 } }

  - id: app-telas
    uris: ["/api/app/pedidos/*", "/api/app/produtos/*"]
    priority: 10
    plugin_config_id: com-token
    upstream: { type: roundrobin, nodes: { "bff:8080": 1 } }

  # The directory of stores is public; the tablet of the store is not.
  - id: lojas
    uri: /api/lojas
    priority: 10
    upstream: { type: roundrobin, nodes: { "lojas:8080": 1 } }

  - id: tablet
    uri: /api/lojas/*
    priority: 10
    plugin_config_id: com-token
    upstream: { type: roundrobin, nodes: { "lojas:8080": 1 } }

  - id: login
    uri: /api/login
    priority: 10
    plugins:
      limit-count: { count: 30, time_window: 60, rejected_code: 429, key_type: var, key: remote_addr }
    upstream: { type: roundrobin, nodes: { "monolito:8080": 1 } }

  # All the rest is still in the monolith. Only /api: the test till, the integration and /health stay inside.
  - id: monolito
    uri: /api/*
    priority: 0
    upstream: { type: roundrobin, nodes: { "monolito:8080": 1 } }

global_rules:
  - id: 1
    plugins:
      opentelemetry: { sampler: { name: always_on } }
      # The migration group is stable: the same CPF always falls on the same side (T20). scripts/migracao.sh changes
      # the percentage. What the client sends in these headers is overwritten.
      serverless-pre-function:
        phase: rewrite
        functions:
          - |
            local core = require("apisix.core")
            local PERCENTUAL_NOVO = 100

            -- The signature is checked by the openid-connect plugin of the route; here the claim only picks a side.
            local function cpf_hash(ctx)
              local token = (core.request.header(ctx, "authorization") or ""):match("^[Bb]earer%s+[^.]+%.([^.]+)%.")
              if not token then return "" end
              local texto = ngx.decode_base64((token:gsub("-", "+"):gsub("_", "/")) .. ("="):rep(-#token % 4))
              local claims = texto and core.json.decode(texto)
              return type(claims) == "table" and type(claims.cpf_hash) == "string" and claims.cpf_hash or ""
            end

            return function(conf, ctx)
              local cpf = cpf_hash(ctx)
              local grupo = (ngx.crc32_short(cpf) % 100) < PERCENTUAL_NOVO and "novo" or "legado"
              core.request.set_header(ctx, "x-cliente-cpf-hash", cpf)
              core.request.set_header(ctx, "x-grupo-migracao", grupo)
            end
#END
```

**Como avançar a migração:** `./scripts/migracao.sh 10`, depois `50` e `100`, que troca o `PERCENTUAL_NOVO`. Para reverter, `./scripts/migracao.sh 0`. O APISIX em modo *standalone* recarrega o arquivo sozinho, **sem reiniciar e sem deploy de serviço**. O CPF nunca aparece aqui: o *token* traz só o *hash* dele (`cpf_hash`).

### 22.6 `.env.exemplo`

```dotenv
LEGADO_DB_USER=balcao
LEGADO_DB_PASSWORD=troque-esta-senha
SERVICOS_DB_ADMIN=admin
SERVICOS_DB_ADMIN_PASSWORD=troque-esta-senha
ESTOQUE_DB_PASSWORD=troque-esta-senha
PEDIDOS_DB_PASSWORD=troque-esta-senha
PAGAMENTOS_DB_PASSWORD=troque-esta-senha
DESCONTOS_DB_PASSWORD=troque-esta-senha
LOJAS_DB_PASSWORD=troque-esta-senha
DEBEZIUM_DB_PASSWORD=troque-esta-senha
REDIS_PASSWORD=troque-esta-senha
# The monolith and Descontos share these two: the hash finds a customer without storing the CPF, and the cipher
# carries the CPF in the token in a way only Descontos can open.
CPF_HASH_SEGREDO=gere-com-openssl-rand-base64-32
CPF_CIFRA_SEGREDO=gere-outro-com-openssl-rand-base64-32
PACT_DB_PASSWORD=troque-esta-senha
PACT_BROKER_USER=pact
PACT_BROKER_PASSWORD=troque-esta-senha
```

### 22.7 Roteiro de teste depois de subir

```bash
# 1. subir
docker compose up -d --build

# 2. tudo de uma vez: os passos abaixo e o exemplo da seção 18, conferindo cada resposta
./scripts/roteiro.sh

# 3. ver os conectores do Debezium rodando
docker compose logs conectores
docker compose exec connect curl -s "localhost:8083/connectors?expand=status"

# 4. busca com erro de digitação (vai para o Catálogo novo)
curl -s "localhost:9080/api/busca?q=arteiris%2050"

# 5. disponibilidade perto da Aldeota (vai para o Estoque novo)
curl -s "localhost:9080/api/disponibilidade/7891000100103?lat=-3.7372&lon=-38.5020"

# 6. venda no balcão pelo PDV de teste do monólito e o CDC chegando ao Estoque
docker compose exec monolito wget -qO- --post-data='{"loja":12,"sku":"7891000100103","qtd":2}' \
  --header='content-type: application/json' localhost:8080/pdv-teste/venda
curl -s "localhost:9080/api/disponibilidade/7891000100103?lat=-3.7372&lon=-38.5020"

# 7. derrubar o PBM (modo falha do WireMock) e ver o circuito abrir; para voltar, o estado "Started"
docker compose exec pbm curl -s -X PUT localhost:8080/__admin/scenarios/pbm/state -d '{"state":"fora"}'
docker compose logs -f descontos | grep -i circuit

# 8. o rastreamento do pedido
#    abrir http://localhost:16686 e buscar pelo serviço bff-app

# 9. contratos (opcional)
./scripts/publicar-contratos.sh
#    abrir http://localhost:9292 (usuário e senha do .env)
```

---

## 23. Plano de implementação

As etapas seguem o plano de migração da seção 8.

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Monólito simulado, banco legado, APISIX roteando tudo para o monólito | Monólito atendendo pelo gateway |
| 2 | Agente OpenTelemetry e Jaeger | Rastreamentos do monólito no Jaeger |
| 3 | Debezium no legado, Catálogo com OpenSearch e camada anticorrupção | T01–T03 verdes. Rota de busca no Catálogo |
| 4 | Estoque com comandos e consulta | T04, T05, T17, T18 verdes |
| 5 | Pedidos, Pagamentos, Lojas, BFF, outbox e saga | T06, T07, T13–T16 verdes |
| 6 | Divisão de tráfego 10% e reservas do legado | T19 e T20 verdes |
| 7 | Descontos em Kotlin com Resilience4j | T08–T12 verdes |
| 8 | Pact e Pact Broker | T21 verde |
| 9 | Exemplo completo | T22 verde, exemplo da seção 18 reproduzido |

---

## 24. Ponte para os próximos backends

| Backend | O que acrescenta ao Balcão |
|---|---|
| **18: plataforma CNCF e *serverless*** | Os 7 serviços e o monólito vão para **Kubernetes**: implantação por GitOps, malha de serviços (TLS mútuo e novas tentativas fora do código), escala automática pela fila do Kafka e funções *serverless* para tarefas esporádicas |
| **19: arquitetura acelerada por IA** | Usar IA para apoiar a modelagem, escrever e revisar ADRs, montar POCs e casos de uso, com os cuidados de revisão humana |

Comparado com a **Trilha** (backend 08), que nasceu em microsserviços, o Balcão mostra o caso mais comum no mercado: **chegar** aos microsserviços a partir de um sistema que já existe, sem parar, e sem precisar matar o sistema antigo inteiro.

---

## 25. Glossário

| Termo | Significado |
|---|---|
| Figueira estranguladora (*strangler fig*) | Migração incremental em que um intermediário passa funcionalidades do sistema antigo para o novo, uma a uma |
| Camada anticorrupção | Tradutores que impedem o modelo do sistema antigo de contaminar o novo |
| CDC (*Change Data Capture*) | Captura das mudanças de um banco, lidas do log de transações, como eventos |
| Debezium | Ferramenta de CDC que roda no Kafka Connect |
| *Transactional outbox* | Gravar o evento numa tabela na mesma transação da mudança, para publicar depois sem perder |
| Banco por serviço | Cada serviço tem o seu banco, inacessível aos outros |
| Persistência poliglota | Usar bancos diferentes conforme a necessidade de cada serviço |
| Saga coreografada | Transação entre serviços em que cada um reage a eventos, sem coordenador central |
| CQRS | Separar o modelo de escrita (comandos) do de leitura (consultas) |
| BFF | Serviço de borda feito para um cliente específico (o app) |
| *Circuit breaker* | Interrompe chamadas a uma dependência que está falhando e usa um plano B |
| *Bulkhead* | Limita os recursos que uma dependência pode ocupar, isolando falhas |
| Teste de contrato orientado ao consumidor | O consumidor declara o que espera, e o provedor verifica no seu build |
| Teste de caracterização | Grava o comportamento atual de um sistema para garantir que o novo faz igual |
| Lei de Conway | Sistemas tendem a reproduzir a estrutura de comunicação das organizações que os constroem |
| PBM | *Pharmacy Benefit Management*: programa de desconto de laboratório, por CPF |
| Pré-autorização | Reserva de um valor no cartão, cobrado (capturado) depois |
| Estoque de segurança | Quantidade que não é oferecida no app para cobrir a defasagem entre os sistemas |

---

## 26. Referências

**Bibliografia do Módulo 02 (Unidade 4)**

- NEWMAN, Sam. *Building Microservices*, 2ª ed., capítulos 1 a 4 (o que são, modelagem, decomposição do monólito, comunicação), 15 (organização e times) e 16 (arquiteto evolucionário).
- FOWLER, Susan. *Production-Ready Microservices*, capítulo 1 (padronização: estabilidade, confiabilidade, tolerância a falhas, documentação).
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- NEWMAN, Sam. *Monolith to Microservices* (figueira estranguladora, CDC, divisão de dados).
- RICHARDSON, Chris. *Microservices Patterns* (saga, CQRS, outbox, composição de API).
- EVANS, Eric. *Domain-Driven Design* (camada anticorrupção).
- FEATHERS, Michael. *Working Effectively with Legacy Code* (testes de caracterização).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).

**Documentação**

- Martin Fowler, *StranglerFigApplication*: https://martinfowler.com/bliki/StranglerFigApplication.html
- microservices.io, catálogo de padrões: https://microservices.io/patterns/
- Debezium, conector PostgreSQL e Outbox Event Router: https://debezium.io/documentation/
- Apache APISIX, `traffic-split`: https://apisix.apache.org/docs/apisix/plugins/traffic-split/
- OpenSearch: https://opensearch.org/docs/latest/
- Resilience4j: https://resilience4j.readme.io/
- Pact: https://docs.pact.io/
- OpenTelemetry Java agent: https://opentelemetry.io/docs/zero-code/java/agent/
- CloudEvents: https://cloudevents.io/
- AsyncAPI: https://www.asyncapi.com/
- Portaria SVS/MS 344/1998 (substâncias sujeitas a controle especial): https://bvsms.saude.gov.br/bvs/saudelegis/svs/1998/prt0344_12_05_1998_rep.html
- LGPD, Lei 13.709/2018: https://www.planalto.gov.br/ccivil_03/_ato2007-2010/2007/lei/l13709.htm

---

## 27. Como rodar

**Requisitos:** JDK 21 e Docker (Docker Desktop no Windows), com uns 8 GB livres para os contêineres. O Maven vem pelo `mvnw`.

```bash
# todos os testes: regras, caracterização, serviços com Testcontainers, CDC com Debezium, contratos e arquitetura
./mvnw verify

# o sistema inteiro
cp .env.exemplo .env
docker compose up --build -d

# o exemplo da seção 18 de ponta a ponta
./scripts/roteiro.sh
```

Cada execução do roteiro vende um Arteris da loja 12, que começa com 7. Para recomeçar do zero: `docker compose down -v`.

**Usuários** (fictícios, a senha é o próprio nome), em `POST /api/login`:

| Usuário | Papel | Para que serve |
|---|---|---|
| `juliana` | Cliente | Tem 35% no Arteris pelo programa do laboratório |
| `renata` | Cliente | Sem desconto |
| `bruno` | Balconista da loja 12 | Separa e entrega o que não exige receita |
| `fernanda` | Farmacêutica da loja 12 | Confere receitas |
| `marcos` | Farmacêutico da loja 14 | Mostra que uma loja não vê a outra |

No pedido, `"cartao": "tok_recusado"` simula o cartão recusado, e qualquer outro valor é aprovado.

**O que os testes cobrem**

| Casos | Onde | Como |
|---|---|---|
| T01, T03 | `TradutorDoProdutoTest`, `CatalogoIT` | Caracterização com 2.400 produtos gravados do monólito, e busca no OpenSearch |
| T02, T04, T05, T17, T18, T19 | `SaldoLojaTest`, `TradutorDoEstoqueTest`, `EstoqueIT` | Vendas e reservas simultâneas no PostgreSQL, CDC fora de ordem e reserva do monólito |
| T06, T07 | `PedidoTest`, `PedidosIT`, `PagamentosIT`, `LojasIT` | Regra no domínio, `422` na API, antimicrobiano sem passar pelo cartão |
| T08, T09, T10 | `PbmProtegidoTest` | WireMock com falha e atraso |
| T11, T12 | `PagamentosIT`, `LojasIT`, roteiro | Captura de 108,34 ou de 139,80 com aviso antes |
| T13 a T16 | `EstoqueIT`, `PagamentosIT`, `LojasIT`, `PedidosIT` | Cada serviço com a sua parte da compensação |
| T20 | Roteiro | O mesmo cliente sempre do mesmo lado com 0%, 10% e 100% |
| T21 | `CampoRenomeadoTest` | `percentual` renomeado reprova os contratos do BFF e de Pagamentos |
| T22 | Roteiro | Os oito componentes e a captura num rastreamento só do Jaeger |
| CDC | `CdcIT` | Venda no banco legado aparece na API em menos de 2 s, e o outbox vira mensagem com chave e rastro |

---

## 28. Decisões de implementação

Onde a implementação difere do texto acima, ou onde ele era omisso.

**Figueira e gateway**

1. **`APISIX_STAND_ALONE` saiu do Compose.** Com ela, o contêiner tenta reescrever o `config.yaml`, que é só leitura. O modo *standalone* vem do próprio `config.yaml` (`config_provider: yaml`).
2. **O grupo da migração sai do *token*.** O monólito põe o *hash* do CPF (`cpf_hash`) no *token*, e o gateway decide por ele. Os cabeçalhos `x-cliente-cpf-hash` e `x-grupo-migracao` enviados de fora são sobrescritos.
3. **Um pedido termina no lado em que começou.** O código do monólito começa com `W-`, e o gateway manda esses pedidos para ele. Os outros vão para o BFF, mesmo que a porcentagem volte a zero no meio do caminho.
4. **Só `/api/*` chega ao monólito.** O PDV de teste, a integração com o Estoque e a saúde ficam na rede interna.
5. **O repositório vem com 100%.** É o estado do exemplo da seção 18. O roteiro passa por 0%, 10% e 100% e devolve o valor inicial.
6. **O monólito ainda emite os *tokens*.** Login está entre o que sobra nele (seção 8.3). Os serviços conferem a assinatura pelo JWKS. A chave é gerada em memória, então reiniciar o monólito invalida os *tokens* abertos.

**CDC e eventos**

7. **O `PUT .../config` recebe só a configuração.** O formato `{name, config}` é o do `POST`. O `registrar.sh` também espera cada conector e a sua tarefa rodarem, porque senha errada só aparece no estado da tarefa.
8. **A senha do Debezium é lida do ambiente pelo Connect** (`${env:...}`). Assim ela não aparece na API do Connect nem nos tópicos internos dele.
9. **Publicações criadas com as tabelas.** O usuário do Debezium só lê as tabelas capturadas, e em `produto` nem a coluna do fornecedor. `publication.autocreate.mode` fica desligado.
10. **Tópicos criados por um script**, e a criação automática desligada: um nome errado falha em vez de criar um tópico que ninguém lê. Os tópicos do legado são compactados, então um leitor novo começa do último estado de cada linha.
11. **Batimento do Debezium.** Numa loja sem vendas não há evento, e o silêncio pareceria atraso. O conector manda um sinal a cada 5 s, e é por ele que o Estoque sabe se está há mais de 30 s sem notícias (`consulteALoja`).
12. **Eventos que faltavam na seção 11.2**, já incluídos na tabela: `PagamentoNaRetirada` (RN03), `PedidoEmSeparacao` (leva o prazo da RN08), `CancelamentoSolicitado`, `PedidoCancelado`, `PedidoDevolvido` e `ReservaEmRisco`.
13. **`PedidoCriado` leva o que Pagamentos e Lojas precisam**, e eles guardam a sua cópia. Como os tópicos são independentes, uma reserva pode chegar antes do pedido: o consumidor tenta de novo por até 1 minuto, e depois a mensagem vai para o tópico `.dlt`.
14. **O status do pedido só avança.** Um evento atrasado de outro tópico descreve algo que o pedido já passou, e é ignorado.

**Regras**

15. **Quem decide o cancelamento é Lojas.** Retirar, expirar e cancelar travam a mesma linha, então um pedido cancelado no app nunca também é entregue.
16. **A retirada baixa o estoque físico no monólito.** O PDV ainda é dono do `ESTOQUE_LOJA`. O Estoque mantém a reserva até o monólito confirmar a baixa, para a unidade não voltar a aparecer como disponível no intervalo. Essa baixa é feita por uma rotina, com um rastreamento próprio.
17. **Aviso do valor cheio (RN12).** Com o desconto ainda pendente, a retirada responde `409` com o valor, e só segue com `aceitaValorCheio`. Um desconto obtido na prévia fica gravado: o valor dito à cliente é o cobrado.
18. **O arredondamento é no preço final.** 35% sobre 89,90 dá 58,44, e o desconto é a diferença (31,46), como na seção 18.6.
19. **Pagamentos chama o gateway fora da transação.** Cada chamada tem uma chave de idempotência por pedido e operação, então repetir o evento não cobra duas vezes.

**Segurança e LGPD**

20. **Dois segredos para o CPF.** `CPF_HASH_SEGREDO` gera o *hash* que identifica o cliente, e `CPF_CIFRA_SEGREDO` cifra o CPF no *token* (`cpf_ref`). Só Descontos consegue abrir, e os outros serviços carregam o valor sem poder ler. Por isso a consulta usa `cliente`, e não `cpf`.
21. **O código de retirada não aparece no tablet.** Ele precisa vir da cliente.

**Build e testes**

22. **Um estágio de build para as oito imagens.** O Dockerfile compila tudo de uma vez, e o Docker reaproveita o estágio. O agente do OpenTelemetry é baixado com a soma SHA-256 conferida.
23. **Pacts versionados em `contratos/pacts`.** Os provedores verificam os contratos da pasta, sem depender de um broker no ar, e a CI falha se um consumidor mudar o contrato sem versionar. O Pact Broker é opcional, e serve para ver os contratos e a rede de dependências.
24. **Imagem do Pact Broker.** A etiqueta `2.112.0` não existe; a equivalente é `2.124.0-pactbroker2.112.0`.
25. **Cenário do WireMock.** O estado é trocado com `PUT`, e não `POST`.
