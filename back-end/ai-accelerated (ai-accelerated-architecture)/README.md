# Sol: energia solar por assinatura, arquitetada com IA

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 4 – Arquitetura de software acelerada por IA**
> Último backend da série. O tópico do curso é **usar IA no trabalho do arquiteto**: modelagem, ADRs, POCs e casos de uso. Por isso este documento tem duas camadas: a **arquitetura de um sistema** (o Sol) e o **processo** de chegar a ela com apoio de IA, etapa por etapa, mostrando o que a IA acelera, onde ela erra e o que continua sendo decisão humana.
> O domínio segue as plataformas de **energia solar por assinatura** (geração distribuída compartilhada) que já existem no mercado brasileiro. O nome "Sol", a cooperativa, as usinas, as pessoas, as tarifas e os valores são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21, Spring Boot, Spring AI, Ollama com modelos abertos de licença Apache 2.0, PostgreSQL com pgvector, Structurizr, ArchUnit e Docker Compose.

**Status:** implementado e verificado com Docker Compose (modo completo, só CPU, Docker Desktop no Windows). Os 118 testes passam (64 do sistema e 54 do assistente), entre eles os módulos (T11), o cálculo contra a referência (T10) e 40 mil demonstrativos (T09). O build quebra com uma dependência de licença não permitida (T12). O exemplo da Dona Cida sai com os valores da seção 19, o assistente não tem rota para a internet (A10) e acertou **27 das 30** perguntas com o modelo real (A09), no limite da meta. As medições estão na seção 27, e as diferenças em relação à especificação, na 28.

> **Aviso regulatório:** as regras de compensação de energia deste documento são **simplificações didáticas** inspiradas na Lei 14.300/2022 e nas normas da Aneel. Tarifas e percentuais são fictícios. Uma implementação real precisa de validação com especialista do setor elétrico.

---

## English

This project has two parts. **Sol** is a platform for a solar energy cooperative: it splits energy credits among subscribers, calculates each one's savings and bills them every month. Alongside it, a **private AI assistant** answers questions about the project's own documents and cites its sources. The assistant uses only local models, so no document leaves the machine.

**Tech stack:** Java 21, Spring Boot, Spring Modulith, Spring AI, Ollama, PostgreSQL with pgvector, Structurizr, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Retrieval-augmented generation (RAG) with checked citations:** an answer with a missing or invented citation is discarded, and the assistant says when it cannot find the information.
- **No route to the internet:** the assistant runs on an isolated network, and a script verifies it.
- **Measured quality:** the assistant answered 27 of 30 evaluation questions correctly, running on CPU only. The README explains the three mistakes.
- **Document review:** it finds what a business rule affects and checks new architecture decisions for structure, licenses and conflicts with earlier ones.
- **Fast monthly billing:** calculating 40,000 subscribers takes 0.6 seconds, and the result is checked against a reference implementation in 1,000 generated cases.
- **118 automated tests,** plus build checks that block unreviewed AI drafts, personal data in the documents and dependencies with licenses that are not allowed.

The cooperative, people, rates and amounts are fictional, and the energy rules are simplified.

### How to run

Requires Docker with 16 GB of RAM for the full setup and about 10 GB of disk space. No GPU is needed. The first start downloads about 5 GB of models.

```bash
cp .env.exemplo .env          # change the passwords; generate CHAVE_CIFRA with: openssl rand -base64 32
docker compose up -d --build
docker compose logs -f modelos        # first start only: follow the model download
curl -s -X POST localhost:8090/indexar
```

| Interface | Address |
|---|---|
| Sol API (Swagger UI) | `http://localhost:8080/swagger-ui.html` |
| AI assistant (Swagger UI) | `http://localhost:8090/swagger-ui.html` |
| C4 diagrams | `http://localhost:8081` |

