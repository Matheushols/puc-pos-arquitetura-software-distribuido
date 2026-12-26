# Rota Viva: rastreamento e telemetria de frotas (RPC com gRPC)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 3 – RPC**
> Segundo backend da Unidade 3. O domínio segue as plataformas de rastreamento e telemetria de frotas que já existem no mercado, como Cobli e Sascar: cada caminhão tem um rastreador que envia a posição pela rede móvel, a central acompanha a frota em tempo real, recebe alertas e conversa com os motoristas. O nome "Rota Viva", a transportadora, os veículos e as pessoas deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21, grpc-java e Protocol Buffers, Spring Boot, PostgreSQL com PostGIS, Envoy (gRPC-Web para o painel), OpenSSL (certificados de teste) e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#21-plano-de-implementação) estão concluídas, com 128 testes verdes e os casos T01 a T22 cobertos. Os contratos estão em `proto/`. O build roda o `buf lint` e o `buf breaking` contra a versão publicada em `proto-publicados/`. Os três serviços são testados com PostgreSQL e PostGIS de verdade (Testcontainers) e com TLS mútuo real. O roteiro da seção 20.8 e o exemplo da seção 16 foram repetidos pelo Envoy no Compose, com o simulador e `scripts/roteiro.sh`: desvio a 2.390 m na terceira posição fora, buffer da serra com as duplicadas descartadas, ordem confirmada pelo app e Monitoramento retomando pelo cursor depois de reiniciado. Para rodar, veja [Como rodar](#25-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#26-decisões-de-implementação).

> **Aviso:** a regra de tempo de direção deste documento é **configurável** e inspirada no art. 67-C do Código de Trânsito Brasileiro (motorista profissional). Os valores usados no exemplo servem para fins didáticos e precisam de conferência jurídica numa implementação real.

---

## English

**Rota Viva** is a fleet tracking and telemetry platform. Trucks send their position every 10 seconds, the control center follows the fleet live, and the system raises alerts for route deviations, risk areas and long driving hours. Operators can also send orders to drivers and see when they are confirmed.

**Tech stack:** Java 21, gRPC (grpc-java), Protocol Buffers, Buf, Spring Boot, PostgreSQL with PostGIS, Envoy (gRPC-Web), Testcontainers, Docker Compose.

### Highlights

