# Plateia: venda de ingressos para grandes shows (backend baseado em espaços)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em espaços**
> Sexto backend da série do curso. O domínio segue as plataformas de venda de ingressos que já existem no mercado, como Ticketmaster e Eventim, no momento mais difícil delas: a abertura da venda de um show grande. O nome "Plateia", o show, os preços e as pessoas deste documento são fictícios.
> **Tecnologias combinadas:** Hazelcast (grade de dados em memória), Kafka (bomba de dados), PostgreSQL (banco), Nginx (balanceador) e Docker Compose.

**Status:** implementado. As etapas 1 a 9 do [plano](#20-plano-de-implementação) estão concluídas, com 47 testes verdes cobrindo os casos T01 a T21. As regras da grade rodam num cluster Hazelcast de 3 membros dentro do próprio teste (disputas, cotas e queda de membro), o gravador e o leitor rodam contra PostgreSQL e Kafka de verdade (Testcontainers), e as regras de dependência da seção 12 são verificadas pelo Maven e pelo ArchUnit. O roteiro da seção 19.8 rodou de ponta a ponta no Compose, incluindo a queda de uma unidade no meio da disputa, a queda de todas (T19) e o Kafka fora do ar. A etapa 10 (T22, carga de 30.800 req/s) exige um ambiente dedicado e não foi feita. Para rodar, veja [Como rodar](#24-como-rodar). Onde a implementação difere da especificação, ou onde ela era omissa, está em [Decisões de implementação](#25-decisões-de-implementação).

---

## English

**Plateia** sells tickets for major concerts, focusing on the moment sales open and hundreds of thousands of people compete for the same seats. Seats, reservations and quotas live in an in-memory data grid spread across identical processing units, and the database is updated afterwards.

**Tech stack:** Java 21, Spring Boot, Hazelcast, Apache Kafka, PostgreSQL, Nginx, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **No database in the purchase path,** so it does not become the bottleneck at peak time.
- **Virtual waiting room** with a random draw for early arrivals, queue position and controlled admission.
- **One buyer per seat:** when 200 people tried to reserve the same seat, one succeeded and 199 were offered alternatives, even with a unit shut down during the test.
- **Paid sales survive a full outage:** the grid is rebuilt from PostgreSQL after every unit goes down.
- **Quotas enforced under concurrency:** tickets per person and half-price tickets.
- **47 automated tests,** including a three-member Hazelcast cluster.

Payment is simulated. The full load test of 30,800 requests per second needs a dedicated environment and has not been run.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify                    # all tests
cp .env.exemplo .env
docker compose up --build -d
```

The API documentation is at `http://localhost:8080/swagger-ui/index.html`.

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
7. [Arquitetura baseada em espaços](#7-arquitetura-baseada-em-espaços)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [A grade de dados](#9-a-grade-de-dados)
10. [Colisões, falhas e defasagem](#10-colisões-falhas-e-defasagem)
11. [ADR-006: adotar processamento em espaços para a abertura de vendas](#11-adr-006-adotar-processamento-em-espaços-para-a-abertura-de-vendas)
12. [Estrutura de repositório e pacotes](#12-estrutura-de-repositório-e-pacotes)
13. [Ciclos de vida](#13-ciclos-de-vida)
14. [API REST](#14-api-rest)
15. [Exemplo completo: a abertura da venda](#15-exemplo-completo-a-abertura-da-venda)
16. [Tratamento de erros](#16-tratamento-de-erros)
17. [Segurança](#17-segurança)
18. [Estratégia de testes](#18-estratégia-de-testes)
19. [Como rodar com Docker](#19-como-rodar-com-docker)
20. [Plano de implementação](#20-plano-de-implementação)
21. [Evolução nas próximas unidades](#21-evolução-nas-próximas-unidades)
22. [Glossário](#22-glossário)
23. [Referências](#23-referências)
24. [Como rodar](#24-como-rodar)
25. [Decisões de implementação](#25-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Quando abre a venda de um show num estádio, centenas de milhares de pessoas entram no mesmo minuto, disputando os mesmos lugares. Dez minutos depois, os ingressos acabaram e a procura cai quase a zero. O padrão de carga é um paredão:

```text
requisições
por segundo
  30.000 |█
         |█
         |█▇
         |███▅
         |█████▃▂
     200 |███████▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁▁
         +------------------------------------> minutos
          0  5  10       30                 60
```

Num sistema tradicional, toda reserva de lugar é uma escrita no banco com bloqueio de linha. No pico, o banco vira o gargalo: as conexões acabam, as filas de bloqueio crescem, e o site cai justamente quando todo mundo está olhando. Colocar mais servidores de aplicação não resolve, porque todos esperam o mesmo banco.

### 1.2 Proposta

O **Plateia** tira o banco do caminho da compra. O estoque de lugares, as reservas e as cotas vivem numa **grade de dados em memória**, espalhada entre várias **unidades de processamento**. No pico, sobem mais unidades. As mudanças chegam ao banco **depois**, de forma assíncrona, sem segurar ninguém.

Para controlar a entrada, o Plateia tem uma **sala de espera virtual**: as pessoas entram numa fila, veem a sua posição e uma estimativa honesta, e são admitidas à escolha de lugares num ritmo controlado.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de ingressos | No Plateia (MVP) |
|---|---|
| Sala de espera virtual com posição na fila | Sim |
| Mapa de lugares numerados por setor | Sim |
| Setores de pista sem lugar marcado | Sim |
| Reserva temporária enquanto a pessoa paga | Sim, por 10 minutos |
| Limite de ingressos por CPF | Sim, 4 por show |
| Meia-entrada limitada a 40% da lotação | Sim (Lei 12.933/2013) |
| Taxa de conveniência | Sim, 10% |
| Ingresso digital com QR code | Sim |
| Aviso de "esgotado" antes de a pessoa chegar à frente da fila | Sim |
| Pagamento real, antifraude, revenda oficial | Não (pagamento simulado) |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Comprador** | Entra na fila, escolhe lugares, informa CPF e meia-entrada, paga e recebe o ingresso |
| **Produtora** | Cadastra o show, o mapa de setores, os preços e o horário de abertura |
| **Provedor de pagamento** (simulado) | Confirma ou recusa o pagamento por webhook |
| **Portaria** | Valida o QR code na entrada do show |
| **Sistema** | Admite pessoas da fila, expira reservas, bombeia dados para o banco |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Sala de espera virtual com admissão controlada
- Mapa de lugares, reserva temporária, compra e emissão do ingresso
- Cotas: por CPF, de meia-entrada e de lotação por setor
- Grade de dados em memória (Hazelcast) embutida nas unidades de processamento
- Bomba de dados (Kafka), gravador e leitor de dados, PostgreSQL
- Balanceador (Nginx) e Docker Compose com escala de unidades

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Login e cadastro completo | Foco no estilo | Evolução de segurança |
| Pagamento real | Contrato com adquirente | Troca do adaptador simulado |
| Antifraude e anti-robô avançado | Exige serviços especializados | Evolução. O MVP tem limite por IP e por CPF |
| Revenda e transferência de ingressos | Outro fluxo | Evolução |
| Várias sessões e vários shows abrindo ao mesmo tempo | Simplifica o exemplo | O modelo já suporta. Só não é exercitado |

---

## 4. Requisitos funcionais

| ID | Requisito | Prioridade |
|---|---|---|
| RF01 | Cadastrar show, setores, lugares, preços e horário de abertura | M |
| RF02 | Entrar na sala de espera e consultar a posição | M |
| RF03 | Ser admitido à escolha de lugares, com uma janela de tempo | M |
| RF04 | Ver o mapa de disponibilidade por setor | M |
| RF05 | Reservar lugares numerados ou quantidade de pista | M |
| RF06 | Informar CPF e tipo de ingresso (inteira ou meia) por lugar | M |
| RF07 | Pagar a reserva | M |
| RF08 | Receber o ingresso com QR code | M |
| RF09 | Liberar automaticamente reservas não pagas | M |
| RF10 | Validar o QR code na portaria | M |
| RF11 | Relatório de vendas por setor para a produtora (com até 30 s de atraso) | S |

---

## 5. Regras de negócio

### Sala de espera

- **RN01: abertura.** Quem chega antes do horário de abertura fica numa antessala. No horário, todos da antessala recebem uma posição **aleatória** entre si, para não premiar quem tem a conexão mais rápida. Quem chega depois da abertura entra no fim da fila, por ordem de chegada.
- **RN02: ritmo de admissão.** O sistema admite **6.000 pessoas por minuto** (100 por segundo) à escolha de lugares. O ritmo é configurável e pode ser ajustado ao vivo pela operação.
- **RN03: janela de escolha.** Quem é admitido tem **5 minutos** para fazer uma reserva. Se não reservar, perde a vez.
- **RN04: estimativa honesta.** A posição e o tempo estimado são mostrados a cada consulta. Quando os ingressos restantes, divididos pela média de 2,5 ingressos por compra, forem menos do que as pessoas à frente, a tela avisa que **é provável que esgote antes da sua vez**. Quando esgota de fato, a fila é encerrada e todos são avisados.
- **RN05: uma vaga na fila por pessoa.** Uma posição por CPF e uma por dispositivo. Abrir várias abas não melhora a posição.

### Reserva e compra

- **RN06: reserva temporária.** Um lugar reservado fica preso por **10 minutos**. Se a pessoa não pagar nesse tempo, a reserva expira e os lugares voltam ao estoque.
- **RN07: quantidade.** De 1 a 4 ingressos por reserva, todos do mesmo setor.
- **RN08: um lugar, um dono.** Um lugar numerado só pode estar numa reserva ativa ou numa venda. Duas pessoas pedindo o mesmo lugar ao mesmo tempo: só uma consegue, e a outra recebe sugestões de lugares próximos.
- **RN09: limite por CPF.** No máximo **4 ingressos por CPF por show**, somando reservas ativas e compras.
- **RN10: meia-entrada.** No máximo **40% dos ingressos** do show podem ser meia-entrada (Lei 12.933/2013). A meia custa 50% da inteira. Na portaria, o documento que dá direito à meia é conferido.
- **RN11: preço.** `total = soma dos ingressos + taxa de conveniência de 10% sobre essa soma`, arredondado para 2 casas.
- **RN12: pagamento confirmado.** A venda só é concluída com o pagamento confirmado **antes** da reserva expirar. Pagamento confirmado depois da expiração é estornado automaticamente.
- **RN13: ingresso.** Cada ingresso tem um código único e um QR code assinado com o identificador do lugar, do show e do CPF. Só vale uma entrada.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Elasticidade: abertura da venda**

| Parte | Valor |
|---|---|
| Fonte | 300.000 compradores |
| Estímulo | Entram nos primeiros 2 minutos da abertura |
| Artefato | Sistema |
| Ambiente | Abertura de venda, com escala prevista |
| Resposta | A sala de espera absorve todo mundo. As unidades de processamento são escaladas antes da abertura e reduzidas depois do pico |
| Medida | Nenhuma requisição recusada por sobrecarga. Consulta de posição em p95 abaixo de 100 ms. Reserva em p95 abaixo de 150 ms |

**Correção: disputa por um lugar**

| Parte | Valor |
|---|---|
| Fonte | Dois compradores em unidades diferentes |
| Estímulo | Pedem o mesmo lugar no mesmo milissegundo |
| Artefato | Grade de dados |
| Ambiente | Pico |
| Resposta | Só um consegue. O outro recebe 409 com sugestões |
| Medida | Zero lugares vendidos duas vezes, verificado em teste de carga com 10.000 disputas |

**Disponibilidade: queda de uma unidade**

| Parte | Valor |
|---|---|
| Fonte | Falha de hardware |
| Estímulo | Uma unidade de processamento cai no meio do pico |
| Artefato | Grade de dados |
| Ambiente | Pico |
| Resposta | As outras unidades assumem os dados dela a partir das cópias de reserva |
| Medida | Nenhuma reserva ou venda perdida. Requisições que estavam naquela unidade recebem erro e o app tenta de novo |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Consistência com o banco | Eventual. O banco reflete a grade com até 30 s de atraso no pico e menos de 2 s fora dele |
| Durabilidade | Uma venda confirmada nunca se perde, mesmo que todas as unidades caiam juntas (seção 10.4) |
| Custo | As unidades extras só existem durante a janela de abertura |
| Privacidade (LGPD) | O CPF fica na grade e nos eventos só como *hash* com segredo. O CPF em claro só é gravado cifrado no banco, para a portaria conferir a meia-entrada |

---

## 7. Arquitetura baseada em espaços

### 7.1 O estilo

O nome vem do conceito de *tuple space*: vários processadores paralelos que se comunicam por uma memória compartilhada. Richards e Ford descrevem o estilo **baseado em espaços** (*space-based architecture*) como a resposta para sistemas com **picos de concorrência altos e imprevisíveis**, e usam justamente a venda de ingressos como exemplo.

A ideia central é **remover o banco de dados do processamento síncrono das requisições**. As peças são:

| Peça | Papel | No Plateia |
|---|---|---|
| **Unidade de processamento** (*processing unit*) | Contém a lógica da aplicação **e uma parte da grade de dados em memória**. Várias cópias rodam ao mesmo tempo | O serviço `unidade` (Spring Boot + Hazelcast embutido), de 2 a 20 instâncias |
| **Grade de dados** (*data grid*) | Os dados em memória, replicados ou distribuídos entre as unidades, mantidos sincronizados entre elas | Hazelcast: `IMap` distribuído com cópia de reserva e `ReplicatedMap` para dados pequenos |
| **Grade de mensagens** (*messaging grid*) | Recebe as requisições e as distribui entre as unidades | Nginx |
| **Grade de processamento** (*processing grid*) | Coordena requisições que precisam de várias unidades | Não é necessária no MVP: cada operação toca um lugar ou uma cota, e a grade já roteia ao dono do dado |
| **Gerenciador de implantação** (*deployment manager*) | Sobe e derruba unidades conforme a carga | `docker compose --scale` no MVP. Em produção, o autoescalonador do Kubernetes |
| **Bomba de dados** (*data pump*) | Leva as mudanças da grade para o banco, de forma assíncrona | Kafka, tópico `plateia.mudancas` |
| **Gravador de dados** (*data writer*) | Consome a bomba e grava no banco | O serviço `gravador` |
| **Leitor de dados** (*data reader*) | Carrega a grade a partir do banco quando o sistema sobe vazio | O serviço `leitor` |

### 7.2 O que fica na grade e o que fica no banco

| Dado | Grade | Banco | Por quê |
|---|---|---|---|
| Show, setores, preços | Sim, `ReplicatedMap` (cópia inteira em cada unidade) | Sim (fonte) | Pequeno e lido em toda requisição |
| Estado de cada lugar | Sim, `IMap` distribuído | Sim (cópia) | É o coração da disputa |
| Contadores por setor (disponíveis, reservados, vendidos) | Sim | Sim (cópia) | Mapa de disponibilidade sem varrer lugares |
| Cotas (meia, por CPF) | Sim | Sim (cópia) | Verificadas a cada reserva |
| Reservas ativas | Sim | Sim (cópia) | Expiração e pagamento |
| Fila virtual | Sim | Não | Efêmera: some quando a venda acaba |
| Vendas e ingressos | Sim, até o fim da venda | **Sim, com garantia** (seção 10.4) | Não pode se perder |
| Relatórios | Não | Sim | Consultas pesadas não podem disputar memória com a venda |

### 7.3 Comparação com os estilos anteriores

| | Camadas | Pipeline | Microkernel | Serviços | Eventos | **Espaços** |
|---|---|---|---|---|---|---|
| Projeto | Rango | Lastro | Despacha | Pulso | Volta | **Plateia** |
| Onde está o dado "quente" | Banco | Banco | Banco | Banco | Banco por serviço | **Memória das unidades** |
| Banco no caminho da requisição | Sim | Sim | Sim | Sim | Sim | **Não** |
| Como escala | Tudo junto | Tudo junto | Tudo junto | Por serviço | Por consumidor | **Por unidade idêntica, até o limite da memória** |
| Gargalo típico | Banco | Filtro lento | Contrato | Banco compartilhado | Consistência | **Memória e sincronização da grade** |
| Complexidade | Baixa | Baixa | Baixa | Média | Alta | **Muito alta** |

### 7.4 Pontos fortes e fracos

Avaliação segundo as características que Richards e Ford atribuem ao estilo:

| Pontos fortes para o Plateia | Pontos fracos (aceitos ou tratados) |
|---|---|
| **Elasticidade:** unidades sobem e descem com a carga | **Complexidade muito alta:** grade, bomba, gravador, leitor, colisões. Só vale a pena por causa do pico |
| **Escalabilidade:** a vazão cresce com o número de unidades, sem esperar o banco | **Testabilidade difícil:** simular 300.000 pessoas exige infraestrutura de teste de carga |
| **Desempenho:** leitura e escrita em memória, no mesmo processo | **Custo:** memória é cara. Muitas unidades no pico |
| **Tolerância a falhas:** cópias de reserva na grade | **Consistência eventual com o banco:** relatórios atrasados |
| | **Risco de perda de dados** se todas as unidades caírem antes de a bomba esvaziar. Tratado na seção 10.4 |

### 7.5 Quando **não** usar este estilo

O mesmo produto, fora da abertura de vendas, **não precisa** deste estilo. A venda de um show pequeno, de 2.000 lugares, cabe tranquilamente num monólito em camadas como o Rango. A pergunta que justifica o estilo é: **o banco aguenta o pico?** Se a resposta for sim, a complexidade não se paga.

---

## 8. Visão arquitetural da solução

### 8.1 Topologia

```mermaid
flowchart TB
    comprador([App e site do comprador])
    pag([Provedor de pagamento])
    portaria([App da portaria])
    produtora([Painel da produtora])

    nginx["Nginx<br/>grade de mensagens"]

    subgraph unidades ["Unidades de processamento (2 a 20 cópias idênticas)"]
        direction LR
        u1["Unidade 1<br/>lógica + parte da grade"]
        u2["Unidade 2<br/>lógica + parte da grade"]
        u3["Unidade N<br/>lógica + parte da grade"]
        u1 <-->|"sincronização<br/>Hazelcast"| u2
        u2 <-->|"sincronização<br/>Hazelcast"| u3
    end

    kafka{{"Kafka<br/>bomba de dados<br/>plateia.mudancas"}}
    gravador["Gravador de dados"]
    leitor["Leitor de dados"]
    pg[(PostgreSQL)]
    rel["Relatórios<br/>(lê o banco)"]

    comprador --> nginx
    pag -->|webhook| nginx
    portaria --> nginx
    nginx --> u1 & u2 & u3

    u1 & u2 & u3 -->|"mudanças (assíncrono)"| kafka
    kafka --> gravador --> pg
    pg --> leitor
    leitor -.->|"carga inicial"| unidades
    produtora --> rel --> pg
```

**Repare:** não há seta das unidades para o banco. A compra inteira acontece entre o Nginx e as unidades. O banco só é escrito pelo gravador e só é lido pelo leitor (na subida) e pelos relatórios.

### 8.2 Como a grade se espalha entre as unidades

```mermaid
flowchart LR
    subgraph U1 [Unidade 1]
        p1["Partições 0-90<br/>(donas)"]
        b1["Cópias de 181-270"]
        r1["ReplicatedMap<br/>show, setores, preços"]
    end
    subgraph U2 [Unidade 2]
        p2["Partições 91-180<br/>(donas)"]
        b2["Cópias de 0-90"]
        r2["ReplicatedMap<br/>show, setores, preços"]
    end
    subgraph U3 [Unidade 3]
        p3["Partições 181-270<br/>(donas)"]
        b3["Cópias de 91-180"]
        r3["ReplicatedMap<br/>show, setores, preços"]
    end
    p1 -.->|cópia| b2
    p2 -.->|cópia| b3
    p3 -.->|cópia| b1
```

O Hazelcast divide cada `IMap` em 271 partições. Cada partição tem **uma unidade dona** e **uma cópia de reserva** em outra unidade (`backup-count: 1`). A chave do dado (por exemplo, o id do lugar) decide a partição. Os dados pequenos e muito lidos ficam num `ReplicatedMap`, com uma cópia inteira em cada unidade. A distribuição da figura é ilustrativa: na prática o Hazelcast divide as 271 partições igualmente entre as unidades que estiverem no ar e redistribui quando uma entra ou sai.

### 8.3 Diagrama de entidades da grade

```mermaid
classDiagram
    direction LR

    class Show {
        <<ReplicatedMap: shows>>
        +String showId
        +String nome
        +String local
        +Instant abertura
        +Instant inicio
        +int lotacao
        +int cotaMeia
        +BigDecimal taxaConveniencia
    }
    class Setor {
        <<ReplicatedMap: setores>>
        +String setorId
        +String showId
        +String nome
        +TipoSetor tipo
        +BigDecimal precoInteira
        +int capacidade
    }
    class Lugar {
        <<IMap: lugares, chave lugarId>>
        +String lugarId
        +String setorId
        +String fila
        +int numero
        +EstadoLugar estado
        +String reservaId
        +long versao
    }
    class ContadorSetor {
        <<IMap: contadores, chave setorId>>
        +int disponiveis
        +int reservados
        +int vendidos
    }
    class CotaShow {
        <<IMap: cotas, chave showId>>
        +int meiasUsadas
        +int cotaMeia
    }
    class CotaCpf {
        <<IMap: cotas-cpf, chave showId+hashCpf>>
        +String hashCpf
        +int ingressos
    }
    class Reserva {
        <<IMap: reservas, chave reservaId>>
        +String reservaId
        +String showId
        +String setorId
        +List~ItemReserva~ itens
        +BigDecimal subtotal
        +BigDecimal taxa
        +BigDecimal total
        +Instant expiraEm
        +EstadoReserva estado
    }
    class ItemReserva {
        <<value>>
        +String lugarId
        +String hashCpf
        +TipoIngresso tipo
        +BigDecimal preco
    }
    class Ingresso {
        <<IMap: ingressos, chave codigo>>
        +String codigo
        +String reservaId
        +String lugarId
        +String qrAssinado
        +boolean utilizado
    }
    class PosicaoFila {
        <<IMap: fila, chave tokenFila>>
        +String tokenFila
        +long posicao
        +EstadoFila estado
        +Instant admitidoAte
    }
    class EstadoLugar {
        <<enumeration>>
        DISPONIVEL
        RESERVADO
        VENDIDO
    }
    class TipoSetor {
        <<enumeration>>
        NUMERADO
        PISTA
    }
    class TipoIngresso {
        <<enumeration>>
        INTEIRA
        MEIA
    }

    Show "1" --> "*" Setor
    Setor "1" --> "*" Lugar
    Setor "1" --> "1" ContadorSetor
    Show "1" --> "1" CotaShow
    Show "1" --> "*" CotaCpf
    Reserva "1" *-- "1..4" ItemReserva
    ItemReserva --> Lugar
    Reserva "1" --> "*" Ingresso : gera ao pagar
    Lugar --> EstadoLugar
    Setor --> TipoSetor
    ItemReserva --> TipoIngresso
```

**Como ler:**

- O estereótipo de cada classe diz **em qual estrutura do Hazelcast ela vive** e qual é a chave. A chave decide a partição, e a partição decide a unidade dona.
- Setores de **pista** não têm `Lugar`: a reserva é só uma quantidade, controlada pelo `ContadorSetor`. Os lugares de pista são criados na venda, numerados em sequência (`PISTA-000001`).
- `CotaCpf` usa o *hash* do CPF com segredo, nunca o CPF em claro (seção 17).

### 8.4 Diagrama de componentes de uma unidade de processamento

```mermaid
classDiagram
    direction TB

    class FilaController
    class MapaController
    class ReservaController
    class PagamentoWebhookController
    class PortariaController

    class ServicoFila {
        +entrar(cpfHash, dispositivo) PosicaoFila
        +consultar(token) Posicao
        +admitirProximos() 
    }
    class ServicoReserva {
        +reservar(pedido) Reserva
        +expirarVencidas()
    }
    class ServicoPagamento {
        +confirmar(reservaId, idPagamento)
    }
    class ServicoPortaria {
        +validar(qr) ResultadoEntrada
    }

    class ReservarLugarProcessor {
        <<EntryProcessor>>
        +process(entry) Resultado
    }
    class ConsumirCotaProcessor {
        <<EntryProcessor>>
    }
    class AjustarContadorProcessor {
        <<EntryProcessor>>
    }

    class PublicadorMudancas {
        +publicar(Mudanca)
    }
    class HazelcastInstance {
        <<embutido>>
    }

    FilaController --> ServicoFila
    MapaController --> HazelcastInstance
    ReservaController --> ServicoReserva
    PagamentoWebhookController --> ServicoPagamento
    PortariaController --> ServicoPortaria

    ServicoFila --> HazelcastInstance
    ServicoReserva --> ReservarLugarProcessor
    ServicoReserva --> ConsumirCotaProcessor
    ServicoReserva --> AjustarContadorProcessor
    ServicoReserva --> PublicadorMudancas
    ServicoPagamento --> HazelcastInstance
    ServicoPagamento --> PublicadorMudancas
    ServicoPortaria --> HazelcastInstance
    ReservarLugarProcessor ..> HazelcastInstance : executa na partição dona
```

**Não há repositório nem conexão com o banco** dentro da unidade. Essa é a diferença mais visível em relação a todos os backends anteriores da série.

### 8.5 Diagrama de entidades persistidas (escritas pelo gravador)

```mermaid
erDiagram
    SHOW ||--|{ SETOR : divide
    SETOR ||--o{ LUGAR : contem
    SHOW ||--o{ RESERVA : recebe
    RESERVA ||--|{ ITEM_RESERVA : inclui
    RESERVA ||--o{ INGRESSO : gera
    LUGAR ||--o{ ITEM_RESERVA : "aparece em"
    SHOW ||--o{ MUDANCA_APLICADA : registra

    SHOW {
        varchar id PK
        varchar nome
        varchar local
        timestamp abertura
        timestamp inicio
        int lotacao
        int cota_meia
        decimal taxa_conveniencia
    }
    SETOR {
        varchar id PK
        varchar show_id FK
        varchar nome
        varchar tipo
        decimal preco_inteira
        int capacidade
    }
    LUGAR {
        varchar id PK
        varchar setor_id FK
        varchar fila
        int numero
        varchar estado
        bigint versao
    }
    RESERVA {
        varchar id PK
        varchar show_id FK
        varchar setor_id FK
        varchar estado
        decimal subtotal
        decimal taxa
        decimal total
        timestamp criada_em
        timestamp expira_em
        varchar id_pagamento UK
    }
    ITEM_RESERVA {
        bigint id PK
        varchar reserva_id FK
        varchar lugar_id FK
        char hash_cpf
        varchar cpf_cifrado
        varchar tipo
        decimal preco
    }
    INGRESSO {
        varchar codigo PK
        varchar reserva_id FK
        varchar lugar_id FK
        boolean utilizado
        timestamp utilizado_em
    }
    MUDANCA_APLICADA {
        uuid mudanca_id PK
        varchar entidade
        varchar entidade_id
        bigint versao
        timestamp aplicada_em
    }
```

**Restrições de banco:**

- `INGRESSO.lugar_id`: único entre ingressos válidos. É a última barreira contra venda dupla, se algo escapar da grade.
- `MUDANCA_APLICADA.mudanca_id`: chave primária, para que o gravador seja idempotente (a mesma mudança entregue duas vezes não é aplicada duas vezes).
- O gravador só atualiza `LUGAR` e `RESERVA` se a `versao` recebida for **maior** que a gravada. Mudanças antigas que chegarem atrasadas são ignoradas.

### 8.6 Sequência: reservar um lugar

```mermaid
sequenceDiagram
    autonumber
    participant A as App da Ana
    participant N as Nginx
    participant U1 as Unidade 1 (recebe)
    participant U3 as Unidade 3 (dona da partição do lugar)
    participant K as Kafka
    participant G as Gravador
    participant DB as PostgreSQL

    A->>N: POST /reservas {lugar CI-C-12-18, meia, cpf}
    N->>U1: encaminha (balanceamento)
    U1->>U1: valida token de admissão, quantidade, setor
    U1->>U3: EntryProcessor em cotas-cpf (soma ≤ 4)
    U3-->>U1: ok
    U1->>U3: EntryProcessor em cotas (meia ≤ 40%)
    U3-->>U1: ok
    U1->>U3: EntryProcessor em lugares[CI-C-12-18]
    Note over U3: executado em série na partição:<br/>DISPONIVEL → RESERVADO
    U3-->>U1: reservado (versão 2)
    U1->>U1: grava Reserva na grade (expira em 10 min)
    U1-->>N: 201 Created
    N-->>A: reserva, total e prazo

    U1-)K: mudanças: Lugar v2, Reserva v1, cotas (assíncrono)
    K-)G: consome em lotes
    G-)DB: upsert por versão (segundos depois)
```

Os passos de 1 a 12 acontecem **só em memória**. Os passos 13 a 15 acontecem depois, sem que a Ana espere por eles. Para simplificar a figura, as três partições (cota do CPF, cota de meia e lugar) aparecem na mesma unidade, mas na prática podem estar em unidades diferentes.

---

## 9. A grade de dados

### 9.1 Estruturas do Hazelcast usadas

| Estrutura | Nome | Tipo | Cópias de reserva | Por quê |
|---|---|---|---|---|
| `shows`, `setores` | `ReplicatedMap` | Replicada | Cópia inteira em cada unidade | Lidos em toda requisição, quase nunca mudam |
| `lugares` | `IMap` | Distribuída | 1 | 60.000 entradas, escrita intensa |
| `contadores`, `cotas`, `cotas-cpf` | `IMap` | Distribuída | 1 | Escrita intensa, atômica por chave |
| `reservas` | `IMap` | Distribuída | 1 | Expiram em 10 min |
| `ingressos` | `IMap` | Distribuída | 1 | Lidos pela portaria no dia do show |
| `fila` | `IMap` | Distribuída | 1 | 300.000 entradas efêmeras |
| `sequencias` | `IMap` alterado só por `EntryProcessor` | Distribuída | 1 | Posição de fila e linha de admissão, sem repetição nem buraco. O subsistema CP (`IAtomicLong`) é pago no Hazelcast 5.5: ver [decisão 1](#25-decisões-de-implementação) |

**Replicada ou distribuída?** Richards e Ford discutem os dois tipos de cache. A **replicada** é mais rápida para ler (o dado está na própria unidade), mas cada escrita é copiada para todas as unidades e o tamanho fica limitado à memória de uma unidade. A **distribuída** divide o dado entre as unidades e escala em tamanho, mas uma leitura pode precisar de um salto na rede até a unidade dona. O Plateia usa as duas: replicada para o que é pequeno e quase só lido, e distribuída para o que é grande e muito escrito.

### 9.2 Operações atômicas com `EntryProcessor`

Toda mudança disputada é feita com um `EntryProcessor`, que **roda na unidade dona da partição** e processa as operações sobre uma mesma chave **uma de cada vez**. Não há "ler, decidir e gravar" pela rede, que permitiria duas unidades decidirem ao mesmo tempo.

```java
/** Roda na partição dona do lugar. Nunca há duas execuções simultâneas para a mesma chave. */
public final class ReservarLugarProcessor implements EntryProcessor<String, Lugar, Resultado> {

    private final String reservaId;

    @Override
    public Resultado process(Map.Entry<String, Lugar> entrada) {
        Lugar lugar = entrada.getValue();
        if (lugar.estado() != EstadoLugar.DISPONIVEL) {
            return Resultado.ocupado(lugar.estado());
        }
        entrada.setValue(lugar.reservar(reservaId));   // estado RESERVADO, versão + 1
        return Resultado.ok(lugar.versao() + 1);
    }
}
```

Uma reserva de vários lugares chama o processador para cada lugar, em ordem crescente de `lugarId` (para evitar que duas reservas se bloqueiem esperando uma pela outra). Se um lugar falhar, os que já foram presos são devolvidos com o processador inverso.

### 9.3 Expiração das reservas

O Hazelcast tem validade automática para entradas de um `IMap` (TTL), mas a remoção por TTL acontece em segundo plano e **não é usada como gatilho de negócio**: ela não garante quando o lugar volta ao estoque.

Em vez disso, uma tarefa agendada em cada unidade varre, a cada 5 segundos, **só as reservas das partições de que ela é dona** (`localKeySet` com o predicado `expiraEm < agora` e `estado = ATIVA`) e, para cada uma, libera os lugares e ajusta contadores e cotas com `EntryProcessor`. Assim, cada reserva é expirada por uma única unidade, e um lugar volta ao estoque no máximo 5 segundos depois do vencimento.

### 9.4 A bomba de dados

Toda mudança na grade gera uma mensagem no tópico `plateia.mudancas` do Kafka:

```json
{
  "mudancaId": "6b1c2d3e-0000-4000-8000-00000000a001",
  "entidade": "LUGAR",
  "id": "CI-C-12-18",
  "versao": 2,
  "estado": { "estado": "RESERVADO", "reservaId": "R-8F2K1" },
  "ocorridaEm": "2026-12-12T13:00:41.207Z"
}
```

| Decisão | Escolha |
|---|---|
| Chave da mensagem | O id da entidade, para manter a ordem das mudanças de um mesmo lugar ou reserva |
| Envio | Assíncrono e em lote (`linger.ms = 20`), com `acks = all` e produtor idempotente |
| Partições do tópico | 12, para o gravador processar em paralelo |
| Retenção | 7 dias, para reconstruir o banco se necessário |

### 9.5 O gravador e o leitor

| Componente | Faz | Detalhes |
|---|---|---|
| **Gravador** | Consome `plateia.mudancas` e grava no PostgreSQL | Lotes de até 500 mudanças ou a cada 1 s. *Upsert* só se a versão for maior. Registra `mudanca_id` para ignorar repetições |
| **Leitor** | Quando o sistema sobe com a grade vazia, carrega show, setores, lugares, contadores, cotas, reservas ativas e ingressos do banco | Antes de ler, espera o gravador zerar o atraso de consumo no Kafka, para não carregar um banco desatualizado. Depois, marca a grade como **pronta**, e as unidades começam a aceitar requisições |

Richards e Ford descrevem o leitor de dados exatamente para três situações: todas as unidades caíram, a aplicação foi publicada de novo com todas as unidades reiniciadas, ou é preciso carregar dados que não estão na grade. As três se aplicam aqui.

---

## 10. Colisões, falhas e defasagem

### 10.1 Colisão: duas pessoas, o mesmo lugar

**Por que não acontece venda dupla no Plateia.** Num cache **replicado**, duas unidades podem atualizar a sua cópia local do mesmo lugar ao mesmo tempo, e as cópias só se encontram depois: é a **colisão de dados** que Richards e Ford alertam. Eles mostram que a taxa de colisão cresce com o número de unidades, com a frequência de atualização e com a latência de replicação.

O Plateia evita esse problema por projeto: o estado dos lugares fica num `IMap` **distribuído**, em que cada lugar tem uma única unidade dona, e toda mudança passa pelo `EntryProcessor` dessa unidade. Não existem duas cópias "editáveis" do mesmo lugar. A colisão vira uma simples ordem de chegada.

O preço é um salto na rede quando a requisição cai numa unidade que não é a dona, cerca de 1 ms dentro da mesma rede. É barato perto da consulta ao banco que ele substitui.

### 10.2 Queda de uma unidade

| Momento | O que acontece |
|---|---|
| A unidade 2 cai | O Hazelcast percebe em poucos segundos (*heartbeat*) |
| Promoção | As cópias de reserva das partições que a unidade 2 era dona, guardadas em outras unidades, viram as novas donas |
| Nova cópia | O Hazelcast cria novas cópias de reserva nas unidades restantes |
| Requisições em andamento na unidade 2 | Recebem erro de conexão no Nginx. O app tenta de novo (a reserva usa uma chave de idempotência enviada pelo app, então tentar de novo não duplica) |
| Mudanças ainda não enviadas ao Kafka pela unidade 2 | Ver 10.4 |

Com `backup-count: 1`, o sistema aguenta **uma** queda por vez sem perder dados da grade. Para aguentar duas quedas simultâneas, seria `backup-count: 2`, com o dobro de memória para as cópias.

### 10.3 Defasagem entre a grade e o banco

| Situação | Atraso típico do banco |
|---|---|
| Fora do pico | menos de 2 s |
| Pico de abertura | até 30 s |

Isso é aceitável porque **ninguém compra lendo o banco**. O banco serve aos relatórios da produtora, que mostram o horário da última atualização ("dados de 13h01m12s"), e à reconstrução da grade.

### 10.4 Durabilidade das vendas

A pior falha do estilo: **todas** as unidades caem juntas antes de a bomba enviar as últimas mudanças. Reservas temporárias perdidas são toleráveis: a pessoa reserva de novo. **Vendas pagas, não.** Por isso, a confirmação de pagamento tem um tratamento diferente:

| Mudança | Envio ao Kafka |
|---|---|
| Lugar reservado, reserva criada, contadores, fila | Assíncrono. A resposta ao comprador não espera |
| **Venda confirmada (pagamento)** | **Síncrono:** a unidade só responde ao webhook do provedor de pagamento depois de o Kafka confirmar o recebimento (`acks = all`) |

Se a unidade cair antes da confirmação do Kafka, o webhook não recebe 200 e o provedor de pagamento **reenvia**. O webhook é idempotente pelo `idPagamento`. Assim, uma venda paga está sempre no Kafka, e o Kafka é durável. O leitor, ao reconstruir a grade, espera o gravador consumir tudo antes de carregar.

---

## 11. ADR-006: adotar processamento em espaços para a abertura de vendas

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-09 |
| **Contexto** | Em aberturas de venda de grandes shows, a carga sobe de 200 para mais de 30.000 requisições por segundo em um minuto e volta ao normal em 30 minutos. Toda requisição de reserva disputa o mesmo pequeno conjunto de dados (60.000 lugares). O banco relacional, com bloqueio por linha, não suporta esse pico. Vender um lugar duas vezes é inaceitável, e perder uma venda paga também. |
| **Decisão** | Arquitetura baseada em espaços. Unidades de processamento idênticas com Hazelcast embutido: `IMap` distribuído com uma cópia de reserva para dados disputados, `ReplicatedMap` para dados de referência. Operações disputadas com `EntryProcessor` na partição dona. Kafka como bomba de dados, gravador e leitor de dados com PostgreSQL. Envio síncrono à bomba só para vendas confirmadas. Sala de espera virtual para limitar a entrada. |
| **Alternativas consideradas** | **Monólito com banco e bloqueio de linha:** simples, mas o banco é o gargalo exatamente no pico. **Redis como grade:** rápido e conhecido (usado no Volta), mas fica num processo separado das unidades, e as operações disputadas viram scripts Lua num servidor central. O Hazelcast embutido põe dado e lógica no mesmo processo e divide a grade automaticamente entre as unidades, que é o desenho do estilo. **Microsserviços com banco por serviço:** não resolve a disputa pelo mesmo lugar, que continua num único dono. **Só a sala de espera, com um banco grande:** ajuda, mas obriga a admitir pouca gente por minuto e torna a venda muito mais lenta. |
| **Consequências** | (+) Pico absorvido com unidades extras. Nenhuma venda dupla. Banco livre para relatórios. (−) Complexidade alta e várias peças para operar. Consistência eventual com o banco. Memória cara durante o pico. Testes de carga obrigatórios antes de cada grande abertura. Reavaliar se a plataforma passar a vender só eventos pequenos. |

---

## 12. Estrutura de repositório e pacotes

```
plateia/
├── docker-compose.yml
├── .env.exemplo
├── docker/
│   ├── Dockerfile                       (parametrizado por módulo)
│   ├── nginx/plateia.conf.template      (limite por IP vindo do .env)
│   ├── kafka/criar-topicos.sh
│   └── db/init/01_banco.sql
├── exemplos/turne-horizonte.json        (o show da seção 15, com os 60.000 lugares)
├── scripts/                             (cadastrar-show.sh, webhook.sh, disputa.py)
├── pom.xml
├── plateia-modelo/                      (records da grade e das mudanças, serializáveis)
├── plateia-unidade/
│   └── br/pucminas/plateia/unidade
│       ├── api/          FilaController, MapaController, ReservaController,
│       │                 PagamentoWebhookController, PortariaController
│       ├── fila/         ServicoFila, AdmissaoAgendada
│       ├── reserva/      ServicoReserva, ExpiracaoAgendada, CalculadoraPreco
│       ├── grade/        configuração do Hazelcast, fachada Grade, sequências, EntryProcessors
│       ├── show/         ServicoShow (cadastro, RF01)
│       ├── privacidade/  hash e cifra do CPF, HMAC
│       ├── pagamento/    ServicoPagamento
│       ├── portaria/     ServicoPortaria, AssinadorQr
│       └── bomba/        PublicadorMudancas (Kafka)
├── plateia-gravador/
│   └── br/pucminas/plateia/gravador     ConsumidorMudancas, AplicadorPorVersao (JdbcTemplate), RelatorioController
└── plateia-leitor/
    └── br/pucminas/plateia/leitor       CarregadorGrade (cliente Hazelcast), EsperaGravador
```

**Regras de dependência** (ArchUnit e Maven):

1. `plateia-unidade` **não depende** de JPA, JDBC nem do driver do PostgreSQL. Uma unidade que tente falar com o banco não compila.
2. `plateia-gravador` não depende do Hazelcast.
3. `plateia-leitor` é o único que conhece o banco **e** a grade.
4. Os três só compartilham `plateia-modelo`.

---

## 13. Ciclos de vida

### 13.1 Posição na fila

```mermaid
stateDiagram-v2
    [*] --> ANTESSALA: chegou antes da abertura
    [*] --> AGUARDANDO: chegou depois da abertura
    ANTESSALA --> AGUARDANDO: abertura (posição sorteada, RN01)
    AGUARDANDO --> ADMITIDO: chegou a vez (RN02)
    AGUARDANDO --> ENCERRADO: esgotou
    ADMITIDO --> CONCLUIDO: fez uma reserva
    ADMITIDO --> PERDEU_A_VEZ: 5 min sem reservar (RN03)
    CONCLUIDO --> [*]
    PERDEU_A_VEZ --> [*]
    ENCERRADO --> [*]
```

### 13.2 Lugar

```mermaid
stateDiagram-v2
    [*] --> DISPONIVEL: carregado pelo leitor
    DISPONIVEL --> RESERVADO: EntryProcessor da reserva
    RESERVADO --> DISPONIVEL: reserva expirou ou falhou
    RESERVADO --> VENDIDO: pagamento confirmado
    VENDIDO --> [*]
```

### 13.3 Reserva

```mermaid
stateDiagram-v2
    [*] --> ATIVA: lugares e cotas presos
    ATIVA --> PAGA: pagamento confirmado antes de expirar
    ATIVA --> EXPIRADA: 10 min sem pagamento (RN06)
    EXPIRADA --> ESTORNADA: pagamento chegou atrasado (RN12)
    PAGA --> [*]
    EXPIRADA --> [*]
    ESTORNADA --> [*]
```

---

## 14. API REST

| Método | Caminho | Descrição | Sucesso |
|---|---|---|---|
| POST | `/api/v1/shows` | Cadastra show, setores, lugares e preços (produtora, cabeçalho `X-Chave-Produtora`) | 201 |
| GET | `/api/v1/shows/{id}` | Show, setores e preços | 200 |
| PUT | `/api/v1/shows/{id}/ritmo-admissao` | `{porMinuto}`: muda o ritmo de admissão ao vivo (RN02, `X-Chave-Produtora`) | 200 |
| POST | `/api/v1/shows/{id}/fila` | Entra na sala de espera. Devolve um `tokenFila` | 201 |
| GET | `/api/v1/fila/{token}` | Posição, estimativa e aviso de esgotamento | 200 |
| GET | `/api/v1/shows/{id}/disponibilidade` | Contadores por setor (exige token admitido) | 200 |
| GET | `/api/v1/setores/{id}/lugares?fila=` | Lugares de uma fila do setor, com estado | 200 |
| POST | `/api/v1/reservas` | Reserva (cabeçalho `Idempotency-Key`) | 201 |
| GET | `/api/v1/reservas/{id}` | Detalhe e tempo restante | 200 |
| POST | `/api/v1/reservas/{id}/pagamento` | Inicia o pagamento | 202 |
| POST | `/api/v1/pagamentos/webhook` | Retorno do provedor | 200 |
| GET | `/api/v1/reservas/{id}/ingressos` | Ingressos com QR | 200 |
| POST | `/api/v1/portaria/validacoes` | `{qr}`: libera ou recusa | 200 |
| GET | `/api/v1/shows/{id}/relatorio` | Vendas por setor, **lido do banco** (servido pelo gravador, `X-Chave-Produtora`) | 200 |

As rotas do comprador depois da admissão recebem o token em `Authorization: Bearer <tokenAdmissao>` e, se ele informou um dispositivo ao entrar na fila, o mesmo valor em `X-Dispositivo`. O webhook leva a assinatura do provedor em `X-Assinatura: sha256=<hmac>`.

**Exemplo de consulta à fila**

```json
{
  "posicao": 152340,
  "pessoasAFrente": 152339,
  "estimativaMinutos": 25,
  "ingressosRestantesAproximados": 41200,
  "aviso": "PROVAVEL_ESGOTAR_ANTES",
  "mensagem": "Há mais pessoas à sua frente do que ingressos restantes. Você pode continuar na fila."
}
```

---

## 15. Exemplo completo: a abertura da venda

### 15.1 O cenário

O show fictício **"Turnê Horizonte"** acontece no **Mineirão**, em Belo Horizonte. A venda abre num sábado, **12/12/2026, às 10h**.

| Setor | Tipo | Capacidade | Inteira | Meia |
|---|---|---|---|---|
| Pista | Pista (sem lugar marcado) | 30.000 | R$ 380,00 | R$ 190,00 |
| Cadeira Inferior | Numerado | 15.000 | R$ 520,00 | R$ 260,00 |
| Cadeira Superior | Numerado | 15.000 | R$ 290,00 | R$ 145,00 |
| **Total** | | **60.000** | | |

**Cota de meia-entrada (RN10):** 40% de 60.000 = **24.000** ingressos.

### 15.2 O pico e o tamanho do ambiente

Às 10h, **300.000 pessoas** estão na antessala ou chegam nos dois primeiros minutos.

| Carga | Conta | Requisições por segundo |
|---|---|---|
| Consultas de posição na fila | 300.000 pessoas consultando a cada 10 s | 30.000 |
| Fluxo de compra dos admitidos | 100 admitidos por segundo × 8 requisições cada (mapa, lugares, reserva, pagamento...) | 800 |
| **Total no pico** | | **30.800** |

**Quantas unidades?** Supondo que uma unidade aguente **2.500 requisições por segundo** (valor a medir no teste de carga) e que se trabalhe com no máximo 70% de uso para ter folga:

`unidades = teto(30.800 / (2.500 × 0,7)) = teto(30.800 / 1.750) = teto(17,6) = 18 unidades`

Fora do pico, com cerca de 200 requisições por segundo, bastam **2 unidades**, o mínimo para ter cópia de reserva.

Repare que **97% da carga do pico é gente consultando a fila**, não comprando. É a sala de espera que protege a compra, e é a grade que permite responder a essas consultas sem tocar no banco.

### 15.3 Quanto tempo até esgotar

| Item | Conta | Resultado |
|---|---|---|
| Admitidos por minuto (RN02) | — | 6.000 |
| Compras concluídas por minuto | 6.000 × 80% de conversão | 4.800 |
| Ingressos por minuto | 4.800 × 2,5 ingressos por compra | 12.000 |
| **Tempo até esgotar** | 60.000 / 12.000 | **5 minutos** |
| Pessoas admitidas até esgotar | 5 min × 6.000 | 30.000 |

Das 300.000 pessoas, cerca de **30.000** chegam à escolha de lugares. Quem está na posição 152.340 teria de esperar 152.340 / 6.000 ≈ **25 minutos**, mas os ingressos acabam em 5. Por isso a RN04 avisa logo no início que é provável esgotar antes da vez dela. É a resposta de exemplo da seção 14.

### 15.4 Ana e Bruno disputam o mesmo lugar

Às **10h00m41s**, Ana e Bruno, admitidos quase juntos, pedem o lugar **Cadeira Inferior, setor C, fila 12, lugar 18** (`CI-C-12-18`). Ana pede o 18 junto com o 17, ao lado, para uma amiga. O Nginx manda Ana para a unidade 1 e Bruno para a unidade 7. A partição do lugar `CI-C-12-18` é da unidade 3.

| Instante | Unidade 3 (dona) | Resultado |
|---|---|---|
| 10:00:41.207 | Executa o processador da Ana: `DISPONIVEL → RESERVADO`, versão 2 (o 17 é preso na mesma reserva, na partição dele) | Ana: **201** |
| 10:00:41.208 | Executa o processador do Bruno: estado já é `RESERVADO` | Bruno: **409**, com sugestões `CI-C-12-19` e `CI-C-12-20` |

Bruno pega o 19 meio segundo depois. Nenhum dos dois esperou o banco.

### 15.5 A compra da Ana

Ana reserva **2 lugares** na Cadeira Inferior: o 18 (meia, com carteira de estudante) e o 17 (inteira, para a amiga).

| Item | Regra | Conta | Valor |
|---|---|---|---|
| Inteira | — | — | 520,00 |
| Meia | RN10 | 520,00 × 50% | 260,00 |
| Subtotal | RN11 | 520,00 + 260,00 | 780,00 |
| Taxa de conveniência | RN11 | 780,00 × 10% | 78,00 |
| **Total** | | | **858,00** |

Cotas consumidas: o CPF da Ana fica com 1 ingresso (o da amiga vai no CPF da amiga, com mais 1), e a cota de meia do show passa a ter 1 meia usada a mais (de 24.000).

Às 10h04m10s, o provedor de pagamento confirma. A unidade publica a venda no Kafka **e espera a confirmação** (seção 10.4) antes de responder 200 ao webhook. Os dois lugares vão para `VENDIDO` e os ingressos com QR code são gerados.

### 15.6 A reserva do Carlos expira

Carlos reserva **4 ingressos de pista** às 10h03m10s: 4 × 380,00 = 1.520,00, mais 152,00 de taxa, total de **1.672,00**. O pagamento dele é recusado, e ele não tenta de novo.

| Instante | O que acontece |
|---|---|
| 10:03:10 | Reserva criada, `expiraEm = 10:13:10`. Contador da pista: 4 reservados a mais. CPF de Carlos: 4 (no limite) |
| 10:13:10 | Reserva vence |
| até 10:13:15 | A varredura da unidade dona (a cada 5 s) libera: contador da pista devolve 4, CPF de Carlos volta a 0 |
| 10:13:15 | Os 4 ingressos de pista ficam disponíveis para o próximo admitido |

Se a pista já estivesse esgotada, essas 4 vagas seriam a chance de alguém da fila. Por isso o prazo de 10 minutos é curto e a varredura é frequente.

### 15.7 A cota de meia-entrada acaba

Às 10h03m55s, a compra que consumiria a meia-entrada de número **24.001** é recusada só no item de meia:

```json
{
  "type": "/erros/cota-meia-esgotada",
  "title": "Meia-entrada esgotada",
  "status": 409,
  "detail": "A cota legal de meia-entrada (24.000 ingressos, 40% da lotação) foi atingida. Os lugares continuam disponíveis como inteira."
}
```

O `EntryProcessor` da cota de meia roda na partição dona da chave do show, uma operação de cada vez. Por isso a contagem nunca passa de 24.000, mesmo com 18 unidades vendendo ao mesmo tempo.

### 15.8 Uma unidade cai às 10h02

A unidade 5 cai no meio do pico. Em cerca de 3 segundos, as cópias de reserva das partições dela, que estavam nas unidades 6 e 9, viram donas. As cerca de 40 requisições que estavam na unidade 5 recebem erro, e o app tenta de novo com a mesma `Idempotency-Key`. Nenhum lugar fica reservado duas vezes, e nenhuma venda se perde. O gerenciador de implantação sobe uma unidade nova, que entra no cluster e recebe parte das partições.

### 15.9 O banco, 30 segundos atrás

Às 10h05, o relatório da produtora mostra:

```json
{
  "show": "Turnê Horizonte",
  "dadosAte": "2026-12-12T13:04:38Z",
  "setores": [
    { "setor": "Pista",            "vendidos": 29120, "reservados": 880 },
    { "setor": "Cadeira Inferior", "vendidos": 14730, "reservados": 270 },
    { "setor": "Cadeira Superior", "vendidos": 14410, "reservados": 590 }
  ]
}
```

`dadosAte` mostra que o banco está 22 segundos atrás da grade. Às 10h06, quando o pico de compras termina, o gravador alcança a grade e o atraso cai para menos de 2 segundos.

---

## 16. Tratamento de erros

| Situação | HTTP | `title` |
|---|---|---|
| Requisição sem token de admissão válido | 403 | Aguarde a sua vez na fila |
| Grade ainda não carregada (subida) | 503 | Venda abrindo, tente em instantes (`Retry-After`) |
| Lugar já reservado ou vendido | 409 | Lugar indisponível (com sugestões) |
| Setor esgotado | 409 | Setor esgotado |
| Limite de 4 ingressos por CPF | 422 | Limite por CPF atingido |
| Cota de meia-entrada esgotada | 409 | Meia-entrada esgotada |
| Reserva expirada ao pagar | 410 | Reserva expirada |
| Pagamento confirmado depois da expiração | — | Estorno automático (RN12) |
| `Idempotency-Key` repetida | 200 ou 201 | Mesma resposta da primeira vez |
| QR inválido ou já utilizado | 200 | `liberar: false` com motivo |
| Kafka indisponível em reservas | — | Mudanças guardadas em memória na unidade (até 50.000) e reenviadas. Acima disso, novas reservas recebem 503 |
| Kafka indisponível em vendas | 503 ao webhook | O provedor reenvia (seção 10.4) |
| Limite de requisições por IP | 429 | Muitas requisições |

---

## 17. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Plateia | Tratamento |
|---|---|---|
| **Robôs de cambistas** | Programas que entram na fila com milhares de identidades | Uma posição por CPF e por dispositivo (RN05), limite por IP no Nginx, limite de 4 por CPF (RN09). Na evolução: desafio anti-robô na antessala |
| **Furar a fila** (*Broken Access Control*) | Chamar `/reservas` sem ter sido admitido | Token de admissão assinado, com validade de 5 minutos e vinculado ao CPF e ao dispositivo |
| **Falsificação de ingresso** | QR code copiado ou inventado | QR assinado (HMAC) e uso único: a portaria marca `utilizado` com `EntryProcessor` |
| **Webhook de pagamento falso** | Alguém confirma pagamento sem pagar | Assinatura do provedor e verificação do `idPagamento` na consulta ao provedor |
| **Grade exposta** | A porta do cluster Hazelcast acessível de fora | O cluster só existe na rede interna do Docker. Em produção, TLS e nome de cluster com senha |
| **Dados sensíveis (LGPD)** | CPF em 300.000 posições de fila e em milhares de reservas | Na grade e nos eventos, só o *hash* do CPF com segredo (HMAC-SHA256). O CPF em claro só vai cifrado ao banco, para conferência da meia na portaria |
| **Negação de serviço** | Inundar a consulta de posição | A consulta é barata (leitura em memória), o app tem intervalo mínimo de 10 s e o Nginx limita por IP |

---

## 18. Estratégia de testes

### 18.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | `CalculadoraPreco`, regras de cota, estimativa da fila, `EntryProcessor`s | Sem cluster |
| Grade em memória | Serviços da unidade com um cluster Hazelcast de 3 membros no mesmo processo | Testes de concorrência com várias *threads* |
| Gravador | Aplicação por versão e idempotência | PostgreSQL e Kafka com Testcontainers |
| Leitor | Carga da grade a partir do banco | Testcontainers |
| Ponta a ponta | Compose completo | Roteiro da seção 19.8 |
| Carga | Abertura simulada | Gatling ou k6 com 300.000 usuários virtuais num ambiente dedicado |
| Caos | Derrubar unidades no meio da carga | `docker compose kill` durante o teste de carga |

### 18.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | 1 inteira + 1 meia na Cadeira Inferior | subtotal 780,00, taxa 78,00, total 858,00 |
| T02 | 4 inteiras na pista | total 1.672,00 |
| T03 | 5 ingressos numa reserva | 422 |
| T04 | CPF com 3 comprados tenta reservar 2 | 422 |
| T05 | 10.000 *threads* disputando 1 lugar | exatamente 1 sucesso |
| T06 | 24.010 meias pedidas em paralelo | exatamente 24.000 aceitas |
| T07 | Reserva vence e varredura roda | lugar `DISPONIVEL` em até 5 s, contadores e cotas devolvidos |
| T08 | Pagamento confirmado 1 s depois de expirar | reserva `ESTORNADA`, lugar não vendido |
| T09 | Mesmo webhook de pagamento duas vezes | uma venda |
| T10 | Mesma `Idempotency-Key` duas vezes | uma reserva |
| T11 | Reserva de 3 lugares em que o terceiro está ocupado | os dois primeiros são devolvidos |
| T12 | Antessala com 1.000 pessoas na abertura | posições de 1 a 1.000 sem repetição, em ordem aleatória |
| T13 | Mesmo CPF em dois dispositivos | uma posição só |
| T14 | Requisição de reserva sem token de admissão | 403 |
| T15 | Pessoas à frente maiores que restantes / 2,5 | `PROVAVEL_ESGOTAR_ANTES` |
| T16 | Derrubar 1 de 3 unidades durante reservas | zero perdas, zero duplicidades |
| T17 | Mudança de versão 3 chega ao gravador antes da versão 2 | banco fica com a 3 |
| T18 | Mesma mudança entregue duas vezes ao gravador | aplicada uma vez |
| T19 | Derrubar todas as unidades e subir de novo | leitor espera o gravador, carrega a grade e as vendas pagas estão lá |
| T20 | Unidade tenta usar JDBC | não compila (Maven) |
| T21 | QR usado duas vezes na portaria | segunda vez recusada |
| T22 | Carga de 30.800 req/s com 18 unidades | p95 da reserva abaixo de 150 ms |

---

## 19. Como rodar com Docker

Seguindo o padrão da série, o Plateia sobe com **um comando**:

```bash
cp .env.exemplo .env
docker compose up --build
```

E para simular a escala da abertura:

```bash
docker compose up -d --scale unidade=6
docker compose exec nginx nginx -s reload      # o Nginx passa a enxergar as novas unidades
```

### 19.1 Contêineres e portas

| Contêiner | Imagem | Porta interna | Publicada no host | Papel no estilo |
|---|---|---|---|---|
| `nginx` | `nginx:1.27-alpine` | 80 | **8080** | Grade de mensagens |
| `unidade` (3 réplicas) | build local | 8080, 5701 | não | Unidades de processamento com a grade |
| `kafka` | `apache/kafka:3.9.0` | 9092 | não | Bomba de dados |
| `kafka-init` | `apache/kafka:3.9.0` | — | — | Cria o tópico e termina |
| `gravador` | build local | 8080 | não | Gravador de dados |
| `leitor` | build local | — | — | Leitor de dados (carrega a grade e termina) |
| `postgres` | `postgres:16-alpine` | 5432 | não | Banco |
| `hazelcast-mc` (perfil `ferramentas`) | `hazelcast/management-center:5.5.0` | 8080 | 8091 | Painel para ver partições e mapas |

### 19.2 `docker-compose.yml`

```yaml
name: plateia

x-app: &app
  restart: unless-stopped
  networks: [plateia]

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: plateia
      POSTGRES_USER: ${POSTGRES_USER}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_USER} -d plateia"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [plateia]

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
    networks: [plateia]

  kafka-init:
    image: apache/kafka:3.9.0
    depends_on:
      kafka:
        condition: service_healthy
    volumes:
      - ./docker/kafka/criar-topicos.sh:/criar-topicos.sh:ro
    entrypoint: ["/bin/sh", "/criar-topicos.sh"]
    restart: "no"
    networks: [plateia]

  gravador:
    <<: *app
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: plateia-gravador } }
    image: plateia/gravador
    environment:
      DB_URL: jdbc:postgresql://postgres:5432/plateia
      DB_USER: ${POSTGRES_USER}
      DB_PASSWORD: ${POSTGRES_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      CHAVE_PRODUTORA: ${CHAVE_PRODUTORA}
    depends_on:
      postgres: { condition: service_healthy }
      kafka-init: { condition: service_completed_successfully }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 12
      start_period: 30s

  # No database variables at all: section 12 applied to the infrastructure.
  unidade:
    <<: *app
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: plateia-unidade } }
    image: plateia/unidade
    deploy:
      replicas: 3
    environment:
      KAFKA_BOOTSTRAP: kafka:9092
      HZ_CLUSTER_NAME: ${HZ_CLUSTER_NAME}
      HZ_DESCOBERTA: multicast
      SEGREDO_HASH_CPF: ${SEGREDO_HASH_CPF}
      SEGREDO_CIFRA_CPF: ${SEGREDO_CIFRA_CPF}
      SEGREDO_QR: ${SEGREDO_QR}
      SEGREDO_ADMISSAO: ${SEGREDO_ADMISSAO}
      SEGREDO_WEBHOOK: ${SEGREDO_WEBHOOK}
      CHAVE_PRODUTORA: ${CHAVE_PRODUTORA}
      RITMO_ADMISSAO_POR_MINUTO: ${RITMO_ADMISSAO_POR_MINUTO}
      JAVA_TOOL_OPTIONS: "-XX:MaxRAMPercentage=70"
    depends_on:
      kafka-init: { condition: service_completed_successfully }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health/liveness"]
      interval: 10s
      timeout: 3s
      retries: 12
      start_period: 40s

  leitor:
    <<: *app
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: plateia-leitor } }
    image: plateia/leitor
    restart: "no"
    environment:
      DB_URL: jdbc:postgresql://postgres:5432/plateia
      DB_USER: ${POSTGRES_USER}
      DB_PASSWORD: ${POSTGRES_PASSWORD}
      KAFKA_BOOTSTRAP: kafka:9092
      HZ_CLUSTER_NAME: ${HZ_CLUSTER_NAME}
      HZ_MEMBROS: unidade:5701
    depends_on:
      postgres: { condition: service_healthy }
      gravador: { condition: service_healthy }
      unidade: { condition: service_healthy }

  nginx:
    image: nginx:1.27-alpine
    environment:
      NGINX_LIMITE_POR_IP: ${NGINX_LIMITE_POR_IP}
      NGINX_RAJADA: ${NGINX_RAJADA}
    volumes:
      - ./docker/nginx/plateia.conf.template:/etc/nginx/templates/default.conf.template:ro
    depends_on:
      unidade: { condition: service_healthy }
      gravador: { condition: service_healthy }
    ports:
      - "8080:80"
    networks: [plateia]

  hazelcast-mc:
    image: hazelcast/management-center:5.5.0
    profiles: [ferramentas]
    environment:
      MC_DEFAULT_CLUSTER: ${HZ_CLUSTER_NAME}
      MC_DEFAULT_CLUSTER_MEMBERS: unidade
    ports:
      - "8091:8080"
    networks: [plateia]

volumes:
  pg-dados:
  kafka-dados:

networks:
  plateia:
```

**Observações:**

- `deploy.replicas: 3` sobe três unidades idênticas. O Docker Compose dá a elas nomes como `plateia-unidade-1`, `-2` e `-3`, e todas respondem pelo nome `unidade` na rede interna.
- As unidades se encontram por **multicast** na rede do Docker. Em Kubernetes, troca-se pelo plugin de descoberta do Kubernetes, sem mudar o código.
- O `leitor` roda uma vez: espera as unidades estarem vivas e o gravador sem atraso, carrega a grade, marca como pronta e termina. Até lá, as unidades respondem **503 com `Retry-After`** (seção 16).
- As unidades **não têm** variáveis de banco. É a seção 12 aplicada à infraestrutura.
- `image:` dá um nome fixo a cada imagem, para o `--scale` reaproveitar a mesma imagem em vez de construir uma por réplica.
- Recriar **todas** as unidades de uma vez (por exemplo, `docker compose up --build` depois de mudar o código) apaga a grade, como na queda de todas (T19): as unidades voltam respondendo 503 até `docker compose up leitor` carregar a grade de novo.

### 19.3 `docker/Dockerfile`

```dockerfile
# syntax=docker/dockerfile:1
# One image definition for every process: docker compose picks the Maven module through MODULO (section 19.3).

# Stage 1: build with the Maven wrapper and JDK 21
FROM eclipse-temurin:21-jdk AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw && chmod +x mvnw \
    && ./mvnw -q -B -pl "${MODULO}" -am package -DskipTests \
    && cp "${MODULO}"/target/"${MODULO}"-*-exec.jar /app.jar

# Stage 2: only the JRE, with an unprivileged user
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S plateia && adduser -S plateia -G plateia
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER plateia
EXPOSE 8080 5701
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

### 19.4 `docker/nginx/plateia.conf.template`

A imagem do Nginx passa os arquivos de `/etc/nginx/templates` pelo `envsubst` na subida, então o limite por IP vem do `.env` (`NGINX_LIMITE_POR_IP` e `NGINX_RAJADA`) sem editar o arquivo.

```nginx
# The messaging grid (section 19.4). Rendered by the nginx image with envsubst, so the rate limit per IP can be
# raised for the dispute and load scripts without editing the file.
limit_req_zone $binary_remote_addr zone=por_ip:10m rate=${NGINX_LIMITE_POR_IP};
limit_req_status 429;

upstream unidades {
  server unidade:8080;        # Docker's DNS returns every replica
  keepalive 64;
}

# Reports read the database, so they go to the data writer and never compete with the sale.
upstream relatorios {
  server gravador:8080;
}

server {
  listen 80;

  location ~ ^/api/v1/shows/[^/]+/relatorio$ {
    proxy_pass http://relatorios;
  }

  location /api/ {
    limit_req zone=por_ip burst=${NGINX_RAJADA} nodelay;
    proxy_pass http://unidades;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_connect_timeout 2s;            # a killed container never answers the connection
    proxy_next_upstream error timeout;   # a fallen unit: try another one
    proxy_next_upstream_tries 2;
  }
}
```

O Nginx resolve o nome `unidade` quando sobe e recebe o endereço de todas as réplicas. Depois de um `--scale`, um `nginx -s reload` faz ele enxergar as novas. Em produção, isso é papel do balanceador da nuvem ou do *Ingress* do Kubernetes.

### 19.5 `docker/kafka/criar-topicos.sh`

```bash
#!/bin/sh
set -eu
/opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists \
  --topic plateia.mudancas --partitions 12 --replication-factor 1 \
  --config retention.ms=604800000
echo "Tópico criado."
```

### 19.6 `.env.exemplo`

```dotenv
POSTGRES_USER=plateia
POSTGRES_PASSWORD=troque-esta-senha
HZ_CLUSTER_NAME=plateia
SEGREDO_HASH_CPF=troque-este-segredo-hash
SEGREDO_CIFRA_CPF=troque-este-segredo-cifra
SEGREDO_QR=troque-este-segredo-qr
SEGREDO_ADMISSAO=troque-este-segredo-admissao
SEGREDO_WEBHOOK=troque-este-segredo-webhook
CHAVE_PRODUTORA=troque-esta-chave
# Section 19.4 asks for 20 requests per second per IP. The dispute script runs from one machine: raise it there.
NGINX_LIMITE_POR_IP=20r/s
NGINX_RAJADA=40
RITMO_ADMISSAO_POR_MINUTO=6000
```

### 19.7 Configuração do Hazelcast na unidade (trecho)

A configuração é montada em código, em `ConfiguracaoGrade`, para que os testes subam exatamente a mesma grade. O equivalente em YAML:

```yaml
hazelcast:
  cluster-name: ${HZ_CLUSTER_NAME}
  properties:
    hazelcast.heartbeat.interval.seconds: 1   # unidade caída percebida em 5 s, não nos 60 do padrão
    hazelcast.max.no.heartbeat.seconds: 5
  network:
    join:
      multicast:
        enabled: true                         # nos testes: tcp-ip com a lista de membros
  map:
    lugares:      { backup-count: 1, in-memory-format: OBJECT }
    contadores:   { backup-count: 1 }
    cotas:        { backup-count: 1 }
    cotas-cpf:    { backup-count: 1 }
    reservas:     { backup-count: 1 }
    ingressos:    { backup-count: 1 }
    pagamentos:   { backup-count: 1 }
    controle:     { backup-count: 1 }         # grade pronta, sorteio feito, ritmo de admissão
    sequencias:   { backup-count: 1 }         # no lugar do IAtomicLong do subsistema CP
    fila:         { backup-count: 1, time-to-live-seconds: 21600 }
    fila-indice:  { backup-count: 1, time-to-live-seconds: 21600 }
    idempotencia: { backup-count: 1, time-to-live-seconds: 21600 }
  replicatedmap:
    shows:   { in-memory-format: OBJECT }
    setores: { in-memory-format: OBJECT }
```

A `fila` tem validade de 6 horas só para limpeza. Nenhuma regra de negócio depende dela (ver 9.3).

### 19.8 Roteiro de teste depois de subir

Os scripts leem as chaves do `.env`. Exemplos com Git Bash ou um terminal Linux/macOS; `disputa.py` usa só a biblioteca padrão do Python 3.

```bash
# 1. tudo de pé? (o leitor deve aparecer como "exited (0)")
docker compose ps -a

# 2. cadastrar o show de exemplo, com a abertura daqui a 60 segundos
./scripts/cadastrar-show.sh 60

# 3. entrar na fila (fica na antessala até a abertura) e acompanhar a posição
curl -X POST localhost:8080/api/v1/shows/turne-horizonte/fila -H "Content-Type: application/json" \
  -d '{"cpf":"529.982.247-25","dispositivo":"celular-ana"}'
curl localhost:8080/api/v1/fila/<tokenFila>          # depois da abertura: "ADMITIDO" e o tokenAdmissao

# 4. reservar quando admitido (o CPF precisa ter dígitos verificadores válidos)
curl -X POST localhost:8080/api/v1/reservas -H "Idempotency-Key: $(uuidgen)" -H "Authorization: Bearer <tokenAdmissao>" \
  -H "X-Dispositivo: celular-ana" -H "Content-Type: application/json" \
  -d '{"setorId":"CI","itens":[{"lugarId":"CI-C-12-18","tipo":"MEIA","cpf":"529.982.247-25"},{"lugarId":"CI-C-12-17","tipo":"INTEIRA","cpf":"111.444.777-35"}]}'
# → total 858.00

# 5. pagar: inicia o pagamento e manda o webhook assinado do provedor
curl -X POST localhost:8080/api/v1/reservas/<reservaId>/pagamento      # → idPagamento
./scripts/webhook.sh <reservaId> <idPagamento>                          # → VENDIDA, com os ingressos
curl localhost:8080/api/v1/reservas/<reservaId>/ingressos               # → QR de cada ingresso
curl -X POST localhost:8080/api/v1/portaria/validacoes -H "Content-Type: application/json" -d '{"qr":"<qr>"}'

# 6. disputa: 200 pessoas admitidas pela fila pedem o mesmo lugar ao mesmo tempo
#    (de uma máquina só, suba antes o limite por IP: NGINX_LIMITE_POR_IP=5000r/s e NGINX_RAJADA=2000 no .env)
docker compose up -d nginx
python scripts/disputa.py CI-C-12-19 200      # → 1 sucesso, 199 respostas 409 com sugestões

# 7. escala e queda de uma unidade no meio da disputa
docker compose up -d --scale unidade=5 --no-recreate && docker compose exec nginx nginx -s reload
(sleep 5; docker kill plateia-unidade-3) & python scripts/disputa.py CI-C-12-20 200   # continua: 1 sucesso

# 8. banco atrás da grade (servido pelo gravador, com a chave da produtora)
curl localhost:8080/api/v1/shows/turne-horizonte/relatorio -H "X-Chave-Produtora: <CHAVE_PRODUTORA>"   # veja "dadosAte"

# 9. queda de todas as unidades (T19): a grade volta do banco, com as vendas pagas
docker compose kill unidade                   # derruba todas as réplicas
docker compose up -d unidade                  # voltam respondendo 503
docker compose up leitor                      # espera o gravador, carrega a grade e termina
docker compose exec nginx nginx -s reload

# 10. painel do Hazelcast
docker compose --profile ferramentas up -d hazelcast-mc        # http://localhost:8091
```

### 19.9 Testes de integração

O gravador e o leitor usam **Testcontainers** com `postgres:16-alpine` e `apache/kafka:3.9.0`. As unidades são testadas com um cluster Hazelcast de 3 membros no próprio processo de teste, o que permite testar partições, cópias e queda de membro sem contêineres. O leitor sobe um membro Hazelcast no processo e se conecta a ele como cliente, como faz no Compose.

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Compose com Postgres, Kafka e unidade vazia em 3 réplicas formando cluster | Painel do Hazelcast mostra 3 membros |
| 2 | Modelo da grade e `EntryProcessor`s de lugar, cotas e contadores | T05 e T06 verdes |
| 3 | Reserva, preço e expiração | T01–T04, T07, T10, T11 verdes |
| 4 | Bomba de dados e gravador | T17 e T18 verdes |
| 5 | Leitor e marcação de grade pronta | T19 verde |
| 6 | Pagamento com envio síncrono à bomba | T08 e T09 verdes |
| 7 | Sala de espera e admissão | T12–T15 verdes |
| 8 | Ingressos e portaria | T21 verde |
| 9 | Nginx, escala e queda | T16 verde |
| 10 | Teste de carga num ambiente dedicado | T22 verde e a capacidade por unidade medida, para corrigir a conta da seção 15.2 |

---

## 21. Evolução nas próximas unidades

| Unidade / estilo | Como o Plateia evolui |
|---|---|
| **U1: orquestração** | O pós-venda (emissão de nota fiscal, envio do ingresso, seguro de cancelamento) conduzido por um orquestrador |
| **U1: microsserviços** | Separar o catálogo de shows, o pós-venda e os relatórios em serviços próprios. A venda continua em espaços: é a única parte que precisa |
| **U2: DDD** | Contextos de Inventário, Venda e Acesso (portaria). `Dinheiro`, `Cpf` e `Lugar` como *value objects* |
| **U3: APIs** | WebSocket ou *Server-Sent Events* para a posição da fila, em vez de consulta a cada 10 s. Isso cortaria a maior parte da carga do pico (seção 15.2) |
| **U4: CNCF** | Kubernetes com autoescalonamento das unidades por uso de CPU e por tamanho da fila, programado para subir antes do horário de abertura |

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Unidade de processamento | Cópia da aplicação que contém a lógica e uma parte da grade de dados |
| Grade de dados (*data grid*) | Dados mantidos em memória e espalhados entre as unidades |
| Grade de mensagens (*messaging grid*) | Componente que recebe requisições e distribui entre as unidades |
| Bomba de dados (*data pump*) | Canal assíncrono que leva mudanças da grade ao banco |
| Gravador de dados (*data writer*) | Componente que aplica as mudanças da bomba no banco |
| Leitor de dados (*data reader*) | Componente que carrega a grade a partir do banco |
| Partição | Fatia de um mapa distribuído, com uma unidade dona e cópias de reserva |
| Cópia de reserva (*backup*) | Cópia de uma partição em outra unidade, para sobreviver a falhas |
| `EntryProcessor` | Operação do Hazelcast executada na unidade dona da chave, sem concorrência para aquela chave |
| Cache replicado | Cópia inteira dos dados em cada unidade |
| Cache distribuído | Dados divididos entre as unidades, cada pedaço com um dono |
| Colisão de dados | Duas unidades alterando cópias do mesmo dado ao mesmo tempo |
| Sala de espera virtual | Fila que controla quantas pessoas chegam ao fluxo de compra por minuto |
| Taxa de conveniência | Taxa cobrada pela plataforma sobre o valor dos ingressos |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo baseado em espaços: unidades de processamento, *virtualized middleware*, bombas, gravadores e leitores de dados, colisões de dados, caches replicados e distribuídos, e o exemplo de venda de ingressos).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1.
- GORTON, I. *Foundations of Scalable Systems*, capítulo 1 (escalabilidade e os seus limites).

**Documentação e legislação**

- Hazelcast, documentação da plataforma: https://docs.hazelcast.com/hazelcast/latest/
- Hazelcast, *Entry Processor*: https://docs.hazelcast.com/hazelcast/latest/computing/entry-processor
- Apache Kafka, documentação: https://kafka.apache.org/documentation/
- Nginx, balanceamento de carga: https://nginx.org/en/docs/http/load_balancing.html
- Docker Compose, especificação: https://docs.docker.com/reference/compose-file/
- Lei nº 12.933/2013 (meia-entrada): https://www.planalto.gov.br/ccivil_03/_ato2011-2014/2013/lei/l12933.htm
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 24. Como rodar

**Requisitos:** JDK 21 e Docker (Docker Desktop no Windows). O Maven vem pelo `mvnw`.

```bash
# todos os testes: grade com 3 membros no processo, gravador e leitor com Testcontainers, regras da seção 12
./mvnw verify

# o sistema inteiro
cp .env.exemplo .env
docker compose up --build -d
```

**Swagger:** com o Compose de pé, `http://localhost:8080/swagger-ui/index.html`, pelo Nginx. O seletor do topo troca entre a venda (unidades) e o relatório (gravador). No **Authorize**: `produtora` recebe a `CHAVE_PRODUTORA`; `admissao` recebe o `tokenAdmissao` que a fila devolve quando a pessoa é admitida (e as rotas pedem o mesmo `X-Dispositivo` usado ao entrar na fila); `provedor` recebe `sha256=<HMAC-SHA256 do corpo exato com o SEGREDO_WEBHOOK>`, que o `scripts/webhook.sh` calcula.

Depois de subir, o roteiro da [seção 19.8](#198-roteiro-de-teste-depois-de-subir) exercita a fila, a compra, a disputa, a queda de uma e de todas as unidades e o relatório.

**O que os testes cobrem**

| Casos | Onde | Como |
|---|---|---|
| T01, T02 | `CalculadoraPrecoTest` | Unitário |
| T03, T04, T07, T10, T11, T14 | `ReservaTest` | Cluster de 3 membros, chamadas espalhadas entre as unidades. Também: a disputa da Ana e do Bruno com sugestões, a reserva do Carlos que expira, meia esgotada, pista esgotada e "uma admissão, uma reserva" |
| T05, T06 | `ConcorrenciaTest` | 10.000 e 24.010 *threads* virtuais nas 3 unidades |
| T08, T09, T21 | `PagamentoTest` | Venda síncrona na bomba, webhook repetido, pagamento atrasado, numeração da pista, Kafka fora na venda, QR inventado |
| T12, T13, T15 | `FilaTest` | Antessala de 1.000 pessoas, ritmo de admissão, perda da vez, fila encerrada |
| T16 | `QuedaDeUnidadeTest` | Um dos 3 membros é derrubado (`terminate`) no meio de 300 reservas |
| T17, T18 | `GravadorTest` | PostgreSQL e Kafka em Testcontainers, com o consumo em lote e o relatório |
| T19 | `CarregadorGradeTest` e roteiro 19.8, passo 9 | Carga derivando contadores e cotas; no Compose, a venda paga volta depois da queda de todas as unidades |
| T20 | `maven-enforcer-plugin` e `ArquiteturaTest` | Driver do PostgreSQL, JPA ou Spring JDBC na unidade quebram o build; `java.sql` no código da unidade quebra o ArchUnit |
| T22 | — | Não feito: exige o ambiente de carga dedicado da etapa 10 |

**Resultados no Compose** (notebook com Docker Desktop, 3 a 5 unidades):

| Passo | Resultado |
|---|---|
| Cadastro do show com 60.000 ingressos | ~6 s, com os 30.000 lugares numerados enviados à bomba antes de entrarem na grade |
| Disputa de 200 pessoas pelo `CI-C-12-19` | 1 × 201 e 199 × 409, sugestões `CI-C-12-20` e `CI-C-12-21` |
| A mesma disputa com 5 unidades e `plateia-unidade-3` derrubada no meio | 1 × 201 e 199 × 409 |
| Todas as unidades derrubadas e o leitor rodado de novo | 503 até o leitor terminar; depois, a venda paga da Ana, os ingressos e a reserva ativa da disputa estavam na grade |
| Kafka parado | Reserva aceita (201) com as mudanças guardadas na unidade; webhook da venda com 503; com o Kafka de volta, o reenvio do webhook concluiu a venda e o banco recebeu a reserva e a venda |

---

## 25. Decisões de implementação

Onde a implementação difere do texto acima, ou onde ele era omisso.

**Grade de dados**

1. **Sem subsistema CP.** No Hazelcast 5.5 de código aberto, o subsistema CP é pago, inclusive o `IAtomicLong` sem consenso: a chamada falha com *"CP subsystem is a licensed feature"*. A sequência da fila e a linha de admissão ficam num `IMap` chamado `sequencias`, alteradas só por um `EntryProcessor` na partição dona, com uma cópia de reserva. A atomicidade por chave é a mesma do resto da grade; o que se perde é o consenso entre 3 membros, que aguentaria duas quedas ao mesmo tempo. `HZ_CP_MEMBROS` saiu do Compose.
2. **Sem senha de cluster.** A edição aberta não autentica membros (é recurso pago de segurança). O cluster tem só nome (`HZ_CLUSTER_NAME`) e existe apenas na rede interna do Docker, como a seção 17 prevê para o MVP. `HZ_CLUSTER_PASSWORD` saiu do Compose.
3. **Queda percebida em 5 s.** O padrão do Hazelcast declara um membro morto depois de 60 s sem *heartbeat*; durante esse tempo, as operações nas partições dele ficam esperando. Com *heartbeat* a cada 1 s e limite de 5 s, a promoção das cópias acontece em poucos segundos, como na seção 15.8. O Nginx tem `proxy_connect_timeout 2s` pelo mesmo motivo: um contêiner morto nunca responde à conexão.
4. **`ReplicatedMap` é assíncrono.** Um show cadastrado numa unidade aparece nas outras alguns milissegundos depois. Na operação real isso não importa (o cadastro é feito dias antes); os testes esperam a replicação.
5. **Lugares por blocos.** Cada setor numerado descreve os lugares por blocos (`nome`, `filas`, `lugaresPorFila`), e o id é `setor-bloco-fila-número` (`CI-C-12-18`, fila `C-12`). Assim, os lugares de uma fila e as sugestões são calculados, e não buscados com consultas na grade.
6. **Admissão preguiçosa.** A cada segundo, só a unidade dona da partição da chave do show avança a linha de admissão (100 posições por segundo) e faz o sorteio da antessala; se ela cair, a nova dona assume no tique seguinte, sem eleição. A passagem de `AGUARDANDO` para `ADMITIDO`, com a janela de 5 minutos, acontece quando a pessoa consulta a posição, para não reescrever 300.000 entradas por segundo. Quem chega no instante da abertura, enquanto o sorteio roda, entra no fim da fila por ordem de chegada.
7. **Uma admissão, uma reserva.** Antes de prender os lugares, a reserva troca a posição de `ADMITIDO` para `CONCLUIDO`, numa operação atômica. Se a reserva falhar (lugar ocupado, cota), a admissão é devolvida e a pessoa tenta outro lugar dentro da mesma janela. Duas requisições com o mesmo token não reservam duas vezes.
8. **Ritmo ao vivo.** RN02 ganhou a rota `PUT /api/v1/shows/{id}/ritmo-admissao`, com a chave da produtora. O valor fica na grade e todas as unidades o veem em até 2 s.
9. **Sugestões.** Os lugares livres mais próximos da mesma fila; no empate, o da direita (é o que dá `CI-C-12-19` e `CI-C-12-20` para o Bruno na seção 15.4).

**Bomba de dados, gravador e leitor**

10. **Só cinco entidades na bomba.** A bomba leva `SHOW`, `SETOR`, `LUGAR`, `RESERVA` e `INGRESSO`, sempre com o estado inteiro. Contadores e cotas não têm tabela: o leitor os recalcula a partir dos lugares, das reservas e dos itens, que é exatamente o que eles resumem.
11. **Sem chave estrangeira entre entidades.** O Kafka só garante ordem por chave, e cada entidade tem a sua; um ingresso pode chegar antes do lugar de pista que ele usa. Só `item_reserva → reserva` tem chave estrangeira, porque os itens chegam na mesma mensagem da reserva. A barreira contra venda dupla é o índice único de `ingresso.lugar_id`; uma mudança recusada pelo banco é registrada no log sem travar o lote (um *savepoint* por mudança).
12. **`JdbcTemplate` em vez de JPA no gravador.** O *upsert* só quando a versão é maior é um `INSERT ... ON CONFLICT ... WHERE versao < EXCLUDED.versao`, mais claro em SQL do que num repositório.
13. **Lugar órfão.** Se todas as unidades caírem, um lugar pode ter chegado ao banco como `RESERVADO` sem que a reserva tenha chegado (eram mensagens diferentes, e as reservas são assíncronas). O leitor devolve esse lugar ao estoque, subindo a versão.
14. **Leitor idempotente.** Se a grade já está pronta, o leitor termina sem carregar nada: rodá-lo de novo com as unidades vivas não sobrescreve a venda em andamento.
15. **Relatório no gravador.** A unidade não pode tocar no banco, e a seção 8.1 põe os relatórios fora dela. O gravador, que já tem o banco, serve `GET /api/v1/shows/{id}/relatorio`, e o Nginx encaminha só essa rota para ele. `dadosAte` é a `ocorridaEm` mais recente aplicada.
16. **Fila da bomba na unidade.** As mudanças assíncronas vão para uma fila em memória esvaziada por uma *thread* própria, então uma requisição nunca espera o Kafka. Com 50.000 mudanças pendentes, novas reservas recebem 503. A venda é enviada direto, com até 10 s de espera, e responde 503 ao provedor se o Kafka não confirmar.

**Pagamento, segurança e API**

17. **Segredos a mais.** `SEGREDO_CIFRA_CPF` (AES-256-GCM: a unidade cifra o CPF, que chega ao banco sem que o gravador o leia), `SEGREDO_ADMISSAO` (token de admissão), `SEGREDO_WEBHOOK` (assinatura do provedor) e `CHAVE_PRODUTORA` (cadastro, ritmo e relatório).
18. **Webhook.** O corpo é `{"idPagamento", "reservaId", "status": "CONFIRMADO" | "RECUSADO"}` e a assinatura é o HMAC-SHA256 do corpo. O `idPagamento` precisa ter sido criado por `POST /reservas/{id}/pagamento` para aquela reserva: é a "consulta ao provedor" do pagamento simulado. Um pagamento recusado não mexe na reserva, que segue até o prazo. Um segundo pagamento de uma reserva já paga é estornado.
19. **Venda que caiu no meio.** Se a unidade cair depois de marcar a reserva como paga e antes de o Kafka confirmar, o reenvio do webhook conclui a venda (ou, se ela já estava completa, só a reenvia, de forma síncrona). O gravador ignora as versões repetidas.
20. **Pista.** A reserva de pista tem itens sem `lugarId`. Os lugares `PISTA-000001` em diante nascem na venda, numerados pelo contador de vendidos do setor.
21. **CPF validado.** O CPF precisa ter os dígitos verificadores corretos (422 caso contrário), antes de virar *hash*.
22. **Limite por IP configurável.** O Nginx usa um *template* com `NGINX_LIMITE_POR_IP` e `NGINX_RAJADA`. O padrão é o da seção 19.4 (20 por segundo, rajada de 40); a disputa de 200 pessoas de uma máquina só precisa de um limite maior.
23. **Correção do roteiro.** `docker compose kill unidade` derruba **todas** as réplicas, e não uma. Para derrubar uma só, `docker kill plateia-unidade-3`; o comando original virou o passo da queda de todas (T19).