Run the tests with `./mvnw verify`. They need Docker, but not the language model.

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
6. [Arquitetura acelerada por IA: o processo](#6-arquitetura-acelerada-por-ia-o-processo)
7. [Etapa 1: entender o domínio](#7-etapa-1-entender-o-domínio)
8. [Etapa 2: casos de uso e cenários de qualidade](#8-etapa-2-casos-de-uso-e-cenários-de-qualidade)
9. [Etapa 3: modelagem](#9-etapa-3-modelagem)
10. [Etapa 4: ADRs](#10-etapa-4-adrs)
11. [Etapa 5: POC](#11-etapa-5-poc)
12. [Etapa 6: verificação contínua](#12-etapa-6-verificação-contínua)
13. [O assistente de arquitetura](#13-o-assistente-de-arquitetura)
14. [Visão arquitetural da solução](#14-visão-arquitetural-da-solução)
15. [Cuidados: riscos do uso de IA](#15-cuidados-riscos-do-uso-de-ia)
16. [Atributos de qualidade](#16-atributos-de-qualidade)
17. [Estrutura do repositório](#17-estrutura-do-repositório)
18. [Ciclos de vida](#18-ciclos-de-vida)
19. [Exemplo completo: a cooperativa Sol do Sertão](#19-exemplo-completo-a-cooperativa-sol-do-sertão)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Fechamento da série](#24-fechamento-da-série)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Desde a Lei 14.300/2022, consumidores podem receber **créditos de energia** gerada por uma usina solar remota, desde que façam parte do mesmo grupo (cooperativa ou consórcio) e estejam na área da mesma distribuidora. Isso criou um mercado de **energia solar por assinatura**: a cooperativa tem as usinas, e cada assinante recebe uma parte dos créditos na própria conta de luz, pagando à cooperativa menos do que economiza.

Operar isso dá trabalho:

| Tarefa | Por que é difícil |
|---|---|
| Dividir os créditos entre milhares de assinantes | A distribuidora exige uma **lista de rateio** com o percentual de cada unidade consumidora, e mudanças só valem no ciclo seguinte |
| Saber quanto cada um economizou | A geração varia com o clima, e a compensação depende da tarifa e das regras de transição da lei |
| Cobrar o assinante | O valor da assinatura depende dos créditos **efetivamente compensados**, que a cooperativa só conhece quando a distribuidora fatura |
| Reconciliar com a distribuidora | Os dados chegam em arquivos e relatórios, com atraso e formatos próprios |
| Entrar e sair assinantes | Cada mudança mexe no rateio de todos |

### 1.2 Proposta

O **Sol** é a plataforma da cooperativa: cadastra usinas e assinantes, calcula e envia a lista de rateio, recebe a geração e os relatórios de compensação, calcula a economia e cobra cada assinante.

### 1.3 O que vem do mercado

| Funcionalidade comum em energia por assinatura | No Sol (MVP) |
|---|---|
| Adesão online com a conta de luz | Sim |
| Cálculo da cota de cada assinante pelo consumo médio | Sim |
| Lista de rateio para a distribuidora | Sim (arquivo) |
| Acompanhamento da geração das usinas | Sim (leituras do inversor, simuladas) |
| Demonstrativo mensal de economia | Sim |
| Cobrança por boleto ou Pix | Sim (simulada) |
| Lista de espera quando a usina está cheia | Sim |
| Integração direta por API com a distribuidora | Não: as distribuidoras trabalham com arquivos e portais |
| Mercado livre de energia | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Assinante** | Adere, envia a conta de luz, acompanha a economia, paga |
| **Operador da cooperativa** | Aprova adesões, gera a lista de rateio, importa relatórios da distribuidora |
| **Usina (inversores)** | Envia a geração |
| **Distribuidora** | Recebe a lista de rateio, aplica os créditos, devolve o relatório de compensação |
| **Time de arquitetura** | Usa o processo com IA descrito neste documento |
| **Especialista do setor elétrico** | Valida as regras. É quem pega os erros da IA |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

**O sistema Sol:**

- Cadastro de usinas, assinantes e unidades consumidoras
- Cálculo de cotas e lista de rateio por usina
- Recebimento da geração
- Importação do relatório de compensação da distribuidora
- Demonstrativo de economia e cobrança

**O kit de arquitetura com IA:**

- Modelo de linguagem local (Ollama) com modelos de licença Apache 2.0
- Assistente de arquitetura com busca nos documentos do projeto (RAG)
- Diagramas C4 como código (Structurizr)
- Funções de aptidão com ArchUnit
- A POC do rateio

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| IA **dentro do produto** (prever geração, atender assinante) | O tópico é IA **no processo de arquitetura**. Fica como evolução |
| Treinar ou ajustar modelos | Usa modelos prontos |
| Telas | O repositório é só de backend |
| Gerar código de produção inteiro com IA | A IA apoia, mas o código de produção segue o processo normal de revisão (seção 15) |

---

## 4. Requisitos funcionais

| ID | Requisito |
|---|---|
| RF01 | Cadastrar usina com potência e distribuidora |
| RF02 | Receber adesão com dados da unidade consumidora e histórico de consumo |
| RF03 | Calcular a cota de cada assinante (percentual da geração de uma usina) |
| RF04 | Gerar a lista de rateio de cada usina no formato da distribuidora |
| RF05 | Receber a geração diária das usinas |
| RF06 | Importar o relatório mensal de compensação |
| RF07 | Calcular a economia e o valor da assinatura de cada assinante |
| RF08 | Emitir cobrança e demonstrativo |
| RF09 | Manter lista de espera por usina |
| RF10 | Tratar entrada e saída de assinantes no ciclo seguinte |

---

## 5. Regras de negócio

> Esta seção é o resultado **depois** da revisão com o especialista. A seção 7.3 mostra a versão que a IA propôs e o que foi corrigido.

- **RN01: mesma distribuidora.** Assinante e usina precisam estar na área da mesma distribuidora.
- **RN02: cota.** A cota é um **percentual da energia injetada** por uma usina. A soma das cotas de uma usina não passa de **100%**.
- **RN03: dimensionamento.** A cota é calculada para cobrir até **80% do consumo médio** dos últimos 12 meses do assinante, para não sobrar crédito sem uso.
- **RN04: mudança de rateio.** Uma nova lista de rateio vale a partir do **ciclo de faturamento seguinte** ao envio.
- **RN05: créditos compensados.** Créditos de energia = energia injetada no mês × cota. A distribuidora compensa os créditos no consumo do assinante. **Crédito que sobra** fica guardado por até **60 meses**.
- **RN06: o que o crédito não cobre.** Mesmo com crédito, o assinante paga à distribuidora o **custo de disponibilidade** (mínimo) e, para usinas conectadas depois de 07/01/2023, uma parcela crescente da componente **Fio B** da tarifa (transição da Lei 14.300: 75% em 2027, no modelo deste documento).
- **RN07: valor da assinatura.** O assinante paga à cooperativa o valor **efetivamente economizado** na conta com **15% de desconto**. Ou seja: valor da assinatura = créditos compensados × valor compensado por kWh × 0,85.
- **RN08: cobrança depois da compensação.** A cooperativa só cobra depois de importar o relatório de compensação da distribuidora, com o valor real.
- **RN09: saída.** O assinante pode sair com aviso de **90 dias**, e a cota é redistribuída na lista de espera.

---

## 6. Arquitetura acelerada por IA: o processo

### 6.1 A ideia

O trabalho do arquiteto tem muita **produção de texto e de modelos**: resumir documentos, listar alternativas, escrever ADRs, desenhar diagramas, montar provas de conceito. Modelos de linguagem (LLMs) aceleram muito essa produção. O que eles **não** fazem com segurança é **decidir** e **garantir que algo é verdade**.

O processo do Sol segue uma regra simples:

> **A IA rascunha. O humano decide. A verificação confirma.**

### 6.2 As etapas

```mermaid
flowchart LR
    e1["1. Entender o domínio<br/>IA: resumos, glossário, perguntas<br/>Humano: valida com especialista"]
    e2["2. Casos de uso e cenários<br/>IA: rascunhos<br/>Humano: prioriza e corta"]
    e3["3. Modelagem<br/>IA: event storming, C4 como código<br/>Humano: fronteiras e nomes"]
    e4["4. ADRs<br/>IA: alternativas e rascunho<br/>Humano: decide"]
    e5["5. POC<br/>IA: código rápido<br/>Humano: hipótese e critério"]
    e6["6. Verificação contínua<br/>IA: gera fitness functions<br/>Humano: confere o que testam"]

    e1 --> e2 --> e3 --> e4 --> e5 --> e6
    e5 -.->|"hipótese refutada"| e4
    e6 -.->|"regra violada"| e3
```

### 6.3 O que a IA faz bem e mal

| Faz bem | Faz mal |
|---|---|
| Resumir documentos longos | Saber se a fonte está atualizada |
| Listar alternativas conhecidas | Conhecer o contexto da empresa (orçamento, time, regras internas) |
| Escrever no formato pedido (ADR, caso de uso) | Distinguir regra real de regra plausível (**alucinação**) |
| Gerar código para testar uma ideia | Gerar código eficiente e seguro sem revisão |
| Gerar diagramas como texto | Escolher as fronteiras certas entre módulos |
| Revisar consistência entre muitos documentos | Assumir responsabilidade pela decisão |

### 6.4 Os três níveis de confiança

Cada artefato produzido com IA recebe um rótulo no repositório:

| Rótulo | Significado | Exemplo |
|---|---|---|
| `ia-rascunho` | Gerado por IA, **ainda não revisado** | Primeiro texto de um caso de uso |
| `ia-revisado` | Gerado por IA e revisado por uma pessoa, que assina | ADR com campo "Revisado por" |
| `verificado` | Confirmado por teste, medição ou especialista | Regra RN06 conferida pelo especialista. Hipótese da POC medida |

Nada com `ia-rascunho` entra na `main`. O rótulo fica no cabeçalho de cada documento e num campo do *pull request*.

---

## 7. Etapa 1: entender o domínio

### 7.1 Entradas

- Texto da Lei 14.300/2022 e resoluções da Aneel
- Manual da distribuidora para geração distribuída (formato da lista de rateio, prazos)
- Gravações transcritas de 3 entrevistas com a diretoria e o operador da cooperativa
- Planilhas atuais da cooperativa (**anonimizadas** antes de ir para a IA: seção 15.3)

### 7.2 O que se pediu à IA

| Pedido | Resultado |
|---|---|
| "Resuma as regras de compensação desta lei para um sistema de cooperativa, com o artigo de cada regra" | 2 páginas com 14 regras, cada uma com o artigo citado |
| "Monte um glossário dos termos do setor que aparecem nestes documentos" | 31 termos |
| "Liste as perguntas que um arquiteto deveria fazer ao especialista antes de modelar" | 22 perguntas, das quais o time usou 15 |
| "Compare o que a diretoria disse na entrevista com o que o manual da distribuidora exige" | 3 divergências (por exemplo, a diretoria achava que o rateio podia mudar no meio do mês) |

### 7.3 O erro que a revisão pegou

No resumo da lei, a IA escreveu:

> "Os créditos de energia compensam integralmente a tarifa de energia consumida pelo assinante, exceto o custo de disponibilidade."

Parece certo, e estaria certo para usinas antigas. Mas a usina de Janaúba, da cooperativa, foi conectada em 2024. Para usinas conectadas **depois de 07/01/2023**, a lei prevê uma **transição** em que parte da componente **Fio B** da tarifa deixa de ser compensada, em percentuais crescentes ano a ano. A IA citou o artigo certo da lei e **resumiu errado** o conteúdo dele.

**Como foi pego:** na sessão de validação, o especialista leu as 14 regras uma a uma (é o passo obrigatório desta etapa) e apontou a 6ª.

**O que teria acontecido sem a revisão:** a seção 19.5 faz a conta. A cooperativa cobraria de cada assinante **mais do que ele economizou**, e o "desconto de 15%" seria, na verdade, um prejuízo para o assinante.

**A lição para o processo:** citar a fonte não garante que o resumo está certo. A IA pode atribuir à fonte certa uma afirmação errada. **Toda regra de negócio extraída por IA passa por validação humana**, e o rótulo só muda para `verificado` depois disso.

---

## 8. Etapa 2: casos de uso e cenários de qualidade

### 8.1 Casos de uso

A IA recebeu as entrevistas e o glossário validado e rascunhou 18 casos de uso. O time cortou 7 (fora do MVP), juntou 3 e reescreveu 2. Ficaram 9:

| UC | Caso de uso | Ator principal |
|---|---|---|
| UC01 | Aderir à cooperativa | Assinante |
| UC02 | Aprovar adesão e definir cota | Operador |
| UC03 | Gerar e enviar lista de rateio | Operador |
| UC04 | Registrar geração da usina | Usina |
| UC05 | Importar relatório de compensação | Operador |
| UC06 | Calcular economia e assinatura | Sistema |
| UC07 | Emitir cobrança e demonstrativo | Sistema |
| UC08 | Sair da cooperativa | Assinante |
| UC09 | Oferecer cota liberada à lista de espera | Sistema |

**UC06: Calcular economia e assinatura** (versão final, `ia-revisado`)

| Campo | Conteúdo |
|---|---|
| Ator | Sistema, disparado pela importação do relatório (UC05) |
| Pré-condição | Relatório de compensação do mês importado e conferido |
| Fluxo principal | 1. Para cada assinante, obter os kWh compensados no relatório. 2. Obter a tarifa vigente e o percentual do Fio B do ano da usina. 3. Calcular o valor compensado por kWh. 4. Calcular a economia (kWh × valor). 5. Calcular a assinatura (economia × 0,85). 6. Registrar o demonstrativo |
| Fluxo alternativo | 1a. Assinante sem compensação no mês (conta não lida pela distribuidora): marcar "pendente", sem cobrança |
| Regras | RN05, RN06, RN07, RN08 |
| Pós-condição | Demonstrativos prontos para cobrança (UC07) |

O rascunho da IA para este caso de uso **não tinha** o passo 2 (Fio B). O erro da seção 7.3 tinha se propagado. A correção da regra obrigou a revisar todos os casos de uso que citavam a RN06, e o assistente de arquitetura (seção 13) achou os 3 afetados em segundos.

### 8.2 Cenários de atributos de qualidade

A IA rascunhou cenários no formato de Bass, Clements e Kazman. O time ajustou as **medidas**, que a IA chuta. Por exemplo, ela propôs "rateio em menos de 1 minuto" sem saber o volume. O time trocou para uma medida justificada pelo crescimento previsto (seção 16).

---

## 9. Etapa 3: modelagem

### 9.1 *Event storming* em texto

O time pediu à IA eventos de domínio a partir dos casos de uso. A IA listou 24. Numa sessão de 2 horas, o time reduziu para 13, renomeou 5 (a IA usava termos genéricos, como "PagamentoProcessado", em vez dos do glossário, como "AssinaturaPaga") e agrupou em **contextos**:

| Contexto | Eventos |
|---|---|
| **Adesão** | `AdesaoSolicitada`, `AdesaoAprovada`, `AssinanteEntrouNaEspera`, `SaidaSolicitada` |
| **Rateio** | `CotaDefinida`, `ListaDeRateioGerada`, `ListaDeRateioEnviada` |
| **Geração** | `GeracaoRegistrada`, `FechamentoMensalDaUsina` |
| **Compensação e cobrança** | `RelatorioDeCompensacaoImportado`, `EconomiaCalculada`, `CobrancaEmitida`, `AssinaturaPaga` |

### 9.2 C4 como código

Diagramas escritos como **código** (Structurizr DSL) ficam no Git, têm histórico, são revisados em *pull request* e podem ser **gerados e conferidos por IA**. A IA escreveu o primeiro rascunho do DSL a partir dos contextos. O time revisou.

```text
workspace "Sol" {
  model {
    assinante = person "Assinante"
    operador  = person "Operador da cooperativa"
    distribuidora = softwareSystem "Distribuidora" "Aplica créditos e fatura" "Externo"
    inversores    = softwareSystem "Inversores das usinas" "Enviam geração" "Externo"
    pagamentos    = softwareSystem "Gateway de pagamento" "Boleto e Pix" "Externo"

    sol = softwareSystem "Sol" {
      api   = container "API Sol" "Monólito modular: Adesão, Rateio, Geração, Compensação e cobrança" "Java 21, Spring Boot, Spring Modulith"
      banco = container "Banco" "Dados de assinantes, cotas, geração, compensação" "PostgreSQL" "Banco"
      tarefas = container "Tarefas agendadas" "Fechamento mensal, cobrança" "Mesmo artefato, perfil de tarefas"
    }

    assinante -> api "Adere e acompanha" "HTTPS"
    operador  -> api "Opera" "HTTPS"
    inversores -> api "Geração diária" "HTTPS"
    api -> banco "Lê e grava" "JDBC"
    tarefas -> banco "Lê e grava" "JDBC"
    operador -> distribuidora "Envia lista de rateio e baixa relatórios" "Portal da distribuidora"
    api -> pagamentos "Emite cobranças" "HTTPS"
  }
  views {
    systemContext sol { include * autolayout lr }
    container sol { include * autolayout lr }
  }
}
```

**Revisão humana que mudou o modelo:** a IA propôs **cinco microsserviços**, um por contexto e mais um de notificação. O time decidiu por um **monólito modular** (ADR-SOL-01, seção 10). A IA tinha seguido o padrão mais comum nos textos de onde aprendeu, e não o tamanho da cooperativa (3 pessoas de TI, 3.200 assinantes).

### 9.3 Diagramas de entidades

As versões revisadas estão na seção 14.

---

## 10. Etapa 4: ADRs

### 10.1 Como a IA ajuda numa ADR

| Parte da ADR | Papel da IA | Papel do humano |
|---|---|---|
| Contexto | Organiza o que foi dito nas entrevistas e nos requisitos | Confere se faltou algo |
| Alternativas | **Lista alternativas** que o time talvez não lembrasse | Cortar as que não cabem |
| Prós e contras | Primeira versão | Corrigir com a experiência e o contexto local |
| **Decisão** | Pode sugerir | **Decide e assina** |
| Consequências | Primeira versão | Confere |
| Consistência | O assistente verifica conflito com ADRs anteriores (seção 13) | Resolve o conflito |

### 10.2 As ADRs do Sol

| ADR | Decisão | Papel da IA |
|---|---|---|
| ADR-SOL-01 | **Monólito modular** com Spring Modulith, e não microsserviços | Propôs microsserviços. O time decidiu o contrário (seção 9.2) |
| ADR-SOL-02 | Motor de rateio em SQL no PostgreSQL, processando em lote | Sugeriu um motor de regras externo **pago**. Trocado (seção 10.3) |
| ADR-SOL-03 | Sem *broker* de mensagens: eventos entre módulos pelo Spring Modulith, com publicação registrada no banco | Levantou as alternativas. Decisão humana |
| ADR-SOL-04 | Integração com a distribuidora por **arquivo** (importação e exportação), sem robô de portal | Alertou sobre os riscos de automatizar o portal (termos de uso, quebra a cada mudança de tela) |
| ADR-SOL-05 | Tarifas e percentuais de transição como **dados versionados por vigência**, e não no código | Rascunho aceito quase sem mudança |
| ADR-SOL-06 | Kit de IA local (Ollama, modelos Apache 2.0), sem serviço pago no repositório | Decisão humana, pela regra da série |

### 10.3 ADR-SOL-02 por inteiro: o motor de rateio

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Origem** | `ia-revisado`. Rascunho gerado com o modelo local. Revisado por: Marina (arquiteta) e Paulo (especialista). Hipótese de desempenho `verificado` pela POC (seção 11) |
| **Contexto** | Todo mês, para cada usina, calcular créditos, economia e assinatura de cada assinante. Hoje são 3.200 assinantes. O plano de expansão prevê até **40 mil** em 3 anos. A janela entre receber o relatório da distribuidora e emitir as cobranças é de 2 dias. Time de TI com 3 pessoas. Só ferramentas gratuitas. |
| **Alternativas** | (a) **Motor de regras comercial**, sugerido pelo rascunho da IA como "padrão de mercado para regras tarifárias". **Descartado**: licença paga, contraria a regra da série. (b) **Drools** (Apache 2.0): poderoso, mas as regras são aritméticas e estáveis, e o time não conhece a ferramenta. (c) **Cálculo em Java, assinante por assinante**: simples de entender, mas a POC mostrou o risco de desempenho (seção 11). (d) **Cálculo em SQL, em lote**, com as tarifas como dados por vigência. |
| **Decisão** | (d). Uma consulta `INSERT ... SELECT` por usina calcula todos os demonstrativos de uma vez. As regras ficam em funções SQL testadas e em tabelas de vigência (tarifa, percentual do Fio B). |
| **Consequências** | (+) 40 mil assinantes em segundos (medido). Sem ferramenta nova. Regras visíveis e testáveis. (−) Parte da regra fica em SQL, e não no domínio Java. Mitigação: testes de regra que comparam o SQL com uma implementação de referência em Java para 1.000 casos gerados. |

**A sugestão paga:** o rascunho da IA recomendava um produto comercial de regras e o descrevia como "gratuito para uso inicial". A revisão conferiu no site do fornecedor: era um período de avaliação. É o mesmo tipo de erro da seção 7.3 (afirmação plausível e errada), agora sobre licença. **Toda ferramenta sugerida por IA tem a licença conferida na fonte** (seção 15.4).

---

## 11. Etapa 5: POC

### 11.1 Para que serve uma POC

Uma **prova de conceito** testa **uma hipótese arriscada** antes de decidir. Ela não é o começo do produto: é um experimento, e o código vai para o lixo (ou para uma pasta `poc/` que nunca vira produção).

A IA muda a economia da POC: o código que levaria dias sai em horas. Isso permite testar **mais hipóteses**, mais cedo. O risco é o contrário: tratar o código rápido da POC como pronto para produção.

### 11.2 A hipótese

| Campo | Valor |
|---|---|
| **Hipótese** | O cálculo mensal de demonstrativos para **40 mil assinantes** roda em **menos de 5 minutos** num servidor de 2 vCPUs e 4 GB |
| **Por que é arriscada** | Se não rodar, a janela de 2 dias fica apertada com reprocessamentos, e a ADR-SOL-02 muda |
| **Critério de sucesso** | Tempo menor que 5 min, com resultado igual à implementação de referência para 1.000 assinantes |
| **Prazo** | 2 dias |
| **O que não é testado** | Telas, segurança, integração real com a distribuidora |

### 11.3 O que aconteceu

| Dia | O que aconteceu |
|---|---|
| Dia 1, manhã | A IA gerou, a partir da descrição da regra e do esquema do banco, um serviço Spring Boot com o cálculo em Java, um gerador de dados (40 mil assinantes fictícios) e o teste de referência. Cerca de 900 linhas em 40 minutos |
| Dia 1, tarde | **Primeira medição: 14 minutos.** Acima do critério. A revisão do código achou o motivo: para cada assinante, uma consulta para buscar a cota, outra para a tarifa e um `INSERT` individual. São mais de 120 mil idas ao banco (o problema N+1, visto no Garagem) |
| Dia 2, manhã | Pedido à IA: "reescreva o cálculo como um único `INSERT ... SELECT` por usina, com as tarifas por vigência". Segunda versão: **38 segundos** |
| Dia 2, tarde | Teste de referência: os 1.000 casos batem com a implementação em Java, centavo por centavo. Hipótese **confirmada**. Resultado registrado na ADR-SOL-02 |

**Lições:**

- O código gerado por IA **funcionou** na primeira versão, mas com desempenho 22 vezes pior que o necessário. Funcionar não é o mesmo que estar certo para o problema.
- A **medição** contra um critério definido antes (5 minutos) é o que transforma a POC em evidência.
- O **teste de referência** pegou um erro de arredondamento na segunda versão (a IA usou `ROUND` com meio para par, e a regra pede meio para cima). Corrigido antes da medição final.

### 11.4 Tempo de uma POC com e sem IA

| | Sem IA (estimativa do time) | Com IA (medido) |
|---|---|---|
| Escrever o serviço, o gerador de dados e o teste | 6 a 8 dias | 1 dia, contando a revisão |
| Medir, analisar, otimizar | 2 dias | 1 dia |
| **Total** | **cerca de 2 semanas** | **2 dias** |

---

## 12. Etapa 6: verificação contínua

### 12.1 Funções de aptidão (*fitness functions*)

Uma **função de aptidão** é um teste automático que verifica uma **característica da arquitetura** (Ford, Parsons e Kua). Ela transforma decisões de ADRs em regras que o build confere sempre.

A IA é boa para escrever esses testes a partir do texto das ADRs. O humano confere se o teste mede o que a ADR quis dizer.

| ADR | Função de aptidão | Ferramenta |
|---|---|---|
| ADR-SOL-01 (monólito modular) | Módulos só se comunicam pela API pública ou por eventos | Spring Modulith `ApplicationModules.verify()` |
| ADR-SOL-01 | Nenhum módulo acessa as tabelas de outro | ArchUnit: repositórios de um módulo só no pacote dele |
| ADR-SOL-02 (rateio em SQL) | Cálculo de 40 mil assinantes abaixo de 5 min | Teste de desempenho no CI noturno |
| ADR-SOL-02 | SQL igual à referência Java para 1.000 casos | Teste de propriedade (jqwik) |
| ADR-SOL-05 (tarifas como dados) | Nenhum valor de tarifa ou percentual escrito no código | ArchUnit + busca por números literais em classes de regra |
| ADR-SOL-06 (só gratuito) | Toda dependência com licença da lista permitida | Plugin de licenças do Maven |

### 12.2 Exemplo (rascunho da IA, revisado)

```java
@AnalyzeClasses(packages = "br.coop.sol")
class RegrasDeArquiteturaTest {

    // ADR-SOL-01: os repositórios do módulo Rateio só são usados dentro dele
    // (o teste real gera uma regra destas para cada módulo)
    @ArchTest
    static final ArchRule repositorios_do_rateio_so_no_rateio =
        classes().that().resideInAPackage("..rateio..").and().areAssignableTo(Repository.class)
            .should().onlyBeAccessed().byClassesThat().resideInAPackage("..rateio..")
            .because("ADR-SOL-01: módulos não acessam dados de outros módulos");

    // ADR-SOL-05: nenhuma tarifa ou percentual fixo como constante nas regras
    @ArchTest
    static final ArchRule regras_sem_tarifa_fixa =
        noFields().that().areDeclaredInClassesThat().resideInAPackage("..compensacao.regras..")
            .and().areStatic()
            .should().haveRawType(BigDecimal.class)
            .because("ADR-SOL-05: tarifas e percentuais são dados por vigência");
}
```

**O que a revisão corrigiu:** o rascunho da IA da segunda regra proibia **qualquer** `BigDecimal` nas regras, o que impediria até variáveis locais de cálculo. O teste passava a falhar sem motivo. A revisão restringiu para **constantes estáticas**, que é o que a ADR quer evitar.

---

## 13. O assistente de arquitetura

### 13.1 Para que serve

Com o tempo, um projeto acumula dezenas de ADRs, regras, casos de uso e diagramas. Ninguém lembra de tudo. O **assistente de arquitetura** é um serviço pequeno do kit que:

| Função | Exemplo |
|---|---|
| **Responde perguntas com fonte** | "Por que não usamos Kafka?" → resposta citando a ADR-SOL-03, com o trecho |
| **Revisa uma ADR nova** | Aponta conflito com ADRs anteriores, seções faltando e ferramentas fora da lista de licenças |
| **Acha impacto de uma mudança** | "A RN06 mudou: o que cita a RN06?" → 3 casos de uso e 1 ADR |
| **Diz quando não sabe** | Sem trecho relevante nos documentos: "não encontrei nos documentos do projeto" |

### 13.2 Como funciona: busca aumentada (RAG)

**RAG** (*Retrieval-Augmented Generation*) é a técnica de **buscar** trechos relevantes nos documentos e **entregá-los ao modelo** junto com a pergunta, para que ele responda com base neles, e não só no que aprendeu no treino.

```mermaid
sequenceDiagram
    autonumber
    participant A as Arquiteta
    participant S as Assistente (Spring AI)
    participant E as Ollama (modelo de embeddings)
    participant V as pgvector
    participant L as Ollama (modelo de texto)

    Note over S,V: indexação: cada documento do repositório é dividido em trechos,<br/>cada trecho vira um vetor e é guardado com o caminho do arquivo
    A->>S: "Podemos usar Kafka para a geração das usinas?"
    S->>E: vetor da pergunta
    E-->>S: vetor
    S->>V: 5 trechos mais parecidos
    V-->>S: ADR-SOL-03 (trechos 1 e 2), C4, RF05...
    S->>L: instruções + trechos numerados + pergunta
    L-->>S: resposta citando [1] e [2]
    S->>S: confere se cada citação existe nos trechos enviados
    S-->>A: resposta com links para os arquivos e os trechos
```

### 13.3 Regras do assistente

| Regra | Como é garantida |
|---|---|
| Toda afirmação tem fonte | As instruções exigem citação `[n]`. O serviço **descarta** respostas sem citação ou com citação inexistente e responde "não encontrei" |
| Só documentos do projeto | Índice feito só com a pasta `docs/` do repositório |
| Nenhum dado pessoal | A pasta `docs/` não tem dados de assinantes. Um verificador no CI barra CPF, e-mail e telefone em `docs/` |
| Roda local | Ollama no próprio computador ou servidor. Nada sai para serviços externos |
| É avaliado | Conjunto de 30 perguntas com resposta conhecida (seção 21) |

### 13.4 A revisão de ADR

A revisão compara a ADR nova com as anteriores em três verificações:

| Verificação | Como |
|---|---|
| **Estrutura** | Código comum (sem IA): confere as seções obrigatórias (contexto, alternativas, decisão, consequências, origem) |
| **Licenças** | Código comum: cada ferramenta citada é procurada na lista de licenças permitidas (`docs/licencas.yaml`). Ferramenta desconhecida vira alerta para conferir na fonte |
| **Conflito** | IA com RAG: busca ADRs parecidas e pergunta ao modelo se a nova contradiz alguma, exigindo a citação do trecho conflitante |

As verificações que **não precisam** de IA são feitas **sem IA**: são mais baratas, mais rápidas e não erram. A IA fica só onde é preciso entender texto.

---

## 14. Visão arquitetural da solução

### 14.1 Contexto e contêineres (C4)

```mermaid
flowchart LR
    ass([Assinante])
    op([Operador])

    subgraph sol ["Sol (monólito modular)"]
        direction TB
        api["API Sol<br/>Java 21, Spring Boot, Spring Modulith"]
        subgraph modulos [Módulos]
            ad[Adesão]
            ra[Rateio]
            ge[Geração]
            cc[Compensação e cobrança]
        end
        tar["Tarefas agendadas<br/>(mesmo artefato)"]
        db[("PostgreSQL<br/>um schema por módulo")]
    end

    inv["Inversores das usinas"]
    dist["Distribuidora<br/>(portal e arquivos)"]
    pag["Gateway de pagamento"]

    ass & op --> api
    inv -->|geração diária| api
    api --- modulos
    modulos --> db
    tar --> db
    op <-->|"lista de rateio (envio) e relatório de compensação (download)"| dist
    cc --> pag
```

### 14.2 O kit de arquitetura com IA

```mermaid
flowchart LR
    arq([Time de arquitetura])

    subgraph kit ["Kit (Docker Compose, tudo local)"]
        ass["Assistente de arquitetura<br/>Spring AI"]
        oll["Ollama<br/>qwen2.5-coder:7b (texto)<br/>nomic-embed-text (embeddings)"]
        pgv[("PostgreSQL + pgvector<br/>trechos e vetores")]
        str["Structurizr<br/>diagramas C4"]
        poc["POC do rateio<br/>(perfil poc)"]
        pgp[("PostgreSQL da POC")]
    end

    repo[("Repositório<br/>docs/, adr/, c4/")]

    arq --> ass & str
    arq -.->|"uso direto (chat, código)"| oll
    ass --> oll
    ass --> pgv
    repo -->|"indexação"| ass
    repo -->|"workspace.dsl"| str
    poc --> pgp
```

### 14.3 Diagrama de entidades do domínio

```mermaid
classDiagram
    direction LR

    class Usina {
        +UUID id
        +String nome
        +BigDecimal potenciaKwp
        +String distribuidora
        +LocalDate conexao
        +boolean regraDeTransicao()
    }
    class Assinante {
        +UUID id
        +String nomeCifrado
        +String cpfHash
        +StatusAssinante status
    }
    class UnidadeConsumidora {
        +String numeroUc
        +String distribuidora
        +BigDecimal consumoMedioKwh
    }
    class Cota {
        +UUID usinaId
        +String numeroUc
        +BigDecimal percentual
        +YearMonth vigenteDesde
    }
    class ListaDeRateio {
        +UUID usinaId
        +YearMonth ciclo
        +List~Cota~ cotas
        +BigDecimal somaPercentuais()
        +validar()
    }
    class GeracaoMensal {
        +UUID usinaId
        +YearMonth mes
        +BigDecimal injetadaKwh
    }
    class Tarifa {
        +String distribuidora
        +LocalDate vigenteDesde
        +BigDecimal totalPorKwh
        +BigDecimal fioBPorKwh
    }
    class PercentualTransicao {
        +int ano
        +BigDecimal percentualFioBNaoCompensado
    }
    class Demonstrativo {
        +String numeroUc
        +YearMonth mes
        +BigDecimal compensadoKwh
        +BigDecimal valorPorKwh
        +BigDecimal economia
        +BigDecimal assinatura
    }

    Usina "1" --> "*" Cota
    Assinante "1" --> "1..*" UnidadeConsumidora
    UnidadeConsumidora "1" --> "0..1" Cota
    ListaDeRateio "1" *-- "*" Cota
    Usina "1" --> "*" GeracaoMensal
    Demonstrativo ..> Tarifa
    Demonstrativo ..> PercentualTransicao
```

### 14.4 Diagrama de entidades persistidas

```mermaid
erDiagram
    USINA ||--o{ COTA : distribui
    USINA ||--o{ GERACAO_MENSAL : registra
    USINA ||--o{ LISTA_RATEIO : envia
    ASSINANTE ||--|{ UNIDADE_CONSUMIDORA : possui
    UNIDADE_CONSUMIDORA ||--o{ COTA : recebe
    UNIDADE_CONSUMIDORA ||--o{ COMPENSACAO : tem
    UNIDADE_CONSUMIDORA ||--o{ DEMONSTRATIVO : gera
    DEMONSTRATIVO ||--o| COBRANCA : origina
    TARIFA_VIGENCIA ||--o{ DEMONSTRATIVO : usada_em

    USINA {
        uuid id PK
        varchar nome
        numeric potencia_kwp
        varchar distribuidora
        date conexao
    }
    ASSINANTE {
        uuid id PK
        varchar nome_cifrado
        varchar cpf_hash UK
        varchar status
    }
    UNIDADE_CONSUMIDORA {
        varchar numero_uc PK
        uuid assinante_id FK
        varchar distribuidora
        numeric consumo_medio_kwh
    }
    COTA {
        uuid usina_id PK,FK
        varchar numero_uc PK,FK
        date vigente_desde PK
        numeric percentual
    }
    LISTA_RATEIO {
        uuid usina_id PK,FK
        char ciclo PK
        varchar arquivo_hash
        timestamptz enviada_em
    }
    GERACAO_MENSAL {
        uuid usina_id PK,FK
        char mes PK
        numeric injetada_kwh
    }
    COMPENSACAO {
        varchar numero_uc PK,FK
        char mes PK
        numeric compensado_kwh
        numeric saldo_kwh
    }
    TARIFA_VIGENCIA {
        varchar distribuidora PK
        date vigente_desde PK
        numeric total_por_kwh
        numeric fio_b_por_kwh
    }
    TRANSICAO_FIO_B {
        int ano PK
        numeric percentual_nao_compensado
    }
    DEMONSTRATIVO {
        varchar numero_uc PK,FK
        char mes PK
        numeric compensado_kwh
        numeric valor_por_kwh
        numeric economia
        numeric assinatura
    }
    COBRANCA {
        varchar numero_uc PK
        char mes PK
        numeric valor
        varchar status
        varchar id_externo UK
    }
```

**Restrições:** a soma de `COTA.percentual` por usina e vigência não passa de 100 (verificada ao gerar a lista e por gatilho). `TARIFA_VIGENCIA` e `TRANSICAO_FIO_B` são **dados** (ADR-SOL-05): mudam por *migration* de dados revisada, nunca no código.

### 14.5 Sequência: do relatório da distribuidora à cobrança

```mermaid
sequenceDiagram
    autonumber
    participant O as Operador
    participant C as Compensação e cobrança
    participant DB as PostgreSQL
    participant P as Gateway de pagamento

    O->>C: importa relatório de compensação (arquivo do mês)
    C->>C: valida formato, totais e unidades conhecidas
    C->>DB: INSERT compensacao (por UC)
    C->>DB: INSERT ... SELECT demonstrativo (uma consulta por usina)
    Note over DB: valor por kWh = tarifa − (Fio B × percentual de transição do ano)<br/>economia = compensado × valor por kWh<br/>assinatura = economia × 0,85
    C-->>O: resumo: 3.200 demonstrativos, 14 pendentes
    O->>C: aprova
    C->>P: emite cobranças
    C-->>O: cobranças emitidas
```

### 14.6 Monólito modular, e não microsserviços

Depois dos backends 08, 17 e 18, o último backend da série termina num **monólito modular** de propósito. Para uma cooperativa com 3 pessoas de TI e 3.200 assinantes, os custos de microsserviços (seção 10 do Balcão, plataforma inteira do Largada) não se pagam. Os módulos com fronteiras verificadas (Spring Modulith, como no Chave) deixam a porta aberta para separar um módulo no futuro, se um dia fizer sentido. **A arquitetura certa depende do contexto**, e foi exatamente esse contexto que a IA não tinha quando sugeriu microsserviços.

---

## 15. Cuidados: riscos do uso de IA

### 15.1 Os riscos

| Risco | Exemplo no Sol | Defesa |
|---|---|---|
| **Alucinação** | Regra do Fio B resumida errado (7.3). Produto pago descrito como gratuito (10.3) | Validação humana obrigatória de regras e licenças. Rótulos de confiança |
| **Viés para o padrão comum** | Microsserviços para uma cooperativa pequena (9.2) | O contexto (tamanho do time, volume, orçamento) vai explícito no pedido. A decisão é humana |
| **Código que funciona, mas é ruim** | POC com N+1, 22 vezes mais lenta (11.3) | Critérios medidos, revisão de código, testes de referência |
| **Teste que testa a coisa errada** | Regra de ArchUnit ampla demais (12.2) | Revisão do teste contra o texto da ADR |
| **Vazamento de dados** | Planilha da cooperativa com CPF e consumo | Anonimização antes. Modelo local (Ollama). Nenhum dado pessoal em `docs/` |
| **Licença do código e do modelo** | Modelos com licenças diferentes no mesmo "família" | Conferir a licença de **cada** modelo e de cada ferramenta na fonte (15.4) |
| **Perda de entendimento** | Time que aceita ADRs sem ler | A ADR tem "Revisado por", e quem revisa apresenta na reunião de arquitetura |
| **Dependência de fornecedor** | Prompts e ferramentas presos a um serviço pago | Kit local com modelos abertos. Pedidos guardados como texto no repositório |

### 15.2 Registro do uso de IA

Cada artefato produzido com IA registra no cabeçalho:

```yaml
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adr-sol-02.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
verificacao: POC poc/rateio, medição de 2027-04-14
```

Os **pedidos** (*prompts*) ficam versionados em `docs/pedidos/`. Isso permite repetir, auditar e melhorar o pedido, e mostra a quem lê o que a IA recebeu e o que foi decisão humana.

### 15.3 Dados que nunca vão para a IA

| Dado | Por quê |
|---|---|
| CPF, nome, endereço, telefone, e-mail de assinantes | LGPD |
| Consumo individual por unidade consumidora | Revela hábitos da casa (dado pessoal) |
| Contratos com a distribuidora e com fornecedores | Sigilo comercial |
| Senhas, chaves, *tokens* | Segurança |

Para as etapas que precisam de exemplos (por exemplo, a POC), usam-se **dados gerados**: 40 mil assinantes fictícios, criados pelo gerador da própria POC.

### 15.4 A armadilha da licença dos modelos

Modelos "abertos" não têm todos a mesma licença. Na mesma família, tamanhos diferentes podem ter licenças diferentes, e algumas licenças de modelos limitam uso comercial ou por número de usuários. Por isso o kit usa **só modelos conferidos com licença Apache 2.0** e registra a licença de cada um em `docs/licencas.yaml`:

| Modelo | Uso | Licença (conferir no cartão do modelo antes de usar) |
|---|---|---|
| `qwen2.5-coder:7b` | Texto e código | Apache 2.0 |
| `qwen2.5-coder:1.5b` | Texto e código no modo reduzido | Apache 2.0 |
| `mistral:7b` | Alternativa para texto | Apache 2.0 |
| `nomic-embed-text` | Embeddings (busca) | Apache 2.0 |

A conferência da licença na fonte é o passo obrigatório. A tabela acima é o resultado dessa conferência no momento da escrita, e precisa ser refeita a cada troca de modelo ou de versão.

### 15.5 E os assistentes comerciais?

Assistentes como Claude, ChatGPT ou Copilot são, em geral, mais capazes que modelos locais pequenos, e a pessoa pode usá-los no próprio trabalho, conforme a política da empresa. O **kit do repositório** não depende de nenhum deles, pela regra da série, e para que qualquer pessoa consiga reproduzir o processo sem pagar nada. As regras desta seção valem para qualquer assistente: os dados da seção 15.3 não vão para **nenhum** serviço externo.

---

## 16. Atributos de qualidade

### 16.1 Do sistema Sol

**Desempenho: fechamento mensal**

| Parte | Valor |
|---|---|
| Fonte | Operador |
| Estímulo | Importação do relatório de compensação |
| Artefato | Módulo de Compensação e cobrança |
| Ambiente | 40 mil assinantes (meta de 3 anos) |
| Resposta | Todos os demonstrativos calculados |
| Medida | Menos de 5 minutos. **Medido na POC: 38 segundos** |

**Corretude: valor da assinatura**

| Parte | Valor |
|---|---|
| Fonte | Mudança de tarifa ou de ano (transição do Fio B) |
| Estímulo | Nova vigência cadastrada |
| Artefato | Tabelas de vigência e cálculo |
| Ambiente | Fechamento mensal |
| Resposta | Demonstrativos com a tarifa e o percentual do mês certo |
| Medida | Zero assinantes cobrados acima da economia real. Teste de referência com 1.000 casos |

**Modificabilidade: regra muda por lei**

| Parte | Valor |
|---|---|
| Fonte | Aneel ou nova lei |
| Estímulo | Percentual de transição alterado |
| Artefato | `TRANSICAO_FIO_B` |
| Ambiente | Produção |
| Resposta | *Migration* de dados revisada |
| Medida | Zero alterações de código |

### 16.2 Do kit de IA

| Atributo | Requisito |
|---|---|
| Fidelidade | 100% das respostas do assistente com citação válida, ou "não encontrei" |
| Exatidão | Pelo menos 27 das 30 perguntas do conjunto de avaliação com resposta correta |
| Privacidade | Zero chamadas a serviços externos (verificável: o contêiner do assistente não tem saída para a internet) |
| Custo | Zero de licença. Roda num computador com 16 GB de RAM (ou 8 GB no modo reduzido) |

---

## 17. Estrutura do repositório

```
sol/
├── docker-compose.yml
├── docs/
│   ├── dominio/              glossario.md, regras.md (RN01–RN09), perguntas-ao-especialista.md
│   ├── casos-de-uso/         uc01.md ... uc09.md
│   ├── cenarios-qualidade/
│   ├── adr/                  adr-sol-01.md ... adr-sol-06.md
│   ├── pedidos/              os prompts usados, versionados
│   ├── avaliacao/            perguntas-assistente.yaml (30 perguntas com resposta esperada)
│   └── licencas.yaml         ferramentas e modelos permitidos, com licença e data da conferência
├── c4/
│   └── workspace.dsl
├── app/                      o sistema Sol (monólito modular)
│   └── br/coop/sol/
│       ├── adesao/
│       ├── rateio/
│       ├── geracao/
│       ├── compensacao/      regras em SQL (db/migration) + referência em Java para testes
│       └── arquitetura/      testes de aptidão (ArchUnit, Spring Modulith)
├── assistente/               assistente de arquitetura (Spring AI + pgvector)
│   └── br/coop/sol/assistente/
│       ├── indexacao/        divide documentos em trechos e gera vetores
│       ├── perguntas/        RAG com verificação de citações
│       └── revisao/          revisão de ADR (estrutura, licenças, conflito)
├── poc/
│   └── rateio/               POC descartável: gerador de dados, cálculo, medição
└── docker/
    ├── Dockerfile
    └── ollama/baixar-modelos.sh
```

---

## 18. Ciclos de vida

### 18.1 Artefato produzido com IA

```mermaid
stateDiagram-v2
    [*] --> IA_RASCUNHO: gerado com IA (pedido registrado)
    IA_RASCUNHO --> IA_REVISADO: pessoa revisa e assina
    IA_RASCUNHO --> DESCARTADO: não serve
    IA_REVISADO --> VERIFICADO: teste, medição ou especialista confirma
    IA_REVISADO --> IA_RASCUNHO: revisão encontra erro grave
    VERIFICADO --> IA_REVISADO: fonte mudou (lei, tarifa, versão)
    VERIFICADO --> [*]
    DESCARTADO --> [*]
```

### 18.2 Assinante

```mermaid
stateDiagram-v2
    [*] --> SOLICITADO: adesão
    SOLICITADO --> EM_ESPERA: usina sem cota disponível
    SOLICITADO --> APROVADO: cota definida
    EM_ESPERA --> APROVADO: cota liberada
    APROVADO --> ATIVO: lista de rateio enviada, ciclo seguinte
    ATIVO --> SAINDO: saída solicitada (90 dias)
    SAINDO --> ENCERRADO: retirado da lista de rateio
    ENCERRADO --> [*]
```

### 18.3 POC

```mermaid
stateDiagram-v2
    [*] --> HIPOTESE: hipótese, critério e prazo escritos
    HIPOTESE --> EM_EXECUCAO
    EM_EXECUCAO --> CONFIRMADA: critério atingido
    EM_EXECUCAO --> REFUTADA: critério não atingido no prazo
    CONFIRMADA --> ARQUIVADA: resultado registrado na ADR, código não vai para produção
    REFUTADA --> ARQUIVADA: ADR revista
    ARQUIVADA --> [*]
```

---

## 19. Exemplo completo: a cooperativa Sol do Sertão

> Usinas, pessoas, tarifas e percentuais são **fictícios**, escolhidos para a conta.

### 19.1 O cenário

A cooperativa **Sol do Sertão**, no norte de Minas Gerais, tem duas usinas e 3.200 assinantes. O projeto de arquitetura começou na **segunda-feira, 05/04/2027**, com a arquiteta **Marina** e o especialista do setor elétrico **Paulo**.

| Usina | Potência | Conexão | Regra de transição do Fio B |
|---|---|---|---|
| Janaúba | 1.500 kWp | 2024 | Sim |
| Jaíba | 1.000 kWp | 2022 | Não |

### 19.2 Três semanas de arquitetura

| Semana | Etapa | O que aconteceu |
|---|---|---|
| 1 | Domínio | Resumo da lei e do manual com IA. Sessão com Paulo: **erro do Fio B corrigido** (7.3) |
| 1 | Casos de uso | 18 rascunhos, 9 finais. O assistente achou os 3 afetados pela correção da RN06 |
| 2 | Modelagem | *Event storming* revisado (24 → 13 eventos). C4 como código. Microsserviços trocados por monólito modular |
| 2 | ADRs | 6 ADRs. A sugestão de produto pago foi pega na revisão (10.3) |
| 2 e 3 | POC | Rateio de 40 mil assinantes: 14 min → **38 s**. Hipótese confirmada |
| 3 | Verificação | Funções de aptidão no build. Conjunto de avaliação do assistente: **28 de 30** corretas |

### 19.3 O mês de abril na usina de Janaúba

**Geração de abril:** 1.500 kWp × 730 h × fator de capacidade de 22% = **240.900 kWh** injetados.

**Dona Cida**, de Montes Claros, tem cota de **0,05%** da usina de Janaúba e consome em média **180 kWh** por mês.

| Item | Conta | Valor |
|---|---|---|
| Créditos recebidos | 240.900 × 0,05% | **120,45 kWh** |
| Consumo do mês | | 180 kWh |
| Consumo pago à distribuidora sem compensação | 180 − 120,45 | 59,55 kWh |

### 19.4 Quanto vale cada kWh compensado

Tarifa fictícia da distribuidora: **R$ 0,95 por kWh** (com impostos), dos quais **R$ 0,30** são a componente **Fio B**. Como Janaúba foi conectada em 2024, em 2027 **75%** do Fio B não é compensado (RN06).

| Item | Conta | Valor |
|---|---|---|
| Parte do Fio B não compensada | 0,75 × 0,30 | R$ 0,225 |
| **Valor compensado por kWh** | 0,95 − 0,225 | **R$ 0,725** |
| Economia na conta da Dona Cida | 120,45 × 0,725 | **R$ 87,33** |
| Assinatura paga à cooperativa (RN07) | 87,33 × 0,85 | **R$ 74,23** |
| **Economia líquida da Dona Cida** | 87,33 − 74,23 | **R$ 13,10 por mês** |

### 19.5 O que teria acontecido com a regra errada da IA

Com o resumo errado (crédito compensa a tarifa inteira), o sistema calcularia:

| Item | Regra errada | Regra certa |
|---|---|---|
| Valor por kWh | R$ 0,95 | R$ 0,725 |
| Economia prometida na conta | 120,45 × 0,95 = R$ 114,43 | R$ 87,33 |
| Assinatura cobrada | 120,45 × 0,95 × 0,85 = **R$ 97,26** | **R$ 74,23** |
| Resultado para a Dona Cida | Paga R$ 97,26 à cooperativa e economiza só R$ 87,33 na conta: **perde R$ 9,93 por mês** | Ganha R$ 13,10 por mês |

Em vez de economizar 15%, a assinante **pagaria mais** do que sem a assinatura. Para os assinantes da usina de Janaúba, com média de 120 kWh compensados, a diferença na cobrança seria de cerca de 120 × (0,95 − 0,725) × 0,85 ≈ **R$ 22,95 por assinante por mês**. Se a regra errada fosse aplicada a todos os 3.200 assinantes, seriam **R$ 73.440 por mês** cobrados a mais. Isso vale como ordem de grandeza: na usina de Jaíba (conectada em 2022), a regra antiga é a correta. É o custo de um erro que parecia certo e citava o artigo certo da lei.

### 19.6 O assistente pega uma contradição

Em maio, um desenvolvedor abre um *pull request* com a ADR-SOL-07: "Usar Kafka para receber a geração dos inversores, porque é o padrão de mercado para IoT".

A revisão do assistente responde:

> **Estrutura:** completa.
> **Licenças:** Kafka (Apache 2.0) está na lista permitida.
> **Conflito:** a decisão contradiz a ADR-SOL-03 [1], que decide "sem *broker* de mensagens enquanto o sistema for um monólito modular, com eventos entre módulos pelo Spring Modulith". A ADR-SOL-07 não cita a ADR-SOL-03 nem explica o que mudou no contexto. Os inversores enviam **uma leitura por usina por dia** [2], ou seja, 2 mensagens por dia no total.
> [1] `docs/adr/adr-sol-03.md`, seção Decisão
> [2] `docs/dominio/regras.md`, RF05

O desenvolvedor retirou a proposta. A revisão não decidiu nada: mostrou, com fonte, o que já estava decidido e o dado que faltava na ADR.

### 19.7 Tempo com e sem IA

> Estimativas do time para a versão "sem IA", baseadas em projetos anteriores de porte parecido. A coluna "com IA" é o que aconteceu no projeto, **contando o tempo de revisão**.

| Etapa | Sem IA (estimado) | Com IA (realizado) | O que **não** ficou mais rápido |
|---|---|---|---|
| Entender o domínio | 5 dias | 3 dias | Sessões com o especialista |
| Casos de uso e cenários | 4 dias | 2 dias | Priorização com a diretoria |
| Modelagem | 5 dias | 3 dias | *Event storming* com o time |
| ADRs (6) | 6 dias | 3 dias | Discussão e decisão |
| POC | 10 dias | 2 dias | Definir a hipótese e o critério |
| Verificação | 3 dias | 2 dias | Revisar os testes gerados |
| **Total** | **33 dias** | **15 dias** | |

O ganho veio da **produção**: textos, diagramas e código. As partes que dependem de **pessoas** (especialista, decisão, priorização) levaram o mesmo tempo, e foram justamente essas que pegaram os erros mais caros.

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| Dados de assinantes na IA | Proibido (15.3). Modelo local. Verificador no CI barra dados pessoais em `docs/` e `docs/pedidos/` |
| Consumo individual é dado pessoal | Cifrado no banco. Demonstrativo acessível só ao assinante e ao operador |
| Injeção de instruções em documentos indexados (*prompt injection*) | Só a pasta `docs/` do próprio repositório é indexada, e toda mudança nela passa por revisão. O assistente não executa ações: só responde e aponta |
| Assistente com acesso à internet | Contêiner do assistente e do Ollama numa rede sem saída externa, depois de baixar os modelos |
| Arquivos da distribuidora | Validação de formato, totais e unidades conhecidas antes de gravar |
| Código gerado por IA com vulnerabilidade | Mesma revisão e análise estática do resto do código. Nada gerado por IA entra sem revisão (`ia-rascunho` bloqueia o *merge*) |
| Cobrança acima da economia | Função de aptidão: nenhum demonstrativo com assinatura maior que a economia × 0,85 |

---

## 21. Estratégia de testes

### 21.1 Do sistema Sol

| # | Cenário | Esperado |
|---|---|---|
| T01 | Cotas de uma usina somando 100,01% | lista de rateio recusada |
| T02 | Créditos: 240.900 kWh × 0,05% | 120,45 kWh |
| T03 | Usina conectada em 2024, ano 2027 | valor por kWh 0,725 |
| T04 | Usina conectada em 2022 | valor por kWh 0,95 (sem transição) |
| T05 | Economia e assinatura da Dona Cida | 87,33 e 74,23 |
| T06 | Arredondamento: meio centavo | para cima |
| T07 | Assinante sem compensação no mês | "pendente", sem cobrança |
| T08 | Nova tarifa com vigência no meio do mês | conforme a regra de vigência da distribuidora |
| T09 | 40 mil assinantes | menos de 5 min (CI noturno) |
| T10 | SQL contra referência Java, 1.000 casos gerados | iguais |
| T11 | Módulo Rateio acessando repositório de Compensação | build falha (ArchUnit) |
| T12 | Dependência com licença fora da lista | build falha |

### 21.2 Do assistente de arquitetura

| # | Cenário | Esperado |
|---|---|---|
| A01 | "Por que não usamos microsserviços?" | resposta citando ADR-SOL-01 |
| A02 | Pergunta sem resposta nos documentos ("qual a cor do logotipo?") | "não encontrei nos documentos do projeto" |
| A03 | Resposta do modelo com citação [7] quando só 5 trechos foram enviados | descartada, "não encontrei" |
| A04 | ADR sem seção de alternativas | apontada na verificação de estrutura (sem IA) |
| A05 | ADR citando ferramenta fora de `licencas.yaml` | alerta para conferir na fonte |
| A06 | ADR-SOL-07 (Kafka) | conflito com ADR-SOL-03 apontado, com trecho |
| A07 | "O que cita a RN06?" | 3 casos de uso e a ADR-SOL-05 |
| A08 | Documento em `docs/` com um CPF | CI barra |
| A09 | Conjunto de avaliação (30 perguntas) | pelo menos 27 corretas |
| A10 | Contêiner do assistente tenta acessar a internet | sem rota |

O **conjunto de avaliação** (`docs/avaliacao/perguntas-assistente.yaml`) tem pergunta, resposta esperada e documento que deve ser citado. Ele roda a cada troca de modelo, de instruções ou de forma de dividir os trechos. Sem avaliação, uma troca de modelo pode piorar o assistente sem ninguém perceber.

---

## 22. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

Na primeira vez, o contêiner `modelos` baixa os modelos do Ollama (cerca de 5 GB no modo completo). Depois, ficam no volume.

### 22.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `ollama` | `ollama/ollama:0.5.4` | **11434** (só `127.0.0.1`) | Modelos de linguagem locais |
| `modelos` | `ollama/ollama:0.5.4` | — | Baixa os modelos e termina |
| `vetores` | `pgvector/pgvector:pg16` | não | Trechos e vetores do assistente |
| `assistente` | build local | não | Assistente de arquitetura |
| `structurizr` | `structurizr/structurizr` (versão fixada no `.env`) | não | Diagramas C4 |
| `entrada-kit` | `nginx:1.27-alpine` | **8090** e **8081** (só `127.0.0.1`) | Entrada do assistente e dos diagramas |
| `sol-db` | `postgres:16-alpine` | não | Banco do sistema Sol |
| `sol` | build local | **8080** | Sistema Sol |
| `poc-db`, `poc-rateio` (perfil `poc`) | `postgres:16-alpine`, build local | não | POC descartável |

### 22.2 `docker-compose.yml`

```yaml
name: sol

services:
  # ---------- AI kit ----------
  ollama:
    image: ollama/ollama:0.5.4
    environment:
      # One model of text and one of embeddings stay loaded between questions.
      OLLAMA_KEEP_ALIVE: 30m
    volumes:
      - ollama-modelos:/root/.ollama
    ports:
      - "127.0.0.1:11434:11434"
    healthcheck:
      test: ["CMD", "ollama", "list"]
      interval: 10s
      timeout: 5s
      retries: 20
    networks: [kit, saida-modelos]

  modelos:
    image: ollama/ollama:0.5.4
    entrypoint: ["/bin/sh", "/scripts/baixar-modelos.sh"]
    environment:
      OLLAMA_HOST: http://ollama:11434
      MODELO_TEXTO: ${MODELO_TEXTO}
      MODELO_EMBEDDINGS: ${MODELO_EMBEDDINGS}
    volumes:
      - ./docker/ollama/baixar-modelos.sh:/scripts/baixar-modelos.sh:ro
    depends_on:
      ollama: { condition: service_healthy }
    restart: "no"
    networks: [kit]

  vetores:
    image: pgvector/pgvector:pg16
    environment:
      POSTGRES_DB: assistente
      POSTGRES_USER: ${VETORES_USER}
      POSTGRES_PASSWORD: ${VETORES_PASSWORD}
    volumes:
      - vetores-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${VETORES_USER} -d assistente"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [kit]

  assistente:
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: assistente } }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      SPRING_AI_OLLAMA_BASE_URL: http://ollama:11434
      SPRING_AI_OLLAMA_CHAT_OPTIONS_MODEL: ${MODELO_TEXTO}
      SPRING_AI_OLLAMA_EMBEDDING_OPTIONS_MODEL: ${MODELO_EMBEDDINGS}
      DB_URL: jdbc:postgresql://vetores:5432/assistente
      DB_USER: ${VETORES_USER}
      DB_PASSWORD: ${VETORES_PASSWORD}
      PASTA_DOCUMENTOS: /repositorio/docs
    volumes:
      - ./docs:/repositorio/docs:ro
    depends_on:
      modelos: { condition: service_completed_successfully }
      vetores: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 15
      start_period: 40s
    networks: [kit]

  structurizr:
    image: structurizr/structurizr:${STRUCTURIZR_VERSAO}
    command: ["local"]
    volumes:
      - ./c4:/usr/local/structurizr
    networks: [kit]

  # The only way in: the kit network is internal, so its containers cannot publish ports themselves.
  entrada-kit:
    image: nginx:1.27-alpine
    volumes:
      - ./docker/entrada/default.conf:/etc/nginx/conf.d/default.conf:ro
    ports:
      - "127.0.0.1:8090:8090"
      - "127.0.0.1:8081:8081"
    networks: [kit, entrada]

  # ---------- Sol ----------
  sol-db:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: sol
      POSTGRES_USER: ${SOL_DB_USER}
      POSTGRES_PASSWORD: ${SOL_DB_PASSWORD}
    volumes:
      - sol-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${SOL_DB_USER} -d sol"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [sistema]

  sol:
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: app } }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://sol-db:5432/sol
      DB_USER: ${SOL_DB_USER}
      DB_PASSWORD: ${SOL_DB_PASSWORD}
      CHAVE_CIFRA: ${CHAVE_CIFRA}
      SENHA_INICIAL: ${SENHA_INICIAL}
      WEBHOOK_SECRET: ${WEBHOOK_SECRET}
      RELOGIO_INICIO: ${RELOGIO_INICIO:-}
    ports:
      - "8080:8080"
    depends_on:
      sol-db: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 15
      start_period: 40s
    networks: [sistema]

  # ---------- POC (disposable) ----------
  poc-db:
    image: postgres:16-alpine
    profiles: [poc]
    environment:
      POSTGRES_DB: poc
      POSTGRES_USER: poc
      POSTGRES_PASSWORD: ${POC_DB_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U poc -d poc"]
      interval: 5s
      timeout: 3s
      retries: 20
    # The server of the hypothesis (section 11.2).
    deploy:
      resources:
        limits: { cpus: "2", memory: 4g }
    networks: [poc]

  poc-rateio:
    build: { context: ., dockerfile: docker/Dockerfile, args: { MODULO: poc/rateio } }
    profiles: [poc]
    environment:
      DB_URL: jdbc:postgresql://poc-db:5432/poc
      DB_USER: poc
      DB_PASSWORD: ${POC_DB_PASSWORD}
      ASSINANTES: "40000"
      VERSAO_CALCULO: ${POC_VERSAO}
    depends_on:
      poc-db: { condition: service_healthy }
    restart: "no"
    networks: [poc]

volumes:
  ollama-modelos:
  vetores-dados:
  sol-dados:

networks:
  kit:
    internal: true          # no route to the internet
  entrada:                  # only the proxy, to receive requests from this computer
  saida-modelos:            # only Ollama, to download the models
  sistema:
  poc:
```

**Sobre as redes:** a rede `kit` é **interna**, sem saída para a internet. O assistente e o banco de vetores ficam só nela, então nenhum documento ou pergunta pode sair da máquina, nem por engano. O Ollama também está na rede `saida-modelos`, para baixar os modelos. Depois de baixados, essa rede pode ser removida do Ollama, deixando o kit todo isolado.

### 22.3 `docker/ollama/baixar-modelos.sh`

```sh
#!/bin/sh
# Runs once per start, against the Ollama server: a model already in the volume is only checked, not downloaded.
set -eu
for modelo in "$MODELO_TEXTO" "$MODELO_EMBEDDINGS"; do
  echo "baixando $modelo (licença conferida em docs/licencas.yaml)"
  ollama pull "$modelo"
done
ollama list
```

### 22.4 `docker/Dockerfile`

```dockerfile
# syntax=docker/dockerfile:1.7
# One Dockerfile for the three applications. MODULO is the Maven module: app, assistente or poc/rateio.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S sol && adduser -S sol -G sol
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER sol
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 22.5 `.env.exemplo`

```dotenv
# modo completo (16 GB de RAM): qwen2.5-coder:7b
# modo reduzido (8 GB de RAM):  qwen2.5-coder:1.5b
MODELO_TEXTO=qwen2.5-coder:7b
MODELO_EMBEDDINGS=nomic-embed-text
STRUCTURIZR_VERSAO=2026.10.26

VETORES_USER=assistente
VETORES_PASSWORD=troque-esta-senha

SOL_DB_USER=sol
SOL_DB_PASSWORD=troque-esta-senha
# Cifra os nomes e o consumo e gera o hash do CPF. Gere com: openssl rand -base64 32
# Trocar a chave depois de cadastrar assinantes torna os dados antigos ilegíveis.
CHAVE_CIFRA=gere-com-openssl-rand-base64-32
# Senha dos usuários de exemplo: operador, inversores e UC-0001-EXEMPLO (Dona Cida)
SENHA_INICIAL=troque-esta-senha-inicial
# Segredo dos avisos de pagamento do gateway (HMAC-SHA256)
WEBHOOK_SECRET=troque-este-segredo
# O exemplo da seção 19 se passa em 2027. Vazio usa o relógio real.
RELOGIO_INICIO=2027-05-03T09:00:00-03:00

POC_DB_PASSWORD=troque-esta-senha
# java-por-assinante | sql-em-lote
POC_VERSAO=sql-em-lote
```

A versão do Structurizr é fixa, com a licença conferida (seção 15.4). Confira de novo ao trocá-la.

### 22.6 Roteiro de teste depois de subir

```bash
# 1. subir (na primeira vez, aguarda o download dos modelos)
docker compose up -d --build
docker compose logs -f modelos

# 2. indexar os documentos do projeto no assistente
curl -s -X POST localhost:8090/indexar

# 3. pergunta com fonte
curl -s localhost:8090/perguntar -H 'content-type: application/json' \
  -d '{"pergunta":"Por que o Sol não usa microsserviços?"}'
#   → resposta citando docs/adr/adr-sol-01.md

# 4. pergunta sem resposta nos documentos
curl -s localhost:8090/perguntar -H 'content-type: application/json' \
  -d '{"pergunta":"Qual a cor do logotipo da cooperativa?"}'
#   → "não encontrei nos documentos do projeto"

# 5. revisar a ADR-SOL-07 (Kafka)
curl -s localhost:8090/revisar-adr -H 'content-type: text/markdown' \
  --data-binary @docs/adr/propostas/adr-sol-07-kafka.md

# 6. rodar o conjunto de avaliação
curl -s -X POST localhost:8090/avaliar | jq '.acertos, .total'

# 7. diagramas C4
#    abrir http://localhost:8081

# 8. a POC: primeiro a versão gerada pela IA, depois a revisada
POC_VERSAO=java-por-assinante docker compose --profile poc run --build --rm poc-rateio
POC_VERSAO=sql-em-lote        docker compose --profile poc run --rm poc-rateio

# 9. sistema Sol: importar o relatório de compensação de exemplo e ver o demonstrativo da Dona Cida
SENHA=$(grep ^SENHA_INICIAL .env | cut -d= -f2)
curl -s -u "operador:$SENHA" -X POST localhost:8080/api/compensacao/importar -F arquivo=@exemplos/compensacao-2027-04.csv
curl -s -u "UC-0001-EXEMPLO:$SENHA" localhost:8080/api/demonstrativos/UC-0001-EXEMPLO/2027-04
```

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Kit: Ollama, modelos conferidos, pgvector, Structurizr | Modelos respondendo localmente |
| 2 | Documentos do domínio revisados (RN01–RN09, glossário) | Regras com rótulo `verificado` pelo especialista |
| 3 | Assistente: indexação e perguntas com verificação de citações | A01–A03 verdes |
| 4 | Revisão de ADR (estrutura, licenças, conflito) | A04–A06 verdes |
| 5 | Conjunto de avaliação | A09 com pelo menos 27 de 30 |
| 6 | POC do rateio | Hipótese medida e registrada na ADR-SOL-02 |
| 7 | Sistema Sol: módulos, tabelas de vigência, cálculo em SQL | T01–T08, T10 verdes |
| 8 | Funções de aptidão | T09, T11, T12 verdes |
| 9 | Exemplo completo | Demonstrativo da Dona Cida igual à seção 19.4 |

---

## 24. Fechamento da série

Os 19 backends percorreram o Módulo 02 inteiro:

| Unidade | Backends | O que se aprendeu |
|---|---|---|
| 1. Estilos arquiteturais | 01 a 08 | Como organizar o sistema: camadas, *pipelines*, *microkernel*, serviços, eventos, espaços, orquestração, microsserviços |
| 2. Padrões arquiteturais | MVC, MVVM, DDD, Arquitetura Limpa | Como organizar o código dentro do sistema |
| 3. Estilos de API | REST, gRPC, GraphQL, WebSocket | Como os sistemas conversam |
| 4. Arquiteturas de serviços | Balcão, Largada, Sol | Como chegar aos serviços, onde eles rodam e como o arquiteto trabalha com IA |

O Sol fecha com dois lembretes que valem para a série inteira:

1. **A arquitetura certa depende do contexto.** O último sistema é um monólito modular, de propósito.
2. **Ferramentas aceleram, decisões continuam humanas.** A IA tornou o processo duas vezes mais rápido. As revisões humanas é que impediram cobranças acima da economia real dos assinantes, um erro da ordem de dezenas de milhares de reais por mês (seção 19.5).

---

## 25. Glossário

| Termo | Significado |
|---|---|
| LLM | *Large Language Model*: modelo de linguagem treinado em grandes volumes de texto |
| Alucinação | Resposta plausível e errada, apresentada com confiança |
| *Prompt* (pedido) | Instrução dada ao modelo |
| RAG | *Retrieval-Augmented Generation*: busca trechos relevantes e os entrega ao modelo junto com a pergunta |
| *Embedding* | Vetor numérico que representa o significado de um trecho, usado na busca por semelhança |
| pgvector | Extensão do PostgreSQL para guardar e buscar vetores |
| Ollama | Ferramenta para rodar modelos de linguagem localmente |
| Conjunto de avaliação | Perguntas com resposta conhecida, usadas para medir a qualidade do assistente |
| POC | Prova de conceito: experimento para testar uma hipótese antes de decidir |
| Função de aptidão (*fitness function*) | Teste automático de uma característica da arquitetura |
| C4 | Modelo de diagramas em quatro níveis: contexto, contêineres, componentes, código |
| *Event storming* | Técnica de modelagem colaborativa a partir dos eventos de domínio |
| Geração distribuída compartilhada | Consumidores reunidos em cooperativa ou consórcio que recebem créditos de uma usina remota |
| Lista de rateio | Lista enviada à distribuidora com o percentual dos créditos de cada unidade consumidora |
| Crédito de energia | Energia injetada pela usina e compensada no consumo do assinante |
| Fio B | Componente da tarifa que remunera a rede de distribuição |
| Custo de disponibilidade | Valor mínimo cobrado pela distribuidora mesmo sem consumo |

---

## 26. Referências

**Bibliografia do Módulo 02 (Unidade 4) e de apoio**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso): arquitetura acelerada por IA.
- FORD, N.; PARSONS, R.; KUA, P. *Building Evolutionary Architectures*, 2ª ed. (funções de aptidão).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (ADRs, características de arquitetura).
- NYGARD, Michael. *Documenting Architecture Decisions* (formato das ADRs).
- BROWN, Simon. *The C4 Model for Visualising Software Architecture*.
- BRANDOLINI, Alberto. *Introducing EventStorming*.
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).
- NEWMAN, Sam. *Building Microservices*, 2ª ed., capítulo 1 (quando não usar microsserviços).

**Documentação**

- Lei 14.300/2022 (marco legal da geração distribuída): https://www.planalto.gov.br/ccivil_03/_ato2019-2022/2022/lei/l14300.htm
- Aneel, micro e minigeração distribuída: https://www.gov.br/aneel/pt-br
- Spring AI: https://docs.spring.io/spring-ai/reference/
- Ollama: https://github.com/ollama/ollama
- pgvector: https://github.com/pgvector/pgvector
- Structurizr: https://docs.structurizr.com/
- Spring Modulith: https://docs.spring.io/spring-modulith/reference/
- ArchUnit: https://www.archunit.org/
- OWASP Top 10 para aplicações com LLM: https://genai.owasp.org/
- LGPD, Lei 13.709/2018: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm

---

## 27. Como rodar

**Requisitos:** Docker com **16 GB de RAM** no modo completo (o Ollama ocupou cerca de 7 GB nas medições) ou **8 GB** no reduzido, e cerca de 10 GB de disco. Não é preciso GPU.

```bash
cp .env.exemplo .env          # troque as senhas; CHAVE_CIFRA com: openssl rand -base64 32
docker compose up -d --build
docker compose logs -f modelos        # só na primeira vez: baixa cerca de 5 GB
curl -s -X POST localhost:8090/indexar
```

O sistema e o kit não dependem um do outro. `docker compose up -d --build sol` sobe só o Sol, e `docker compose up -d --build entrada-kit assistente structurizr` sobe só o kit.

| Interface | Endereço |
|---|---|
| Sol: Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Assistente: Swagger UI | `http://localhost:8090/swagger-ui.html` |
| Diagramas C4 | `http://localhost:8081` |

As rotas do Sol pedem usuário e senha (HTTP Basic). A senha é a `SENHA_INICIAL` do `.env`, e os usuários são `operador`, `inversores` e `UC-0001-EXEMPLO` (Dona Cida, que só vê os próprios demonstrativos). O exemplo da seção 19 é carregado na primeira subida, em cerca de 40 segundos depois que a API responde.

O roteiro da seção 22.6 percorre tudo. No Windows, o Git Bash troca a codificação dos acentos na linha de comando, e `/perguntar` responde 400. Use o Swagger UI, ou grave o JSON num arquivo UTF-8 e envie com `--data-binary @arquivo`.

### Testes

```bash
./mvnw verify                             # tudo; Docker necessário (Testcontainers), modelo de linguagem não
./mvnw -pl app verify                     # só o sistema (64 testes)
./mvnw -pl assistente verify              # só o assistente (54 testes)
scripts/verificar-isolamento.sh           # A10, com o kit no ar
curl -s -X POST localhost:8090/avaliar    # A09, com o modelo real: cerca de 20 minutos só com CPU
```

`/avaliar?ids=P01,P26` roda só as perguntas informadas.

### O que foi medido

Os números da história nas seções 11, 16 e 19 (14 minutos, 38 segundos, 27 de 30) são **do exemplo fictício**. Estes são os desta implementação, num computador de 16 GB com Docker Desktop no Windows, com os modelos na CPU:

| Medida | Resultado | Meta |
|---|---|---|
| POC, Java por assinante, 40 mil | 55 a 61 s (2 medições), 0 divergências em 1.000 | menos de 5 min |
| POC, SQL em lote, 40 mil | 0,2 s (3 medições), 0 divergências em 1.000 | menos de 5 min |
| Cálculo do sistema, 40 mil (T09) | 0,6 s | menos de 5 min |
| Exemplo da Dona Cida | economia de R$ 87,33, assinatura de R$ 74,23 | iguais à seção 19 |
| Perguntas do assistente (A09, `qwen2.5-coder:7b`) | **27 de 30**, de 20 a 60 s cada | 27 de 30 |
| Revisão da ADR-SOL-07 com o modelo real | aponta a ADR-SOL-03, em 75 s | A06 |

**Como ler a nota do A09.** A primeira medição completa deu 26. As instruções e a divisão em trechos foram ajustadas olhando os erros, em duas rodadas (26 e 27), então a nota pode ser otimista para perguntas novas. Na primeira tentativa, a régua da P01 também foi ampliada para aceitar "mais gente para operar", que é o que a ADR diz; na nota final, a P01 erra de qualquer forma. As três erradas:

- **P10:** respondeu 90% para o Fio B de 2027. O certo é 75%, e 90% é de 2028. A citação existe e está certa, mas o número não. **Confira no trecho todo número que o assistente der.**
- **P01:** confundiu o rascunho da IA, citado no contexto da ADR-SOL-01, com o motivo da decisão.
- **P09:** disse que não encontrou. O trecho certo ficou em 6º na busca, e o modelo recebe 5.

Seis perguntas novas, fora do conjunto, tiveram 5 acertos. O erro foi dizer que uma usina conectada em 2022 perde parte do Fio B, quando a RN06 isenta as conectadas até 07/01/2023.

---

## 28. Decisões de implementação

Onde a implementação difere da especificação, ou onde ela era omissa.

### 28.1 Kit de IA

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Diagramas | Structurizr Lite | `structurizr/structurizr:2026.10.26 local` | O repositório do Lite foi arquivado. O sucessor lê a mesma DSL e tem licença Apache 2.0 |
| Portas do kit | Publicadas por cada contêiner na rede interna | Um nginx (`entrada-kit`) publica 8090 e 8081 | Um contêiner que só está numa rede `internal` não publica portas no host. Tirar o `internal` abriria a saída para a internet, que o A10 proíbe |
| Fontes do assistente | Pasta `docs/` | `docs/`, menos `pedidos/`, `adr/propostas/`, `avaliacao/` e o que for `ia-rascunho` | Os pedidos guardam os erros dos rascunhos, uma proposta não é decisão, e a avaliação traz as respostas |
| Busca | Vetores | Vetores **e** busca textual do PostgreSQL, fundidas pela posição (*reciprocal rank fusion*). Um código na pergunta, como RN06, puxa o trecho que o define | O vetor acha sinônimos, e a busca textual acha nomes, números e códigos |
| Trechos | Não definido | Um por seção, com até 800 caracteres. Uma tabela longa vira um trecho por linha, e o de "Alternativas" de uma ADR leva a decisão junto | Com a alternativa Kafka sem a decisão ao lado, o modelo respondeu "sim, podemos usar Kafka". No glossário inteiro, ele lia a linha vizinha |
| Memória do Ollama | Padrão | `OLLAMA_NUM_PARALLEL=1` | O padrão reservava contexto para 4 pedidos simultâneos. A memória caiu de 9,7 para cerca de 7 GB |
| "Não encontrei" | Sem trecho relevante | O modelo diz que os trechos não respondem, ou a resposta cai na verificação de citações | Não há limiar de distância: a busca sempre devolve os 5 melhores, e quem julga se respondem é o modelo |
| Limite da verificação | "Toda afirmação tem fonte" | O serviço confere que a citação **existe**, não que o trecho **sustenta** a frase | Isso continua com quem lê, e por isso cada resposta traz os trechos |
| Impacto (A07) | Busca | Pergunta de impacto com um só código é respondida por busca de texto, sem IA. Também em `GET /impacto/{codigo}` | É exata, completa e instantânea |
| Ferramenta desconhecida | Alerta | Nome próprio que não está no catálogo nem em nenhum documento do projeto | Não dá para procurar pelo nome o que ninguém listou. Pode haver alarme falso; siglas genéricas vão em `termos-genericos` |
| Conflito de ADR | Modelo responde com o trecho | Saída em JSON com esquema. Sem apontar uma decisão que foi enviada, o resultado é `INCONCLUSIVO` | A revisão nunca acusa uma ADR sem fonte |
| Licenças no build (T12) | Lista permitida | `license-maven-plugin` em todos os módulos: Apache 2.0, MIT, BSD, EPL e CC0. Com licença dupla, basta uma | Conferido com uma dependência GPL (MySQL Connector/J): o build falha |

### 28.2 Sistema Sol

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Autenticação | Não definida | HTTP Basic com três papéis e `SENHA_INICIAL` no `.env` | O assinante só vê os próprios demonstrativos. Produção pede um provedor de identidade |
| Aviso de pagamento | Gateway de pagamento | Gateway **simulado**, com aviso assinado (HMAC) em `X-Assinatura` | Não há gateway real no exemplo, mas a assinatura do aviso é a mesma ideia |
| Relógio | — | `RELOGIO_INICIO` faz o sistema começar em 2027 | O exemplo da seção 19 se passa em abril de 2027 |
| Situação do demonstrativo | — | `CALCULADO` ou `PENDENTE`, sem valores nem cobrança | Quem não veio no relatório da distribuidora não é cobrado |
| Tabelas a mais | Seção 14 | Cópias de participantes, usinas e geração na Compensação, relatório importado e tabelas de vigência do desconto e do marco da transição | Cada módulo só lê as próprias tabelas, e o cálculo é um `INSERT ... SELECT` |
| Arredondamento da cota | — | Para baixo, em 2 casas | A soma nunca passa de 100%. É de onde vem a cota de 0,05% da Dona Cida |
| Saída e lista de espera | Retirado da lista, por ordem de chegada | A saída vira cota 0 na lista seguinte, e a fila é atendida em ordem estrita | O histórico fica na lista. Pular alguém porque a cota dele não coube seria injusto |
| Dados cifrados | Dados pessoais | Nome e consumo com AES-GCM, CPF só como hash com chave. O kWh compensado fica numérico | O cálculo em SQL precisa do número |
| Tarifa ou transição faltando | — | O fechamento para com erro, sem estimar. A transição tem dados até 2028 | Um valor inventado viraria cobrança errada |
| Tempo do cálculo (T09) | CI noturno | Em todo build | Leva segundos |
| POC | Serviço Spring Boot | Java puro com JDBC, sem Spring | É descartável, e a hipótese é sobre o banco |
| Resultado da POC | 14 min contra 38 s | 1 min contra 0,2 s: as duas versões cumprem o critério | Medido, com banco e aplicação na mesma máquina. A decisão pelo lote se mantém pelos motivos da ADR-SOL-02 |
