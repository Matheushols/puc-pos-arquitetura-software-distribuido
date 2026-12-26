# Pulso: gestão de redes de academias (backend baseado em serviços)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em serviços**
> Quarto backend da série do curso. O domínio segue os sistemas de gestão de academias que já existem no mercado, como Tecnofit e EVO: matrículas, planos, grade de aulas, catraca e cobrança recorrente num lugar só. O nome "Pulso", as unidades e os alunos deste documento são fictícios.

**Status:** implementado. As nove etapas do [plano](#20-plano-de-implementação) estão concluídas, com 125 testes verdes e os casos T01 a T32 cobertos. As regras de posse do banco são verificadas pelo próprio PostgreSQL e as camadas de cada serviço pelo ArchUnit. Para rodar, veja [Como rodar](#24-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#25-decisões-de-implementação).

---

## English

**Pulso** is a management system for gym chains. It covers memberships and plans, group classes with waiting lists, turnstile access and recurring billing. Members with overdue payments are blocked and unblocked automatically.

**Tech stack:** Java 21, Spring Boot 3.5, Spring Cloud Gateway, PostgreSQL 16, Flyway, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Four domain services** (memberships, classes, access and billing) that share one PostgreSQL database.
- **Data ownership enforced by the database:** each service writes only to its own schema and reads the others through views.
- **Turnstile that works offline,** using a local list of allowed members.
- **Billing rules:** late fees, interest, plan freezes and early cancellation penalties.
- **Independent scaling:** the access service, the most critical one, runs with two instances.
- **125 automated tests,** including a month in the life of a member from end to end.

Payments are reported by a simulated gateway.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify                 # all tests
docker compose up --build     # all services, on http://localhost:8080
```

The API documentation is at `http://localhost:8080/swagger-ui.html`. Click *Authorize* and use the local key `chave-painel-local`.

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
7. [Arquitetura baseada em serviços](#7-arquitetura-baseada-em-serviços)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [O banco compartilhado](#9-o-banco-compartilhado)
10. [Comunicação entre serviços](#10-comunicação-entre-serviços)
11. [ADR-004: adotar serviços de domínio com banco compartilhado](#11-adr-004-adotar-serviços-de-domínio-com-banco-compartilhado)
12. [Estrutura de repositório e pacotes](#12-estrutura-de-repositório-e-pacotes)
13. [Ciclos de vida](#13-ciclos-de-vida)
14. [API REST](#14-api-rest)
15. [Exemplo completo: um mês de uma aluna](#15-exemplo-completo-um-mês-de-uma-aluna)
16. [Tratamento de erros](#16-tratamento-de-erros)
17. [Segurança](#17-segurança)
18. [Estratégia de testes](#18-estratégia-de-testes)
19. [Stack, implantação e configuração](#19-stack-implantação-e-configuração)
20. [Plano de implementação](#20-plano-de-implementação)
21. [Evolução nas próximas unidades](#21-evolução-nas-próximas-unidades)
22. [Glossário](#22-glossário)
23. [Referências](#23-referências)
24. [Como rodar](#24-como-rodar)
25. [Decisões de implementação](#25-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma rede de academias com algumas unidades precisa controlar quatro coisas que mudam todos os dias:

- quem está matriculado e em que plano;
- a grade de aulas coletivas, que lota e tem fila de espera;
- quem pode passar pela catraca agora;
- quem está pagando em dia.

Quando cada área fica numa planilha ou num sistema diferente, a catraca libera quem está devendo, a recepção não sabe se o aluno congelou o plano e a aula de spinning tem vaga sobrando porque ninguém avisou a fila.

### 1.2 Proposta

O **Pulso** junta as quatro áreas numa plataforma: o aluno reserva aulas pelo app, a recepção matricula e congela planos, a catraca pergunta ao sistema se pode liberar, e o financeiro cobra as mensalidades e bloqueia ou desbloqueia o acesso automaticamente.

### 1.3 O que vem do mercado

| Funcionalidade comum em sistemas de academia | No Pulso (MVP) |
|---|---|
| Planos com fidelidade, por unidade ou para a rede | Sim |
| Congelamento de plano (viagem, lesão) | Sim |
| Cancelamento com multa de fidelidade | Sim |
| Reserva de aulas com limite de vagas e fila de espera | Sim |
| Penalidade para quem reserva e não aparece | Sim |
| Catraca integrada que bloqueia inadimplentes | Sim |
| Plano com horário restrito (fora do pico) | Sim |
| Cobrança recorrente com multa e juros por atraso | Sim, com pagamento informado por API (gateway simulado) |
| Catraca que funciona mesmo sem conexão com o sistema | Sim, com lista local de liberados |
| Treino individual, avaliação física, loja | Não |
| Integração com agregadores de academias (diárias avulsas) | Não (ver [seção 21](#21-evolução-nas-próximas-unidades)) |

---

## 2. Atores

| Ator | Usa | Responsabilidades |
|---|---|---|
| **Aluno** | App | Consulta a grade, reserva e cancela aulas, vê as mensalidades |
| **Recepção** | Painel web | Matricula, congela, cancela, cadastra a grade de aulas |
| **Financeiro** | Painel web | Acompanha inadimplência, registra pagamentos manuais |
| **Catraca** | Equipamento na unidade | Pergunta se um aluno pode entrar e registra a passagem |
| **Gateway de pagamento** (simulado) | Webhook | Avisa quando uma mensalidade foi paga |
| **Agendador** | Interno | Gera mensalidades, aplica bloqueios, encerra congelamentos, fecha aulas |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Quatro serviços de domínio: **Matrículas**, **Aulas**, **Acesso** e **Financeiro**
- Uma API de entrada (*gateway*) para o app, o painel e as catracas
- Um banco de dados compartilhado, dividido por esquemas, com dono definido para cada tabela
- Lista local de liberados na catraca, para funcionar sem conexão

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Login de verdade (OAuth, biometria) | Mantém o foco no estilo | Evolução de segurança. O MVP usa chave por cliente da API |
| Gateway de pagamento real | Credenciais e contrato | O webhook já tem o formato. Basta trocar a origem |
| Notificações push e e-mail | Pedem eventos | Unidade 1, estilo baseado em eventos |
| Treinos, avaliações e loja | Outros domínios | Serviços novos, se o produto crescer |

---

## 4. Requisitos funcionais

| ID | Requisito | Serviço | Prioridade |
|---|---|---|---|
| RF01 | Cadastrar unidades e planos | Matrículas | M |
| RF02 | Cadastrar aluno e criar matrícula num plano | Matrículas | M |
| RF03 | Congelar e descongelar matrícula | Matrículas | M |
| RF04 | Cancelar matrícula, com cálculo da multa de fidelidade | Matrículas | M |
| RF05 | Cadastrar modalidades e a grade semanal de aulas por unidade | Aulas | M |
| RF06 | Listar aulas disponíveis para reserva | Aulas | M |
| RF07 | Reservar vaga ou entrar na fila de espera | Aulas | M |
| RF08 | Cancelar reserva, com promoção automática da fila | Aulas | M |
| RF09 | Registrar presença e faltas (*no-show*) | Aulas | M |
| RF10 | Responder à catraca se o aluno pode entrar | Acesso | M |
| RF11 | Fornecer a lista de liberados para o modo sem conexão da catraca | Acesso | M |
| RF12 | Gerar as mensalidades de cada matrícula | Financeiro | M |
| RF13 | Receber a confirmação de pagamento (webhook) e registrar pagamento manual | Financeiro | M |
| RF14 | Bloquear e desbloquear por inadimplência | Financeiro | M |
| RF15 | Relatório de inadimplentes que frequentaram a academia no período | Financeiro (leitura cruzada) | S |

---

## 5. Regras de negócio

Cada regra pertence a **um** serviço. Isso é o que dá sentido à divisão: quando a regra muda, só o serviço dono muda.

### Matrículas

- **RN01: planos.** Cada plano tem valor mensal, meses de fidelidade, abrangência (`UNIDADE` ou `REDE`) e faixa de horário (`LIVRE` ou `FORA_DO_PICO`, das 6h às 17h, de segunda a sexta).

  | Plano | Mensal | Fidelidade | Abrangência | Horário |
  |---|---|---|---|---|
  | Mensal Unidade | 129,90 | — | Unidade | Livre |
  | Trimestral Rede | 119,90 | 3 meses | Rede | Livre |
  | Anual Rede | 99,90 | 12 meses | Rede | Livre |
  | Fora do Pico | 79,90 | — | Unidade | Fora do pico |

- **RN02: uma matrícula ativa por aluno.** Um aluno não pode ter duas matrículas `ATIVA` ou `CONGELADA` ao mesmo tempo. Para trocar de plano, a matrícula atual é encerrada e outra é criada.
- **RN03: dia de vencimento.** O vencimento mensal é o dia do mês em que a matrícula foi criada. Matrículas criadas nos dias 29, 30 ou 31 vencem no dia 28.
- **RN04: congelamento.** De 7 a 30 dias por ano de matrícula, numa ou mais vezes, só para matrícula em dia. Durante o congelamento, o acesso e as reservas ficam suspensos, e os vencimentos e o fim da fidelidade são empurrados pelos dias congelados.
- **RN05: multa de cancelamento.** Cancelar dentro da fidelidade custa **20% das mensalidades que faltam para completar a fidelidade**. Fora da fidelidade, ou em plano sem fidelidade, não há multa. Mensalidades vencidas e não pagas continuam devidas.

### Aulas

- **RN06: janela de reserva.** A reserva abre 48 horas antes do início da aula e fecha no início.
- **RN07: quem pode reservar.** Só aluno com matrícula `ATIVA` e liberado no financeiro. Plano de unidade só reserva aulas da própria unidade. Plano fora do pico só reserva aulas que começam dentro do horário do plano.
- **RN08: vagas e fila.** Cada aula tem capacidade. Lotada, o aluno entra na **fila de espera**, de no máximo 10 pessoas, por ordem de chegada. Um aluno só tem uma reserva por aula.
- **RN09: cancelamento.** Sem penalidade até 2 horas antes do início. Depois disso, o cancelamento conta como falta.
- **RN10: promoção da fila.** Quando uma vaga abre até 30 minutos antes do início, o primeiro da fila recebe a vaga automaticamente. Depois disso, a vaga fica livre para quem chegar.
- **RN11: penalidade por falta.** Três faltas (*no-show* ou cancelamento tardio) em 30 dias bloqueiam novas reservas por 7 dias. O acesso à academia não é afetado.

### Acesso

- **RN12: decisão da catraca**, avaliada nesta ordem, parando no primeiro motivo de bloqueio:
  1. o aluno tem matrícula `ATIVA` (não pode estar congelada, cancelada nem encerrada);
  2. a unidade da catraca é permitida pelo plano;
  3. o horário atual está dentro da faixa do plano;
  4. o aluno não está bloqueado por inadimplência;
  5. a última entrada liberada foi há mais de 2 minutos (antipassagem dupla).
- **RN13: tempo de resposta.** A catraca espera no máximo 1 segundo. Sem resposta, ela usa a lista local (RN14).
- **RN14: modo sem conexão.** A cada 5 minutos, a catraca baixa a lista de alunos liberados para aquela unidade e horário. Sem conexão, ela decide pela lista. As passagens ficam guardadas e são enviadas quando a conexão volta.
- **RN15: registro.** Toda tentativa de passagem é registrada com aluno, catraca, data e hora, decisão, motivo e se foi decidida *online* ou pela lista local.

### Financeiro

- **RN16: geração de mensalidades.** Ao criar a matrícula, a primeira mensalidade é gerada já paga (pagamento no balcão ou no cartão na adesão). As seguintes são geradas pelo agendador 10 dias antes do vencimento.
- **RN17: vencimento em dia não útil.** Se o vencimento cair em sábado, domingo ou feriado nacional, o atraso só começa a contar no dia útil seguinte.
- **RN18: multa e juros.** Pagamento depois do vencimento: **multa de 2%** sobre a mensalidade e **juros de 1% ao mês, proporcionais aos dias de atraso** (`valor × 0,01 × dias / 30`). Cada parcela é arredondada para 2 casas.
- **RN19: bloqueio.** Há 5 dias de tolerância. A partir do **6º dia de atraso** de qualquer mensalidade, o aluno é bloqueado no acesso e nas reservas.
- **RN20: desbloqueio.** Quando a última mensalidade em atraso é paga, o bloqueio cai na hora, e a próxima pergunta da catraca já recebe a liberação.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Disponibilidade: serviço de Aulas fora do ar**

| Parte | Valor |
|---|---|
| Fonte | Falha no serviço de Aulas |
| Estímulo | O serviço para de responder às 7h de uma segunda-feira |
| Artefato | Acesso, Matrículas e Financeiro |
| Ambiente | Horário de pico |
| Resposta | As catracas continuam liberando e bloqueando normalmente. Só as reservas ficam indisponíveis |
| Medida | Zero passagens negadas ou liberadas por engano por causa da falha |

**Implantabilidade: mudança na regra de cobrança**

| Parte | Valor |
|---|---|
| Fonte | Diretoria |
| Estímulo | Mudar a tolerância de bloqueio de 5 para 3 dias |
| Artefato | Serviço Financeiro |
| Ambiente | Horário comercial |
| Resposta | Só o Financeiro é alterado, testado e publicado |
| Medida | Nenhum outro serviço é publicado de novo e as catracas não param |

**Desempenho: pergunta da catraca**

| Parte | Valor |
|---|---|
| Fonte | Catraca |
| Estímulo | Aluno aproxima a carteirinha |
| Artefato | Serviço de Acesso |
| Ambiente | Pico, com 300 passagens por minuto na rede |
| Resposta | Decisão de liberar ou bloquear, com motivo |
| Medida | p95 abaixo de 200 ms |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Consistência | Dentro de um serviço, transações ACID. Entre serviços, a situação de bloqueio chega ao Acesso em no máximo 1 segundo, porque é lida do mesmo banco |
| Testabilidade | Cada serviço tem a sua própria suíte de testes e roda sozinho com um banco local |
| Conformidade arquitetural | Cada serviço só escreve no seu esquema. Isso é garantido por permissões do banco, não só por convenção |
| Privacidade (LGPD) | CPF e telefone só aparecem para a recepção e o financeiro. A catraca recebe só o identificador e o primeiro nome do aluno |

---

## 7. Arquitetura baseada em serviços

### 7.1 O estilo

O estilo **baseado em serviços** (*service-based architecture*) é, segundo Richards e Ford, uma variação pragmática dos estilos distribuídos. A topologia básica tem três partes:

- **Interface de usuário** (aqui, o app, o painel e as catracas), que acessa os serviços normalmente por uma camada de API;
- **Serviços de domínio remotos e de grão grosso**, em geral de 4 a 12, cada um publicado separadamente e cobrindo uma área inteira do negócio;
- **Um banco de dados compartilhado** por todos os serviços, ou poucos bancos.

As diferenças para microsserviços são o tamanho dos serviços (poucos e grandes, não muitos e pequenos) e o banco (compartilhado, não um por serviço). Isso preserva a coisa mais difícil de perder num sistema distribuído: **transações ACID e consultas com junção entre áreas**.

### 7.2 Os serviços do Pulso

| Serviço | Área de negócio | Escreve em | Lê de outros (só por visões) |
|---|---|---|---|
| **Matrículas** | Alunos, planos, matrículas, congelamentos, cancelamentos | `comum`, `matriculas` | `financeiro.vw_aluno_em_dia` (para congelar só quem está em dia) |
| **Aulas** | Modalidades, grade, reservas, fila, faltas | `aulas` | `matriculas.vw_matricula_vigente`, `financeiro.vw_bloqueio` |
| **Acesso** | Catracas, decisões, passagens, lista local | `acesso` | `acesso.vw_situacao_acesso` (junta matrícula, plano e bloqueio) |
| **Financeiro** | Mensalidades, pagamentos, multa, juros, bloqueios | `financeiro` | `matriculas.vw_matricula_vigente` |

**Por que quatro, e não um ou doze?**

- **Não é um só (monólito)** porque as quatro áreas mudam em ritmos diferentes e têm exigências diferentes. O Acesso precisa estar no ar sempre e responder rápido. As Aulas têm pico de uso às 22h, quando abre a reserva das aulas da manhã seguinte. O Financeiro muda com regras de cobrança. Separados, uma falha ou uma publicação em um não para os outros.
- **Não são doze (microsserviços)** porque a equipe é pequena e as áreas estão muito ligadas aos mesmos dados (aluno, matrícula, unidade). Separar reserva de fila de espera, ou mensalidade de pagamento, em serviços diferentes criaria transações distribuídas sem ganho real.

### 7.3 Como cada serviço é por dentro

Cada serviço é um pequeno monólito em camadas, com a mesma divisão do Rango:

```
API (controllers REST)  →  negócio (serviços e regras)  →  persistência (repositórios do seu esquema)
```

Ou seja, o estilo baseado em serviços diz **como o sistema se divide por fora** (por domínio). Por dentro, cada serviço pode usar o estilo que fizer sentido para ele.

### 7.4 Comparação com os estilos anteriores

| | Camadas (Rango) | Pipeline (Lastro) | Microkernel (Despacha) | Serviços (Pulso) |
|---|---|---|---|---|
| Divisão | Técnica | Por etapa | Núcleo e plugins | **Por domínio** |
| Unidades implantáveis | 1 | 1 | 1 | **5** (4 serviços + API de entrada) |
| Banco | 1 | 1 | 1 | 1, dividido em esquemas |
| Falha de uma parte | Derruba tudo | Derruba tudo | Plugin isolado, processo não | **Isolada por serviço** |
| Transação ACID | Em todo o sistema | Na importação | No núcleo | **Dentro de cada serviço** |
| Comunicação interna | Chamada de método | Filas em memória | Chamada de método | **HTTP, evitada sempre que possível** |

### 7.5 Pontos fortes e fracos

Avaliação segundo as características que Richards e Ford atribuem ao estilo:

| Pontos fortes para o Pulso | Pontos fracos (aceitos no MVP) |
|---|---|
| **Implantabilidade:** cada serviço publica sozinho | **Banco compartilhado:** mudar uma tabela comum pode afetar vários serviços |
| **Tolerância a falhas:** Aulas fora do ar não derruba a catraca | **Escalabilidade limitada pelo banco:** todos os serviços disputam o mesmo servidor |
| **Divisão por domínio:** uma regra de cobrança só mexe no Financeiro | **Custo operacional:** 5 processos para publicar e monitorar, em vez de 1 |
| **Transações ACID e consultas entre áreas** continuam simples | **Um único quantum:** o banco liga todos os serviços. Se ele cai, tudo cai |
| **Testabilidade:** cada serviço tem uma suíte menor e mais rápida | **Tentação de chamar outro serviço:** cada chamada entre serviços acrescenta acoplamento e latência |

---

## 8. Visão arquitetural da solução

### 8.1 Topologia

```mermaid
flowchart TB
    app([App do aluno])
    painel([Painel da recepção e do financeiro])
    catraca([Catracas das unidades<br/>com lista local])
    gw([Gateway de pagamento])

    entrada["API de entrada<br/>roteamento, chave de API, limite de taxa"]

    subgraph servicos [Serviços de domínio - publicados separadamente]
        mat["Matrículas"]
        aul["Aulas"]
        ace["Acesso"]
        fin["Financeiro"]
    end

    subgraph banco [Banco compartilhado - PostgreSQL]
        sc[("comum")]
        sm[("matriculas")]
        sa[("aulas")]
        sx[("acesso")]
        sf[("financeiro")]
    end

    app --> entrada
    painel --> entrada
    catraca --> entrada
    gw -->|webhook| entrada

    entrada --> mat
    entrada --> aul
    entrada --> ace
    entrada --> fin

    mat -->|"HTTP interno: gerar cobrança"| fin

    mat --> sc
    mat --> sm
    aul --> sa
    ace --> sx
    fin --> sf

    aul -.->|lê visões| sm
    aul -.->|lê visões| sf
    ace -.->|lê visão| sx
    fin -.->|lê visões| sm
    mat -.->|lê visão| sf
```

Setas cheias são escrita ou chamada. Setas tracejadas são leitura de **visões** (*views*) publicadas por outro esquema. Repare que existe **uma única chamada entre serviços** (Matrículas → Financeiro), e ela é discutida na [seção 10](#10-comunicação-entre-serviços).

### 8.2 Diagrama de entidades (banco compartilhado, por esquema)

```mermaid
erDiagram
    UNIDADE ||--o{ PLANO_UNIDADE : oferece
    PLANO ||--o{ PLANO_UNIDADE : "vale em"
    ALUNO ||--o{ MATRICULA : possui
    PLANO ||--o{ MATRICULA : define
    UNIDADE ||--o{ MATRICULA : "unidade base"
    MATRICULA ||--o{ CONGELAMENTO : tem

    MODALIDADE ||--o{ AULA : classifica
    UNIDADE ||--o{ AULA : sedia
    AULA ||--o{ RESERVA : recebe
    ALUNO ||--o{ RESERVA : faz
    ALUNO ||--o{ PENALIDADE_RESERVA : sofre

    UNIDADE ||--o{ CATRACA : instala
    CATRACA ||--o{ PASSAGEM : registra
    ALUNO ||--o{ PASSAGEM : tenta

    MATRICULA ||--o{ MENSALIDADE : gera
    MENSALIDADE ||--o{ PAGAMENTO : recebe
    ALUNO ||--o{ BLOQUEIO_FINANCEIRO : sofre

    ALUNO {
        bigint id PK "comum"
        varchar nome
        char cpf UK
        varchar email
        varchar telefone
        date nascimento
        varchar codigo_carteirinha UK
    }
    UNIDADE {
        bigint id PK "comum"
        varchar nome
        varchar cidade
        varchar fuso_horario
    }
    PLANO {
        bigint id PK "matriculas"
        varchar nome
        decimal valor_mensal
        int meses_fidelidade
        varchar abrangencia
        varchar faixa_horario
        boolean ativo
    }
    PLANO_UNIDADE {
        bigint plano_id PK,FK "matriculas"
        bigint unidade_id PK,FK
    }
    MATRICULA {
        bigint id PK "matriculas"
        bigint aluno_id FK
        bigint plano_id FK
        bigint unidade_base_id FK
        varchar status
        date inicio
        int dia_vencimento
        date fim_fidelidade
        int dias_congelados_no_ano
        date encerrada_em
        decimal multa_cancelamento
        bigint versao
    }
    CONGELAMENTO {
        bigint id PK "matriculas"
        bigint matricula_id FK
        date inicio
        date fim
        varchar motivo
    }
    MODALIDADE {
        bigint id PK "aulas"
        varchar nome
        int duracao_min
    }
    AULA {
        bigint id PK "aulas"
        bigint modalidade_id FK
        bigint unidade_id FK
        varchar professor
        timestamp inicio
        int capacidade
        varchar status
        bigint versao
    }
    RESERVA {
        bigint id PK "aulas"
        bigint aula_id FK
        bigint aluno_id FK
        varchar status
        int posicao_fila
        timestamp criada_em
        timestamp cancelada_em
    }
    PENALIDADE_RESERVA {
        bigint id PK "aulas"
        bigint aluno_id FK
        timestamp inicio
        timestamp fim
    }
    CATRACA {
        bigint id PK "acesso"
        bigint unidade_id FK
        varchar identificador UK
        timestamp ultima_lista_em
    }
    PASSAGEM {
        bigint id PK "acesso"
        bigint catraca_id FK
        bigint aluno_id FK
        timestamp ocorrida_em
        varchar decisao
        varchar motivo
        varchar modo
    }
    MENSALIDADE {
        bigint id PK "financeiro"
        bigint matricula_id FK
        int numero
        date vencimento
        date inicio_atraso
        decimal valor
        varchar status
        bigint versao
    }
    PAGAMENTO {
        bigint id PK "financeiro"
        bigint mensalidade_id FK
        date pago_em
        decimal valor_principal
        decimal multa
        decimal juros
        decimal total
        varchar origem
        varchar id_externo UK
    }
    BLOQUEIO_FINANCEIRO {
        bigint id PK "financeiro"
        bigint aluno_id FK
        timestamp inicio
        timestamp fim
        bigint mensalidade_id FK
    }
```

O texto entre aspas ao lado da chave primária indica o **esquema** de cada tabela e, portanto, o serviço dono dela.

**Restrições de banco:**

- `MATRICULA`: índice único parcial em `aluno_id` onde `status IN ('ATIVA', 'CONGELADA')`, para RN02.
- `RESERVA`: `UNIQUE (aula_id, aluno_id)`, para RN08.
- `PAGAMENTO.id_externo`: `UNIQUE`. O mesmo aviso do gateway, recebido duas vezes, não gera dois pagamentos.
- `BLOQUEIO_FINANCEIRO`: no máximo um bloqueio aberto (`fim IS NULL`) por aluno.
- Dinheiro em `DECIMAL(10,2)`.

### 8.3 Visões publicadas entre esquemas

As visões são o **contrato de leitura** entre serviços. Um serviço pode mudar as suas tabelas à vontade, desde que mantenha as visões que publicou.

```mermaid
classDiagram
    direction LR

    class vw_matricula_vigente {
        <<view: matriculas>>
        +aluno_id
        +matricula_id
        +status
        +plano_id
        +abrangencia
        +faixa_horario
        +unidade_base_id
    }
    class vw_bloqueio {
        <<view: financeiro>>
        +aluno_id
        +bloqueado
        +desde
    }
    class vw_aluno_em_dia {
        <<view: financeiro>>
        +aluno_id
        +em_dia
    }
    class vw_situacao_acesso {
        <<view: acesso>>
        +aluno_id
        +primeiro_nome
        +status_matricula
        +abrangencia
        +faixa_horario
        +unidades_permitidas
        +bloqueado_financeiro
    }

    class vw_passagens_liberadas {
        <<view: acesso>>
        +aluno_id
        +unidade_id
        +ocorrida_em
    }

    class ServicoMatriculas
    class ServicoAulas
    class ServicoAcesso
    class ServicoFinanceiro

    ServicoMatriculas --> vw_matricula_vigente : publica
    ServicoFinanceiro --> vw_bloqueio : publica
    ServicoFinanceiro --> vw_aluno_em_dia : publica
    ServicoAcesso --> vw_situacao_acesso : publica
    ServicoAcesso --> vw_passagens_liberadas : publica
    ServicoFinanceiro ..> vw_passagens_liberadas : lê (relatório)

    vw_situacao_acesso ..> vw_matricula_vigente : junta
    vw_situacao_acesso ..> vw_bloqueio : junta

    ServicoAulas ..> vw_matricula_vigente : lê
    ServicoAulas ..> vw_bloqueio : lê
    ServicoFinanceiro ..> vw_matricula_vigente : lê
    ServicoMatriculas ..> vw_aluno_em_dia : lê
    ServicoAcesso ..> vw_situacao_acesso : lê
```

`vw_situacao_acesso` é a peça mais importante: numa única leitura, o Acesso sabe tudo o que precisa para decidir a catraca, **sem chamar nenhum outro serviço**.

### 8.4 Diagrama de componentes de um serviço

Todos os serviços seguem a mesma estrutura interna. O exemplo é o Financeiro:

```mermaid
classDiagram
    direction TB

    class MensalidadeController {
        +listar(alunoId)
        +registrarPagamentoManual(id, dados)
    }
    class WebhookPagamentoController {
        +receber(aviso)
    }
    class CobrancaInternaController {
        +gerarPrimeiraCobranca(matriculaId)
    }
    class ServicoCobranca {
        +gerarProximas(hoje)
        +registrarPagamento(mensalidadeId, data, origem, idExterno)
    }
    class ServicoBloqueio {
        +avaliarAtrasos(hoje)
        +desbloquearSeQuitado(alunoId)
    }
    class CalculadoraEncargos {
        +multa(valor) BigDecimal
        +juros(valor, dias) BigDecimal
    }
    class CalendarioUtil {
        +inicioAtraso(vencimento) LocalDate
    }
    class MensalidadeRepository
    class PagamentoRepository
    class BloqueioRepository
    class MatriculaVigenteView {
        <<somente leitura>>
    }

    MensalidadeController --> ServicoCobranca
    WebhookPagamentoController --> ServicoCobranca
    CobrancaInternaController --> ServicoCobranca
    ServicoCobranca --> CalculadoraEncargos
    ServicoCobranca --> CalendarioUtil
    ServicoCobranca --> MensalidadeRepository
    ServicoCobranca --> PagamentoRepository
    ServicoCobranca --> ServicoBloqueio
    ServicoCobranca ..> MatriculaVigenteView
    ServicoBloqueio --> BloqueioRepository
    ServicoBloqueio --> MensalidadeRepository
```

### 8.5 Interação: a catraca pergunta

```mermaid
sequenceDiagram
    autonumber
    participant C as Catraca (Savassi)
    participant E as API de entrada
    participant A as Serviço de Acesso
    participant DB as Banco (acesso.vw_situacao_acesso)

    C->>E: POST /acesso/verificacoes {carteirinha, catraca}
    E->>A: encaminha (chave da catraca validada)
    A->>DB: SELECT situação do aluno
    DB-->>A: matrícula ATIVA, rede, livre, bloqueado = true
    A->>A: aplica RN12 na ordem
    A->>DB: INSERT passagem (NEGADA, INADIMPLENCIA, ONLINE)
    A-->>E: {liberar: false, motivo: "INADIMPLENCIA"}
    E-->>C: catraca travada, visor: "Procure a recepção"

    Note over C,A: Se não houver resposta em 1 s, a catraca decide pela lista local (RN13, RN14)
```

---

## 9. O banco compartilhado

O banco compartilhado é a decisão mais delicada do estilo. Ele traz as vantagens de transações e consultas simples, mas sem disciplina vira um grande acoplamento escondido. O Pulso usa quatro regras.

### 9.1 Um esquema por serviço, com um dono

| Esquema | Dono | Conteúdo |
|---|---|---|
| `comum` | Matrículas | `ALUNO`, `UNIDADE`: dados que todos usam |
| `matriculas` | Matrículas | Planos, matrículas, congelamentos |
| `aulas` | Aulas | Modalidades, aulas, reservas, penalidades |
| `acesso` | Acesso | Catracas, passagens |
| `financeiro` | Financeiro | Mensalidades, pagamentos, bloqueios |

**Só o dono escreve.** As tabelas comuns também têm um dono (Matrículas), para que haja um único responsável pelas regras de cadastro do aluno.

### 9.2 Permissões no banco, não só convenção

Cada serviço conecta com um usuário próprio do PostgreSQL:

| Usuário | Pode escrever em | Pode ler |
|---|---|---|
| `svc_matriculas` | `comum`, `matriculas` | as visões de `financeiro` |
| `svc_aulas` | `aulas` | `comum`, visões de `matriculas` e `financeiro` |
| `svc_acesso` | `acesso` | `comum`, visões de `matriculas` e `financeiro` |
| `svc_financeiro` | `financeiro` | `comum`, visões de `matriculas` e `acesso` (só para o relatório RF15) |

Se alguém escrever no serviço de Aulas um `UPDATE financeiro.mensalidade`, o banco recusa. A regra arquitetural vira erro de execução, e o teste de integração pega antes de ir para produção.

### 9.3 Leitura entre áreas só por visões

Um serviço nunca lê a **tabela** de outro esquema, só as **visões** que o dono publicou ([seção 8.3](#83-visões-publicadas-entre-esquemas)). Assim, o Financeiro pode renomear uma coluna de `mensalidade` sem quebrar o Acesso, desde que a `vw_bloqueio` continue igual.

### 9.4 Migrações por esquema

Cada serviço tem as suas próprias migrações Flyway, aplicadas só no seu esquema. Mudança em visão publicada segue duas regras:

1. **Acrescentar coluna** numa visão é permitido a qualquer momento.
2. **Remover ou renomear coluna** exige criar a visão nova ao lado (`vw_bloqueio_v2`), migrar quem lê e só depois apagar a antiga.

Richards e Ford sugerem dividir as classes de entidade compartilhadas em bibliotecas por domínio, para que uma mudança numa tabela só obrigue a publicar os serviços que realmente a usam. O Pulso chega ao mesmo efeito com as visões: cada serviço depende só das visões que lê, nunca do modelo inteiro.

---

## 10. Comunicação entre serviços

No estilo baseado em serviços, a regra é **evitar chamadas entre serviços**. Cada chamada acrescenta latência, um ponto de falha e uma dependência de publicação. O banco compartilhado existe justamente para que a maior parte da colaboração aconteça por leitura de dados.

O Pulso tem **uma única chamada entre serviços**:

| Chamada | Por que existe | Alternativa descartada |
|---|---|---|
| Matrículas → Financeiro `POST /interno/cobrancas` ao criar a matrícula | A primeira mensalidade tem que nascer paga junto com a matrícula (RN16), e só o Financeiro escreve em `financeiro` | Matrículas escrever direto em `financeiro.mensalidade`: quebraria a regra de dono do esquema |

**Se o Financeiro estiver fora do ar na hora da matrícula:**

1. A matrícula é gravada com status `AGUARDANDO_COBRANCA`, que **não libera** a catraca.
2. Um agendador no serviço de Matrículas tenta de novo a cada minuto.
3. A chamada é **idempotente**: o Financeiro usa o `matriculaId` como chave e não gera duas cobranças.
4. Quando a cobrança é criada, a matrícula passa a `ATIVA`.

**Tudo o mais acontece por leitura de visões:**

| Necessidade | Quem precisa | Como resolve |
|---|---|---|
| Saber se o aluno está bloqueado | Acesso, Aulas | `vw_bloqueio` / `vw_situacao_acesso` |
| Saber o plano e a unidade do aluno | Acesso, Aulas, Financeiro | `vw_matricula_vigente` |
| Gerar as próximas mensalidades | Financeiro | Agendador lê `vw_matricula_vigente` diariamente |
| Saber se pode congelar | Matrículas | `vw_aluno_em_dia` |

---

## 11. ADR-004: adotar serviços de domínio com banco compartilhado

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-07 |
| **Contexto** | A rede tem quatro áreas de negócio com ritmos de mudança, picos de uso e exigências de disponibilidade diferentes. A catraca não pode parar por causa de um problema nas reservas. A equipe tem 3 pessoas. As áreas dependem dos mesmos dados (aluno, matrícula, unidade), e a gestão precisa de relatórios que cruzam tudo (inadimplentes que frequentam a academia). |
| **Decisão** | Quatro serviços de domínio de grão grosso, publicados separadamente, atrás de uma API de entrada, com um único banco PostgreSQL dividido por esquemas. Cada esquema tem um dono que é o único a escrever. Leituras entre áreas só por visões publicadas. Chamadas entre serviços só quando não houver alternativa, e de forma idempotente. |
| **Alternativas consideradas** | **Monólito em camadas (como o Rango):** mais simples, mas uma falha ou publicação no módulo de aulas pararia as catracas. **Microsserviços com banco por serviço:** isolamento máximo, mas o Acesso precisaria de cópias dos dados de matrícula e de bloqueio sincronizadas por eventos, e o relatório de inadimplência viraria uma composição entre serviços. Custo alto demais para a equipe. **Serviços com bancos separados e sem esquemas compartilhados:** mesmo problema de sincronização. |
| **Consequências** | (+) Falhas e publicações isoladas por serviço. Transações ACID dentro de cada área. Relatórios com uma consulta SQL. Regras de dono garantidas pelo banco. (−) O banco continua sendo um ponto único de falha e de escala. Mudanças em visões precisam de coordenação. Cinco processos para operar. Reavaliar microsserviços se uma área precisar de banco próprio por escala (por exemplo, o Acesso com milhares de catracas) ou se a equipe passar de 3 times. |

---

## 12. Estrutura de repositório e pacotes

```
pulso/                                      (um repositório, vários projetos Maven)
├── pom.xml                                 (pai: versões e plugins comuns)
├── pulso-entrada/                          (API de entrada: Spring Cloud Gateway)
├── servico-matriculas/
│   ├── src/main/java/br/pucminas/pulso/matriculas
│   │   ├── api/          controllers, DTOs
│   │   ├── negocio/      ServicoMatricula, ServicoCongelamento, CalculadoraMultaCancelamento
│   │   ├── persistencia/ repositórios de comum e matriculas, FinanceiroClient (HTTP)
│   │   └── agendamento/  ReenvioCobrancaJob
│   └── src/main/resources/db/migration/matriculas/   V1__..., V2__visoes.sql
├── servico-aulas/
│   └── ...  negocio/ ServicoReserva, ServicoFila, ServicoPenalidade
├── servico-acesso/
│   └── ...  negocio/ DecisorAcesso (RN12), GeradorListaLocal
├── servico-financeiro/
│   └── ...  negocio/ ServicoCobranca, ServicoBloqueio, CalculadoraEncargos, CalendarioUtil
└── pulso-banco/
    └── init/   01_esquemas.sql  02_usuarios_e_permissoes.sql  03_comum.sql
```

**O que não existe de propósito:** um módulo `pulso-comum` com as entidades JPA de todos os serviços. Cada serviço mapeia só as tabelas que escreve e as visões que lê. Um módulo comum de entidades faria qualquer mudança de tabela exigir a publicação de todos os serviços, o problema que Richards e Ford apontam no banco compartilhado.

---

## 13. Ciclos de vida

### 13.1 Matrícula (serviço Matrículas)

```mermaid
stateDiagram-v2
    [*] --> AGUARDANDO_COBRANCA: recepção matricula
    AGUARDANDO_COBRANCA --> ATIVA: Financeiro confirmou a primeira cobrança
    ATIVA --> CONGELADA: congelamento (RN04)
    CONGELADA --> ATIVA: fim do período ou descongelamento antecipado
    ATIVA --> CANCELADA: aluno cancela (RN05)
    ATIVA --> ENCERRADA: troca de plano
    CANCELADA --> [*]
    ENCERRADA --> [*]
```

O bloqueio por inadimplência **não** é um status da matrícula. Ele é do Financeiro (`BLOQUEIO_FINANCEIRO`). Assim, cada serviço cuida do seu estado e o Acesso junta os dois pela visão.

### 13.2 Mensalidade (serviço Financeiro)

```mermaid
stateDiagram-v2
    [*] --> ABERTA: gerada 10 dias antes do vencimento
    ABERTA --> PAGA: pagamento até o vencimento
    ABERTA --> ATRASADA: passou do início do atraso (RN17)
    ATRASADA --> PAGA: pagamento com multa e juros (RN18)
    ABERTA --> CANCELADA: matrícula cancelada antes do vencimento
    PAGA --> [*]
    CANCELADA --> [*]
```

### 13.3 Reserva (serviço Aulas)

```mermaid
stateDiagram-v2
    [*] --> CONFIRMADA: havia vaga
    [*] --> EM_FILA: aula lotada (RN08)
    EM_FILA --> CONFIRMADA: vaga aberta até 30 min antes (RN10)
    EM_FILA --> EXPIRADA: aula começou sem vaga
    CONFIRMADA --> CANCELADA: até 2 h antes
    CONFIRMADA --> CANCELADA_TARDE: menos de 2 h antes (conta falta)
    CONFIRMADA --> PRESENTE: check-in na aula
    CONFIRMADA --> FALTA: aula terminou sem check-in
```

---

## 14. API REST

### 14.1 Convenções

- Tudo passa pela **API de entrada**, que roteia pelo prefixo do caminho para o serviço certo.
- **Base:** `/api/v1`. **Erros:** *Problem Details* (RFC 9457).
- Cada cliente (app, painel, catraca, gateway) tem uma **chave de API**, validada na entrada.
- Rotas `/interno/...` não passam pela API de entrada. Só os serviços se chamam por elas, na rede interna.

### 14.2 Rotas por serviço

| Prefixo | Serviço |
|---|---|
| `/api/v1/alunos`, `/api/v1/planos`, `/api/v1/matriculas`, `/api/v1/unidades` | Matrículas |
| `/api/v1/aulas`, `/api/v1/reservas`, `/api/v1/modalidades` | Aulas |
| `/api/v1/acesso` | Acesso |
| `/api/v1/mensalidades`, `/api/v1/pagamentos`, `/api/v1/relatorios` | Financeiro |

### 14.3 Endpoints principais

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/alunos` | Cadastra aluno | 201 | RF02 |
| POST | `/matriculas` | `{alunoId, planoId, unidadeBaseId}` | 201 | RF02 |
| POST | `/matriculas/{id}/congelamentos` | `{inicio, fim, motivo}` | 201 | RF03 |
| POST | `/matriculas/{id}/cancelamento` | Calcula a multa e cancela | 200 | RF04 |
| GET | `/matriculas/{id}/simular-cancelamento` | Mostra a multa sem cancelar | 200 | RF04 |
| POST | `/aulas` | Cadastra aula na grade | 201 | RF05 |
| GET | `/aulas?unidadeId=&data=` | Aulas com vagas e tamanho da fila | 200 | RF06 |
| POST | `/aulas/{id}/reservas` | `{alunoId}`: confirma ou põe na fila | 201 | RF07 |
| DELETE | `/reservas/{id}` | Cancela e promove a fila | 200 | RF08 |
| POST | `/reservas/{id}/presenca` | Check-in na aula | 200 | RF09 |
| POST | `/acesso/verificacoes` | `{carteirinha, catraca}` | 200 | RF10 |
| GET | `/acesso/catracas/{id}/lista-local` | Lista de liberados | 200 | RF11 |
| POST | `/acesso/catracas/{id}/passagens-offline` | Envia as passagens guardadas | 202 | RF11 |
| GET | `/mensalidades?alunoId=` | Mensalidades do aluno, com valor atualizado | 200 | — |
| POST | `/pagamentos/webhook` | Aviso do gateway | 200 | RF13 |
| POST | `/mensalidades/{id}/pagamentos` | Pagamento manual no balcão | 201 | RF13 |
| GET | `/relatorios/inadimplentes-frequentes?de=&ate=` | Inadimplentes que passaram na catraca | 200 | RF15 |
| POST | `/interno/cobrancas` | Matrículas → Financeiro, idempotente | 201 / 200 | RF12 |

Note que a verificação da catraca responde **200** mesmo quando nega a entrada: a pergunta foi respondida, e a resposta é "não".

---

## 15. Exemplo completo: um mês de uma aluna

### 15.1 O cenário

A rede **Pulso** tem duas unidades em Belo Horizonte: **Savassi** e **Pampulha**. A aluna **Marina Costa** se matriculou em **10/11/2026** no plano **Trimestral Rede** (R$ 119,90 por mês, fidelidade de 3 meses, todas as unidades, horário livre), com a Savassi como unidade base.

| Item | Valor |
|---|---|
| Dia de vencimento (RN03) | 10 |
| Fim da fidelidade | 10/02/2027 |
| Mensalidade 1 | 10/11/2026, **paga** na adesão (RN16) |
| Mensalidade 2 | 10/12/2026 (quinta-feira), gerada pelo agendador em 30/11 |
| Mensalidade 3 | 10/01/2027 (domingo), atraso só conta a partir de 11/01 (RN17) |

### 15.2 Sábado, 12/12: a aula de spinning lota

A aula de **spinning das 9h de sábado, 12/12**, na Savassi, tem 20 vagas. A reserva abriu na quinta, 10/12, às 9h (RN06). Às 9h04 as 20 vagas acabaram. Dois alunos entraram na fila:

| Posição | Aluno | Reservou em |
|---|---|---|
| 1 | João | 10/12 às 9h05 |
| 2 | Ana | 10/12 às 9h12 |

Na sexta, 11/12, às 20h, uma aluna com vaga confirmada cancela. Faltam 13 horas para a aula: o cancelamento é sem penalidade (RN09), e como falta mais de 30 minutos, **João é promovido automaticamente** (RN10). Ana passa para a posição 1.

No sábado às 8h20, outro aluno cancela. Faltam 40 minutos, menos de 2 horas: o cancelamento **conta como falta** para ele (RN09). Como ainda faltam mais de 30 minutos, **Ana é promovida**.

### 15.3 Quarta, 16/12: a catraca nega

A mensalidade 2 venceu na quinta, 10/12, e não foi paga. Na quarta, 16/12, é o **6º dia de atraso**: o agendador do Financeiro abre um bloqueio para Marina (RN19).

Às 7h10, Marina aproxima a carteirinha na catraca da Pampulha:

| Verificação (RN12) | Resultado |
|---|---|
| 1. Matrícula ativa | sim |
| 2. Unidade permitida | sim, o plano vale na rede |
| 3. Horário do plano | sim, horário livre |
| 4. Bloqueio financeiro | **sim, desde 16/12** |

```json
{
  "liberar": false,
  "motivo": "INADIMPLENCIA",
  "mensagemVisor": "Procure a recepção",
  "aluno": { "id": 1042, "primeiroNome": "Marina" },
  "modo": "ONLINE"
}
```

Na véspera, terça, 15/12 (5º dia de atraso), a catraca **teria liberado**, porque a tolerância é de 5 dias. Nesse caso, a resposta traz `"aviso": "MENSALIDADE_EM_ATRASO"` para a recepção.

Se o serviço de Aulas estivesse fora do ar nessa manhã, nada mudaria: o Acesso não depende dele.

### 15.4 Sexta, 18/12: Marina paga e entra

Marina paga a mensalidade 2 pelo app ao meio-dia. São **8 dias de atraso** (de 10/12 a 18/12).

| Parcela | Regra | Conta | Valor |
|---|---|---|---|
| Mensalidade | — | — | 119,90 |
| Multa | RN18 | 119,90 × 2% = 2,398 | 2,40 |
| Juros | RN18 | 119,90 × 1% × 8 / 30 = 0,3197 | 0,32 |
| **Total** | | | **122,62** |

O gateway avisa o Financeiro:

```http
POST /api/v1/pagamentos/webhook
```

```json
{ "idExterno": "gw_7f3a91", "mensalidadeId": 3087, "pagoEm": "2026-12-18", "valor": 122.62 }
```

Numa única transação, o Financeiro grava o pagamento, marca a mensalidade como `PAGA` e, como não há outra mensalidade em atraso, **fecha o bloqueio** (RN20). A visão `vw_bloqueio` passa a mostrar `bloqueado = false` imediatamente.

Às 18h30, Marina passa na catraca da Savassi e **entra**. Nenhum serviço avisou o Acesso: ele simplesmente leu a visão, que já estava atualizada.

Se o gateway mandar o mesmo aviso de novo (acontece com webhooks), o `idExterno` repetido é reconhecido e a resposta é 200 sem gravar nada (restrição `UNIQUE` em `id_externo`).

### 15.5 Simulação de cancelamento

Outro aluno, Pedro, também no Trimestral Rede, quer cancelar logo depois de pagar a primeira mensalidade.

```http
GET /api/v1/matriculas/2210/simular-cancelamento
```

| Item | Conta | Valor |
|---|---|---|
| Mensalidades que faltam para a fidelidade | 3 − 1 paga | 2 |
| Valor restante | 2 × 119,90 | 239,80 |
| **Multa (RN05)** | 239,80 × 20% | **47,96** |

### 15.6 Relatório que cruza as áreas

O relatório de inadimplentes que frequentaram a academia é uma **única consulta SQL** sobre as visões de três esquemas. É o tipo de pergunta que o banco compartilhado responde de graça e que, com bancos separados, exigiria juntar dados de vários serviços:

```sql
SELECT a.id, a.nome, count(p.id) AS passagens_liberadas
FROM comum.aluno a
JOIN financeiro.vw_bloqueio b      ON b.aluno_id = a.id AND b.bloqueado
JOIN acesso.vw_passagens_liberadas p ON p.aluno_id = a.id
WHERE p.ocorrida_em >= b.desde - INTERVAL '5 days'
GROUP BY a.id, a.nome;
```

Ele mostra quem entrou durante a tolerância e já está bloqueado. É útil para a recepção abordar o aluno antes de ele ser barrado. O relatório pertence ao Financeiro e, como manda a regra da [seção 9.3](#93-leitura-entre-áreas-só-por-visões), lê as passagens pela visão que o Acesso publica, não pela tabela.

---

## 16. Tratamento de erros

| Situação | Serviço | HTTP | `title` |
|---|---|---|---|
| Campo ausente ou inválido | Qualquer | 400 | Requisição inválida |
| Chave de API ausente ou inválida | API de entrada | 401 | Não autenticado |
| Recurso inexistente | Qualquer | 404 | Recurso não encontrado |
| Segunda matrícula ativa | Matrículas | 409 | Aluno já tem matrícula ativa |
| Congelar com mensalidade em atraso ou sem dias disponíveis | Matrículas | 422 | Congelamento não permitido |
| Reserva fora da janela, de outra unidade ou fora do horário do plano | Aulas | 422 | Reserva não permitida (o `detail` diz qual regra) |
| Aluno com penalidade ou bloqueio financeiro tentando reservar | Aulas | 422 | Reservas suspensas |
| Fila de espera cheia | Aulas | 422 | Fila de espera cheia |
| Dois alunos disputando a última vaga ao mesmo tempo | Aulas | — | Bloqueio otimista na aula: o segundo vai para a fila, sem erro |
| Catraca nega a entrada | Acesso | **200** | Não é erro: `liberar = false` com motivo |
| Webhook repetido | Financeiro | 200 | Ignorado sem efeito |
| Financeiro fora do ar ao matricular | Matrículas | 201 | Matrícula criada como `AGUARDANDO_COBRANCA`. Não é erro para o cliente |
| Serviço de destino fora do ar | API de entrada | 503 | Serviço indisponível (só aquele serviço) |

---

## 17. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Pulso | Tratamento |
|---|---|---|
| **Broken Access Control** | O app de um aluno consultando as mensalidades de outro | No MVP, a chave de API identifica o tipo de cliente. O app só acessa recursos do aluno do token. Na evolução: OAuth 2 com escopos por perfil |
| **Broken Access Control entre serviços** | Um serviço escrevendo no esquema de outro | Usuários de banco por serviço com permissão de escrita só no próprio esquema (seção 9.2) |
| **Exposição de rotas internas** | `/interno/cobrancas` chamado de fora | Rotas internas não são publicadas na API de entrada e só aceitam chamadas da rede interna |
| **Falsificação de webhook** (*Software and Data Integrity Failures*) | Alguém chama o webhook dizendo que pagou | O gateway assina o corpo com HMAC-SHA256. O Financeiro rejeita assinatura inválida ou aviso com mais de 5 minutos |
| **Identification and Authentication Failures** | Catraca falsa perguntando por alunos | Cada catraca tem chave própria, vinculada à unidade. Uma chave da Savassi não consulta como Pampulha |
| **Dados sensíveis (LGPD)** | CPF, telefone, frequência e situação financeira | A catraca recebe só id e primeiro nome. A lista local da catraca não tem CPF. Logs sem dados pessoais |
| **Injection** | Filtros de relatório | Consultas parametrizadas |
| **Limite de requisições** | Robô reservando todas as vagas na abertura | Limite de taxa por chave de API na entrada |

---

## 18. Estratégia de testes

### 18.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Regras de cada serviço (`DecisorAcesso`, `CalculadoraEncargos`, `CalendarioUtil`, `CalculadoraMultaCancelamento`, `ServicoFila`) | Sem Spring e sem banco |
| Integração por serviço | Cada serviço com PostgreSQL em contêiner (Testcontainers), com os esquemas e usuários reais | O serviço sobe sozinho |
| Contrato de visões | As visões publicadas | Cada dono tem um teste que falha se uma coluna de visão publicada sumir ou mudar de tipo |
| Contrato de API interna | `POST /interno/cobrancas` | Teste de contrato do lado do Financeiro, usado também pelo Matrículas |
| Permissões | Usuários de banco | Teste que tenta escrever em esquema alheio e espera erro |
| Ponta a ponta | Os 5 processos e o banco | O roteiro da seção 15 |
| Resiliência | Serviço desligado | Derrubar Aulas e verificar que o Acesso continua respondendo |

### 18.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Matrícula criada em 31/01 | vence todo dia 28 |
| T02 | Segunda matrícula ativa para o mesmo aluno | 409 |
| T03 | Congelar 6 dias | 422 (mínimo 7) |
| T04 | Congelar 20 dias + 15 dias no mesmo ano | o segundo é recusado (máximo 30) |
| T05 | Congelamento de 15 dias | vencimentos e fim da fidelidade empurrados 15 dias |
| T06 | Cancelar o Trimestral depois de 1 paga | multa 47,96 |
| T07 | Cancelar o Mensal Unidade | multa 0,00 |
| T08 | Reservar 49 h antes | 422 |
| T09 | 21º aluno numa aula de 20 | vai para a fila, posição 1 |
| T10 | 11º aluno na fila | 422, fila cheia |
| T11 | Cancelamento 13 h antes | sem falta, primeiro da fila promovido |
| T12 | Cancelamento 40 min antes | conta falta, primeiro da fila promovido |
| T13 | Cancelamento 20 min antes | conta falta, vaga fica livre, fila não anda |
| T14 | 3 faltas em 30 dias | reservas bloqueadas por 7 dias, acesso normal |
| T15 | Plano Unidade (Savassi) na catraca da Pampulha | negado, `UNIDADE_NAO_PERMITIDA` |
| T16 | Plano Fora do Pico às 18h de terça | negado, `FORA_DO_HORARIO` |
| T17 | Plano Fora do Pico às 10h de sábado | negado, `FORA_DO_HORARIO` |
| T18 | Matrícula congelada | negado, `MATRICULA_CONGELADA` |
| T19 | 5º dia de atraso | liberado com aviso |
| T20 | 6º dia de atraso | negado, `INADIMPLENCIA` |
| T21 | Duas passagens liberadas em 1 min | a segunda é negada, `PASSAGEM_DUPLA` |
| T22 | Vencimento no domingo, 10/01/2027, pago em 11/01 | sem multa nem juros |
| T23 | Pagamento com 8 dias de atraso sobre 119,90 | multa 2,40, juros 0,32, total 122,62 |
| T24 | Pagamento quita a única atrasada | bloqueio fechado e catraca libera na próxima pergunta |
| T25 | Pagamento quita uma de duas atrasadas | bloqueio continua |
| T26 | Webhook repetido com o mesmo `idExterno` | 200, um único pagamento |
| T27 | Webhook com assinatura inválida | 401 |
| T28 | Financeiro fora do ar ao matricular | matrícula `AGUARDANDO_COBRANCA`, ativada quando ele volta, uma única cobrança |
| T29 | Serviço de Aulas desligado | catraca responde normalmente |
| T30 | Acesso sem resposta por 1 s | catraca decide pela lista local e envia a passagem depois |
| T31 | `svc_aulas` tenta `UPDATE financeiro.mensalidade` | o banco recusa |
| T32 | Coluna `bloqueado` removida de `vw_bloqueio` | teste de contrato de visão falha |

---

## 19. Stack, implantação e configuração

| Item | Escolha |
|---|---|
| Linguagem | Java 21 |
| Serviços | Spring Boot 3.5.x (Web, Data JPA, Validation, Actuator), um projeto por serviço |
| API de entrada | Spring Cloud Gateway |
| Banco | PostgreSQL 16, um banco com 5 esquemas e 4 usuários de serviço |
| Migrações | Flyway, uma pasta por esquema, executada pelo serviço dono |
| Comunicação interna | HTTP com `RestClient`, tempo limite de 2 s e novas tentativas no agendador |
| Testes | JUnit 5, Testcontainers, ArchUnit, Spring Test |
| Execução local | Docker Compose com os 5 processos e o PostgreSQL |

**Implantação**

```mermaid
flowchart LR
    subgraph rede_publica [Rede pública]
        entrada[pulso-entrada :8080]
    end
    subgraph rede_interna [Rede interna]
        mat[servico-matriculas :8081]
        aul[servico-aulas :8082]
        ace["servico-acesso :8083<br/>2 instâncias"]
        fin[servico-financeiro :8084]
        pg[(PostgreSQL :5432)]
    end
    entrada --> mat & aul & ace & fin
    mat --> pg
    aul --> pg
    ace --> pg
    fin --> pg
    mat -.->|/interno| fin
```

O Acesso roda com **duas instâncias** porque é o serviço mais crítico. É uma vantagem direta do estilo: cada serviço escala no número de instâncias que precisa, mesmo que todos usem o mesmo banco.

**`application.yml` do Financeiro (trecho)**

```yaml
spring:
  datasource:
    url: jdbc:postgresql://pg:5432/pulso?currentSchema=financeiro
    username: svc_financeiro
    password: ${FINANCEIRO_DB_PASSWORD}
  flyway:
    schemas: financeiro
    locations: classpath:db/migration/financeiro

pulso:
  financeiro:
    multa-percentual: 2.0
    juros-mensal-percentual: 1.0
    dias-tolerancia-bloqueio: 5
    dias-antecedencia-geracao: 10
  webhook:
    segredo-hmac: ${GATEWAY_WEBHOOK_SECRET}
    validade-segundos: 300
```

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | `pulso-banco`: esquemas, usuários, permissões, tabelas comuns | T31 verde |
| 2 | Serviço Matrículas sem cobrança | T01–T07 verdes |
| 3 | Serviço Financeiro e a rota interna de cobrança | T22–T28 verdes |
| 4 | Visões publicadas e testes de contrato de visão | T32 verde |
| 5 | Serviço Acesso e lista local | T15–T21 e T30 verdes |
| 6 | Serviço Aulas | T08–T14 verdes |
| 7 | API de entrada, chaves e limite de taxa | Rotas da seção 14 funcionando pela entrada |
| 8 | Docker Compose e roteiro da seção 15 de ponta a ponta | Todas as respostas iguais às do documento |
| 9 | Teste de resiliência | T29 verde |

---

## 21. Evolução nas próximas unidades

| Unidade / estilo | Como o Pulso evolui |
|---|---|
| **U1: baseado em eventos** | O Financeiro publica `AlunoBloqueado` e `AlunoDesbloqueado`, e a fila publica `VagaLiberada`. Notificações push e e-mail reagem sem que os serviços se conheçam |
| **U1: baseado em espaços** | Às 22h, a abertura da reserva das aulas da manhã gera um pico: vagas mantidas em grade de dados em memória |
| **U1: orquestração** | Matrícula com várias etapas (cadastro, cobrança, carteirinha, boas-vindas) conduzida por um orquestrador com compensação |
| **U1: microsserviços** | O Acesso ganha banco próprio, alimentado por eventos de matrícula e bloqueio, para escalar com centenas de unidades |
| **U2: DDD** | Os quatro serviços já são contextos delimitados. `Dinheiro`, `Periodo` e `FaixaHorario` viram *value objects* |
| **U3: APIs** | API de entrada com GraphQL para o app, WebSocket para mostrar a fila andando em tempo real e integração com agregadores de academias (diárias avulsas) |
| **U4: microsserviços e CNCF** | Kubernetes, rastreamento distribuído e um banco por serviço, comparando custo e benefício com esta versão |

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Serviço de domínio | Serviço que cobre uma área inteira do negócio, publicado separadamente |
| Grão grosso | Serviço grande, com várias funcionalidades da mesma área |
| API de entrada (*gateway*) | Ponto único por onde os clientes chegam aos serviços |
| Esquema | Divisão lógica dentro de um banco PostgreSQL |
| Visão (*view*) | Consulta salva no banco, lida como se fosse uma tabela. Aqui, é o contrato de leitura entre serviços |
| Dono do esquema | O único serviço que pode escrever nas tabelas daquele esquema |
| Quantum arquitetural | Conjunto de partes que precisam ser publicadas e funcionar juntas. O banco compartilhado faz do Pulso um único quantum |
| Idempotente | Operação que pode ser repetida sem efeito adicional |
| Webhook | Chamada HTTP que um sistema externo faz para avisar de um evento |
| *No-show* | Reservar e não comparecer |
| Fidelidade | Período mínimo de permanência no plano |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo baseado em serviços: topologia, granularidade dos serviços, particionamento do banco e características do estilo).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1 (cenários de atributos de qualidade).
- NEWMAN, S. *Building Microservices* (Unidade 4, para comparar com o banco por serviço).

**Normas e guias**

- PostgreSQL 16, esquemas e privilégios: https://www.postgresql.org/docs/16/ddl-schemas.html
- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- OWASP Top Ten: https://owasp.org/www-project-top-ten/
- Código de Defesa do Consumidor, art. 52, § 1º (multa de mora de no máximo 2%): https://www.planalto.gov.br/ccivil_03/leis/l8078compilado.htm

---

## 24. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes de integração sobem o PostgreSQL com Testcontainers). O Maven vem pelo *wrapper*.

```bash
./mvnw verify                         # todos os módulos e testes, inclusive o roteiro da seção 15
./mvnw -pl servico-aulas -am verify   # um serviço só, com o que ele precisa
docker compose up --build             # os 5 processos e o PostgreSQL; só a entrada fica exposta, em :8080
```

| Módulo | O que é |
|---|---|
| `pulso-banco` | Scripts de criação dos esquemas, usuários e tabelas comuns (os mesmos do Compose), o banco de teste compartilhado e o teste de contrato de visão |
| `servico-matriculas`, `servico-financeiro`, `servico-acesso`, `servico-aulas` | Os quatro serviços de domínio, cada um com as migrações do próprio esquema |
| `pulso-entrada` | API de entrada (Spring Cloud Gateway): rotas, chaves de API e limite de taxa |
| `simulador-catraca` | Catraca de linha de comando com lista local (RN13, RN14) |
| `pulso-ponta-a-ponta` | Os quatro serviços em HTTP, com um relógio comum, repetindo a seção 15 |

Com o Compose no ar, a documentação dos quatro serviços fica em `http://localhost:8080/swagger-ui.html`: escolha o serviço em *Select a definition*, clique em *Authorize* e informe a chave do painel (`chave-painel-local`). Os testes feitos ali passam pela entrada como qualquer cliente.

Com o Compose no ar, toda chamada passa pela entrada com a chave do cliente. As chaves locais estão em `pulso-entrada/src/main/resources/application.yml`; em produção cada uma vem de uma variável de ambiente (`CHAVE_APP`, `CHAVE_PAINEL`, `CHAVE_GATEWAY_PAGAMENTO`, `CHAVE_CATRACA_SAV_01`, `CHAVE_CATRACA_PAM_01`).

```bash
curl localhost:8080/api/v1/planos -H 'X-Api-Key: chave-painel-local'

curl -X POST localhost:8080/api/v1/alunos -H 'X-Api-Key: chave-painel-local' -H 'Content-Type: application/json' \
  -d '{"nome":"Marina Costa","cpf":"52998224725","email":"marina@exemplo.com","telefone":"31999990000","nascimento":"1995-04-12"}'

curl -X POST localhost:8080/api/v1/matriculas -H 'X-Api-Key: chave-painel-local' -H 'Content-Type: application/json' \
  -d '{"alunoId":1,"planoId":2,"unidadeBaseId":1}'
```

A catraca simulada lê códigos de carteirinha da entrada padrão e mostra o que apareceria no visor. Desligue o Acesso (`docker compose stop servico-acesso`) para vê-la decidir pela lista local:

```bash
./mvnw -q -pl simulador-catraca -am install -DskipTests
java -cp "simulador-catraca/target/classes:$(./mvnw -q -pl simulador-catraca dependency:build-classpath -Dmdep.outputFile=/dev/stdout)" \
  br.pucminas.pulso.catraca.SimuladorCatraca
```

Ela lê `PULSO_URL` (padrão `http://localhost:8080`), `CATRACA` (padrão `SAV-01`) e `CHAVE_CATRACA`.

Cada serviço lê `PULSO_DB_URL` e a senha do próprio usuário (`MATRICULAS_DB_PASSWORD` e assim por diante). O Financeiro lê ainda `GATEWAY_WEBHOOK_SECRET`, e o Matrículas, `FINANCEIRO_URL`. As senhas locais são iguais ao nome do usuário e só servem para a máquina de desenvolvimento.

---

## 25. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Matrícula única (RN02) | O índice único parcial inclui `AGUARDANDO_COBRANCA` além de `ATIVA` e `CONGELADA` | Duas tentativas de matrícula com o Financeiro fora do ar não podem gerar duas matrículas |
| Dias congelados | Somados quando o congelamento começa; o descongelamento antecipado devolve os dias não usados | Os vencimentos ficam conhecidos desde o início, e o Financeiro só lê `dias_congelados` da visão |
| Vencimentos depois de um congelamento | O Matrículas calcula com os períodos; o Financeiro usa a data-base mais `dias_congelados` e reprograma as mensalidades ainda abertas | Mesmo resultado da seção 13 sem o Financeiro conhecer a tabela de congelamentos |
| Limite de 30 dias por ano (RN04) | Calculado a partir dos congelamentos do ano de matrícula, sem contador | Não há contador para ficar fora de sincronia |
| Cancelamento | Só a partir de `ATIVA`; o fim da matrícula ao término do plano é `POST /encerramento`, e o descongelamento antecipado é `POST /descongelamento` | A seção 13 tem as transições, mas a seção 14 não tinha as rotas |
| Desbloqueio (RN20) | Usa o mesmo critério do bloqueio: nenhuma mensalidade com mais de 5 dias de atraso | Pagar só a mais antiga de duas atrasadas mantém o bloqueio (T25), sem bloquear de novo quem acabou de pagar |
| Dias de atraso | Contados a partir de `inicio_atraso`, que já pula fim de semana e feriado (RN17) | Uma só regra serve para encargos e bloqueio |
| Mensalidade 1 | Paga na adesão com origem `ADESAO` | RN16, e o relatório de pagamentos mostra de onde veio cada um |
| Webhook com valor divergente ou data futura | 422, sem gravar | O valor é recalculado pelo Financeiro; aceitar a diferença deixaria a mensalidade paga pela metade |
| Chaves estrangeiras entre esquemas | Não há; cada serviço confere a existência pelo que lê | Uma FK entre esquemas acoplaria as migrações de dois serviços |
| `ddl-auto` | `none`; o Flyway cria tudo | Na validação, a visão de outro serviço pode ainda não existir |
| Catálogo inicial | Unidades, planos, modalidades e catracas da seção 15 entram pelas migrações | O roteiro da seção 15 roda num banco recém-criado |
| `vw_bloqueio` | Tem linha só para quem tem mensalidade; quem lê trata ausência como não bloqueado | A visão não precisa ler `comum.aluno` |
| Lista local da catraca | Rota pelo identificador da catraca (`SAV-01`), conferido com `X-Pulso-Catraca`, que só a entrada preenche | A catraca não conhece ids de banco, e uma catraca não baixa a lista de outra |
| Relatório da seção 15.6 | Recebe `de` e `ate` e filtra as passagens pelo dia local | Sem período, a consulta varreria todas as passagens |
| Disputa pela última vaga | Bloqueio otimista forçado na aula; quem perde tenta de novo e cai na fila, sem erro | Seção 16, sem trava pessimista na aula durante a reserva |
| Voltar a reservar | Uma reserva cancelada sem falta é reaproveitada; quem cancelou tarde não volta à mesma aula | `UNIQUE (aula_id, aluno_id)`, e a falta já contada não pode ser desfeita reservando de novo |
| Vaga livre a menos de 30 minutos | Fica para quem reservar primeiro, mesmo com gente na fila; a fila expira no início da aula | RN10 diz que a fila não anda, não que a vaga fica fechada |
| Presença e falta | Check-in de 30 minutos antes até o fim; quem não fez vira `FALTA` no fim da aula, pelo agendador | RF09 não dizia a janela |
| Penalidade (RN11) | Começa na terceira falta, dura 7 dias e não se acumula enquanto está ativa | Conta faltas e cancelamentos tardios dos últimos 30 dias |
| Plano Fora do Pico em aulas | Vale o horário de início da aula | É o mesmo critério da catraca, aplicado ao momento em que o aluno entra |
| Clientes da entrada | O tipo da chave (app, painel, catraca, gateway de pagamento) define os prefixos que ela alcança | Seção 17, controle de acesso, sem login de usuário no MVP |
| Cabeçalhos de identidade | A entrada apaga `X-Api-Key`, `X-Pulso-Cliente` e `X-Pulso-Catraca` recebidos e preenche os seus | Os serviços confiam nesses cabeçalhos |
| Limite de taxa | 120 requisições por minuto por chave, em memória, com `Retry-After` | Cada instância da entrada conta as suas; basta para o robô de reservas da seção 17 |
| Serviço fora do ar | Conexão recusada, tempo esgotado e nome que não resolve dão 503 | No Compose, um contêiner parado também some do DNS |
| Catraca sem conexão | A lista já vem filtrada; a catraca confere só a faixa de horário e a passagem dupla, e guarda também as negadas | RN15 manda registrar toda tentativa |
| Teste de ponta a ponta | Os quatro serviços na mesma JVM, cada um com seu `application.yml`, usuário e porta, conversando em HTTP | Compartilham só o relógio, para o roteiro andar de 10/11 a 18/12 |
| Duas instâncias do Acesso | `deploy.replicas: 2` no Compose; o DNS do Docker distribui | Nada fica em memória no Acesso, então qualquer instância responde |