- **All four gRPC call types:** unary, client streaming for positions, server streaming for live alerts, and a two-way channel with drivers.
- **Works with poor signal:** trackers store positions while offline and send them later, and duplicates are discarded.
- **Geofencing with PostGIS** for planned routes and risk areas.
- **Resumable streams:** a client that reconnects continues from its last cursor.
- **Mutual TLS** with a certificate for each vehicle, and internal methods blocked at the edge.
- **Contract checks:** the build rejects incompatible changes to the `.proto` files.
- **128 automated tests** and a truck simulator.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify          # all tests
cp .env.exemplo .env   # for real use, change the password, key and tokens
docker compose --profile simulador up -d --build
./scripts/roteiro.sh   # end-to-end walkthrough
```

To try the calls in a browser, add `--profile swagger` to the `docker compose` command and open `http://localhost:8080/swagger-ui.html`.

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
6. [O estilo RPC e o gRPC](#6-o-estilo-rpc-e-o-grpc)
7. [Os quatro tipos de chamada no Rota Viva](#7-os-quatro-tipos-de-chamada-no-rota-viva)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [O contrato: arquivos `.proto`](#9-o-contrato-arquivos-proto)
10. [Prazos, cancelamento, erros e metadados](#10-prazos-cancelamento-erros-e-metadados)
11. [Desempenho: Protobuf contra JSON](#11-desempenho-protobuf-contra-json)
12. [Atributos de qualidade](#12-atributos-de-qualidade)
13. [ADR-U3-02: gRPC para telemetria e comunicação interna](#13-adr-u3-02-grpc-para-telemetria-e-comunicação-interna)
14. [Estrutura de repositório e pacotes](#14-estrutura-de-repositório-e-pacotes)
15. [Ciclos de vida](#15-ciclos-de-vida)
16. [Exemplo completo: Contagem a Vitória](#16-exemplo-completo-contagem-a-vitória)
17. [Tratamento de erros](#17-tratamento-de-erros)
18. [Segurança](#18-segurança)
19. [Estratégia de testes](#19-estratégia-de-testes)
20. [Como rodar com Docker](#20-como-rodar-com-docker)
21. [Plano de implementação](#21-plano-de-implementação)
22. [Ponte para os próximos protocolos](#22-ponte-para-os-próximos-protocolos)
23. [Glossário](#23-glossário)
24. [Referências](#24-referências)
25. [Como rodar](#25-como-rodar)
26. [Decisões de implementação](#26-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma transportadora com centenas de caminhões precisa responder, a qualquer momento:

- **Onde está cada caminhão?**
- **Ele saiu da rota planejada ou entrou numa área de risco?**
- **O motorista está dirigindo há tempo demais sem pausa?**
- **Como mandar uma ordem ao motorista e ter certeza de que ele recebeu?**

O rastreador de cada caminhão envia a posição a cada 10 segundos pela **rede móvel**. Na estrada, o sinal cai em serras e trechos isolados, e **cada megabyte de dados custa** no plano do chip de cada veículo. Com centenas de caminhões, o formato das mensagens e o jeito de enviá-las viram questões de custo e de confiabilidade.

### 1.2 Proposta

O **Rota Viva** é a plataforma de telemetria da transportadora:

- **Rastreadores** enviam posições continuamente e, quando ficam sem sinal, guardam e reenviam em lote;
- o **Monitoramento** avalia cada posição contra as cercas virtuais (rota planejada, áreas de risco) e contra a jornada do motorista;
- a **Central** acompanha a frota ao vivo, recebe alertas e conversa com os motoristas por um canal de mão dupla.

Toda a comunicação entre rastreadores, serviços e central usa **gRPC**.

### 1.3 O que vem do mercado

| Funcionalidade comum em rastreamento de frotas | No Rota Viva (MVP) |
|---|---|
| Posição em tempo real no mapa | Sim (painel via gRPC-Web) |
| Histórico de trajeto | Sim |
| Cerca virtual de rota (corredor) e de área (polígono) | Sim |
| Alertas de desvio, entrada e saída de área | Sim |
| Controle de tempo de direção do motorista | Sim |
| Envio de mensagens e ordens ao motorista, com confirmação | Sim |
| Armazenamento local quando o veículo fica sem sinal | Sim |
| Bloqueio remoto do veículo, câmeras, telemetria do motor (CAN) | Não |
| Roteirização e otimização de entregas | Não |

---

## 2. Atores

| Ator | Usa | Responsabilidades |
|---|---|---|
| **Rastreador** (equipamento no caminhão) | gRPC, rede móvel | Envia posições e eventos (ignição, pânico) |
| **App do motorista** (no celular ou tablet de bordo) | gRPC | Recebe ordens e mensagens, confirma, informa pausas |
| **Operador da central** | Painel web (gRPC-Web pelo Envoy) | Acompanha a frota, trata alertas, envia ordens |
| **Gestor de frota** | Painel web | Cadastra veículos, rotas e cercas, vê relatórios de jornada |
| **Serviços internos** | gRPC | Ingestão, Monitoramento e Central conversam entre si |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Três serviços gRPC: **Ingestão**, **Monitoramento** e **Central**
- Os **quatro tipos de chamada RPC**, cada um num uso real
- Contratos em `.proto`, versionados, com regras de compatibilidade
- Prazos, cancelamento, códigos de status, metadados, TLS mútuo entre serviços
- Painel no navegador por **gRPC-Web** através do Envoy
- Simulador de caminhões em contêiner

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Rastreador físico e firmware | O simulador cumpre o mesmo contrato |
| Mapa e telas do painel | O repositório é só de backend. O painel consome a API gRPC-Web |
| API pública para clientes da transportadora | Seria uma API REST de parceiros, como no Hospeda |
| Dados do motor (CAN, consumo) | Outra família de mensagens. Entra como evolução do `.proto` |

---

## 4. Requisitos funcionais

| ID | Requisito | Serviço | Tipo de RPC |
|---|---|---|---|
| RF01 | Receber posições do rastreador continuamente | Ingestão | *Streaming* do cliente |
| RF02 | Receber lote de posições guardadas sem sinal | Ingestão | *Streaming* do cliente |
| RF03 | Acompanhar um veículo ao vivo | Ingestão | *Streaming* do servidor |
| RF04 | Fornecer o fluxo de toda a frota ao Monitoramento | Ingestão | *Streaming* do servidor |
| RF05 | Consultar a última posição e o trajeto de um veículo | Ingestão | Unária |
| RF06 | Cadastrar cercas de rota e de área | Monitoramento | Unária |
| RF07 | Avaliar cercas e jornada a cada posição | Monitoramento | (interno) |
| RF08 | Entregar alertas ao vivo para a central | Monitoramento | *Streaming* do servidor |
| RF09 | Canal de mensagens e ordens entre central e motorista | Central | Bidirecional |
| RF10 | Registrar pausas informadas pelo motorista | Central | Bidirecional (no canal) |

---

## 5. Regras de negócio

### Posições

- **RN01: frequência.** Com a ignição ligada, o rastreador envia uma posição a cada **10 segundos**. Com a ignição desligada, a cada **5 minutos**.
- **RN02: posição única.** Uma posição é identificada por `(veículo, instante)`. Repetidas são ignoradas, para que reenvios depois de quedas de sinal não dupliquem o trajeto.
- **RN03: armazenamento sem sinal.** Sem conexão, o rastreador guarda até **2.000 posições** (mais de 5 horas a 10 s) e as envia em lote, em ordem, quando o sinal volta.
- **RN04: posição atrasada.** Posições com mais de **24 horas** são guardadas no histórico, mas não geram alertas em tempo real.

### Cercas virtuais

- **RN05: cerca de rota (corredor).** A rota planejada é uma linha. O corredor permitido é a faixa de **1 km para cada lado** da linha. Uma posição a mais de 1 km da rota gera alerta de **desvio de rota**.
- **RN06: confirmação do desvio.** O alerta só é disparado depois de **3 posições seguidas** fora do corredor (30 segundos), para não disparar com erro de GPS.
- **RN07: cerca de área.** Polígonos com tipo `RISCO` (alerta ao entrar) ou `BASE` (registra chegada e saída).

### Jornada do motorista

- **RN08: direção contínua.** O tempo de direção contínua é a soma dos períodos com o veículo em movimento (velocidade acima de 5 km/h). Paradas de menos de 30 minutos **não** zeram o contador. Uma pausa de **30 minutos ou mais** zera.
- **RN09: limite e aviso.** O limite de direção contínua é **5h30** (configurável). O Monitoramento gera um **aviso 15 minutos antes** e um alerta de **limite atingido** ao chegar a 5h30.
- **RN10: pausa informada.** O motorista informa o início e o fim da pausa pelo app. A pausa conta pela posição parada do veículo, e não só pelo botão do app.

### Ordens ao motorista

- **RN11: confirmação obrigatória.** Toda ordem da central precisa de **confirmação** do motorista. Sem confirmação em **5 minutos**, a ordem é reenviada. Depois de 3 envios sem resposta, vira alerta para o operador ligar para o motorista.
- **RN12: mensagens enquanto sem sinal.** Ordens enviadas enquanto o app está desconectado ficam guardadas e são entregues, em ordem, quando o canal é reaberto.

---

## 6. O estilo RPC e o gRPC

### 6.1 RPC

No estilo **RPC** (*Remote Procedure Call*), o cliente chama uma **operação** de um serviço remoto como se fosse uma função local: `consultarVeiculo(id)`. A ideia é antiga (Birrell e Nelson, 1984) e passou por CORBA, Java RMI, XML-RPC, SOAP e JSON-RPC. A diferença central em relação ao REST:

| | REST (Hospeda) | RPC (Rota Viva) |
|---|---|---|
| Unidade do contrato | **Recursos** e representações | **Operações** (serviços e métodos) |
| Vocabulário | Verbos HTTP genéricos (`GET`, `POST`...) | Métodos do domínio (`EnviarPosicoes`, `AcompanharVeiculo`) |
| Contrato | OpenAPI, geralmente opcional para o cliente | IDL obrigatória (`.proto`), com código gerado |
| Formato | Texto (JSON) | Binário (Protocol Buffers) |
| Transporte | HTTP/1.1 ou HTTP/2 | HTTP/2 |
| Fluxos contínuos | Não nativos | Nativos (*streaming* nos dois sentidos) |
| Navegador | Direto | Precisa de tradução (gRPC-Web) |
| Público típico | Parceiros externos, APIs públicas | Serviços internos, dispositivos, comunicação entre máquinas |

### 6.2 gRPC

O **gRPC** foi criado no Google e aberto em 2015. É hoje um projeto da CNCF. As peças:

| Peça | Papel |
|---|---|
| **Protocol Buffers** | Linguagem de definição (IDL) e formato binário das mensagens |
| **Geração de código** | O compilador `protoc` gera, a partir do `.proto`, classes de mensagem e *stubs* de cliente e servidor em várias linguagens |
| **HTTP/2** | Várias chamadas simultâneas numa única conexão, cabeçalhos comprimidos, *streams* nos dois sentidos |
| **Canal** (*channel*) | Conexão de longa duração do cliente com o servidor, reaproveitada por todas as chamadas |
| **Prazo** (*deadline*) | Limite de tempo absoluto de uma chamada, propagado entre serviços |
| **Metadados** | Pares chave-valor enviados como cabeçalhos HTTP/2 (autenticação, rastreamento) |
| **Códigos de status** | 17 códigos próprios (`OK`, `INVALID_ARGUMENT`, `NOT_FOUND`, `DEADLINE_EXCEEDED`...) |

---

## 7. Os quatro tipos de chamada no Rota Viva

| Tipo | Quem envia o quê | Serviço e método | Por que este tipo |
|---|---|---|---|
| **Unária** | 1 requisição → 1 resposta | `Telemetria.ConsultarVeiculo`, `Cercas.CriarCerca` | Pergunta e resposta simples |
| ***Streaming* do cliente** | N mensagens → 1 resposta | `Telemetria.EnviarPosicoes` | O rastreador manda posições sem esperar resposta a cada uma. A resposta vem no fim, com o resumo do que foi aceito |
| ***Streaming* do servidor** | 1 requisição → N mensagens | `Telemetria.AcompanharVeiculo`, `Telemetria.AcompanharFrota`, `Alertas.AcompanharAlertas` | Quem acompanha não pergunta "e agora?" a cada segundo: o servidor empurra cada novidade |
| **Bidirecional** | N ↔ N, independentes | `Central.Canal` | A central manda ordens quando quer e o motorista manda confirmações, pausas e mensagens quando quer, pelo mesmo canal aberto |

```mermaid
sequenceDiagram
    participant R as Rastreador
    participant I as Ingestão
    participant M as Monitoramento
    participant C as Central (operador)
    participant A as App do motorista

    Note over R,I: Streaming do cliente
    R->>I: Posicao
    R->>I: Posicao
    R->>I: Posicao ... (fecha o envio)
    I-->>R: ResumoEnvio

    Note over I,M: Streaming do servidor
    M->>I: AcompanharFrota()
    I-->>M: Posicao
    I-->>M: Posicao
    I-->>M: Posicao ...

    Note over C,M: Unária
    C->>M: CriarCerca(rota)
    M-->>C: Cerca

    Note over C,A: Bidirecional
    A->>C: abre Canal
    C-->>A: Ordem "pare no próximo posto"
    A->>C: Confirmacao
    A->>C: InicioPausa
```

---

## 8. Visão arquitetural da solução

### 8.1 Topologia

```mermaid
flowchart LR
    subgraph veiculos [Caminhões]
        r1([Rastreador])
        a1([App do motorista])
    end
    subgraph escritorio [Central]
        nav([Painel no navegador])
    end

    env["Envoy<br/>gRPC-Web ↔ gRPC<br/>terminação TLS externa"]

    subgraph servicos ["Serviços gRPC (TLS mútuo entre si)"]
        ing["Ingestão<br/>Telemetria"]
        mon["Monitoramento<br/>Cercas, Jornada, Alertas"]
        cen["Central<br/>Canal com motoristas"]
    end

    pg[("PostgreSQL + PostGIS<br/>posições, cercas, jornadas, ordens")]
    sim([Simulador de caminhões])

    r1 -->|"EnviarPosicoes (client stream)"| env
    sim -->|"EnviarPosicoes"| env
    a1 <-->|"Canal (bidi)"| env
    nav -->|"gRPC-Web"| env
    env --> ing & mon & cen

    mon -->|"AcompanharFrota (server stream)"| ing
    cen -->|"AcompanharAlertas (server stream)"| mon
    ing --> pg
    mon --> pg
    cen --> pg
```

O **Envoy** é a porta de entrada: os rastreadores e o app falam gRPC nativo, e o navegador fala **gRPC-Web**, que o Envoy traduz. Dentro da rede, os serviços se falam por gRPC com **TLS mútuo**: cada um prova a sua identidade com certificado.

### 8.2 Por que o Monitoramento **assina** o fluxo da Ingestão

O Monitoramento abre **uma** chamada `AcompanharFrota` com a Ingestão e recebe, por ela, todas as posições aceitas, enquanto a chamada durar. É um *streaming* do servidor de longa duração entre serviços: substitui milhares de chamadas unárias e mantém a ordem por veículo. Se a chamada cair, o Monitoramento reabre informando a **última posição recebida** (`desde`), e a Ingestão reenvia o que faltou a partir do banco.

### 8.3 Diagrama de entidades: mensagens e serviços do contrato

```mermaid
classDiagram
    direction LR

    class Telemetria {
        <<service>>
        +EnviarPosicoes(stream Posicao) ResumoEnvio
        +AcompanharVeiculo(PedidoAcompanhamento) stream Posicao
        +AcompanharFrota(PedidoFrota) stream Posicao
        +ConsultarVeiculo(PedidoVeiculo) EstadoVeiculo
        +ConsultarTrajeto(PedidoTrajeto) Trajeto
    }
    class Cercas {
        <<service>>
        +CriarCerca(NovaCerca) Cerca
        +ListarCercas(PedidoListagem) ListaCercas
        +RemoverCerca(PedidoRemocao) Vazio
    }
    class Alertas {
        <<service>>
        +AcompanharAlertas(FiltroAlertas) stream Alerta
        +ReconhecerAlerta(Reconhecimento) Alerta
    }
    class Central {
        <<service>>
        +Canal(stream MensagemMotorista) stream MensagemCentral
        +EnviarOrdem(NovaOrdem) Ordem
    }

    class Posicao {
        <<message>>
        +uint32 veiculo_id = 1
        +int64 instante_ms = 2
        +sint32 latitude_e6 = 3
        +sint32 longitude_e6 = 4
        +uint32 velocidade_kmh = 5
        +uint32 rumo_graus = 6
        +bool ignicao = 7
        +uint32 odometro_m = 8
    }
    class ResumoEnvio {
        <<message>>
        +uint32 recebidas
        +uint32 aceitas
        +uint32 duplicadas
        +int64 ultimo_instante_ms
    }
    class Alerta {
        <<message>>
        +string id
        +uint32 veiculo_id
        +TipoAlerta tipo
        +Severidade severidade
        +int64 instante_ms
        +string descricao
    }
    class TipoAlerta {
        <<enum>>
        TIPO_ALERTA_NAO_INFORMADO = 0
        DESVIO_DE_ROTA = 1
        ENTRADA_AREA_RISCO = 2
        AVISO_JORNADA = 3
        LIMITE_JORNADA = 4
        ORDEM_SEM_CONFIRMACAO = 5
    }
    class MensagemMotorista {
        <<message, oneof conteudo>>
        +Identificacao identificacao
        +Confirmacao confirmacao
        +InicioPausa inicio_pausa
        +FimPausa fim_pausa
        +TextoLivre texto
    }
    class MensagemCentral {
        <<message, oneof conteudo>>
        +Ordem ordem
        +TextoLivre texto
        +AvisoJornada aviso_jornada
    }
    class Ordem {
        <<message>>
        +string id
        +TipoOrdem tipo
        +string instrucao
        +int64 enviada_ms
        +uint32 tentativa
    }

    Telemetria ..> Posicao
    Telemetria ..> ResumoEnvio
    Alertas ..> Alerta
    Alerta --> TipoAlerta
    Central ..> MensagemMotorista
    Central ..> MensagemCentral
    MensagemCentral *-- Ordem
```

**Como ler:**

- Os números ao lado dos campos (`= 1`, `= 2`...) são os **números de campo** do Protobuf. É **eles**, e não os nomes, que vão nos bytes. Por isso nunca podem ser reaproveitados (seção 9.3).
- Latitude e longitude vão como **inteiros em microgaus** (`sint32`, multiplicados por 1.000.000) em vez de `double`. Isso dá precisão de cerca de 11 cm e ocupa menos bytes (seção 11).
- `oneof` garante que cada mensagem do canal tenha **exatamente um** tipo de conteúdo: ou é uma confirmação, ou é um início de pausa, nunca os dois.
- Todo `enum` começa com um valor `0` "não informado", como recomenda o guia de estilo do Protobuf: é o valor que um campo ausente assume.

### 8.4 Diagrama de entidades do domínio (dentro dos serviços)

```mermaid
classDiagram
    direction LR

    class Veiculo {
        +int id
        +String placa
        +String descricao
        +Long motoristaAtual
    }
    class PosicaoRegistrada {
        +int veiculoId
        +Instant instante
        +Point local
        +int velocidadeKmh
        +boolean ignicao
        +Instant recebidaEm
    }
    class CercaRota {
        +UUID id
        +int veiculoId
        +LineString trajeto
        +int metadeLarguraM
        +contem(Point) boolean
        +distanciaM(Point) double
    }
    class CercaArea {
        +UUID id
        +String nome
        +TipoArea tipo
        +Polygon area
    }
    class AvaliadorDesvio {
        -Map~Integer,Integer~ foraSeguidas
        +avaliar(PosicaoRegistrada, CercaRota) Optional~Alerta~
    }
    class Jornada {
        +long motoristaId
        +Duration direcaoContinua
        +Duration pausaEmCurso
        +Instant ultimaPosicao
        +registrar(PosicaoRegistrada) List~EventoJornada~
    }
    class OrdemMotorista {
        +UUID id
        +long motoristaId
        +String instrucao
        +int tentativas
        +StatusOrdem status
        +Instant enviadaEm
        +Instant confirmadaEm
    }

    Veiculo "1" --> "*" PosicaoRegistrada
    Veiculo "1" --> "0..1" CercaRota
    AvaliadorDesvio ..> CercaRota
    Jornada ..> PosicaoRegistrada
    OrdemMotorista ..> Veiculo
```

### 8.5 Diagrama de entidades persistidas

```mermaid
erDiagram
    VEICULO ||--o{ POSICAO : registra
    VEICULO ||--o{ CERCA_ROTA : segue
    MOTORISTA ||--o{ JORNADA_DIA : cumpre
    MOTORISTA ||--o{ ORDEM : recebe
    VEICULO ||--o{ ALERTA : gera
    CERCA_AREA ||--o{ ALERTA : origina

    VEICULO {
        int id PK
        varchar placa UK
        varchar descricao
        bigint motorista_atual FK
        varchar certificado_cn UK
    }
    MOTORISTA {
        bigint id PK
        varchar nome_cifrado
        varchar cnh_hash UK
    }
    POSICAO {
        int veiculo_id PK,FK
        timestamptz instante PK
        geography local
        smallint velocidade_kmh
        smallint rumo_graus
        boolean ignicao
        int odometro_m
        timestamptz recebida_em
    }
    CERCA_ROTA {
        uuid id PK
        int veiculo_id FK
        geography trajeto
        int metade_largura_m
        boolean ativa
    }
    CERCA_AREA {
        uuid id PK
        varchar nome
        varchar tipo
        geography area
    }
    JORNADA_DIA {
        bigint motorista_id PK,FK
        date dia PK
        int direcao_continua_s
        int direcao_total_s
        int pausas_s
        timestamptz atualizada_em
    }
    ALERTA {
        uuid id PK
        int veiculo_id FK
        uuid cerca_area_id FK
        varchar tipo
        varchar severidade
        timestamptz instante
        varchar descricao
        timestamptz reconhecido_em
        varchar reconhecido_por
    }
    ORDEM {
        uuid id PK
        bigint motorista_id FK
        varchar tipo
        varchar instrucao
        smallint tentativas
        varchar status
        timestamptz enviada_em
        timestamptz confirmada_em
    }
```

**Restrições:**

- `POSICAO`: chave `(veiculo_id, instante)`, para RN02. O `INSERT ... ON CONFLICT DO NOTHING` descarta reenvios, e a contagem de linhas afetadas alimenta o campo `duplicadas` do `ResumoEnvio`.
- `POSICAO.local` e as cercas usam o tipo `geography` do PostGIS. A distância à rota é `ST_Distance(local, trajeto)` em metros, e a regra do corredor é `ST_DWithin(local, trajeto, 1000)`.
- `POSICAO` é **particionada por mês**. Com 300 caminhões a 10 s, são cerca de 28 milhões de linhas por mês (seção 11.3).
- `VEICULO.certificado_cn`: o nome no certificado do rastreador. É assim que a Ingestão sabe qual veículo está enviando (seção 18).

### 8.6 Sequência: posições até o alerta

```mermaid
sequenceDiagram
    autonumber
    participant R as Rastreador 1042
    participant E as Envoy
    participant I as Ingestão
    participant DB as PostGIS
    participant M as Monitoramento
    participant C as Central (painel)

    R->>E: abre EnviarPosicoes (stream)
    E->>I: encaminha (HTTP/2)
    loop a cada 10 s
        R->>I: Posicao
        I->>DB: INSERT ON CONFLICT DO NOTHING
        I-->>M: Posicao (no stream AcompanharFrota)
        M->>M: avalia corredor (ST_DWithin) e jornada
    end
    Note over M: 3ª posição seguida fora do corredor
    M->>DB: INSERT alerta DESVIO_DE_ROTA
    M-->>C: Alerta (no stream AcompanharAlertas)
```

---

## 9. O contrato: arquivos `.proto`

### 9.1 Organização

```
proto/
└── rotaviva/
    ├── telemetria/v1/telemetria.proto
    ├── monitoramento/v1/cercas.proto
    ├── monitoramento/v1/alertas.proto
    └── central/v1/central.proto
```

O **número da versão está no pacote** (`rotaviva.telemetria.v1`). Uma versão incompatível vira um pacote novo (`v2`), e os dois podem rodar lado a lado no mesmo servidor.

### 9.2 `telemetria.proto` (trecho)

```protobuf
syntax = "proto3";

package rotaviva.telemetria.v1;

option java_multiple_files = true;
option java_package = "br.pucminas.rotaviva.telemetria.v1";

service Telemetria {
  // Streaming do cliente: o rastreador envia posições e, ao fechar o envio, recebe o resumo.
  rpc EnviarPosicoes(stream Posicao) returns (ResumoEnvio);

  // Streaming do servidor: acompanha um veículo enquanto a chamada estiver aberta.
  rpc AcompanharVeiculo(PedidoAcompanhamento) returns (stream Posicao);

  // Streaming do servidor: fluxo de toda a frota, para serviços internos.
  rpc AcompanharFrota(PedidoFrota) returns (stream Posicao);

  // Unária.
  rpc ConsultarVeiculo(PedidoVeiculo) returns (EstadoVeiculo);
}

message Posicao {
  uint32 veiculo_id     = 1;
  int64  instante_ms    = 2;   // milissegundos desde 1970 (UTC)
  sint32 latitude_e6    = 3;   // graus × 1.000.000 (sint32: negativos ocupam poucos bytes)
  sint32 longitude_e6   = 4;
  uint32 velocidade_kmh = 5;
  uint32 rumo_graus     = 6;
  bool   ignicao        = 7;
  uint32 odometro_m     = 8;
  reserved 9;                  // era "bateria_pct" na versão 1.0 (removido)
  reserved "bateria_pct";
}

message ResumoEnvio {
  uint32 recebidas          = 1;
  uint32 aceitas            = 2;
  uint32 duplicadas         = 3;
  int64  ultimo_instante_ms = 4;
}

message PedidoFrota {
  int64 desde_ms = 1;          // para retomar o fluxo depois de uma queda
}
```

### 9.3 Evoluindo o contrato sem quebrar rastreadores

Rastreadores na estrada não são atualizados todos ao mesmo tempo: haverá equipamentos com o contrato antigo por meses. As regras:

| Mudança | Compatível? | Por quê |
|---|---|---|
| Acrescentar campo com **número novo** | Sim | Servidor antigo ignora o campo desconhecido. Cliente antigo não envia, e o servidor lê o valor padrão |
| Remover campo | Sim, **se** o número e o nome forem marcados `reserved` | Impede que alguém reaproveite o número com outro significado |
| Mudar o **número** de um campo | **Não** | Os bytes antigos passam a ser lidos como outro campo |
| Mudar o tipo (`int32` para `string`) | **Não** | A decodificação quebra |
| Renomear um campo | Sim nos bytes, **não** no código gerado e no JSON | Evitar. Se necessário, só com aviso |
| Acrescentar valor num `enum` | Sim | Cliente antigo recebe o número e trata como desconhecido |
| Acrescentar método num serviço | Sim | Clientes antigos não o chamam |

No build, a ferramenta **Buf** (Apache 2.0) roda `buf lint` (guia de estilo) e `buf breaking` (compara com a versão publicada e **falha** se houver mudança incompatível no mesmo pacote).

---

## 10. Prazos, cancelamento, erros e metadados

### 10.1 Prazos (*deadlines*)

Em gRPC, o cliente define um **prazo absoluto** ("responda até 09:12:30.500"), e não um tempo limite relativo. Esse prazo **viaja** com a chamada: se um serviço chama outro para atender a primeira, passa o **tempo que sobrou**.

| Chamada | Prazo | Observação |
|---|---|---|
| Painel → `ConsultarVeiculo` | 500 ms | |
| Painel → `CriarCerca` | 2 s | A Central valida a geometria e chama o Monitoramento com o prazo restante |
| Rastreador → `EnviarPosicoes` | sem prazo, com *keepalive* | Chamada de longa duração. A conexão é verificada por *pings* HTTP/2 a cada 30 s |
| Monitoramento → `AcompanharFrota` | sem prazo, com *keepalive* e retomada por `desde_ms` | |
| App → `Canal` | sem prazo, com *keepalive* | |

Se o prazo vence, o cliente recebe `DEADLINE_EXCEEDED`, e **o servidor é avisado** (o contexto da chamada é cancelado). O serviço para o trabalho na hora, em vez de continuar fazendo algo que ninguém vai ler.

### 10.2 Códigos de status

| Código gRPC | Quando no Rota Viva | Equivalente HTTP mais próximo |
|---|---|---|
| `OK` | Sucesso | 200 |
| `INVALID_ARGUMENT` | Latitude fora de −90 a 90, geometria de cerca inválida | 400 |
| `NOT_FOUND` | Veículo inexistente | 404 |
| `ALREADY_EXISTS` | Cerca com o mesmo nome | 409 |
| `PERMISSION_DENIED` | Rastreador enviando posição de outro veículo | 403 |
| `UNAUTHENTICATED` | Sem certificado ou *token* | 401 |
| `RESOURCE_EXHAUSTED` | Rastreador acima do limite de mensagens por segundo | 429 |
| `FAILED_PRECONDITION` | Remover cerca de rota de uma viagem em andamento | 412/422 |
| `DEADLINE_EXCEEDED` | Prazo vencido | 504 |
| `UNAVAILABLE` | Serviço fora do ar, conexão perdida. **O cliente deve tentar de novo** | 503 |
| `INTERNAL` | Erro inesperado | 500 |

Detalhes do erro vão no modelo rico de erros do gRPC (`google.rpc.Status` com `BadRequest.FieldViolation`), para que o cliente saiba **qual campo** estava errado.

### 10.3 Novas tentativas

O canal gRPC de cada cliente tem uma **política de novas tentativas** declarada:

```json
{
  "methodConfig": [{
    "name": [{ "service": "rotaviva.telemetria.v1.Telemetria", "method": "ConsultarVeiculo" }],
    "retryPolicy": {
      "maxAttempts": 3,
      "initialBackoff": "0.1s",
      "maxBackoff": "1s",
      "backoffMultiplier": 2,
      "retryableStatusCodes": ["UNAVAILABLE"]
    }
  }]
}
```

Só chamadas **seguras de repetir** têm nova tentativa automática. O `EnviarPosicoes` não precisa: o rastreador guarda o que não foi confirmado e reenvia num novo *stream*, e a RN02 descarta as repetidas.

### 10.4 Metadados

| Metadado | Quem envia | Para quê |
|---|---|---|
| `traceparent` | Todos | Rastreamento distribuído (mesmo padrão W3C da Trilha) |
| `authorization: Bearer ...` | Painel e app do motorista | Identidade do operador ou do motorista |
| `x-versao-firmware` | Rastreador | Métricas e compatibilidade |
| `grpc-timeout` | Automático | Leva o prazo da chamada |

Os rastreadores e os serviços internos são identificados pelo **certificado** (TLS mútuo), e não por metadado.

### 10.5 Balanceamento de carga

Uma conexão gRPC é **longa** e carrega muitas chamadas. Um balanceador de conexão (camada 4) mandaria **todas** as chamadas de um cliente para a mesma instância, para sempre. O Rota Viva usa duas estratégias:

| Onde | Estratégia |
|---|---|
| Rastreadores e painel → serviços | O **Envoy** balanceia **por chamada** (camada 7, entende HTTP/2) |
| Serviço → serviço | Balanceamento **no cliente**: o canal gRPC resolve o nome e usa a política `round_robin` entre as instâncias |
| *Streams* longos | Os servidores definem `max_connection_age` de 30 min: o cliente reconecta e se redistribui |

---

## 11. Desempenho: Protobuf contra JSON

### 11.1 A mesma posição nos dois formatos

Posição do caminhão 1042 às 06:12:30 de 15/03/2027, em Contagem:

**JSON (como seria numa API REST):**

```json
{"veiculoId":1042,"instante":"2027-03-15T09:12:30.000Z","latitude":-19.931234,"longitude":-44.05321,"velocidadeKmh":78,"rumoGraus":112,"ignicao":true,"odometroM":452318900}
```

**172 bytes**, mesmo sem espaços.

**Protobuf (mensagem `Posicao`):**

| Campo | Número | Valor | Bytes (chave + valor) |
|---|---|---|---|
| `veiculo_id` | 1 | 1042 | 1 + 2 = 3 |
| `instante_ms` | 2 | 1805101950000 | 1 + 6 = 7 |
| `latitude_e6` | 3 | −19931234 (*zigzag*) | 1 + 4 = 5 |
| `longitude_e6` | 4 | −44053210 (*zigzag*) | 1 + 4 = 5 |
| `velocidade_kmh` | 5 | 78 | 1 + 1 = 2 |
| `rumo_graus` | 6 | 112 | 1 + 1 = 2 |
| `ignicao` | 7 | true | 1 + 1 = 2 |
| `odometro_m` | 8 | 452318900 | 1 + 5 = 6 |
| **Total** | | | **32 bytes** |

A mensagem binária fica **5,4 vezes menor**, porque:

- os nomes dos campos não vão nos bytes, só os números (1 byte cada);
- os inteiros usam *varint*: números pequenos ocupam poucos bytes;
- `sint32` usa codificação *zigzag*, que mantém negativos pequenos (sem ela, um negativo ocuparia 10 bytes);
- o instante é um inteiro, e não uma data em texto de 24 caracteres.

### 11.2 Consumo de dados por caminhão

Premissas: posição a cada 10 s, **10 horas** de operação por dia, **26 dias** por mês = 3.600 / 10 × 10 × 26 = **93.600 posições por mês**.

| Forma de envio | Bytes por posição | **Por caminhão, por mês** |
|---|---|---|
| gRPC em *stream* (32 bytes + 5 bytes do prefixo de mensagem do gRPC) | 37 | **≈ 3,5 MB** |
| JSON, só o corpo | 172 | ≈ 16,1 MB |
| JSON numa requisição REST por posição (corpo + cerca de 350 bytes de cabeçalhos HTTP, **estimativa**) | ≈ 522 | **≈ 48,9 MB** |

Os cabeçalhos HTTP/2 do *stream* vão uma vez, na abertura, e depois são comprimidos (HPACK). Cada quadro de dados HTTP/2 acrescenta 9 bytes, e o rastreador agrupa algumas posições por quadro, então o número real fica perto da primeira linha.

**Para a frota de 300 caminhões:** cerca de **1 GB por mês** com gRPC, contra cerca de **14,7 GB** com REST e JSON. Num plano de dados por chip, é a diferença entre o plano mais barato e um plano maior em cada veículo.

### 11.3 Volume no banco

300 caminhões × 93.600 posições = **28,1 milhões de posições por mês**. Por isso a tabela `POSICAO` é particionada por mês e as partições com mais de 13 meses vão para armazenamento barato (seção 8.5).

---

## 12. Atributos de qualidade

### 12.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Desempenho e custo: dados móveis**

| Parte | Valor |
|---|---|
| Fonte | 300 rastreadores |
| Estímulo | Posição a cada 10 s |
| Artefato | Ingestão |
| Ambiente | Operação normal, rede móvel |
| Resposta | Posições aceitas e repassadas ao Monitoramento |
| Medida | Menos de 4 MB por caminhão por mês. Posição disponível na central em menos de 2 s |

**Confiabilidade: sem sinal na serra**

| Parte | Valor |
|---|---|
| Fonte | Rastreador |
| Estímulo | 12 minutos sem sinal |
| Artefato | Rastreador e Ingestão |
| Ambiente | Viagem |
| Resposta | O rastreador guarda e reenvia em lote. Nenhuma posição perdida, nenhuma duplicada |
| Medida | Trajeto completo no histórico |

**Modificabilidade: rastreadores de versões diferentes**

| Parte | Valor |
|---|---|
| Fonte | Fornecedor do rastreador |
| Estímulo | Firmware novo envia um campo a mais (`temperatura_bau`) |
| Artefato | Contrato `.proto` |
| Ambiente | Frota com firmwares antigos e novos ao mesmo tempo |
| Resposta | Ingestão aceita os dois. O `buf breaking` aprova a mudança |
| Medida | Zero rastreadores antigos quebrados |

**Disponibilidade: Monitoramento reinicia**

| Parte | Valor |
|---|---|
| Fonte | Publicação de nova versão |
| Estímulo | Monitoramento fica 40 s fora |
| Artefato | Fluxo `AcompanharFrota` |
| Ambiente | Operação normal |
| Resposta | Ao voltar, reabre o fluxo com `desde_ms` e recebe o que faltou |
| Medida | Nenhuma posição sem avaliação de cerca e jornada |

### 12.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Latência de alerta | Desvio de rota na central em até 45 s (30 s de confirmação + processamento) |
| Segurança | TLS mútuo em toda comunicação entre serviços e com rastreadores |
| Interoperabilidade | Contratos `.proto` geram clientes em Java (serviços), C (firmware) e TypeScript (painel) |

---

## 13. ADR-U3-02: gRPC para telemetria e comunicação interna

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-17 |
| **Contexto** | Centenas de dispositivos enviam posições continuamente por rede móvel cara e instável. Serviços internos trocam fluxos contínuos (posições, alertas) e precisam de contratos rígidos. A central precisa de comunicação nos dois sentidos com os motoristas. O painel roda no navegador. Só ferramentas gratuitas. |
| **Decisão** | gRPC com Protocol Buffers para toda a comunicação: os quatro tipos de chamada conforme a seção 7, prazos propagados, TLS mútuo entre serviços e com rastreadores, contratos versionados por pacote e verificados com Buf. **Envoy** (Apache 2.0) na borda, traduzindo gRPC-Web para o painel e balanceando por chamada. |
| **Alternativas consideradas** | **REST com JSON (como o Hospeda):** simples e universal, mas cerca de 14 vezes mais dados por posição e sem *streaming* nativo nos dois sentidos. **MQTT:** protocolo leve e muito usado em IoT, excelente para os rastreadores, mas resolveria só a parte dos dispositivos, e os serviços internos e o canal com o motorista precisariam de outro protocolo. É uma evolução possível só para a borda dos rastreadores. **WebSocket:** cobre o canal bidirecional, mas sem contrato tipado nem geração de código (é o backend 16). **Kafka entre os serviços (como o Volta):** desacopla mais, mas acrescenta um broker para três serviços. O *streaming* do servidor com retomada por `desde_ms` resolve com menos peças. |
| **Consequências** | (+) Mensagens muito menores. Contratos tipados com código gerado. Fluxos contínuos nativos. Prazos e cancelamento de ponta a ponta. (−) Não roda direto no navegador (precisa do Envoy). Mensagens binárias são mais difíceis de inspecionar (usa-se `grpcurl` e o reflexo de serviço só no ambiente de desenvolvimento). Balanceamento exige cuidado com conexões longas. |

---

## 14. Estrutura de repositório e pacotes

```
rota-viva/
├── docker-compose.yml
├── buf.yaml, buf.gen.yaml                   (lint, breaking, geração)
├── proto/rotaviva/...                       (contratos: seção 9.1)
├── rotaviva-contratos/                      (código Java gerado a partir dos .proto)
├── servico-ingestao/
│   └── br/pucminas/rotaviva/ingestao
│       ├── grpc/        TelemetriaServico (implementa TelemetriaGrpc.TelemetriaImplBase)
│       ├── fluxo/       DistribuidorPosicoes (envia a cada assinante, com retomada)
│       └── persistencia/ PosicaoRepository (INSERT ON CONFLICT)
├── servico-monitoramento/
│   └── br/pucminas/rotaviva/monitoramento
│       ├── grpc/        CercasServico, AlertasServico, ClienteFrota (assina AcompanharFrota)
│       ├── regras/      AvaliadorDesvio, AvaliadorArea, CalculadoraJornada
│       └── persistencia/
├── servico-central/
│   └── br/pucminas/rotaviva/central
│       ├── grpc/        CentralServico (Canal bidirecional), ClienteAlertas
│       ├── canal/       SessoesMotoristas, FilaOrdensPendentes, ReenvioOrdens
│       └── persistencia/
├── simulador/                               (caminhões virtuais, cliente gRPC)
└── docker/
    ├── envoy/envoy.yaml
    ├── certs/gerar.sh                        (autoridade de teste e certificados)
    └── db/init/01_postgis.sql
```

**Regra de dependência:** os serviços só dependem de `rotaviva-contratos` para falar entre si. Nenhum serviço importa classes de outro serviço.

---

## 15. Ciclos de vida

### 15.1 Chamada de *streaming* do rastreador

```mermaid
stateDiagram-v2
    [*] --> CONECTANDO: ignição ligada ou sinal voltou
    CONECTANDO --> ENVIANDO: stream EnviarPosicoes aberto
    ENVIANDO --> ENVIANDO: Posicao a cada 10 s
    ENVIANDO --> GUARDANDO: UNAVAILABLE ou keepalive sem resposta
    GUARDANDO --> CONECTANDO: tentativa de reconexão (1 s, 2 s, 4 s... até 60 s)
    ENVIANDO --> FECHANDO: ignição desligada ou max_connection_age
    FECHANDO --> [*]: ResumoEnvio recebido, posições confirmadas apagadas da memória
```

### 15.2 Ordem ao motorista

```mermaid
stateDiagram-v2
    [*] --> PENDENTE: operador envia
    PENDENTE --> ENTREGUE: canal aberto, mensagem enviada
    ENTREGUE --> CONFIRMADA: motorista confirma
    ENTREGUE --> PENDENTE: 5 min sem confirmação (nova tentativa)
    PENDENTE --> ESCALADA: 3 tentativas sem confirmação
    CONFIRMADA --> [*]
    ESCALADA --> [*]: operador liga para o motorista
```

### 15.3 Alerta

```mermaid
stateDiagram-v2
    [*] --> ABERTO: gerado pelo Monitoramento
    ABERTO --> RECONHECIDO: operador reconhece
    RECONHECIDO --> RESOLVIDO: situação normalizada (volta ao corredor, pausa feita)
    ABERTO --> RESOLVIDO: normalizou antes de ser reconhecido
    RESOLVIDO --> [*]
```

---

## 16. Exemplo completo: Contagem a Vitória

### 16.1 O cenário

O caminhão **1042** (placa fictícia RVV-1A42), dirigido por **Sérgio**, sai do centro de distribuição de **Contagem (MG)** às **06:00 de segunda-feira, 15/03/2027**, com destino a **Vitória (ES)**. A distância em linha reta é de cerca de 393 km. Pela estrada, a viagem passa de 500 km.

A cerca de rota é o corredor de 1 km para cada lado da rota planejada (RN05). O limite de direção contínua é 5h30, com aviso 15 minutos antes (RN09).

### 16.2 O começo da viagem

Às 06:00, a ignição liga e o rastreador abre o *stream* `EnviarPosicoes`. A cada 10 segundos, uma mensagem de 32 bytes. A Ingestão grava e repassa ao Monitoramento pelo fluxo `AcompanharFrota`, que já estava aberto desde a madrugada.

Na central, a operadora **Paula** abre o painel. O navegador chama `AcompanharVeiculo(1042)` por gRPC-Web, e o Envoy traduz para gRPC. Cada posição nova aparece no mapa sem o painel perguntar.

### 16.3 A parada para abastecer

| Hora | Situação | Direção contínua |
|---|---|---|
| 06:00 | Saída | 0 |
| 08:40 | Para para abastecer | 2h40 |
| 08:50 | Volta à estrada (parada de 10 min, menos de 30: **não zera**, RN08) | 2h40 |

### 16.4 Doze minutos sem sinal

Entre **09:10 e 09:22**, numa serra, o rastreador perde o sinal. O *stream* cai com `UNAVAILABLE`, e o rastreador passa a **guardar** as posições (RN03).

| Hora | O que acontece |
|---|---|
| 09:10:00 | Última posição entregue |
| 09:10:10 a 09:22:00 | 72 posições guardadas (12 min × 6 por minuto) |
| 09:22:05 | Sinal volta. O rastreador abre um **novo** `EnviarPosicoes` e envia as 72 guardadas, em ordem, seguidas das novas |
| 09:22:06 | Uma das 72 já tinha chegado à Ingestão antes de a conexão cair, mas o rastreador não recebeu a confirmação |

Quando o rastreador fecha esse *stream* de recuperação, recebe:

```text
ResumoEnvio { recebidas: 72, aceitas: 71, duplicadas: 1, ultimo_instante_ms: 1805113320000 }
```

A posição repetida foi descartada pela chave `(veiculo_id, instante)` (RN02). O trajeto no histórico ficou completo, sem buracos e sem pontos duplicados. O Monitoramento recebe as 71 posições pelo fluxo `AcompanharFrota` e avalia todas, porque têm menos de 24 horas (RN04).

### 16.5 O desvio de rota

Às **10:05**, Sérgio entra numa estrada vicinal para fugir de um congestionamento.

| Hora | Distância da rota | Fora do corredor? | Contagem (RN06) |
|---|---|---|---|
| 10:05:00 | 620 m | não | 0 |
| 10:05:10 | 1.240 m | sim | 1 |
| 10:05:20 | 1.810 m | sim | 2 |
| 10:05:30 | 2.390 m | sim | **3 → alerta** |

O Monitoramento grava o alerta `DESVIO_DE_ROTA` e o envia pelo fluxo `AcompanharAlertas`, que a Central mantém aberto. O alerta aparece no painel da Paula às 10:05:31. Ela usa o **canal bidirecional** para perguntar ao Sérgio, que responde pelo app: "Desvio por acidente na pista, volto em 8 km". Paula reconhece o alerta. Às 10:19, o caminhão volta ao corredor, e o alerta é marcado como `RESOLVIDO`.

### 16.6 A jornada chegando ao limite

Somando os períodos em movimento desde 06:00 e descontando a parada de 10 minutos, que não zerou o contador:

| Hora | Direção contínua | Evento |
|---|---|---|
| 11:25 | 5h15 | **Aviso** `AVISO_JORNADA` (15 min antes, RN09). O Monitoramento alerta a central e a Central envia ao app: "Faltam 15 minutos para o limite de direção contínua" |
| 11:26 | | Paula envia uma **ordem** pelo canal: "Pare no posto do km 112 para a pausa" |
| 11:27 | | Sérgio **confirma** a ordem pelo app (RN11) |
| 11:38 | 5h28 | Caminhão para no posto. Sérgio toca em "Início de pausa" |
| 12:08 | 0 | 30 minutos parado: **contador zerado** (RN08). Sérgio toca em "Fim de pausa" |

Pelas contas da RN08, o limite de 5h30 seria atingido às **11:40**: são 5h30 de direção somadas a partir das 06:00, mais os 10 minutos da parada para abastecer. A parada às 11:38 evitou o alerta de limite.

**A troca de mensagens pelo canal bidirecional entre 11:25 e 11:27:**

```text
Central → App   MensagemCentral { aviso_jornada { restante_s: 900 } }
Central → App   MensagemCentral { ordem { id: "ord-77f2", tipo: PARAR_PARA_PAUSA,
                                          instrucao: "Pare no posto do km 112 para a pausa",
                                          tentativa: 1 } }
App → Central   MensagemMotorista { confirmacao { ordem_id: "ord-77f2" } }
...
App → Central   MensagemMotorista { inicio_pausa { instante_ms: ... } }
```

As mensagens dos dois lados andam **independentes** no mesmo canal: a central não precisa esperar a confirmação para mandar outra mensagem, e o app pode mandar uma pausa sem a central ter perguntado nada.

### 16.7 A conta dos dados desta viagem

Supondo cerca de 9 horas com a ignição ligada na viagem:

| | Posições | Dados com gRPC | Dados com REST e JSON (estimativa) |
|---|---|---|---|
| Uma viagem de 9 h | 3.240 | 3.240 × 37 bytes ≈ **120 KB** | 3.240 × 522 bytes ≈ **1,7 MB** |

---

## 17. Tratamento de erros

| Situação | Onde | Código | O que o cliente faz |
|---|---|---|---|
| Latitude 95° | Ingestão | `INVALID_ARGUMENT` com `FieldViolation(latitude_e6)` | Rastreador descarta a posição e registra erro de GPS |
| Rastreador envia posição de outro `veiculo_id` | Ingestão | `PERMISSION_DENIED` | Fecha o *stream*. Operação é alertada |
| Rastreador acima de 10 mensagens por segundo | Envoy (limite local) | `RESOURCE_EXHAUSTED` | Espera e reduz o ritmo |
| Veículo inexistente | Ingestão | `NOT_FOUND` | Painel mostra mensagem |
| Cerca com polígono que se cruza | Monitoramento | `INVALID_ARGUMENT` | Painel destaca a geometria |
| Remover a cerca de rota de uma viagem em andamento | Monitoramento | `FAILED_PRECONDITION` | Encerrar a viagem antes |
| Prazo vencido | Qualquer | `DEADLINE_EXCEEDED` | Painel tenta de novo se a chamada for segura |
| Serviço fora do ar | Qualquer | `UNAVAILABLE` | Nova tentativa com espera crescente (seção 10.3) |
| *Stream* do Monitoramento cai | Monitoramento | `UNAVAILABLE` | Reabre com `desde_ms` |
| Canal do motorista cai | Central | `UNAVAILABLE` | App reconecta. Ordens pendentes são reenviadas (RN12) |

---

## 18. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01, e com o OWASP API Security Top 10.

| Risco | Como aparece no Rota Viva | Tratamento |
|---|---|---|
| **Rastreador falso** (*Broken Authentication*) | Alguém envia posições inventadas | Cada rastreador tem um **certificado de cliente** emitido pela autoridade da transportadora. O Envoy exige o certificado (TLS mútuo). A Ingestão lê o nome do certificado e só aceita posições do veículo correspondente (`VEICULO.certificado_cn`) |
| **BOLA** (acesso a objeto de outro) | Rastreador de um veículo enviando posições de outro | `PERMISSION_DENIED` quando o `veiculo_id` da mensagem não bate com o certificado |
| **Comunicação interna sem identidade** | Um serviço comprometido falando com outro | TLS mútuo também entre serviços. Cada serviço só aceita certificados dos serviços que o chamam |
| **Exposição de métodos internos** | `AcompanharFrota` chamado de fora | O Envoy só expõe, para fora, `EnviarPosicoes`, `AcompanharVeiculo`, `ConsultarVeiculo`, `Cercas`, `Alertas` e `Canal`. `AcompanharFrota` é só interno |
| **Reflexão de serviço** | O reflexo gRPC revela todos os métodos | Ativo só no perfil de desenvolvimento |
| **Consumo excessivo** | Rastreador com defeito em laço | Limite por conexão no Envoy e tamanho máximo de mensagem de 4 KB |
| **Dados pessoais (LGPD)** | A localização do caminhão revela onde o motorista está | Posições ligadas ao veículo, não ao motorista. Acesso ao histórico só para operadores e gestores. Retenção de 13 meses. Fora da jornada, o rastreamento continua por segurança da carga, e essa regra é informada ao motorista por escrito |

---

## 19. Estratégia de testes

### 19.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | `AvaliadorDesvio`, `CalculadoraJornada`, `FilaOrdensPendentes` | JUnit puro |
| Serviço gRPC em memória | Cada serviço, sem rede | `InProcessServerBuilder` do grpc-java: servidor e cliente no mesmo processo, com os quatro tipos de chamada |
| Contrato | `.proto` | `buf lint` e `buf breaking` no build |
| Geoespacial | Cercas e distâncias | Testcontainers com a imagem do PostGIS |
| Integração | Ingestão + Monitoramento + Central | Compose, com o simulador |
| Resiliência | Quedas de *stream* | Matar e subir serviços durante o envio do simulador |
| Inspeção manual | Chamadas | `grpcurl` contra o Envoy no perfil de desenvolvimento |

### 19.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Codificar a posição da seção 11.1 | 32 bytes |
| T02 | Mesma posição enviada duas vezes | `aceitas: 1, duplicadas: 1` |
| T03 | Lote de 72 posições, uma já recebida | `recebidas: 72, aceitas: 71, duplicadas: 1` |
| T04 | Latitude 95 | `INVALID_ARGUMENT` com o campo |
| T05 | Certificado do veículo 1042 enviando `veiculo_id` 1043 | `PERMISSION_DENIED` |
| T06 | 2 posições seguidas fora do corredor e depois dentro | sem alerta |
| T07 | 3 posições seguidas fora do corredor | um alerta `DESVIO_DE_ROTA` |
| T08 | Posição a exatamente 1.000 m da rota | dentro do corredor |
| T09 | Parada de 10 min | não zera a direção contínua |
| T10 | Parada de 30 min | zera |
| T11 | 5h15 de direção contínua | `AVISO_JORNADA` |
| T12 | 5h30 de direção contínua | `LIMITE_JORNADA` |
| T13 | Posição com 25 h de atraso | gravada sem alerta |
| T14 | Ordem sem confirmação por 5 min | reenviada com `tentativa: 2` |
| T15 | 3 tentativas sem confirmação | `ESCALADA` e alerta ao operador |
| T16 | Ordem enviada com o app desconectado | entregue ao reconectar, em ordem |
| T17 | `AcompanharFrota` cai e é reaberto com `desde_ms` | nenhuma posição perdida |
| T18 | `CriarCerca` com prazo de 2 s e Monitoramento lento | `DEADLINE_EXCEEDED` e trabalho cancelado no servidor |
| T19 | Campo novo `temperatura_bau = 9` no `.proto` | `buf breaking` aprova |
| T20 | Mudar o número do campo `velocidade_kmh` | `buf breaking` falha |
| T21 | Cliente gRPC-Web chama `AcompanharFrota` pelo Envoy | recusado (método interno) |
| T22 | Conexão sem certificado de cliente | recusada no TLS |

---

## 20. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

### 20.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `certificados` | `alpine:3.20` | — | Gera a autoridade de teste e os certificados, e termina |
| `postgres` | `postgis/postgis:16-3.4-alpine` | não | Banco com PostGIS |
| `ingestao` | build local | não | gRPC 9090, saúde HTTP 8081 |
| `monitoramento` | build local | não | gRPC 9090, saúde HTTP 8081 |
| `central` | build local | não | gRPC 9090, saúde HTTP 8081 |
| `envoy` | `envoyproxy/envoy:v1.32.1` | **8443** (gRPC e gRPC-Web com TLS) | Borda |
| `simulador` (perfil `simulador`) | build local | não | Caminhões virtuais |

### 20.2 `docker-compose.yml`

```yaml
name: rota-viva

x-servico: &servico
  restart: unless-stopped
  networks: [interna]
  volumes:
    - certs:/certs:ro
  depends_on:
    certificados: { condition: service_completed_successfully }
    postgres: { condition: service_healthy }
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8081/actuator/health"]
    interval: 10s
    timeout: 3s
    retries: 12
    start_period: 40s

x-ambiente: &ambiente
  SPRING_PROFILES_ACTIVE: docker
  DB_URL: jdbc:postgresql://postgres:5432/rotaviva
  DB_USER: ${DB_USER}
  DB_PASSWORD: ${DB_PASSWORD}
  GRPC_PORTA: "9090"
  TLS_CERT: /certs/servico.crt
  TLS_CHAVE: /certs/servico.key
  TLS_CA: /certs/ca.crt

services:
  certificados:
    image: alpine:3.20
    command: ["/bin/sh", "/scripts/gerar.sh"]
    volumes:
      - ./docker/certs/gerar.sh:/scripts/gerar.sh:ro
      - certs:/certs
    restart: "no"

  postgres:
    image: postgis/postgis:16-3.4-alpine
    environment:
      POSTGRES_DB: rotaviva
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d rotaviva"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  ingestao:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-ingestao } }
    environment:
      <<: *ambiente

  monitoramento:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-monitoramento } }
    environment:
      <<: *ambiente
      INGESTAO_ALVO: dns:///ingestao:9090
    depends_on:
      certificados: { condition: service_completed_successfully }
      postgres: { condition: service_healthy }
      ingestao: { condition: service_healthy }

  central:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-central } }
    environment:
      <<: *ambiente
      MONITORAMENTO_ALVO: dns:///monitoramento:9090
    depends_on:
      certificados: { condition: service_completed_successfully }
      postgres: { condition: service_healthy }
      monitoramento: { condition: service_healthy }

  envoy:
    image: envoyproxy/envoy:v1.32.1
    command: ["envoy", "-c", "/etc/envoy/envoy.yaml"]
    volumes:
      - ./docker/envoy/envoy.yaml:/etc/envoy/envoy.yaml:ro
      - certs:/certs:ro
    depends_on:
      ingestao: { condition: service_healthy }
      monitoramento: { condition: service_healthy }
      central: { condition: service_healthy }
    ports:
      - "8443:8443"
    networks: [interna]

  simulador:
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: simulador } }
    profiles: [simulador]
    environment:
      ALVO: envoy:8443
      CAMINHOES: "20"
      INTERVALO_S: "10"
      CERT_DIR: /certs/rastreadores
    volumes:
      - certs:/certs:ro
    depends_on:
      envoy: { condition: service_started }
    networks: [interna]

volumes:
  pg-dados:
  certs:

networks:
  interna:
```

### 20.3 `docker/Dockerfile` (os três serviços e o simulador)

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
# o plugin protobuf do Maven gera o código dos .proto durante o build
RUN mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S rotaviva && adduser -S rotaviva -G rotaviva
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER rotaviva
EXPOSE 9090 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

A porta **9090** é o gRPC. A **8081** é só o Actuator, usado pela verificação de saúde do Compose, para não depender de uma ferramenta de saúde gRPC dentro da imagem.

### 20.4 `docker/certs/gerar.sh` (certificados **de teste**)

```sh
#!/bin/sh
set -eu
apk add --no-cache openssl >/dev/null
cd /certs
[ -f ca.crt ] && exit 0                      # já gerados

openssl req -x509 -newkey rsa:2048 -nodes -days 365 -subj "/CN=Rota Viva CA de teste" \
  -keyout ca.key -out ca.crt

emitir() {                                   # $1 = nome do arquivo, $2 = CN, $3 = SAN
  openssl req -newkey rsa:2048 -nodes -subj "/CN=$2" -keyout "$1.key" -out "$1.csr"
  printf "subjectAltName=%s\n" "$3" > "$1.ext"
  openssl x509 -req -in "$1.csr" -CA ca.crt -CAkey ca.key -CAcreateserial -days 365 \
    -extfile "$1.ext" -out "$1.crt"
}

emitir servico "rotaviva-servicos" "DNS:ingestao,DNS:monitoramento,DNS:central,DNS:envoy,DNS:localhost"
mkdir -p rastreadores
for v in $(seq 1001 1020) 1042; do
  emitir "rastreadores/$v" "veiculo-$v" "DNS:veiculo-$v"
done
chmod 644 *.crt rastreadores/*.crt && chmod 640 *.key rastreadores/*.key
```

No MVP, os três serviços compartilham um certificado de serviço para simplificar. Em produção, cada serviço teria o seu, e cada rastreador receberia o certificado na instalação.

### 20.5 `docker/envoy/envoy.yaml` (trecho)

```yaml
static_resources:
  listeners:
    - name: borda
      address: { socket_address: { address: 0.0.0.0, port_value: 8443 } }
      filter_chains:
        - transport_socket:
            name: envoy.transport_sockets.tls
            typed_config:
              "@type": type.googleapis.com/envoy.extensions.transport_sockets.tls.v3.DownstreamTlsContext
              require_client_certificate: true
              common_tls_context:
                tls_certificates:
                  - certificate_chain: { filename: /certs/servico.crt }
                    private_key: { filename: /certs/servico.key }
                validation_context:
                  trusted_ca: { filename: /certs/ca.crt }
                alpn_protocols: ["h2", "http/1.1"]
          filters:
            - name: envoy.filters.network.http_connection_manager
              typed_config:
                "@type": type.googleapis.com/envoy.extensions.filters.network.http_connection_manager.v3.HttpConnectionManager
                stat_prefix: borda
                codec_type: AUTO
                forward_client_cert_details: SANITIZE_SET
                set_current_client_cert_details: { subject: true }
                route_config:
                  virtual_hosts:
                    - name: rotaviva
                      domains: ["*"]
                      routes:
                        - match: { prefix: "/rotaviva.telemetria.v1.Telemetria/AcompanharFrota" }
                          direct_response: { status: 403 }
                        - match: { prefix: "/rotaviva.telemetria.v1.Telemetria/" }
                          route: { cluster: ingestao, timeout: 0s }
                        - match: { prefix: "/rotaviva.monitoramento.v1." }
                          route: { cluster: monitoramento, timeout: 0s }
                        - match: { prefix: "/rotaviva.central.v1.Central/" }
                          route: { cluster: central, timeout: 0s }
                      cors:
                        allow_origin_string_match: [{ prefix: "https://painel.rotaviva" }]
                        allow_headers: "content-type,x-grpc-web,x-user-agent,grpc-timeout,authorization"
                        expose_headers: "grpc-status,grpc-message"
                http_filters:
                  - name: envoy.filters.http.grpc_web
                    typed_config:
                      "@type": type.googleapis.com/envoy.extensions.filters.http.grpc_web.v3.GrpcWeb
                  - name: envoy.filters.http.cors
                    typed_config:
                      "@type": type.googleapis.com/envoy.extensions.filters.http.cors.v3.Cors
                  - name: envoy.filters.http.router
                    typed_config:
                      "@type": type.googleapis.com/envoy.extensions.filters.http.router.v3.Router

  clusters:
    - name: ingestao
      type: STRICT_DNS
      lb_policy: ROUND_ROBIN
      typed_extension_protocol_options:
        envoy.extensions.upstreams.http.v3.HttpProtocolOptions:
          "@type": type.googleapis.com/envoy.extensions.upstreams.http.v3.HttpProtocolOptions
          explicit_http_config: { http2_protocol_options: {} }
      load_assignment:
        cluster_name: ingestao
        endpoints: [{ lb_endpoints: [{ endpoint: { address: { socket_address: { address: ingestao, port_value: 9090 } } } }] }]
      transport_socket:
        name: envoy.transport_sockets.tls
        typed_config:
          "@type": type.googleapis.com/envoy.extensions.transport_sockets.tls.v3.UpstreamTlsContext
          common_tls_context:
            tls_certificates:
              - certificate_chain: { filename: /certs/servico.crt }
                private_key: { filename: /certs/servico.key }
            validation_context: { trusted_ca: { filename: /certs/ca.crt } }
    # monitoramento e central seguem o mesmo modelo
```

**O que este arquivo faz:**

- Exige **certificado de cliente** de quem entra (`require_client_certificate: true`), validado pela autoridade de teste.
- Repassa aos serviços o **nome do certificado** no cabeçalho `x-forwarded-client-cert` (`forward_client_cert_details`), que a Ingestão usa para conferir o veículo (seção 18).
- **Bloqueia** `AcompanharFrota` para quem vem de fora, com 403.
- Traduz **gRPC-Web** com o filtro `grpc_web` e permite CORS só para o domínio do painel.
- Fala **HTTP/2 com TLS** com os serviços e balanceia por chamada (`ROUND_ROBIN`).
- `timeout: 0s` nas rotas desliga o tempo limite do Envoy para os *streams* longos. Os prazos das chamadas unárias vêm do próprio cliente gRPC.

O painel no navegador também precisa de um certificado de cliente nesse arranjo de teste. Em produção, a borda para navegadores usaria TLS comum com *token* do operador, e o TLS mútuo ficaria para rastreadores e serviços.

### 20.6 `docker/db/init/01_postgis.sql`

```sql
CREATE EXTENSION IF NOT EXISTS postgis;
```

### 20.7 `.env.exemplo`

```dotenv
DB_USER=rotaviva
DB_PASSWORD=troque-esta-senha
```

### 20.8 Roteiro de teste depois de subir

```bash
# 1. subir com o simulador (20 caminhões + o 1042 do exemplo)
docker compose --profile simulador up -d --build

# 2. listar os serviços expostos (reflexão ligada só no perfil de desenvolvimento)
grpcurl -cacert certs/ca.crt -cert certs/rastreadores/1042.crt -key certs/rastreadores/1042.key \
  localhost:8443 list

# 3. consulta unária
grpcurl ... -d '{"veiculo_id": 1042}' localhost:8443 rotaviva.telemetria.v1.Telemetria/ConsultarVeiculo

# 4. streaming do servidor: acompanhar o 1042 (Ctrl+C para encerrar)
grpcurl ... -d '{"veiculo_id": 1042}' localhost:8443 rotaviva.telemetria.v1.Telemetria/AcompanharVeiculo

# 5. simular a serra: cortar a rede do simulador por 12 min e ver o ResumoEnvio no log
docker compose exec simulador /app/sem-sinal.sh 1042 720
docker compose logs simulador | grep ResumoEnvio          # recebidas: 72 ... duplicadas: ...

# 6. método interno bloqueado na borda
grpcurl ... -d '{}' localhost:8443 rotaviva.telemetria.v1.Telemetria/AcompanharFrota   # PermissionDenied

# 7. alerta de desvio: o simulador tem um modo que desvia o 1042 da rota
docker compose exec simulador /app/desviar.sh 1042
grpcurl ... -d '{}' localhost:8443 rotaviva.monitoramento.v1.Alertas/AcompanharAlertas

# 8. reiniciar o Monitoramento no meio e ver que ele retoma o fluxo sem perder posições
docker compose restart monitoramento
```

Os `...` nos comandos são as opções de certificado do passo 2.

---

## 21. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Contratos `.proto`, Buf e geração de código | `buf lint` e `buf breaking` no build |
| 2 | Ingestão: `EnviarPosicoes` e deduplicação | T01–T04 verdes |
| 3 | Ingestão: `AcompanharVeiculo`, `AcompanharFrota` com retomada | T17 verde |
| 4 | Monitoramento: corredor e áreas com PostGIS | T06–T08 verdes |
| 5 | Monitoramento: jornada | T09–T13 verdes |
| 6 | Central: canal bidirecional, ordens, reenvio | T14–T16 verdes |
| 7 | Certificados, TLS mútuo e identidade do veículo | T05 e T22 verdes |
| 8 | Envoy, gRPC-Web e bloqueio de métodos internos | T21 verde |
| 9 | Prazos e cancelamento | T18 verde |
| 10 | Simulador e roteiro completo | Exemplo da seção 16 reproduzido |

---

## 22. Ponte para os próximos protocolos

| | REST (Hospeda) | **gRPC (Rota Viva)** | GraphQL (próximo) | WebSocket (último) |
|---|---|---|---|---|
| Melhor para | Parceiros externos | **Serviços internos, dispositivos, fluxos** | Telas que juntam muitos dados | Tempo real no navegador |
| Contrato | OpenAPI | **`.proto`, obrigatório** | Esquema GraphQL | Nenhum padrão |
| Formato | JSON | **Binário** | JSON | Livre |
| Quem escolhe os campos | O servidor | **O servidor** | O cliente | — |

O **GraphQL** (backend 15) resolve o problema oposto ao do gRPC: em vez de mensagens enxutas e fixas, deixa o **cliente** escolher exatamente os campos de que a tela precisa, juntando várias fontes numa única chamada.

---

## 23. Glossário

| Termo | Significado |
|---|---|
| RPC | Chamada de procedimento remoto: o cliente invoca uma operação de outro processo como se fosse local |
| gRPC | Framework de RPC sobre HTTP/2 com Protocol Buffers |
| Protocol Buffers (Protobuf) | Linguagem de definição de mensagens e formato binário compacto |
| `.proto` | Arquivo com a definição de mensagens e serviços |
| *Stub* | Código gerado que o cliente usa para chamar o serviço |
| Canal | Conexão de longa duração de um cliente gRPC com um servidor |
| *Streaming* do cliente | O cliente envia várias mensagens e recebe uma resposta |
| *Streaming* do servidor | O cliente envia uma requisição e recebe várias mensagens |
| Bidirecional | Os dois lados enviam mensagens quando quiserem, na mesma chamada |
| Prazo (*deadline*) | Instante limite para a chamada terminar, propagado entre serviços |
| *Varint* | Codificação de inteiros que usa menos bytes para números pequenos |
| *Zigzag* | Codificação que transforma negativos pequenos em positivos pequenos, para o *varint* |
| `reserved` | Marca números e nomes de campos removidos para que não sejam reaproveitados |
| gRPC-Web | Variante do gRPC que funciona no navegador, traduzida por um *proxy* |
| TLS mútuo (mTLS) | Os dois lados da conexão apresentam certificado |
| Cerca virtual | Área ou corredor geográfico usado para gerar alertas |
| PostGIS | Extensão do PostgreSQL para dados geográficos |

---

## 24. Referências

**Bibliografia do Módulo 02 (Unidade 3)**

- GOUGH, J.; BRYANT, D.; AUBURN, M. *Mastering API Architecture*, capítulos 1 a 3 (estilos de API, RPC e gRPC, comunicação entre serviços).
- JIN, B.; SAHNI, S.; SHEVAT, A. *Designing Web APIs* (comparação de paradigmas de API).
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- BIRRELL, A.; NELSON, B. *Implementing Remote Procedure Calls*. ACM Transactions on Computer Systems, 1984.

**Documentação**

- gRPC: https://grpc.io/docs/
- gRPC, códigos de status: https://grpc.io/docs/guides/status-codes/
- gRPC, prazos: https://grpc.io/docs/guides/deadlines/
- gRPC, novas tentativas: https://grpc.io/docs/guides/retry/
- Protocol Buffers, codificação: https://protobuf.dev/programming-guides/encoding/
- Protocol Buffers, guia de estilo e atualização de mensagens: https://protobuf.dev/programming-guides/proto3/
- Buf (lint e detecção de mudanças incompatíveis): https://buf.build/docs/
- Envoy, filtro gRPC-Web: https://www.envoyproxy.io/docs/envoy/latest/configuration/http/http_filters/grpc_web_filter
- PostGIS: https://postgis.net/documentation/
- Código de Trânsito Brasileiro, art. 67-C: https://www.planalto.gov.br/ccivil_03/leis/l9503compilado.htm
- OWASP API Security Top 10: https://owasp.org/API-Security/

---

## 25. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem PostgreSQL com PostGIS e o Buf com Testcontainers). O Maven vem pelo *wrapper*.

```bash
./mvnw verify          # 128 testes: contratos e Buf, plataforma com TLS mútuo, os três serviços, simulador, painel de teste e arquitetura
cp .env.exemplo .env   # para uso real, troque a senha, a chave (openssl rand -base64 32) e os tokens
docker compose --profile simulador up -d --build
./scripts/roteiro.sh   # o roteiro da seção 20.8, com grpcurl e curl em contêineres na rede do Compose
```

Sem o perfil `simulador`, `docker compose up --build` sobe só a plataforma. Só o Envoy publica porta no host (**8443**, gRPC e gRPC-Web com TLS mútuo). Os certificados de teste ficam no volume `certs`. Para chamar de fora do Docker, copie-os com `docker compose cp certificados:/certs ./certs`; a pasta é ignorada pelo Git. Depois use, por exemplo:

```bash
grpcurl -cacert certs/ca.crt -cert certs/painel-central.crt -key certs/painel-central.key \
  -import-path proto -proto rotaviva/monitoramento/v1/alertas.proto \
  -H "authorization: Bearer token-paula" -d '{"incluir_abertos": true}' \
  localhost:8443 rotaviva.monitoramento.v1.Alertas/AcompanharAlertas
```

| Certificado (`/certs/...`) | Nome (CN) | Quem usa |
|---|---|---|
| `servico` | `rotaviva-servicos` | Os três serviços e o Envoy (servidor e cliente interno) |
| `rastreadores/<veiculo>` | `veiculo-<veiculo>` | Rastreadores 1001 a 1020 e 1042 |
| `painel-central` | `painel-central` | Painel da central e o grpcurl do roteiro |
| `app-motorista` | `app-motorista` | App do motorista (o do 1042 roda no simulador) |

| Token (`TOKENS`) | Papel | Pode |
|---|---|---|
| `token-paula` | `OPERADOR` | Acompanhar e reconhecer alertas, enviar ordens e textos, ver conversas, consultar veículos e trajetos |
| `token-gestor` | `GESTOR` | Criar e remover cercas, acompanhar alertas |
| `token-sergio` | `MOTORISTA:42` | Abrir o `Canal` como o motorista 42 |

| Variável | Para quê |
|---|---|
| `DB_USER`, `DB_PASSWORD` | Usuário do PostgreSQL |
| `CHAVE_CIFRA_DADOS` | Chave AES-256 (base64) dos nomes dos motoristas |
| `TOKENS` | Tokens estáticos de teste, no formato `token=PAPEL:sujeito` |
| `TOKEN_APP` | Token do app do motorista que o simulador abre no 1042 |

O simulador anda em tempo real, a 80 km/h, com uma posição a cada 10 s. O 1042 sai do centro de distribuição de Contagem pela rota do exemplo, e os outros 20 caminhões ficam espalhados pela mesma estrada, metade indo e metade voltando. Dois scripts controlam o simulador:

| Comando | Efeito |
|---|---|
| `docker compose exec simulador /app/sem-sinal.sh 1042 720` | 12 minutos sem rede: as posições ficam no *buffer* e depois vão todas numa chamada só, com o `ResumoEnvio` no log |
| `docker compose exec simulador /app/desviar.sh 1042 300` | 5 minutos a 2,4 km da rota: `DESVIO_DE_ROTA` na terceira posição fora e `RESOLVIDO` na volta |

O app do Sérgio confirma cada ordem 3 segundos depois de recebê-la e escreve no log os avisos de jornada. Para ver uma ordem escalada (T15), pare o simulador antes de enviá-la.

### Painel de teste no navegador (Swagger)

O gRPC não abre no navegador, e a borda exige certificado de cliente. Para testar pelo navegador, o módulo `painel-swagger` expõe uma API REST com Swagger UI. Cada rota repassa a chamada ao gRPC pelo Envoy, com o certificado `painel-central` e o token informado. A resposta volta em JSON, com os nomes de campo do `.proto`. O módulo não faz parte da especificação e só sobe com o perfil `swagger`, publicado apenas em `127.0.0.1`:

```bash
docker compose --profile simulador --profile swagger up -d --build
```

Abra <http://localhost:8080/swagger-ui.html>, clique em **Authorize** e informe um token (`token-paula`, `token-gestor` ou `token-sergio`, sem o prefixo `Bearer`). As rotas `.../acompanhamento` escutam o fluxo do servidor pelo tempo pedido (até 60 s) e devolvem o que chegou. Os erros do gRPC viram HTTP com o mesmo mapeamento do grpc-gateway: `UNAUTHENTICATED` é 401, `PERMISSION_DENIED` é 403, `NOT_FOUND` é 404 e `INVALID_ARGUMENT` é 400, com as violações de campo no corpo. `AcompanharFrota` e `RegistrarAlerta` estão lá de propósito: a borda responde 403 (T21).

Para rodar um serviço fora do Docker, suba só o `postgres` com a porta publicada e use `./mvnw -pl servico-ingestao spring-boot:run` com `DB_URL`, `DB_USER`, `DB_PASSWORD`, `CHAVE_CIFRA_DADOS` e `TOKENS`. Sem `TLS_ATIVO=true`, o servidor gRPC sobe sem TLS e trata o chamador como serviço interno. Com `GRPC_REFLEXAO=true`, a reflexão fica ligada para o grpcurl.

## 26. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Módulos | `rotaviva-contratos` (os `.proto`, o código gerado e os testes do Buf), `rotaviva-plataforma` (servidor e canais gRPC, TLS mútuo, identidade, erros, fluxos, rastreamento), os três serviços e o `simulador` | A plataforma é uma biblioteca com autoconfiguração do Spring, e não um serviço. Cada serviço continua com o próprio banco lógico e o próprio processo |
| Servidor gRPC | grpc-java direto, ligado ao ciclo de vida do Spring (`SmartLifecycle`), sem *starter* de terceiros | A ordem dos interceptadores, o TLS, o *keepalive*, a idade máxima da conexão e o servidor em processo dos testes ficam explícitos |
| Banco | Um PostgreSQL com PostGIS e um esquema por serviço (`ingestao`, `monitoramento`, `central`), escolhido por `search_path` e pelo Flyway de cada serviço. Não há chave estrangeira entre esquemas | O PostGIS fica no esquema `public`. Os dados de outro serviço chegam só por RPC, como pede a seção 14 |
| `recebida_ms` (campo 10 de `Posicao`) | A Ingestão preenche o instante de recepção, e o `AcompanharFrota` retoma por ele (`desde_ms`) | As posições guardadas na serra chegam com instante antigo. Um cursor pelo instante da posição deixaria passar justamente essas. O campo é novo e o `buf breaking` aprova |
| T19 | O teste usa `temperatura_bau = 11` | O número 9 está reservado desde a remoção de `bateria_pct` (seção 11), e reutilizá-lo é exatamente o que o `reserved` impede. O 10 virou `recebida_ms`. O T19 confere que o campo novo passa e que o número 9 é recusado |
| Escalada de ordens | Método `Alertas.RegistrarAlerta`, só interno: a Central registra `ORDEM_SEM_CONFIRMACAO` no Monitoramento, sem nova tentativa automática | O Monitoramento é o dono dos alertas e do fluxo do painel. O Envoy bloqueia o método com 403, e o serviço recusa quem vem da borda |
| Identidade | O nome do certificado do par identifica o chamador. Atrás do Envoy, vale o `x-forwarded-client-cert` (`SANITIZE_SET`), aceito só quando o par é o certificado de serviço. Sem esse cabeçalho, o chamador é um serviço interno | O certificado do rastreador confere o `veiculo_id` (T05). Um cliente não consegue forjar o cabeçalho, porque o Envoy o sobrescreve |
| Pessoas | Tokens estáticos `Bearer` (`TOKENS`), com papel e sujeito | É o arranjo de teste. Em produção seria um token OpenID Connect validado pela assinatura |
| Limite por rastreador | Na Ingestão, um balde de fichas por veículo: 10 mensagens por segundo, com rajada de até 2.000 | O rastreador que volta da serra despeja o *buffer* de uma vez (até 2.000 posições). O Envoy limita **chamadas** por segundo (200 de rajada, 100/s), com `RESOURCE_EXHAUSTED`, porque uma chamada `EnviarPosicoes` leva muitas mensagens |
| Distância ao corredor | `ST_Distance` em `geography`, arredondada para metros inteiros antes de comparar com a meia largura | "Exatamente 1.000 m" (T08) sai do PostGIS como 999,99… ou 1.000,00…. O arredondamento torna a regra estável |
| Horários | Os horários do exemplo são de Brasília (UTC−3), e a jornada usa o fuso `America/Sao_Paulo` | É a hora em que a central e o motorista vivem. Os instantes no fio são sempre UTC, em milissegundos |
| Avaliação no Monitoramento | Cada posição do `AcompanharFrota` é avaliada numa transação que também grava o cursor. Instantes já avaliados de um veículo são ignorados | Depois de uma queda, o fluxo reabre pelo cursor sem perder nem repetir alertas (T17). Posições com mais de 24 h de atraso são gravadas sem alerta (RN04, T13) |
| Assinante lento | Fila limitada por assinante, enviada conforme o controle de fluxo do HTTP/2 (`isReady`). Acima do limite, o fluxo termina com `RESOURCE_EXHAUSTED` | O servidor não acumula memória sem limite por causa de um cliente lento, e quem assina por dentro retoma pelo cursor |
| Prazos | O Monitoramento repassa à Ingestão o prazo da chamada que recebeu (contexto do gRPC). Quando o prazo vence, a consulta interna é cancelada e nada é gravado (T18) | É a propagação de prazos da seção 10.1. Chamadas sem prazo recebem 2 s |
| Repetição automática | *Service config* com nova tentativa só para métodos idempotentes (`ConsultarVeiculo`) e balanceamento `round_robin` com alvo `dns:///` | Registrar um alerta ou enviar posições duas vezes não é seguro. O RN02 protege as posições, mas não os alertas |
| Partições | `posicao` particionada por mês, com partição `DEFAULT`. As partições são criadas na partida e todo dia. As que passam de 13 meses são desanexadas e renomeadas para `arquivo_posicao_AAAA_MM` | O arquivamento move os dados para fora da tabela quente, mas não os apaga |
| Cadastro | Veículos, placas, motoristas e certificados ficam na Ingestão, com o nome do motorista cifrado em AES-256-GCM. Os dados de exemplo são gravados por uma migração Java, porque ela precisa da chave | O Monitoramento consulta o motorista de um veículo por `ConsultarVeiculo`, com *cache* de 5 minutos |
| Jornada | Calculada só pelas posições: com velocidade, conta direção; parado por 30 minutos, o contador zera. O aviso sai 15 minutos antes e o limite em 5h30. A pausa informada no app fica registrada na Central | É o RN10: a pausa conta pelo veículo parado, e não só pelo botão |
| Desvio | Alerta na terceira posição seguida fora do corredor, resolvido na primeira posição dentro | O RN06 não diz quando o alerta fecha. A volta ao corredor é o fim natural do desvio |
| Ordens | A verificação de reenvio roda a cada 10 s. Se o app estiver desconectado na hora do reenvio, a ordem volta a `PENDENTE` e é entregue na reconexão. A tentativa só conta quando a ordem sai de fato | Assim, a "tentativa 2" do T14 é um envio real, e o RN12 vale também para os reenvios |
| Texto livre | Não é guardado. Para um motorista sem canal aberto, `EnviarTexto` responde `FAILED_PRECONDITION` | O RN12 fala de ordens. Uma conversa atrasada horas confundiria mais do que ajudaria |
| Canal | O motorista vem do token, e a primeira mensagem identifica o veículo. Um segundo canal do mesmo motorista substitui o primeiro | O app reconecta depois de perder o sinal, e a central precisa de um destino só para cada motorista |
| Certificados no Docker | `gerar.sh` também emite `painel-central` e `app-motorista` e passa as chaves para o uid 10001, com `chmod 600`. O Envoy roda como esse uid (`ENVOY_UID`) | As imagens rodam sem root. Com as chaves `640` de root, como no trecho da seção 20.4, os serviços não conseguiriam lê-las |
| Envoy | ALPN `h2` com os serviços, `stream_idle_timeout: 0s` para os fluxos longos e CORS por `typed_per_filter_config` | O servidor gRPC só aceita HTTP/2 negociado por ALPN. O padrão de 5 minutos derrubaria um `AcompanharAlertas` quieto. O campo `cors` do *virtual host* está obsoleto |
| Reflexão | Desligada no perfil `docker` (`GRPC_REFLEXAO`), e o roteiro usa os `.proto` com o grpcurl | É o que a seção 18 pede. O `list` do roteiro funciona do mesmo jeito |
| Papéis nas cercas | `CriarCerca` e `RemoverCerca` só para `GESTOR`; `ListarCercas` para `GESTOR` e `OPERADOR` | Cerca é configuração da frota, como em plataformas de telemetria de mercado, que separam o administrador da frota do despachante por permissões. O operador precisa ver as cercas para entender um alerta, mas não alterá-las: uma área de risco removida no meio do plantão apagaria a proteção da carga sem que o gestor soubesse. É o que dizem o papel do gestor na seção 2 e a tabela de tokens |
| Nome de cerca | Único só entre as cercas ativas (índice único parcial `WHERE ativa`, migração V3) | A cerca removida fica na tabela, desativada, para o histórico. Com o `UNIQUE` na coluna, o nome dela ficava bloqueado para sempre e o gestor não conseguia recriar uma área com o mesmo nome |
| Painel de teste (Swagger) | Módulo `painel-swagger`: REST com springdoc-openapi que chama o gRPC pela borda, como um cliente de fora, no perfil `swagger` do Compose | Swagger descreve HTTP/JSON e não gRPC. Passando pelo Envoy, o teste pelo navegador exercita o TLS mútuo, os tokens e os bloqueios da borda como o painel real exercitaria. Sem o perfil, só o Envoy publica porta |
| Clientes do painel | `buf.gen.yaml` gera os clientes gRPC-Web e nanopb em `gerado/`, que fica fora do Git | O painel e o firmware não fazem parte deste repositório. O build Java gera o próprio código pelo plugin do Maven |
