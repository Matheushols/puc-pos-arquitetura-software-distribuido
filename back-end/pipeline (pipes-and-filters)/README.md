# Lastro: conciliação bancária automática (backend em pipeline)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em pipelines**
> Segundo backend da série do curso. O domínio segue a conciliação bancária oferecida pelos sistemas de gestão financeira para pequenas empresas, como Conta Azul e Omie. O nome "Lastro", a empresa, os clientes, os fornecedores e o banco deste documento são fictícios.

**Status:** implementado. As onze etapas do [plano](#19-plano-de-implementação) estão concluídas, com 111 testes verdes, as regras da seção 10 verificadas por ArchUnit e 97,4% das linhas do pipeline cobertas. Para rodar, veja [Como rodar](#23-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#24-decisões-de-implementação).

---

## English

**Lastro** automates bank reconciliation for small businesses. It imports a bank statement, matches each transaction with the corresponding invoice or bill and marks it as paid. When it is not sure about a match, it suggests one or leaves the transaction for a person to review.

**Tech stack:** Java 21 (virtual threads), Spring Boot 3.5, Spring Data JPA, PostgreSQL, H2, Flyway, Apache Commons CSV, OpenAPI (Swagger UI), JUnit 5, ArchUnit, JaCoCo.

### Highlights

- **OFX and CSV import:** OFX 1.x and 2.x, plus CSV with a layout configured for each account. XML files are read with a secure parser.
- **Seven-step pipeline:** each filter runs on its own virtual thread, connected by bounded queues, so large files do not exhaust memory.
- **Configurable matching score** based on amount, name and date. Only matches above the threshold are applied automatically.
- **Safe to retry:** sending the same file again returns 409, and transactions already imported are skipped.
- **Quarantine for invalid lines,** so one bad record does not stop the import.
- **111 automated tests,** covering 97.4% of the pipeline's lines.

The company, customers and bank in the sample data are fictional.

### How to run

Requires Java 21.

```bash
./mvnw verify             # all tests
./mvnw spring-boot:run    # http://localhost:8080, with an in-memory database and sample data
```

Try it with the sample statement:

```bash
curl -i -F "arquivo=@exemplos/extrato-2026-11-09-a-13.ofx" localhost:8080/api/v1/contas/1/importacoes
curl "localhost:8080/api/v1/contas/1/lancamentos?status=SUGESTAO"     # suggested matches
curl "localhost:8080/api/v1/contas/1/resumo?mes=2026-11"              # monthly summary
```

The API documentation is at `http://localhost:8080/swagger-ui.html`.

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
7. [Arquitetura pipeline](#7-arquitetura-pipeline)
8. [Os filtros, um a um](#8-os-filtros-um-a-um)
9. [ADR-002: adotar pipeline para a importação](#9-adr-002-adotar-pipeline-para-a-importação)
10. [Estrutura de pacotes](#10-estrutura-de-pacotes)
11. [Modelo de dados](#11-modelo-de-dados)
12. [Ciclos de vida](#12-ciclos-de-vida)
13. [API REST](#13-api-rest)
14. [Exemplo completo: uma importação de ponta a ponta](#14-exemplo-completo-uma-importação-de-ponta-a-ponta)
15. [Tratamento de erros](#15-tratamento-de-erros)
16. [Segurança](#16-segurança)
17. [Estratégia de testes](#17-estratégia-de-testes)
18. [Stack e configuração](#18-stack-e-configuração)
19. [Plano de implementação](#19-plano-de-implementação)
20. [Evolução nas próximas unidades](#20-evolução-nas-próximas-unidades)
21. [Glossário](#21-glossário)
22. [Referências](#22-referências)
23. [Como rodar](#23-como-rodar)
24. [Decisões de implementação](#24-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma pequena empresa recebe e paga dezenas de PIX, boletos, TEDs e tarifas por semana. No fim do dia, alguém do financeiro baixa o extrato do banco e confere linha a linha, numa planilha, qual lançamento corresponde a qual conta a receber ou a pagar. O trabalho é repetitivo e sujeito a erro: um recebimento não identificado vira cobrança indevida, e uma tarifa esquecida bagunça o fluxo de caixa.

### 1.2 Proposta

O **Lastro** importa o extrato bancário e faz a **conciliação automática**: casa cada lançamento do banco com o título (conta a receber ou a pagar) correspondente e dá baixa nele. O que o sistema não consegue decidir sozinho vira **sugestão** ou **pendência** para uma pessoa resolver.

### 1.3 O que vem do mercado

| Funcionalidade comum em sistemas de conciliação | No Lastro (MVP) |
|---|---|
| Importar extrato em OFX | Sim (OFX 1.x em SGML e OFX 2.x em XML) |
| Importar extrato em CSV com layout do banco | Sim, com layout configurável por conta |
| Ignorar lançamentos já importados | Sim |
| Regras de categorização por texto do extrato | Sim |
| Conciliação automática com títulos em aberto | Sim |
| Sugestões para confirmação manual | Sim |
| Registrar tarifas e outros lançamentos sem título | Sim, por regra |
| Conexão direta com o banco via Open Finance | Não (ver [seção 20](#20-evolução-nas-próximas-unidades)) |
| Arquivo de retorno CNAB 240/400 | Não, é o primeiro exemplo de extensão do pipeline |
| Pagamento parcial, juros e descontos | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Analista financeiro** | Cadastra contas bancárias, contatos, títulos e regras. Importa extratos. Confirma sugestões e resolve pendências |
| **Sistema** | Executa o pipeline de importação e conciliação |

O MVP atende uma única empresa (sem multiempresa) e não tem login. Ver [seção 16](#16-segurança).

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Cadastro de conta bancária, contatos (clientes e fornecedores), títulos e regras de categorização
- Importação assíncrona de extrato OFX ou CSV
- Pipeline de sete filtros: leitura, normalização, validação, deduplicação, categorização, conciliação e gravação
- Quarentena de linhas inválidas, com motivo
- Métricas por filtro em cada importação
- Confirmação manual de sugestões, vinculação manual e desfazer conciliação

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Autenticação e multiempresa | Mantém o foco no estilo arquitetural | Evolução de segurança |
| CNAB 240/400 | Mostra a extensão do pipeline depois do MVP | Primeira evolução (novo filtro produtor) |
| Open Finance | Depende de integração e consentimento | Unidade 3 (APIs) |
| Pagamento parcial, juros, multa, desconto | Muda a regra de valor exato | Evolução do filtro conciliador |
| Um lançamento quitando vários títulos (e o inverso) | Complexidade combinatória | Evolução do filtro conciliador |

---

## 4. Requisitos funcionais

Prioridade: **M** = obrigatório (*must*), **S** = desejável (*should*).

| ID | Requisito | Prioridade |
|---|---|---|
| RF01 | Cadastrar conta bancária: banco, agência, conta e, se for CSV, o layout do arquivo | M |
| RF02 | Cadastrar contato (cliente ou fornecedor) com um ou mais **nomes no extrato** (apelidos) | M |
| RF03 | Cadastrar título a receber ou a pagar: contato, descrição, categoria, valor e vencimento | M |
| RF04 | Listar títulos por status e período | M |
| RF05 | Cadastrar, listar e reordenar regras de categorização | M |
| RF06 | Enviar um extrato para importação e receber o identificador da importação | M |
| RF07 | Consultar a situação de uma importação, com as contagens de cada filtro | M |
| RF08 | Consultar a quarentena de uma importação | M |
| RF09 | Listar lançamentos por conta, status e período | M |
| RF10 | Confirmar uma sugestão de conciliação | M |
| RF11 | Vincular manualmente um lançamento pendente a um título | M |
| RF12 | Registrar manualmente um lançamento sem título, com categoria | M |
| RF13 | Desfazer uma conciliação | M |
| RF14 | Consultar o resumo do mês da conta: total conciliado, sugestões e pendências | S |

---

## 5. Regras de negócio

### Entrada

- **RN01: arquivo aceito.** Até 5 MB e até 20.000 lançamentos. O formato é detectado pelo conteúdo: começa com `OFXHEADER:` (OFX 1.x), contém `<OFX>` em XML (OFX 2.x) ou é tratado como CSV pelo layout da conta. A extensão do arquivo não é usada para decidir.
- **RN02: arquivo repetido.** O sistema calcula o SHA-256 do arquivo. Se um arquivo idêntico já foi importado na mesma conta, a importação é recusada antes do pipeline começar (409).
- **RN03: conta certa.** No OFX, os campos `BANKID` e `ACCTID` têm que bater com a conta escolhida. Caso contrário, a importação é recusada (422). Isso evita importar o extrato de uma conta na outra.
- **RN04: codificação.** O OFX 1.x é lido na codificação declarada no cabeçalho (`CHARSET:1252` é comum nos bancos brasileiros). O CSV usa a codificação do layout da conta.

### Normalização

- **RN05: data.** No OFX, `DTPOSTED` vem como `AAAAMMDDhhmmss[-3:BRT]`. Vale só a parte da data, no fuso do banco. No CSV, vale o formato do layout (por exemplo `dd/MM/yyyy`).
- **RN06: valor.** O valor vira `BigDecimal` com 2 casas, com crédito positivo e débito negativo. O normalizador aceita ponto ou vírgula como separador decimal e separador de milhar no CSV (`1.250,00`), porque alguns bancos fogem do padrão do OFX.
- **RN07: texto.** O histórico (`MEMO` ou `NAME`) é convertido para maiúsculas, sem acentos e com espaços repetidos removidos. Esse **histórico normalizado** é o que as regras e o conciliador comparam.

### Validação (quarentena)

- **RN08: linhas inválidas.** Vão para a quarentena, com motivo, as linhas com valor zero, sem data, com data fora do período declarado no extrato (`DTSTART` a `DTEND`, quando existir) ou com histórico que começa com `SALDO` (linhas informativas de saldo, comuns em CSV).
- **RN09: uma linha ruim não derruba a importação.** A linha inválida é desviada para a quarentena e o resto do extrato segue.

### Deduplicação

- **RN10: chave do lançamento.** Se o lançamento tem `FITID` (OFX), a chave é `(conta, FITID)`. Sem `FITID` (CSV), a chave é o SHA-256 de `conta | data | valor | histórico normalizado | ordinal`. O ordinal é a posição da linha entre as idênticas no mesmo arquivo, para que duas tarifas iguais no mesmo dia não virem uma só.
- **RN11: já importado.** Um lançamento cuja chave já existe é descartado e contado como duplicado. Isso é normal quando o usuário importa extratos com períodos que se sobrepõem.

### Categorização

- **RN12: regras em ordem.** Cada regra tem `texto` (procurado dentro do histórico normalizado), `sentido` (`CREDITO`, `DEBITO` ou `AMBOS`), `categoria`, `prioridade` e `registrarSemTitulo`. As regras são avaliadas por prioridade crescente, e **a primeira que casar vence**.
- **RN13: categoria padrão.** Se nenhuma regra casar, a categoria é "A classificar".
- **RN14: categoria final.** Quando o lançamento é conciliado com um título, a categoria do título prevalece sobre a da regra.

### Conciliação

- **RN15: candidatos.** Um título é candidato para um lançamento quando estes quatro critérios valem ao mesmo tempo:
  - o título está `ABERTO`;
  - o sentido combina: crédito com título a receber, débito com título a pagar;
  - o valor do título é **exatamente** o valor absoluto do lançamento;
  - a data do lançamento está a no máximo 5 dias corridos do vencimento, antes ou depois.
- **RN16: pontuação** (de 0 a 100):

  | Critério | Pontos |
  |---|---|
  | É candidato (valor exato e dentro da janela) | 50 |
  | O histórico normalizado contém um dos nomes no extrato do contato do título | 30 |
  | Proximidade da data: `max(0, 20 − 4 × dias de diferença)` | 0 a 20 |

- **RN17: decisão.**
  - Se **exatamente um** candidato tem 80 pontos ou mais, a conciliação é automática.
  - Se houver candidatos, mas nenhum ou mais de um com 80 pontos, o lançamento vira **sugestão**, com até 3 candidatos ordenados por pontuação.
  - Sem candidatos e com uma regra de `registrarSemTitulo = true`, o lançamento é **registrado sem título**.
  - Nos outros casos, o lançamento fica **pendente**.
- **RN18: sem nome, sem conciliação automática.** A pontuação máxima sem o nome do contato é 70. Por isso, o sistema nunca concilia sozinho quando não identifica quem pagou ou recebeu. A regra é proposital.
- **RN19: um título, um lançamento.** Na mesma importação, um título conciliado automaticamente fica **reservado** e sai da lista de candidatos dos lançamentos seguintes. Como o pipeline preserva a ordem do arquivo, o resultado é determinístico.
- **RN20: título baixado por outra pessoa.** Se, na hora de gravar, o título já não estiver `ABERTO` (outra importação ou uma ação manual o baixou), a conciliação automática é rebaixada para sugestão. A checagem usa a versão do título (bloqueio otimista).

### Gravação

- **RN21: tudo ou nada.** A importação inteira é gravada numa única transação no final. Se o pipeline falhar no meio, nada é gravado e a importação fica `FALHOU`.
- **RN22: baixa do título.** Na conciliação (automática ou manual), o título passa a `BAIXADO`, com a data do lançamento como data de pagamento. Desfazer a conciliação devolve o título para `ABERTO` e o lançamento para `PENDENTE`.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Modificabilidade: novo formato de extrato**

| Parte | Valor |
|---|---|
| Fonte | Equipe de desenvolvimento |
| Estímulo | Aceitar arquivo de retorno CNAB 240 |
| Artefato | Pipeline de importação |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Só um filtro produtor novo é criado e registrado. Nenhum outro filtro muda |
| Medida | Zero linhas alteradas nos filtros de normalização em diante |

**Desempenho: importação grande**

| Parte | Valor |
|---|---|
| Fonte | Analista financeiro |
| Estímulo | Envia um OFX com 10.000 lançamentos e 2.000 títulos em aberto |
| Artefato | Pipeline |
| Ambiente | Operação normal, local, com H2 |
| Resposta | Importação concluída com as contagens por filtro |
| Medida | Até 10 segundos do envio até `CONCLUIDA` |

**Confiabilidade: dado ruim**

| Parte | Valor |
|---|---|
| Fonte | Arquivo do banco |
| Estímulo | 3 linhas com valor zero no meio de 500 linhas válidas |
| Artefato | Filtro validador |
| Ambiente | Operação normal |
| Resposta | As 3 linhas vão para a quarentena com motivo e as 500 seguem |
| Medida | 100% das linhas válidas processadas |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Testabilidade | Cada filtro é testado isolado: lista de entrada, lista de saída esperada, sem Spring e sem banco |
| Observabilidade | Cada importação guarda, por filtro, quantos itens entraram, saíram e foram descartados, e quanto tempo o filtro levou |
| Correção | Dinheiro em `BigDecimal` e datas sem horário (`LocalDate`) |
| Conformidade arquitetural | Um filtro que depender de outro filtro quebra o build (ArchUnit) |
| Privacidade (LGPD) | O histórico do extrato e os nomes de clientes não aparecem nos logs. Os logs usam só identificadores |

---

## 7. Arquitetura pipeline

### 7.1 O estilo

No estilo **pipeline**, também chamado de *pipes and filters* ou canos e filtros, o processamento é dividido em **filtros** independentes ligados por **canos** (*pipes*). O dado entra no primeiro filtro, sai transformado e segue pelo cano até o próximo. É a mesma ideia dos pipes do Unix (`cat extrato.csv | grep PIX | sort`), dos compiladores e das ferramentas de ETL.

Richards e Ford descrevem as duas peças assim:

- **Canos:** canal **de mão única** e **ponto a ponto** entre dois filtros. O filtro de origem não sabe quem vai consumir o que ele emite.
- **Filtros:** componentes **sem dependência entre si**, cada um com uma única tarefa. São de quatro tipos:

| Tipo | Papel | No Lastro |
|---|---|---|
| **Produtor** (*producer*) | Ponto de partida. Só emite | Leitor de extrato |
| **Transformador** (*transformer*) | Recebe, transforma e emite | Normalizador, categorizador, conciliador |
| **Testador** (*tester*) | Recebe, testa uma condição e emite ou descarta | Validador, deduplicador |
| **Consumidor** (*consumer*) | Ponto final. Só recebe | Gravador, gravador da quarentena |

### 7.2 O pipeline do Lastro

```mermaid
flowchart LR
    arq[/"Arquivo<br/>OFX ou CSV"/]
    L["1 Leitor<br/>(produtor)"]
    N["2 Normalizador<br/>(transformador)"]
    V{"3 Validador<br/>(testador)"}
    D{"4 Deduplicador<br/>(testador)"}
    C["5 Categorizador<br/>(transformador)"]
    K["6 Conciliador<br/>(transformador)"]
    G["7 Gravador<br/>(consumidor)"]
    Q["Gravador da quarentena<br/>(consumidor)"]
    db[(Banco)]

    arq --> L -->|LancamentoBruto| N -->|LancamentoNormalizado| V
    V -->|válido| D
    V -.->|inválido: Rejeicao| Q
    D -->|novo| C -->|LancamentoCategorizado| K -->|LancamentoConciliado| G
    D -.->|duplicado: descartado e contado| D
    G --> db
    Q --> db
```

Cada seta é um cano tipado: o tipo da mensagem que sai de um filtro é o tipo que entra no próximo. Assim, ligar dois filtros incompatíveis é um **erro de compilação**, não um erro em produção.

O único desvio é o do validador para a quarentena. Ele continua sendo um cano de mão única e ponto a ponto, só que com outro destino.

### 7.3 Como o pipeline roda

| Decisão | Escolha | Por quê |
|---|---|---|
| Execução | Cada filtro roda na sua própria **thread virtual** (Java 21) | Os filtros trabalham ao mesmo tempo, como numa linha de montagem: o normalizador já processa a linha 2 enquanto o validador testa a linha 1 |
| Cano | Fila **limitada** (`ArrayBlockingQueue`, capacidade 256) | Se um filtro lento enche a fila, o anterior espera. É a contrapressão (*back-pressure*), que evita estourar a memória com arquivos grandes |
| Fim do fluxo | Uma mensagem especial **FIM** percorre os canos | Cada filtro, ao receber FIM, termina o que tem pendente, repassa FIM e encerra |
| Ordem | Cada filtro tem uma única thread e os canos são FIFO | A ordem do arquivo se mantém até o fim, o que torna a regra RN19 determinística |
| Estado | Só o deduplicador (chaves vistas) e o conciliador (títulos reservados) guardam estado, e só durante uma importação | Filtros sem estado compartilhado podem ser testados e trocados isoladamente |
| Erro de uma linha | Vira `Rejeicao` e vai para a quarentena | RN09 |
| Erro fatal (filtro lança exceção inesperada) | O executor interrompe todas as threads, nada é gravado e a importação fica `FALHOU` com o nome do filtro | RN21 |
| Gravação | O gravador e o gravador da quarentena acumulam o que recebem. Quando todas as etapas terminam bem, o gravador entrega tudo à porta de gravação, que grava lançamentos, quarentena e métricas numa transação só | RN21: as métricas de todas as etapas só existem no fim |
| Métricas | Cada filtro é embrulhado por um contador de entradas, saídas, descartes e tempo | Observabilidade por etapa |

### 7.4 Onde fica a API

O Lastro também tem uma API REST para cadastros e consultas. Ela é uma casca fina em volta do pipeline:

```mermaid
flowchart TB
    U([Analista financeiro])
    subgraph app [Lastro - unidade implantável única]
        API["API REST<br/>controllers e DTOs"]
        APP["Aplicação<br/>ImportacaoService, ConciliacaoManualService"]
        PIPE["Pipeline de importação<br/>7 filtros + canos + executor"]
        DOM[["Domínio<br/>entidades"]]
        PER["Persistência<br/>repositórios"]
    end
    db[(Banco)]
    U -->|HTTP| API --> APP
    APP -->|"dispara (assíncrono)"| PIPE
    APP --> PER
    PIPE -->|"porta de gravação"| PER
    PER --> db
    API -.-> DOM
    APP -.-> DOM
    PER -.-> DOM
```

O estilo da aplicação como um todo continua sendo **monolítico**: uma unidade implantável e um banco. O pipeline é o **núcleo do processamento**, que é onde está a complexidade. Combinar estilos assim é comum. O que importa é saber qual estilo resolve qual parte.

### 7.5 Comparação com o estilo em camadas (Rango)

| | Camadas (Rango) | Pipeline (Lastro) |
|---|---|---|
| O que se divide | Responsabilidades técnicas (apresentação, negócio, persistência) | Etapas do processamento de um dado |
| Fluxo | Requisição desce e resposta sobe | Dado anda num sentido só |
| Unidade de trabalho | Uma requisição HTTP | Um arquivo com milhares de linhas |
| Interação típica | Síncrona, pergunta e resposta | Em lote, assíncrona |
| Onde adicionar comportamento | Costuma atravessar todas as camadas | Um filtro novo entre dois existentes |
| Ponto fraco no domínio | Sinkhole em consultas simples | Pouco útil para o CRUD dos cadastros, que por isso ficou fora do pipeline |

### 7.6 Pontos fortes e fracos

A avaliação segue as características que Richards e Ford atribuem ao estilo pipeline.

| Pontos fortes para o Lastro | Pontos fracos (aceitos no MVP) |
|---|---|
| **Simplicidade e custo baixo:** um deploy, um banco, sem broker de mensagens | **Escalabilidade e elasticidade:** é um monólito. Para escalar, tudo escala junto |
| **Modularidade:** cada filtro é uma classe pequena com uma tarefa | **Tolerância a falhas:** se o processo cai no meio, a importação recomeça do zero (aceitável, porque nada foi gravado) |
| **Testabilidade:** lista de entrada e lista de saída, sem infraestrutura | **Implantabilidade:** mudar um filtro exige reimplantar a aplicação inteira |
| **Extensibilidade:** novo formato é um novo produtor, nova checagem é um novo testador | **Desempenho limitado pelo filtro mais lento:** o conciliador, que compara com os títulos, dita o ritmo |

---

## 8. Os filtros, um a um

| # | Filtro | Tipo | Entra | Sai | Descarta ou desvia | Regras |
|---|---|---|---|---|---|---|
| 1 | `LeitorOfx` / `LeitorCsv` | Produtor | Arquivo | `LancamentoBruto` (texto cru de data, valor, histórico, FITID e número da linha) | — | RN01, RN03, RN04 |
| 2 | `Normalizador` | Transformador | `LancamentoBruto` | `LancamentoNormalizado` (data, valor com sinal, histórico normalizado) | Linhas impossíveis de converter viram `Rejeicao` | RN05–RN07 |
| 3 | `Validador` | Testador | `LancamentoNormalizado` | O mesmo item, se válido | Inválidos vão para a quarentena | RN08, RN09 |
| 4 | `Deduplicador` | Testador | `LancamentoNormalizado` | O mesmo item, com a chave calculada | Duplicados são descartados e contados | RN10, RN11 |
| 5 | `Categorizador` | Transformador | `LancamentoNormalizado` | `LancamentoCategorizado` (categoria e regra aplicada) | — | RN12–RN14 |
| 6 | `Conciliador` | Transformador | `LancamentoCategorizado` | `LancamentoConciliado` (resultado, título escolhido, sugestões e pontuações) | — | RN15–RN19 |
| 7 | `Gravador` | Consumidor | `LancamentoConciliado` | — (acumula e grava no fim pela porta) | — | RN20–RN22 |
| 8 | `GravadorQuarentena` | Consumidor do desvio | `Rejeicao` | — (acumula; vai no mesmo lote do gravador) | — | RN08 |

**Como os filtros recebem o que precisam sem depender do banco:**

- O **deduplicador** recebe, no início, o conjunto de chaves já gravadas daquela conta e período (com uma folga de 5 dias para os dois lados).
- O **categorizador** recebe a lista de regras já ordenada.
- O **conciliador** recebe uma fotografia dos títulos em aberto no momento em que a importação começa, com a versão de cada um.
- Só o **gravador** escreve no banco, por meio de uma interface (`PortaGravacao`) que a camada de persistência implementa. Ele grava depois que o FIM passou por todas as etapas, num lote com os lançamentos, a quarentena e as métricas.

Com isso, do filtro 1 ao 6 tudo é Java puro, testável sem Spring e sem banco.

**O contrato de um filtro:**

```java
public interface Filtro<E, S> {
    /** Processa um item; pode emitir zero, um ou vários itens na saída. */
    void processar(E entrada, Saida<S> saida);

    /** Chamado ao receber FIM, antes de repassá-lo. */
    default void aoFinal(Saida<S> saida) { }
}
```

A `Saida` tem três operações: `emitir` (segue pelo cano), `descartar` (só conta) e `desviar` (vai para o cano da quarentena e também conta como descarte). Um testador emite zero ou um item, um transformador emite um, e um produtor só tem saída. A montagem do pipeline é tipada:

```java
Pipeline.comecandoPor(leitor)          // Produtor<LancamentoBruto>
        .depois(normalizador)          // Filtro<LancamentoBruto, LancamentoNormalizado>
        .depois(validador)             // Filtro<LancamentoNormalizado, LancamentoNormalizado>
        .depois(deduplicador)
        .depois(categorizador)         // Filtro<LancamentoNormalizado, LancamentoCategorizado>
        .depois(conciliador)           // Filtro<LancamentoCategorizado, LancamentoConciliado>
        .desviandoPara(quarentena)     // Consumidor<Desviado>, o cano de desvio
        .comCapacidadeDosCanos(256)
        .terminandoEm(gravador);       // Consumidor<LancamentoConciliado>
```

A montagem real fica em `ProcessadorImportacao`, que também tira a fotografia do banco antes de começar e chama `gravador.confirmar(...)` no fim.

---

## 9. ADR-002: adotar pipeline para a importação

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-05 |
| **Contexto** | A importação recebe arquivos de milhares de linhas que passam por etapas fixas e em sequência: ler, normalizar, validar, deduplicar, categorizar, conciliar, gravar. Novos formatos de entrada (CNAB, Open Finance) e novas checagens são esperados. Uma linha ruim não pode derrubar o arquivo inteiro, e a equipe precisa saber em que etapa cada linha parou. |
| **Decisão** | Implementar a importação como um pipeline de filtros independentes, ligados por canos tipados e limitados, com cada filtro numa thread virtual. O pipeline é próprio, em Java puro, sem framework de integração. Os cadastros e consultas ficam numa API REST fina fora do pipeline. |
| **Alternativas consideradas** | **Camadas com um único serviço `importar()`:** as etapas viram métodos acoplados, difíceis de testar e de medir separadamente. **Spring Batch:** resolve leitura, processamento e escrita em blocos, com reinício, mas o processador do meio fica num único passo e esconde os filtros que a unidade quer mostrar. **Apache Camel ou Spring Integration:** poderosos, mas a curva de aprendizado e a configuração passam do que o MVP precisa. **Broker (Kafka) entre os filtros:** daria escala por filtro, mas transforma o pipeline em sistema distribuído, assunto da Unidade 4. |
| **Consequências** | (+) Filtros pequenos e testáveis isoladamente. Novo formato vira só um novo produtor. Métricas por etapa. Contrapressão natural pelas filas limitadas. (−) Um processo só, sem reinício do ponto onde parou. O conciliador dita a velocidade. Reavaliar Spring Batch se os arquivos passarem de 100.000 linhas ou se precisar retomar importações interrompidas. |

---

## 10. Estrutura de pacotes

```
src/main/java/br/pucminas/lastro
├── LastroApplication.java
├── api                                   (casca REST)
│   ├── ContaController  ContatoController  TituloController  RegraController
│   ├── ImportacaoController  LancamentoController
│   ├── ApiExceptionHandler.java          (o único lugar que decide códigos HTTP)
│   ├── dto/ ...                          (requests com Bean Validation e responses)
│   └── mapper/ ...                       (DTO ↔ comando, entidade ↔ resposta)
├── aplicacao                             (orquestra casos de uso, transações)
│   ├── ImportacaoService.java            (RN01–RN03 síncronas, salva RECEBIDA e dispara o pipeline)
│   ├── FabricaDeLeitores.java            (escolhe o produtor pelo conteúdo e traduz as recusas)
│   ├── ProcessadorImportacao.java        (fotografia do banco, montagem e execução do pipeline)
│   ├── ConciliacaoManualService.java     (RF09–RF14)
│   ├── CadastroService.java              (RF01–RF05)
│   ├── ConfiguracaoLastro.java  LastroProperties.java
│   ├── comando/ ...                      (NovaConta, NovoContato, NovoTitulo, NovaRegra)
│   └── excecao/ ...
├── pipeline
│   ├── nucleo                            (genérico, não sabe nada de banco ou extrato)
│   │   ├── Filtro.java  Produtor.java  Consumidor.java  Saida.java  Desviado.java
│   │   ├── Cano.java                     (fila limitada + marcador FIM)
│   │   ├── Pipeline.java  Estagio.java   (montagem tipada e execução em threads virtuais)
│   │   ├── MetricasFiltro.java
│   │   └── FalhaNoPipeline.java  PipelineInterrompido.java
│   ├── mensagens                         (records imutáveis que trafegam nos canos)
│   │   ├── LancamentoBruto.java  LancamentoNormalizado.java
│   │   ├── LancamentoCategorizado.java  LancamentoConciliado.java  Candidato.java
│   │   └── Rejeicao.java                 (implementa Desviado)
│   └── filtros
│       ├── LeitorExtrato.java  LeitorOfx.java  LeitorCsv.java  DetectorFormato.java
│       ├── ParserOfxSgml.java  ParserOfxXml.java (XML sem DTD)  ConversorValor.java
│       ├── Normalizador.java  Validador.java  Deduplicador.java
│       ├── Categorizador.java  Conciliador.java
│       ├── Gravador.java  GravadorQuarentena.java
│       ├── PortaGravacao.java  LoteImportacao.java
│       ├── CabecalhoExtrato  IdentificacaoConta  LayoutDoArquivo  RegraDeCategoria
│       │   TituloEmAberto  ParametrosConciliacao   (o que os filtros recebem, sem JPA)
│       └── Extrato*Exception.java        (recusas antes do primeiro lançamento)
├── dominio
│   ├── ContaBancaria.java  LayoutCsv.java  Contato.java
│   ├── Titulo.java  RegraCategorizacao.java
│   ├── Importacao.java  ResumoImportacao.java  MetricaFiltro.java  ItemQuarentena.java
│   ├── Lancamento.java  Sugestao.java
│   ├── TextoExtrato.java  Hash.java      (normalização da RN07 e SHA-256)
│   ├── OperacaoInvalidaException.java  TituloJaBaixadoException.java
│   └── enums: TipoTitulo, StatusTitulo, TipoContato, Sentido, StatusLancamento,
│              OrigemConciliacao, StatusImportacao, FormatoExtrato
└── persistencia
    ├── repositórios Spring Data JPA
    └── PortaGravacaoJpa.java             (implementa PortaGravacao)
```

**Regras de dependência** (verificadas com ArchUnit):

1. `pipeline.nucleo` não depende de nada do projeto (só de `java..`).
2. Um filtro **não depende de outro filtro**. Os filtros só se conhecem pelas mensagens. "Filtro" aqui é toda classe concreta que implementa `Filtro`, `Produtor` ou `Consumidor`.
3. `pipeline.filtros` e `pipeline.mensagens` não dependem de Spring, de `jakarta.persistence`, de `persistencia`, de `aplicacao` nem de `api`.
4. `api` não acessa `persistencia` nem `pipeline` diretamente: passa por `aplicacao`.
5. `dominio` não depende de nenhuma outra parte, e `persistencia` não conhece `aplicacao` nem `api`.

As regras estão em `ArquiteturaPipelineTest`. O T26 roda sempre em `ViolacaoDoPipelineTest`, com um filtro de teste que chama o `Deduplicador` direto.

---

## 11. Modelo de dados

```mermaid
erDiagram
    CONTA_BANCARIA ||--o{ IMPORTACAO : recebe
    CONTA_BANCARIA ||--o{ LANCAMENTO : possui
    CONTATO ||--|{ NOME_NO_EXTRATO : "aparece como"
    CONTATO ||--o{ TITULO : tem
    IMPORTACAO ||--o{ LANCAMENTO : gera
    IMPORTACAO ||--|{ METRICA_FILTRO : mede
    IMPORTACAO ||--o{ ITEM_QUARENTENA : desvia
    LANCAMENTO |o--o| TITULO : "concilia com"
    LANCAMENTO ||--o{ SUGESTAO : propoe
    TITULO ||--o{ SUGESTAO : "e sugerido em"

    CONTA_BANCARIA {
        bigint id PK
        varchar apelido
        varchar codigo_banco
        varchar agencia
        varchar numero
        varchar csv_separador
        int csv_linhas_ignoradas
        int csv_coluna_data
        int csv_coluna_historico
        int csv_coluna_valor
        varchar csv_formato_data
        varchar csv_codificacao
    }
    CONTATO {
        bigint id PK
        varchar nome
        varchar tipo
    }
    NOME_NO_EXTRATO {
        bigint contato_id PK
        varchar texto_normalizado PK
    }
    TITULO {
        bigint id PK
        bigint contato_id FK
        varchar tipo
        varchar descricao
        varchar categoria
        decimal valor
        date vencimento
        varchar status
        date data_pagamento
        bigint versao
    }
    REGRA_CATEGORIZACAO {
        bigint id PK
        varchar texto
        varchar sentido
        varchar categoria
        int prioridade
        boolean registrar_sem_titulo
    }
    IMPORTACAO {
        bigint id PK
        bigint conta_id FK
        varchar nome_arquivo
        varchar sha256 UK
        varchar formato
        varchar status
        varchar filtro_que_falhou
        date periodo_de
        date periodo_ate
        timestamp iniciada_em
        timestamp concluida_em
        int lidos
        int quarentena
        int duplicados
        int conciliados_automaticamente
        int registrados_sem_titulo
        int sugestoes
        int pendentes
    }
    METRICA_FILTRO {
        bigint id PK
        bigint importacao_id FK
        int ordem
        varchar filtro
        int entradas
        int saidas
        int descartes
        bigint duracao_ms
    }
    ITEM_QUARENTENA {
        bigint id PK
        bigint importacao_id FK
        int linha
        varchar conteudo_original
        varchar motivo
    }
    LANCAMENTO {
        bigint id PK
        bigint conta_id FK
        bigint importacao_id FK
        varchar chave UK
        varchar fitid
        date data
        decimal valor
        varchar historico
        varchar historico_normalizado
        varchar categoria
        varchar status
        varchar origem
        bigint titulo_id FK
        int pontuacao
    }
    SUGESTAO {
        bigint id PK
        bigint lancamento_id FK
        bigint titulo_id FK
        int pontuacao
        int posicao
    }
```

**Restrições de banco:**

- `LANCAMENTO`: `UNIQUE (conta_id, chave)`, garantia final da RN10 mesmo se duas importações correrem juntas. A chave é `FITID:<fitid>` no OFX e o SHA-256 em hexadecimal no CSV.
- `IMPORTACAO`: `UNIQUE (conta_id, sha256)`, para RN02.
- `LANCAMENTO.titulo_id`: `UNIQUE` quando preenchido, para RN19 (um título, um lançamento).
- `TITULO.versao`: `@Version` do JPA, usada no bloqueio otimista da RN20 e das ações manuais.
- O layout do CSV fica em colunas `csv_*` da conta (um `@Embeddable`), e o resumo da importação em colunas próprias, gravadas na conclusão.
- Valores em `DECIMAL(12,2)`. O esquema está em `db/migration/V1__schema.sql` e roda igual no H2 (modo PostgreSQL) e no PostgreSQL.

---

## 12. Ciclos de vida

### 12.1 Importação

```mermaid
stateDiagram-v2
    [*] --> RECEBIDA: arquivo aceito (RN01–RN03)
    RECEBIDA --> PROCESSANDO: pipeline iniciado
    PROCESSANDO --> CONCLUIDA: FIM chegou ao gravador e a transação foi confirmada
    PROCESSANDO --> FALHOU: erro fatal em algum filtro
    CONCLUIDA --> [*]
    FALHOU --> [*]
```

### 12.2 Lançamento

```mermaid
stateDiagram-v2
    [*] --> CONCILIADO: pipeline, origem AUTOMATICA
    [*] --> REGISTRADO_SEM_TITULO: pipeline, origem REGRA
    [*] --> SUGESTAO: pipeline
    [*] --> PENDENTE: pipeline
    SUGESTAO --> CONCILIADO: analista confirma (origem MANUAL)
    SUGESTAO --> PENDENTE: analista rejeita as sugestões
    PENDENTE --> CONCILIADO: analista vincula um título (origem MANUAL)
    PENDENTE --> REGISTRADO_SEM_TITULO: analista registra com categoria (origem MANUAL)
    CONCILIADO --> PENDENTE: desfazer (título volta a ABERTO)
    REGISTRADO_SEM_TITULO --> PENDENTE: desfazer
```

### 12.3 Título

`ABERTO → BAIXADO` na conciliação e `BAIXADO → ABERTO` ao desfazer.

---

## 13. API REST

### 13.1 Convenções

- **Base:** `/api/v1`
- **Formato:** JSON em `camelCase`. Dinheiro como número com 2 casas. Datas em ISO-8601.
- **Erros:** *Problem Details* (RFC 9457).
- **Importação assíncrona:** o envio responde **202 Accepted** com `Location` apontando para a importação e corpo `{"id": 17, "status": "RECEBIDA"}`. O cliente consulta até o status ser `CONCLUIDA` ou `FALHOU`.
- **Documentação:** OpenAPI em `/v3/api-docs` e Swagger UI em `/swagger-ui.html` (springdoc). Cada endpoint declara os códigos que devolve, e todo erro aparece como `application/problem+json` com o esquema `ProblemDetail`.

### 13.2 Endpoints

**Cadastros**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/contas` | Cadastra conta bancária, com `layoutCsv` opcional | 201 | RF01 |
| GET | `/contas/{id}` | Consulta a conta | 200 | RF01 |
| POST | `/contatos` | Cadastra contato com nomes no extrato | 201 | RF02 |
| POST | `/titulos` | Cadastra título | 201 | RF03 |
| GET | `/titulos?status=ABERTO&venceDe=&venceAte=` | Lista títulos | 200 | RF04 |
| POST | `/regras` | Cadastra regra; sem `prioridade`, vai para o fim da lista | 201 | RF05 |
| GET | `/regras` | Lista regras na ordem de prioridade | 200 | RF05 |
| PUT | `/regras/ordem` | `{"ids": [3, 1, 2]}` redefine as prioridades; exige todos os ids, uma vez cada | 204 | RF05 |

**Importação**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/contas/{id}/importacoes` | `multipart/form-data`, campo `arquivo` | 202 | RF06 |
| GET | `/importacoes/{id}` | Status, resumo e métricas por filtro | 200 | RF07 |
| GET | `/importacoes/{id}/quarentena` | Linhas desviadas e motivos | 200 | RF08 |

**Lançamentos e conciliação**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| GET | `/contas/{id}/lancamentos?status=SUGESTAO&de=&ate=` | Lista lançamentos | 200 | RF09 |
| GET | `/lancamentos/{id}` | Detalhe, com sugestões e pontuações | 200 | — |
| POST | `/lancamentos/{id}/conciliar` | `{"tituloId": 3}` confirma sugestão ou vincula manualmente | 200 | RF10, RF11 |
| POST | `/lancamentos/{id}/registrar-sem-titulo` | `{"categoria": "Despesas bancárias"}` | 200 | RF12 |
| POST | `/lancamentos/{id}/rejeitar-sugestoes` | Volta para `PENDENTE` | 200 | — |
| POST | `/lancamentos/{id}/desfazer` | Desfaz conciliação ou registro | 200 | RF13 |
| GET | `/contas/{id}/resumo?mes=2026-11` | Créditos e débitos resolvidos e contagem por status | 200 | RF14 |

---

## 14. Exemplo completo: uma importação de ponta a ponta

### 14.1 O cenário

A **Torra Mineira Cafés Especiais**, uma torrefação em Belo Horizonte, vende café para cafeterias, padarias e hotéis e compra café verde de fazendas. A conta corrente é do **Banco Horizonte** (fictício, código 999), agência 0001, conta 12345-6.

**Contatos e nomes no extrato**

| Contato | Tipo | Nomes no extrato |
|---|---|---|
| Café do Ponto | Cliente | `CAFE DO PONTO` |
| Padaria Bom Grão | Cliente | `PADARIA BOM GRAO`, `BOM GRAO` |
| Empório Sabor | Cliente | `EMPORIO SABOR` |
| Hotel Mirante | Cliente | `HOTEL MIRANTE` |
| Fazenda Serra Azul | Fornecedor | `SERRA AZUL` |
| Companhia de Energia | Fornecedor | `ENERGIA ELETRICA` |

**Títulos em aberto**

| Título | Tipo | Contato | Descrição | Categoria | Valor | Vencimento |
|---|---|---|---|---|---|---|
| R1 | Receber | Café do Ponto | NF 1021 – 10 kg blend da casa | Receita de vendas | 1.250,00 | 10/11/2026 |
| R2 | Receber | Padaria Bom Grão | NF 1022 – 8 kg espresso | Receita de vendas | 890,00 | 11/11/2026 |
| R3 | Receber | Empório Sabor | NF 1023 – 8 kg espresso | Receita de vendas | 890,00 | 12/11/2026 |
| R4 | Receber | Hotel Mirante | NF 1024 – contrato mensal | Receita de vendas | 2.300,00 | 13/11/2026 |
| P1 | Pagar | Fazenda Serra Azul | 2 sacas de café verde | Matéria-prima | 3.480,00 | 10/11/2026 |
| P2 | Pagar | Companhia de Energia | Conta de luz de outubro | Energia elétrica | 612,35 | 12/11/2026 |

**Regras de categorização**

| Prioridade | Texto | Sentido | Categoria | Registrar sem título |
|---|---|---|---|---|
| 1 | `TARIFA` | Débito | Despesas bancárias | sim |
| 2 | `ENERGIA` | Débito | Energia elétrica | não |
| 3 | `SERRA AZUL` | Débito | Matéria-prima | não |
| 4 | `PIX RECEBIDO` | Crédito | Receita de vendas | não |
| 5 | `TED RECEBIDA` | Crédito | Receita de vendas | não |

### 14.2 O extrato (OFX 1.x, trecho)

```text
OFXHEADER:100
DATA:OFXSGML
VERSION:102
CHARSET:1252

<OFX>
<BANKMSGSRSV1><STMTTRNRS><STMTRS>
<CURDEF>BRL
<BANKACCTFROM><BANKID>999<BRANCHID>0001<ACCTID>12345-6<ACCTTYPE>CHECKING</BANKACCTFROM>
<BANKTRANLIST>
<DTSTART>20261109000000[-3:BRT]
<DTEND>20261113235959[-3:BRT]
<STMTTRN><TRNTYPE>CREDIT<DTPOSTED>20261109100512[-3:BRT]<TRNAMT>1250.00<FITID>202611090001<MEMO>PIX RECEBIDO CAFE DO PONTO</STMTTRN>
<STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20261109000000[-3:BRT]<TRNAMT>-45.90<FITID>202611090002<MEMO>TARIFA PACOTE SERVIÇOS</STMTTRN>
<STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20261110093000[-3:BRT]<TRNAMT>-3480.00<FITID>202611100001<MEMO>PAGTO BOLETO FAZENDA SERRA AZUL</STMTTRN>
<STMTTRN><TRNTYPE>CREDIT<DTPOSTED>20261111081544[-3:BRT]<TRNAMT>890.00<FITID>202611110001<MEMO>PIX RECEBIDO PADARIA BOM GRÃO</STMTTRN>
<STMTTRN><TRNTYPE>CREDIT<DTPOSTED>20261111152210[-3:BRT]<TRNAMT>890.00<FITID>202611110002<MEMO>PIX RECEBIDO</STMTTRN>
<STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20261112000000[-3:BRT]<TRNAMT>-612.35<FITID>202611120001<MEMO>DEBITO AUTOMATICO ENERGIA ELETRICA</STMTTRN>
<STMTTRN><TRNTYPE>CREDIT<DTPOSTED>20261113140000[-3:BRT]<TRNAMT>2100.00<FITID>202611130001<MEMO>TED RECEBIDA HOTEL MIRANTE</STMTTRN>
<STMTTRN><TRNTYPE>OTHER<DTPOSTED>20261113000000[-3:BRT]<TRNAMT>0.00<FITID>202611130002<MEMO>LANCAMENTO INFORMATIVO</STMTTRN>
</BANKTRANLIST>
<LEDGERBAL><BALAMT>18342.10<DTASOF>20261113235959[-3:BRT]</LEDGERBAL>
</STMTRS></STMTTRNRS></BANKMSGSRSV1>
</OFX>
```

Repare no `Ç` de "SERVIÇOS" e no `Ã` de "GRÃO": é por isso que o normalizador tira os acentos (RN07) e que o leitor respeita o `CHARSET:1252` (RN04).

### 14.3 O que cada filtro faz

| Linha | Normalizado (data · valor · histórico) | Validador | Dedup. | Categoria (regra) | Conciliador | Resultado |
|---|---|---|---|---|---|---|
| L1 | 09/11 · +1.250,00 · `PIX RECEBIDO CAFE DO PONTO` | ok | novo | Receita de vendas (4) | R1: 50 + 30 + 16 = **96** | **CONCILIADO** com R1 |
| L2 | 09/11 · −45,90 · `TARIFA PACOTE SERVICOS` | ok | novo | Despesas bancárias (1) | sem candidatos | **REGISTRADO_SEM_TITULO** pela regra 1 |
| L3 | 10/11 · −3.480,00 · `PAGTO BOLETO FAZENDA SERRA AZUL` | ok | novo | Matéria-prima (3) | P1: 50 + 30 + 20 = **100** | **CONCILIADO** com P1 |
| L4 | 11/11 · +890,00 · `PIX RECEBIDO PADARIA BOM GRAO` | ok | novo | Receita de vendas (4) | R2: 50 + 30 + 20 = **100**; R3: 50 + 0 + 16 = 66 | **CONCILIADO** com R2 (único ≥ 80); R2 fica reservado |
| L5 | 11/11 · +890,00 · `PIX RECEBIDO` | ok | novo | Receita de vendas (4) | R3: 50 + 0 + 16 = **66** (R2 já reservado) | **SUGESTAO**: R3 |
| L6 | 12/11 · −612,35 · `DEBITO AUTOMATICO ENERGIA ELETRICA` | ok | novo | Energia elétrica (2) | P2: 50 + 30 + 20 = **100** | **CONCILIADO** com P2 |
| L7 | 13/11 · +2.100,00 · `TED RECEBIDA HOTEL MIRANTE` | ok | novo | Receita de vendas (5) | R4 vale 2.300,00, não é candidato | **PENDENTE** |
| L8 | 13/11 · 0,00 · `LANCAMENTO INFORMATIVO` | **valor zero** | — | — | — | **QUARENTENA** |

Três pontos do exemplo mostram as regras em ação:

- **L4 e L5:** dois PIX de 890,00 no mesmo dia, de dois clientes que devem 890,00. O L4 traz o nome e concilia sozinho. O L5 não traz nome, então fica com no máximo 66 pontos e vira sugestão (RN18). Como o R2 foi reservado pelo L4, a única sugestão do L5 é o R3 (RN19).
- **L7:** o hotel pagou 2.100,00 de um título de 2.300,00. Pagamento parcial está fora do MVP, então o lançamento fica pendente para o analista decidir.
- **L2:** a tarifa não tem título, mas a regra 1 manda registrar sem título. Ninguém precisa olhar.

### 14.4 Resposta da consulta à importação

```http
GET /api/v1/importacoes/17
```

```json
{
  "id": 17,
  "conta": { "id": 1, "apelido": "Banco Horizonte - CC 12345-6" },
  "arquivo": "extrato-2026-11-09-a-13.ofx",
  "formato": "OFX_1",
  "status": "CONCLUIDA",
  "filtroQueFalhou": null,
  "periodo": { "de": "2026-11-09", "ate": "2026-11-13" },
  "resumo": {
    "lidos": 8,
    "quarentena": 1,
    "duplicados": 0,
    "conciliadosAutomaticamente": 4,
    "registradosSemTitulo": 1,
    "sugestoes": 1,
    "pendentes": 1
  },
  "metricas": [
    { "ordem": 1, "filtro": "LeitorOfx",          "entradas": 0, "saidas": 8, "descartes": 0, "duracaoMs": 1 },
    { "ordem": 2, "filtro": "Normalizador",       "entradas": 8, "saidas": 8, "descartes": 0, "duracaoMs": 2 },
    { "ordem": 3, "filtro": "Validador",          "entradas": 8, "saidas": 7, "descartes": 1, "duracaoMs": 0 },
    { "ordem": 4, "filtro": "Deduplicador",       "entradas": 7, "saidas": 7, "descartes": 0, "duracaoMs": 0 },
    { "ordem": 5, "filtro": "Categorizador",      "entradas": 7, "saidas": 7, "descartes": 0, "duracaoMs": 0 },
    { "ordem": 6, "filtro": "Conciliador",        "entradas": 7, "saidas": 7, "descartes": 0, "duracaoMs": 1 },
    { "ordem": 7, "filtro": "Gravador",           "entradas": 7, "saidas": 0, "descartes": 0, "duracaoMs": 0 },
    { "ordem": 8, "filtro": "GravadorQuarentena", "entradas": 1, "saidas": 0, "descartes": 0, "duracaoMs": 0 }
  ],
  "iniciadaEm": "2026-11-14T12:00:00Z",
  "concluidaEm": "2026-11-14T12:00:01Z"
}
```

As métricas permitem conferir o caminho: 8 lidos = 7 válidos + 1 na quarentena. Os 7 válidos se dividem em 4 conciliados, 1 registrado, 1 sugestão e 1 pendente. Os duplicados do resumo são os descartes que não foram para a quarentena. A `duracaoMs` varia de uma execução para outra; os valores acima são ilustrativos.

### 14.5 Confirmando a sugestão do L5

```http
POST /api/v1/lancamentos/105/conciliar
Content-Type: application/json

{ "tituloId": 3 }
```

```json
{
  "id": 105,
  "data": "2026-11-11",
  "valor": 890.00,
  "historico": "PIX RECEBIDO",
  "categoria": "Receita de vendas",
  "status": "CONCILIADO",
  "origem": "MANUAL",
  "pontuacao": 66,
  "titulo": {
    "id": 3, "descricao": "NF 1023 – 8 kg espresso", "contato": "Empório Sabor", "valor": 890.00,
    "vencimento": "2026-11-12", "status": "BAIXADO", "dataPagamento": "2026-11-11"
  },
  "sugestoes": []
}
```

A pontuação da sugestão confirmada fica guardada no lançamento. Ao conciliar, as sugestões são apagadas.

### 14.6 Importando um extrato que se sobrepõe

Na semana seguinte, o analista importa o extrato de 12/11 a 18/11. Os lançamentos L6, L7 e L8 aparecem de novo, com os mesmos FITIDs.

- O validador manda o L8 de novo para a quarentena, porque o valor continua zero.
- O deduplicador descarta L6 e L7, que já estão gravados (RN11). A métrica dele mostra 2 descartes.
- Só os lançamentos novos, de 14/11 em diante, seguem para o categorizador.

Se o analista enviar **o mesmo arquivo** da primeira vez, a importação nem começa (RN02):

```json
{
  "type": "/erros/arquivo-ja-importado",
  "title": "Arquivo já importado",
  "status": 409,
  "detail": "Este arquivo já foi importado nesta conta (importação 17).",
  "instance": "/api/v1/contas/1/importacoes"
}
```

### 14.7 Conferência dos totais

| | Valor |
|---|---|
| Créditos (L1, L4, L5, L7) | 5.130,00 |
| Débitos (L2, L3, L6) | −4.138,25 |
| Saldo do período | **991,75** |

---

## 15. Tratamento de erros

| Situação | Onde é tratada | HTTP | `title` |
|---|---|---|---|
| Campo obrigatório ausente ou inválido | API | 400 | Requisição inválida |
| Arquivo acima de 5 MB ou com mais de 20.000 lançamentos | Multipart e aplicação (tamanho), leitor (quantidade), antes do pipeline | 413 | Arquivo grande demais |
| Arquivo idêntico já importado | Aplicação, antes do pipeline | 409 | Arquivo já importado |
| OFX de outra conta (`BANKID`/`ACCTID` diferentes) | Leitor, antes de emitir | 422 | Extrato de outra conta |
| OFX sem `<OFX>`, XML com DOCTYPE (XXE) ou CSV mal formado | Leitor, antes de emitir | 422 | Extrato inválido |
| Formato não reconhecido (não é OFX e a conta não tem layout de CSV) | Aplicação | 415 | Formato de extrato não suportado |
| Recurso inexistente | Aplicação | 404 | Recurso não encontrado |
| Conciliar com título que não está `ABERTO` | Domínio | 409 | Título já baixado |
| Vincular título de outro sentido ou de valor diferente | Aplicação | 422 | Título incompatível com o lançamento |
| Reordenar regras sem listar todos os ids | Aplicação | 400 | Requisição inválida |
| Duas ações ao mesmo tempo no mesmo título (versão ou restrição única) | Persistência | 409 | Conflito de atualização |
| Ação que o status do lançamento não permite (seção 12.2), como desfazer o que não está conciliado | Domínio | 409 | Operação inválida para o status atual |
| Linha inválida no arquivo | Validador | — | Vai para a quarentena, a importação segue |
| Erro inesperado num filtro | Executor do pipeline | — | Importação `FALHOU`, com `filtroQueFalhou`. A consulta à importação responde 200 com esse status |
| Erro interno na API | API | 500 | Erro interno, sem detalhes técnicos |

**Por que a importação que falhou responde 200?** Porque a consulta deu certo: o recurso "importação 17" existe e o estado dele é `FALHOU`. O código HTTP fala da requisição, não do processamento em segundo plano.

---

## 16. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01. Receber arquivo de usuário é uma das portas de entrada mais perigosas de um sistema.

| Risco | Como aparece no Lastro | Tratamento |
|---|---|---|
| **XXE (XML External Entities)**, dentro de *Security Misconfiguration* | O OFX 2.x é XML. Um arquivo malicioso pode declarar uma entidade externa e fazer o servidor ler `/etc/passwd` ou acessar a rede interna | O parser XML é configurado com DTD desabilitada e entidades externas proibidas (`disallow-doctype-decl = true`) |
| **Negação de serviço por arquivo** | Arquivo gigante ou "bomba" de entidades XML | Limite de 5 MB no upload, limite de 20.000 lançamentos no leitor e DTD desabilitada |
| **Injection** | Histórico do extrato chegando ao banco | Consultas parametrizadas do Spring Data, sem concatenar texto |
| **Injeção de fórmula em CSV** | Quando o usuário exportar a quarentena para planilha, um histórico como `=HYPERLINK(...)` vira fórmula no Excel | Na exportação, células que começam com `=`, `+`, `-`, `@` ou tab recebem um apóstrofo na frente |
| **Path traversal** | Nome do arquivo enviado com `../../` | O nome original só é guardado como texto. O arquivo é processado em memória e não é salvo em disco |
| **Tipo de arquivo enganoso** | Arquivo com extensão `.ofx` que não é OFX | O formato é detectado pelo conteúdo (RN01) |
| **Broken Access Control** | Sem login no MVP, qualquer um com acesso à API importa e concilia | **Limitação conhecida.** Na evolução: autenticação, perfis e isolamento por empresa |
| **Dados sensíveis (LGPD)** | Extrato revela clientes, fornecedores e valores | Logs só com identificadores (importação, linha, filtro), nunca com histórico ou nomes |

---

## 17. Estratégia de testes

### 17.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário de filtro | Cada filtro de 2 a 6 | Lista de entrada e saída esperada, com uma `Saida` em memória. Sem Spring |
| Unitário de produtor | `LeitorOfx`, `LeitorCsv` | Arquivos de exemplo em `src/test/resources/extratos` |
| Núcleo do pipeline | `Pipeline`, `Cano` | Ordem preservada, FIM propagado, contrapressão, cancelamento em erro fatal |
| Integração | Pipeline completo + H2 | O extrato da seção 14 deve produzir exatamente o resultado da tabela 14.3 |
| API | Controllers | `@SpringBootTest` com MockMvc: 202, 400, 404, 409, 413, 415 e 422 (`ImportacaoSecao14IntegracaoTest`, `CadastrosApiTest`, `ConciliacaoManualIntegracaoTest`) |
| API por HTTP | Tomcat real | Importação acompanhada pelo `Location`, limite de 5 MB do multipart, Problem Details na resposta e dois lançamentos disputando o mesmo título ao mesmo tempo (`ApiHttpRealIntegracaoTest`) |
| Arquitetura | ArchUnit | Regras da seção 10 |
| Carga | Pipeline completo + H2 | 10.000 lançamentos contra 2.000 títulos (`CargaIntegracaoTest`) |

### 17.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | `DTPOSTED = 20261109100512[-3:BRT]` | data 09/11/2026 |
| T02 | Valor `1.250,00` num CSV com layout brasileiro | 1250.00 |
| T03 | Débito `-45.90` | −45,90 |
| T04 | Histórico `Tarifa  Pacote   Serviços` | `TARIFA PACOTE SERVICOS` |
| T05 | OFX com `CHARSET:1252` contendo `GRÃO` | lido como `GRÃO` e normalizado para `GRAO` |
| T06 | Valor zero | quarentena, motivo "valor zero" |
| T07 | Linha `SALDO DO DIA` no CSV | quarentena |
| T08 | Data fora de `DTSTART`–`DTEND` | quarentena |
| T09 | Mesmo FITID já gravado | descartado como duplicado |
| T10 | CSV com duas tarifas idênticas no mesmo dia | as duas entram (ordinais 1 e 2) |
| T11 | Duas regras casam | vale a de menor prioridade |
| T12 | Nenhuma regra casa | "A classificar" |
| T13 | Valor igual, 6 dias do vencimento | não é candidato |
| T14 | Valor igual, nome presente, 1 dia de diferença | 96, conciliado |
| T15 | Dois candidatos com 100 pontos | sugestão, não concilia |
| T16 | Sem nome no histórico, valor e data exatos | 70, sugestão (RN18) |
| T17 | Dois lançamentos para o mesmo título na mesma importação | o primeiro concilia e o segundo não recebe o título |
| T18 | Título baixado por outra ação durante a importação | conciliação rebaixada para sugestão (RN20) |
| T19 | Mesmo arquivo enviado duas vezes | 409 |
| T20 | OFX de outra conta | 422 |
| T21 | OFX 2.x com `<!DOCTYPE ... SYSTEM "file:///etc/passwd">` | rejeitado, nenhum conteúdo do servidor lido |
| T22 | Filtro lança exceção inesperada na linha 500 | `FALHOU`, nenhum lançamento gravado |
| T23 | Arquivo de 10.000 linhas com fila de capacidade 256 | memória estável e conclusão em até 10 s |
| T24 | Extrato da seção 14 | 4 conciliados, 1 registrado, 1 sugestão, 1 pendente, 1 quarentena |
| T25 | Desfazer conciliação do L1 | L1 `PENDENTE`, R1 `ABERTO` |
| T26 | Classe em `filtros` importa outra classe de `filtros` (que não seja mensagem) | ArchUnit falha |

---

## 18. Stack e configuração

| Item | Escolha |
|---|---|
| Linguagem | Java 21 (threads virtuais e records) |
| Framework | Spring Boot 3.5.x (Web, Data JPA, Validation, Actuator), só na casca |
| Pipeline | Implementação própria, em Java puro |
| Leitura de OFX | Parser próprio: SGML (1.x) por tags e XML (2.x) com parser seguro |
| Leitura de CSV | Apache Commons CSV |
| Banco | H2 (desenvolvimento) e PostgreSQL 16 (produção), com Flyway |
| Documentação | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, AssertJ, Spring Test, ArchUnit, JaCoCo (mínimo de 80% das linhas do pipeline) |

**`application.yml` (trecho)**

```yaml
spring:
  servlet.multipart:
    max-file-size: 5MB
    max-request-size: 5MB
  jpa.open-in-view: false

lastro:
  importacao:
    max-lancamentos: 20000
    capacidade-cano: 256
    tamanho-maximo: 5MB
  conciliacao:
    janela-dias: 5
    pontuacao-minima-automatica: 80
    pontos-candidato: 50
    pontos-nome: 30
    pontos-data-maximo: 20
    perda-por-dia: 4
  categoria-padrao: "A classificar"
```

Os números da conciliação ficam em configuração para que o comportamento possa ser ajustado sem mudar o código do filtro.

---

## 19. Plano de implementação

| Etapa | Entrega | Pronto quando | Status |
|---|---|---|---|
| 1 | Núcleo do pipeline: `Filtro`, `Cano`, `Pipeline`, FIM, métricas | Testes de ordem, contrapressão e cancelamento verdes | Concluída (`PipelineTest`, `CanoTest`) |
| 2 | Mensagens e `LeitorOfx` (1.x e 2.x seguro) | T01, T05, T20 e T21 verdes | Concluída (`LeitorOfxTest`, `DetectorFormatoTest`; T01 está no `NormalizadorTest`) |
| 3 | `Normalizador` e `Validador` | T02–T04 e T06–T08 verdes | Concluída |
| 4 | `Deduplicador` | T09 e T10 verdes | Concluída |
| 5 | `Categorizador` | T11 e T12 verdes | Concluída |
| 6 | `Conciliador` | T13–T17 verdes | Concluída |
| 7 | Domínio, persistência, `Gravador` e `GravadorQuarentena` | T18 e T22 verdes | Concluída (`PortaGravacaoJpaTest`, `ProcessadorImportacaoTest`) |
| 8 | `ImportacaoService` e API de importação | T19 e T24 verdes | Concluída (`ImportacaoSecao14IntegracaoTest`, que também cobre 14.6) |
| 9 | Conciliação manual e resumo | T25 verde | Concluída (`ConciliacaoManualIntegracaoTest`), com a API de cadastros (`CadastrosApiTest`) |
| 10 | `LeitorCsv` com layout por conta | Mesmos testes do OFX passando com um CSV equivalente | Concluída (`LeitorCsvTest`; o CSV equivalente dá o mesmo resumo da 14.4) |
| 11 | ArchUnit e teste de carga | T23 e T26 verdes | Concluída (`ArquiteturaPipelineTest`, `ViolacaoDoPipelineTest`, `CargaIntegracaoTest`), com cobertura no build, dados de exemplo e CI |

---|---|---|
| 1 | Núcleo do pipeline: `Filtro`, `Cano`, `Pipeline`, FIM, métricas | Testes de ordem, contrapressão e cancelamento verdes |
| 2 | Mensagens e `LeitorOfx` (1.x e 2.x seguro) | T01, T05, T20 e T21 verdes |
| 3 | `Normalizador` e `Validador` | T02–T04 e T06–T08 verdes |
| 4 | `Deduplicador` | T09 e T10 verdes |
| 5 | `Categorizador` | T11 e T12 verdes |
| 6 | `Conciliador` | T13–T17 verdes |
| 7 | Domínio, persistência, `Gravador` e `GravadorQuarentena` | T18 e T22 verdes |
| 8 | `ImportacaoService` e API de importação | T19 e T24 verdes |
| 9 | Conciliação manual e resumo | T25 verde |
| 10 | `LeitorCsv` com layout por conta | Mesmos testes do OFX passando com um CSV equivalente |
| 11 | ArchUnit e teste de carga | T23 e T26 verdes |

---

## 20. Evolução nas próximas unidades

| Unidade / estilo | Como o Lastro evolui |
|---|---|
| **Extensão do próprio pipeline** | Novo produtor `LeitorCnab240` para arquivos de retorno de cobrança. Nenhum outro filtro muda: é a prova do cenário de modificabilidade |
| **U1: microkernel** | O conciliador vira núcleo com **plugins de estratégia de casamento**: valor exato (atual), pagamento parcial, um lançamento para vários títulos |
| **U1: baseado em eventos** | O gravador publica `LancamentoConciliado` e `ImportacaoConcluida`. Outros sistemas (cobrança, contabilidade) reagem sem o Lastro conhecê-los |
| **U1: baseado em espaços** | Fechamento de mês com milhares de empresas importando ao mesmo tempo: títulos em aberto em grade de dados em memória |
| **U2: DDD** | Contextos de Extrato, Contas a Receber e Pagar, e Conciliação. `Dinheiro` e `ChaveLancamento` como *value objects* |
| **U2: Arquitetura limpa** | A `PortaGravacao` já é uma porta. O núcleo do pipeline e os filtros viram casos de uso e entidades sem framework |
| **U3: APIs** | Importação por **Open Finance** (o produtor busca o extrato na API do banco em vez de ler arquivo) e **WebSocket** para mostrar o progresso da importação em tempo real |
| **U4: microsserviços** | Cada filtro pesado vira um serviço, com Kafka nos canos. O pipeline continua o mesmo desenho, mas cada etapa escala sozinha |

---

## 21. Glossário

| Termo | Significado |
|---|---|
| Conciliação bancária | Conferir cada lançamento do extrato contra os registros internos da empresa (títulos) |
| Título | Uma conta a receber ou a pagar, com valor e vencimento |
| Baixa | Marcar um título como pago ou recebido |
| OFX | *Open Financial Exchange*, formato de arquivo de extrato bancário. A versão 1.x usa SGML e a 2.x usa XML |
| FITID | Identificador único de cada transação dentro de uma conta no OFX |
| CNAB | Padrão da Febraban para arquivos de remessa e retorno entre empresas e bancos |
| Filtro | Componente do pipeline com uma única tarefa |
| Cano (*pipe*) | Canal de mão única entre dois filtros |
| Contrapressão (*back-pressure*) | Quando o filtro seguinte está lento, o anterior espera, em vez de acumular dados sem limite |
| Quarentena | Lugar para onde vão as linhas inválidas, com o motivo, sem interromper a importação |
| Thread virtual | Thread leve do Java 21, barata o bastante para dar uma a cada filtro |
| XXE | Ataque que explora entidades externas em XML para ler arquivos ou acessar a rede do servidor |

---

## 22. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo pipeline: canos, tipos de filtro e características do estilo).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1 (cenários de atributos de qualidade).
- GORTON, I. *Foundations of Scalable Systems*, capítulo 1.

**Normas e guias**

- OFX (*Open Financial Exchange*), especificação: https://www.financialdataexchange.org/ofx
- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- OWASP Top Ten: https://owasp.org/www-project-top-ten/
- OWASP, *XML External Entity Prevention Cheat Sheet*: https://cheatsheetseries.owasp.org/cheatsheets/XML_External_Entity_Prevention_Cheat_Sheet.html
- OWASP, *CSV Injection*: https://owasp.org/www-community/attacks/CSV_Injection

---

## 23. Como rodar

Pré-requisito: Java 21. O Maven vem pelo wrapper (`./mvnw`, ou `mvnw.cmd` no Windows), que baixa a versão 3.9.9 na primeira execução.

```bash
# testes (filtros, núcleo, integração, carga e arquitetura) e cobertura mínima do pipeline
./mvnw verify

# subir em http://localhost:8080 (perfil dev, H2 em memória e o cenário da seção 14)
./mvnw spring-boot:run

# subir contra o PostgreSQL
DATABASE_URL=jdbc:postgresql://localhost:5432/lastro DATABASE_USER=lastro DATABASE_PASSWORD=... \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

- Documentação interativa: http://localhost:8080/swagger-ui.html
- Saúde: http://localhost:8080/actuator/health
- Console do H2 (só no `dev`): http://localhost:8080/h2-console, com a URL `jdbc:h2:mem:lastro` e usuário `sa`
- Relatório de cobertura, depois do `verify`: `target/site/jacoco/index.html`
- O CI (`.github/workflows/lastro-pipeline.yml`) roda o `verify` a cada mudança nesta pasta

**Roteiro de teste rápido** (o perfil `dev` já tem a conta 1, os contatos, os títulos e as regras da seção 14.1)

```bash
# 1. importar o extrato da seção 14.2 (responde 202 com Location)
curl -i -F "arquivo=@exemplos/extrato-2026-11-09-a-13.ofx" localhost:8080/api/v1/contas/1/importacoes

# 2. acompanhar a importação e ver a quarentena (seção 14.4)
curl localhost:8080/api/v1/importacoes/1
curl localhost:8080/api/v1/importacoes/1/quarentena

# 3. ver a sugestão do L5 e confirmá-la (seção 14.5)
curl "localhost:8080/api/v1/contas/1/lancamentos?status=SUGESTAO"
curl -X POST localhost:8080/api/v1/lancamentos/5/conciliar -H "Content-Type: application/json" -d '{"tituloId": 3}'

# 4. enviar o mesmo arquivo de novo (409) e conferir o resumo do mês
curl -i -F "arquivo=@exemplos/extrato-2026-11-09-a-13.ofx" localhost:8080/api/v1/contas/1/importacoes
curl "localhost:8080/api/v1/contas/1/resumo?mes=2026-11"
```

> A pasta `exemplos/` também tem o mesmo extrato em CSV, no layout da conta 1. Como o CSV não tem FITID, importar os dois na mesma conta grava os lançamentos duas vezes (RN10): use um ou outro.

---

## 24. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher um caminho.

| Tema | Decisão | Motivo |
|---|---|---|
| Quando o gravador grava | O `Gravador` e o `GravadorQuarentena` acumulam o que recebem. Depois que o pipeline termina sem erro, `gravador.confirmar(...)` entrega um `LoteImportacao` à porta, que grava lançamentos, quarentena, métricas e o resumo numa transação | A RN21 pede tudo ou nada, e as métricas de todas as etapas só existem no fim |
| Cano de desvio | O núcleo tem um único cano lateral, para mensagens que implementam `Desviado`. Ele fecha quando a última etapa principal termina, porque mais de um filtro desvia (normalizador e validador) | Mantém o núcleo genérico e o desvio tipado |
| Descarte e duplicados | `Saida.desviar` conta como descarte. O resumo calcula os duplicados como a soma dos descartes menos os itens da quarentena | Não depende do nome do filtro |
| Leitor em duas fases | O leitor lê e confere o arquivo ao ser criado (formato, conta, limite de lançamentos) e só emite depois, no pipeline | Assim o 413, o 415 e o 422 saem na resposta do POST, antes do 202 |
| Recusas do leitor | `FabricaDeLeitores` traduz as exceções do pipeline em exceções da aplicação | A regra 4 da seção 10 proíbe a `api` de conhecer o `pipeline` |
| Linha | No OFX, `linha` é a posição do `STMTTRN` no arquivo. No CSV, é o número do registro, contando o cabeçalho | O OFX 2.x lido como árvore não guarda o número da linha |
| Data inválida | O normalizador lê a data com resolução estrita (31/02 vira `Rejeicao` "data inválida"). Data vazia segue como nula e o validador a recusa como "sem data" | Cada motivo da quarentena fica com a etapa que o entende |
| Separador decimal | O último `.` ou `,` é decimal quando tem 1 ou 2 dígitos depois. `1.250` é 1250,00 | Atende a RN06 com os dois padrões |
| Chave sem FITID | SHA-256 de `conta, data, valor, histórico normalizado, ordinal`; com FITID, `FITID:<fitid>` | A conta entra no hash do CSV; no OFX ela está na restrição única |
| Fotografia das chaves | O deduplicador recebe as chaves do período do extrato com folga da janela (5 dias). Sem período declarado (CSV), recebe todas as chaves da conta | O CSV não traz `DTSTART`/`DTEND` |
| Nome no histórico | "Contém" é por trecho de texto, não por palavra. Apelidos curtos podem casar por acaso (`X` está dentro de `PIX`) | Segue a RN16 ao pé da letra; vale cadastrar apelidos com mais de uma palavra |
| Desempate | Candidatos com a mesma pontuação ficam em ordem de dias até o vencimento e depois de id | Resultado determinístico também para as sugestões |
| RN20 | A porta compara a versão do título com a da fotografia. Se mudou ou o título já não está aberto, o lançamento vira sugestão com os mesmos candidatos e a categoria da regra | Segue a RN20; o bloqueio otimista e a restrição única cobrem a corrida que sobra |
| Vínculo manual | Exige sentido compatível e valor exato (422 caso contrário). O título precisa estar `ABERTO` (409) | Pagamento parcial está fora do MVP |
| Desfazer | Devolve o lançamento para `PENDENTE` sem sugestões e mantém a última categoria | A categoria da regra não fica guardada; o analista pode registrar de novo com outra |
| Códigos dos títulos | A resposta não tem o campo `codigo` (R1, R3...) | É só um rótulo do exemplo; o modelo de dados não o tem |
| Nomes no extrato | Tabela sem id próprio, com chave `(contato_id, texto_normalizado)` | É uma coleção de valores do contato |
| Nome do arquivo | Guardado sem caminho (`../../x.ofx` vira `x.ofx`) e nunca usado para abrir arquivo | Seção 16, path traversal |
| Upload acima de 5 MB | `server.tomcat.max-swallow-size: 10MB`: o Tomcat lê e descarta o resto do arquivo recusado | Com o padrão de 2 MB, o Tomcat derrubava a conexão e clientes como o `HttpClient` do Java recebiam erro de conexão em vez do 413 |
| Execução assíncrona | Uma thread virtual por importação (`executorDeImportacoes`), disparada depois que a importação `RECEBIDA` foi gravada | O processamento precisa achar a importação no banco |
| Testes | Perfil `test` com um H2 por contexto; cada classe limpa as tabelas antes de cada teste | Os contextos do Spring são reaproveitados entre classes |
| Dados de exemplo | `V2` fica em `db/exemplo` e só o perfil `dev` a inclui | Evita levar dados fictícios para produção |

