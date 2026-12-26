# Martelo: leilão de gado ao vivo pela internet (WebSocket)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 3 – WebSocket**
> Quarto e último backend da Unidade 3. O domínio segue os leilões de gado online que já existem no mercado brasileiro, transmitidos por canais do agro: um leiloeiro conduz o pregão e compradores de todo o país dão lances pelo celular ou pelo computador. O nome "Martelo", a leiloeira, os compradores e os valores deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21, Spring Boot, Spring WebSocket, PostgreSQL, Redis, HAProxy, Keycloak e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#21-plano-de-implementação) estão concluídas, com 86 testes verdes e os casos T01 a T24 cobertos, contra PostgreSQL e Redis de verdade (Testcontainers) e com até três instâncias da aplicação. O exemplo da seção 16 foi repetido em tempo real na pilha do Compose: 14 eventos, 14 lances, 2 recusas, arremate de R$ 100.500,00 e comissão de R$ 5.025,00. Na carga de 3.000 conexões com 2 lances aceitos por segundo, o p95 da entrega ficou em 166 ms (meta: 500 ms). Com uma instância desligada no meio da disputa, os 1.000 clientes dela voltaram pelas outras duas (p95 de 3,0 s) e todos os 3.000 terminaram com todos os eventos. Para rodar, veja [Como rodar](#25-como-rodar). As diferenças em relação ao texto da especificação e as escolhas feitas onde ela era omissa estão em [Decisões de implementação](#26-decisões-de-implementação).

---

## English

**Martelo** runs live cattle auctions over the internet. Buyers across the country place bids from a phone or computer, and everyone sees each bid at the same moment. The server keeps a WebSocket connection with each participant and uses its own message protocol.

**Tech stack:** Java 21, Spring Boot, Spring WebSocket, PostgreSQL, Redis Pub/Sub, HAProxy, Keycloak, Testcontainers, Docker Compose.

### Highlights

- **Fair and ordered bids:** PostgreSQL decides simultaneous bids with a lock for each lot, and every event has a sequence number.
- **Automatic recovery:** a buyer who loses the connection can return through any instance and receives only the missed events.
- **Tested with 3,000 connections:** the 95th percentile of delivery time was 166 ms.
- **Survives losing an instance:** with one of the three shut down during bidding, its 1,000 clients reconnected and nobody missed an event.
- **Auction rules:** countdown with extensions, credit limits and duplicate-bid protection.
- **Secure connections:** single-use tickets, origin checks and limits per IP address.
- **86 automated tests.**

### How to run

Requires Docker, and JDK 21 for the tests.

