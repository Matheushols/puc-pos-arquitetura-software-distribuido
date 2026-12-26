# Aval: concessão de empréstimo pessoal (backend orientado a orquestração de serviços)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em orquestração de serviços**
> Sétimo backend da série do curso. O domínio segue as plataformas de crédito pessoal digital que já existem no mercado, como as fintechs de crédito e os bancos digitais: o cliente pede um valor pelo app, passa por análise e recebe o dinheiro por PIX. O nome "Aval", as pessoas, as taxas e os sistemas externos deste documento são fictícios.
> **Tecnologias combinadas:** Temporal (motor de orquestração), PostgreSQL, Spring Boot, WireMock (simula birô de crédito, verificação de identidade, assinatura digital e PIX) e Docker Compose.

**Status:** implementado. Treze módulos Maven com testes (fluxo no servidor de teste do Temporal com tempo avançado, serviços contra PostgreSQL em Testcontainers e WireMock, regras de arquitetura), sistema completo no Docker Compose e roteiro da seção 19.8 conferido de ponta a ponta. Como rodar na [seção 24](#24-como-rodar); diferenças em relação a esta especificação na [seção 25](#25-decisões-de-implementação).

> **Aviso:** as taxas, regras de política de crédito e alíquotas de IOF deste documento servem para o exemplo didático. Numa implementação real, as alíquotas de IOF e as regras de cálculo do custo efetivo total precisam ser conferidas na legislação e nas normas do Banco Central vigentes.

---

## English

**Aval** is a personal loan platform. It takes a request through identity check, credit bureau, fraud rules, credit decision, offer, contract signature and payout through PIX, the Brazilian instant payment system. The process can take two minutes or three days, and a Temporal workflow keeps its state even if the servers restart.

**Tech stack:** Java 21, Spring Boot, Temporal, PostgreSQL, WireMock, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Durable workflow:** it waits hours for an analyst or a customer and resumes after a restart.
- **Saga with compensations:** if a step fails, the previous ones are undone in the right order.
- **No duplicate payouts:** activities are idempotent, and a parallel test confirms that only one PIX is sent.
- **Encrypted workflow history,** which protects customer data in the orchestrator.
- **Time-skipping tests:** a 72-hour wait runs in milliseconds.
- **Replay tests** detect workflow changes that would break loans already in progress.

The credit bureau, identity check, digital signature and PIX are simulated, and the rates and taxes are examples.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify                 # all tests
cp .env.exemplo .env          # change the passwords, secrets and keys
docker compose up --build
```

The API documentation is at `http://localhost:8080/swagger-ui.html`, and the Temporal dashboard is at `http://localhost:8233`.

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
7. [Arquitetura orientada a orquestração de serviços](#7-arquitetura-orientada-a-orquestração-de-serviços)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [O fluxo orquestrado](#9-o-fluxo-orquestrado)
10. [Saga e compensações](#10-saga-e-compensações)
11. [ADR-007: adotar orquestração com Temporal para a concessão de crédito](#11-adr-007-adotar-orquestração-com-temporal-para-a-concessão-de-crédito)
12. [Estrutura de repositório e pacotes](#12-estrutura-de-repositório-e-pacotes)
13. [Ciclos de vida](#13-ciclos-de-vida)
14. [API REST](#14-api-rest)
15. [Exemplo completo: R$ 10.000 em 12 parcelas](#15-exemplo-completo-r-10000-em-12-parcelas)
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

Conceder um empréstimo é um processo longo, com muitas etapas **em ordem**, várias áreas da empresa e vários sistemas externos:

1. cadastrar ou atualizar o cliente;
2. confirmar a identidade (documento e selfie);
3. consultar o birô de crédito;
4. passar pelo antifraude;
5. aplicar a política de crédito e decidir: aprovar, recusar ou mandar para um analista;
6. calcular a oferta: taxa, parcelas, IOF e custo efetivo total;
7. esperar o cliente aceitar;
8. gerar o contrato e coletar a assinatura digital;
9. depositar o dinheiro por PIX;
10. criar o cronograma de parcelas.

O processo pode durar dois minutos ou três dias, porque às vezes espera um analista ou o próprio cliente. E se algo falha no fim, por exemplo o PIX não sai depois do contrato assinado, é preciso **desfazer** o que já foi feito, na ordem certa, sem deixar dinheiro reservado nem contrato pendurado.

### 1.2 Proposta

O **Aval** tem um **orquestrador**: um componente que conhece o processo inteiro, chama cada serviço na hora certa, espera as respostas (de sistemas e de pessoas), decide o caminho e, quando algo dá errado, executa as **compensações**. O estado do processo é guardado pelo motor de orquestração, e por isso um pedido sobrevive a quedas e reinícios do servidor.

### 1.3 O que vem do mercado

| Funcionalidade comum em crédito pessoal digital | No Aval (MVP) |
|---|---|
| Pedido 100% pelo app | Sim |
| Verificação de identidade com documento e selfie | Sim, com provedor simulado |
| Consulta ao birô de crédito (score) | Sim, com birô simulado |
| Aprovação automática para casos claros e mesa de análise para os outros | Sim |
| Oferta com parcela, IOF e custo efetivo total antes do aceite | Sim |
| Contrato com assinatura eletrônica | Sim, com provedor simulado |
| Depósito por PIX na conta do cliente | Sim, com PIX simulado |
| Acompanhamento do pedido etapa por etapa | Sim |
| Direito de arrependimento em 7 dias | Não no MVP (ver [seção 21](#21-evolução-nas-próximas-unidades)) |
| Cobrança das parcelas, renegociação, garantia | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Cliente** | Pede o empréstimo, envia documento e selfie, aceita a oferta, assina o contrato, informa a chave PIX |
| **Analista de crédito** | Decide os pedidos que caem na análise manual |
| **Operação** | Acompanha os processos em andamento e trata exceções |
| **Birô de crédito** (externo, simulado) | Devolve score e restrições do CPF |
| **Provedor de identidade** (externo, simulado) | Confere documento e selfie |
| **Provedor de assinatura** (externo, simulado) | Coleta a assinatura e avisa por *callback* |
| **Provedor PIX** (externo, simulado) | Executa o depósito |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- O processo de concessão completo, de ponta a ponta, conduzido por um orquestrador no **Temporal**
- Serviços organizados na **taxonomia** do estilo: serviço de negócio, orquestração, serviços corporativos, serviço de aplicação e serviço de infraestrutura
- Tarefa humana (análise manual), esperas com tempo limite e compensações
- Painel do Temporal para acompanhar cada processo
- Docker Compose com tudo, incluindo os sistemas externos simulados

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Login real e biometria | Foco no estilo | Evolução de segurança |
| Integrações reais (birô, identidade, assinatura, PIX) | Contratos comerciais | Troca das URLs do WireMock pelas reais |
| Cobrança das parcelas | Outro processo, de longa duração (12 meses) | Um segundo fluxo orquestrado |
| Arrependimento em 7 dias | Fluxo de devolução do valor | Evolução |
| Barramento corporativo (ESB) | É a forma histórica do estilo, discutida na seção 7, mas não é necessária | — |

---

## 4. Requisitos funcionais

| ID | Requisito | Serviço | Prioridade |
|---|---|---|---|
| RF01 | Simular um empréstimo sem compromisso | Simulador (aplicação) | M |
| RF02 | Solicitar um empréstimo: valor, prazo, renda e chave PIX | Solicitações (negócio) | M |
| RF03 | Consultar a situação do pedido etapa por etapa | Solicitações (negócio) | M |
| RF04 | Enviar documento e selfie | Clientes (corporativo) | M |
| RF05 | Decidir pedidos em análise manual | Análise de Crédito (corporativo) | M |
| RF06 | Aceitar ou recusar a oferta | Solicitações (negócio) | M |
| RF07 | Receber o *callback* de assinatura | Contratos (corporativo) | M |
| RF08 | Informar nova chave PIX quando o depósito falhar | Solicitações (negócio) | M |
| RF09 | Cancelar o pedido antes da assinatura | Solicitações (negócio) | M |
| RF10 | Gerar o cronograma de parcelas depois do depósito | Contratos (corporativo) | M |
| RF11 | Notificar o cliente a cada mudança de etapa | Infraestrutura | M |
| RF12 | Registrar trilha de auditoria de cada decisão | Infraestrutura | M |
| RF13 | Ver no painel o histórico completo de cada processo | Temporal | M |

---

## 5. Regras de negócio

### Pedido

- **RN01: limites.** Valor de R$ 1.000,00 a R$ 50.000,00. Prazo de 6 a 24 meses. Idade de 18 a 75 anos. Renda mensal declarada de pelo menos R$ 1.500,00.
- **RN02: um pedido em andamento por CPF.** Não pode haver dois processos de concessão ativos para o mesmo CPF.

### Política de crédito

- **RN03: faixas de score.** A taxa mensal depende do score do birô:

  | Score | Decisão | Taxa ao mês |
  |---|---|---|
  | abaixo de 500 | Recusa | — |
  | 500 a 649 | Aprovável | 4,99% |
  | 650 a 799 | Aprovável | 3,49% |
  | 800 ou mais | Aprovável | 2,49% |

- **RN04: restrições.** CPF com restrição ativa no birô é recusado.
- **RN05: comprometimento de renda.** A parcela não pode passar de **30% da renda** declarada. Se passar, a oferta é recalculada com o **maior valor** que respeite o limite, mantendo o prazo pedido.
- **RN06: análise manual.** O pedido vai para um analista quando o valor pedido é **maior que 2 vezes a renda** ou quando o antifraude devolve `ATENCAO`. Antifraude `ALTO_RISCO` é recusa automática.
- **RN07: prazo do analista.** O analista tem **24 horas**. Sem decisão, o pedido é recusado com o motivo "não foi possível concluir a análise" e o cliente pode pedir de novo.

### Oferta

- **RN08: parcela fixa (Tabela Price).** `parcela = valor × i / (1 − (1 + i)^−n)`, arredondada para 2 casas. A última parcela absorve a diferença de arredondamento.
- **RN09: IOF.** Para o exemplo, usa-se a regra de IOF de operações de crédito para pessoa física: **0,0082% ao dia** sobre cada amortização, pelos dias entre a liberação e o vencimento (limitado a 365 dias), mais **0,38% fixo** sobre o valor. O IOF é **descontado do valor liberado**.
- **RN10: custo efetivo total (CET).** A oferta mostra o CET mensal e anual, calculado como a taxa que iguala o valor líquido liberado às parcelas, descontadas pelos dias até cada vencimento. Nesta especificação, usa-se a convenção simplificada de meses de 30 dias.
- **RN11: validade da oferta.** O cliente tem **72 horas** para aceitar. Depois disso, a oferta expira.
- **RN12: vencimentos.** A primeira parcela vence um mês depois da liberação, no mesmo dia do mês.

### Contrato e depósito

- **RN13: reserva de caixa.** Quando o cliente aceita, o valor é **reservado** no caixa da empresa, para garantir que o dinheiro exista na hora do PIX.
- **RN14: assinatura.** O cliente tem **48 horas** para assinar. Sem assinatura, o contrato é cancelado e a reserva de caixa, liberada.
- **RN15: depósito.** O PIX vai para a chave informada, que precisa pertencer ao CPF do cliente. Falhas temporárias têm 3 novas tentativas. Falha definitiva (chave inexistente, conta encerrada, titular diferente) abre um prazo de **24 horas** para o cliente informar outra chave.
- **RN16: compensação.** Se o depósito não acontecer, todos os passos com efeito são desfeitos na ordem inversa: envelope de assinatura cancelado, contrato cancelado, reserva de caixa liberada. Nenhum contrato fica ativo sem dinheiro entregue.
- **RN17: cronograma.** O cronograma de parcelas só é criado **depois** da confirmação do PIX.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Confiabilidade: queda do servidor no meio do processo**

| Parte | Valor |
|---|---|
| Fonte | Falha de infraestrutura |
| Estímulo | O processo do orquestrador é reiniciado com 500 pedidos em andamento |
| Artefato | Fluxo de concessão |
| Ambiente | Operação normal |
| Resposta | Cada pedido continua do ponto em que parou, sem repetir passos com efeito (nenhum PIX em dobro) |
| Medida | 100% dos pedidos retomados, zero passos duplicados |

**Consistência: falha no último passo**

| Parte | Valor |
|---|---|
| Fonte | Provedor PIX |
| Estímulo | Recusa o depósito porque a conta do cliente foi encerrada |
| Artefato | Fluxo de concessão |
| Ambiente | Contrato já assinado e caixa reservado |
| Resposta | O cliente é avisado. Sem nova chave em 24 h, as compensações desfazem contrato e reserva |
| Medida | Zero contratos ativos sem depósito. Zero reservas de caixa esquecidas |

**Modificabilidade: nova etapa no processo**

| Parte | Valor |
|---|---|
| Fonte | Área de risco |
| Estímulo | Incluir uma consulta a um segundo birô para valores acima de R$ 20.000,00 |
| Artefato | Orquestrador |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Um passo novo no fluxo e uma operação nova no serviço de Análise de Crédito. Os outros serviços não mudam |
| Medida | Mudança em dois módulos |

**Rastreabilidade: por que este pedido foi recusado?**

| Parte | Valor |
|---|---|
| Fonte | Ouvidoria |
| Estímulo | Cliente pergunta por que o pedido foi recusado |
| Artefato | Histórico do processo e auditoria |
| Ambiente | Até 5 anos depois |
| Resposta | O histórico mostra cada passo, cada resposta e a regra que decidiu |
| Medida | Resposta em menos de 5 minutos |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Tempo de resposta | Os pedidos aprovados automaticamente chegam à oferta em menos de 30 s |
| Idempotência | Toda chamada com efeito (reservar caixa, gerar contrato, PIX) leva uma chave de idempotência derivada do id do processo e do passo |
| Correção | Dinheiro em `BigDecimal`. Datas de vencimento em `LocalDate` |
| Privacidade (LGPD) | CPF, renda e score não aparecem nos logs. O histórico do Temporal guarda só identificadores e decisões, não documentos nem selfies |

---

## 7. Arquitetura orientada a orquestração de serviços

### 7.1 O estilo

Richards e Ford descrevem a **arquitetura orientada a serviços dirigida por orquestração** (*orchestration-driven service-oriented architecture*) como um estilo que nasceu no fim dos anos 1990, quando as empresas buscavam **reutilizar** ao máximo os seus serviços. Ele organiza os serviços numa **taxonomia** de camadas, e um **motor de orquestração** costura os serviços para formar os processos de negócio.

| Camada da taxonomia | O que é | No Aval |
|---|---|---|
| **Serviços de negócio** | Pontos de entrada que representam ações de negócio. Não têm lógica própria: só iniciam o processo | `servico-solicitacoes`: "Solicitar empréstimo", "Aceitar oferta", "Informar nova chave PIX" |
| **Motor de orquestração** | Define como os serviços corporativos se combinam para cumprir um processo de negócio. Guarda o estado, faz as decisões e controla as transações | Temporal + `orquestrador` (o fluxo `ConcessaoWorkflow`) |
| **Serviços corporativos** (*enterprise services*) | Comportamentos de grão fino, pensados para **reutilização** pela empresa inteira | `servico-clientes`, `servico-credito`, `servico-contratos`, `servico-pagamentos` |
| **Serviços de aplicação** | Serviços de uso único, sem pretensão de reutilização | `servico-simulador` |
| **Serviços de infraestrutura** | Preocupações operacionais: monitoramento, log, auditoria, notificação | `servico-infra` (notificações e auditoria) |
| **Barramento** (historicamente, um ESB) | Mediação de protocolos e mensagens entre tudo | Não há ESB. Chamadas HTTP diretas das atividades do Temporal aos serviços |

### 7.2 A crítica ao estilo e como o Aval responde

Richards e Ford são duros com este estilo, e a crítica é parte do conteúdo. O Aval não ignora os problemas: mostra onde eles aparecem e o que foi feito.

| Problema apontado por Richards e Ford | Onde aparece no Aval | Resposta do Aval |
|---|---|---|
| **A reutilização vira acoplamento.** Um serviço corporativo compartilhado por muitos processos passa a ser mudado por todos, com risco de quebrar qualquer um | O `servico-clientes` é usado pela concessão e seria usado também por cobrança, cartão e conta | Contratos de API versionados (`/v1`, `/v2`) e testes de contrato para cada consumidor. Só o que é realmente corporativo vira corporativo (o simulador, por exemplo, ficou como serviço de aplicação) |
| **O orquestrador vira gargalo e ponto único de falha** | Todo pedido passa pelo `ConcessaoWorkflow` | O Temporal guarda o estado de forma durável e roda vários *workers* em paralelo. Se um cai, outro continua o mesmo processo |
| **Particionamento técnico:** um conceito de negócio fica espalhado em várias camadas | "Empréstimo" está no serviço de negócio, no orquestrador, em Crédito, Contratos e Pagamentos | Aceito. Uma mudança no conceito de empréstimo pode atravessar vários serviços. É o preço do estilo, e o motivo de os microsserviços (próximo tema) dividirem por domínio |
| **Transações distribuídas** e o custo da coordenação | Reserva de caixa, contrato e PIX estão em serviços diferentes | Saga com compensações explícitas (seção 10), em vez de transação distribuída |
| **Lógica de negócio no orquestrador** | Tentação de colocar a política de crédito no fluxo | A política fica no `servico-credito`. O fluxo só lê a decisão (`APROVAR`, `MANUAL`, `RECUSAR`) e escolhe o caminho |

### 7.3 Orquestração e coreografia: Volta e Aval lado a lado

| | Coreografia (Volta, topologia *broker*) | Orquestração (Aval, topologia *mediator*) |
|---|---|---|
| Quem conhece o fluxo | Ninguém. Ele existe na soma das reações | O orquestrador |
| Como os serviços se falam | Publicam fatos num broker | O orquestrador chama cada um e espera a resposta |
| Ordem dos passos | Não garantida entre tópicos | Garantida pelo fluxo |
| Tratamento de erro | Cada consumidor por conta própria | Centralizado, com compensações |
| Visibilidade | Montada a partir dos eventos | Nativa: o painel mostra cada processo e em que passo ele está |
| Adicionar uma reação nova | Fácil: novo consumidor | Exige mudar o fluxo |
| Quando escolher | Reações independentes que crescem com o tempo | Processo com ordem rígida, decisões, esperas longas e compensações |

### 7.4 Comparação com os estilos anteriores

| | Camadas | Pipeline | Microkernel | Serviços | Eventos | Espaços | **Orquestração** |
|---|---|---|---|---|---|---|---|
| Projeto | Rango | Lastro | Despacha | Pulso | Volta | Plateia | **Aval** |
| Divisão | Técnica | Etapas | Núcleo e plugins | Domínio | Reações | Unidades idênticas | **Taxonomia de serviços** |
| Coordenação | Chamadas | Ordem dos filtros | Núcleo | Chamador | Ninguém | Grade | **Orquestrador central** |
| Processos de dias | Não | Não | Não | Não | Indiretamente | Não | **Sim, nativo** |
| Compensação | Transação local | Transação local | Transação local | Transação local | Eventos de estorno | — | **Saga explícita** |

### 7.5 Pontos fortes e fracos

| Pontos fortes para o Aval | Pontos fracos (aceitos ou tratados) |
|---|---|
| **Controle do fluxo:** ordem, decisões e esperas num lugar só | **Acoplamento** ao orquestrador e aos serviços corporativos compartilhados |
| **Processos longos e duráveis:** dias de espera sem segurar recursos | **Desempenho:** cada passo é uma chamada remota coordenada |
| **Compensações explícitas** | **Implantabilidade e testabilidade:** uma mudança no fluxo precisa de testes que atravessam vários serviços |
| **Visibilidade e auditoria:** histórico completo de cada processo | **Complexidade operacional:** motor de orquestração, banco dele e vários serviços |
| **Reutilização** dos serviços corporativos por outros processos | **Particionamento técnico:** o conceito de empréstimo fica espalhado |

---

## 8. Visão arquitetural da solução

### 8.1 Topologia em camadas da taxonomia

```mermaid
flowchart TB
    app([App do cliente])
    painel([Painel do analista])
    ops([Operação])

    entrada["API de entrada"]

    subgraph negocio [Serviços de negócio]
        sol["Solicitações<br/>solicitar, aceitar, nova chave, cancelar"]
    end

    subgraph orquestracao [Motor de orquestração]
        temporal[("Temporal Server<br/>estado durável dos processos")]
        orq["Orquestrador<br/>ConcessaoWorkflow + atividades"]
        ui["Temporal UI"]
    end

    subgraph corporativos [Serviços corporativos]
        cli[Clientes]
        cred[Análise de Crédito]
        cont[Contratos]
        pag[Pagamentos]
    end

    subgraph aplicacao [Serviços de aplicação]
        sim[Simulador]
    end

    subgraph infra [Serviços de infraestrutura]
        inf["Infra<br/>notificações e auditoria"]
    end

    subgraph externos ["Sistemas externos (WireMock)"]
        bir[Birô de crédito]
        idt[Provedor de identidade]
        ass[Provedor de assinatura]
        pix[Provedor PIX]
    end

    app --> entrada
    painel --> entrada
    entrada --> sol
    entrada --> cred
    entrada --> sim
    ops --> ui --> temporal

    sol -->|"inicia e envia sinais"| temporal
    temporal <-->|tarefas| orq
    orq --> cli & cred & cont & pag & sim & inf

    cli --> idt
    cred --> bir
    cont --> ass
    pag --> pix
    ass -.->|callback| cont
    cont -.->|"sinal: assinado"| temporal
```

**Repare:** os serviços corporativos **não se chamam entre si**. Quem combina os serviços é sempre o orquestrador. O serviço de negócio também não chama os corporativos: ele só inicia o processo e repassa ao orquestrador as ações do cliente (sinais).

### 8.2 O fluxo de concessão (visão de processo)

```mermaid
flowchart TD
    inicio([Pedido recebido]) --> cad[Cadastrar ou atualizar cliente]
    cad --> idv{Identidade<br/>confirmada?}
    idv -- não --> recusa1([Recusado: identidade])
    idv -- sim --> bir[Consultar birô]
    bir --> af[Antifraude]
    af --> pol{Política de crédito}
    pol -- RECUSAR --> recusa2([Recusado: política])
    pol -- MANUAL --> analista[/"Tarefa humana:<br/>analista decide<br/>(até 24 h)"/]
    analista -- recusa ou tempo esgotado --> recusa3([Recusado: análise])
    analista -- aprova --> oferta
    pol -- APROVAR --> oferta[Calcular oferta]
    oferta --> aceite[/"Esperar aceite<br/>(até 72 h)"/]
    aceite -- recusa ou tempo esgotado --> fim1([Oferta expirada ou recusada])
    aceite -- aceita --> reserva[Reservar caixa]
    reserva --> contrato[Gerar contrato]
    contrato --> assin[/"Esperar assinatura<br/>(até 48 h)"/]
    assin -- tempo esgotado --> comp1[[Compensar:<br/>cancelar envelope,<br/>cancelar contrato,<br/>liberar caixa]] --> fim2([Expirado: sem assinatura])
    assin -- assinado --> pixs[PIX com até 3 novas tentativas]
    pixs -- falha definitiva --> chave[/"Esperar nova chave<br/>(até 24 h)"/]
    chave -- nova chave --> pixs
    chave -- tempo esgotado --> comp2[[Compensar:<br/>cancelar envelope,<br/>cancelar contrato,<br/>liberar caixa]] --> fim3([Cancelado: depósito falhou])
    pixs -- pago --> crono[Gerar cronograma de parcelas]
    crono --> fim4([Concluído])
```

As caixas inclinadas são **esperas**: o processo fica parado, sem consumir recurso, até chegar um sinal ou vencer o prazo. As caixas duplas são **compensações**.

### 8.3 Diagrama de entidades: o orquestrador e os contratos das atividades

```mermaid
classDiagram
    direction LR

    class ConcessaoWorkflow {
        <<interface Temporal>>
        +executar(PedidoConcessao) ResultadoConcessao
        +decisaoAnalista(DecisaoAnalista) sinal
        +aceite(RespostaOferta) sinal
        +assinaturaConcluida(String envelopeId) sinal
        +novaChavePix(String chave) sinal
        +cancelar(String motivo) sinal
        +situacao() SituacaoConcessao consulta
    }
    class ConcessaoWorkflowImpl {
        -SituacaoConcessao situacao
        -Saga saga
        -Optional~DecisaoAnalista~ decisao
        -Optional~RespostaOferta~ resposta
        -boolean assinado
        -Optional~String~ novaChave
    }

    class ClientesAtividades {
        <<interface>>
        +cadastrar(DadosCliente) ClienteId
        +verificarIdentidade(ClienteId) ResultadoIdentidade
    }
    class CreditoAtividades {
        <<interface>>
        +consultarBiro(ClienteId) ResultadoBiro
        +avaliarFraude(PedidoConcessao) NivelRisco
        +aplicarPolitica(Entrada) DecisaoPolitica
        +abrirAnaliseManual(PedidoId, Motivo) TarefaId
    }
    class SimuladorAtividades {
        <<interface>>
        +calcularOferta(ParametrosOferta) Oferta
    }
    class PagamentosAtividades {
        <<interface>>
        +reservarCaixa(PedidoId, BigDecimal) ReservaId
        +liberarCaixa(ReservaId)
        +depositarPix(PedidoId, Chave, BigDecimal) ResultadoPix
    }
    class ContratosAtividades {
        <<interface>>
        +gerarContrato(Oferta, ClienteId) ContratoId
        +enviarParaAssinatura(ContratoId) EnvelopeId
        +cancelarEnvelope(EnvelopeId)
        +cancelarContrato(ContratoId)
        +ativarComCronograma(ContratoId, LocalDate) Cronograma
    }
    class InfraAtividades {
        <<interface>>
        +notificar(ClienteId, Mensagem)
        +auditar(PedidoId, Passo, Detalhe)
    }

    class PedidoConcessao {
        <<record>>
        +UUID pedidoId
        +String cpf
        +BigDecimal valor
        +int prazoMeses
        +BigDecimal renda
        +String chavePix
    }
    class Oferta {
        <<record>>
        +BigDecimal valorSolicitado
        +BigDecimal taxaMensal
        +int parcelas
        +BigDecimal valorParcela
        +BigDecimal iof
        +BigDecimal valorLiberado
        +BigDecimal cetMensal
        +BigDecimal cetAnual
        +Instant validaAte
    }
    class DecisaoPolitica {
        <<record>>
        +Resultado resultado
        +BigDecimal taxaMensal
        +BigDecimal valorMaximo
        +List~String~ motivos
    }
    class Saga {
        <<Temporal>>
        +addCompensation(Runnable)
        +compensate()
    }

    ConcessaoWorkflowImpl ..|> ConcessaoWorkflow
    ConcessaoWorkflowImpl --> ClientesAtividades
    ConcessaoWorkflowImpl --> CreditoAtividades
    ConcessaoWorkflowImpl --> SimuladorAtividades
    ConcessaoWorkflowImpl --> PagamentosAtividades
    ConcessaoWorkflowImpl --> ContratosAtividades
    ConcessaoWorkflowImpl --> InfraAtividades
    ConcessaoWorkflowImpl *-- Saga
    ConcessaoWorkflowImpl ..> PedidoConcessao
    SimuladorAtividades ..> Oferta
    CreditoAtividades ..> DecisaoPolitica
```

**Como ler:**

- As interfaces `*Atividades` são o **contrato** entre o orquestrador e cada serviço. A implementação delas, no módulo do orquestrador, só faz a chamada HTTP ao serviço correspondente, com tempo limite, novas tentativas e chave de idempotência.
- `ConcessaoWorkflowImpl` tem **só a sequência e as decisões de caminho**. Nenhuma regra de crédito, cálculo de juros ou formato de contrato fica nele (seção 7.2).
- Os métodos marcados como `sinal` recebem eventos de fora durante a execução (o cliente aceitou, o analista decidiu). `consulta` responde ao app sem alterar o processo.

### 8.4 Diagrama de entidades persistidas (um banco por serviço)

```mermaid
erDiagram
    CLIENTE ||--o{ VERIFICACAO_IDENTIDADE : passa
    CLIENTE {
        uuid id PK "aval_clientes"
        char cpf UK
        varchar nome
        date nascimento
        varchar email
        varchar telefone
    }
    VERIFICACAO_IDENTIDADE {
        uuid id PK "aval_clientes"
        uuid cliente_id FK
        varchar resultado
        varchar provedor_ref
        timestamp verificada_em
    }

    CONSULTA_BIRO ||--o| DECISAO_CREDITO : alimenta
    CONSULTA_BIRO {
        uuid id PK "aval_credito"
        uuid pedido_id
        int score
        boolean restricao
        timestamp consultada_em
    }
    DECISAO_CREDITO {
        uuid id PK "aval_credito"
        uuid pedido_id UK
        varchar resultado
        decimal taxa_mensal
        decimal valor_maximo
        varchar motivos
        varchar versao_politica
    }
    ANALISE_MANUAL {
        uuid id PK "aval_credito"
        uuid pedido_id UK
        varchar motivo
        varchar status
        varchar analista
        varchar parecer
        timestamp aberta_em
        timestamp decidida_em
    }

    CONTRATO ||--o{ PARCELA : tem
    CONTRATO {
        uuid id PK "aval_contratos"
        uuid pedido_id UK
        uuid cliente_id
        decimal valor
        decimal taxa_mensal
        int parcelas
        decimal valor_parcela
        decimal iof
        decimal valor_liberado
        decimal cet_anual
        varchar status
        varchar envelope_id
        date liberado_em
    }
    PARCELA {
        uuid id PK "aval_contratos"
        uuid contrato_id FK
        int numero
        date vencimento
        decimal valor
        decimal juros
        decimal amortizacao
        decimal saldo_devedor
    }

    RESERVA_CAIXA ||--o{ TRANSFERENCIA_PIX : financia
    RESERVA_CAIXA {
        uuid id PK "aval_pagamentos"
        uuid pedido_id UK
        decimal valor
        varchar status
        timestamp criada_em
        timestamp liberada_em
    }
    TRANSFERENCIA_PIX {
        uuid id PK "aval_pagamentos"
        uuid reserva_id FK
        varchar chave_destino_cifrada
        decimal valor
        varchar status
        varchar motivo_falha
        varchar id_fim_a_fim UK
        varchar chave_idempotencia UK
    }

    PEDIDO {
        uuid id PK "aval_solicitacoes"
        char cpf
        decimal valor
        int prazo
        varchar workflow_id UK
        varchar situacao_resumo
        timestamp criado_em
    }

    AUDITORIA {
        bigint id PK "aval_infra"
        uuid pedido_id
        varchar passo
        varchar detalhe
        varchar ator
        timestamp ocorrido_em
    }
    NOTIFICACAO {
        uuid id PK "aval_infra"
        uuid cliente_id
        varchar canal
        varchar mensagem
        varchar chave_idempotencia UK
        timestamp enviada_em
    }
```

**Restrições de banco:**

- `PEDIDO`: índice único parcial em `cpf` para pedidos não finalizados, para RN02. O Temporal reforça isso: o id do processo é `concessao-{cpf}`, e a política de id impede dois processos ativos com o mesmo id.
- `RESERVA_CAIXA.pedido_id`, `CONTRATO.pedido_id`, `DECISAO_CREDITO.pedido_id`: únicos. Uma atividade repetida pelo motor não cria um segundo registro.
- `TRANSFERENCIA_PIX.chave_idempotencia`: única, no formato `{pedidoId}:pix:{tentativa-de-chave}`. Uma nova tentativa da **mesma** chave PIX não gera dois depósitos. Uma **nova** chave informada pelo cliente gera uma chave de idempotência nova.
- `DECISAO_CREDITO.versao_politica`: guarda qual versão da política decidiu, para responder à ouvidoria anos depois.

### 8.5 Sequência: caminho feliz com análise manual

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant S as Solicitações
    participant T as Temporal
    participant O as Orquestrador
    participant CR as Análise de Crédito
    participant A as Analista
    participant SI as Simulador
    participant P as Pagamentos
    participant CT as Contratos

    C->>S: POST /solicitacoes
    S->>T: inicia ConcessaoWorkflow (id concessao-{cpf})
    S-->>C: 202 + pedidoId
    T->>O: tarefa
    O->>CR: consultarBiro, avaliarFraude, aplicarPolitica
    CR-->>O: MANUAL (valor > 2× renda)
    O->>CR: abrirAnaliseManual
    Note over O,T: processo espera o sinal, sem ocupar recurso
    A->>CR: aprova no painel
    CR->>T: sinal decisaoAnalista(aprovado)
    T->>O: tarefa
    O->>SI: calcularOferta
    SI-->>O: oferta (parcela 1.034,23)
    C->>S: aceita a oferta
    S->>T: sinal aceite
    T->>O: tarefa
    O->>P: reservarCaixa (registra compensação liberarCaixa)
    O->>CT: gerarContrato e enviarParaAssinatura (registra compensações)
    C->>CT: assina (via provedor, callback)
    CT->>T: sinal assinaturaConcluida
    T->>O: tarefa
    O->>P: depositarPix 9.789,88
    P-->>O: pago
    O->>CT: ativarComCronograma
    O-->>T: concluído
```

### 8.6 Sequência: o PIX falha e as compensações desfazem tudo

```mermaid
sequenceDiagram
    autonumber
    participant O as Orquestrador
    participant P as Pagamentos
    participant CT as Contratos
    participant I as Infra
    participant T as Temporal
    actor C as Cliente

    O->>P: depositarPix
    P-->>O: falha definitiva (conta encerrada)
    O->>I: notificar "Atualize sua chave PIX em até 24 h"
    Note over O,T: espera o sinal novaChavePix ou 24 h
    T-->>O: tempo esgotado
    O->>CT: cancelarEnvelope (compensação 3)
    O->>CT: cancelarContrato (compensação 2)
    O->>P: liberarCaixa (compensação 1)
    O->>I: notificar "Pedido cancelado, nenhum valor foi cobrado"
    O->>I: auditar "compensado: depósito não realizado"
```

As compensações rodam na **ordem inversa** em que os passos foram registrados.

---

## 9. O fluxo orquestrado

### 9.1 Por que o Temporal

| Necessidade do Aval | Como o Temporal atende |
|---|---|
| Processo que dura dias | O estado do fluxo é gravado no banco do Temporal a cada passo. O código do fluxo pode "dormir" por 72 horas sem segurar *thread* nem conexão |
| Sobreviver a reinícios | Quando um *worker* volta, o Temporal reconstrói o estado do fluxo a partir do histórico (*replay*) e continua do ponto exato |
| Esperar pessoas e sistemas | **Sinais** entregam ao fluxo o aceite, a decisão do analista e o *callback* da assinatura |
| Prazos | **Timers** duráveis: "espere o sinal ou 48 horas, o que vier primeiro" |
| Chamadas que falham | **Atividades** com política de novas tentativas, tempo limite e *backoff* |
| Compensações | Classe `Saga` do SDK, que guarda as compensações e as executa em ordem inversa |
| Visibilidade | Painel web com o histórico de cada processo |

Uma alternativa forte é o **Camunda** (com BPMN, o desenho do processo em notação padrão). A escolha está na ADR da seção 11.

### 9.2 O fluxo em código (resumo)

```java
public class ConcessaoWorkflowImpl implements ConcessaoWorkflow {

    private final CreditoAtividades credito = Workflow.newActivityStub(CreditoAtividades.class, OPCOES_PADRAO);
    private final PagamentosAtividades pagamentos = Workflow.newActivityStub(PagamentosAtividades.class, OPCOES_DINHEIRO);
    // ... demais atividades

    @Override
    public ResultadoConcessao executar(PedidoConcessao pedido) {
        Saga saga = new Saga(new Saga.Options.Builder().setParallelCompensation(false).build());
        try {
            ClienteId cliente = clientes.cadastrar(pedido.dados());
            if (!clientes.verificarIdentidade(cliente).aprovada()) return recusar("IDENTIDADE");

            DecisaoPolitica decisao = credito.aplicarPolitica(credito.entradaPara(pedido, cliente));
            if (decisao.resultado() == MANUAL) {
                credito.abrirAnaliseManual(pedido.pedidoId(), decisao.motivos());
                boolean chegou = Workflow.await(Duration.ofHours(24), () -> this.decisao.isPresent());
                if (!chegou || !this.decisao.get().aprovada()) return recusar("ANALISE");
            } else if (decisao.resultado() == RECUSAR) {
                return recusar("POLITICA");
            }

            Oferta oferta = simulador.calcularOferta(ParametrosOferta.de(pedido, decisao));
            boolean respondeu = Workflow.await(Duration.ofHours(72), () -> resposta.isPresent());
            if (!respondeu || !resposta.get().aceita()) return encerrar("OFERTA_NAO_ACEITA");

            ReservaId reserva = pagamentos.reservarCaixa(pedido.pedidoId(), oferta.valorSolicitado());
            saga.addCompensation(pagamentos::liberarCaixa, reserva);

            ContratoId contrato = contratos.gerarContrato(oferta, cliente);
            saga.addCompensation(contratos::cancelarContrato, contrato);

            EnvelopeId envelope = contratos.enviarParaAssinatura(contrato);
            saga.addCompensation(contratos::cancelarEnvelope, envelope);

            if (!Workflow.await(Duration.ofHours(48), () -> assinado)) {
                saga.compensate();
                return encerrar("SEM_ASSINATURA");
            }

            String chave = pedido.chavePix();
            while (true) {
                ResultadoPix pix = pagamentos.depositarPix(pedido.pedidoId(), chave, oferta.valorLiberado());
                if (pix.pago()) break;
                infra.notificar(cliente, Mensagens.atualizeChavePix());
                novaChave = Optional.empty();
                if (!Workflow.await(Duration.ofHours(24), () -> novaChave.isPresent())) {
                    saga.compensate();
                    return encerrar("DEPOSITO_FALHOU");
                }
                chave = novaChave.get();
            }

            contratos.ativarComCronograma(contrato, Workflow.currentTimeMillis());
            return concluido(contrato);

        } catch (ActivityFailure falha) {
            saga.compensate();
            throw falha;
        }
    }
}
```

O código do fluxo precisa ser **determinístico**: nada de `LocalDate.now()`, `Random` ou chamadas HTTP diretas dentro dele. Tempo vem de `Workflow.currentTimeMillis()`, e tudo o que toca o mundo de fora é uma atividade. É essa regra que permite ao Temporal refazer o estado a partir do histórico.

### 9.3 Políticas de novas tentativas das atividades

| Grupo | Atividades | Tempo limite por tentativa | Novas tentativas | Observação |
|---|---|---|---|---|
| `OPCOES_PADRAO` | Clientes, Crédito, Simulador, Infra | 10 s | até 5, *backoff* de 1 s a 30 s | Erros de negócio (por exemplo, "CPF inválido") não são tentados de novo |
| `OPCOES_DINHEIRO` | `reservarCaixa`, `depositarPix` | 15 s | até 3 | Sempre com chave de idempotência. Falha definitiva do PIX é erro de negócio, tratada no fluxo |
| `OPCOES_COMPENSACAO` | `liberarCaixa`, `cancelarContrato`, `cancelarEnvelope` | 15 s | **sem limite**, *backoff* até 10 min | Compensação não pode desistir. Se continuar falhando, a operação é alertada |

### 9.4 Versionar o fluxo com processos em andamento

Como um processo pode durar dias, haverá pedidos em andamento quando uma versão nova do fluxo for publicada. Mudar a ordem dos passos quebraria o *replay* desses processos. O Temporal resolve com `Workflow.getVersion("consulta-segundo-biro", DEFAULT_VERSION, 1)`: processos antigos seguem o caminho antigo e processos novos seguem o novo. É o mecanismo que torna possível o cenário de modificabilidade da seção 6.

---

## 10. Saga e compensações

### 10.1 Por que saga, e não transação distribuída

Reservar caixa, gerar contrato e depositar o PIX acontecem em três bancos diferentes e num sistema externo. Uma transação única entre todos (*two-phase commit*) não é possível com o provedor PIX e seguraria bloqueios por até 48 horas, esperando a assinatura. A **saga** troca a transação única por uma sequência de transações locais, cada uma com uma **ação de compensação** que a desfaz semanticamente.

### 10.2 Tabela de passos e compensações

| Ordem | Passo | Serviço | Compensação | Observação |
|---|---|---|---|---|
| 1 | Cadastrar cliente | Clientes | nenhuma | Cadastro útil mesmo se o pedido não seguir |
| 2 | Consultas e decisão | Crédito | nenhuma | Só leitura e registro de decisão |
| 3 | Calcular oferta | Simulador | nenhuma | Sem efeito |
| 4 | **Reservar caixa** | Pagamentos | **liberar caixa** | |
| 5 | **Gerar contrato** | Contratos | **cancelar contrato** | O contrato fica com status `CANCELADO`, nunca é apagado |
| 6 | **Enviar para assinatura** | Contratos | **cancelar envelope** | Se já assinado, o envelope fica arquivado e a compensação só registra |
| 7 | **Depositar PIX** | Pagamentos | não há compensação automática | Depois do PIX pago, o processo não volta. É o **ponto sem retorno** |
| 8 | Gerar cronograma | Contratos | — | Só depois do ponto sem retorno |

### 10.3 O ponto sem retorno

Um PIX pago não se desfaz por compensação: devolver o dinheiro dependeria do cliente. Por isso o fluxo coloca o depósito **por último entre os passos com efeito** e só gera o cronograma depois dele. Depois do PIX, uma falha em `ativarComCronograma` é **tentada de novo até dar certo**, nunca compensada.

### 10.4 Propriedades das compensações

| Propriedade | Por quê |
|---|---|
| **Idempotentes** | O motor pode executar a mesma compensação mais de uma vez |
| **Comutativas com o passo original** | Se `liberarCaixa` chegar antes de `reservarCaixa` (nova tentativa atrasada), a reserva é criada já liberada. Cada serviço guarda o "pedido já compensado" pelo `pedidoId` |
| **Nunca apagam** | Compensar é registrar um novo estado (`CANCELADO`, `LIBERADA`), para a auditoria |

---

## 11. ADR-007: adotar orquestração com Temporal para a concessão de crédito

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-10 |
| **Contexto** | A concessão de crédito tem passos em ordem rígida, decisões de caminho, uma tarefa humana, esperas de até 72 horas, sistemas externos instáveis e a obrigação de nunca deixar um contrato ativo sem depósito ou uma reserva de caixa esquecida. A ouvidoria precisa explicar cada decisão. A empresa quer reutilizar Clientes, Crédito, Contratos e Pagamentos em outros produtos (cartão, conta). |
| **Decisão** | Orquestração de serviços na taxonomia do estilo (negócio, orquestração, corporativos, aplicação, infraestrutura). Motor de orquestração **Temporal**, com o fluxo escrito em Java, saga com compensações explícitas e esperas por sinais com timers. Serviços em Spring Boot, um banco por serviço. Sistemas externos simulados com WireMock. Sem ESB. |
| **Alternativas consideradas** | **Coreografia por eventos (como o Volta):** cada serviço reagiria sozinho, mas a ordem rígida, as esperas e as compensações ficariam espalhadas e difíceis de explicar. **Camunda 8 com BPMN:** o processo desenhado em notação padrão é ótimo para a área de negócio ler e tem tarefas humanas prontas, mas a infraestrutura local é mais pesada e a licença da versão autogerenciada para produção precisa ser avaliada. **Fluxo à mão com tabela de estados e agendador:** sem dependência externa, mas reconstruir timers duráveis, novas tentativas, versionamento e painel é reinventar um motor de orquestração. **ESB clássico:** é a forma histórica do estilo, mas acrescenta uma camada de mediação que o Aval não precisa. |
| **Consequências** | (+) Fluxo explícito num lugar só. Processos longos e duráveis. Compensações garantidas. Histórico completo para auditoria. Serviços corporativos reutilizáveis. (−) Dependência do Temporal (mais um sistema para operar e um banco para ele). Acoplamento dos serviços ao contrato das atividades. Regra de determinismo no código do fluxo exige disciplina. Reavaliar Camunda se a área de negócio precisar desenhar e alterar os processos sozinha. |

---

## 12. Estrutura de repositório e pacotes

```
aval/
├── docker-compose.yml
├── .env.exemplo
├── docker/
│   ├── Dockerfile
│   ├── db/init/01_bancos.sql
│   └── wiremock/mappings/            (birô, identidade, assinatura, PIX)
├── pom.xml
├── aval-contratos-api/               (records trocados entre orquestrador e serviços)
├── aval-entrada/                     (Spring Cloud Gateway)
├── servico-solicitacoes/             (negócio)
├── aval-orquestrador/                (motor: fluxo + implementação das atividades)
│   └── br/pucminas/aval/orquestrador
│       ├── fluxo/        ConcessaoWorkflow, ConcessaoWorkflowImpl
│       ├── atividades/   ClientesAtividadesHttp, CreditoAtividadesHttp, ...
│       └── worker/       registro do worker na fila "concessao"
├── servico-clientes/                 (corporativo)
├── servico-credito/                  (corporativo: birô, antifraude, política, análise manual)
├── servico-contratos/                (corporativo)
├── servico-pagamentos/               (corporativo)
├── servico-simulador/                (aplicação)
└── servico-infra/                    (infraestrutura: notificações e auditoria)
```

**Regras de dependência** (ArchUnit e Maven):

1. Nenhum serviço corporativo depende de outro serviço corporativo.
2. Só `aval-orquestrador` e `servico-solicitacoes` dependem do SDK do Temporal. Os serviços corporativos não sabem que são orquestrados, o que permite reutilizá-los por outros processos.
3. `ConcessaoWorkflowImpl` não importa nada de `java.time.LocalDate.now`, `java.util.Random`, `java.net` nem clientes HTTP (regra de determinismo).
4. O pacote `fluxo` não contém regras de crédito: não importa nada do domínio de crédito além de `DecisaoPolitica`.

---

## 13. Ciclos de vida

### 13.1 Situação do pedido (vista pelo cliente)

```mermaid
stateDiagram-v2
    [*] --> EM_ANALISE: pedido recebido
    EM_ANALISE --> ANALISE_MANUAL: política devolveu MANUAL
    EM_ANALISE --> OFERTA_DISPONIVEL: aprovado automaticamente
    EM_ANALISE --> RECUSADO: identidade, política ou fraude
    ANALISE_MANUAL --> OFERTA_DISPONIVEL: analista aprova
    ANALISE_MANUAL --> RECUSADO: analista recusa ou 24 h
    OFERTA_DISPONIVEL --> AGUARDANDO_ASSINATURA: cliente aceita
    OFERTA_DISPONIVEL --> ENCERRADO: cliente recusa ou 72 h
    AGUARDANDO_ASSINATURA --> DEPOSITANDO: assinado
    AGUARDANDO_ASSINATURA --> CANCELADO: 48 h sem assinatura (compensado)
    DEPOSITANDO --> AGUARDANDO_NOVA_CHAVE: PIX falhou de vez
    AGUARDANDO_NOVA_CHAVE --> DEPOSITANDO: nova chave
    AGUARDANDO_NOVA_CHAVE --> CANCELADO: 24 h sem chave (compensado)
    DEPOSITANDO --> CONCLUIDO: PIX pago e cronograma gerado
    RECUSADO --> [*]
    ENCERRADO --> [*]
    CANCELADO --> [*]
    CONCLUIDO --> [*]
```

### 13.2 Contrato (Contratos)

```mermaid
stateDiagram-v2
    [*] --> GERADO
    GERADO --> AGUARDANDO_ASSINATURA: enviado ao provedor
    AGUARDANDO_ASSINATURA --> ASSINADO: callback do provedor
    AGUARDANDO_ASSINATURA --> CANCELADO: compensação
    ASSINADO --> ATIVO: PIX pago, cronograma gerado
    ASSINADO --> CANCELADO: compensação (depósito falhou)
    ATIVO --> [*]
    CANCELADO --> [*]
```

### 13.3 Reserva de caixa (Pagamentos)

```mermaid
stateDiagram-v2
    [*] --> RESERVADA
    RESERVADA --> UTILIZADA: PIX pago
    RESERVADA --> LIBERADA: compensação
    UTILIZADA --> [*]
    LIBERADA --> [*]
```

---

## 14. API REST

A API externa é toda dos **serviços de negócio** e do painel do analista. Os serviços corporativos têm APIs internas, chamadas só pelas atividades do orquestrador.

| Método | Caminho | Serviço | Descrição | Sucesso |
|---|---|---|---|---|
| POST | `/api/v1/simulacoes` | Simulador | Simula sem compromisso | 200 |
| POST | `/api/v1/solicitacoes` | Solicitações | Inicia o processo de concessão | 202 |
| GET | `/api/v1/solicitacoes/{id}` | Solicitações | Situação (consulta ao fluxo) e oferta, se houver | 200 |
| POST | `/api/v1/solicitacoes/{id}/aceite` | Solicitações | `{"aceita": true}`: envia o sinal | 202 |
| POST | `/api/v1/solicitacoes/{id}/chave-pix` | Solicitações | `{"chave": "..."}`: envia o sinal | 202 |
| POST | `/api/v1/solicitacoes/{id}/cancelamento` | Solicitações | Cancela antes da assinatura | 202 |
| POST | `/api/v1/clientes/{id}/documentos` | Clientes | Documento e selfie (`multipart`) | 201 |
| GET | `/api/v1/analises?status=PENDENTE` | Crédito | Fila do analista | 200 |
| POST | `/api/v1/analises/{pedidoId}/decisao` | Crédito | `{"aprovada": true, "parecer": "..."}`: envia o sinal | 202 |
| POST | `/api/v1/assinaturas/callback` | Contratos | *Callback* do provedor de assinatura | 200 |

**APIs internas (só para o orquestrador):** `POST /interno/v1/caixa/reservas`, `POST /interno/v1/caixa/reservas/{id}/liberacao`, `POST /interno/v1/pix`, `POST /interno/v1/contratos`, `POST /interno/v1/contratos/{id}/cancelamento`, `POST /interno/v1/politica/avaliacoes` e assim por diante. Todas exigem o cabeçalho `Idempotency-Key`.

**Por que as ações do cliente respondem 202?** Porque elas não executam nada: só entregam um sinal ao fluxo. Quem decide o que acontece a seguir é o orquestrador. O app consulta `GET /solicitacoes/{id}` para ver o resultado.

---

## 15. Exemplo completo: R$ 10.000 em 12 parcelas

### 15.1 O cenário

**Lucas Andrade**, 34 anos, de Belo Horizonte, renda mensal de **R$ 4.200,00**, pede **R$ 10.000,00 em 12 parcelas** pelo app na **segunda-feira, 14/12/2026, às 9h12**.

### 15.2 Do pedido à oferta

| Hora | Passo | Serviço | Resultado |
|---|---|---|---|
| 09:12:03 | Cadastro | Clientes | Cliente existente atualizado |
| 09:12:41 | Identidade | Clientes → provedor | Documento e selfie conferem |
| 09:12:44 | Birô | Crédito → birô | Score **660**, sem restrições |
| 09:12:45 | Antifraude | Crédito | `NORMAL` |
| 09:12:45 | Política | Crédito | Faixa 650–799, taxa **3,49% ao mês**. Mas 10.000,00 > 2 × 4.200,00 = 8.400,00, então **MANUAL** (RN06) |
| 09:12:46 | Análise manual aberta | Crédito | O processo passa a esperar o sinal, por até 24 h |
| 11:40:10 | Analista aprova | Crédito → sinal | Parecer: "Holerites dos 3 últimos meses confirmam renda. Sem dívidas relevantes" |
| 11:40:11 | Oferta | Simulador | ver 15.3 |

### 15.3 A oferta

**Parcela (RN08):**

`parcela = 10.000,00 × 0,0349 / (1 − 1,0349^−12) = 1.034,23`

**Comprometimento de renda (RN05):** 1.034,23 / 4.200,00 = **24,62%**, abaixo do limite de 30%. O valor pedido é mantido.

**Cronograma (trecho):**

| Parcela | Vencimento | Dias desde a liberação | Valor | Juros | Amortização |
|---|---|---|---|---|---|
| 1 | 14/01/2027 | 31 | 1.034,23 | 349,00 | 685,23 |
| 2 | 14/02/2027 | 62 | 1.034,23 | 325,09 | 709,14 |
| … | … | … | … | … | … |
| 12 | 14/12/2027 | 365 | 1.034,26 | 34,88 | 999,38 |

A última parcela é 3 centavos maior para zerar o saldo (RN08).

**IOF (RN09), supondo a liberação em 14/12/2026:**

| Parte | Conta | Valor |
|---|---|---|
| IOF diário | soma de cada amortização × dias até o vencimento × 0,0082% | 172,12 |
| IOF adicional | 10.000,00 × 0,38% | 38,00 |
| **IOF total** | | **210,12** |

**Resumo da oferta mostrada ao Lucas:**

| Item | Valor |
|---|---|
| Valor do empréstimo | R$ 10.000,00 |
| IOF (descontado da liberação) | R$ 210,12 |
| **Valor que cai na conta** | **R$ 9.789,88** |
| Parcelas | 11 × R$ 1.034,23 e 1 × R$ 1.034,26 |
| Total a pagar | R$ 12.410,79 |
| Juros totais | R$ 2.410,79 |
| Taxa de juros | 3,49% ao mês (50,93% ao ano) |
| **CET** (RN10) | **3,80% ao mês (56,51% ao ano)** |
| Oferta válida até | 17/12/2026, 11h40 |

O CET é maior que a taxa de juros porque considera o IOF: o Lucas paga as parcelas calculadas sobre R$ 10.000,00, mas recebe R$ 9.789,88.

### 15.4 Da aceitação ao dinheiro na conta

| Hora | Passo | Serviço | Compensação registrada |
|---|---|---|---|
| 11:52:30 | Lucas aceita | Solicitações → sinal | — |
| 11:52:31 | Reserva de R$ 10.000,00 no caixa | Pagamentos | liberar caixa |
| 11:52:32 | Contrato gerado | Contratos | cancelar contrato |
| 11:52:33 | Envelope enviado para assinatura | Contratos → provedor | cancelar envelope |
| 12:05:18 | Lucas assina, o provedor avisa | Contratos → sinal | — |
| 12:05:19 | PIX de **R$ 9.789,88** | Pagamentos → provedor PIX | ponto sem retorno |
| 12:05:21 | PIX confirmado | Pagamentos | — |
| 12:05:22 | Contrato ativo e cronograma gerado (1ª parcela em 14/01/2027) | Contratos | — |
| 12:05:22 | "O dinheiro está na sua conta" | Infra | — |

**Duração total:** 2 horas e 53 minutos, quase tudo esperando o analista e o próprio Lucas. O tempo de máquina somado ficou abaixo de 10 segundos.

### 15.5 Segundo caso: o PIX falha depois da assinatura

**Marta Ribeiro** passa por todo o fluxo e assina na quarta, 16/12, às 15h. A chave PIX dela aponta para uma conta que foi encerrada.

| Hora | Passo | Resultado |
|---|---|---|
| 16/12 15:00:02 | PIX | O provedor responde "conta encerrada" (falha definitiva, sem nova tentativa) |
| 16/12 15:00:03 | Notificação | "Não conseguimos depositar. Informe outra chave PIX até 17/12 às 15h" |
| 17/12 15:00:03 | Prazo de 24 h vence sem nova chave | Início das compensações |
| 17/12 15:00:04 | Compensação 3 | Envelope arquivado (já estava assinado) |
| 17/12 15:00:05 | Compensação 2 | Contrato `CANCELADO` |
| 17/12 15:00:06 | Compensação 1 | Reserva de caixa `LIBERADA` |
| 17/12 15:00:07 | Notificação e auditoria | "Seu pedido foi cancelado. Nenhum valor foi liberado ou será cobrado" |

Se a Marta tivesse informado uma chave nova em 17/12 às 10h, o fluxo teria tentado o PIX de novo com uma chave de idempotência nova (`{pedidoId}:pix:2`) e seguido normalmente.

### 15.6 O orquestrador cai no meio do caminho

Na segunda, às 11h52m32s, entre gerar o contrato e enviar para assinatura, o contêiner do orquestrador é reiniciado. Nada se perde:

1. O Temporal já tinha gravado no histórico que `gerarContrato` terminou e qual foi o resultado.
2. O orquestrador volta, recebe a tarefa e refaz o estado do fluxo a partir do histórico (*replay*), **sem chamar de novo** `reservarCaixa` nem `gerarContrato`.
3. Continua em `enviarParaAssinatura`.

Se a queda acontecesse **durante** a chamada de `gerarContrato`, a atividade seria tentada de novo. Como a chamada leva `Idempotency-Key = {pedidoId}:contrato`, o serviço de Contratos devolve o mesmo contrato, sem criar outro.

### 15.7 No painel do Temporal

Na interface web (`http://localhost:8233`), o processo `concessao-<cpf-do-lucas>` mostra a linha do tempo com cada atividade, cada sinal recebido, os timers e as entradas e saídas de cada passo. É assim que a operação responde "em que passo está o pedido do Lucas?" e a ouvidoria responde "por que foi para análise manual?".

---

## 16. Tratamento de erros

| Situação | Onde | Resultado |
|---|---|---|
| Valor, prazo, idade ou renda fora dos limites | Solicitações | 422 antes de iniciar o processo |
| Já existe processo ativo para o CPF | Solicitações | 409 (o Temporal recusa o id duplicado) |
| Sinal enviado a processo já encerrado | Solicitações | 409 |
| Aceite depois de a oferta expirar | Solicitações | 410 |
| Birô fora do ar | Atividade `consultarBiro` | Até 5 novas tentativas. Persistindo, o pedido vai para análise manual com o motivo "birô indisponível" |
| Provedor de assinatura fora do ar ao enviar | Atividade `enviarParaAssinatura` | Novas tentativas. Se esgotar, compensação e o cliente é avisado |
| PIX: falha temporária | Atividade `depositarPix` | Até 3 novas tentativas, mesma chave de idempotência |
| PIX: falha definitiva | Fluxo | Espera nova chave por 24 h (RN15) |
| Compensação falhando | Atividade de compensação | Tenta de novo sem limite e alerta a operação. O processo fica visível no painel como "compensando" |
| Orquestrador fora do ar | Temporal | Tarefas esperam na fila. Os processos continuam quando ele volta |
| Temporal fora do ar | Solicitações | 503 ao iniciar pedidos. Nenhum processo em andamento é perdido (estado no banco do Temporal) |

---

## 17. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Aval | Tratamento |
|---|---|---|
| **Broken Access Control** | Cliente aceitando a oferta de outro, ou chamando a decisão do analista | O sinal de aceite só é aceito do cliente dono do pedido. A decisão de análise exige perfil de analista, e o analista não pode decidir pedido próprio |
| **APIs internas expostas** | `/interno/v1/pix` chamado de fora | Rotas internas fora da API de entrada, só na rede interna, com autenticação de serviço |
| **Callback forjado** | Alguém chama o *callback* dizendo que o contrato foi assinado | Assinatura do provedor verificada. O Contratos confirma o status do envelope na API do provedor antes de enviar o sinal |
| **Troca de chave PIX por terceiros** | Fraude redirecionando o depósito | A chave precisa pertencer ao CPF do cliente (consulta ao diretório de chaves pelo provedor PIX). Troca de chave dispara notificação em todos os canais |
| **Dados sensíveis (LGPD)** | Score, renda, documentos, selfie | Documentos e selfie ficam só no provedor de identidade e numa área cifrada do Clientes. O histórico do Temporal guarda identificadores e decisões. Um *codec* de dados do Temporal cifra as entradas e saídas das atividades |
| **Security Logging and Monitoring Failures** | Decisões de crédito sem trilha | Auditoria de cada passo com ator, regra e versão da política. Histórico do Temporal retido conforme a política de retenção |
| **Software and Data Integrity Failures** | Versão nova do fluxo quebrando processos em andamento | Versionamento com `Workflow.getVersion` e testes de *replay* com históricos reais antes de publicar |

---

## 18. Estratégia de testes

### 18.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Política de crédito, Price, IOF, CET | Sem Spring nem Temporal |
| Fluxo com atividades falsas | `ConcessaoWorkflowImpl` | `TestWorkflowEnvironment` do Temporal, que **avança o tempo** sem esperar de verdade: 72 h viram milissegundos |
| *Replay* | Compatibilidade de versões do fluxo | `WorkflowReplayer` com históricos exportados de processos reais |
| Contrato | APIs internas dos serviços corporativos | Testes de contrato do lado de cada serviço, usados pelas atividades |
| Integração por serviço | Cada serviço com PostgreSQL | Testcontainers |
| Ponta a ponta | Compose completo com WireMock | Roteiro da seção 19.8 |

### 18.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | 10.000,00, 12 meses, 3,49% | parcela 1.034,23, última 1.034,26, total 12.410,79 |
| T02 | IOF do T01 com liberação em 14/12/2026 | 210,12, liberado 9.789,88 |
| T03 | CET do T01 | 3,80% ao mês, 56,51% ao ano |
| T04 | Renda 2.500,00, pedido 10.000,00 em 12 meses a 3,49% | parcela acima de 30%: oferta recalculada para o maior valor com parcela ≤ 750,00 (7.251,81) |
| T05 | Score 499 | recusado sem análise manual |
| T06 | Score 660, valor ≤ 2× renda, antifraude normal | aprovado automaticamente |
| T07 | Valor > 2× renda | análise manual |
| T08 | Antifraude `ALTO_RISCO` | recusado |
| T09 | Analista não decide em 24 h | recusado (tempo avançado no teste) |
| T10 | Cliente não aceita em 72 h | encerrado, nenhuma reserva criada |
| T11 | Cliente não assina em 48 h | contrato cancelado e caixa liberado |
| T12 | PIX falha de vez e nova chave chega em 10 h | PIX pago com a nova chave |
| T13 | PIX falha de vez e nenhuma chave em 24 h | compensações na ordem 3, 2, 1 |
| T14 | Compensação `liberarCaixa` falha 4 vezes | quinta tentativa conclui, processo encerra |
| T15 | Orquestrador reiniciado depois de `gerarContrato` | `reservarCaixa` e `gerarContrato` não são chamados de novo |
| T16 | Atividade `depositarPix` repetida pelo motor | um único PIX (idempotência) |
| T17 | Segundo pedido com o mesmo CPF em andamento | 409 |
| T18 | Aceite enviado por outro cliente | 403 |
| T19 | Birô indisponível o tempo todo | análise manual com motivo "birô indisponível" |
| T20 | Fluxo v2 com passo novo e processos v1 em andamento | v1 segue o caminho antigo no *replay* |
| T21 | Fluxo usa `LocalDate.now()` | ArchUnit falha |
| T22 | Serviço corporativo chama outro serviço corporativo | ArchUnit falha |

---

## 19. Como rodar com Docker

Seguindo o padrão da série, o Aval sobe com **um comando**:

```bash
cp .env.exemplo .env
docker compose up --build
```

### 19.1 Contêineres e portas

| Contêiner | Imagem | Porta interna | Publicada no host | Papel |
|---|---|---|---|---|
| `postgres` | `postgres:16-alpine` | 5432 | não | Bancos dos serviços e do Temporal |
| `temporal` | `temporalio/auto-setup:1.29.7` | 7233 | não | Motor de orquestração |
| `temporal-ui` | `temporalio/ui:2.60.1` | 8080 | **8233** | Painel dos processos |
| `wiremock` | `wiremock/wiremock:3.13.2` | 8080 | não | Birô, identidade, assinatura e PIX simulados |
| `entrada` | build local | 8080 | **8080** | API de entrada |
| `solicitacoes` | build local | 8080 | não | Serviço de negócio |
| `orquestrador` | build local | — | não | *Worker* do Temporal (fluxo e atividades) |
| `clientes`, `credito`, `contratos`, `pagamentos` | build local | 8080 | não | Serviços corporativos |
| `simulador` | build local | 8080 | não | Serviço de aplicação |
| `infra` | build local | 8080 | não | Serviço de infraestrutura |

A imagem `temporalio/auto-setup` cria o esquema do banco do Temporal na primeira subida. Ela é indicada para desenvolvimento. Em produção, o Temporal é instalado com o seu próprio processo de migração ou usado como serviço gerenciado.

### 19.2 `docker-compose.yml`

```yaml
name: aval

x-servico: &servico
  restart: unless-stopped
  networks: [aval]
  depends_on:
    postgres:
      condition: service_healthy
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
    interval: 10s
    timeout: 3s
    retries: 12
    start_period: 40s

x-ambiente: &ambiente
  SPRING_PROFILES_ACTIVE: docker
  PORT: "8080"
  DB_HOST: postgres
  DB_PASSWORD: ${AVAL_DB_PASSWORD}
  CHAVE_SERVICO: ${CHAVE_SERVICO}

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: ${POSTGRES_ADMIN_USER}
      POSTGRES_PASSWORD: ${POSTGRES_ADMIN_PASSWORD}
      AVAL_DB_PASSWORD: ${AVAL_DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_ADMIN_USER}"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [aval]

  temporal:
    image: temporalio/auto-setup:1.29.7
    environment:
      DB: postgres12
      DB_PORT: 5432
      POSTGRES_SEEDS: postgres
      POSTGRES_USER: temporal
      POSTGRES_PWD: ${AVAL_DB_PASSWORD}
      DEFAULT_NAMESPACE: aval
      SKIP_DB_CREATE: "true"
    depends_on:
      postgres:
        condition: service_healthy
    # Healthy only once the "aval" namespace exists: the worker and Solicitações need it.
    healthcheck:
      test: ["CMD", "temporal", "operator", "namespace", "describe", "-n", "aval", "--address", "temporal:7233"]
      interval: 10s
      timeout: 5s
      retries: 30
      start_period: 30s
    restart: unless-stopped
    networks: [aval]

  temporal-ui:
    image: temporalio/ui:2.60.1
    environment:
      TEMPORAL_ADDRESS: temporal:7233
      TEMPORAL_DEFAULT_NAMESPACE: aval
    depends_on:
      temporal:
        condition: service_healthy
    ports:
      - "8233:8080"
    restart: unless-stopped
    networks: [aval]

  wiremock:
    image: wiremock/wiremock:3.13.2
    command: ["--global-response-templating", "--disable-banner"]
    volumes:
      - ./docker/wiremock:/home/wiremock:ro
    networks: [aval]

  clientes:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-clientes } }
    environment:
      <<: *ambiente
      DB_NAME: aval_clientes
      DB_USER: svc_clientes
      IDENTIDADE_URL: http://wiremock:8080/identidade
      SEGREDO_CPF: ${SEGREDO_CPF}
      SEGREDO_CIFRA: ${SEGREDO_CIFRA}

  credito:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-credito } }
    environment:
      <<: *ambiente
      DB_NAME: aval_credito
      DB_USER: svc_credito
      BIRO_URL: http://wiremock:8080/biro
      AVISOS_URL: http://solicitacoes:8080
      SEGREDO_CPF: ${SEGREDO_CPF}

  contratos:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-contratos } }
    environment:
      <<: *ambiente
      DB_NAME: aval_contratos
      DB_USER: svc_contratos
      ASSINATURA_URL: http://wiremock:8080/assinatura
      AVISOS_URL: http://solicitacoes:8080
      SEGREDO_CALLBACK: ${SEGREDO_CALLBACK}

  pagamentos:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-pagamentos } }
    environment:
      <<: *ambiente
      DB_NAME: aval_pagamentos
      DB_USER: svc_pagamentos
      PIX_URL: http://wiremock:8080/pix
      SEGREDO_CIFRA: ${SEGREDO_CIFRA}

  simulador:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-simulador } }
    depends_on: {}
    environment:
      SPRING_PROFILES_ACTIVE: docker
      PORT: "8080"
      CHAVE_SERVICO: ${CHAVE_SERVICO}

  infra:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-infra } }
    environment:
      <<: *ambiente
      DB_NAME: aval_infra
      DB_USER: svc_infra

  solicitacoes:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: servico-solicitacoes } }
    depends_on:
      postgres: { condition: service_healthy }
      temporal: { condition: service_healthy }
    environment:
      <<: *ambiente
      DB_NAME: aval_solicitacoes
      DB_USER: svc_solicitacoes
      TEMPORAL_ADDRESS: temporal:7233
      TEMPORAL_NAMESPACE: aval
      TEMPORAL_FILA: concessao
      SEGREDO_CPF: ${SEGREDO_CPF}
      SEGREDO_TEMPORAL: ${SEGREDO_TEMPORAL}

  orquestrador:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: aval-orquestrador } }
    depends_on:
      temporal: { condition: service_healthy }
      clientes: { condition: service_healthy }
      credito: { condition: service_healthy }
      contratos: { condition: service_healthy }
      pagamentos: { condition: service_healthy }
      simulador: { condition: service_healthy }
      infra: { condition: service_healthy }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      PORT: "8080"
      TEMPORAL_ADDRESS: temporal:7233
      TEMPORAL_NAMESPACE: aval
      TEMPORAL_FILA: concessao
      SEGREDO_TEMPORAL: ${SEGREDO_TEMPORAL}
      CHAVE_SERVICO: ${CHAVE_SERVICO}
      CLIENTES_URL: http://clientes:8080
      CREDITO_URL: http://credito:8080
      CONTRATOS_URL: http://contratos:8080
      PAGAMENTOS_URL: http://pagamentos:8080
      SIMULADOR_URL: http://simulador:8080
      INFRA_URL: http://infra:8080
      PRAZO_ANALISE_MANUAL: ${PRAZO_ANALISE_MANUAL:-24h}
      PRAZO_ACEITE_OFERTA: ${PRAZO_ACEITE_OFERTA:-72h}
      PRAZO_ASSINATURA: ${PRAZO_ASSINATURA:-48h}
      PRAZO_NOVA_CHAVE_PIX: ${PRAZO_NOVA_CHAVE_PIX:-24h}

  entrada:
    <<: *servico
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: aval-entrada } }
    depends_on:
      solicitacoes: { condition: service_healthy }
      credito: { condition: service_healthy }
      simulador: { condition: service_healthy }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      PORT: "8080"
      SOLICITACOES_URL: http://solicitacoes:8080
      SIMULADOR_URL: http://simulador:8080
      CLIENTES_URL: http://clientes:8080
      CREDITO_URL: http://credito:8080
      CONTRATOS_URL: http://contratos:8080
      INFRA_URL: http://infra:8080
      CHAVE_APP: ${CHAVE_APP}
      CHAVE_PAINEL: ${CHAVE_PAINEL}
    ports:
      - "8080:8080"

volumes:
  pg-dados:

networks:
  aval:
```

**Observações:**

- Só `solicitacoes` e `orquestrador` falam com o Temporal. `credito` (decisão do analista) e `contratos` (assinatura concluída) avisam o `solicitacoes` em `/interno/v1/avisos`, e é ele que envia o sinal ao fluxo. Assim os serviços corporativos não conhecem o motor (seção 25).
- O `temporal` só fica saudável quando o namespace `aval` existe. O `solicitacoes` e o `orquestrador` esperam por isso.
- Cada serviço escuta na porta 8080 dentro da rede (`PORT=8080`). Fora do Docker, cada um tem a sua porta padrão (8081 a 8088) para rodar vários na mesma máquina.
- O `orquestrador` não publica porta: ele **busca** tarefas no Temporal, em vez de recebê-las por HTTP. Para ter mais capacidade, basta `docker compose up --scale orquestrador=3`.
- O `simulador` não usa banco. Por isso o `depends_on: {}` remove a espera pelo PostgreSQL herdada da âncora.

### 19.3 `docker/Dockerfile`

```dockerfile
# syntax=docker/dockerfile:1
# One image definition for every process: docker compose picks the Maven module through MODULO.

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
RUN addgroup -S aval && adduser -S aval -G aval
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER aval
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 19.4 `docker/db/init/01_bancos.sql`

```sql
\set senha `echo "$AVAL_DB_PASSWORD"`

-- Temporal: its two databases are created here; auto-setup only creates the schema (SKIP_DB_CREATE in Compose)
CREATE USER temporal PASSWORD :'senha';
CREATE DATABASE temporal            OWNER temporal;
CREATE DATABASE temporal_visibility OWNER temporal;

CREATE USER svc_solicitacoes PASSWORD :'senha';
CREATE USER svc_clientes     PASSWORD :'senha';
CREATE USER svc_credito      PASSWORD :'senha';
CREATE USER svc_contratos    PASSWORD :'senha';
CREATE USER svc_pagamentos   PASSWORD :'senha';
CREATE USER svc_infra        PASSWORD :'senha';

CREATE DATABASE aval_solicitacoes OWNER svc_solicitacoes;
CREATE DATABASE aval_clientes     OWNER svc_clientes;
CREATE DATABASE aval_credito      OWNER svc_credito;
CREATE DATABASE aval_contratos    OWNER svc_contratos;
CREATE DATABASE aval_pagamentos   OWNER svc_pagamentos;
CREATE DATABASE aval_infra        OWNER svc_infra;

-- One database per service: no service user can open another service's database.
REVOKE CONNECT ON DATABASE aval_solicitacoes, aval_clientes, aval_credito,
       aval_contratos, aval_pagamentos, aval_infra, temporal, temporal_visibility FROM PUBLIC;
```

### 19.5 Sistemas externos simulados (WireMock)

`docker/wiremock/mappings/biro-score.json`, que devolve score conforme o fim do CPF, para facilitar os testes:

```json
{
  "request": { "method": "GET", "urlPathPattern": "/biro/v1/score/.*0" },
  "response": {
    "status": 200,
    "jsonBody": { "score": 660, "restricao": false },
    "headers": { "Content-Type": "application/json" }
  }
}
```

Outros mapeamentos:

| Arquivo | Comportamento |
|---|---|
| `biro-score-alto.json` | CPF terminado em 1: score 820 |
| `biro-score-medio.json` | CPF terminado em 2: score 560 |
| `biro-score-baixo.json` | CPF terminado em 9: score 450 |
| `biro-restricao.json` | CPF terminado em 7: score 700 com restrição |
| `biro-fora.json` | CPF terminado em 8: responde 503 (testa birô indisponível) |
| `biro-padrao.json` | Qualquer outro CPF: score 700 |
| `identidade-ok.json` | Sempre aprovado |
| `assinatura-envelope.json` | Cria o envelope `env-<pedidoId>` |
| `assinatura-consulta.json` | Confirma o envelope como `ASSINADO` (o Contratos consulta antes de avisar) |
| `assinatura-cancelamento.json` | Cancela o envelope |
| `pix-ok.json` | Qualquer chave sem sufixo especial: pago |
| `pix-conta-encerrada.json` | Chave `@encerrada`: falha definitiva |
| `pix-chave-inexistente.json`, `pix-outro-titular.json` | Chaves `@inexistente` e `@outro-titular`: falha definitiva |
| `pix-fora.json` | Chave `@fora`: 503 sempre |
| `pix-instavel-1/2/3.json` | Chave `@instavel`: falha 2 vezes e paga na terceira (cenário com estado do WireMock) |

CPFs de teste válidos para cada mapeamento: `12345670240` (660), `12345670401` (820), `12345670592` (560), `12345670673` (700), `12345671807` (restrição), `12345670088` (birô fora), `12345670169` (450).

### 19.6 `.env.exemplo`

```dotenv
# Copy to .env and change every value. Never commit the .env.
POSTGRES_ADMIN_USER=aval_admin
POSTGRES_ADMIN_PASSWORD=troque-esta-senha
AVAL_DB_PASSWORD=troque-esta-senha

# Keys of the CPF hash, of the data encrypted at rest and of the Temporal history codec (at least 16 characters)
SEGREDO_CPF=troque-este-segredo-do-cpf
SEGREDO_CIFRA=troque-este-segredo-da-cifra
SEGREDO_TEMPORAL=troque-este-segredo-do-temporal
# Shared with the signature provider: signs the callback (scripts/assinar.sh reads it from here)
SEGREDO_CALLBACK=troque-este-segredo-do-callback

# X-Chave-Servico of the internal APIs, and the API keys of the app and of the analyst panel
CHAVE_SERVICO=troque-esta-chave-de-servico
CHAVE_APP=troque-esta-chave-do-app
CHAVE_PAINEL=troque-esta-chave-do-painel

# Short deadlines to watch the timers in the demo; production uses 24h, 72h, 48h and 24h
PRAZO_ANALISE_MANUAL=24h
PRAZO_ACEITE_OFERTA=72h
PRAZO_ASSINATURA=48h
PRAZO_NOVA_CHAVE_PIX=2m
```

### 19.7 Configuração do *worker* (trecho)

```yaml
aval:
  servico:
    chave: ${CHAVE_SERVICO:chave-servico-local}
  temporal:
    endereco: ${TEMPORAL_ADDRESS:localhost:7233}
    namespace: ${TEMPORAL_NAMESPACE:aval}
    fila: ${TEMPORAL_FILA:concessao}
    segredo: ${SEGREDO_TEMPORAL:segredo-temporal-local}
  prazos:
    analise-manual: ${PRAZO_ANALISE_MANUAL:24h}
    aceite-oferta: ${PRAZO_ACEITE_OFERTA:72h}
    assinatura: ${PRAZO_ASSINATURA:48h}
    nova-chave-pix: ${PRAZO_NOVA_CHAVE_PIX:24h}
  # Section 9.3. "tentativas" counts the retries after the first attempt; 0 means no limit.
  atividades:
    padrao:      { timeout: 10s, tentativas: 5, backoff-inicial: 1s, backoff-maximo: 30s }
    dinheiro:    { timeout: 15s, tentativas: 3, backoff-inicial: 1s, backoff-maximo: 30s }
    compensacao: { timeout: 15s, tentativas: 0, backoff-inicial: 1s, backoff-maximo: 10m }
  servicos:
    clientes: ${CLIENTES_URL:http://localhost:8081}
    credito: ${CREDITO_URL:http://localhost:8082}
    contratos: ${CONTRATOS_URL:http://localhost:8083}
    pagamentos: ${PAGAMENTOS_URL:http://localhost:8084}
    simulador: ${SIMULADOR_URL:http://localhost:8085}
    infra: ${INFRA_URL:http://localhost:8087}
    chave: ${aval.servico.chave}
    tempo-limite: 9s
```

### 19.8 Roteiro de teste depois de subir

O app e o painel do analista se identificam pela chave de API (`X-Api-Key`, valores do `.env`). O cliente é identificado pelo cabeçalho `X-Cliente-Cpf` e o analista por `X-Analista` e `X-Analista-Cpf`, porque login fica fora do escopo (seção 3.2).

```bash
APP=troque-esta-chave-do-app; PAINEL=troque-esta-chave-do-painel; CPF=12345670240

# 1. tudo de pé?
docker compose ps

# 2. simular
curl -X POST localhost:8080/api/v1/simulacoes -H "X-Api-Key: $APP" -H "Content-Type: application/json" \
  -d '{"valor":10000,"prazoMeses":12,"taxaMensal":0.0349,"dataLiberacao":"2026-12-14"}'
# → parcela 1034.23, iof 210.12, liberado 9789.88

# 3. pedir (CPF terminado em 0 → score 660; valor > 2× renda → análise manual)
curl -X POST localhost:8080/api/v1/solicitacoes -H "X-Api-Key: $APP" -H "X-Cliente-Cpf: $CPF" \
  -H "Content-Type: application/json" -d '{"cpf":"12345670240","nome":"Lucas Andrade","nascimento":"1992-03-10",
  "email":"lucas@exemplo.com","telefone":"31999990000","valor":10000,"prazoMeses":12,"renda":4200,"chavePix":"lucas@ok"}'
# → 202 {"pedidoId": "...", "situacao": "EM_ANALISE"}

# 4. acompanhar no painel: http://localhost:8233 (namespace "aval")
curl localhost:8080/api/v1/solicitacoes/<pedidoId> -H "X-Api-Key: $APP" -H "X-Cliente-Cpf: $CPF"   # ANALISE_MANUAL

# 5. analista vê a fila e aprova
curl "localhost:8080/api/v1/analises?status=PENDENTE" -H "X-Api-Key: $PAINEL"
curl -X POST localhost:8080/api/v1/analises/<pedidoId>/decisao -H "X-Api-Key: $PAINEL" \
  -H "X-Analista: ana" -H "X-Analista-Cpf: 12345670401" -H "Content-Type: application/json" \
  -d '{"aprovada":true,"parecer":"Renda comprovada"}'                                              # OFERTA_DISPONIVEL

# 6. cliente aceita e assina (o script faz o papel do provedor e assina o callback com o SEGREDO_CALLBACK)
curl -X POST localhost:8080/api/v1/solicitacoes/<pedidoId>/aceite -H "X-Api-Key: $APP" -H "X-Cliente-Cpf: $CPF" \
  -H "Content-Type: application/json" -d '{"aceita":true}'
./scripts/assinar.sh <pedidoId>
curl localhost:8080/api/v1/solicitacoes/<pedidoId> -H "X-Api-Key: $APP" -H "X-Cliente-Cpf: $CPF"   # CONCLUIDO
curl localhost:8080/api/v1/auditoria/<pedidoId> -H "X-Api-Key: $PAINEL"     # POLITICA, ANALISE, ..., PIX, CONCLUSAO

# 7. caso de compensação: outro CPF (12345670401, aprovado direto) com chavePix "marta@encerrada";
#    depois de assinar, a situação fica AGUARDANDO_NOVA_CHAVE. Sem nova chave, o prazo de 2 min do .env
#    (PRAZO_NOVA_CHAVE_PIX) vence e o pedido termina CANCELADO, com envelope, contrato e caixa desfeitos
#    na auditoria. Para enviar outra chave dentro do prazo:
curl -X POST localhost:8080/api/v1/solicitacoes/<pedidoId>/chave-pix -H "X-Api-Key: $APP" \
  -H "X-Cliente-Cpf: 12345670401" -H "Content-Type: application/json" -d '{"chave":"marta@ok"}'

# 8. queda do orquestrador no meio do processo
docker compose restart orquestrador                         # o processo continua de onde parou

# 9. rotas internas não saem da rede, nem com a chave do painel
curl -i -X POST localhost:8080/interno/v1/pix -H "X-Api-Key: $PAINEL"                            # 404
```

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Compose com PostgreSQL, Temporal, UI e WireMock | Painel abre e mostra o namespace `aval` |
| 2 | Simulador (Price, IOF, CET) | T01–T03 verdes |
| 3 | Crédito (birô, antifraude, política, análise manual) | T04–T08 e T19 verdes |
| 4 | Clientes, Pagamentos, Contratos, Infra com APIs internas idempotentes | Testes de contrato verdes, T16 verde |
| 5 | Fluxo com atividades falsas no `TestWorkflowEnvironment` | T09–T14 verdes |
| 6 | Atividades HTTP reais e *worker* | Roteiro da seção 19.8 até o passo 6 |
| 7 | Solicitações (início, sinais, consulta) e API de entrada | T17 e T18 verdes |
| 8 | Resiliência e *replay* | T15 e T20 verdes |
| 9 | Regras de arquitetura | T21 e T22 verdes |

---

## 21. Evolução nas próximas unidades

| Unidade / estilo | Como o Aval evolui |
|---|---|
| **Outro fluxo orquestrado** | Cobrança das 12 parcelas: um processo de 12 meses com timers mensais, lembretes, multa e renegociação, reutilizando Clientes, Contratos e Pagamentos |
| **Arrependimento** | Sinal "desistir" aceito por 7 dias depois do depósito, com fluxo de devolução do valor |
| **U1: microsserviços** | Os serviços corporativos viram microsserviços por domínio. O fluxo de concessão continua orquestrado, mas cada serviço passa a ser dono completo dos seus dados e da sua publicação |
| **U2: DDD** | Contextos de Originação, Risco, Formalização e Desembolso. A saga vira um *process manager* explícito do contexto de Originação |
| **U2: Arquitetura limpa** | As interfaces `*Atividades` já são portas. Os casos de uso de cada serviço ficam independentes do Spring |
| **U3: APIs** | Integração real com birô e PIX via REST. WebSocket para o app ver o avanço etapa por etapa sem consultar |
| **U4: IA na arquitetura** | Gerar o desenho BPMN a partir do fluxo e revisar a ADR de Temporal versus Camunda com apoio de IA |

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Orquestração | Um componente central conhece o processo e conduz cada passo |
| Coreografia | Não há componente central: cada serviço reage a eventos |
| Motor de orquestração | Software que executa processos de forma durável, com estado, esperas e novas tentativas. Aqui, o Temporal |
| Fluxo (*workflow*) | O código que define a sequência e as decisões do processo |
| Atividade (*activity*) | Um passo do fluxo que toca o mundo de fora (chamada a um serviço) |
| Sinal (*signal*) | Mensagem enviada a um fluxo em execução para entregar um evento externo |
| Timer | Espera durável dentro do fluxo |
| *Replay* | Reconstrução do estado do fluxo a partir do histórico gravado |
| Saga | Sequência de transações locais com compensações, em vez de uma transação distribuída |
| Compensação | Ação que desfaz semanticamente um passo já concluído |
| Ponto sem retorno | Passo depois do qual o processo não pode mais ser compensado |
| Serviço corporativo | Serviço pensado para reutilização por toda a empresa |
| ESB | *Enterprise Service Bus*: barramento corporativo de integração, peça histórica do estilo |
| Tabela Price | Sistema de amortização com parcelas iguais |
| IOF | Imposto sobre Operações Financeiras |
| CET | Custo efetivo total: taxa que inclui juros, impostos e encargos |
| Score | Pontuação de crédito calculada pelo birô |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (arquitetura orientada a serviços dirigida por orquestração: taxonomia de serviços, motor de orquestração, reutilização e acoplamento, e características do estilo; topologia *mediator* do estilo orientado a eventos).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1.
- NEWMAN, S. *Building Microservices* (sagas, orquestração e coreografia, para a Unidade 4).

**Documentação**

- Temporal, documentação: https://docs.temporal.io/
- Temporal, SDK Java: https://docs.temporal.io/develop/java
- Temporal, exemplos com Docker Compose: https://github.com/temporalio/docker-compose
- WireMock, documentação: https://wiremock.org/docs/
- Padrão Saga: https://microservices.io/patterns/data/saga.html
- Banco Central do Brasil, custo efetivo total: https://www.bcb.gov.br/
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 24. Como rodar

**Pré-requisitos:** JDK 21 para os testes e Docker para os testes de integração (Testcontainers) e para o sistema completo.

```bash
# testes de todos os módulos (unitários, fluxo com tempo avançado, integração com PostgreSQL e WireMock, ArchUnit)
./mvnw verify

# sistema completo
cp .env.exemplo .env          # troque as senhas, segredos e chaves
docker compose up --build
```

| Endereço | O que é |
|---|---|
| http://localhost:8080/swagger-ui.html | Swagger único das APIs públicas (botão *Authorize* recebe a chave de API) |
| http://localhost:8233 | Painel do Temporal, namespace `aval` |

Sem Docker, cada serviço sobe com `./mvnw -pl <modulo> spring-boot:run` na sua porta padrão (Clientes 8081, Crédito 8082, Contratos 8083, Pagamentos 8084, Simulador 8085, Solicitações 8086, Infra 8087, Orquestrador 8088, entrada 8080), desde que haja PostgreSQL, Temporal (`temporal server start-dev --namespace aval`) e WireMock com `docker/wiremock` na porta 8089.

**Onde cada caso da seção 18.2 é testado:**

| Casos | Teste |
|---|---|
| T01–T03 | `servico-simulador`: `CalculadoraDeOfertaTest` (Price, IOF e CET) e `SimulacaoControllerTest` |
| T04–T08 | `servico-credito`: `PoliticaDeCreditoTest`, `RegrasDeFraudeTest`, `CreditoTest` (birô no WireMock, PostgreSQL) |
| T09–T14, T19 | `aval-orquestrador`: `ConcessaoWorkflowTest` (servidor de teste do Temporal com tempo avançado; 72 h em milissegundos) |
| T15 | `aval-orquestrador`: `ReinicioDoOrquestradorTest` (*worker* sem cache: cada tarefa refaz o estado pelo histórico) |
| T16 | `servico-pagamentos`: `PagamentosTest` (mesma chave de idempotência em paralelo, um PIX só) |
| T17, T18 | `servico-solicitacoes`: `SolicitacoesTest` (PostgreSQL e servidor de teste do Temporal) |
| T20 | `aval-orquestrador`: `ReplayTest` (histórico gravado reexecuta no código atual; mudança de ordem sem versão é detectada) |
| T21 | `aval-orquestrador`: `ArquiteturaTest` (regra de determinismo e exemplo com `LocalDate.now()` que a quebra) |
| T22 | `aval-testes`: `RegrasDosServicosTest`, e o `maven-enforcer-plugin` nos serviços corporativos |
| Seções 14 e 17 | `aval-entrada`: `EntradaTest` (rotas, chaves por tipo de cliente, rotas internas fechadas, 503 por serviço) |
| Ponta a ponta | Roteiro da seção 19.8 no Compose |

---

## 25. Decisões de implementação

O que a implementação fez diferente desta especificação, ou detalhou onde ela não dizia.

1. **Avisos em vez de sinais nos serviços corporativos.** A seção 8.1 faz Crédito e Contratos enviarem sinais ao Temporal, mas a regra 2 da seção 12 proíbe que eles conheçam o motor. Venceu a regra: Crédito (decisão do analista) e Contratos (assinatura confirmada) fazem `POST /interno/v1/avisos` no Solicitações, e só ele envia o sinal. O `maven-enforcer-plugin` e o ArchUnit garantem que nenhum serviço corporativo depende do Temporal, e o Compose não passa `TEMPORAL_ADDRESS` a eles.
2. **Módulo `aval-fluxo-api`.** A interface `ConcessaoWorkflow`, os registros de sinais e consulta e o *codec* ficam num módulo próprio, que o Solicitações usa para iniciar, sinalizar e consultar sem depender da implementação do fluxo.
3. **Compensações pelo `pedidoId`.** `liberarCaixa`, `cancelarContrato` e `cancelarEnvelope` recebem o pedido, não o id do recurso. Assim a compensação é registrada *antes* do passo, e funciona mesmo se o passo criou o recurso e caiu antes de responder. Cancelar o que não existe deixa uma marca (reserva `LIBERADA`, contrato `CANCELADO`), e um passo repetido depois disso é recusado: passo e compensação comutam.
4. **Cronograma depois do PIX.** O contrato é ativado com o cronograma calculado a partir da data real do depósito: o orquestrador chama o Simulador de novo depois do PIX e envia as parcelas ao Contratos.
5. **Id do processo.** `concessao-` mais os 32 primeiros caracteres hexadecimais do HMAC do CPF. Junto com o índice único parcial do Solicitações, garante um processo ativo por CPF (RN02) sem pôr o CPF no painel. Um processo encerrado libera o id para um novo pedido.
6. **Histórico cifrado.** O *codec* AES-256-GCM cifra entradas e saídas no histórico. O painel do Temporal mostra os eventos, mas os dados aparecem cifrados (`binary/aes-256-gcm`). Para lê-los no painel seria preciso um *codec server*, que fica para depois.
7. **PIX indisponível.** Quando as falhas temporárias esgotam as novas tentativas, o fluxo trata como falha definitiva ("Provedor PIX indisponível") e abre a espera por outra chave, em vez de compensar na hora.
8. **Novas tentativas.** `tentativas` na seção 9.3 conta as novas tentativas depois da primeira: `maximumAttempts = tentativas + 1`, e 0 é sem limite.
9. **Antifraude.** Regras mínimas: 3 ou mais pedidos do mesmo CPF em 24 h é `ALTO_RISCO`; valor a partir de 40.000 ou renda acima de 50.000 é `ATENCAO`. Com o birô indisponível, a taxa usada é a da faixa mais alta (4,99%).
10. **T04.** Como a parcela é arredondada a centavos, o maior valor com parcela até 750,00 é 7.251,81, encontrado por busca centavo a centavo.
11. **Identidade nas chamadas.** O cliente é identificado pelo cabeçalho `X-Cliente-Cpf` e o analista por `X-Analista` e `X-Analista-Cpf`, enviados pelo app e pelo painel depois do login (fora do escopo). A API de entrada separa as chaves por tipo: só a chave do painel chega à fila e à decisão do analista.
12. **APIs a mais.** O Infra tem `GET /api/v1/auditoria/{pedidoId}` e `GET /api/v1/notificacoes/{pedidoId}` (só painel), e a auditoria também usa chave de idempotência, porque a atividade que a grava pode ser repetida pelo motor.
13. **Rotas internas.** Exigem `X-Chave-Servico` além de `Idempotency-Key`, e a API de entrada responde 404 a qualquer caminho com `/interno`.
14. **Temporal no Compose.** `temporalio/auto-setup:1.29.7` com os bancos `temporal` e `temporal_visibility` criados pelo script de init (`SKIP_DB_CREATE`), e SDK Java 1.42. O *healthcheck* só passa quando o namespace `aval` existe. A UI é a 2.60.1, e o WireMock é o 3.13.2.
15. **Prazos curtos no Compose.** O `.env.exemplo` traz `PRAZO_NOVA_CHAVE_PIX=2m` para ver a compensação no roteiro sem esperar 24 h. Os outros prazos continuam os da especificação.
