# Volta: plataforma de cashback (backend orientado a eventos)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em eventos**
> Quinto backend da série do curso. O domínio segue as plataformas de cashback que já existem no mercado, como Méliuz: o usuário compra numa loja parceira, recebe parte do valor de volta e pode sacar por PIX. O nome "Volta", as lojas e as pessoas deste documento são fictícios.
> **Tecnologias combinadas:** Kafka (broker de eventos), PostgreSQL (dados de cada serviço), Redis (contadores, cache e filtros rápidos) e Docker Compose (sobe tudo com um comando).

**Status:** implementado. As dez etapas do [plano](#21-plano-de-implementação) estão concluídas, com 200 testes verdes e os casos T01 a T31 cobertos. Cada serviço roda contra PostgreSQL, Kafka e Redis de verdade (Testcontainers), o isolamento entre serviços é verificado pelo ArchUnit e o roteiro da seção 16 roda de ponta a ponta com e sem Redis. Para rodar, veja [Como rodar](#25-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#26-decisões-de-implementação). A comparação de desempenho com uma versão sem Kafka e Redis, feita na branch `volta-sem-kafka-redis`, está em [Comparação sem Kafka e Redis](#27-comparação-sem-kafka-e-redis).

---

## English

**Volta** is a cashback platform. Users buy from partner stores, receive part of the amount back and withdraw it through PIX, the Brazilian instant payment system. Six services handle purchases, fraud checks, cashback, wallet, engagement and notifications, and they communicate only through Kafka events.

**Tech stack:** Java 21, Spring Boot, Spring Cloud Gateway, Apache Kafka, PostgreSQL, Redis, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Reliable messaging:** transactional outbox, idempotent consumers, retries and a dead-letter queue for each topic.
- **One database per service,** with the isolation checked by architecture tests.
- **Redis is optional at runtime:** it speeds up fraud checks, balances and rankings, and the system loses no data if it goes down.
- **Signed webhooks** for the partner stores and the simulated PIX provider.
- **200 automated tests,** including the full purchase flow with and without Redis.
- **Performance comparison** with an experimental version that uses neither Kafka nor Redis.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify                                        # all tests
cp .env.exemplo .env && docker compose up --build    # the whole system
```

The API documentation is at `http://localhost:8080/swagger-ui.html`. Click *Authorize* and use one of the local keys, `chave-app-local` or `chave-painel-local`.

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
6. [Atributos de qualidade](#6-atributos-de-qualidade)
7. [Arquitetura orientada a eventos](#7-arquitetura-orientada-a-eventos)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [Catálogo de eventos](#9-catálogo-de-eventos)
10. [Garantias de entrega: outbox, idempotência, ordem e erros](#10-garantias-de-entrega-outbox-idempotência-ordem-e-erros)
11. [Redis: onde entra e onde não entra](#11-redis-onde-entra-e-onde-não-entra)
12. [ADR-005: eventos com Kafka, dados por serviço e Redis como apoio](#12-adr-005-eventos-com-kafka-dados-por-serviço-e-redis-como-apoio)
13. [Estrutura de repositório e pacotes](#13-estrutura-de-repositório-e-pacotes)
14. [Ciclos de vida](#14-ciclos-de-vida)
15. [API REST](#15-api-rest)
16. [Exemplo completo: a compra de um tênis](#16-exemplo-completo-a-compra-de-um-tênis)
17. [Tratamento de erros](#17-tratamento-de-erros)
18. [Segurança](#18-segurança)
19. [Estratégia de testes](#19-estratégia-de-testes)
20. [Como rodar com Docker](#20-como-rodar-com-docker)
21. [Plano de implementação](#21-plano-de-implementação)
22. [Evolução nas próximas unidades](#22-evolução-nas-próximas-unidades)
23. [Glossário](#23-glossário)
24. [Referências](#24-referências)
25. [Como rodar](#25-como-rodar)
26. [Decisões de implementação](#26-decisões-de-implementação)
27. [Comparação sem Kafka e Redis](#27-comparação-sem-kafka-e-redis)

---

## 1. Visão do produto

### 1.1 Problema

Uma plataforma de cashback tem centenas de lojas parceiras. Quando alguém compra numa loja pela plataforma, várias coisas precisam acontecer, e nenhuma depende da outra:

- calcular o cashback;
- checar se a compra parece fraude;
- avisar o usuário;
- atualizar o nível dele no programa;
- verificar se ele foi indicado por alguém que merece bônus.

Semanas depois, a loja confirma ou cancela a compra (o cliente pode ter devolvido o produto), e tudo precisa reagir de novo. Se cada passo chamasse o seguinte diretamente, a falha do serviço de notificações impediria o cálculo do cashback, e cada reação nova exigiria mexer no código de quem recebe a compra.

### 1.2 Proposta

O **Volta** é organizado em torno de **fatos**: "compra registrada", "compra confirmada", "cashback liberado", "saque pago". Cada serviço publica os fatos que produz e reage aos fatos que lhe interessam. Nenhum serviço sabe quem vai reagir ao que ele publica.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de cashback | No Volta (MVP) |
|---|---|
| Percentual de cashback por loja, com teto por compra | Sim |
| Cashback pendente até a loja confirmar a compra | Sim |
| Estorno quando a compra é cancelada ou devolvida | Sim |
| Níveis de usuário que aumentam o cashback | Sim |
| Bônus por indicação de amigos | Sim |
| Saque por PIX a partir de um valor mínimo | Sim, com o PIX simulado |
| Antifraude que segura créditos suspeitos | Sim, com regras simples |
| Ranking mensal | Sim |
| Extensão de navegador, cupons, cartão de crédito próprio | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Usuário** | Cadastra-se (com ou sem código de indicação), compra pelas lojas parceiras, acompanha saldo e nível, saca por PIX |
| **Loja parceira** | Avisa por webhook quando uma compra é feita, confirmada ou cancelada |
| **Analista de fraude** | Revisa compras suspeitas e aprova ou reprova |
| **Provedor de PIX** (simulado) | Executa o pagamento do saque e avisa o resultado |
| **Administrador** | Cadastra lojas parceiras, percentuais e tetos |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Seis serviços: **Compras**, **Antifraude**, **Cashback**, **Carteira**, **Engajamento** (níveis, indicações e ranking) e **Notificações**
- Uma API de entrada para o app, as lojas e o painel
- Kafka como broker, com tópicos por área e filas de mensagens com erro
- Um banco PostgreSQL **por serviço** (no mesmo contêiner, em bancos separados)
- Redis para contadores do antifraude, cache de saldo, filtro de eventos repetidos, ranking e limite de requisições
- Docker Compose com toda a infraestrutura e os serviços

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Login real (OAuth) | Foco no estilo | Evolução de segurança |
| PIX real | Contrato com instituição de pagamento | Troca do adaptador simulado |
| Envio real de push e e-mail | Credenciais de provedores | O serviço de Notificações já recebe os eventos. Só falta o canal |
| Coordenação central de fluxos | É outro estilo (topologia *mediator* e orquestração) | Unidade 1, tema de orquestração |

---

## 4. Requisitos funcionais

| ID | Requisito | Serviço | Prioridade |
|---|---|---|---|
| RF01 | Cadastrar usuário com chave PIX e código de indicação opcional | Carteira | M |
| RF02 | Cadastrar loja parceira com percentual, teto e segredo do webhook | Compras | M |
| RF03 | Receber o webhook da loja: compra registrada, confirmada ou cancelada | Compras | M |
| RF04 | Avaliar cada compra registrada quanto a fraude | Antifraude | M |
| RF05 | Revisar manualmente compras suspeitas | Antifraude | M |
| RF06 | Calcular o cashback pendente, liberar na confirmação e estornar no cancelamento | Cashback | M |
| RF07 | Consultar saldo disponível e pendente, e o extrato | Carteira | M |
| RF08 | Solicitar saque por PIX | Carteira | M |
| RF09 | Calcular e atualizar o nível do usuário | Engajamento | M |
| RF10 | Conceder bônus de indicação | Engajamento | M |
| RF11 | Mostrar o ranking mensal | Engajamento | S |
| RF12 | Notificar o usuário a cada fato relevante | Notificações | M |
| RF13 | Reprocessar eventos de uma fila de erro | Todos | S |

---

## 5. Regras de negócio

### Compras

- **RN01: compra única.** A loja identifica cada compra pelo seu próprio número de pedido. O par (loja, número do pedido) é único: o mesmo aviso enviado de novo não gera outra compra.
- **RN02: transições.** Uma compra registrada pode ser confirmada ou cancelada uma única vez. Confirmar uma compra cancelada (ou o contrário) é recusado (409).
- **RN03: prazo da loja.** A loja tem até 90 dias para confirmar ou cancelar. Depois disso, a compra é confirmada automaticamente pela plataforma.

### Cashback

- **RN04: cálculo.** `cashback = min(valor × percentual da loja × multiplicador do nível, teto da loja)`, arredondado para 2 casas (`HALF_UP`) antes de aplicar o teto.
- **RN05: nível na data da compra.** O multiplicador usado é o do nível do usuário **no momento do registro** da compra. Subir de nível depois não muda o cashback de compras já registradas.
- **RN06: pendente, retido, liberado, estornado.** O cashback nasce `PENDENTE`. Vira `LIBERADO` quando a compra é confirmada e o antifraude aprovou. Vira `RETIDO` se o antifraude marcar a compra como suspeita. Vira `ESTORNADO` se a compra for cancelada ou se a análise manual reprovar.
- **RN07: confirmação antes da avaliação.** Os eventos de Compras e de Antifraude chegam por tópicos diferentes, e a ordem entre eles não é garantida. Se a confirmação chegar antes da avaliação, o cashback fica `AGUARDANDO_ANTIFRAUDE` e é liberado quando a avaliação aprovada chegar.

### Antifraude

- **RN08: regras automáticas**, avaliadas a cada compra registrada. Qualquer uma marca a compra como `SUSPEITA`:
  1. mais de 5 compras do mesmo usuário nos últimos 60 minutos (janela deslizante);
  2. primeira compra do usuário acima de R$ 3.000,00;
  3. compra maior que 10 vezes a média das compras anteriores do usuário, quando ele tem pelo menos 3.
- **RN09: avaliação manual.** Uma compra suspeita fica em análise até um analista aprovar ou reprovar. Aprovada, o cashback segue o fluxo normal. Reprovada, o cashback é estornado.

### Carteira

- **RN10: saldo.** O saldo **disponível** é a soma dos créditos liberados e bônus menos os saques pagos ou em andamento. O saldo **pendente** é a soma dos cashbacks pendentes, retidos ou aguardando antifraude. Só o disponível pode ser sacado.
- **RN11: saque.** Mínimo de R$ 20,00, máximo igual ao saldo disponível, um saque em andamento por vez, para a chave PIX cadastrada. O valor sai do disponível na solicitação. Se o PIX falhar, o valor volta.
- **RN12: lançamentos imutáveis.** O saldo é sempre o resultado de um extrato de lançamentos (crédito, débito, estorno). Nada é editado: uma correção é um lançamento novo.

### Engajamento

- **RN13: níveis**, pelo total de compras **confirmadas** nos últimos 12 meses:

  | Nível | Total confirmado em 12 meses | Multiplicador |
  |---|---|---|
  | Bronze | até R$ 299,99 | 1,0 |
  | Prata | de R$ 300,00 a R$ 1.499,99 | 1,1 |
  | Ouro | a partir de R$ 1.500,00 | 1,25 |

- **RN14: indicação.** Quando a **primeira** compra confirmada de um usuário indicado tem valor de pelo menos R$ 50,00, quem indicou ganha R$ 10,00 e o indicado ganha R$ 5,00 de boas-vindas. Isso acontece uma vez por indicado.
- **RN15: ranking.** O ranking do mês soma o valor das compras confirmadas no mês. É só informativo.

### Notificações

- **RN16: no máximo uma notificação por evento.** Um evento repetido não gera notificação repetida.
- **RN17: silêncio à noite.** Notificações não urgentes geradas entre 22h e 8h são enviadas às 8h. Saque pago e saque com falha são urgentes.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Extensibilidade: nova reação a uma compra**

| Parte | Valor |
|---|---|
| Fonte | Produto |
| Estímulo | Criar um "selo de primeira compra" para o usuário |
| Artefato | Sistema |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Um consumidor novo assina `CompraConfirmada`. Nenhum serviço existente muda |
| Medida | Zero linhas alteradas em Compras |

**Disponibilidade: serviço fora do ar**

| Parte | Valor |
|---|---|
| Fonte | Falha no serviço de Notificações |
| Estímulo | Fica fora do ar por 2 horas |
| Artefato | Cashback, Carteira, Engajamento |
| Ambiente | Operação normal |
| Resposta | Os outros serviços seguem. Quando Notificações volta, lê os eventos acumulados no Kafka e envia tudo |
| Medida | Nenhuma notificação perdida, nenhum cashback atrasado |

**Desempenho: pico de compras na Black Friday**

| Parte | Valor |
|---|---|
| Fonte | Lojas parceiras |
| Estímulo | 500 webhooks por segundo |
| Artefato | Compras e o tópico `compras` |
| Ambiente | Pico |
| Resposta | Compras responde rápido e publica. Os consumidores processam no seu ritmo |
| Medida | Webhook respondido em p95 abaixo de 150 ms. Atraso de consumo (*lag*) zerado em até 5 minutos depois do pico |

**Resiliência: Redis fora do ar**

| Parte | Valor |
|---|---|
| Fonte | Falha do Redis |
| Estímulo | O Redis para |
| Artefato | Todos os serviços que o usam |
| Ambiente | Operação normal |
| Resposta | O sistema fica mais lento, mas continua correto: o antifraude conta pelo banco, o saldo é lido do banco, os repetidos são barrados pelo banco |
| Medida | Zero valores errados e zero eventos perdidos |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Consistência | Eventual entre serviços. O saldo reflete uma confirmação em até 2 segundos em operação normal |
| Rastreabilidade | Cada evento carrega `eventoId` e `correlacaoId`. É possível seguir uma compra por todos os serviços |
| Reprocessamento | Os tópicos guardam eventos por 30 dias. Um serviço novo pode ler o histórico desde o início |
| Correção | Dinheiro em `BigDecimal`. O extrato é imutável |
| Privacidade (LGPD) | Os eventos não levam CPF, e-mail nem chave PIX. Só o `usuarioId` |

---

## 7. Arquitetura orientada a eventos

### 7.1 O estilo

Na arquitetura **orientada a eventos** (*event-driven architecture*), os componentes se comunicam por **eventos assíncronos**: um componente avisa que algo aconteceu e segue a vida, sem esperar resposta. Richards e Ford descrevem duas topologias:

| | Topologia *broker* | Topologia *mediator* |
|---|---|---|
| Quem coordena | Ninguém: cada componente reage e publica novos eventos | Um mediador central conhece o fluxo e envia comandos a cada etapa |
| Acoplamento | Muito baixo | Maior (todos dependem do mediador) |
| Controle do fluxo e tratamento de erro | Difícil: o fluxo existe só na soma das reações | Fácil: o mediador sabe em que passo está |
| Extensibilidade | Alta: basta assinar o evento | Exige mudar o mediador |
| **No Volta** | **Escolhida** | Fica para o tema de orquestração |

O fluxo de cashback combina com o *broker*: as reações a uma compra são independentes, novas reações aparecem com frequência e não existe um "passo a passo" que precise ser controlado de um lugar só.

### 7.2 Peças do Volta

| Peça | No Volta |
|---|---|
| **Evento iniciador** | O webhook da loja, que vira `CompraRegistrada`, `CompraConfirmada` ou `CompraCancelada` |
| **Broker** | Kafka, com um tópico por área |
| **Processadores de evento** | Os seis serviços. Cada um assina os tópicos que lhe interessam, com o seu próprio grupo de consumidores |
| **Eventos de processamento** | O que os serviços publicam depois de reagir: `CompraAvaliada`, `CashbackLiberado`, `NivelAlterado` etc. |

### 7.3 Os serviços

| Serviço | Publica | Reage a | Banco | Redis |
|---|---|---|---|---|
| **Compras** | `CompraRegistrada`, `CompraConfirmada`, `CompraCancelada` | (webhooks HTTP) | `volta_compras` | limite de requisições por loja |
| **Antifraude** | `CompraAvaliada`, `AnaliseConcluida` | `CompraRegistrada` | `volta_antifraude` | janela deslizante de compras por usuário |
| **Cashback** | `CashbackPendenteCriado`, `CashbackRetido`, `CashbackLiberado`, `CashbackEstornado` | `CompraRegistrada`, `CompraConfirmada`, `CompraCancelada`, `CompraAvaliada`, `AnaliseConcluida`, `NivelAlterado` | `volta_cashback` | filtro de repetidos |
| **Carteira** | `UsuarioCadastrado`, `SaldoAtualizado`, `SaqueSolicitado`, `SaquePago`, `SaqueFalhou` | `CashbackPendenteCriado`, `CashbackRetido`, `CashbackLiberado`, `CashbackEstornado`, `BonusIndicacaoConcedido` | `volta_carteira` | cache de saldo, filtro de repetidos |
| **Engajamento** | `NivelAlterado`, `BonusIndicacaoConcedido` | `UsuarioCadastrado`, `CompraConfirmada` | `volta_engajamento` | ranking mensal, filtro de repetidos |
| **Notificações** | — | quase todos | `volta_notificacoes` | filtro de repetidos |

Repare que **Compras não conhece nenhum outro serviço**. Ele recebe o webhook, grava e publica. Tudo o que acontece depois é decisão de quem escuta.

### 7.4 Como o Cashback sabe o nível do usuário?

O nível é do Engajamento. Em vez de perguntar a ele a cada compra (o que criaria uma dependência síncrona), o Cashback **assina `NivelAlterado` e guarda uma cópia local** do nível de cada usuário. É uma pequena tabela de leitura, atualizada por eventos. Esse padrão aparece em todo sistema orientado a eventos: cada serviço mantém as cópias de que precisa, e aceita que elas fiquem alguns instantes atrasadas.

### 7.5 Comparação com os estilos anteriores

| | Camadas (Rango) | Pipeline (Lastro) | Microkernel (Despacha) | Serviços (Pulso) | Eventos (Volta) |
|---|---|---|---|---|---|
| Comunicação | Chamada de método | Filas em memória | Chamada de método | HTTP e banco compartilhado | **Eventos assíncronos via broker** |
| Quem decide o próximo passo | O chamador | A ordem dos filtros | O núcleo | O chamador | **Cada consumidor, sozinho** |
| Dados | 1 banco | 1 banco | 1 banco | 1 banco, esquemas | **1 banco por serviço** |
| Consistência | Imediata | Imediata | Imediata | Imediata dentro do banco | **Eventual** |
| Nova reação a um fato | Mexe no fluxo | Novo filtro na linha | Novo plugin | Mexe no serviço | **Novo consumidor, ninguém muda** |
| Falha de uma parte | Derruba tudo | Derruba tudo | Plugin isolado | Serviço isolado | **Isolada, e o trabalho espera no broker** |

### 7.6 Pontos fortes e fracos

Avaliação segundo as características que Richards e Ford atribuem ao estilo:

| Pontos fortes para o Volta | Pontos fracos (tratados ou aceitos) |
|---|---|
| **Desacoplamento:** quem publica não conhece quem consome | **Fluxo difícil de enxergar:** não existe um lugar que mostre "o que acontece depois de uma compra". Tratado com o catálogo de eventos (seção 9) e o `correlacaoId` |
| **Extensibilidade:** uma reação nova é um consumidor novo | **Consistência eventual:** o saldo demora um pouco para refletir a confirmação. Aceito e explicado ao usuário ("pode levar alguns segundos") |
| **Escalabilidade e elasticidade:** cada consumidor escala sozinho, até o número de partições | **Entregas repetidas e fora de ordem:** tratadas com idempotência e regras de estado (seção 10) |
| **Tolerância a falhas:** um serviço parado não para os outros, e os eventos esperam no broker | **Testabilidade mais difícil:** fluxos atravessam serviços. Tratado com testes de contrato de evento e testes ponta a ponta no Compose |
| **Desempenho:** o webhook responde sem esperar as reações | **Operação mais complexa:** Kafka, Redis, 6 bancos e 7 aplicações. Tratado com o Docker Compose |

---

## 8. Visão arquitetural da solução

### 8.1 Topologia

```mermaid
flowchart TB
    app([App do usuário])
    loja([Lojas parceiras])
    painel([Painel de fraude e admin])
    pix([Provedor PIX simulado])

    entrada["API de entrada<br/>roteamento, chaves, HMAC dos webhooks"]

    subgraph servicos [Serviços]
        compras[Compras]
        antifraude[Antifraude]
        cashback[Cashback]
        carteira[Carteira]
        engaj[Engajamento]
        notif[Notificações]
    end

    subgraph kafka [Kafka]
        tCompras{{compras}}
        tAntifraude{{antifraude}}
        tCashback{{cashback}}
        tCarteira{{carteira}}
        tEngaj{{engajamento}}
    end

    redis[(Redis)]
    pg[(PostgreSQL<br/>um banco por serviço)]

    app --> entrada
    loja -->|webhook| entrada
    painel --> entrada
    pix -->|webhook| entrada
    entrada --> compras & antifraude & carteira & engaj

    compras -->|publica| tCompras
    antifraude -->|publica| tAntifraude
    cashback -->|publica| tCashback
    carteira -->|publica| tCarteira
    engaj -->|publica| tEngaj

    tCompras -.->|assina| antifraude & cashback & engaj & notif
    tAntifraude -.->|assina| cashback & notif
    tCashback -.->|assina| carteira & notif
    tCarteira -.->|assina| engaj & notif
    tEngaj -.->|assina| cashback & carteira & notif

    servicos --- pg
    servicos --- redis
```

Setas cheias publicam; setas tracejadas assinam. **Não há nenhuma seta de serviço para serviço.** A única forma de um serviço influenciar outro é publicando um fato.

### 8.2 Mapa de eventos: quem publica, quem consome

```mermaid
flowchart LR
    subgraph P [Publicadores]
        C1[Compras]
        A1[Antifraude]
        B1[Cashback]
        W1[Carteira]
        E1[Engajamento]
    end

    CR([CompraRegistrada])
    CC([CompraConfirmada])
    CX([CompraCancelada])
    AV([CompraAvaliada])
    AN([AnaliseConcluida])
    CP([CashbackPendenteCriado])
    CT([CashbackRetido])
    CL([CashbackLiberado])
    CE([CashbackEstornado])
    UC([UsuarioCadastrado])
    SA([SaldoAtualizado])
    SP([SaquePago / SaqueFalhou])
    NA([NivelAlterado])
    BI([BonusIndicacaoConcedido])

    C1 --> CR & CC & CX
    A1 --> AV & AN
    B1 --> CP & CT & CL & CE
    W1 --> UC & SA & SP
    E1 --> NA & BI

    subgraph S [Consumidores]
        A2[Antifraude]
        B2[Cashback]
        W2[Carteira]
        E2[Engajamento]
        N2[Notificações]
    end

    CR --> A2 & B2 & N2
    CC --> B2 & E2 & N2
    CX --> B2 & N2
    AV --> B2 & N2
    AN --> B2 & N2
    CP & CT & CL & CE --> W2 & N2
    UC --> E2
    SA --> N2
    SP --> N2
    NA --> B2 & N2
    BI --> W2 & N2
```

### 8.3 Diagrama de entidades: o envelope e os eventos

Todos os eventos usam o mesmo envelope. O conteúdo específico vai em `dados`.

```mermaid
classDiagram
    direction LR

    class Envelope~T~ {
        <<record>>
        +UUID eventoId
        +String tipo
        +int versao
        +Instant ocorridoEm
        +String chave
        +UUID correlacaoId
        +UUID causaId
        +String produtor
        +T dados
    }

    class CompraRegistrada {
        <<record>>
        +UUID compraId
        +UUID usuarioId
        +UUID lojaId
        +String pedidoLoja
        +BigDecimal valor
        +BigDecimal percentualLoja
        +BigDecimal tetoLoja
        +Instant compradoEm
    }
    class CompraConfirmada {
        <<record>>
        +UUID compraId
        +UUID usuarioId
        +BigDecimal valor
        +Instant confirmadaEm
        +boolean automatica
    }
    class CompraCancelada {
        <<record>>
        +UUID compraId
        +UUID usuarioId
        +String motivo
    }
    class CompraAvaliada {
        <<record>>
        +UUID compraId
        +UUID usuarioId
        +Resultado resultado
        +List~String~ regrasDisparadas
    }
    class AnaliseConcluida {
        <<record>>
        +UUID compraId
        +UUID usuarioId
        +boolean aprovada
    }
    class CashbackLiberado {
        <<record>>
        +UUID cashbackId
        +UUID compraId
        +UUID usuarioId
        +BigDecimal valor
    }
    class NivelAlterado {
        <<record>>
        +UUID usuarioId
        +Nivel anterior
        +Nivel novo
        +BigDecimal multiplicador
        +BigDecimal totalDozeMeses
    }
    class BonusIndicacaoConcedido {
        <<record>>
        +UUID indicadorId
        +UUID indicadoId
        +BigDecimal valorIndicador
        +BigDecimal valorIndicado
        +UUID compraId
    }
    class SaldoAtualizado {
        <<record>>
        +UUID usuarioId
        +BigDecimal disponivel
        +BigDecimal pendente
        +long versao
    }
    class Resultado {
        <<enumeration>>
        APROVADA
        SUSPEITA
    }
    class Nivel {
        <<enumeration>>
        BRONZE
        PRATA
        OURO
    }

    Envelope~T~ o-- CompraRegistrada : dados
    Envelope~T~ o-- CompraConfirmada : dados
    Envelope~T~ o-- CompraCancelada : dados
    Envelope~T~ o-- CompraAvaliada : dados
    Envelope~T~ o-- AnaliseConcluida : dados
    Envelope~T~ o-- CashbackLiberado : dados
    Envelope~T~ o-- NivelAlterado : dados
    Envelope~T~ o-- BonusIndicacaoConcedido : dados
    Envelope~T~ o-- SaldoAtualizado : dados
    CompraAvaliada --> Resultado
    NivelAlterado --> Nivel
```

**Como ler:**

- `chave` é a chave de partição no Kafka. É sempre o `usuarioId`, para que todos os eventos de um usuário caiam na mesma partição e sejam lidos em ordem (seção 10.3).
- `correlacaoId` é o mesmo em toda a cadeia que nasce de uma compra. `causaId` é o `eventoId` do evento que provocou este. Com os dois, dá para reconstruir a árvore de reações.
- `versao` é a versão do formato do evento (seção 9.3).

### 8.4 Diagrama de entidades do domínio (classes por serviço)

```mermaid
classDiagram
    direction TB

    namespace Compras {
        class LojaParceira {
            +UUID id
            +String nome
            +BigDecimal percentual
            +BigDecimal teto
            +String segredoWebhook
        }
        class Compra {
            +UUID id
            +String pedidoLoja
            +UUID usuarioId
            +BigDecimal valor
            +StatusCompra status
            +confirmar() CompraConfirmada
            +cancelar(motivo) CompraCancelada
        }
    }

    namespace Antifraude {
        class Avaliacao {
            +UUID compraId
            +Resultado resultado
            +List regras
            +StatusAnalise analise
        }
        class RegraFraude {
            <<interface>>
            +avaliar(compra, historico) Optional~String~
        }
    }

    namespace Cashback {
        class CreditoCashback {
            +UUID id
            +UUID compraId
            +UUID usuarioId
            +BigDecimal valor
            +BigDecimal multiplicador
            +StatusCashback status
            +reter()
            +liberar()
            +estornar()
        }
        class NivelLocal {
            <<cópia por evento>>
            +UUID usuarioId
            +BigDecimal multiplicador
        }
        class CalculadoraCashback {
            +calcular(valor, percentual, multiplicador, teto) BigDecimal
        }
    }

    namespace Carteira {
        class Usuario {
            +UUID id
            +String nome
            +String chavePix
            +String codigoIndicacao
            +UUID indicadoPor
        }
        class Lancamento {
            +UUID id
            +UUID usuarioId
            +TipoLancamento tipo
            +BigDecimal valor
            +String origem
            +UUID eventoOrigem
        }
        class Saque {
            +UUID id
            +BigDecimal valor
            +StatusSaque status
        }
        class SaldoUsuario {
            +BigDecimal disponivel
            +BigDecimal pendente
            +long versao
        }
    }

    namespace Engajamento {
        class PerfilEngajamento {
            +UUID usuarioId
            +Nivel nivel
            +BigDecimal totalDozeMeses
            +recalcular() Optional~NivelAlterado~
        }
        class Indicacao {
            +UUID indicadorId
            +UUID indicadoId
            +boolean bonusPago
        }
    }

    LojaParceira "1" --> "*" Compra
    Avaliacao ..> RegraFraude
    CreditoCashback ..> CalculadoraCashback
    CreditoCashback ..> NivelLocal
    Usuario "1" --> "*" Lancamento
    Usuario "1" --> "*" Saque
    Usuario "1" --> "1" SaldoUsuario
    PerfilEngajamento "1" --> "*" Indicacao
```

As setas só existem **dentro** de cada serviço. Entre serviços, a ligação é sempre pelo `usuarioId` ou pelo `compraId` que viajam nos eventos, nunca por chave estrangeira.

### 8.5 Diagrama de entidades persistidas

Cada serviço tem o seu banco. As tabelas `outbox` e `evento_processado` se repetem em todos os serviços e estão detalhadas na seção 10.

```mermaid
erDiagram
    LOJA_PARCEIRA ||--o{ COMPRA : recebe
    COMPRA ||--o{ OUTBOX_COMPRAS : gera

    LOJA_PARCEIRA {
        uuid id PK "volta_compras"
        varchar nome
        decimal percentual
        decimal teto
        varchar segredo_webhook_cifrado
        boolean ativa
    }
    COMPRA {
        uuid id PK "volta_compras"
        uuid loja_id FK
        varchar pedido_loja
        uuid usuario_id
        decimal valor
        varchar status
        timestamp comprada_em
        timestamp decidida_em
        bigint versao
    }
    OUTBOX_COMPRAS {
        uuid evento_id PK "volta_compras"
        varchar topico
        varchar chave
        jsonb envelope
        timestamp criado_em
        timestamp publicado_em
    }

    AVALIACAO {
        uuid compra_id PK "volta_antifraude"
        uuid usuario_id
        decimal valor
        varchar resultado
        varchar regras
        varchar status_analise
        varchar analista
        timestamp avaliada_em
    }

    CREDITO_CASHBACK {
        uuid id PK "volta_cashback"
        uuid compra_id UK
        uuid usuario_id
        decimal valor_compra
        decimal multiplicador
        decimal valor
        varchar status
        varchar avaliacao
        bigint versao
    }
    NIVEL_LOCAL {
        uuid usuario_id PK "volta_cashback"
        decimal multiplicador
        timestamp atualizado_em
    }

    USUARIO ||--o{ LANCAMENTO : tem
    USUARIO ||--o{ SAQUE : solicita
    USUARIO {
        uuid id PK "volta_carteira"
        varchar nome
        varchar email UK
        varchar chave_pix_cifrada
        varchar codigo_indicacao UK
        uuid indicado_por
    }
    LANCAMENTO {
        uuid id PK "volta_carteira"
        uuid usuario_id FK
        varchar tipo
        varchar situacao
        decimal valor
        varchar origem
        uuid evento_origem UK
        timestamp criado_em
    }
    SAQUE {
        uuid id PK "volta_carteira"
        uuid usuario_id FK
        decimal valor
        varchar status
        varchar id_pix UK
        timestamp solicitado_em
        timestamp concluido_em
    }

    PERFIL ||--o{ INDICACAO : indicou
    PERFIL {
        uuid usuario_id PK "volta_engajamento"
        varchar nivel
        decimal total_doze_meses
    }
    INDICACAO {
        uuid indicado_id PK "volta_engajamento"
        uuid indicador_id FK
        boolean bonus_pago
    }
    COMPRA_CONFIRMADA_LOCAL {
        uuid compra_id PK "volta_engajamento"
        uuid usuario_id
        decimal valor
        date confirmada_em
    }

    NOTIFICACAO {
        uuid id PK "volta_notificacoes"
        uuid usuario_id
        uuid evento_id UK
        varchar tipo
        varchar mensagem
        timestamp agendada_para
        timestamp enviada_em
    }
```

**Restrições de banco:**

- `COMPRA`: `UNIQUE (loja_id, pedido_loja)`, para RN01.
- `CREDITO_CASHBACK.compra_id`: `UNIQUE`. Um crédito por compra, mesmo que `CompraRegistrada` chegue duas vezes.
- `LANCAMENTO.evento_origem`: `UNIQUE`. Um lançamento por evento de origem: o mesmo `CashbackLiberado` nunca credita duas vezes.
- `SAQUE`: índice único parcial em `usuario_id` onde `status IN ('SOLICITADO', 'EM_PROCESSAMENTO')`, para "um saque em andamento por vez" (RN11).
- `NOTIFICACAO.evento_id`: `UNIQUE`, para RN16.
- `INDICACAO.indicado_id`: chave primária. Um indicado tem um único indicador, e `bonus_pago` impede o segundo bônus (RN14).

### 8.6 Sequência: da compra ao crédito

```mermaid
sequenceDiagram
    autonumber
    participant L as Loja parceira
    participant CO as Compras
    participant K as Kafka
    participant AF as Antifraude
    participant CB as Cashback
    participant CA as Carteira
    participant R as Redis
    participant N as Notificações

    L->>CO: webhook "compra feita" (HMAC)
    CO->>CO: grava Compra + outbox (1 transação)
    CO-->>L: 202 Accepted
    CO->>K: publica CompraRegistrada (relay da outbox)

    par reações independentes
        K->>AF: CompraRegistrada
        AF->>R: janela de compras do usuário (ZADD, ZCOUNT)
        AF->>K: CompraAvaliada (APROVADA)
    and
        K->>CB: CompraRegistrada
        CB->>CB: calcula com NivelLocal, grava PENDENTE + outbox
        CB->>K: CashbackPendenteCriado
    and
        K->>N: CompraRegistrada
        N->>N: "Recebemos sua compra"
    end

    K->>CB: CompraAvaliada (APROVADA): marca avaliação
    K->>CA: CashbackPendenteCriado
    CA->>CA: lançamento pendente + outbox
    CA->>R: atualiza saldo em cache (se versão maior)
    CA->>K: SaldoAtualizado

    Note over L,N: 30 dias depois
    L->>CO: webhook "compra confirmada"
    CO->>K: CompraConfirmada
    K->>CB: CompraConfirmada: LIBERADO
    CB->>K: CashbackLiberado
    K->>CA: credita disponível
    CA->>R: atualiza saldo em cache
```

---

## 9. Catálogo de eventos

O catálogo é o "mapa" que a topologia *broker* não tem por natureza. Ele é mantido junto com o código, e um teste de contrato falha se um evento publicado não estiver aqui.

### 9.1 Tópicos

| Tópico | Partições | Chave | Retenção | Eventos |
|---|---|---|---|---|
| `compras` | 6 | `usuarioId` | 30 dias | `CompraRegistrada`, `CompraConfirmada`, `CompraCancelada` |
| `antifraude` | 6 | `usuarioId` | 30 dias | `CompraAvaliada`, `AnaliseConcluida` |
| `cashback` | 6 | `usuarioId` | 30 dias | `CashbackPendenteCriado`, `CashbackRetido`, `CashbackLiberado`, `CashbackEstornado` |
| `carteira` | 6 | `usuarioId` | 30 dias | `UsuarioCadastrado`, `SaldoAtualizado`, `SaqueSolicitado`, `SaquePago`, `SaqueFalhou` |
| `engajamento` | 6 | `usuarioId` | 30 dias | `NivelAlterado`, `BonusIndicacaoConcedido` |
| `<tópico>.dlq` | 1 | `usuarioId` | 90 dias | Eventos que um consumidor não conseguiu processar |

### 9.2 Eventos

| Evento | Publicado por | Quando | Consumido por |
|---|---|---|---|
| `UsuarioCadastrado` | Carteira | Cadastro concluído | Engajamento |
| `CompraRegistrada` | Compras | Webhook "compra feita" aceito | Antifraude, Cashback, Notificações |
| `CompraConfirmada` | Compras | Webhook "confirmada" ou 90 dias sem decisão | Cashback, Engajamento, Notificações |
| `CompraCancelada` | Compras | Webhook "cancelada" | Cashback, Notificações |
| `CompraAvaliada` | Antifraude | Regras automáticas aplicadas | Cashback, Notificações |
| `AnaliseConcluida` | Antifraude | Analista decidiu | Cashback, Notificações |
| `CashbackPendenteCriado` | Cashback | Crédito calculado | Carteira, Notificações |
| `CashbackRetido` | Cashback | Compra suspeita | Carteira, Notificações |
| `CashbackLiberado` | Cashback | Confirmada e aprovada | Carteira, Notificações |
| `CashbackEstornado` | Cashback | Cancelada ou reprovada | Carteira, Notificações |
| `SaldoAtualizado` | Carteira | Qualquer lançamento | Notificações |
| `SaqueSolicitado` | Carteira | Pedido de saque aceito | Notificações |
| `SaquePago` / `SaqueFalhou` | Carteira | Retorno do PIX | Notificações |
| `NivelAlterado` | Engajamento | Nível mudou | Cashback, Notificações |
| `BonusIndicacaoConcedido` | Engajamento | Primeira compra confirmada do indicado | Carteira, Notificações |

### 9.3 Versionamento de eventos

| Mudança | Permitida? | Como |
|---|---|---|
| Acrescentar campo opcional | Sim | Mesma `versao`. Consumidores ignoram campos que não conhecem |
| Remover ou renomear campo, mudar tipo | Só com versão nova | Publicar `versao: 2` em paralelo à 1 até todos os consumidores migrarem |
| Mudar o significado de um evento | Não | Criar um evento novo com outro nome |

---

## 10. Garantias de entrega: outbox, idempotência, ordem e erros

Esta é a parte mais difícil do estilo. O Kafka garante entrega **pelo menos uma vez** (*at-least-once*): um evento nunca se perde, mas pode chegar repetido. O Volta precisa lidar com quatro problemas.

### 10.1 Gravar no banco e publicar no Kafka: o padrão *outbox*

**O problema.** O Cashback grava o crédito no banco e depois publica `CashbackLiberado`. Se o serviço cair entre as duas coisas, o crédito existe mas ninguém fica sabendo. Se publicar antes de gravar e o banco falhar, os outros acreditam num crédito que não existe.

**A solução.** O evento é gravado numa tabela `outbox` **na mesma transação** do dado de negócio. Um *relay* em cada serviço lê a outbox a cada 200 ms, publica no Kafka em ordem de criação e marca `publicado_em`.

```mermaid
sequenceDiagram
    participant S as Serviço
    participant DB as Banco do serviço
    participant RL as Relay da outbox
    participant K as Kafka

    S->>DB: BEGIN
    S->>DB: UPDATE credito_cashback SET status = 'LIBERADO'
    S->>DB: INSERT INTO outbox (CashbackLiberado)
    S->>DB: COMMIT
    loop a cada 200 ms
        RL->>DB: SELECT ... WHERE publicado_em IS NULL ORDER BY criado_em
        RL->>K: publica (acks = all, produtor idempotente)
        RL->>DB: UPDATE outbox SET publicado_em = now()
    end
```

Se o relay cair depois de publicar e antes de marcar, o evento é publicado de novo. Isso é aceitável, porque os consumidores são idempotentes (10.2).

### 10.2 Evento repetido: consumidor idempotente

Cada consumidor guarda os eventos que já processou numa tabela `evento_processado (consumidor, evento_id)` com chave primária composta. O Redis entra como **filtro rápido** antes do banco.

| Passo | O que acontece |
|---|---|
| 1 | Chega o evento. O consumidor consulta o Redis: `EXISTS evt:cashback:{eventoId}` |
| 2 | Se existir, descarta e confirma a leitura (*commit do offset*). Fim |
| 3 | Se não existir, abre transação no banco, insere em `evento_processado` e aplica o efeito |
| 4 | Se o `INSERT` violar a chave primária, o evento já foi processado (o Redis não sabia): desfaz, descarta, confirma a leitura |
| 5 | `COMMIT` no banco |
| 6 | **Só depois do commit:** `SET evt:cashback:{eventoId} 1 EX 604800` (7 dias) |
| 7 | Confirma a leitura no Kafka |

**Por que gravar no Redis só depois do commit?** Se o Redis fosse marcado antes e o processamento falhasse, a próxima tentativa encontraria a marca e descartaria um evento que nunca foi aplicado. Com a ordem acima, o pior caso é o Redis não saber de um evento já processado, e aí o banco barra no passo 4.

### 10.3 Ordem dos eventos

| Garantia | Como |
|---|---|
| Eventos do mesmo usuário **no mesmo tópico** chegam em ordem | Chave de partição = `usuarioId`, um consumidor por partição dentro do grupo |
| Eventos de **tópicos diferentes** podem chegar em qualquer ordem | Não há garantia no Kafka. As regras de estado precisam aceitar isso |

**Exemplo real no Volta:** `CompraConfirmada` (tópico `compras`) pode chegar ao Cashback antes de `CompraAvaliada` (tópico `antifraude`). Por isso existe o estado `AGUARDANDO_ANTIFRAUDE` (RN07). E se `CompraConfirmada` chegar antes de `CompraRegistrada`? Isso não acontece, porque os dois estão no mesmo tópico com a mesma chave.

### 10.4 Evento que não dá para processar: novas tentativas e DLQ

| Tipo de erro | Exemplo | Tratamento |
|---|---|---|
| **Temporário** | Banco do serviço indisponível | 3 novas tentativas, com espera de 1, 5 e 30 segundos. Persistindo, vai para a DLQ |
| **Permanente** | JSON inválido, versão de evento desconhecida, regra de estado violada | Vai direto para a DLQ (`<tópico>.dlq`), com o erro e o consumidor nos cabeçalhos |

A partição **não fica travada**: o evento problemático sai da frente e os seguintes continuam. Pela API administrativa (RF13), um evento da DLQ pode ser reenviado ao tópico original depois que o problema for corrigido. Como os consumidores são idempotentes, reenviar é seguro.

### 10.5 Reprocessar o histórico

Como os tópicos guardam 30 dias, um consumidor novo (por exemplo, o "selo de primeira compra") pode começar lendo desde o início (`auto.offset.reset = earliest`) e montar o seu estado a partir do histórico, sem pedir nada a ninguém.

---

## 11. Redis: onde entra e onde não entra

### 11.1 Usos

| Uso | Serviço | Estrutura e chave | Comandos | Validade | Se o Redis cair |
|---|---|---|---|---|---|
| **Janela de compras para o antifraude** (RN08, regra 1) | Antifraude | *Sorted set* `af:compras:{usuarioId}`, com membro `compraId` e pontuação = horário em milissegundos | `ZADD`, `ZREMRANGEBYSCORE` (remove o que tem mais de 60 min), `ZCARD`, `EXPIRE 3600` | 1 h | Conta pela tabela `avaliacao` no banco, com índice em `(usuario_id, avaliada_em)` |
| **Saldo em cache** | Carteira | *Hash* `saldo:{usuarioId}` com `disponivel`, `pendente` e `versao` | Script Lua que só grava se a `versao` nova for maior | 24 h | Lê do banco (soma dos lançamentos, com índice) |
| **Filtro de eventos repetidos** | Todos os consumidores | *String* `evt:{consumidor}:{eventoId}` | `EXISTS`, `SET ... EX` | 7 dias | A tabela `evento_processado` barra sozinha |
| **Ranking mensal** (RN15) | Engajamento | *Sorted set* `ranking:{aaaa-mm}` | `ZINCRBY`, `ZREVRANGE 0 9 WITHSCORES` | 90 dias | Ranking indisponível (é informativo) |
| **Limite de requisições do webhook** | Compras | *String* `rl:webhook:{lojaId}:{minuto}` | `INCR`, `EXPIRE 60` | 60 s | Sem limite temporariamente. A API de entrada mantém um limite global |

### 11.2 Por que a janela deslizante usa *sorted set*

Um contador simples por hora cheia (`INCR` em `compras:{usuario}:{hora}`) erra na virada da hora: 5 compras às 10h58 e 5 às 11h02 ficam em contadores diferentes, e nenhuma regra dispara. Com o *sorted set*, cada compra é guardada com o seu horário e a contagem considera **exatamente** os últimos 60 minutos, em qualquer momento.

```text
ZADD             af:compras:u-77  1765190400000  c-01
ZREMRANGEBYSCORE af:compras:u-77  0  (agora - 3600000)
ZCARD            af:compras:u-77                       → 6  → regra 1 dispara
EXPIRE           af:compras:u-77  3600
```

Os quatro comandos vão num único `MULTI`/`EXEC` para que a contagem seja consistente.

### 11.3 Por que o cache de saldo tem versão

Dois eventos do mesmo usuário podem ser processados pela Carteira em sequência rápida, e as escritas no Redis podem chegar fora de ordem. Sem versão, um saldo antigo poderia sobrescrever um novo. Cada lançamento incrementa `versao` no banco, e o script Lua compara antes de gravar:

```lua
-- KEYS[1] = saldo:{usuarioId}; ARGV = disponivel, pendente, versao
local atual = tonumber(redis.call('HGET', KEYS[1], 'versao') or '-1')
if tonumber(ARGV[3]) > atual then
  redis.call('HSET', KEYS[1], 'disponivel', ARGV[1], 'pendente', ARGV[2], 'versao', ARGV[3])
  redis.call('EXPIRE', KEYS[1], 86400)
  return 1
end
return 0
```

### 11.4 O que **não** vai para o Redis

| Dado | Por quê |
|---|---|
| Saldo oficial e extrato | É dinheiro. A fonte da verdade é o banco da Carteira, com lançamentos imutáveis |
| Eventos | O Kafka é o broker. O Redis Streams também faria isso, mas sem a retenção longa e o reprocessamento que o Volta usa |
| Saques | Precisam de transação e auditoria |
| Dados pessoais (e-mail, chave PIX) | Não há necessidade de cache, e evita espalhar dado sensível |

**Regra geral do projeto:** apagar o Redis inteiro (`FLUSHALL`) a qualquer momento não pode causar perda de dados nem valores errados. Só lentidão temporária e um ranking vazio até as próximas confirmações.

---

## 12. ADR-005: eventos com Kafka, dados por serviço e Redis como apoio

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-08 |
| **Contexto** | Uma compra dispara reações independentes (antifraude, cashback, notificação, níveis, indicação) e novas reações surgem com frequência. Picos de webhooks acontecem em datas promocionais. Nenhuma reação pode atrasar a resposta à loja, e a queda de uma não pode afetar as outras. A equipe precisa conseguir reconstruir o que aconteceu com uma compra. |
| **Decisão** | Arquitetura orientada a eventos em topologia *broker*, com **Kafka** (tópicos por área, chave `usuarioId`, retenção de 30 dias). Um banco **PostgreSQL por serviço**. Padrão **outbox** para publicar, consumidores **idempotentes**, **DLQ** por tópico. **Redis** como apoio para dados efêmeros e de alta frequência, sempre com o banco como garantia. Tudo sobe com **Docker Compose**. |
| **Alternativas consideradas** | **RabbitMQ:** ótimo para filas de trabalho, mas a mensagem some depois de consumida, e o Volta quer reprocessar histórico e ligar consumidores novos lendo o passado. **Redis Streams como broker:** reduz uma peça, mas mistura o papel de cache com o de registro durável dos eventos. **Topologia *mediator*:** daria controle do fluxo, mas criaria um ponto central que precisa mudar a cada reação nova. **Banco compartilhado (como o Pulso):** evitaria cópias locais, mas acoplaria os serviços pelo esquema e não combina com consumidores que escalam sozinhos. |
| **Consequências** | (+) Reações novas sem tocar em ninguém. Serviços isolados em falhas e em escala. Webhook rápido. Histórico reprocessável. (−) Consistência eventual. Mais peças para operar. Fluxo visível só pelo catálogo e pelo `correlacaoId`. Reavaliar a topologia *mediator* se surgir um fluxo que precise de ordem rígida e compensação (por exemplo, um saque que envolva várias instituições). |

---

## 13. Estrutura de repositório e pacotes

```
volta/
├── docker-compose.yml
├── .env.exemplo
├── docker/
│   ├── Dockerfile                        (um só, parametrizado por serviço)
│   ├── db/init/01_bancos_e_usuarios.sql
│   └── kafka/criar-topicos.sh
├── pom.xml                               (pai)
├── volta-eventos/                        (biblioteca: Envelope e os records dos eventos, sem regra)
├── volta-mensageria/                     (biblioteca: relay da outbox, consumidor idempotente, DLQ)
├── volta-entrada/                        (Spring Cloud Gateway)
├── servico-compras/
├── servico-antifraude/
├── servico-cashback/
├── servico-carteira/
├── servico-engajamento/
└── servico-notificacoes/
```

Cada serviço segue a mesma organização interna:

```
servico-cashback/src/main/java/br/pucminas/volta/cashback
├── api/            consulta de créditos (somente leitura)
├── consumidores/   CompraRegistradaConsumidor, CompraConfirmadaConsumidor, ...
├── dominio/        CreditoCashback, CalculadoraCashback, MaquinaEstadosCashback
├── persistencia/   repositórios, OutboxRepository, EventoProcessadoRepository
└── config/         tópicos, grupo de consumidores, Redis
```

**O que pode ser compartilhado e o que não pode:**

| Biblioteca | Pode ter | Não pode ter |
|---|---|---|
| `volta-eventos` | Formato dos eventos (o contrato) | Regras de negócio, entidades JPA |
| `volta-mensageria` | Infraestrutura técnica (outbox, idempotência, DLQ) | Qualquer coisa de domínio |

Um serviço **nunca** depende de outro serviço, nem de código de outro serviço. Isso é verificado com ArchUnit.

---

## 14. Ciclos de vida

### 14.1 Compra (Compras)

```mermaid
stateDiagram-v2
    [*] --> REGISTRADA: webhook "compra feita"
    REGISTRADA --> CONFIRMADA: webhook "confirmada" ou 90 dias (RN03)
    REGISTRADA --> CANCELADA: webhook "cancelada"
    CONFIRMADA --> [*]
    CANCELADA --> [*]
```

### 14.2 Crédito de cashback (Cashback)

```mermaid
stateDiagram-v2
    [*] --> PENDENTE: CompraRegistrada
    PENDENTE --> RETIDO: CompraAvaliada SUSPEITA
    PENDENTE --> AGUARDANDO_ANTIFRAUDE: CompraConfirmada sem avaliação (RN07)
    PENDENTE --> LIBERADO: CompraConfirmada com avaliação APROVADA
    AGUARDANDO_ANTIFRAUDE --> LIBERADO: CompraAvaliada APROVADA
    AGUARDANDO_ANTIFRAUDE --> RETIDO: CompraAvaliada SUSPEITA
    RETIDO --> PENDENTE: AnaliseConcluida aprovada, compra ainda não confirmada
    RETIDO --> LIBERADO: AnaliseConcluida aprovada, compra já confirmada
    RETIDO --> ESTORNADO: AnaliseConcluida reprovada
    PENDENTE --> ESTORNADO: CompraCancelada
    RETIDO --> ESTORNADO: CompraCancelada
    LIBERADO --> [*]
    ESTORNADO --> [*]
```

Se `CompraAvaliada APROVADA` chegar com o crédito em `PENDENTE`, o Cashback só anota a avaliação e o estado não muda.

### 14.3 Saque (Carteira)

```mermaid
stateDiagram-v2
    [*] --> SOLICITADO: usuário pede (RN11), débito no disponível
    SOLICITADO --> EM_PROCESSAMENTO: enviado ao provedor PIX
    EM_PROCESSAMENTO --> PAGO: webhook do PIX "pago"
    EM_PROCESSAMENTO --> FALHOU: webhook do PIX "falhou", estorno do débito
    PAGO --> [*]
    FALHOU --> [*]
```

---

## 15. API REST

Os serviços só falam entre si por eventos. A API REST existe para o mundo de fora: app, lojas, painel e provedor PIX, sempre pela API de entrada.

| Método | Caminho | Serviço | Descrição | Sucesso |
|---|---|---|---|---|
| POST | `/api/v1/usuarios` | Carteira | Cadastro, com `codigoIndicacao` opcional | 201 |
| GET | `/api/v1/usuarios/{id}/saldo` | Carteira | Saldo (lido do Redis, com o banco como reserva) | 200 |
| GET | `/api/v1/usuarios/{id}/extrato` | Carteira | Lançamentos | 200 |
| POST | `/api/v1/usuarios/{id}/saques` | Carteira | `{"valor": 28.99}` | 202 |
| POST | `/api/v1/pix/webhook` | Carteira | Retorno do provedor PIX | 200 |
| POST | `/api/v1/lojas` | Compras | Cadastra loja parceira (admin) | 201 |
| POST | `/api/v1/lojas/{id}/webhook` | Compras | `{"tipo": "COMPRA_FEITA" \| "CONFIRMADA" \| "CANCELADA", ...}` | 202 |
| GET | `/api/v1/usuarios/{id}/compras` | Compras | Compras do usuário | 200 |
| GET | `/api/v1/fraude/analises?status=PENDENTE` | Antifraude | Fila de análise | 200 |
| POST | `/api/v1/fraude/analises/{compraId}` | Antifraude | `{"aprovada": true}` | 200 |
| GET | `/api/v1/usuarios/{id}/nivel` | Engajamento | Nível e quanto falta para o próximo | 200 |
| GET | `/api/v1/ranking/{aaaa-mm}` | Engajamento | Top 10 do mês (Redis) | 200 |
| GET | `/api/v1/admin/dlq/{topico}` | Todos | Eventos com erro | 200 |
| POST | `/api/v1/admin/dlq/{topico}/{eventoId}/reenviar` | Todos | Reenvia ao tópico original | 202 |

**Por que o webhook responde 202, e não 201?** Porque a loja não está esperando o cashback, a avaliação de fraude nem a notificação. Ela só precisa saber que o aviso foi aceito. Tudo o mais acontece depois, de forma assíncrona.

---

## 16. Exemplo completo: a compra de um tênis

### 16.1 O cenário

| Pessoa ou loja | Dados |
|---|---|
| **Rafael Lima** | Usuário desde 2025, nível Prata |
| **Júlia Martins** | Cadastra-se em **01/11/2026** com o código de indicação de Rafael. Começa no nível Bronze (multiplicador 1,0) |
| **Passo Firme Calçados** | Loja parceira, cashback de **6%**, teto de **R$ 40,00** |
| **Som Total** | Loja parceira, cashback de **4%**, teto de **R$ 25,00** |

### 16.2 Linha do tempo

| Data | Fato | Eventos publicados | Efeito |
|---|---|---|---|
| 01/11 | Júlia se cadastra | `UsuarioCadastrado` | Engajamento cria o perfil Bronze e registra a indicação de Rafael |
| 05/11, 14h32 | Compra um tênis de **R$ 399,90** na Passo Firme | `CompraRegistrada` | ver 16.3 |
| 05/11, 14h32 | Antifraude avalia | `CompraAvaliada` (APROVADA) | Nenhuma regra disparou |
| 05/11, 14h32 | Cashback calcula | `CashbackPendenteCriado` (23,99) | Carteira: pendente 23,99 |
| 20/11 | Compra um fone de **R$ 249,00** na Som Total | `CompraRegistrada`, `CompraAvaliada`, `CashbackPendenteCriado` (9,96) | Carteira: pendente 33,95 |
| 27/11 | Som Total cancela o fone (devolução) | `CompraCancelada`, `CashbackEstornado` (9,96) | Carteira: pendente 23,99 |
| 05/12 | Passo Firme confirma o tênis | `CompraConfirmada` | ver 16.4 |
| 05/12 | Cashback libera | `CashbackLiberado` (23,99) | Carteira: disponível 23,99, pendente 0,00 |
| 05/12 | Engajamento recalcula o nível | `NivelAlterado` (Bronze → Prata) | Total em 12 meses: 399,90 |
| 05/12 | Engajamento verifica a indicação | `BonusIndicacaoConcedido` (Rafael 10,00, Júlia 5,00) | Carteira de Júlia: disponível **28,99** |
| 06/12 | Júlia saca R$ 28,99 por PIX | `SaqueSolicitado`, `SaquePago` | Disponível 0,00 |

### 16.3 Os cálculos

| Item | Regra | Conta | Resultado |
|---|---|---|---|
| Cashback do tênis | RN04, RN05 | 399,90 × 6% × 1,0 (Bronze) = 23,994 → 23,99. Teto 40,00 não atingido | **23,99** |
| Cashback do fone | RN04 | 249,00 × 4% × 1,0 = 9,96. Teto 25,00 não atingido | **9,96** |
| Pendente em 20/11 | RN10 | 23,99 + 9,96 | 33,95 |
| Pendente em 27/11 | RN06 | 33,95 − 9,96 (estorno) | 23,99 |
| Nível em 05/12 | RN13 | Total confirmado em 12 meses: 399,90 (o fone foi cancelado e não conta) | **Prata** (de 300,00 a 1.499,99) |
| Indicação | RN14 | Primeira compra confirmada de Júlia: 399,90 ≥ 50,00 | Rafael +10,00 e Júlia +5,00 |
| Disponível em 05/12 | RN10 | 23,99 + 5,00 | **28,99** |
| Saque | RN11 | 28,99 ≥ 20,00 e ≤ disponível | Permitido |

**Efeito do novo nível nas próximas compras (RN05):** se Júlia comprar R$ 200,00 na Passo Firme em dezembro, o cashback será `200,00 × 6% × 1,1 = 13,20`. Uma compra de R$ 900,00 daria `59,40`, mas o teto da loja limita a **40,00**. O tênis, registrado quando ela era Bronze, continua com 23,99.

### 16.4 O que acontece em 05/12, evento a evento

```text
correlacaoId = 9c1e... (o mesmo da CompraRegistrada de 05/11)

[compras]      CompraConfirmada         eventoId=e-501  chave=u-julia
   ├─[cashback]   CashbackLiberado      eventoId=e-502  causaId=e-501
   │    └─[carteira] SaldoAtualizado    eventoId=e-503  causaId=e-502  (disp. 23,99)
   ├─[engajamento] NivelAlterado        eventoId=e-504  causaId=e-501  (BRONZE → PRATA)
   │    └─ Cashback atualiza NivelLocal de Júlia para 1,1
   ├─[engajamento] BonusIndicacaoConcedido eventoId=e-505 causaId=e-501
   │    ├─[carteira] SaldoAtualizado (Rafael)  eventoId=e-506 causaId=e-505
   │    └─[carteira] SaldoAtualizado (Júlia)   eventoId=e-507 causaId=e-505  (disp. 28,99)
   ├─ Engajamento: ZINCRBY ranking:2026-12 399.90 u-julia
   └─ Notificações: "Seu cashback de R$ 23,99 foi liberado", "Você subiu para Prata!",
                    "Bônus de indicação: R$ 5,00"
```

**Evento publicado (`CompraConfirmada`)**

```json
{
  "eventoId": "3f0c6d2e-5b1a-4c0e-9f7a-1d2e3f4a5b01",
  "tipo": "CompraConfirmada",
  "versao": 1,
  "ocorridoEm": "2026-12-05T13:10:00Z",
  "chave": "7a1b2c3d-0000-4000-8000-0000000000j1",
  "correlacaoId": "9c1e5f00-2a3b-4c5d-8e9f-001122334455",
  "causaId": null,
  "produtor": "servico-compras",
  "dados": {
    "compraId": "c0ffee00-1111-4222-8333-444455556666",
    "usuarioId": "7a1b2c3d-0000-4000-8000-0000000000j1",
    "valor": 399.90,
    "confirmadaEm": "2026-12-05T13:10:00Z",
    "automatica": false
  }
}
```

**Saldo de Júlia lido pelo app às 10h11 de 05/12** (servido pelo Redis):

```json
{ "disponivel": 28.99, "pendente": 0.00, "atualizadoEm": "2026-12-05T13:10:01Z", "fonte": "cache" }
```

Repare no `atualizadoEm` um segundo depois da confirmação: é a **consistência eventual** em ação.

### 16.5 Caso de fraude

Um usuário recém-criado faz 6 compras pequenas em lojas diferentes entre 21h00 e 21h40. Na sexta compra:

```text
ZADD af:compras:u-77 ... c-06
ZREMRANGEBYSCORE af:compras:u-77 0 (agora - 60 min)
ZCARD af:compras:u-77   → 6   (mais de 5: regra 1 dispara)
```

O Antifraude publica `CompraAvaliada` com `resultado = SUSPEITA` e `regrasDisparadas = ["MAIS_DE_5_COMPRAS_EM_60_MIN"]`. O Cashback move o crédito da sexta compra para `RETIDO`, a Carteira mostra o valor como pendente, e a compra aparece na fila do painel de fraude. As cinco primeiras compras seguem normalmente.

### 16.6 Notificações fora do ar

Se o serviço de Notificações estiver parado entre 13h e 15h de 05/12, nada muda para Júlia nos valores: o crédito, o nível e o bônus são processados normalmente. Às 15h, quando Notificações volta, o grupo de consumidores dele continua do último *offset* confirmado e envia as três notificações atrasadas. Nenhuma é perdida, e nenhuma é enviada duas vezes (RN16).

---

## 17. Tratamento de erros

| Situação | Onde | Resultado |
|---|---|---|
| Webhook com assinatura HMAC inválida | API de entrada | 401 |
| Webhook acima do limite de requisições da loja | Compras (Redis) | 429 |
| Mesma compra (loja, pedido) enviada de novo | Compras | 202 sem efeito (RN01) |
| Confirmar compra cancelada | Compras | 409 |
| Saque abaixo de R$ 20,00 ou acima do disponível | Carteira | 422 |
| Segundo saque com um em andamento | Carteira | 409 |
| Código de indicação inexistente no cadastro | Carteira | 422 |
| Evento repetido | Consumidor | Descartado sem efeito (10.2) |
| Evento com JSON inválido ou versão desconhecida | Consumidor | Vai para a DLQ |
| Banco do consumidor indisponível | Consumidor | 3 novas tentativas, depois DLQ |
| Kafka indisponível | Relay da outbox | Eventos se acumulam na outbox e são publicados quando ele volta. Os webhooks continuam aceitos |
| Redis indisponível | Todos | Reserva pelo banco (seção 11.1). Nenhum erro para o cliente |

---

## 18. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Volta | Tratamento |
|---|---|---|
| **Falsificação de webhook** (*Software and Data Integrity Failures*) | Alguém inventa compras para ganhar cashback | Cada loja tem um segredo. O corpo é assinado com HMAC-SHA256 e tem carimbo de tempo de no máximo 5 minutos |
| **Evento forjado no broker** | Um processo qualquer publica `CashbackLiberado` | Kafka com ACLs: cada serviço só publica no seu tópico e só lê os tópicos que assina. No Docker local, a rede do Kafka não é exposta |
| **Broken Access Control** | Usuário consultando o saldo de outro | O app só acessa recursos do usuário do token. Rotas `/admin` e `/fraude` exigem perfil |
| **Abuso de recompensa** | Contas falsas para ganhar bônus de indicação | Bônus só na primeira compra **confirmada** (depois do prazo de devolução) e acima de R$ 50,00, mais as regras de fraude |
| **Dados sensíveis (LGPD)** | Eventos replicados em vários serviços e guardados por 30 dias | Eventos levam só `usuarioId`. Chave PIX e e-mail ficam só na Carteira, cifrados |
| **Redis exposto** | Redis sem senha acessível na rede | Redis com senha (`requirepass`), sem porta publicada no Compose, comandos perigosos desabilitados (`FLUSHALL`, `CONFIG`) em produção |
| **Injection** | Campos do webhook | Validação de esquema do JSON e consultas parametrizadas |
| **Security Logging and Monitoring Failures** | Sem saber o que aconteceu com uma compra | `correlacaoId` em todos os eventos e logs. DLQ monitorada |

---

## 19. Estratégia de testes

### 19.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | `CalculadoraCashback`, regras de fraude, máquinas de estado, níveis | Sem Spring, sem Kafka, sem Redis |
| Consumidor isolado | Cada consumidor | Evento de entrada e verificação do banco e dos eventos gravados na outbox |
| Integração por serviço | Serviço + PostgreSQL + Kafka + Redis | Testcontainers, com as mesmas imagens do Compose |
| Contrato de evento | `volta-eventos` | Exemplos JSON de cada evento, validados por produtor e consumidor. Teste falha se um evento publicado não estiver no catálogo |
| Ponta a ponta | Todos os contêineres | O roteiro da seção 16 via `docker compose` |
| Resiliência | Contêiner parado | Parar Notificações, Redis ou Kafka e verificar o comportamento descrito |

### 19.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | 399,90 a 6%, Bronze | 23,99 |
| T02 | 200,00 a 6%, Prata | 13,20 |
| T03 | 900,00 a 6%, Prata, teto 40,00 | 40,00 |
| T04 | Mesmo webhook "compra feita" duas vezes | uma compra, um `CompraRegistrada` |
| T05 | `CompraRegistrada` entregue duas vezes ao Cashback | um crédito |
| T06 | `CashbackLiberado` entregue duas vezes à Carteira | um lançamento |
| T07 | Evento já processado, Redis vazio | barrado pela tabela `evento_processado` |
| T08 | Processamento falha depois do `EXISTS` no Redis | chave não gravada no Redis, evento reprocessado com sucesso na tentativa seguinte |
| T09 | `CompraConfirmada` antes de `CompraAvaliada` | `AGUARDANDO_ANTIFRAUDE`, depois `LIBERADO` |
| T10 | 6 compras em 59 minutos | sexta compra `SUSPEITA` |
| T11 | 5 compras às 10h58 e 1 às 11h02 | sexta compra `SUSPEITA` (janela deslizante) |
| T12 | 6 compras em 61 minutos | nenhuma suspeita |
| T13 | Primeira compra de R$ 3.000,01 | `SUSPEITA` |
| T14 | Compra suspeita reprovada na análise | `ESTORNADO` |
| T15 | Compra cancelada com crédito pendente | `ESTORNADO`, pendente reduzido |
| T16 | Confirmar compra cancelada | 409 |
| T17 | Total de 12 meses passa de 299,99 para 399,90 | `NivelAlterado` Bronze → Prata |
| T18 | Primeira compra confirmada do indicado de R$ 49,99 | sem bônus |
| T19 | Segunda compra confirmada do indicado | sem novo bônus |
| T20 | Saque de 19,99 | 422 |
| T21 | Dois saques simultâneos | um aceito, outro 409 |
| T22 | PIX falha | saldo devolvido ao disponível |
| T23 | Escritas de saldo no Redis fora de ordem | prevalece a de maior versão |
| T24 | Serviço cai entre o commit e a publicação | o relay publica depois. Nenhum evento perdido |
| T25 | Evento com versão 99 | vai para a DLQ e a partição continua andando |
| T26 | Reenvio de evento da DLQ | processado uma vez |
| T27 | Notificações parado 2 h | ao voltar, envia o atrasado, sem duplicar |
| T28 | Redis parado durante o roteiro da seção 16 | mesmos valores finais |
| T29 | Kafka parado por 1 min com webhooks chegando | webhooks aceitos, eventos publicados depois |
| T30 | Notificação gerada às 23h | agendada para 8h (RN17), exceto saque |
| T31 | Serviço importa classe de outro serviço | ArchUnit falha |

---

## 20. Como rodar com Docker

Seguindo o padrão da série, o Volta inteiro sobe com **um comando**:

```bash
cp .env.exemplo .env
docker compose up --build
```

### 20.1 Contêineres e portas

| Contêiner | Imagem | Porta interna | Publicada no host | Papel |
|---|---|---|---|---|
| `postgres` | `postgres:16-alpine` | 5432 | não | Um banco por serviço |
| `redis` | `redis:7.4-alpine` | 6379 | não | Cache, contadores, filtros |
| `kafka` | `apache/kafka:3.9.0` | 9092 | não | Broker (modo KRaft, sem ZooKeeper) |
| `kafka-init` | `apache/kafka:3.9.0` | — | — | Cria os tópicos e as DLQs e termina |
| `entrada` | build local | 8080 | **8080** | Única porta aberta |
| `compras`, `antifraude`, `cashback`, `carteira`, `engajamento`, `notificacoes` | build local | 8080 | não | Serviços |
| `kafka-ui` (perfil `ferramentas`) | `provectuslabs/kafka-ui:v0.7.2` | 8080 | 8090 | Ver tópicos e mensagens no navegador |

### 20.2 `docker-compose.yml`

```yaml
name: volta

x-servico: &servico
  build:
    context: .
    dockerfile: docker/Dockerfile
  restart: unless-stopped
  networks: [volta]
  depends_on:
    postgres:
      condition: service_healthy
    redis:
      condition: service_healthy
    kafka-init:
      condition: service_completed_successfully
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
    interval: 10s
    timeout: 3s
    retries: 12
    start_period: 40s

x-ambiente-comum: &ambiente-comum
  SPRING_PROFILES_ACTIVE: docker
  KAFKA_BOOTSTRAP: kafka:9092
  REDIS_HOST: redis
  REDIS_PASSWORD: ${REDIS_PASSWORD}
  DB_HOST: postgres

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: ${POSTGRES_ADMIN_USER}
      POSTGRES_PASSWORD: ${POSTGRES_ADMIN_PASSWORD}
      VOLTA_DB_PASSWORD: ${VOLTA_DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_ADMIN_USER}"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [volta]

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--requirepass", "${REDIS_PASSWORD}", "--appendonly", "no"]
    healthcheck:
      test: ["CMD-SHELL", "redis-cli -a $$REDIS_PASSWORD ping | grep PONG"]
      interval: 5s
      timeout: 3s
      retries: 20
    environment:
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    networks: [volta]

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
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"
    volumes:
      - kafka-dados:/var/lib/kafka/data
    healthcheck:
      test: ["CMD-SHELL", "/opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list"]
      interval: 10s
      timeout: 10s
      retries: 15
    networks: [volta]

  kafka-init:
    image: apache/kafka:3.9.0
    depends_on:
      kafka:
        condition: service_healthy
    volumes:
      - ./docker/kafka/criar-topicos.sh:/criar-topicos.sh:ro
    entrypoint: ["/bin/sh", "/criar-topicos.sh"]
    restart: "no"
    networks: [volta]

  compras:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-compras } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_compras, DB_USER: svc_compras, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  antifraude:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-antifraude } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_antifraude, DB_USER: svc_antifraude, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  cashback:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-cashback } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_cashback, DB_USER: svc_cashback, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  carteira:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-carteira } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_carteira, DB_USER: svc_carteira, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  engajamento:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-engajamento } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_engajamento, DB_USER: svc_engajamento, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  notificacoes:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: servico-notificacoes } }
    environment: { <<: *ambiente-comum, DB_NAME: volta_notificacoes, DB_USER: svc_notificacoes, DB_PASSWORD: "${VOLTA_DB_PASSWORD}" }

  entrada:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { SERVICO: volta-entrada } }
    depends_on:
      compras: { condition: service_healthy }
      carteira: { condition: service_healthy }
      antifraude: { condition: service_healthy }
      engajamento: { condition: service_healthy }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    ports:
      - "8080:8080"

  kafka-ui:
    image: provectuslabs/kafka-ui:v0.7.2
    profiles: [ferramentas]
    depends_on:
      kafka:
        condition: service_healthy
    environment:
      KAFKA_CLUSTERS_0_NAME: volta
      KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:9092
    ports:
      - "8090:8080"
    networks: [volta]

volumes:
  pg-dados:
  kafka-dados:

networks:
  volta:
```

**Observações:**

- Todos os serviços usam a mesma imagem base (`docker/Dockerfile`), escolhendo o módulo pelo argumento `SERVICO`.
- O Redis roda **sem persistência** (`--appendonly no`). É proposital: a regra do projeto é que apagar o Redis não pode causar erro. Subir sempre vazio comprova isso.
- Para ver os tópicos no navegador: `docker compose --profile ferramentas up` e abrir `http://localhost:8090`.

### 20.3 `docker/Dockerfile`

```dockerfile
# Estágio 1: build com Maven e JDK 21
FROM maven:3.9-eclipse-temurin-21 AS build
ARG SERVICO
WORKDIR /src
COPY . .
RUN mvn -q -B -pl ${SERVICO} -am package -DskipTests

# Estágio 2: só o JRE, com usuário sem privilégios
FROM eclipse-temurin:21-jre-alpine
ARG SERVICO
RUN addgroup -S volta && adduser -S volta -G volta
WORKDIR /app
COPY --from=build /src/${SERVICO}/target/*.jar /app/app.jar
USER volta
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 20.4 `docker/kafka/criar-topicos.sh`

```bash
#!/bin/sh
set -eu
KT=/opt/kafka/bin/kafka-topics.sh
B=kafka:9092
TRINTA_DIAS=2592000000
NOVENTA_DIAS=7776000000

for t in compras antifraude cashback carteira engajamento; do
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t" \
      --partitions 6 --replication-factor 1 --config retention.ms=$TRINTA_DIAS
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t.dlq" \
      --partitions 1 --replication-factor 1 --config retention.ms=$NOVENTA_DIAS
done
echo "Tópicos criados."
```

### 20.5 `docker/db/init/01_bancos_e_usuarios.sql`

```sql
-- Um banco e um usuário por serviço. Nenhum serviço acessa o banco de outro.
\set senha `echo "$VOLTA_DB_PASSWORD"`

CREATE USER svc_compras      PASSWORD :'senha';
CREATE USER svc_antifraude   PASSWORD :'senha';
CREATE USER svc_cashback     PASSWORD :'senha';
CREATE USER svc_carteira     PASSWORD :'senha';
CREATE USER svc_engajamento  PASSWORD :'senha';
CREATE USER svc_notificacoes PASSWORD :'senha';

CREATE DATABASE volta_compras      OWNER svc_compras;
CREATE DATABASE volta_antifraude   OWNER svc_antifraude;
CREATE DATABASE volta_cashback     OWNER svc_cashback;
CREATE DATABASE volta_carteira     OWNER svc_carteira;
CREATE DATABASE volta_engajamento  OWNER svc_engajamento;
CREATE DATABASE volta_notificacoes OWNER svc_notificacoes;

REVOKE CONNECT ON DATABASE volta_compras, volta_antifraude, volta_cashback,
       volta_carteira, volta_engajamento, volta_notificacoes FROM PUBLIC;
```

As tabelas de cada banco são criadas pelo Flyway do próprio serviço ao subir. Em produção, cada serviço teria senha própria. No ambiente local, uma senha comum simplifica o `.env`.

### 20.6 `.env.exemplo`

```dotenv
POSTGRES_ADMIN_USER=volta_admin
POSTGRES_ADMIN_PASSWORD=troque-esta-senha
VOLTA_DB_PASSWORD=troque-esta-senha
REDIS_PASSWORD=troque-esta-senha
```

O `.env` real nunca vai para o repositório (está no `.gitignore`).

### 20.7 `application-docker.yml` (comum aos serviços)

```yaml
spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST}:5432/${DB_NAME}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP}
    producer:
      acks: all
      properties:
        enable.idempotence: true
    consumer:
      group-id: ${spring.application.name}
      auto-offset-reset: earliest
      enable-auto-commit: false
  data:
    redis:
      host: ${REDIS_HOST}
      password: ${REDIS_PASSWORD}
      timeout: 200ms

volta:
  outbox:
    intervalo-ms: 200
  consumidor:
    tentativas: [1s, 5s, 30s]
    ttl-filtro-repetidos: 7d
```

O `timeout` curto do Redis é proposital: se o Redis estiver lento, é melhor ir ao banco do que segurar o consumidor.

### 20.8 Roteiro de teste depois de subir

```bash
# 1. tudo saudável?
docker compose ps
APP='X-Api-Key: chave-app-local'    # a entrada exige a chave do app (seção 25)

# 2. cadastrar Rafael e Júlia (com o código de Rafael)
curl -X POST localhost:8080/api/v1/usuarios -H "$APP" -H "Content-Type: application/json" \
  -d '{"nome":"Rafael Lima","email":"rafael@exemplo.com","chavePix":"rafael@exemplo.com"}'
curl -X POST localhost:8080/api/v1/usuarios -H "$APP" -H "Content-Type: application/json" \
  -d '{"nome":"Júlia Martins","email":"julia@exemplo.com","chavePix":"julia@exemplo.com","codigoIndicacao":"RAFAEL-7K2"}'   # o código que o cadastro de Rafael devolveu

# 3. loja avisa a compra (o script assina com HMAC usando o segredo da loja de exemplo)
./scripts/webhook.sh passo-firme COMPRA_FEITA PF-88231 <usuarioId-julia> 399.90

# 4. saldo pendente
curl localhost:8080/api/v1/usuarios/<usuarioId-julia>/saldo -H "$APP"      # pendente 23.99

# 5. loja confirma
./scripts/webhook.sh passo-firme CONFIRMADA PF-88231

# 6. saldo, nível e ranking
curl localhost:8080/api/v1/usuarios/<usuarioId-julia>/saldo -H "$APP"      # disponível 28.99
curl localhost:8080/api/v1/usuarios/<usuarioId-julia>/nivel -H "$APP"      # PRATA
curl localhost:8080/api/v1/ranking/2026-12 -H "$APP"

# 7. resiliência: derrubar o Redis e repetir o fluxo com outra compra
docker compose stop redis
./scripts/webhook.sh passo-firme COMPRA_FEITA PF-88232 <usuarioId-julia> 200.00
curl localhost:8080/api/v1/usuarios/<usuarioId-julia>/saldo -H "$APP"      # pendente 13.20, "fonte": "banco"
docker compose start redis

# 8. ver os eventos no navegador
docker compose --profile ferramentas up -d kafka-ui              # http://localhost:8090
```

### 20.9 Testes de integração

Os testes de cada serviço usam **Testcontainers** com as mesmas imagens do Compose (`postgres:16-alpine`, `redis:7.4-alpine`, `apache/kafka:3.9.0`), para que o que passa no teste seja o que roda no `docker compose up`.

---

## 21. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Docker Compose com Postgres, Redis, Kafka e criação de tópicos | `docker compose up` deixa a infraestrutura saudável |
| 2 | `volta-eventos` e `volta-mensageria` (outbox, consumidor idempotente, DLQ) | T05–T08, T24–T26 verdes com um consumidor de teste |
| 3 | Compras (webhook, HMAC, limite de requisições) | T04 e T16 verdes |
| 4 | Antifraude com janela deslizante | T10–T14 verdes |
| 5 | Cashback | T01–T03, T09 e T15 verdes |
| 6 | Carteira e saques, com cache de saldo | T20–T23 verdes |
| 7 | Engajamento (níveis, indicação, ranking) | T17–T19 verdes |
| 8 | Notificações | T27 e T30 verdes |
| 9 | API de entrada e roteiro da seção 20.8 | Valores iguais aos da seção 16 |
| 10 | Testes de resiliência | T28 e T29 verdes |

---

## 22. Evolução nas próximas unidades

| Unidade / estilo | Como o Volta evolui |
|---|---|
| **U1: baseado em espaços** | Black Friday com milhões de webhooks: saldos e janelas de fraude em grade de dados em memória replicada, com gravação assíncrona no banco |
| **U1: orquestração** | Saque para contas de terceiros com várias etapas (verificação, limite diário, PIX, comprovante) conduzido por um orquestrador com compensação, comparado à coreografia deste documento |
| **U1: microsserviços** | Os seis serviços já são quase microsserviços. Falta separar os bancos em instâncias, observabilidade distribuída e implantação independente em Kubernetes |
| **U2: DDD** | Contextos de Compras, Recompensas e Carteira. `Dinheiro` e `Percentual` como *value objects*. Eventos de domínio como linguagem comum entre contextos |
| **U3: APIs** | WebSocket para o app ver o saldo mudar ao vivo (assinando `SaldoAtualizado`). AsyncAPI para documentar os eventos como o OpenAPI documenta o REST |
| **U4: microsserviços e CNCF** | Kafka gerenciado ou Strimzi no Kubernetes, rastreamento distribuído com OpenTelemetry usando o `correlacaoId` |

---

## 23. Glossário

| Termo | Significado |
|---|---|
| Evento | Registro imutável de algo que **já aconteceu**, nomeado no passado (`CompraConfirmada`) |
| Broker | Infraestrutura que recebe eventos e os entrega a quem assina. Aqui, o Kafka |
| Tópico | Canal do Kafka onde os eventos de uma área são publicados |
| Partição | Divisão de um tópico. A ordem é garantida dentro de uma partição |
| Grupo de consumidores | Conjunto de instâncias de um serviço que dividem as partições de um tópico |
| *Offset* | Posição de leitura de um grupo numa partição |
| *At-least-once* | Garantia de que o evento chega pelo menos uma vez, podendo chegar repetido |
| Outbox | Tabela onde o evento é gravado junto com o dado, para ser publicado depois com segurança |
| Consumidor idempotente | Consumidor que produz o mesmo resultado se receber o mesmo evento várias vezes |
| DLQ (*dead letter queue*) | Tópico para onde vão os eventos que não puderam ser processados |
| Consistência eventual | Os dados de serviços diferentes ficam iguais depois de um curto intervalo, não no mesmo instante |
| `correlacaoId` | Identificador comum a todos os eventos que nascem de um mesmo fato inicial |
| *Sorted set* | Estrutura do Redis que guarda membros com uma pontuação, ordenados por ela |
| Janela deslizante | Contagem que considera sempre os últimos N minutos a partir de agora |
| Cashback | Parte do valor da compra devolvida ao cliente |

---

## 24. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo orientado a eventos: topologias *broker* e *mediator*, processamento assíncrono, tratamento de erros, perda de dados e características do estilo).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1.
- NEWMAN, S. *Building Microservices* (comunicação assíncrona e consistência eventual, para a Unidade 4).

**Documentação**

- Apache Kafka, documentação: https://kafka.apache.org/documentation/
- Apache Kafka, imagem Docker oficial: https://hub.docker.com/r/apache/kafka
- Redis, *sorted sets*: https://redis.io/docs/latest/develop/data-types/sorted-sets/
- Docker Compose, especificação: https://docs.docker.com/reference/compose-file/
- Testcontainers para Java: https://java.testcontainers.org/
- *Transactional outbox pattern*: https://microservices.io/patterns/data/transactional-outbox.html
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 25. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem PostgreSQL, Kafka e Redis com Testcontainers). O Maven vem pelo *wrapper*.

```bash
./mvnw verify                              # todos os módulos e testes, inclusive o roteiro da seção 16
./mvnw -pl servico-carteira -am verify     # um serviço só, com as bibliotecas de que ele precisa
cp .env.exemplo .env && docker compose up --build   # os 7 processos e a infraestrutura; só a entrada fica exposta, em :8080
```

| Módulo | O que é |
|---|---|
| `volta-eventos` | O contrato: envelope, catálogo `TipoEvento` e os 16 eventos, com um exemplo JSON de cada um |
| `volta-mensageria` | Outbox e relay, consumidor idempotente, novas tentativas, DLQ com reenvio e os padrões comuns de configuração |
| `volta-testes` | PostgreSQL, Kafka e Redis em Testcontainers (as imagens do Compose), observador de eventos e regras ArchUnit |
| `servico-compras`, `servico-antifraude`, `servico-cashback`, `servico-carteira`, `servico-engajamento`, `servico-notificacoes` | Os seis serviços, cada um com o próprio banco e as próprias migrações |
| `volta-entrada` | API de entrada (Spring Cloud Gateway): rotas, chaves de API, limite de taxa e Swagger único |
| `volta-ponta-a-ponta` | Os seis serviços na mesma JVM repetindo a seção 16, com e sem Redis (T28) |

Com o Compose no ar, toda chamada passa pela entrada. O app usa `X-Api-Key: chave-app-local` e chega às rotas de usuário e ao ranking; o painel usa `chave-painel-local` e chega também a lojas, análise de fraude e DLQ. Os webhooks das lojas e do PIX não pedem chave: quem os autentica é a assinatura HMAC, conferida no serviço dono do segredo. Em produção, as chaves vêm de `CHAVE_APP` e `CHAVE_PAINEL`.

```bash
APP='X-Api-Key: chave-app-local'
PAINEL='X-Api-Key: chave-painel-local'

curl localhost:8080/api/v1/usuarios/<usuarioId>/extrato -H "$APP"
curl localhost:8080/api/v1/usuarios/<usuarioId>/cashbacks -H "$APP"
curl localhost:8080/api/v1/usuarios/<usuarioId>/notificacoes -H "$APP"
curl -X POST localhost:8080/api/v1/usuarios/<usuarioId>/saques -H "$APP" -H 'Content-Type: application/json' -d '{"valor": 28.99}'

curl 'localhost:8080/api/v1/fraude/analises?status=PENDENTE' -H "$PAINEL"
curl localhost:8080/api/v1/admin/cashback/dlq/compras -H "$PAINEL"      # DLQ do tópico compras vista pelo Cashback
```

`./scripts/webhook.sh` assina os avisos das duas lojas de exemplo (Passo Firme e Som Total, criadas na primeira subida do Compras). Ele precisa de `openssl` e `curl`, e lê `ENTRADA_URL` (padrão `http://localhost:8080`).

O provedor PIX é simulado dentro da Carteira: ele aceita o pagamento e, um segundo depois, chama o webhook assinado pela entrada, como faria um provedor real. Uma chave PIX terminada em `@falha.pix` faz o pagamento falhar, para ver o estorno do saque (RN11).

A documentação dos seis serviços fica em `http://localhost:8080/swagger-ui.html`: escolha o serviço em *Select a definition*, clique em *Authorize* e informe uma das chaves. Para ver os tópicos e as mensagens, suba o Kafka UI com `docker compose --profile ferramentas up -d kafka-ui` e abra `http://localhost:8090`.

No Git Bash do Windows, um `curl -d` com acentos (como "Júlia") chega ao serviço fora de UTF-8 e volta 400. Grave o corpo num arquivo UTF-8 e envie com `--data-binary @arquivo.json`.

Variáveis lidas pelos serviços: `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `KAFKA_BOOTSTRAP`, `REDIS_HOST` e `REDIS_PASSWORD` em todos; `VOLTA_CHAVE_CIFRAGEM` no Compras e na Carteira; `PIX_SEGREDO_WEBHOOK` e `PIX_URL_RETORNO` na Carteira. Os valores de `.env.exemplo` só servem para a máquina de desenvolvimento.

---

## 26. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Onde se confere o HMAC | No Compras (lojas) e na Carteira (PIX), não na entrada. A entrada deixa os webhooks públicos, com um limite global | O segredo fica só com o serviço que o usa; a entrada não precisa de banco nem conhecer lojas |
| Corpo do webhook | `{tipo, pedido, usuarioId, valor, compradoEm?, motivo?}`; `compradoEm` vale a hora do aviso quando ausente | A seção 15 só dava o `tipo` |
| Percentual da loja | Guardado como percentual (`6.00` é 6%) | É como a loja negocia e como a seção 16 escreve |
| Configuração comum | Um `volta-mensageria-padroes.yml` dentro da biblioteca, carregado com a menor prioridade, no lugar do `application-docker.yml` da seção 20.7 | Os mesmos valores valem nos testes e no Compose, e cada serviço só declara o que é seu |
| Relay da outbox | A cada 200 ms, com `pg_try_advisory_xact_lock`, na ordem de gravação; os publicados são apagados depois de 7 dias | Duas instâncias do mesmo serviço não publicam a mesma linha ao mesmo tempo |
| DLQ | Toda falha definitiva vai para `<tópico>.dlq` com o cabeçalho `volta-consumidor`; evento ilegível ou rejeitado vai sem novas tentativas | O reenvio sabe de quem era o evento e não insiste no que nunca vai dar certo |
| Administração da DLQ | Cada serviço tem a sua em `/api/v1/admin/dlq/{topico}`; na entrada, o serviço entra no caminho: `/api/v1/admin/{servico}/dlq/{topico}` | O mesmo tópico tem consumidores diferentes, e só o dono do erro sabe reprocessá-lo |
| Janela do antifraude | Conta pela hora da compra, no intervalo (t − 60 min, t], com `ZCOUNT` em vez de `ZCARD`; sem a chave, o conjunto é refeito pelo banco | Webhooks atrasados não distorcem a janela, e um `FLUSHALL` não esconde fraude |
| Avaliação antes do registro | O Cashback guarda a `CompraAvaliada` que chega antes da `CompraRegistrada` e a aplica quando o crédito nasce | São tópicos diferentes; a ordem entre eles não é garantida |
| Corrida entre tópicos | Cashback trava por compra e Engajamento por usuário (`pg_advisory_xact_lock`) até o fim da transação | Dois consumidores de tópicos diferentes podem tratar o mesmo crédito ou a mesma indicação ao mesmo tempo |
| Correlação | Compras e Antifraude guardam o `correlacao_id` da compra; a análise manual e a confirmação continuam a mesma cadeia | O `correlacaoId` da seção 9 liga a compra ao crédito mesmo quando um humano decide dias depois |
| Lançamentos da Carteira | Seis tipos com valor sempre positivo, e o tipo diz o efeito: `CASHBACK_PENDENTE`, `CASHBACK_LIBERADO` (pendente para disponível), `CASHBACK_ESTORNADO`, `BONUS_INDICACAO`, `SAQUE` e `SAQUE_ESTORNO`. `CashbackRetido` não gera lançamento | O valor retido continua pendente (seção 16.5), e o saldo é sempre a soma do extrato |
| Unicidade do lançamento | `UNIQUE (evento_origem, usuario_id)` em vez de só `evento_origem` | O `BonusIndicacaoConcedido` credita duas pessoas com o mesmo evento |
| Versão do saldo | O número de lançamentos do usuário, calculado com a linha do usuário travada; o cache é gravado depois do commit, por script Lua | A versão só cresce, e o cache nunca mostra um saldo que o banco desfez |
| Resposta do saldo | Traz `fonte` (`cache` ou `banco`) | O roteiro da seção 20.8 pede para ver de onde veio |
| Saque | Debitado na solicitação (`SAQUE`); a falha do PIX devolve com `SAQUE_ESTORNO`; dois pedidos simultâneos são barrados pela trava do usuário e pelo índice parcial | RN11 e RN12 sem editar lançamento |
| Dados pessoais | E-mail e chave PIX cifrados com AES-GCM; o e-mail tem ainda uma impressão HMAC para continuar único. O cifrador é copiado em cada serviço que o usa | Sem e-mail em claro no banco, e sem biblioteca comum com regra de segurança |
| Código de indicação | Primeiro nome sem acento mais três caracteres sem ambiguidade (`RAFAEL-7K2`), sem diferença entre maiúsculas e minúsculas | É o formato do exemplo da seção 20.8 |
| Janela de 12 meses | Pela data de confirmação; um recálculo diário às 3h30 desce o nível de quem perdeu compras da janela | Nenhum evento avisa que uma compra saiu da janela |
| Indicação (RN14) | Decidida pela primeira compra confirmada, com ou sem bônus, uma vez só; se o cadastro chegar depois da compra, decide ao chegar | `UsuarioCadastrado` e `CompraConfirmada` vêm de tópicos diferentes |
| Ranking | Mês no fuso de São Paulo; o `ZINCRBY` só soma num ranking que já existe; sem a chave, a leitura refaz o mês pelo banco. Sem Redis, 503. Só mostra ids | Depois de um `FLUSHALL` o ranking volta completo, e nomes ficam só na Carteira |
| Multiplicador | Publicado com duas casas (`1.10`, `1.25`) | O Cashback guarda o que recebe e calcula com ele |
| Notificações | `UNIQUE (evento_id, usuario_id)`; o horário de silêncio usa a hora em que a notificação foi criada, no fuso de São Paulo; o envio é um agendador com `SKIP LOCKED`, e o canal do MVP escreve no log | O bônus notifica duas pessoas, e um canal lento não segura a partição |
| O que vira notificação | Compra registrada e cancelada, os quatro estados do cashback, saque solicitado, pago e com falha, nível e bônus. Avaliações e `SaldoAtualizado` não | São fatos internos ou repetiriam outra mensagem |
| Saúde do Redis | Fora do `/actuator/health` | Com o Redis parado, os serviços continuam saudáveis, como pede a seção 11 |
| Chaves da entrada | `APP` chega a `/api/v1/usuarios/**` e ao ranking; `PAINEL` chega a tudo. A ordem das rotas manda `/usuarios/*/compras`, `/cashbacks`, `/nivel` e `/notificacoes` a seus serviços antes do restante de `/usuarios`, que é da Carteira | Seção 18, *Broken Access Control*, sem um provedor de identidade no MVP |
| Ponta a ponta | Os seis serviços sobem na mesma JVM, cada um no seu contexto, com o próprio `application.yml` indicado por `spring.config.location` | O roteiro usa os serviços de verdade sem depender do Compose |

## 27. Comparação sem Kafka e Redis

Para medir o que o Kafka e o Redis custam e o que entregam, a branch [`volta-sem-kafka-redis`](https://github.com/Matheushols/puc-pos-arquitetura-software-distribuido/tree/volta-sem-kafka-redis/back-end/event-driven%20%28event-driven-architecture%29) traz o mesmo sistema sem os dois:
- os serviços entregam os eventos uns aos outros por HTTP, logo depois do commit;
- tudo é lido do PostgreSQL;
- não há outbox, DLQ nem cache.

As duas versões passaram pela mesma carga (`scripts/desempenho.py`) e pelo mesmo teste com a Carteira fora do ar (`scripts/resiliencia.py`). Os números são a mediana de duas rodadas.

| | Kafka + Redis (esta branch) | HTTP direto (`volta-sem-kafka-redis`) |
|---|---:|---:|
| Resposta ao webhook da loja | **36 a 45 ms** | 198 a 256 ms |
| Do webhook ao cashback pendente no saldo | 489 a 574 ms | **220 a 283 ms** |
| Fluxos completos por segundo | 17 a 19 | **36 a 46** |
| Leitura do saldo | **17 a 19 ms** | 21 a 24 ms |
| Memória dos contêineres | 3,79 GB | **3,07 GB** |
| Compra com a Carteira fora do ar | 202; o cashback chega 8,7 s depois que a Carteira volta | **504, e o cashback se perde** |

Sem broker, o cashback chega antes, porque não há o relay de 200 ms em cada etapa. Em troca, a loja espera a cadeia inteira de reações, e um serviço fora do ar perde eventos para sempre. Por isso esta branch segue com Kafka e Redis. Os detalhes, as tabelas completas e os dados brutos estão em [docs/desempenho.md](docs/desempenho.md).