```bash
cp .env.exemplo .env
docker compose --profile carga build
docker compose up -d --wait                 # three instances behind HAProxy
./scripts/roteiro.sh                        # end-to-end walkthrough, including the load test
./mvnw verify                               # application tests
```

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
6. [O protocolo WebSocket](#6-o-protocolo-websocket)
7. [Visão arquitetural da solução](#7-visão-arquitetural-da-solução)
8. [O protocolo de mensagens do Martelo](#8-o-protocolo-de-mensagens-do-martelo)
9. [Ordem, concorrência e justiça dos lances](#9-ordem-concorrência-e-justiça-dos-lances)
10. [Conexões que caem: heartbeat e retomada](#10-conexões-que-caem-heartbeat-e-retomada)
11. [Escala horizontal com conexões abertas](#11-escala-horizontal-com-conexões-abertas)
12. [Atributos de qualidade](#12-atributos-de-qualidade)
13. [ADR-U3-04: WebSocket com protocolo próprio para o pregão](#13-adr-u3-04-websocket-com-protocolo-próprio-para-o-pregão)
14. [Estrutura de pacotes](#14-estrutura-de-pacotes)
15. [Ciclos de vida](#15-ciclos-de-vida)
16. [Exemplo completo: lote 14, 30 novilhas nelore](#16-exemplo-completo-lote-14-30-novilhas-nelore)
17. [Tratamento de erros](#17-tratamento-de-erros)
18. [Segurança](#18-segurança)
19. [Estratégia de testes](#19-estratégia-de-testes)
20. [Como rodar com Docker](#20-como-rodar-com-docker)
21. [Plano de implementação](#21-plano-de-implementação)
22. [Fechamento da Unidade 3](#22-fechamento-da-unidade-3)
23. [Glossário](#23-glossário)
24. [Referências](#24-referências)
25. [Como rodar](#25-como-rodar)
26. [Decisões de implementação](#26-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Nos leilões de gado transmitidos pela internet, o comprador assiste ao pregão de longe e dá lances pelo app. Três coisas não podem falhar:

- **Todos veem o mesmo lance ao mesmo tempo.** Se um comprador vê R$ 3.100 enquanto outro já vê R$ 3.200, a disputa fica injusta e gera contestação.
- **Nenhum lance se perde nem sai de ordem.** Um lance perdido é venda perdida, e um lance fora de ordem pode dar o lote à pessoa errada.
- **A conexão ruim de um comprador não atrapalha os outros.** O comprador da fazenda está no 4G de uma torre distante.

Fazer isso com o navegador perguntando "tem lance novo?" a cada segundo gera milhares de requisições inúteis e ainda chega atrasado.

### 1.2 Proposta

O **Martelo** mantém uma **conexão WebSocket aberta** com cada comprador durante o pregão. Os lances vão do comprador ao servidor pela conexão, e o servidor avisa todos os conectados no mesmo instante. Cada mensagem do lote tem **número de sequência**: quem perde algo percebe e recupera.

### 1.3 O que vem do mercado

| Funcionalidade comum em leilões online de gado | No Martelo (MVP) |
|---|---|
| Lances pela internet com valor atualizado ao vivo | Sim |
| Cronômetro do lote com prorrogação | Sim |
| Habilitação prévia do comprador com limite de crédito | Sim (aprovação manual pelo leiloeiro) |
| Lance por cabeça, com o total do lote calculado | Sim |
| Comissão do leiloeiro sobre o arremate | Sim (5%, configurável) |
| Número de compradores conectados | Sim |
| Transmissão de vídeo do pregão | Não (é outro sistema, só embutido na tela) |
| Lance por telefone com atendente | Não. Fica como evolução: o atendente usa o mesmo canal |
| Contrato, parcelamento e emissão de GTA | Não |

---

## 2. Atores

| Ator | Canal | Responsabilidades |
|---|---|---|
| **Comprador habilitado** | App ou site | Acompanha os lotes e dá lances |
| **Espectador** | App ou site | Acompanha sem dar lances (não habilitado) |
| **Leiloeiro** | Painel web | Abre, pausa e retoma lotes, confirma o arremate |
| **Operador da leiloeira** | Painel web | Cadastra leilões e lotes, aprova habilitações e limites |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Canal WebSocket com protocolo de mensagens próprio, versionado
- Lances com validação, ordem garantida e prorrogação de cronômetro
- Reconexão com recuperação das mensagens perdidas
- Várias instâncias do servidor atrás do HAProxy, com distribuição de eventos pelo Redis
- Proteção contra cliente lento, limite de mensagens, autenticação por tíquete, verificação de origem
- API REST mínima para cadastro (leilões, lotes, habilitações) e emissão de tíquetes
- Simulador de compradores para carga

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Telas do app, do site e do painel | O repositório é só de backend |
| Vídeo do pregão | Usa um serviço de transmissão à parte |
| Análise de crédito automática | O operador aprova a habilitação manualmente |
| Pagamento e documentação do gado | Acontecem depois do pregão, fora da plataforma |

---

## 4. Requisitos funcionais

| ID | Requisito | Por onde |
|---|---|---|
| RF01 | Pedir habilitação num leilão | REST |
| RF02 | Aprovar habilitação com limite de crédito | REST (operador) |
| RF03 | Obter tíquete de conexão | REST |
| RF04 | Conectar e entrar num leilão | WebSocket |
| RF05 | Receber estado atual do lote ao entrar | WebSocket |
| RF06 | Dar lance | WebSocket |
| RF07 | Receber cada lance aceito, ao vivo | WebSocket |
| RF08 | Recuperar mensagens perdidas depois de reconectar | WebSocket |
| RF09 | Ver quantos compradores estão conectados | WebSocket |
| RF10 | Abrir, pausar, retomar e encerrar lote | WebSocket (leiloeiro) |
| RF11 | Encerrar o lote automaticamente quando o cronômetro zera | Servidor |
| RF12 | Consultar o resultado dos lotes | REST |

---

## 5. Regras de negócio

### Lances

- **RN01: valor por cabeça.** O lance é sempre **por cabeça**. O total do lote é o lance vezes a quantidade de animais.
- **RN02: incremento.** Um lance válido é o valor atual mais **um ou mais incrementos** do lote. O primeiro lance pode ser igual ao lance inicial.
- **RN03: salto máximo.** No máximo **10 incrementos** acima do atual, para evitar erro de digitação ("3500" no lugar de "3050").
- **RN04: lance desatualizado.** Se outro lance foi aceito antes, o lance que chegou depois com o mesmo valor é **recusado** e o comprador recebe o novo valor atual. O servidor **nunca** ajusta o valor sozinho.
- **RN05: mesmo comprador.** Quem já tem o maior lance não pode cobrir a si mesmo.
- **RN06: limite de crédito.** Total do lote mais a comissão não pode passar do **limite aprovado** na habilitação, descontados os lotes já arrematados por ele no mesmo leilão.

### Cronômetro

- **RN07: duração.** Cada lote abre com **2 minutos** de cronômetro (configurável por lote).
- **RN08: prorrogação.** Um lance aceito nos **últimos 30 segundos** leva o fim do lote para **30 segundos depois do lance**. Assim ninguém ganha com um lance no último instante, sem dar tempo de resposta.
- **RN09: relógio do servidor.** O fim do lote é sempre o do servidor. O app mostra a contagem corrigida pela diferença entre o relógio do celular e o do servidor.
- **RN10: pausa.** Lote pausado não aceita lances e o cronômetro para. Ao retomar, volta com o tempo que faltava, no mínimo 30 segundos.

### Arremate

- **RN11: vencedor.** Quando o cronômetro zera, vence o maior lance aceito. Sem lances, o lote fica **sem arremate** e pode voltar no fim do leilão.
- **RN12: comissão.** O comprador paga **5% de comissão** à leiloeira sobre o total do lote.
- **RN13: resultado final.** Um lote encerrado não aceita mais nada. Contestação é tratada fora do sistema, com o registro de lances como prova.

---

## 6. O protocolo WebSocket

### 6.1 Como uma conexão começa

O WebSocket (RFC 6455) começa como uma requisição HTTP comum que pede para **trocar de protocolo**:

```http
GET /ws?ticket=tk_5Q2w... HTTP/1.1
Host: martelo.exemplo
Upgrade: websocket
Connection: Upgrade
Origin: https://app.martelo.exemplo
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Version: 13
Sec-WebSocket-Protocol: martelo.v1
```

```http
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
Sec-WebSocket-Protocol: martelo.v1
```

Depois do `101`, a mesma conexão TCP deixa de ser HTTP. Os dois lados passam a trocar **quadros** (*frames*) quando quiserem, sem pedido e resposta.

### 6.2 Os quadros

| Tipo de quadro | Uso no Martelo |
|---|---|
| Texto | Todas as mensagens do protocolo (JSON) |
| Binário | Não usado |
| *Ping* / *Pong* | Verificar se o outro lado ainda está vivo (seção 10) |
| *Close* | Encerrar com um **código** e um motivo (seção 17) |

Cada quadro tem só **2 a 14 bytes** de cabeçalho. Uma requisição HTTP repete centenas de bytes de cabeçalhos a cada pedido.

### 6.3 Comparação com as alternativas para tempo real

| | *Polling* (perguntar a cada 1 s) | *Long polling* | SSE (*Server-Sent Events*) | **WebSocket** |
|---|---|---|---|---|
| Sentido | Cliente pergunta | Cliente pergunta, servidor segura a resposta | Só servidor → cliente | **Os dois sentidos** |
| Atraso | Até 1 s | Baixo | Baixo | **Baixo** |
| Custo com 3.000 pessoas | 3.000 requisições/s, a maioria inútil | Uma requisição pendente por pessoa, refeita a cada evento | Uma conexão por pessoa | **Uma conexão por pessoa** |
| Reconexão automática | — | Manual | **Nativa, com `Last-Event-ID`** | Manual (seção 10) |
| Atravessa *proxies* antigos | Sim | Sim | Sim | Em geral sim, com TLS |
| Quando escolher | Quase nunca | Ambientes muito restritos | Só notificações do servidor | **Interação nos dois sentidos com baixa latência** |

O Martelo precisa dos dois sentidos com latência baixa: o lance sai do comprador e volta para todos. Com SSE, os lances teriam de ir por requisições REST separadas, o que funciona, mas perde a ordem natural de um único canal e repete autenticação a cada lance. A decisão está na ADR (seção 13).

### 6.4 O que o WebSocket **não** dá

O WebSocket entrega um **tubo** de mensagens. Ele não traz:

- formato das mensagens;
- confirmação de que a mensagem foi processada;
- reconexão;
- recuperação do que se perdeu durante a queda;
- autenticação depois do *handshake*;
- distribuição entre várias instâncias do servidor.

Tudo isso é **responsabilidade da arquitetura**, e é o assunto das seções 8 a 11.

---

## 7. Visão arquitetural da solução

### 7.1 Topologia

```mermaid
flowchart LR
    subgraph clientes [Clientes]
        app([App do comprador])
        site([Site])
        pl([Painel do leiloeiro])
    end

    kc["Keycloak<br/>login"]

    hap["HAProxy<br/>TLS, leastconn<br/>timeout de túnel 1 h<br/>limite de conexões por IP"]

    subgraph inst ["Instâncias Martelo (3)"]
        m1["martelo-1<br/>conexões WebSocket<br/>API REST"]
        m2["martelo-2"]
        m3["martelo-3"]
    end

    rd[("Redis<br/>Pub/Sub por lote<br/>tíquetes, presença,<br/>limite de lances")]
    pg[("PostgreSQL<br/>registro oficial:<br/>lotes, lances, eventos")]

    app & site & pl -->|"wss:// e https://"| hap
    app & site & pl -.->|login OIDC| kc
    hap --> m1 & m2 & m3
    m1 & m2 & m3 <-->|"PUBLISH / SUBSCRIBE lote:{id}"| rd
    m1 & m2 & m3 --> pg
    m1 & m2 & m3 -.->|JWKS| kc
```

**As responsabilidades:**

| Peça | Responsável por |
|---|---|
| **HAProxy** | Terminar TLS, distribuir **conexões** entre instâncias (a que tiver menos), manter os túneis abertos |
| **Instância Martelo** | Manter as conexões dos seus clientes, validar e registrar lances, enviar eventos aos seus clientes |
| **PostgreSQL** | **Fonte única da verdade**: valor atual de cada lote, sequência, lances, eventos. A disputa entre dois lances é decidida aqui |
| **Redis Pub/Sub** | Levar cada evento de uma instância para **todas** as outras, que repassam aos seus clientes |
| **Redis (chaves)** | Tíquetes de conexão, contagem de presença, limite de lances por segundo |

### 7.2 Diagrama de entidades do domínio

```mermaid
classDiagram
    direction LR

    class Leilao {
        +UUID id
        +String nome
        +LocalDateTime inicio
        +BigDecimal comissaoPercentual
        +StatusLeilao status
    }
    class Lote {
        +int numero
        +String descricao
        +int quantidadeCabecas
        +BigDecimal lanceInicial
        +BigDecimal incremento
        +BigDecimal valorAtual
        +UUID compradorLider
        +long sequencia
        +Instant fimPrevisto
        +Duration restanteQuandoPausado
        +StatusLote status
        +validarLance(Lance, Habilitacao, Instant) ResultadoLance
        +aplicarLance(Lance, Instant) EventoLote
        +prorrogarSeNecessario(Instant) Instant
        +encerrar(Instant) EventoLote
    }
    class Habilitacao {
        +UUID compradorId
        +UUID leilaoId
        +BigDecimal limiteCredito
        +BigDecimal comprometido
        +StatusHabilitacao status
        +disponivel() BigDecimal
    }
    class Lance {
        +UUID id
        +String idCliente
        +UUID compradorId
        +BigDecimal valorPorCabeca
        +Instant recebidoEm
        +String instancia
    }
    class EventoLote {
        +long sequencia
        +TipoEvento tipo
        +Instant instante
        +Map dados
    }
    class ResultadoLance {
        <<sealed>>
    }
    class Aceito {
        +EventoLote evento
    }
    class Recusado {
        +MotivoRecusa motivo
        +BigDecimal valorAtual
        +BigDecimal proximoValido
    }
    class Arremate {
        +UUID compradorId
        +BigDecimal valorPorCabeca
        +BigDecimal totalLote
        +BigDecimal comissao
        +BigDecimal totalComprador
    }

    Leilao "1" *-- "*" Lote
    Leilao "1" --> "*" Habilitacao
    Lote "1" --> "*" Lance
    Lote "1" --> "*" EventoLote
    Lote "1" --> "0..1" Arremate
    ResultadoLance <|-- Aceito
    ResultadoLance <|-- Recusado
```

`Lote` concentra as regras (RN02 a RN11) e não sabe nada de WebSocket. A camada de WebSocket só traduz mensagens em chamadas ao domínio e eventos em mensagens.

### 7.3 Diagrama de entidades da conexão (dentro de cada instância)

```mermaid
classDiagram
    direction LR

    class SessaoCliente {
        +String sessaoId
        +UUID usuarioId
        +Set~String~ papeis
        +UUID leilaoId
        +Instant conectadaEm
        +Instant ultimoPong
        +enviar(Mensagem)
    }
    class EnvioProtegido {
        <<ConcurrentWebSocketSessionDecorator>>
        +int limiteTempoEnvioMs = 5000
        +int limiteBufferBytes = 524288
    }
    class RegistroSessoes {
        -Map~UUID, Set~SessaoCliente~~ porLeilao
        +entrar(SessaoCliente, UUID)
        +sair(SessaoCliente)
        +enviarATodos(UUID leilaoId, Mensagem)
    }
    class AssinanteRedis {
        +assinar(UUID leilaoId)
        +cancelar(UUID leilaoId)
        +aoReceber(String canal, String mensagem)
    }
    class ManipuladorMensagens {
        +handleTextMessage(sessao, texto)
        +afterConnectionEstablished(sessao)
        +afterConnectionClosed(sessao, status)
    }

    SessaoCliente *-- EnvioProtegido
    RegistroSessoes o-- "*" SessaoCliente
    AssinanteRedis ..> RegistroSessoes : repassa eventos
    ManipuladorMensagens ..> RegistroSessoes
```

**Regra:** cada instância só assina, no Redis, os canais dos leilões em que tem pelo menos um cliente conectado.

### 7.4 Diagrama de entidades persistidas

```mermaid
erDiagram
    LEILAO ||--|{ LOTE : contem
    LEILAO ||--o{ HABILITACAO : habilita
    COMPRADOR ||--o{ HABILITACAO : pede
    LOTE ||--o{ LANCE : recebe
    LOTE ||--o{ EVENTO_LOTE : registra
    LOTE ||--o| ARREMATE : resulta
    COMPRADOR ||--o{ LANCE : da

    LEILAO {
        uuid id PK
        varchar nome
        timestamptz inicio
        numeric comissao_percentual
        varchar status
    }
    LOTE {
        uuid id PK
        uuid leilao_id FK
        int numero
        varchar descricao
        int quantidade_cabecas
        numeric lance_inicial
        numeric incremento
        numeric valor_atual
        uuid comprador_lider FK
        bigint sequencia
        timestamptz fim_previsto
        int restante_pausado_ms
        varchar status
        bigint versao
    }
    COMPRADOR {
        uuid id PK
        uuid usuario_keycloak UK
        varchar nome
        varchar documento_cifrado
        varchar cidade_uf
    }
    HABILITACAO {
        uuid comprador_id PK,FK
        uuid leilao_id PK,FK
        numeric limite_credito
        numeric comprometido
        varchar status
        varchar aprovada_por
    }
    LANCE {
        uuid id PK
        uuid lote_id FK
        uuid comprador_id FK
        varchar id_cliente
        numeric valor_por_cabeca
        varchar resultado
        varchar motivo_recusa
        timestamptz recebido_em
        varchar instancia
    }
    EVENTO_LOTE {
        uuid lote_id PK,FK
        bigint sequencia PK
        varchar tipo
        jsonb dados
        timestamptz instante
    }
    ARREMATE {
        uuid lote_id PK,FK
        uuid comprador_id FK
        numeric valor_por_cabeca
        numeric total_lote
        numeric comissao
        timestamptz arrematado_em
    }
```

**Restrições:**

- `EVENTO_LOTE (lote_id, sequencia)` é a chave: não existem dois eventos com a mesma sequência no mesmo lote. É daqui que sai a recuperação depois de uma reconexão.
- `LANCE (lote_id, comprador_id, id_cliente)` é único: o mesmo lance reenviado depois de uma queda não é processado duas vezes.
- `LANCE` guarda **também os recusados**, com o motivo. É o registro de prova em caso de contestação (RN13).
- `HABILITACAO.comprometido` soma os arremates do comprador no leilão (RN06).

### 7.5 Sequência: um lance até todos os compradores

```mermaid
sequenceDiagram
    autonumber
    participant B as Beatriz (martelo-2)
    participant M2 as martelo-2
    participant PG as PostgreSQL
    participant R as Redis Pub/Sub
    participant M1 as martelo-1
    participant M3 as martelo-3
    participant A as Antônio (martelo-1)
    participant C as Carlos (martelo-3)

    B->>M2: DAR_LANCE { valor: 3250, idCliente: "b-41" }
    M2->>M2: limite de lances (Redis), formato, habilitação em cache
    M2->>PG: BEGIN, SELECT lote FOR UPDATE
    M2->>M2: Lote.validarLance + aplicarLance (seq 11, prorrogação)
    M2->>PG: UPDATE lote, INSERT lance, INSERT evento_lote(11), COMMIT
    M2->>R: PUBLISH lote:14 LANCE_ACEITO seq 11
    par entrega em todas as instâncias
        R-->>M1: LANCE_ACEITO seq 11
        M1-->>A: LANCE_ACEITO seq 11
    and
        R-->>M3: LANCE_ACEITO seq 11
        M3-->>C: LANCE_ACEITO seq 11
    and
        R-->>M2: LANCE_ACEITO seq 11
        M2-->>B: LANCE_ACEITO seq 11
    end
```

A instância que recebeu o lance **não** envia direto aos seus clientes: ela também recebe a mensagem pelo Redis, como as outras. Assim o caminho de entrega é um só, e a ordem é a mesma para todos.

### 7.6 Sequência: reconexão com recuperação

```mermaid
sequenceDiagram
    autonumber
    participant B as App da Beatriz
    participant API as API REST
    participant H as HAProxy
    participant M as martelo-3 (outra instância)
    participant PG as PostgreSQL

    Note over B: 4G cai. Última sequência recebida: 6
    B->>B: espera 0,5 s, 1 s, 2 s... (com variação aleatória)
    B->>API: POST /api/tiquetes-ws (JWT)
    API-->>B: tíquete de uso único, 30 s
    B->>H: GET /ws?ticket=... (Upgrade)
    H->>M: menos conexões: martelo-3
    M-->>B: 101 + BEM_VINDO { horaServidor }
    B->>M: ENTRAR { leilao, ultimaSequencia: { "14": 6 } }
    M->>PG: SELECT eventos do lote 14 com sequencia > 6
    PG-->>M: seq 7, 8, 9
    M-->>B: LANCE_ACEITO 7, 8, 9 (marcados como recuperados)
    M-->>B: ESTADO_LOTE (sequência 9, valor, fim previsto)
    Note over B,M: a partir daqui, eventos ao vivo pelo Redis
```

Não há sessão "presa" a uma instância: qualquer uma consegue retomar qualquer cliente, porque o estado oficial está no PostgreSQL e a sequência diz exatamente o que falta.

---

## 8. O protocolo de mensagens do Martelo

### 8.1 Envelope

Todas as mensagens são JSON com o mesmo envelope. O subprotocolo `martelo.v1`, negociado no *handshake*, identifica a versão.

```json
{ "tipo": "LANCE_ACEITO", "leilao": "le_9a1", "lote": 14, "seq": 11, "dados": { } }
```

| Campo | Significado |
|---|---|
| `tipo` | O que é a mensagem |
| `leilao`, `lote` | A que se refere |
| `seq` | Sequência **do lote**. Só em eventos públicos do lote. Mensagens privadas (como uma recusa) não têm `seq` |
| `dados` | Conteúdo, conforme o tipo |

Valores em dinheiro vão como **texto** (`"3250.00"`), para não sofrer arredondamento de ponto flutuante no JavaScript.

### 8.2 Do cliente para o servidor

| Tipo | Quem | Dados |
|---|---|---|
| `ENTRAR` | Todos | `leilao`, `ultimaSequencia` por lote (opcional, para recuperação) |
| `SAIR` | Todos | `leilao` |
| `DAR_LANCE` | Comprador habilitado | `lote`, `valor`, `idCliente`, `seqConhecida` |
| `ABRIR_LOTE`, `PAUSAR_LOTE`, `RETOMAR_LOTE`, `ENCERRAR_LOTE` | Leiloeiro | `lote` |

**Exemplo:**

```json
{ "tipo": "DAR_LANCE", "leilao": "le_9a1", "lote": 14,
  "dados": { "valor": "3250.00", "idCliente": "b-41", "seqConhecida": 10 } }
```

- `idCliente` é gerado pelo app para cada lance. Se a conexão cair antes da resposta, o app reenvia o mesmo `idCliente` e o servidor não registra duas vezes.
- `seqConhecida` diz qual era o último evento que o app tinha visto. Serve para auditoria e para explicar ao comprador por que o lance foi recusado.

### 8.3 Do servidor para o cliente

| Tipo | Público ou privado | Tem `seq`? | Dados |
|---|---|---|---|
| `BEM_VINDO` | Privado | Não | `horaServidor`, `versaoProtocolo`, `intervaloPingS` |
| `ESTADO_LOTE` | Privado (ao entrar) | Sim (a atual) | Valor, líder, fim previsto, status, quantidade |
| `LOTE_ABERTO` | Público | Sim | Lance inicial, incremento, fim previsto |
| `LANCE_ACEITO` | Público | Sim | Valor, comprador (apelido + cidade), `fimPrevisto`, `prorrogado` |
| `LANCE_RECUSADO` | Privado | Não | `idCliente`, motivo, valor atual, próximo valor válido |
| `LOTE_PAUSADO`, `LOTE_RETOMADO` | Público | Sim | Tempo restante |
| `LOTE_ENCERRADO` | Público | Sim | Vencedor, valor por cabeça, total |
| `ARREMATE` | Privado (ao vencedor) | Não | Comissão, total com a comissão, limite que sobrou |
| `PRESENCA` | Público | Não | Quantidade de conectados no leilão (a cada 5 s) |
| `ERRO` | Privado | Não | Código e mensagem (mensagem inválida, sem permissão) |

**Exemplo de lance aceito com prorrogação:**

```json
{ "tipo": "LANCE_ACEITO", "leilao": "le_9a1", "lote": 14, "seq": 12,
  "dados": { "valor": "3300.00", "comprador": "Carlos · Campo Grande/MS",
             "instante": "2027-03-13T23:31:48.120Z",
             "fimPrevisto": "2027-03-13T23:32:18.120Z", "prorrogado": true } }
```

O comprador aparece só com **primeiro nome e cidade**. Nome completo e documento nunca vão para o canal público.

### 8.4 Regras do protocolo

| Regra | Por quê |
|---|---|
| O cliente **nunca** calcula o valor atual: sempre usa o último `LANCE_ACEITO` ou `ESTADO_LOTE` | O servidor é a única fonte da verdade |
| Se o cliente recebe `seq` maior que a última + 1, há **buraco**: ele pede recuperação com `ENTRAR` e `ultimaSequencia` | Pode ter perdido uma mensagem do Redis Pub/Sub (seção 11.3) |
| Se recebe `seq` menor ou igual à última, **ignora** | Duplicada (por exemplo, recuperada e depois recebida ao vivo) |
| Mensagens desconhecidas são ignoradas | Permite acrescentar tipos novos sem quebrar apps antigos |
| Mudança incompatível vira `martelo.v2`, negociado no *handshake* | O servidor atende as duas versões durante a transição |

---

## 9. Ordem, concorrência e justiça dos lances

### 9.1 O problema

Com três instâncias, dois compradores conectados em instâncias diferentes podem dar lance de R$ 3.200 **no mesmo milissegundo**. Se cada instância decidisse sozinha, as duas aceitariam e o lote teria dois líderes.

### 9.2 A solução: o banco decide, um lote por vez

Cada lance é processado numa transação que **trava a linha do lote** (`SELECT ... FOR UPDATE`):

1. A primeira transação a pegar a trava vê `valor_atual = 3.150`, aceita 3.200, grava `sequencia = 10` e libera.
2. A segunda espera alguns milissegundos, pega a trava, vê `valor_atual = 3.200` e **recusa** 3.200 com `LANCE_DESATUALIZADO`, informando que o próximo válido é 3.250 (RN04).

A **sequência** é incrementada na mesma transação, então a ordem dos eventos é a ordem real de aceitação, igual para todos os compradores.

A trava é **por lote**: lances em lotes diferentes não esperam um pelo outro. Num leilão, só um lote está aberto por vez, e a carga de lances de um lote (poucos por segundo, mesmo em disputa acirrada) cabe com folga numa linha travada por poucos milissegundos.

### 9.3 Prorrogação

Dentro da mesma transação, depois de aceitar o lance:

```
se fim_previsto − agora < 30 s
    fim_previsto = agora + 30 s
```

O novo fim vai no próprio `LANCE_ACEITO` (`prorrogado: true`). O app só ajusta o cronômetro.

### 9.4 Encerramento automático sem relógio duplicado

Cada instância roda, a cada 200 ms, uma busca por lotes vencidos:

```sql
SELECT id FROM lote
 WHERE status = 'ABERTO' AND fim_previsto <= now()
 FOR UPDATE SKIP LOCKED
```

O `SKIP LOCKED` faz com que **só uma** instância pegue cada lote. Dentro da transação, ela confere de novo o `fim_previsto`: se um lance de última hora prorrogou o lote, ele não é encerrado. O lote encerrado gera `LOTE_ENCERRADO` e o `ARREMATE`, e soma o valor ao `comprometido` da habilitação do vencedor.

### 9.5 Relógios

O cronômetro na tela é só uma **exibição**. O fim oficial é o `fim_previsto` no banco, com o relógio do servidor (RN09). O app calcula a diferença entre o seu relógio e o `horaServidor` recebido no `BEM_VINDO` e corrige a contagem. Um lance que chega ao servidor depois do fim é recusado com `LOTE_ENCERRADO`, mesmo que no celular ainda aparecesse 1 segundo.

---

## 10. Conexões que caem: heartbeat e retomada

### 10.1 Detectar quem caiu

Uma conexão TCP pode "morrer" sem nenhum aviso: o celular entra num túnel, o roteador da fazenda reinicia. Sem verificação, o servidor manteria a sessão e enviaria mensagens para o vazio.

| Mecanismo | Valor |
|---|---|
| Servidor envia **ping** | a cada 15 s |
| Sem **pong** por | 30 s → servidor fecha a sessão |
| App sem nenhuma mensagem (nem *ping*) por | 35 s → app considera a conexão morta e reconecta |
| `PRESENCA` a cada 5 s | também serve para o app perceber o silêncio |

### 10.2 Reconectar sem derrubar o servidor

Se uma instância reinicia, 1.000 apps reconectam ao mesmo tempo. Para não virar uma avalanche:

- **Espera crescente com variação aleatória** (*exponential backoff with jitter*): 0,5 s, 1 s, 2 s, 4 s, 8 s, até 10 s, cada espera com sorteio entre 50% e 100% do valor.
- Na publicação de nova versão, a instância avisa com o código de fechamento **1001** (*going away*), e os apps reconectam com espera curta e espalhada.

### 10.3 Recuperar o que se perdeu

O app guarda a **última sequência** recebida de cada lote. Ao reconectar, manda no `ENTRAR`. O servidor:

1. busca em `EVENTO_LOTE` os eventos com sequência maior;
2. envia na ordem, com `recuperado: true`;
3. envia o `ESTADO_LOTE` atual;
4. passa a enviar os eventos ao vivo.

Se o app pedir mais de **500 eventos** de diferença, somando todos os lotes do `ENTRAR` (ficou muito tempo fora), o servidor atende primeiro o lote em pregão. Para cada lote que não couber, o servidor manda só o `ESTADO_LOTE` atual, e o app recarrega o histórico pela API REST.

### 10.4 Lance enviado durante a queda

Se o app enviou `DAR_LANCE` e a conexão caiu antes da resposta, ele não sabe se o lance foi aceito. Ao reconectar:

- se o lance foi aceito, ele aparece entre os eventos recuperados, com o `idCliente` dele;
- se não aparece, o app pode reenviar **com o mesmo `idCliente`**. O servidor reconhece pela chave única e não duplica.

### 10.5 Cliente lento

Um comprador com conexão ruim recebe mensagens mais devagar do que elas são produzidas. Sem proteção, as mensagens dele se acumulariam na memória do servidor ou, pior, travariam o envio para os outros.

Cada sessão é envolvida pelo `ConcurrentWebSocketSessionDecorator` do Spring:

| Limite | Valor | Ao passar |
|---|---|---|
| Tempo máximo de um envio | 5 s | Sessão fechada com código **4008** (*cliente lento*) |
| Mensagens acumuladas para a sessão | 512 KB | Sessão fechada com código **4008** |

O envio para cada sessão é **independente**: um cliente lento nunca atrasa os outros. Fechado com 4008, o app reconecta e recupera tudo pela sequência, então não perde nada: só recebe de uma vez.

---

## 11. Escala horizontal com conexões abertas

### 11.1 Por que é diferente de escalar REST

Numa API REST, cada requisição é independente: qualquer instância atende qualquer pedido, e a requisição termina. No WebSocket:

- cada instância **guarda conexões abertas**, que duram o leilão inteiro;
- um evento produzido numa instância precisa chegar a clientes conectados **em todas**;
- desligar uma instância derruba as conexões dela.

### 11.2 Distribuição de eventos com Redis Pub/Sub

Cada evento de lote é publicado no canal `lote:{id}` do Redis. Cada instância assina os canais dos leilões em que tem clientes, recebe o evento e o envia aos seus clientes.

### 11.3 Por que Pub/Sub, se ele pode perder mensagens?

O Redis Pub/Sub entrega **"no máximo uma vez"**: se uma instância estiver desconectada do Redis no instante da publicação, ela perde a mensagem. O Martelo aceita isso porque:

- o **registro oficial** está no PostgreSQL (`EVENTO_LOTE`), gravado **antes** da publicação;
- os clientes detectam o buraco pela **sequência** e pedem recuperação (seção 8.4);
- ao reconectar ao Redis, a instância pede aos seus clientes uma ressincronização.

Assim o Redis só precisa ser **rápido**, não confiável. Usar Redis Streams ou Kafka para a distribuição daria entrega garantida, mas com mais latência e mais peças, para resolver um problema que a sequência já resolve.

### 11.4 Balanceamento

| Decisão | Valor |
|---|---|
| Algoritmo do HAProxy | `leastconn`: nova conexão vai para a instância com **menos conexões abertas** |
| Afinidade de sessão (*sticky*) | **Não precisa**: qualquer instância retoma qualquer cliente (seção 10.3) |
| `timeout tunnel` | 1 h: depois do *upgrade*, a conexão pode ficar aberta sem tráfego HTTP |
| Retirar uma instância | Marcar em manutenção no HAProxy (não recebe conexões novas), mandar `close 1001` aos clientes dela, esperar reconectarem nas outras |

### 11.5 Capacidade estimada

Um leilão grande: **3.000 conectados**, disputa acirrada com **2 lances aceitos por segundo**.

| Medida | Valor |
|---|---|
| Mensagens enviadas por segundo | 3.000 × 2 = **6.000** |
| Tamanho de um `LANCE_ACEITO` (estimativa) | cerca de 180 bytes |
| Tráfego de saída | cerca de **1 MB/s** somando as 3 instâncias |
| Conexões por instância | cerca de 1.000 |

É uma carga pequena para três instâncias. O limite real costuma ser **memória por conexão** e **descritores de arquivo** do sistema, por isso o contêiner sobe com `ulimit nofile` alto (seção 20). Com *virtual threads* do Java 21, o processamento das mensagens não prende uma *thread* do sistema por conexão.

---

## 12. Atributos de qualidade

### 12.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Desempenho: lance para todos**

| Parte | Valor |
|---|---|
| Fonte | Comprador habilitado |
| Estímulo | Lance válido |
| Artefato | Instância, PostgreSQL, Redis |
| Ambiente | Leilão com 3.000 conectados |
| Resposta | Lance aceito e entregue a todos |
| Medida | p95 do lance aceito até a tela dos outros abaixo de **500 ms** (sem contar a rede móvel do comprador) |

**Integridade: lances simultâneos**

| Parte | Valor |
|---|---|
| Fonte | Dois compradores em instâncias diferentes |
| Estímulo | Mesmo valor, no mesmo milissegundo |
| Artefato | Transação do lance |
| Ambiente | Lote aberto |
| Resposta | Um aceito, o outro recusado com o valor atual |
| Medida | Zero lotes com dois líderes. Sequências sem repetição e sem buraco |

**Disponibilidade: instância reinicia no meio do pregão**

| Parte | Valor |
|---|---|
| Fonte | Publicação de nova versão |
| Estímulo | Uma instância sai |
| Artefato | Conexões dos clientes dela |
| Ambiente | Lote aberto |
| Resposta | Clientes reconectam nas outras e recuperam o que faltou |
| Medida | Reconexão em até 5 s para 95% dos clientes. Zero eventos perdidos |

**Desempenho: cliente lento**

| Parte | Valor |
|---|---|
| Fonte | Comprador em rede ruim |
| Estímulo | Não consegue receber no ritmo |
| Artefato | Sessão dele |
| Ambiente | Disputa acirrada |
| Resposta | Sessão dele fechada com 4008. Os outros não percebem |
| Medida | Latência dos outros clientes inalterada |

### 12.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Auditoria | Todo lance, aceito ou recusado, guardado com instante do servidor e instância |
| Observabilidade | Métricas de conexões abertas por instância, mensagens por segundo, sessões fechadas por motivo, atraso do Pub/Sub |
| Segurança | Seção 18 |

---

## 13. ADR-U3-04: WebSocket com protocolo próprio para o pregão

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-19 |
| **Contexto** | Pregão ao vivo com milhares de compradores, lances nos dois sentidos, latência menor que 1 s, rede móvel instável, várias instâncias do servidor. Integridade dos lances tem consequência financeira. Só ferramentas gratuitas. |
| **Decisão** | WebSocket (Spring WebSocket, API de baixo nível) com **protocolo de mensagens próprio** `martelo.v1`: envelope JSON, sequência por lote, `idCliente` para idempotência, recuperação por `ultimaSequencia`. PostgreSQL decide a concorrência (trava por lote). Redis Pub/Sub distribui eventos entre instâncias. HAProxy (GPL v2) com `leastconn`, sem afinidade de sessão. |
| **Alternativas consideradas** | **SSE + POST para lances:** SSE tem reconexão e `Last-Event-ID` nativos, e seria uma boa escolha. Ficou o WebSocket por usar um único canal autenticado nos dois sentidos, com a resposta do lance (aceito ou recusado) no mesmo fluxo dos eventos. **STOMP sobre WebSocket (suporte nativo no Spring):** traz destinos e assinaturas prontos, mas não traz sequência nem recuperação, que são o centro do problema. O protocolo próprio é pequeno e fica explícito para o estudo. **Socket.IO:** popular, mas o servidor de referência é Node.js, e as bibliotecas Java não são oficiais. **GraphQL subscriptions (como o Garagem):** acrescentaria o grafo sem necessidade. **Kafka ou Redis Streams para distribuir eventos:** entrega garantida, mas mais latência e mais peças. A sequência no PostgreSQL já cobre as perdas. **Serviços gerenciados de tempo real (Pusher, Ably):** pagos. Descartados pela regra de licença. |
| **Consequências** | (+) Latência baixa nos dois sentidos. Instâncias sem afinidade e fáceis de substituir. Nenhum lance perdido ou duplicado. Registro completo para auditoria. (−) Protocolo próprio a documentar e manter. Conexões abertas exigem cuidado com memória, descritores e publicação de versões. Trava por lote limita a vazão de lances de um único lote (aceitável: são poucos por segundo). |

---

## 14. Estrutura de pacotes

```
martelo/
├── docker-compose.yml
├── src/main/java/br/pucminas/martelo
│   ├── dominio/          Leilao, Lote, Habilitacao, Lance, EventoLote, Arremate, ResultadoLance
│   ├── aplicacao/        DarLance, AbrirLote, PausarLote, EncerrarLotesVencidos, RecuperarEventos
│   ├── persistencia/     LoteRepository (SELECT FOR UPDATE), EventoLoteRepository, LanceRepository
│   ├── tempo_real/
│   │   ├── ws/           ConfiguracaoWebSocket, ManipuladorMensagens, InterceptorHandshake (tíquete, origem)
│   │   ├── protocolo/    Envelope, tipos de mensagem, LeitorMensagens, EscritorMensagens
│   │   ├── sessoes/      RegistroSessoes, SessaoCliente, Heartbeat
│   │   └── distribuicao/ PublicadorRedis, AssinanteRedis, Presenca
│   ├── api/              REST: leilões, lotes, habilitações, tíquetes, resultados
│   └── seguranca/        JWT (Keycloak), LimiteDeLances (Redis)
├── simulador/            compradores virtuais (cliente WebSocket Java)
└── docker/
    ├── Dockerfile
    ├── haproxy/haproxy.cfg
    └── keycloak/martelo-realm.json
```

**Regras de dependência (verificadas com ArchUnit):**

- `dominio` não depende de nada do projeto nem do Spring.
- `aplicacao` depende de `dominio` e de interfaces de persistência e publicação.
- `tempo_real` e `api` são **adaptadores de entrada**: traduzem mensagens e requisições em casos de uso. Um lance pela API REST (por exemplo, do atendente de telefone, numa evolução) usaria o mesmo `DarLance`.

---

## 15. Ciclos de vida

### 15.1 Lote

```mermaid
stateDiagram-v2
    [*] --> AGUARDANDO: lote cadastrado
    AGUARDANDO --> ABERTO: leiloeiro abre (fim = agora + 2 min)
    ABERTO --> ABERTO: lance aceito (prorroga se faltam menos de 30 s)
    ABERTO --> PAUSADO: leiloeiro pausa
    PAUSADO --> ABERTO: leiloeiro retoma (mínimo 30 s)
    ABERTO --> ARREMATADO: cronômetro zera com lances
    ABERTO --> SEM_ARREMATE: cronômetro zera sem lances
    SEM_ARREMATE --> AGUARDANDO: leiloeiro repassa no fim do leilão
    ARREMATADO --> [*]
```

### 15.2 Conexão do cliente

```mermaid
stateDiagram-v2
    [*] --> CONECTANDO: tíquete obtido
    CONECTANDO --> CONECTADO: 101 + BEM_VINDO
    CONECTANDO --> ESPERANDO: falha (espera crescente)
    CONECTADO --> SINCRONIZANDO: ENTRAR com ultimaSequencia
    SINCRONIZANDO --> AO_VIVO: eventos recuperados + ESTADO_LOTE
    AO_VIVO --> SINCRONIZANDO: buraco na sequência
    AO_VIVO --> ESPERANDO: silêncio de 35 s, close 1001 ou 4008
    ESPERANDO --> CONECTANDO: novo tíquete
    AO_VIVO --> [*]: comprador sai
```

### 15.3 Habilitação

```mermaid
stateDiagram-v2
    [*] --> SOLICITADA: comprador pede
    SOLICITADA --> APROVADA: operador aprova com limite
    SOLICITADA --> RECUSADA: operador recusa
    APROVADA --> SUSPENSA: operador suspende
    SUSPENSA --> APROVADA: operador libera
    APROVADA --> SOLICITADA: comprador troca o documento
    RECUSADA --> [*]
```

---

## 16. Exemplo completo: lote 14, 30 novilhas nelore

### 16.1 O cenário

**Leilão Nelore de Primavera**, da leiloeira fictícia *Leilões Cerrado*, no **sábado, 13/03/2027**. Horários em Brasília.

| Lote 14 | |
|---|---|
| Descrição | 30 novilhas nelore, 18 a 20 meses |
| Lance inicial | R$ 2.800,00 por cabeça |
| Incremento | R$ 50,00 |
| Cronômetro | 2 minutos, prorrogação de 30 s |
| Comissão do comprador | 5% |

| Comprador | Cidade | Limite aprovado | Instância |
|---|---|---|---|
| Antônio | Uberaba/MG | R$ 150.000 | martelo-1 |
| Beatriz | Goiânia/GO | R$ 120.000 | martelo-2, depois martelo-3 |
| Carlos | Campo Grande/MS | R$ 105.000 | martelo-3 |

Além deles, 412 pessoas acompanham o leilão.

### 16.2 A disputa

| Seq | Hora | Evento | Valor por cabeça | Fim previsto |
|---|---|---|---|---|
| 1 | 20:30:00 | `LOTE_ABERTO` | inicial 2.800 | 20:32:00 |
| 2 | 20:30:05 | Antônio | 2.800 | 20:32:00 |
| 3 | 20:30:20 | Beatriz | 2.850 | 20:32:00 |
| 4 | 20:30:41 | Carlos | 2.900 | 20:32:00 |
| 5 | 20:30:58 | Antônio | 2.950 | 20:32:00 |
| 6 | 20:31:06 | Beatriz | 3.000 | 20:32:00 |
| 7 | 20:31:11 | Carlos | 3.050 | 20:32:00 |
| 8 | 20:31:14 | Antônio | 3.100 | 20:32:00 |
| 9 | 20:31:17 | Carlos | 3.150 | 20:32:00 |
| 10 | 20:31:30.412 | Antônio | 3.200 | **20:32:00.412** (prorrogado) |
| 11 | 20:31:41 | Beatriz | 3.250 | **20:32:11** (prorrogado) |
| 12 | 20:31:48 | Carlos | 3.300 | **20:32:18** (prorrogado) |
| 13 | 20:32:05 | Beatriz | 3.350 | **20:32:35** (prorrogado) |
| 14 | 20:32:35 | `LOTE_ENCERRADO` | vencedora: Beatriz, 3.350 | — |

### 16.3 Beatriz perde o sinal (seq 7 a 9)

| Hora | O que acontece |
|---|---|
| 20:31:06 | Beatriz recebe a seq 6 (o próprio lance). É a última que ela tem |
| 20:31:10 | O 4G dela cai. A instância martelo-2 ainda acha que ela está conectada |
| 20:31:11 a 20:31:17 | Seq 7, 8 e 9 são publicadas. A martelo-2 tenta enviar, sem sucesso |
| 20:31:18 | O sinal volta. O app pede um tíquete novo e reconecta. O HAProxy manda para a **martelo-3**, que tem menos conexões |
| 20:31:18 | `ENTRAR` com `ultimaSequencia: { "14": 6 }`. A martelo-3 busca no PostgreSQL e envia 7, 8 e 9, e o `ESTADO_LOTE` (valor 3.150, fim 20:32:00) |
| 20:31:40 | A martelo-2 não recebeu *pong* por 30 s desde o último (20:31:10) e fecha a sessão antiga |

Beatriz ficou **8 segundos** fora e não perdeu nenhum lance. Quando voltou, viu 3.150, e não os 3.000 da tela congelada.

### 16.4 Dois lances no mesmo milissegundo (seq 10)

Às **20:31:30.412**, Antônio (na martelo-1) e Carlos (na martelo-3) tocam em "dar lance de R$ 3.200" ao mesmo tempo.

| Instância | Transação | Resultado |
|---|---|---|
| martelo-1 | Pega a trava do lote, vê 3.150, aceita 3.200, grava seq 10 | `LANCE_ACEITO` seq 10 para todos |
| martelo-3 | Espera a trava por 3 ms, vê 3.200 | `LANCE_RECUSADO` **só para Carlos** |

```json
{ "tipo": "LANCE_RECUSADO", "leilao": "le_9a1", "lote": 14,
  "dados": { "idCliente": "c-17", "motivo": "LANCE_DESATUALIZADO",
             "valorAtual": "3200.00", "proximoValido": "3250.00" } }
```

O lance recusado fica gravado em `LANCE` com o motivo. Carlos não ganhou a disputa, mas logo depois cobre com 3.300 (seq 12).

### 16.5 Prorrogações (seq 10 a 13)

| Seq | Hora do lance | Faltavam | Novo fim |
|---|---|---|---|
| 10 | 20:31:30.412 | 29,588 s para 20:32:00 | 20:31:30.412 + 30 s = **20:32:00.412** |
| 11 | 20:31:41 | 19,412 s para 20:32:00.412 | 20:31:41 + 30 s = **20:32:11** |
| 12 | 20:31:48 | 23 s para 20:32:11 | 20:31:48 + 30 s = **20:32:18** |
| 13 | 20:32:05 | 13 s para 20:32:18 | 20:32:05 + 30 s = **20:32:35** |

Sem a prorrogação (RN08), o lance de Carlos às 20:31:48 teria deixado só 12 segundos para os outros.

### 16.6 Carlos bate no limite de crédito

Às **20:32:20**, Carlos tenta R$ 3.400:

| Conta | Valor |
|---|---|
| Total do lote | 30 × 3.400 = R$ 102.000,00 |
| Comissão (5%) | R$ 5.100,00 |
| **Total para o comprador** | **R$ 107.100,00** |
| Limite disponível do Carlos | R$ 105.000,00 |

Recusado com `LIMITE_DE_CREDITO` (RN06), mensagem privada, sem `seq`. Com o limite dele, o maior lance possível era **R$ 3.300**, que daria R$ 103.950,00 com a comissão.

### 16.7 O martelo

Às **20:32:35**, a busca de lotes vencidos da martelo-2 pega o lote 14 (`SKIP LOCKED`), confere que o fim não mudou e encerra:

| Arremate | Valor |
|---|---|
| Vencedora | Beatriz, Goiânia/GO |
| Valor por cabeça | R$ 3.350,00 |
| Total do lote | 30 × 3.350 = **R$ 100.500,00** |
| Comissão (5%) | **R$ 5.025,00** |
| Total para a compradora | **R$ 105.525,00** |
| Limite disponível da Beatriz depois do lote | 120.000 − 105.525 = **R$ 14.475,00** |

```json
{ "tipo": "LOTE_ENCERRADO", "leilao": "le_9a1", "lote": 14, "seq": 14,
  "dados": { "resultado": "ARREMATADO", "vencedor": "Beatriz · Goiânia/GO",
             "valorPorCabeca": "3350.00", "totalLote": "100500.00" } }
```

Comissão e total para a compradora vão só para ela, em mensagem privada, e ficam no painel da leiloeira.

### 16.8 O que ficou registrado

- 14 eventos em `EVENTO_LOTE`, sequências 1 a 14 sem buraco;
- 14 lances em `LANCE`: 12 aceitos e 2 recusados (o 3.200 do Carlos e o 3.400 do Carlos);
- 1 `ARREMATE`.

---

## 17. Tratamento de erros

### 17.1 Recusas e erros dentro da conexão

| Situação | Mensagem | Código |
|---|---|---|
| Outro lance chegou antes | `LANCE_RECUSADO` | `LANCE_DESATUALIZADO` |
| Valor fora do incremento | `LANCE_RECUSADO` | `VALOR_INVALIDO` |
| Mais de 10 incrementos acima | `LANCE_RECUSADO` | `SALTO_EXCESSIVO` |
| Já é o líder | `LANCE_RECUSADO` | `JA_E_O_LIDER` |
| Acima do limite | `LANCE_RECUSADO` | `LIMITE_DE_CREDITO` |
| Lote pausado | `LANCE_RECUSADO` | `LOTE_PAUSADO` |
| Lote encerrado | `LANCE_RECUSADO` | `LOTE_ENCERRADO` |
| Lote ainda não aberto | `LANCE_RECUSADO` | `LOTE_NAO_ABERTO` |
| Espectador tenta dar lance | `ERRO` | `NAO_HABILITADO` |
| Comprador tenta abrir lote | `ERRO` | `SEM_PERMISSAO` |
| JSON inválido ou tipo desconhecido do cliente | `ERRO` | `MENSAGEM_INVALIDA` |
| Lance ou comando antes do `ENTRAR` | `ERRO` | `FORA_DO_LEILAO` |
| Leilão ou lote que não existe | `ERRO` | `LEILAO_NAO_ENCONTRADO`, `LOTE_NAO_ENCONTRADO` |
| Abrir um lote com outro em pregão | `ERRO` | `OUTRO_LOTE_EM_PREGAO` |
| Comando que a situação do lote não permite | `ERRO` | `ESTADO_INVALIDO` |

### 17.2 Códigos de fechamento da conexão

| Código | Significado | O app faz |
|---|---|---|
| 1000 | Encerramento normal (saiu do leilão) | Nada |
| 1001 | Servidor saindo (nova versão) | Reconecta com espera curta e espalhada |
| 1008 | Violação de política (origem não permitida) | Não reconecta. Mostra erro |
| 1009 | Mensagem grande demais (acima de 4 KB) | Não reconecta. Registra erro |
| 1011 | Erro interno | Reconecta com espera crescente |
| 4001 | Tíquete inválido ou expirado | Pede tíquete novo e reconecta |
| 4003 | *Token* expirou durante a conexão | Renova o login e reconecta |
| 4008 | Cliente lento | Reconecta e recupera pela sequência |
| 4029 | Mensagens demais por segundo | Espera 10 s e reconecta |

Os códigos de 4000 a 4999 são reservados pela RFC 6455 para uso das aplicações.

---

## 18. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01, e com o OWASP API Security Top 10.

| Risco | Como aparece no Martelo | Tratamento |
|---|---|---|
| **Sequestro de WebSocket entre sites** (*Cross-Site WebSocket Hijacking*) | Uma página maliciosa abre uma conexão usando a sessão do usuário | O navegador **não** aplica a política de mesma origem ao WebSocket. O servidor confere o cabeçalho `Origin` contra a lista permitida (`app.martelo.exemplo`) e recusa no *handshake*. Além disso, a autenticação é por tíquete, e não por *cookie* |
| ***Token* na URL** | Navegadores não permitem cabeçalhos personalizados no WebSocket, e URLs vão para logs | O app troca o JWT por um **tíquete de uso único, válido por 30 s**, guardado no Redis (`SET NX EX 30`). Usado uma vez, é apagado. O HAProxy mascara o parâmetro nos logs |
| ***Token* que expira com a conexão aberta** | Conexão aberta por horas com um JWT de 5 min | A instância guarda a expiração da sessão. Ao vencer, fecha com **4003**, e o app renova o login e reconecta |
| **API1 BOLA** | Comprador dar lance em nome de outro | O comprador vem da sessão autenticada, nunca do conteúdo da mensagem |
| **API5 Autorização por função** | Comprador mandar `ABRIR_LOTE` | Papel `leiloeiro` conferido a cada comando |
| **API4 Consumo irrestrito** | Robô enviando milhares de mensagens | Máximo de **5 mensagens por segundo** por sessão (contador no Redis) e mensagem de no máximo 4 KB. Acima disso, fecha com 4029 ou 1009. HAProxy limita conexões por IP |
| **API3 Exposição de dados** | Nome completo e documento dos compradores | No canal público só vai primeiro nome e cidade. Totais com comissão só em mensagem privada |
| **Injeção** | Conteúdo das mensagens | Leitura tipada do JSON com campos conhecidos. Consultas parametrizadas |
| **Repúdio** | Comprador nega ter dado o lance | Todo lance gravado com usuário, instante do servidor, instância e `idCliente` |
| **Dados pessoais (LGPD)** | Documento e histórico de lances | Documento cifrado no banco. Histórico guardado pelo prazo de guarda dos documentos do leilão e depois anonimizado |

---

## 19. Estratégia de testes

### 19.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | `Lote` (RN02 a RN11), `Habilitacao` | JUnit puro, com relógio controlado (`Clock` fixo) |
| Protocolo | Leitura e escrita das mensagens | JUnit com exemplos JSON |
| Persistência | Trava por lote, `SKIP LOCKED`, chaves únicas | Testcontainers com PostgreSQL |
| WebSocket | Conexão, mensagens, fechamentos | `@SpringBootTest` com porta aleatória e `StandardWebSocketClient` |
| Várias instâncias | Distribuição pelo Redis | Testcontainers: 2 instâncias da aplicação + Redis + PostgreSQL |
| Concorrência | Lances simultâneos | Muitos clientes disparando ao mesmo tempo, conferindo sequências |
| Carga | 3.000 conexões | Simulador em contêiner (seção 20) |
| Arquitetura | Regras de dependência | ArchUnit |

### 19.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Primeiro lance igual ao inicial (2.800) | aceito |
| T02 | Lance de 3.020 com atual 3.000 e incremento 50 | `VALOR_INVALIDO` |
| T03 | Lance 11 incrementos acima | `SALTO_EXCESSIVO` |
| T04 | Líder cobrindo a si mesmo | `JA_E_O_LIDER` |
| T05 | Carlos com 3.400 e limite 105.000 | `LIMITE_DE_CREDITO` (107.100) |
| T06 | Carlos com 3.300 e limite 105.000 | aceito (103.950) |
| T07 | Lance com 12 s restantes | fim = lance + 30 s, `prorrogado: true` |
| T08 | Lance com 31 s restantes | fim inalterado |
| T09 | 50 clientes dão o mesmo valor ao mesmo tempo em 2 instâncias | 1 aceito, 49 `LANCE_DESATUALIZADO`, sequência sem repetição |
| T10 | Mesmo `idCliente` enviado duas vezes no mesmo lote | um só lance registrado |
| T11 | Reconexão com `ultimaSequencia` 6 e atual 9 | recebe 7, 8, 9 e o estado |
| T12 | Reconexão com diferença de 600 eventos | só `ESTADO_LOTE` |
| T13 | Cliente recebe seq 9 depois da 7 | pede recuperação |
| T14 | Cliente que não responde *ping* | sessão fechada em até 30 s |
| T15 | Cliente que não lê mensagens | fechado com 4008. Os outros sem atraso |
| T16 | Instância desligada com `close 1001` | clientes reconectam nas outras sem perder eventos |
| T17 | Duas instâncias buscando lotes vencidos | só uma encerra, um único `LOTE_ENCERRADO` |
| T18 | Lance aceito 1 ms antes da busca de vencidos | lote não é encerrado (prorrogado) |
| T19 | Lance chegando depois do fim | `LOTE_ENCERRADO` |
| T20 | Conexão com `Origin` não permitida | recusada no *handshake* |
| T21 | Tíquete usado duas vezes | segunda conexão recusada (4001) |
| T22 | 6 mensagens em 1 segundo | fechado com 4029 |
| T23 | Espectador manda `DAR_LANCE` | `NAO_HABILITADO` |
| T24 | Exemplo da seção 16 | arremate 100.500, comissão 5.025, 14 eventos, 2 recusas |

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
| `postgres` | `postgres:16-alpine` | não | Registro oficial |
| `redis` | `redis:7.4-alpine` | não | Pub/Sub, tíquetes, presença, limites |
| `keycloak` | `quay.io/keycloak/keycloak:26.0` | **8180** | Login (realm `martelo` importado) |
| `martelo` (3 réplicas) | build local | não | Aplicação na porta 8080 |
| `haproxy` | `haproxy:3.0-alpine` | **8080** | Entrada REST e WebSocket. Estatísticas na **8404** |
| `simulador` (perfil `carga`) | build local | não | Compradores virtuais |

### 20.2 `docker-compose.yml`

```yaml
name: martelo

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: martelo
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      # over TCP: during the first initialization the server only answers on the socket
      test: ["CMD-SHELL", "pg_isready -h 127.0.0.1 -U ${DB_USER} -d martelo"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [interna]

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--save", "", "--requirepass", "${REDIS_PASSWORD}"]
    environment:
      REDISCLI_AUTH: ${REDIS_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "redis-cli ping | grep PONG"]
      interval: 5s
      timeout: 3s
      retries: 20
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
      interval: 5s
      timeout: 5s
      retries: 40
    networks: [interna]

  martelo:
    build: { context: ., dockerfile: docker/Dockerfile }
    deploy:
      replicas: 3
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://postgres:5432/martelo
      DB_USER: ${DB_USER}
      DB_PASSWORD: ${DB_PASSWORD}
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      JWT_ISSUER: http://localhost:8180/realms/martelo
      JWK_SET_URI: http://keycloak:8180/realms/martelo/protocol/openid-connect/certs
      ORIGENS_PERMITIDAS: ${ORIGENS_PERMITIDAS}
      CHAVE_CIFRA_DOCUMENTO: ${CHAVE_CIFRA_DOCUMENTO}
      LEILAO_DE_EXEMPLO: ${LEILAO_DE_EXEMPLO}
    ulimits:
      nofile: { soft: 65536, hard: 65536 }
    depends_on:
      postgres: { condition: service_healthy }
      redis: { condition: service_healthy }
      keycloak: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 5s
      timeout: 3s
      retries: 24
      start_period: 40s
    # time to leave HAProxy, send the 1001 and finish what is in progress
    stop_grace_period: 30s
    restart: unless-stopped
    networks: [interna]

  haproxy:
    image: haproxy:3.0-alpine
    volumes:
      - ./docker/haproxy/haproxy.cfg:/usr/local/etc/haproxy/haproxy.cfg:ro
    ports:
      - "8080:8080"
      - "127.0.0.1:8404:8404"
    depends_on:
      martelo: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://127.0.0.1:8081/api/leiloes"]
      interval: 5s
      timeout: 3s
      retries: 12
    ulimits:
      nofile: { soft: 65536, hard: 65536 }
    networks: [interna]

  simulador:
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: simulador } }
    profiles: [carga]
    environment:
      MODO: ${MODO:-carga}
      ALVO: ws://haproxy:8081/ws
      API: http://haproxy:8081
      KEYCLOAK: http://keycloak:8180/realms/martelo
      COMPRADORES: ${COMPRADORES:-500}
      ESPECTADORES: ${ESPECTADORES:-2500}
      DURACAO_S: ${DURACAO_S:-60}
      ORIGEM: http://localhost:8080
    ulimits:
      nofile: { soft: 65536, hard: 65536 }
    depends_on:
      haproxy: { condition: service_healthy }
    networks: [interna]

volumes:
  pg-dados:

networks:
  interna:
```

`ORIGENS_PERMITIDAS` em desenvolvimento inclui `http://localhost:8080`, que o simulador e o navegador local usam.

### 20.3 `docker/Dockerfile`

```dockerfile
# MODULO=. builds the application and MODULO=simulador the virtual buyers.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO=.
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -f ${MODULO}/pom.xml package -DskipTests \
    && mkdir -p /saida && cp ${MODULO}/target/*-SNAPSHOT.jar /saida/app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 martelo && adduser -S -u 10001 -G martelo martelo
WORKDIR /app
COPY --from=build /saida/app.jar /app/app.jar
USER martelo
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 20.4 `docker/haproxy/haproxy.cfg`

```haproxy
global
    maxconn 20000

defaults
    mode http
    timeout connect 5s
    timeout http-request 10s
    timeout client  60s
    timeout server  60s
    # after the upgrade to WebSocket
    timeout tunnel  1h
    timeout client-fin 5s
    option  http-server-close
    option  redispatch
    log stdout format raw local0
    # only the path: the ticket never reaches the log
    log-format "%ci %ST %HM %[var(txn.caminho)] %s %Tt"

resolvers docker
    nameserver dns 127.0.0.11:53
    hold valid 10s

frontend entrada
    bind :8080
    # new connections per IP: 10 in 10 seconds
    stick-table type ip size 100k expire 30s store conn_rate(10s)
    tcp-request connection track-sc0 src
    http-request set-var(txn.caminho) path
    http-request deny deny_status 429 if { sc0_conn_rate gt 10 }
    http-request deny deny_status 404 if { path_beg /actuator }
    default_backend martelo

# Only for the simulator, whose thousands of clients share one IP. Not published to the host.
frontend carga
    bind :8081
    http-request set-var(txn.caminho) path
    http-request deny deny_status 404 if { path_beg /actuator }
    default_backend martelo

backend martelo
    balance leastconn
    # readiness goes down as soon as an instance starts to leave
    option httpchk GET /actuator/health/readiness
    http-check expect status 200
    default-server inter 1s fall 1 rise 1
    server-template app 3 martelo:8080 check resolvers docker init-addr none

frontend estatisticas
    bind :8404
    http-request set-var(txn.caminho) path
    stats enable
    stats uri /
    stats refresh 5s
```

**O que este arquivo faz:**

- `timeout tunnel 1h` mantém abertas as conexões já convertidas em WebSocket.
- `balance leastconn` distribui por número de conexões abertas, e não por requisições.
- `server-template` acha as 3 réplicas pelo DNS do Docker. Sem `cookie`: **não há afinidade de sessão**.
- A entrada `carga` (8081) não tem o limite por IP, porque os milhares de clientes do simulador têm o mesmo endereço. Ela não é publicada no host.
- `/actuator` não sai pela entrada.
- Limita conexões novas por IP e registra só o caminho no log, **sem** a parte com o tíquete.
- A página de estatísticas mostra as conexões abertas em cada instância, útil para ver o `leastconn` funcionando. Fica publicada só em `127.0.0.1`.

Em produção, o HAProxy também termina o TLS (`wss://`), com o certificado no `bind`.

### 20.5 `.env.exemplo`

```dotenv
DB_USER=martelo
DB_PASSWORD=troque-esta-senha
REDIS_PASSWORD=troque-esta-senha
KEYCLOAK_ADMIN=admin
KEYCLOAK_ADMIN_PASSWORD=troque-esta-senha
ORIGENS_PERMITIDAS=http://localhost:8080
# chave AES-256 de exemplo: para uso real, gere outra com openssl rand -base64 32
CHAVE_CIFRA_DOCUMENTO=bWFydGVsby1leGVtcGxvLWRvY3VtZW50by0zMi1ieXQ=
# cadastra o leilão da seção 16 (le_9a1) com os compradores de teste
LEILAO_DE_EXEMPLO=true
```

### 20.6 Roteiro de teste depois de subir

O `scripts/roteiro.sh` faz estes passos sozinho, só com `curl` e Docker (seção 25). À mão:

```bash
# 1. subir (3 instâncias atrás do HAProxy)
docker compose up -d --build

# 2. login do comprador de teste e tíquete de conexão
TOKEN=$(curl -s -d grant_type=password -d client_id=martelo-app -d username=beatriz -d password=beatriz \
  localhost:8180/realms/martelo/protocol/openid-connect/token | jq -r .access_token)
TICKET=$(curl -s -X POST localhost:8080/api/tiquetes-ws -H "authorization: Bearer $TOKEN" | jq -r .ticket)

# 3. conectar com o websocat (ferramenta livre, MIT) e entrar no leilão
websocat -H "Origin: http://localhost:8080" --protocol martelo.v1 "ws://localhost:8080/ws?ticket=$TICKET"
#   {"tipo":"ENTRAR","leilao":"le_9a1"}
#   {"tipo":"DAR_LANCE","leilao":"le_9a1","lote":14,"dados":{"valor":"2800.00","idCliente":"t-1","seqConhecida":1}}

# 4. origem não permitida: recusada no handshake
websocat -H "Origin: https://site-malicioso.exemplo" "ws://localhost:8080/ws?ticket=$TICKET"

# 5. carga: 500 compradores e 2.500 espectadores
docker compose --profile carga up simulador

# 6. ver as conexões distribuídas entre as instâncias
#    abrir http://localhost:8404 no navegador

# 7. desligar uma instância no meio da carga e ver os clientes migrarem sem perder eventos
docker stop martelo-martelo-2   # para uma das 3 réplicas (nome gerado pelo Compose)
docker compose logs simulador | grep -E "reconectou|buraco|recuperados"
```

Senhas como `beatriz` existem só no `martelo-realm.json` de desenvolvimento.

---

## 21. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Domínio `Lote` e `Habilitacao` com relógio controlado | T01–T08 verdes |
| 2 | Persistência com trava por lote, eventos e lances | T09 e T10 verdes |
| 3 | WebSocket numa instância: protocolo, `ENTRAR`, `DAR_LANCE` | Lances ao vivo entre dois clientes |
| 4 | Recuperação por sequência | T11–T13 verdes |
| 5 | Heartbeat e cliente lento | T14 e T15 verdes |
| 6 | Redis Pub/Sub e várias instâncias | Teste com 2 instâncias verde |
| 7 | Encerramento automático | T17–T19 verdes |
| 8 | Segurança: tíquete, origem, limites, papéis | T20–T23 verdes |
| 9 | HAProxy, réplicas e publicação sem perda | T16 verde |
| 10 | Simulador e exemplo completo | T24 verde, carga de 3.000 conexões com p95 abaixo de 500 ms |

---

## 22. Fechamento da Unidade 3

| | REST (Hospeda) | gRPC (Rota Viva) | GraphQL (Garagem) | **WebSocket (Martelo)** |
|---|---|---|---|---|
| Modelo | Recursos | Operações | Grafo consultado pelo cliente | **Canal de mensagens aberto** |
| Sentido | Pedido e resposta | Pedido e resposta + *streams* | Pedido e resposta + *subscriptions* | **Os dois, a qualquer momento** |
| Contrato | OpenAPI | `.proto` | Esquema SDL | **Protocolo próprio documentado** |
| Estado no servidor | Nenhum entre pedidos | *Streams* longos | Nenhum (*subscriptions* à parte) | **Conexões abertas** |
| Escala | Trivial | Balanceamento por chamada | *Gateway* e subgrafos | **Distribuição de eventos entre instâncias** |
| Melhor para | Parceiros e integrações | Serviços internos e dispositivos | Telas que juntam vários domínios | **Interação ao vivo no navegador** |

Nenhum estilo é melhor em geral. Num sistema real, os quatro convivem: o Martelo usa **REST** para cadastro e tíquetes e **WebSocket** para o pregão, e poderia receber o resultado dos lotes de um sistema de pagamentos por **gRPC** e expor o catálogo dos próximos leilões por **GraphQL**. A pergunta certa é sempre: **quem precisa de quais dados, com que frequência e em que sentido?**

A **Unidade 4** sai dos estilos de comunicação e volta à organização do sistema como um todo: microsserviços, o ecossistema nativo de nuvem e o uso de IA na arquitetura.

---

## 23. Glossário

| Termo | Significado |
|---|---|
| WebSocket | Protocolo de comunicação de mão dupla sobre uma conexão TCP aberta, iniciado por HTTP (RFC 6455) |
| *Handshake* | Requisição HTTP que pede a troca para WebSocket e a resposta `101` |
| Quadro (*frame*) | Unidade de mensagem do WebSocket: texto, binário, *ping*, *pong* ou *close* |
| Subprotocolo | Nome do protocolo de mensagens usado sobre o WebSocket, negociado no *handshake* (`martelo.v1`) |
| *Heartbeat* | Troca periódica de *ping* e *pong* para detectar conexões mortas |
| Sequência | Número crescente de cada evento de um lote, para detectar perdas e manter a ordem |
| *Backpressure* | Tratamento de quem consome mais devagar do que as mensagens são produzidas |
| Pub/Sub | Publicação e assinatura: quem publica num canal não sabe quem está ouvindo |
| *Leastconn* | Balanceamento que manda a nova conexão para o servidor com menos conexões abertas |
| Afinidade de sessão (*sticky*) | Manter o cliente sempre no mesmo servidor. O Martelo não precisa |
| CSWSH | *Cross-Site WebSocket Hijacking*: página maliciosa abrindo WebSocket com a identidade do usuário |
| SSE | *Server-Sent Events*: fluxo de eventos do servidor para o navegador sobre HTTP |
| Habilitação | Aprovação prévia do comprador para dar lances num leilão, com limite de crédito |
| Prorrogação | Extensão do cronômetro quando há lance nos últimos segundos |
| Arremate | Venda do lote ao maior lance quando o cronômetro zera |

---

## 24. Referências

**Bibliografia do Módulo 02 (Unidade 3)**

- GOUGH, J.; BRYANT, D.; AUBURN, M. *Mastering API Architecture* (estilos de API, comunicação síncrona e assíncrona).
- JIN, B.; SAHNI, S.; SHEVAT, A. *Designing Web APIs*, capítulo sobre APIs de tempo real (WebSocket, *webhooks*, *long polling*).
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).
- KLEPPMANN, M. *Designing Data-Intensive Applications*, capítulos sobre ordem de eventos e concorrência.

**Documentação**

- RFC 6455, The WebSocket Protocol: https://www.rfc-editor.org/rfc/rfc6455
- Spring Framework, WebSocket: https://docs.spring.io/spring-framework/reference/web/websocket.html
- Redis Pub/Sub: https://redis.io/docs/latest/develop/interact/pubsub/
- PostgreSQL, `SELECT ... FOR UPDATE SKIP LOCKED`: https://www.postgresql.org/docs/current/sql-select.html#SQL-FOR-UPDATE-SHARE
- HAProxy, WebSocket e `timeout tunnel`: https://www.haproxy.com/documentation/haproxy-configuration-tutorials/load-balancing/websocket/
- WHATWG HTML, Server-Sent Events: https://html.spec.whatwg.org/multipage/server-sent-events.html
- OWASP WebSocket Security Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/WebSocket_Security_Cheat_Sheet.html
- OWASP API Security Top 10: https://owasp.org/API-Security/

---

## 25. Como rodar

Pré-requisitos: Docker, e JDK 21 para os testes (que sobem PostgreSQL e Redis com Testcontainers). O Maven vem pelo *wrapper*.

```bash
cp .env.exemplo .env                        # para uso real, troque as senhas e a chave (openssl rand -base64 32)
docker compose --profile carga build        # aplicação e simulador
docker compose up -d --wait                 # três instâncias atrás do HAProxy
./scripts/roteiro.sh                        # os passos da seção 20.6 (RAPIDO=1 pula o exemplo em tempo real)
```

O roteiro confere o *handshake* (origem, tíquete, 4001, log sem tíquete), repete o lote 14 da seção 16, roda a carga de 3.000 conexões desligando uma instância no meio e testa o limite por IP.

| Usuário (a senha é igual ao nome) | Papel |
|---|---|
| `antonio`, `beatriz`, `carlos` | Compradores, já habilitados no `le_9a1` com os limites da seção 16.1 |
| `espectador` | Comprador sem habilitação |
| `leiloeiro` | Abre, pausa, retoma e encerra lotes |
| `operador` | Cadastra leilões e lotes, aprova habilitações |
| `carga-01` a `carga-20` | Usuários do simulador |

### Simulador

```bash
docker compose --profile carga run --rm simulador                                  # 500 compradores e 2.500 espectadores
MODO=exemplo docker compose --profile carga run --rm simulador                     # seção 16 em tempo real (2min35s)
COMPRADORES=50 ESPECTADORES=200 DURACAO_S=120 docker compose --profile carga run --rm simulador
```

Cada execução cadastra o próprio leilão pela API e termina com `RESULTADO OK` ou `RESULTADO FALHOU` (e código de saída 1) conforme as metas da seção 12: p95 da entrega abaixo de 500 ms, volta em até 5 s e nenhum cliente sem algum evento.

### API REST

| Método e caminho | Quem | Para quê |
|---|---|---|
| `POST /api/tiquetes-ws` | Autenticado | Tíquete de conexão (RF03) |
| `GET /api/leiloes`, `GET /api/leiloes/{codigo}` | Todos | Catálogo e resultado dos lotes (RF12) |
| `GET /api/leiloes/{codigo}/lotes/{n}/eventos?depoisDe=` | Todos | Histórico público do lote, 500 por vez |
| `POST /api/leiloes`, `POST /api/leiloes/{codigo}/lotes` | Operador | Cadastro |
| `POST /api/leiloes/{codigo}/encerramento` | Operador | Encerra o leilão |
| `POST /api/leiloes/{codigo}/lotes/{n}/repasse` | Leiloeiro | Devolve à fila um lote sem arremate (RN11) |
| `POST /api/leiloes/{codigo}/habilitacoes` | Comprador | Pede habilitação (RF01) |
| `GET /api/leiloes/{codigo}/habilitacoes/minha` | Comprador | Situação, limite e disponível |
| `GET /api/leiloes/{codigo}/habilitacoes` | Operador | Pedidos do leilão |
| `PUT /api/leiloes/{codigo}/habilitacoes/{compradorId}/aprovacao` (também `/recusa` e `/suspensao`) | Operador | Decisão e limite (RF02) |
| `GET /api/leiloes/{codigo}/lotes/{n}/lances` | Operador, leiloeiro | Registro de prova, com as recusas (RN13) |
| `GET /api/leiloes/{codigo}/arremates` | Operador, leiloeiro | Arremates com comissão |

### Testes

```bash
./mvnw verify                               # 80 testes da aplicação, com até três instâncias no mesmo processo
./mvnw -f simulador/pom.xml verify          # 6 testes do simulador: sequência (T13), espera e percentis
```

| Casos | Onde |
|---|---|
| T01 a T08 | `LoteTest` |
| T09, T10, T17, T18 e T19 | `DisputaIT` (T18 e T19 também em `LoteTest`) |
| T11, T12 e T16 | `ReconexaoIT` |
| T13 | `SequenciasTest`, no simulador |
| T14, T15 e T20 a T23 | `ConexaoIT` |
| T24 | `ExemploIT`, com o relógio movido pelo teste, e `MODO=exemplo`, em tempo real |

Métricas em `/actuator/prometheus` de cada instância, só dentro da rede do Compose: `martelo_conexoes`, `martelo_sessoes_fechadas_total` (por código) e `martelo_pubsub_atraso_seconds`.

---

## 26. Decisões de implementação

Pontos em que a especificação era omissa, ou em que a prática pediu outra forma:

| Ponto | Escolha | Por quê |
|---|---|---|
| Prorrogações do exemplo | Os lances 10 e 11 da seção 16 também prorrogam (20:32:00.412 e 20:32:11). As tabelas 16.2 e 16.5 foram corrigidas | Os dois caem nos últimos 30 segundos, e a RN08 e o T07 valem para eles. O fim do lote, 20:32:35, não muda |
| `idCliente` | Único por **lote** e comprador, e não só por comprador | Um reenvio é sempre para o mesmo lote. Com a chave da especificação, um app que recomeça a contagem (`a-1`) no leilão seguinte teria o lance novo confundido com o antigo. O roteiro pegou esse caso |
| Envio para cada cliente | Fila própria por conexão, esvaziada por uma *virtual thread* (`EnvioProtegido`), com os mesmos limites de 5 s e 512 KB, no lugar do `ConcurrentWebSocketSessionDecorator` | O decorador escreve na rede na *thread* de quem chama. O primeiro cliente lento seguraria a *thread* que entrega a todos, que é o que a seção 10.5 proíbe |
| Código 4008 | O servidor fecha e registra com 4008, mas um cliente que não lê nada pode ver só a queda (1006) | O quadro de fechamento vai pela mesma conexão entupida. O app reconecta nos dois casos |
| Ordem da entrega | Cada instância guarda a última sequência entregue de cada lote. Se chega uma com buraco, busca o que falta no PostgreSQL e entrega em ordem. A cada segundo, confere o banco | Cada instância publica depois do próprio *commit*, então duas mensagens seguidas podem chegar trocadas. Sem isso, 3.000 clientes pediriam recuperação ao mesmo tempo. Também cobre a última mensagem perdida, que não tem uma seguinte para revelar o buraco, e substitui o pedido de ressincronização da seção 11.3 |
| Redis fora do ar | Quem já está conectado continua no pregão: os lances valem e chegam a todos pela conferência do banco, com até cerca de 1 s de atraso. Conexões novas esperam, porque dependem do tíquete | O limite de mensagens deixa passar e a presença mostra só a própria instância enquanto o Redis não volta. `RedisForaDoArIT` confere, com duas instâncias |
| Canais | `lote:{leilão}:{número}`, assinados por padrão `lote:{leilão}:*` | Mantém um canal por lote e a regra de assinar só os leilões com clientes, e um lote cadastrado depois já entra |
| Dados reservados | `EVENTO_LOTE` tem `destinatario` e `dados_reservados` à parte de `dados` | O `idCliente` e a conta do vencedor saem só para o dono, também na recuperação. O que é público nunca contém o que é privado |
| `ARREMATE` | Mensagem privada nova para o vencedor, com comissão, total e limite que sobrou | A seção 16.7 pede a mensagem, mas a tabela 8.3 não tinha o tipo |
| O que chega no `ENTRAR` | `ESTADO_LOTE` do lote em pregão e dos lotes listados em `ultimaSequencia` | O catálogo inteiro vai pela API REST |
| Limite da recuperação | Os 500 eventos valem para o `ENTRAR` inteiro, e não por lote | Com 10 lotes de 250 eventos, a resposta passava dos 512 KB da fila e o servidor fechava com 4008 um cliente saudável, que pedia tudo de novo ao voltar |
| Presença | A instância apaga a própria contagem quando fica sem clientes do leilão ou quando sai. Só a que cai de repente ainda conta, por até 15 s | Antes, quem trocava de instância aparecia duas vezes até a contagem antiga vencer |
| Código do leilão | `le_9a1` é uma coluna (`codigo`), e o UUID não sai do servidor. Leilões novos recebem um código aleatório | A especificação usa os dois identificadores |
| Um lote por vez | Índice único parcial no banco e `OUTRO_LOTE_EM_PREGAO` | A seção 9.2 conta com isso. Também garante que o limite de crédito já desconte os lotes anteriores |
| Habilitação | Lida na transação do lance, com o lote travado, e não de um cache | É uma leitura por chave. Um cache poderia aceitar o lance de quem acabou de ser suspenso |
| Documento trocado | Um novo pedido com outro CPF ou CNPJ devolve para `SOLICITADA` as habilitações aprovadas do comprador, em todos os leilões. Nome e cidade podem mudar sem nova análise | O operador aprovou o limite para o documento anterior. Suspensas e recusadas continuam como estão |
| Salto máximo | Vale exatamente 10 incrementos, como na RN03 | O exemplo da regra ("3500" no lugar de "3050") passa quando o valor atual é 3.000, porque são 10 incrementos |
| Relógio | O da instância, em milissegundos. A busca de vencidos recebe a hora como parâmetro | Permite os testes com relógio controlado. Com as instâncias em máquinas diferentes, elas precisam de NTP |
| Origem recusada | Resposta 403 no *handshake*, e o tíquete não é gasto. O 1008 da seção 17.2 não chega a ser usado | Sem o `101` não existe conexão para fechar com um código. Conexão sem `Origin` ou sem `martelo.v1` também é recusada |
| Tíquete inválido | O *handshake* é aceito e a conexão é fechada com 4001 | O navegador esconde do app o código HTTP de um *handshake* recusado |
| Sem *pong* | Fechada com 1001 | A tabela 17.2 não tinha código para isso. O app reconecta |
| Saída da instância | No `SIGTERM`, ela fica fora do HAProxy (*readiness*), espera 2 s e só então fecha as conexões com 1001 | É a "retirada" da seção 11.4 sem passo manual |
| Limite por IP | A entrada pública segue as 10 conexões em 10 s. O simulador usa a porta 8081 do HAProxy, interna | Uma fazenda ou empresa com muitos compradores atrás do mesmo IP pediria um valor maior |
| Compradores virtuais | 500 conexões divididas entre 20 usuários do Keycloak | Um mesmo comprador pode ter várias conexões, e o *login* de 500 usuários só mediria o Keycloak |
| LGPD | Documento com AES-256-GCM. Todo dia, compradores só com leilões de mais de 5 anos são anonimizados, inclusive no histórico público | Os lances ficam, sem dizer de quem eram. O prazo é configurável (`martelo.guarda`) |
