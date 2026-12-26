# Bloco: gestão financeira de condomínios (Arquitetura Limpa)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 2 – Arquitetura Limpa**
> Quarto e último backend da Unidade 2. O domínio segue os sistemas de gestão de condomínios que já existem no mercado, como Superlógica e TownSq: o rateio mensal das despesas, a emissão de boletos, a cobrança de atrasos e a reserva de áreas comuns. O nome "Bloco", o prédio, as pessoas e os valores deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21, Spring Boot (só no círculo de fora), picocli, PostgreSQL, WireMock, Mailpit, ArchUnit e Docker Compose.

**Status:** implementado. As etapas do [plano](#20-plano-de-implementação) estão concluídas, com 106 testes verdes e os casos T01 a T22 cobertos. Cada círculo é um módulo Maven, e o Maven Enforcer impede que entidades e casos de uso tenham qualquer dependência externa; o T20 compila de verdade um caso de uso com `@Transactional` contra esse classpath e confirma que não compila. O exemplo da seção 15 roda de ponta a ponta num teste de integração, pela API, pela linha de comando e pelo *webhook* do provedor, contra PostgreSQL de verdade (Testcontainers) e WireMock; o roteiro da seção 19.6 foi repetido no Compose com `scripts/roteiro.sh`. Para rodar, veja [Como rodar](#24-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#25-decisões-de-implementação).

> **Aviso:** as regras de cobrança seguem o Código Civil (art. 1.336, § 1º: multa de até 2% e juros de 1% ao mês, se a convenção não fixar outros) para fins didáticos. A convenção de cada condomínio pode ter regras próprias, e uma implementação real precisa de revisão jurídica.

---

## English

**Bloco** handles the finances of residential buildings (condominiums). It splits the monthly expenses among the units, issues payment slips, applies late fees and interest, and manages bookings of shared areas. The same use cases are available through a REST API, a command line and a scheduler.

**Tech stack:** Java 21, Spring Boot (outer layer only), picocli, PostgreSQL, WireMock, Mailpit, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **One Maven module per Clean Architecture circle:** entities and use cases are plain Java with no external dependencies, and the build enforces it.
- **Exact cost sharing:** each unit pays according to its share of the property, and leftover cents go to the reserve fund.
- **Signed payment webhooks** (HMAC-SHA256) from a simulated payment provider.
- **No double bookings:** a partial unique index in PostgreSQL rejects simultaneous reservations.
- **106 automated tests,** including one that proves a use case with a Spring annotation does not compile.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify          # all tests
cp .env.exemplo .env   # then change the password, secret and tokens
docker compose up --build
./scripts/roteiro.sh   # end-to-end walkthrough
```

The application runs on `http://localhost:8080` and the test mailbox on `http://localhost:8025`.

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
6. [A Arquitetura Limpa](#6-a-arquitetura-limpa)
7. [Visão arquitetural da solução](#7-visão-arquitetural-da-solução)
8. [Os círculos, um a um](#8-os-círculos-um-a-um)
9. [Um caso de uso, três entradas](#9-um-caso-de-uso-três-entradas)
10. [Atributos de qualidade](#10-atributos-de-qualidade)
11. [ADR-U2-04: Arquitetura Limpa com um módulo Maven por círculo](#11-adr-u2-04-arquitetura-limpa-com-um-módulo-maven-por-círculo)
12. [Estrutura de módulos e pacotes](#12-estrutura-de-módulos-e-pacotes)
13. [Ciclos de vida](#13-ciclos-de-vida)
14. [Entradas: API REST e linha de comando](#14-entradas-api-rest-e-linha-de-comando)
15. [Exemplo completo: dezembro no Edifício Ipê Amarelo](#15-exemplo-completo-dezembro-no-edifício-ipê-amarelo)
16. [Tratamento de erros](#16-tratamento-de-erros)
17. [Segurança e LGPD](#17-segurança-e-lgpd)
18. [Estratégia de testes](#18-estratégia-de-testes)
19. [Como rodar com Docker](#19-como-rodar-com-docker)
20. [Plano de implementação](#20-plano-de-implementação)
21. [Fechamento da Unidade 2](#21-fechamento-da-unidade-2)
22. [Glossário](#22-glossário)
23. [Referências](#23-referências)
24. [Como rodar](#24-como-rodar)
25. [Decisões de implementação](#25-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Todo mês, a administração de um condomínio repete o mesmo trabalho, cheio de detalhes:

- soma as despesas do mês: água, energia das áreas comuns, portaria, limpeza, elevador, seguro, administração;
- acrescenta o **fundo de reserva**;
- divide o total entre as unidades pela **fração ideal** de cada uma: uma cobertura com o dobro da área paga o dobro;
- emite os boletos, cobra **multa e juros** de quem atrasa e mantém a lista de inadimplentes;
- controla as **reservas** do salão de festas e da churrasqueira, com taxa, antecedência e regras de cancelamento.

Feito em planilha, o trabalho é lento e sujeito a erro: rateio com centavos sobrando ou faltando, multa acima do limite legal, duas famílias com o salão reservado no mesmo sábado.

### 1.2 Proposta

O **Bloco** automatiza esse ciclo: o síndico lança as despesas, fecha o mês, e o sistema faz o rateio, emite os boletos, acompanha os pagamentos, calcula os encargos e gerencia as reservas. O síndico pode fazer tudo pela API do aplicativo **ou** pela linha de comando, e o fechamento também roda sozinho por agendamento.

### 1.3 O que vem do mercado

| Funcionalidade comum em gestão de condomínios | No Bloco (MVP) |
|---|---|
| Lançamento de despesas por categoria | Sim |
| Rateio por fração ideal | Sim |
| Fundo de reserva | Sim |
| Emissão de boletos | Sim, com provedor simulado |
| Multa e juros por atraso dentro do limite legal | Sim |
| Lista de inadimplentes | Sim |
| Reserva de áreas comuns com taxa | Sim |
| Prestação de contas mensal | Sim, em relatório |
| Portaria, encomendas, assembleia online, comunicação | Não |
| Conciliação bancária automática | Não (o Lastro, da Unidade 1, trata disso) |

---

## 2. Atores

| Ator | Usa | Responsabilidades |
|---|---|---|
| **Síndico** | API (app) e linha de comando | Lança despesas, fecha o mês, emite cobranças, consulta inadimplência |
| **Administradora** | API | Mesmo papel do síndico, para vários condomínios |
| **Condômino** | API (app) | Vê os boletos da sua unidade, reserva áreas comuns |
| **Agendador** | Interno | Fecha o mês e emite as cobranças no dia configurado |
| **Provedor de boleto** (simulado) | Webhook | Registra boletos e avisa pagamentos |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Unidades com fração ideal, despesas, fechamento e rateio, fundo de reserva
- Emissão de cobranças (boletos), registro de pagamento, multa e juros
- Reservas de salão de festas e churrasqueira
- Prestação de contas do mês
- **Três entradas** para os mesmos casos de uso: API REST, linha de comando e agendador
- Código organizado nos círculos da Arquitetura Limpa, com a regra de dependência verificada pelo compilador e por teste

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Despesas extraordinárias com rateio diferente (obras aprovadas em assembleia) | Outra regra de rateio. Entra como nova estratégia, sem mudar o núcleo |
| Banco real para boletos | Integração externa. O provedor é simulado |
| Acordos de parcelamento de dívida | Outro caso de uso |
| Telas | O repositório é só de backend. O app consome a API |

---

## 4. Requisitos funcionais

| ID | Requisito | Caso de uso |
|---|---|---|
| RF01 | Cadastrar condomínio, unidades e frações ideais | `CadastrarUnidades` |
| RF02 | Lançar despesas da competência | `LancarDespesa` |
| RF03 | Fechar a competência e ratear | `FecharMesERatear` |
| RF04 | Emitir as cobranças do rateio | `EmitirCobrancas` |
| RF05 | Registrar pagamento com encargos | `RegistrarPagamento` |
| RF06 | Listar inadimplentes | `ConsultarInadimplencia` |
| RF07 | Reservar área comum | `ReservarAreaComum` |
| RF08 | Cancelar reserva | `CancelarReserva` |
| RF09 | Gerar a prestação de contas da competência | `GerarPrestacaoDeContas` |

---

## 5. Regras de negócio

### Rateio

- **RN01: fração ideal.** Cada unidade tem uma fração ideal. A soma das frações do condomínio é exatamente 1. O Bloco guarda a fração como uma **razão** (por exemplo, 1/28) para evitar dízimas.
- **RN02: total a ratear.** `total = despesas ordinárias da competência + fundo de reserva`, com o fundo de reserva sendo **10% das despesas ordinárias** (percentual da convenção).
- **RN03: cota da unidade.** `cota = total × fração ideal`, **arredondada para cima** ao centavo.
- **RN04: sobra do arredondamento.** A soma das cotas pode passar do total por alguns centavos. A sobra é **creditada ao fundo de reserva**. Ninguém paga a mais que outra unidade idêntica, e o condomínio nunca recebe a menos.
- **RN05: competência fechada.** Depois de fechada, uma competência não aceita despesas novas. Despesa esquecida vai para a competência seguinte.

### Cobrança

- **RN06: vencimento.** As cotas vencem no **dia 5** do mês seguinte à competência. Se cair em dia sem expediente bancário, vence no dia útil seguinte.
- **RN07: encargos de atraso.** Pagamento depois do vencimento: **multa de 2%** e **juros de 1% ao mês, proporcionais aos dias** (art. 1.336, § 1º, do Código Civil, quando a convenção não dispuser de outra forma). Cada parcela arredondada para 2 casas.
- **RN08: inadimplência.** Uma unidade é **inadimplente** quando tem qualquer cota vencida e não paga.
- **RN09: sem restrição de uso.** Inadimplência **não** impede o uso nem a reserva de áreas comuns. A cobrança acontece pelos meios próprios, e o STJ já decidiu que o condomínio não pode impedir o condômino inadimplente de usar as áreas comuns.

### Reservas

- **RN10: antecedência.** Reserva com no mínimo **3 dias** e no máximo **60 dias** de antecedência.
- **RN11: uma área, um dia, uma reserva.** Cada área comum tem **uma** reserva por dia.
- **RN12: limite por unidade.** No máximo **uma reserva por área por mês** para cada unidade.
- **RN13: taxa.** Salão de festas R$ 150,00, churrasqueira R$ 80,00, cobradas no **próximo boleto** da unidade.
- **RN14: cancelamento.** Sem custo até **48 horas** antes do dia reservado. Depois disso, a taxa é mantida.

---

## 6. A Arquitetura Limpa

### 6.1 A ideia central

A **Arquitetura Limpa** (*Clean Architecture*), descrita por Robert C. Martin em 2012 e no livro de 2017, junta ideias de várias arquiteturas parecidas (Hexagonal, de Alistair Cockburn; *Onion*, de Jeffrey Palermo; DCI, BCE) numa figura de **círculos concêntricos**:

| Círculo (de dentro para fora) | Contém | No Bloco |
|---|---|---|
| **Entidades** | Regras de negócio da empresa, as mais estáveis. Valem para qualquer aplicação | `Unidade`, `FracaoIdeal`, `Rateio`, `Despesa`, `Cobranca`, `Reserva`, `Dinheiro` |
| **Casos de uso** | Regras da aplicação: o que o sistema faz, passo a passo | `FecharMesERatear`, `EmitirCobrancas`, `RegistrarPagamento`, `ReservarAreaComum` |
| **Adaptadores de interface** | Convertem dados entre o formato dos casos de uso e o formato do mundo de fora | Controllers REST, comandos de linha de comando, *job*, apresentadores, repositórios, cliente do provedor de boleto |
| **Frameworks e drivers** | Detalhes: framework web, banco, servidor de e-mail, bibliotecas | Spring Boot, PostgreSQL, SMTP, WireMock |

### 6.2 A regra de dependência

> **As dependências do código-fonte só podem apontar para dentro.**

Nada num círculo de dentro pode saber o nome de algo de um círculo de fora: nem classe, nem função, nem anotação, nem formato de dados. Em especial, as entidades e os casos de uso **não** importam Spring, JPA, JDBC, HTTP ou JSON.

Mas o caso de uso precisa gravar no banco, que está **fora**. Como chamar algo de fora sem depender dele? Com a **inversão de dependência**: o caso de uso declara uma **interface** (uma porta) do jeito que ele precisa, e o adaptador de fora **implementa** essa interface. A chamada vai de dentro para fora; a dependência do código vai de fora para dentro.

```mermaid
flowchart LR
    subgraph dentro [Casos de uso]
        uc[FecharMesERatear]
        porta[["«interface»<br/>RepositorioRateios"]]
        uc -->|chama| porta
    end
    subgraph fora [Adaptadores]
        impl[RepositorioRateiosPostgres]
    end
    impl -.->|implementa| porta
```

### 6.3 Por que tanto cuidado

| Benefício | No Bloco |
|---|---|
| **Independente de framework** | Trocar o Spring por outro framework mexe só no círculo de fora |
| **Testável** | As regras são testadas sem banco, sem servidor, sem nada externo |
| **Independente de interface** | O mesmo `FecharMesERatear` serve à API, à linha de comando e ao agendador |
| **Independente de banco** | Os testes usam repositórios em memória. Produção usa PostgreSQL |
| **Independente de agentes externos** | O provedor de boleto pode ser trocado por outro banco sem tocar no rateio |

### 6.4 Comparação com os padrões anteriores da Unidade 2

| | MVC (Navalha) | MVVM (Plantão) | DDD (Chave) | **Arquitetura Limpa (Bloco)** |
|---|---|---|---|---|
| Organiza | A interação com a tela | O estado da tela | O domínio e as suas fronteiras | **O sistema inteiro em torno das regras** |
| Regras de negócio | No Model | No Model | Nos agregados | **Nas entidades e nos casos de uso, sem framework** |
| Framework | Espalhado (anotações no modelo) | Espalhado | Encosta no domínio (JPA, eventos do Spring) | **Só no círculo de fora** |
| A interface com o usuário é | O centro da organização | O centro da organização | Uma camada | **Um detalhe plugável** |

Os padrões se combinam: dentro dos círculos de entidades e casos de uso, o Bloco usa ideias de DDD (objetos de valor, agregados). Um app de telas poderia usar MVC ou MVVM **como adaptador de entrada**.

---

## 7. Visão arquitetural da solução

### 7.1 Os círculos do Bloco

```mermaid
flowchart TB
    subgraph c4 ["Frameworks e drivers"]
        direction TB
        spring["Spring Boot<br/>(web, agendamento, transações)"]
        pg[(PostgreSQL)]
        smtp[(SMTP / Mailpit)]
        prov[(Provedor de boleto)]
        pico[picocli]
        subgraph c3 ["Adaptadores de interface"]
            direction TB
            rest["Controllers REST<br/>+ apresentadores JSON"]
            cli["Comandos de linha de comando<br/>+ apresentadores de texto"]
            job["Job agendado"]
            repo["Repositórios JDBC"]
            bol["Cliente do provedor de boleto"]
            mail["Notificador por e-mail"]
            subgraph c2 ["Casos de uso"]
                direction TB
                ucs["FecharMesERatear, EmitirCobrancas,<br/>RegistrarPagamento, ReservarAreaComum, ..."]
                portas[["Portas de saída<br/>Repositorios, GeradorBoletos,<br/>Notificador, Relogio, UnidadeDeTrabalho"]]
                subgraph c1 ["Entidades"]
                    ent["Unidade, FracaoIdeal, Rateio, Despesa,<br/>Cobranca, Reserva, Dinheiro, Competencia"]
                end
            end
        end
    end

    rest & cli & job -->|chamam| ucs
    ucs --> ent
    ucs --> portas
    repo & bol & mail -.->|implementam| portas
    rest -.-> spring
    cli -.-> pico
    job -.-> spring
    repo -.-> pg
    mail -.-> smtp
    bol -.-> prov
```

**Leitura:** todas as setas de dependência atravessam as bordas **de fora para dentro**. As setas tracejadas que saem dos adaptadores para fora indicam que **o adaptador** usa o framework ou o driver, o que é permitido, porque o adaptador está do lado de fora.

### 7.2 Módulos Maven: o compilador como fiscal

Cada círculo é um **módulo Maven**. Um módulo só declara dependência dos módulos de dentro, então uma importação proibida **não compila**.

```mermaid
flowchart BT
    ent["bloco-entidades<br/>sem dependências"]
    uc["bloco-casos-de-uso<br/>depende de: entidades"]
    ad["bloco-adaptadores<br/>depende de: casos-de-uso, entidades,<br/>Spring Web, JDBC, picocli, cliente HTTP"]
    app["bloco-aplicacao<br/>depende de: tudo<br/>(Spring Boot: monta e liga as peças)"]
    uc --> ent
    ad --> uc
    app --> ad
```

| Módulo | Dependências externas permitidas |
|---|---|
| `bloco-entidades` | **nenhuma** (só o JDK) |
| `bloco-casos-de-uso` | **nenhuma** (só o JDK e `bloco-entidades`) |
| `bloco-adaptadores` | Spring Web, Spring JDBC, picocli, Jackson, cliente HTTP do JDK |
| `bloco-aplicacao` | Spring Boot e tudo o mais |

O `pom.xml` de `bloco-casos-de-uso` **não tem o Spring**. Se alguém escrever `@Service` ou `@Transactional` num caso de uso, o build quebra. É a prova mais forte de que o centro está limpo.

### 7.3 Diagrama de entidades: o centro (entidades e casos de uso)

```mermaid
classDiagram
    direction LR

    namespace Entidades {
        class Dinheiro {
            <<record>>
            +BigDecimal valor
            +mais(Dinheiro) Dinheiro
            +vezes(Razao) Dinheiro
            +arredondadoParaCima() Dinheiro
        }
        class FracaoIdeal {
            <<record>>
            +long numerador
            +long denominador
            +aplicarA(Dinheiro) Dinheiro
        }
        class Competencia {
            <<record>>
            +YearMonth mes
            +vencimento(int dia, CalendarioBancario) LocalDate
        }
        class Unidade {
            +UnidadeId id
            +String identificacao
            +FracaoIdeal fracao
        }
        class Despesa {
            +DespesaId id
            +Competencia competencia
            +Categoria categoria
            +String descricao
            +Dinheiro valor
        }
        class Rateio {
            +Competencia competencia
            +Dinheiro despesasOrdinarias
            +Dinheiro fundoReserva
            +Dinheiro sobraParaFundo
            +List~Cota~ cotas
            +static calcular(Competencia, List~Despesa~, List~Unidade~, PoliticaFundo) Rateio
            +total() Dinheiro
        }
        class Cota {
            <<record>>
            +UnidadeId unidade
            +Dinheiro valor
        }
        class Cobranca {
            +CobrancaId id
            +UnidadeId unidade
            +Competencia competencia
            +Dinheiro principal
            +List~ItemAdicional~ adicionais
            +LocalDate vencimento
            +StatusCobranca status
            +encargosEm(LocalDate, PoliticaEncargos) Encargos
            +registrarPagamento(LocalDate, Dinheiro, PoliticaEncargos)
            +vencidaEm(LocalDate) boolean
        }
        class Reserva {
            +ReservaId id
            +AreaComum area
            +LocalDate dia
            +UnidadeId unidade
            +StatusReserva status
            +cancelar(Instant agora) ResultadoCancelamento
        }
        class AreaComum {
            <<enum>>
            SALAO_FESTAS
            CHURRASQUEIRA
            +Dinheiro taxa
        }
    }

    namespace CasosDeUso {
        class FecharMesERatear {
            <<caso de uso>>
            +executar(PedidoFechamento, SaidaFechamento)
        }
        class ReservarAreaComum {
            <<caso de uso>>
            +executar(PedidoReserva, SaidaReserva)
        }
        class RegistrarPagamento {
            <<caso de uso>>
            +executar(PedidoPagamento, SaidaPagamento)
        }
        class SaidaFechamento {
            <<porta de saída: apresentador>>
            +apresentar(RespostaFechamento)
            +competenciaJaFechada(Competencia)
        }
        class RepositorioDespesas {
            <<porta de saída>>
        }
        class RepositorioUnidades {
            <<porta de saída>>
        }
        class RepositorioRateios {
            <<porta de saída>>
        }
        class RepositorioReservas {
            <<porta de saída>>
            +reservarSeLivre(Reserva) boolean
        }
        class GeradorBoletos {
            <<porta de saída>>
            +registrar(Cobranca) BoletoRegistrado
        }
        class Relogio {
            <<porta de saída>>
            +agora() Instant
            +hoje() LocalDate
        }
        class UnidadeDeTrabalho {
            <<porta de saída>>
            +executar(Runnable)
        }
    }

    Rateio *-- Cota
    Rateio ..> Despesa
    Rateio ..> Unidade
    Unidade *-- FracaoIdeal
    Cobranca *-- Dinheiro
    Reserva --> AreaComum
    FecharMesERatear ..> Rateio
    FecharMesERatear ..> RepositorioDespesas
    FecharMesERatear ..> RepositorioUnidades
    FecharMesERatear ..> RepositorioRateios
    FecharMesERatear ..> UnidadeDeTrabalho
    FecharMesERatear ..> SaidaFechamento
    ReservarAreaComum ..> RepositorioReservas
    ReservarAreaComum ..> Relogio
    RegistrarPagamento ..> Cobranca
```

**Como ler:**

- As **entidades** não conhecem nada dos casos de uso. `Rateio.calcular(...)` é uma regra da empresa: vale para qualquer sistema de condomínio.
- Os **casos de uso** dependem das entidades e de **portas** que eles mesmos declaram. `UnidadeDeTrabalho` é a forma de pedir "faça isto numa transação" sem conhecer o Spring nem o JDBC.
- `SaidaFechamento` é a **porta de saída de apresentação** (*output boundary*): o caso de uso entrega o resultado a ela, e cada adaptador de entrada (REST, linha de comando) tem a sua implementação, que decide o formato. É assim que o mesmo caso de uso devolve JSON para a API e uma tabela de texto para o terminal.

### 7.4 Diagrama de entidades: os adaptadores

```mermaid
classDiagram
    direction LR

    class FecharMesERatear {
        <<caso de uso>>
    }
    class SaidaFechamento {
        <<porta>>
    }
    class RepositorioRateios {
        <<porta>>
    }
    class GeradorBoletos {
        <<porta>>
    }
    class UnidadeDeTrabalho {
        <<porta>>
    }

    class RateioController {
        <<adaptador de entrada: REST>>
        +fechar(String condominio, String competencia) ResponseEntity
    }
    class ApresentadorFechamentoJson {
        <<adaptador: apresentador>>
        +modelo() FechamentoJson
    }
    class FecharMesComando {
        <<adaptador de entrada: picocli>>
        +call() Integer
    }
    class ApresentadorFechamentoTexto {
        <<adaptador: apresentador>>
        +imprimir(PrintWriter)
    }
    class FechamentoAgendado {
        <<adaptador de entrada: job>>
        +rodarNoDia1()
    }
    class ApresentadorFechamentoLog {
        <<adaptador: apresentador>>
    }
    class RepositorioRateiosJdbc {
        <<adaptador de saída>>
    }
    class GeradorBoletosHttp {
        <<adaptador de saída>>
    }
    class UnidadeDeTrabalhoSpring {
        <<framework: TransactionTemplate>>
    }

    RateioController ..> FecharMesERatear
    RateioController ..> ApresentadorFechamentoJson
    FecharMesComando ..> FecharMesERatear
    FecharMesComando ..> ApresentadorFechamentoTexto
    FechamentoAgendado ..> FecharMesERatear
    FechamentoAgendado ..> ApresentadorFechamentoLog
    ApresentadorFechamentoJson ..|> SaidaFechamento
    ApresentadorFechamentoTexto ..|> SaidaFechamento
    ApresentadorFechamentoLog ..|> SaidaFechamento
    RepositorioRateiosJdbc ..|> RepositorioRateios
    GeradorBoletosHttp ..|> GeradorBoletos
    UnidadeDeTrabalhoSpring ..|> UnidadeDeTrabalho
```

Três adaptadores de entrada, três apresentadores, **um** caso de uso. Todas as setas de implementação apontam para portas que estão **dentro**.

### 7.5 Diagrama de entidades persistidas

As tabelas pertencem ao círculo de fora. O caso de uso não sabe que elas existem: os repositórios JDBC traduzem entre linhas e entidades.

```mermaid
erDiagram
    CONDOMINIO ||--|{ UNIDADE : tem
    CONDOMINIO ||--o{ DESPESA : registra
    CONDOMINIO ||--o{ RATEIO : fecha
    RATEIO ||--|{ COTA : divide
    UNIDADE ||--o{ COTA : recebe
    UNIDADE ||--o{ COBRANCA : deve
    COBRANCA ||--o{ ITEM_ADICIONAL : inclui
    UNIDADE ||--o{ RESERVA : faz
    RESERVA ||--o| ITEM_ADICIONAL : "gera taxa"
    UNIDADE ||--o{ CONDOMINO : abriga

    CONDOMINIO {
        uuid id PK
        varchar nome
        varchar cidade
        decimal fundo_reserva_pct
        smallint dia_vencimento
        decimal multa_pct
        decimal juros_mes_pct
    }
    UNIDADE {
        uuid id PK
        uuid condominio_id FK
        varchar identificacao
        bigint fracao_num
        bigint fracao_den
    }
    CONDOMINO {
        uuid id PK
        uuid unidade_id FK
        varchar nome
        varchar email
        varchar papel
    }
    DESPESA {
        uuid id PK
        uuid condominio_id FK
        char competencia
        varchar categoria
        varchar descricao
        decimal valor
    }
    RATEIO {
        uuid condominio_id PK,FK
        char competencia PK
        decimal despesas_ordinarias
        decimal fundo_reserva
        decimal sobra_fundo
        timestamptz fechado_em
    }
    COTA {
        uuid condominio_id PK,FK
        char competencia PK,FK
        uuid unidade_id PK,FK
        decimal valor
    }
    COBRANCA {
        uuid id PK
        uuid unidade_id FK
        char competencia
        decimal principal
        date vencimento
        varchar nosso_numero UK
        varchar linha_digitavel
        date pago_em
        decimal valor_pago
        decimal multa
        decimal juros
        varchar status
    }
    ITEM_ADICIONAL {
        uuid id PK
        uuid cobranca_id FK
        uuid reserva_id FK
        varchar descricao
        decimal valor
    }
    RESERVA {
        uuid id PK
        uuid unidade_id FK
        varchar area
        date dia
        varchar status
        timestamptz criada_em
        timestamptz cancelada_em
    }
```

**Restrições:**

- `RATEIO`: chave `(condominio_id, competencia)`. Uma competência é fechada uma vez (RN05).
- `COBRANCA`: `UNIQUE (unidade_id, competencia)`.
- `RESERVA`: índice único parcial em `(condominio, area, dia)` para reservas `CONFIRMADA`, garantindo RN11 mesmo com duas requisições simultâneas. A porta `RepositorioReservas.reservarSeLivre` é implementada com `INSERT ... ON CONFLICT DO NOTHING`, e devolve `false` se a área já estava reservada.
- `UNIDADE`: a soma das frações de um condomínio é conferida pelo caso de uso `CadastrarUnidades`, que recusa o cadastro se não fechar em 1.

---

## 8. Os círculos, um a um

### 8.1 Entidades: o rateio

```java
public final class Rateio {

    public static Rateio calcular(Competencia competencia, List<Despesa> despesas,
                                  List<Unidade> unidades, PoliticaFundo politica) {
        exigirFracoesSomandoUm(unidades);                                   // RN01
        Dinheiro ordinarias = Dinheiro.somar(despesas.stream().map(Despesa::valor));
        Dinheiro fundo = politica.calcular(ordinarias);                     // RN02
        Dinheiro total = ordinarias.mais(fundo);

        List<Cota> cotas = unidades.stream()
            .map(u -> new Cota(u.id(), u.fracao().aplicarA(total).arredondadoParaCima()))   // RN03
            .toList();

        Dinheiro sobra = Dinheiro.somar(cotas.stream().map(Cota::valor)).menos(total);      // RN04
        return new Rateio(competencia, ordinarias, fundo, sobra, cotas);
    }
}
```

Esta classe não tem nenhuma anotação e nenhuma dependência além do JDK. Poderia ser usada por um sistema de outra empresa, com outro framework.

### 8.2 Casos de uso: o fechamento

```java
public final class FecharMesERatear {

    private final RepositorioUnidades unidades;
    private final RepositorioDespesas despesas;
    private final RepositorioRateios rateios;
    private final PoliticaFundo politicaFundo;
    private final UnidadeDeTrabalho transacao;

    public void executar(PedidoFechamento pedido, SaidaFechamento saida) {
        if (rateios.existe(pedido.condominio(), pedido.competencia())) {
            saida.competenciaJaFechada(pedido.competencia());                // RN05
            return;
        }
        transacao.executar(() -> {
            Rateio rateio = Rateio.calcular(pedido.competencia(),
                    despesas.daCompetencia(pedido.condominio(), pedido.competencia()),
                    unidades.doCondominio(pedido.condominio()),
                    politicaFundo);
            rateios.salvar(pedido.condominio(), rateio);
            saida.apresentar(RespostaFechamento.de(rateio));
        });
    }
}
```

Repare no que **não** aparece: `@Service`, `@Transactional`, `ResponseEntity`, `System.out`, JSON. O caso de uso não sabe se foi chamado pela API, pelo terminal ou pelo agendador, nem como o resultado vai ser mostrado.

### 8.3 Modelos de entrada e de saída

Cada caso de uso tem os seus próprios **modelos de requisição e de resposta**, objetos simples que atravessam a borda:

```java
public record PedidoFechamento(CondominioId condominio, Competencia competencia) { }

public record RespostaFechamento(
    Competencia competencia,
    Dinheiro despesasOrdinarias,
    Dinheiro fundoReserva,
    Dinheiro totalRateado,
    Dinheiro sobraParaFundo,
    List<LinhaCota> cotas) { }
```

As **entidades nunca saem** do círculo de casos de uso. Se o `Rateio` mudar internamente, a `RespostaFechamento` e os adaptadores continuam iguais.

### 8.4 Adaptadores de interface

| Adaptador | Tipo | Faz |
|---|---|---|
| `RateioController` | Entrada (REST) | Converte o JSON em `PedidoFechamento`, chama o caso de uso com um `ApresentadorFechamentoJson` e devolve o modelo de tela do apresentador |
| `FecharMesComando` | Entrada (linha de comando) | Lê os argumentos (`--condominio`, `--competencia`) e chama o caso de uso com um `ApresentadorFechamentoTexto` |
| `FechamentoAgendado` | Entrada (*job*) | No dia 1, às 6h, chama o caso de uso para cada condomínio, com um `ApresentadorFechamentoLog` |
| `RepositorioRateiosJdbc` | Saída (banco) | Implementa `RepositorioRateios` com `JdbcClient` |
| `GeradorBoletosHttp` | Saída (provedor) | Implementa `GeradorBoletos`, traduzindo `Cobranca` para o formato do provedor |
| `NotificadorEmail` | Saída (e-mail) | Implementa `Notificador` |

### 8.5 Frameworks e drivers: onde as peças se ligam

Só o módulo `bloco-aplicacao` conhece o Spring Boot. Ele cria os casos de uso como *beans*, passando os adaptadores certos no construtor:

```java
@Configuration
class CasosDeUsoConfig {

    @Bean
    FecharMesERatear fecharMesERatear(RepositorioUnidades u, RepositorioDespesas d,
                                      RepositorioRateios r, UnidadeDeTrabalho t,
                                      @Value("${bloco.fundo-reserva-pct}") BigDecimal pct) {
        return new FecharMesERatear(u, d, r, new PoliticaFundo(pct), t);
    }

    @Bean
    UnidadeDeTrabalho unidadeDeTrabalho(PlatformTransactionManager tm) {
        TransactionTemplate tt = new TransactionTemplate(tm);
        return acao -> tt.executeWithoutResult(s -> acao.run());
    }
}
```

O Spring entra **só aqui**, como montador. Este é o "componente principal" (*main component*) que Robert Martin descreve: o lugar mais sujo do sistema, que conhece todos os detalhes para que o resto não precise conhecer.

---

## 9. Um caso de uso, três entradas

### 9.1 Pela API

```mermaid
sequenceDiagram
    autonumber
    actor S as Síndico (app)
    participant C as RateioController (adaptador)
    participant A as ApresentadorFechamentoJson (adaptador)
    participant UC as FecharMesERatear (caso de uso)
    participant E as Rateio (entidade)
    participant R as Repositórios JDBC (adaptadores)
    participant DB as PostgreSQL

    S->>C: POST /api/v1/condominios/ipe/competencias/2026-12/fechamento
    C->>C: monta PedidoFechamento
    C->>UC: executar(pedido, apresentadorJson)
    UC->>R: despesas e unidades (portas)
    R->>DB: SELECT
    UC->>E: Rateio.calcular(...)
    E-->>UC: rateio
    UC->>R: salvar(rateio)
    R->>DB: INSERT
    UC->>A: apresentar(RespostaFechamento)
    A->>A: monta FechamentoJson (valores formatados, totais)
    C-->>S: 201 + FechamentoJson
```

### 9.2 Pela linha de comando

```mermaid
sequenceDiagram
    autonumber
    actor S as Síndico (terminal)
    participant P as FecharMesComando (picocli)
    participant T as ApresentadorFechamentoTexto
    participant UC as FecharMesERatear (o mesmo)

    S->>P: bloco fechar-mes --condominio ipe --competencia 2026-12
    P->>UC: executar(pedido, apresentadorTexto)
    UC->>T: apresentar(RespostaFechamento)
    T-->>S: tabela no terminal
```

### 9.3 Pelo agendador

```mermaid
sequenceDiagram
    autonumber
    participant J as FechamentoAgendado (job, dia 1 às 6h)
    participant L as ApresentadorFechamentoLog
    participant UC as FecharMesERatear (o mesmo)
    J->>UC: executar(pedido do condomínio X, apresentadorLog)
    UC->>L: apresentar(...) ou competenciaJaFechada(...)
    L-->>J: linha de log estruturada
```

**O caso de uso é exatamente o mesmo objeto nas três entradas.** O que muda é quem chama e quem apresenta. Se amanhã surgir um *bot* de WhatsApp para o síndico, ele vira um quarto adaptador de entrada, e nenhuma regra muda.

---

## 10. Atributos de qualidade

### 10.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Testabilidade: regras sem infraestrutura**

| Parte | Valor |
|---|---|
| Fonte | Desenvolvedor |
| Estímulo | Rodar todos os testes dos casos de uso |
| Artefato | `bloco-casos-de-uso` |
| Ambiente | Máquina sem banco, sem Docker, sem rede |
| Resposta | Todos rodam com repositórios em memória e relógio falso |
| Medida | Suíte completa em menos de 5 segundos |

**Modificabilidade: trocar o provedor de boleto**

| Parte | Valor |
|---|---|
| Fonte | Administradora |
| Estímulo | Trocar de banco emissor dos boletos |
| Artefato | Sistema |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Novo adaptador que implementa `GeradorBoletos`, e troca de *bean* na configuração |
| Medida | Zero linhas alteradas em `bloco-entidades` e `bloco-casos-de-uso` |

**Modificabilidade: nova forma de entrada**

| Parte | Valor |
|---|---|
| Fonte | Produto |
| Estímulo | O síndico quer fechar o mês pelo terminal do computador da portaria |
| Artefato | Sistema |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Novo adaptador de entrada (picocli) e um apresentador de texto |
| Medida | Nenhuma regra alterada. É o que a seção 9.2 mostra |

**Conformidade: o centro continua limpo**

| Parte | Valor |
|---|---|
| Fonte | Qualquer desenvolvedor |
| Estímulo | Escreve `@Transactional` num caso de uso |
| Artefato | Build |
| Ambiente | Integração contínua |
| Resposta | O build falha na compilação |
| Medida | 100% das violações barradas antes do *merge* |

### 10.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Correção | Dinheiro em `Dinheiro`, frações como razões inteiras, nunca `double` |
| Auditoria | Rateio guarda despesas, fundo, sobra e cotas. Nada é recalculado depois de fechado |
| Privacidade (LGPD) | Condôminos veem só a própria unidade. A lista de inadimplentes é só para síndico e administradora |

---

## 11. ADR-U2-04: Arquitetura Limpa com um módulo Maven por círculo

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-15 |
| **Contexto** | As regras de rateio e cobrança são estáveis e valem por anos, enquanto as formas de acesso (app, terminal, agendador, futuros canais) e os fornecedores (banco emissor, e-mail) mudam com frequência. As regras precisam ser testadas exaustivamente, sem infraestrutura. Só ferramentas gratuitas. |
| **Decisão** | Arquitetura Limpa com quatro círculos, cada um num módulo Maven: `bloco-entidades` e `bloco-casos-de-uso` sem nenhuma dependência externa, `bloco-adaptadores` com os adaptadores de entrada e saída, `bloco-aplicacao` com o Spring Boot montando tudo. Portas de saída declaradas pelos casos de uso, inclusive para transação (`UnidadeDeTrabalho`) e tempo (`Relogio`). Apresentadores por canal. |
| **Alternativas consideradas** | **Camadas tradicionais com Spring em todas (como o Rango):** mais simples, mas o caso de uso fica preso ao Spring e não roda pelo terminal sem subir o contexto inteiro. **Arquitetura Limpa só em pacotes, sem módulos:** menos arquivos `pom.xml`, mas a regra de dependência passaria a depender só do ArchUnit, e não do compilador. **Arquitetura Hexagonal "pura" (portas e adaptadores sem a divisão entre entidades e casos de uso):** muito parecida, e válida. A divisão em círculos deixa mais clara a diferença entre regras da empresa (rateio) e regras da aplicação (o fluxo de fechar o mês). |
| **Consequências** | (+) Regras testáveis em milissegundos. Canais e fornecedores trocáveis. Regra de dependência garantida pelo compilador. (−) Mais classes: modelos de entrada e saída, apresentadores, portas. Mapeamentos entre entidades e tabelas escritos à mão. Para um CRUD simples, seria exagero, e o próprio Robert Martin lembra que a arquitetura deve ser proporcional ao problema. |

---

## 12. Estrutura de módulos e pacotes

```
bloco/
├── pom.xml                                  (pai, só versões)
├── bloco-entidades/                         ← círculo 1 (sem dependências)
│   └── br/pucminas/bloco/entidades
│       ├── Dinheiro, Razao, FracaoIdeal, Competencia, CalendarioBancario
│       ├── Unidade, Despesa, Categoria, Rateio, Cota, PoliticaFundo
│       ├── Cobranca, Encargos, PoliticaEncargos, ItemAdicional
│       └── Reserva, AreaComum, ResultadoCancelamento
├── bloco-casos-de-uso/                      ← círculo 2 (depende só de entidades)
│   └── br/pucminas/bloco/casosdeuso
│       ├── fechamento/   FecharMesERatear, PedidoFechamento, RespostaFechamento, SaidaFechamento
│       ├── cobranca/     EmitirCobrancas, RegistrarPagamento, ConsultarInadimplencia, ...
│       ├── reserva/      ReservarAreaComum, CancelarReserva, ...
│       ├── contas/       GerarPrestacaoDeContas
│       └── portas/       RepositorioUnidades, RepositorioDespesas, RepositorioRateios,
│                         RepositorioCobrancas, RepositorioReservas, GeradorBoletos,
│                         Notificador, Relogio, UnidadeDeTrabalho
├── bloco-adaptadores/                       ← círculo 3
│   └── br/pucminas/bloco/adaptadores
│       ├── entrada/rest/      RateioController, CobrancaController, ReservaController,
│       │                      WebhookBoletoController, Apresentador*Json
│       ├── entrada/cli/       BlocoCli, FecharMesComando, EmitirCobrancasComando,
│       │                      InadimplentesComando, Apresentador*Texto
│       ├── entrada/agendador/ FechamentoAgendado, EmissaoAgendada, Apresentador*Log
│       ├── saida/jdbc/        Repositorio*Jdbc
│       ├── saida/boleto/      GeradorBoletosHttp (+ tradutor do formato do provedor)
│       └── saida/email/       NotificadorEmail
├── bloco-aplicacao/                         ← círculo 4 (Spring Boot)
│   └── br/pucminas/bloco/aplicacao
│       ├── BlocoApplication              (modo servidor: API + agendador)
│       ├── BlocoCliApplication           (modo linha de comando)
│       └── config/  CasosDeUsoConfig, AdaptadoresConfig, RelogioSistema
└── bloco-testes-arquitetura/             (ArchUnit sobre todos os módulos)
```

**Regras verificadas:**

| Regra | Como |
|---|---|
| `entidades` não depende de nada do projeto | Maven (sem dependências) |
| `casos-de-uso` só depende de `entidades` | Maven |
| Nenhuma classe em `entidades` ou `casos-de-uso` usa `org.springframework`, `jakarta.persistence`, `java.sql`, `com.fasterxml` | Maven (não estão no classpath) + ArchUnit |
| Adaptadores de entrada não chamam adaptadores de saída | ArchUnit |
| Entidades não aparecem nas assinaturas públicas dos adaptadores | ArchUnit |
| Toda porta de saída tem pelo menos um adaptador | ArchUnit |

---

## 13. Ciclos de vida

### 13.1 Competência

```mermaid
stateDiagram-v2
    [*] --> ABERTA: primeiro lançamento de despesa
    ABERTA --> FECHADA: FecharMesERatear
    FECHADA --> COBRADA: EmitirCobrancas
    COBRADA --> [*]
```

### 13.2 Cobrança

```mermaid
stateDiagram-v2
    [*] --> EMITIDA: boleto registrado no provedor
    EMITIDA --> PAGA: pagamento até o vencimento
    EMITIDA --> VENCIDA: passou o vencimento
    VENCIDA --> PAGA_COM_ENCARGOS: pagamento com multa e juros
    PAGA --> [*]
    PAGA_COM_ENCARGOS --> [*]
```

### 13.3 Reserva

```mermaid
stateDiagram-v2
    [*] --> CONFIRMADA: área livre e regras atendidas
    CONFIRMADA --> CANCELADA_SEM_CUSTO: cancelada até 48 h antes
    CONFIRMADA --> CANCELADA_COM_TAXA: cancelada com menos de 48 h
    CONFIRMADA --> REALIZADA: o dia passou
    CANCELADA_SEM_CUSTO --> [*]
    CANCELADA_COM_TAXA --> [*]
    REALIZADA --> [*]
```

---

## 14. Entradas: API REST e linha de comando

### 14.1 API REST

| Método | Rota | Caso de uso | Sucesso |
|---|---|---|---|
| POST | `/api/v1/condominios/{c}/unidades` | `CadastrarUnidades` | 201 |
| POST | `/api/v1/condominios/{c}/competencias/{aaaa-mm}/despesas` | `LancarDespesa` | 201 |
| POST | `/api/v1/condominios/{c}/competencias/{aaaa-mm}/fechamento` | `FecharMesERatear` | 201 |
| POST | `/api/v1/condominios/{c}/competencias/{aaaa-mm}/cobrancas` | `EmitirCobrancas` | 201 |
| GET | `/api/v1/unidades/{u}/cobrancas` | consulta | 200 |
| GET | `/api/v1/condominios/{c}/inadimplentes` | `ConsultarInadimplencia` | 200 |
| POST | `/api/v1/unidades/{u}/reservas` | `ReservarAreaComum` | 201 |
| DELETE | `/api/v1/reservas/{r}` | `CancelarReserva` | 200 |
| GET | `/api/v1/condominios/{c}/competencias/{aaaa-mm}/prestacao-de-contas` | `GerarPrestacaoDeContas` | 200 |
| POST | `/webhooks/boletos` | `RegistrarPagamento` | 200 |

### 14.2 Linha de comando

```text
bloco fechar-mes        --condominio <id> --competencia <aaaa-mm>
bloco emitir-cobrancas  --condominio <id> --competencia <aaaa-mm>
bloco inadimplentes     --condominio <id> [--formato tabela|csv]
bloco prestacao-contas  --condominio <id> --competencia <aaaa-mm>
```

Os comandos chamam **os mesmos casos de uso** da API. O apresentador de texto devolve código de saída `0` em caso de sucesso, `2` para competência já fechada e `1` para erro, para que o comando possa ser usado em *scripts*.

---

## 15. Exemplo completo: dezembro no Edifício Ipê Amarelo

### 15.1 O cenário

O **Edifício Ipê Amarelo**, no bairro Santo Antônio, em Belo Horizonte, tem 24 unidades:

| Tipo | Quantidade | Área privativa | Fração ideal de cada |
|---|---|---|---|
| Apartamento tipo | 20 | 80 m² | 80 / 2.240 = **1/28** (≈ 3,5714%) |
| Cobertura | 4 | 160 m² | 160 / 2.240 = **2/28** (≈ 7,1429%) |
| **Total** | 24 | 2.240 m² | 20 × 1/28 + 4 × 2/28 = **28/28 = 1** |

A convenção usa as regras padrão: fundo de reserva de 10%, vencimento no dia 5, multa de 2% e juros de 1% ao mês.

### 15.2 Despesas de dezembro de 2026

| Categoria | Valor (R$) |
|---|---|
| Água e esgoto | 3.850,00 |
| Energia das áreas comuns | 1.420,00 |
| Portaria 24 horas | 8.900,00 |
| Limpeza | 2.600,00 |
| Manutenção do elevador | 980,00 |
| Seguro predial (parcela) | 450,00 |
| Administração | 400,00 |
| **Despesas ordinárias** | **18.600,00** |

### 15.3 O fechamento

Na sexta-feira, 01/01/2027, às 6h, o agendador roda `FecharMesERatear` (ou o síndico roda `bloco fechar-mes --condominio ipe --competencia 2026-12` no terminal, com o mesmo resultado):

| Passo | Regra | Conta | Resultado |
|---|---|---|---|
| Despesas ordinárias | RN02 | soma | 18.600,00 |
| Fundo de reserva | RN02 | 18.600,00 × 10% | 1.860,00 |
| Total a ratear | RN02 | 18.600,00 + 1.860,00 | **20.460,00** |
| Cota do apartamento tipo | RN03 | 20.460,00 × 1/28 = 730,714… → arredondado para cima | **730,72** |
| Cota da cobertura | RN03 | 20.460,00 × 2/28 = 1.461,428… → arredondado para cima | **1.461,43** |
| Soma das cotas | — | 20 × 730,72 + 4 × 1.461,43 = 14.614,40 + 5.845,72 | 20.460,12 |
| Sobra para o fundo | RN04 | 20.460,12 − 20.460,00 | **0,12** |

**Por que arredondar para cima e mandar a sobra para o fundo?** Com o arredondamento comum, a cota do tipo seria 730,71, e a soma daria 20.459,92: faltariam 8 centavos para pagar as despesas. Distribuir os centavos que faltam entre algumas unidades faria apartamentos idênticos pagarem valores diferentes. Arredondar para cima garante que todos os iguais paguem igual e que nunca falte dinheiro, e os 12 centavos que sobram vão para o fundo de reserva, registrados na prestação de contas.

**Saída do comando no terminal** (`ApresentadorFechamentoTexto`):

```text
Edifício Ipê Amarelo — competência 12/2026 FECHADA

  Despesas ordinárias ........  R$ 18.600,00
  Fundo de reserva (10%) .....  R$  1.860,00
  Total rateado ..............  R$ 20.460,00
  Sobra creditada ao fundo ...  R$      0,12

  Unidades           Fração   Cota
  20 × tipo          1/28     R$   730,72
   4 × cobertura     2/28     R$ 1.461,43
```

**Resposta da API** (`ApresentadorFechamentoJson`), para o mesmo caso de uso:

```json
{
  "competencia": "2026-12",
  "status": "FECHADA",
  "despesasOrdinarias": 18600.00,
  "fundoReserva": 1860.00,
  "totalRateado": 20460.00,
  "sobraParaFundo": 0.12,
  "cotas": [
    { "unidade": "101", "fracao": "1/28", "valor": 730.72 },
    { "unidade": "1201", "fracao": "2/28", "valor": 1461.43 }
  ]
}
```

(As 24 linhas de cota aparecem na resposta real. O trecho acima mostra uma de cada tipo.)

### 15.4 A cobrança e um atraso

`EmitirCobrancas` gera 24 boletos com vencimento na **terça-feira, 05/01/2027** (RN06), registrados no provedor simulado.

O morador do **apartamento 504** paga na **quarta-feira, 20/01/2027**, com **15 dias** de atraso:

| Item | Regra | Conta | Valor (R$) |
|---|---|---|---|
| Cota | — | — | 730,72 |
| Multa | RN07 | 730,72 × 2% = 14,614 | 14,61 |
| Juros | RN07 | 730,72 × 1% × 15 / 30 = 3,654 | 3,65 |
| **Total pago** | | | **748,98** |

O webhook do provedor chega a `WebhookBoletoController` (adaptador de entrada), que monta um `PedidoPagamento` e chama `RegistrarPagamento`. A entidade `Cobranca` calcula os encargos e passa a `PAGA_COM_ENCARGOS`. Entre 06/01 e 19/01, o apartamento 504 aparecia na lista de inadimplentes. **Nem por isso deixou de poder reservar áreas comuns** (RN09).

### 15.5 Duas famílias, um sábado

Na terça-feira, 05/01/2027, os apartamentos **302** e **1101** tentam reservar o **salão de festas** para o **sábado, 16/01/2027** (11 dias de antecedência, dentro da RN10).

| Instante | 302 | 1101 |
|---|---|---|
| 10:00:00.120 | `reservarSeLivre` → `INSERT` aceito. Reserva `CONFIRMADA` | — |
| 10:00:00.180 | — | `reservarSeLivre` → `ON CONFLICT DO NOTHING`, devolve `false` |
| Resposta | 201: "Salão reservado para 16/01. Taxa de R$ 150,00 no próximo boleto" | 409: "O salão já está reservado em 16/01. Datas livres próximas: 17/01, 23/01" |

A regra "uma reserva por área por dia" está no caso de uso (que pergunta à porta) e é garantida pelo índice único (que fica no adaptador e no banco). O caso de uso não sabe **como** a porta garante a exclusividade, só que ela garante.

A taxa de R$ 150,00 entra como **item adicional** na cobrança da competência de janeiro do apartamento 302, que vence em 05/02/2027 (RN13).

---

## 16. Tratamento de erros

Os casos de uso **não lançam exceções para o adaptador interpretar**. Eles chamam métodos específicos da porta de saída de apresentação, e cada apresentador decide como mostrar.

| Situação | Método da porta de saída | REST | Linha de comando |
|---|---|---|---|
| Competência já fechada | `competenciaJaFechada` | 409 | mensagem e código de saída 2 |
| Frações não somam 1 | `fracoesInvalidas` | 422 | mensagem e código 1 |
| Despesa em competência fechada | `competenciaFechada` | 409 | mensagem e código 2 |
| Área já reservada | `areaIndisponivel(datasLivres)` | 409 com sugestões | — |
| Antecedência fora de 3 a 60 dias | `antecedenciaInvalida` | 422 | — |
| Unidade já reservou a área no mês | `limiteMensalAtingido` | 422 | — |
| Pagamento de cobrança já paga | `cobrancaJaPaga` | 200 sem efeito (webhook repetido) | — |
| Erro inesperado | — | 500 genérico | mensagem genérica e código 1 |

Erros de **formato** (data inválida, campo ausente) são tratados no próprio adaptador, antes de chegar ao caso de uso.

---

## 17. Segurança e LGPD

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Bloco | Tratamento |
|---|---|---|
| **Broken Access Control** | Condômino vendo boletos de outra unidade, ou a lista de inadimplentes | O adaptador REST identifica o usuário e passa o papel e a unidade no pedido. O **caso de uso** confere a permissão, para que a regra valha também na linha de comando |
| **Exposição de inadimplência** | Lista de devedores exposta no app ou no mural | Só síndico e administradora veem a lista. A divulgação nominal de inadimplentes pode gerar responsabilização, e o Bloco não oferece essa função |
| **Linha de comando** | Qualquer pessoa no computador da portaria roda comandos | A linha de comando exige um *token* de síndico na variável de ambiente e registra quem executou |
| **Webhook forjado** | Pagamento falso | Assinatura HMAC do provedor, verificada no adaptador de entrada |
| **Injection** | Parâmetros de consulta | `JdbcClient` com parâmetros nomeados |
| **Dados pessoais** | Nome e e-mail de moradores | Só no adaptador de persistência e nos apresentadores que precisam. Os casos de uso trabalham com `UnidadeId` |

---

## 18. Estratégia de testes

### 18.1 Pirâmide

A Arquitetura Limpa deixa a pirâmide bem larga na base: quase tudo que importa é testável sem infraestrutura.

| Nível | Alvo | Como |
|---|---|---|
| **Entidades** | `Rateio`, `FracaoIdeal`, `Cobranca`, `Reserva`, `Dinheiro` | JUnit puro |
| **Casos de uso** | Todos | JUnit puro, com **repositórios em memória**, relógio falso, gerador de boletos falso e um **apresentador espião** que guarda o que recebeu |
| Adaptadores de saída | Repositórios JDBC, cliente de boleto | Testcontainers (PostgreSQL) e WireMock |
| Adaptadores de entrada | Controllers e comandos | `@WebMvcTest` e testes do picocli com o caso de uso simulado |
| Ponta a ponta | Aplicação montada | Compose |
| Arquitetura | Regra de dependência | Maven (compilação) + ArchUnit |

### 18.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Frações 20 × 1/28 + 4 × 2/28 | soma 1, aceito |
| T02 | Frações somando 27/28 | recusado (`fracoesInvalidas`) |
| T03 | Rateio de dezembro | tipo 730,72, cobertura 1.461,43, sobra 0,12 |
| T04 | Total que divide exato | sobra 0,00 |
| T05 | Fechar duas vezes | segunda vez `competenciaJaFechada` |
| T06 | Despesa em competência fechada | recusada |
| T07 | Vencimento em domingo | dia útil seguinte |
| T08 | Pagamento com 15 dias de atraso sobre 730,72 | multa 14,61, juros 3,65, total 748,98 |
| T09 | Pagamento no vencimento | sem encargos |
| T10 | Webhook repetido | um pagamento |
| T11 | Unidade com cota vencida | aparece em inadimplentes |
| T12 | Inadimplente reserva o salão | aceito (RN09) |
| T13 | Reserva com 2 dias de antecedência | `antecedenciaInvalida` |
| T14 | Duas reservas da mesma área e dia (concorrência real no PostgreSQL) | uma `CONFIRMADA`, outra `areaIndisponivel` |
| T15 | Segunda reserva do salão no mesmo mês pela mesma unidade | `limiteMensalAtingido` |
| T16 | Cancelamento 49 h antes | sem custo |
| T17 | Cancelamento 47 h antes | taxa mantida |
| T18 | Taxa de reserva | item adicional no próximo boleto |
| T19 | Mesmo `FecharMesERatear` com apresentador JSON e com apresentador de texto | mesmos valores nos dois formatos |
| T20 | Caso de uso com `@Transactional` | não compila |
| T21 | Controller chama um repositório JDBC direto | ArchUnit falha |
| T22 | `RespostaFechamento` contém uma entidade | ArchUnit falha |

### 18.3 Exemplo de teste de caso de uso

```java
@Test
void fechamentoDeDezembroRateiaPelaFracaoIdealEMandaASobraParaOFundo() {
    var unidades = new RepositorioUnidadesEmMemoria(ipeAmarelo20Tipos4Coberturas());
    var despesas = new RepositorioDespesasEmMemoria(despesasDeDezembro());   // 18.600,00
    var rateios  = new RepositorioRateiosEmMemoria();
    var espiao   = new SaidaFechamentoEspia();
    var caso = new FecharMesERatear(unidades, despesas, rateios,
                                    new PoliticaFundo(new BigDecimal("10")), UnidadeDeTrabalho.direta());

    caso.executar(new PedidoFechamento(IPE, Competencia.de("2026-12")), espiao);

    assertThat(espiao.resposta().totalRateado()).isEqualTo(Dinheiro.de("20460.00"));
    assertThat(espiao.resposta().cotaDe("101")).isEqualTo(Dinheiro.de("730.72"));
    assertThat(espiao.resposta().cotaDe("1201")).isEqualTo(Dinheiro.de("1461.43"));
    assertThat(espiao.resposta().sobraParaFundo()).isEqualTo(Dinheiro.de("0.12"));
}
```

Sem Spring, sem banco, sem HTTP. O teste roda em milissegundos e documenta a regra.

---

## 19. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

### 19.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `app` | build local | **8080** | API REST e agendador |
| `cli` (perfil `cli`) | a mesma imagem | não | Linha de comando, roda e termina |
| `postgres` | `postgres:16-alpine` | não | Banco |
| `wiremock` | `wiremock/wiremock:3.9.1` | não | Provedor de boleto simulado |
| `mailpit` | `axllent/mailpit:v1.21` | **8025** | E-mails de boleto e lembrete |

### 19.2 `docker-compose.yml`

```yaml
name: bloco

x-ambiente: &ambiente
  DB_URL: jdbc:postgresql://postgres:5432/bloco
  DB_USER: ${DB_USER}
  DB_PASSWORD: ${DB_PASSWORD}
  BOLETO_URL: http://wiremock:8080/boletos
  WEBHOOK_SECRET: ${WEBHOOK_SECRET}
  SMTP_HOST: mailpit
  SMTP_PORT: "1025"
  TZ: America/Sao_Paulo

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: bloco
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      TZ: America/Sao_Paulo
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d bloco"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [bloco]

  wiremock:
    image: wiremock/wiremock:3.9.1
    command: ["--global-response-templating", "--disable-banner"]
    volumes:
      - ./docker/wiremock:/home/wiremock:ro
    networks: [bloco]

  mailpit:
    image: axllent/mailpit:v1.21
    ports:
      - "8025:8025"
    networks: [bloco]

  app:
    build: .
    environment:
      <<: *ambiente
      BLOCO_MODO: servidor
    depends_on:
      postgres: { condition: service_healthy }
      wiremock: { condition: service_started }
      mailpit: { condition: service_started }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 12
      start_period: 40s
    ports:
      - "8080:8080"
    restart: unless-stopped
    networks: [bloco]

  cli:
    build: .
    profiles: [cli]
    environment:
      <<: *ambiente
      BLOCO_MODO: cli
      BLOCO_TOKEN_SINDICO: ${BLOCO_TOKEN_SINDICO}
    depends_on:
      postgres: { condition: service_healthy }
    restart: "no"
    networks: [bloco]

volumes:
  pg-dados:

networks:
  bloco:
```

O serviço `cli` usa **a mesma imagem** da aplicação, num perfil separado. Ele não sobe com o `docker compose up`: é chamado sob demanda com `docker compose run`.

### 19.3 `Dockerfile`

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -q -B -pl bloco-aplicacao -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S bloco && adduser -S bloco -G bloco
WORKDIR /app
COPY --from=build /src/bloco-aplicacao/target/*.jar /app/app.jar
COPY docker/entrypoint.sh /app/entrypoint.sh
USER bloco
EXPOSE 8080
ENTRYPOINT ["/bin/sh", "/app/entrypoint.sh"]
```

### 19.4 `docker/entrypoint.sh`

```sh
#!/bin/sh
set -eu
if [ "${BLOCO_MODO:-servidor}" = "cli" ]; then
  # modo linha de comando: sem servidor web, sem agendador; recebe os argumentos do comando
  exec java -XX:MaxRAMPercentage=75 -Dspring.main.web-application-type=none \
       -Dloader.main=br.pucminas.bloco.aplicacao.BlocoCliApplication \
       -cp /app/app.jar org.springframework.boot.loader.launch.PropertiesLauncher "$@"
fi
exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
```

O mesmo artefato roda em dois modos. No modo `cli`, o Spring sobe sem servidor web, executa o comando e termina, devolvendo o código de saída do picocli.

### 19.5 `.env.exemplo`

```dotenv
DB_USER=bloco
DB_PASSWORD=troque-esta-senha
WEBHOOK_SECRET=troque-este-segredo
BLOCO_TOKEN_SINDICO=troque-este-token
```

### 19.6 Roteiro de teste depois de subir

A migração de dados de exemplo cria o Edifício Ipê Amarelo, as 24 unidades e as despesas de dezembro de 2026.

```bash
# 1. fechar o mês pela API
curl -X POST localhost:8080/api/v1/condominios/ipe/competencias/2026-12/fechamento \
     -H "Authorization: Bearer <token-sindico>"
# → totalRateado 20460.00, cotas 730.72 e 1461.43, sobra 0.12

# 2. tentar fechar de novo, agora pela linha de comando (mesmo caso de uso)
docker compose run --rm cli fechar-mes --condominio ipe --competencia 2026-12
# → "Competência 12/2026 já está fechada"; código de saída 2
echo $?

# 3. ver a prestação de contas de dezembro pela linha de comando, em tabela
docker compose run --rm cli prestacao-contas --condominio ipe --competencia 2026-12

# 4. emitir cobranças e ver os e-mails no Mailpit (http://localhost:8025)
docker compose run --rm cli emitir-cobrancas --condominio ipe --competencia 2026-12

# 5. simular o pagamento atrasado do 504 (o script assina o webhook)
./scripts/pagar-boleto.sh 504 2026-12 2027-01-20 748.98

# 6. duas reservas para o mesmo sábado, ao mesmo tempo
./scripts/reservas-simultaneas.sh salao 2027-01-16 302 1101
# → uma 201, uma 409 com datas livres
```

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Estrutura Maven com os quatro módulos e o teste de arquitetura | T20 falha de propósito e volta a passar |
| 2 | Entidades: `Dinheiro`, `FracaoIdeal`, `Rateio` | T01–T04 verdes |
| 3 | Caso de uso `FecharMesERatear` com repositórios em memória | T05, T06 verdes |
| 4 | Entidades e casos de uso de cobrança | T07–T11 verdes |
| 5 | Entidades e casos de uso de reserva | T12, T13, T15–T18 verdes |
| 6 | Adaptadores JDBC e Compose | T14 verde (concorrência real) |
| 7 | Adaptadores REST e apresentadores JSON | API do roteiro funcionando |
| 8 | Linha de comando e apresentadores de texto | T19 verde |
| 9 | Agendador, provedor de boleto e e-mail | Roteiro completo |
| 10 | Regras de ArchUnit restantes | T21 e T22 verdes |

---

## 21. Fechamento da Unidade 2

| Padrão | Projeto | Organiza | Use quando |
|---|---|---|---|
| **MVC** | Navalha | A interação entre tela, ação e modelo | Telas de formulário e navegação, geradas no servidor |
| **MVVM** | Plantão | O estado da tela e a sua sincronização | Telas abertas por muito tempo, com dados mudando sozinhos |
| **DDD** | Chave | O domínio, a linguagem e as fronteiras | O difícil está nas regras do negócio e na conversa com especialistas |
| **Arquitetura Limpa** | Bloco | O sistema inteiro em torno das regras | As regras duram mais que os frameworks, canais e fornecedores |

Eles não competem: um sistema real costuma combinar vários. A Chave poderia ter os seus contextos organizados em círculos, como o Bloco. O Bloco poderia ter um app de telas em MVC ou MVVM como adaptador de entrada. E os oito estilos da Unidade 1 dizem como **distribuir** essas peças: num monólito, em serviços, em eventos, em microsserviços.

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Arquitetura Limpa | Organização do sistema em círculos concêntricos, com as regras no centro e as dependências apontando para dentro |
| Regra de dependência | O código de um círculo de dentro nunca menciona nada de um círculo de fora |
| Entidade (na Arquitetura Limpa) | Regra de negócio da empresa, independente de aplicação |
| Caso de uso | Regra da aplicação: o passo a passo de uma ação do sistema |
| Porta | Interface declarada por dentro e implementada por fora |
| Adaptador | Classe de fora que converte dados e implementa uma porta, ou chama um caso de uso |
| Apresentador (*presenter*) | Adaptador que recebe o resultado do caso de uso e o transforma no formato do canal (JSON, texto, log) |
| Inversão de dependência | Fazer o código de fora depender de uma abstração de dentro, para que a chamada vá para fora sem que a dependência vá |
| Componente principal (*main*) | O lugar que conhece todos os detalhes e liga as peças. Aqui, o módulo `bloco-aplicacao` |
| Fração ideal | Parte de cada unidade no condomínio, usada para dividir despesas |
| Rateio | Divisão das despesas do mês entre as unidades |
| Fundo de reserva | Valor guardado para despesas imprevistas |
| Competência | O mês a que as despesas e o rateio se referem |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- MARTIN, R. *Clean Architecture: A Craftsman's Guide to Software Structure and Design* (círculos, regra de dependência, fronteiras, apresentadores, componente principal).
- MARTIN, R. *The Clean Architecture* (2012): https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html
- EVANS, E. *Domain-Driven Design* (objetos de valor usados nas entidades).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture*.

**Arquiteturas relacionadas**

- COCKBURN, A. *Hexagonal Architecture (Ports and Adapters)*: https://alistair.cockburn.us/hexagonal-architecture/
- PALERMO, J. *The Onion Architecture*: https://jeffreypalermo.com/2008/07/the-onion-architecture-part-1/

**Documentação e legislação**

- picocli: https://picocli.info/
- Spring Framework, `JdbcClient` e `TransactionTemplate`: https://docs.spring.io/spring-framework/reference/data-access.html
- ArchUnit: https://www.archunit.org/userguide/html/000_Index.html
- Código Civil, art. 1.336 (contribuição e encargos do condômino): https://www.planalto.gov.br/ccivil_03/leis/2002/l10406compilada.htm
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 24. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem o PostgreSQL com Testcontainers, na mesma imagem do Compose). O Maven vem pelo *wrapper*.

```bash
./mvnw verify          # 106 testes: entidades, casos de uso, adaptadores, integração e arquitetura
cp .env.exemplo .env   # depois troque a senha, o segredo e os tokens
docker compose up --build
./scripts/roteiro.sh   # o roteiro da seção 19.6, do fechamento às duas reservas simultâneas
```

A aplicação fica em `http://localhost:8080` e o Mailpit em `http://localhost:8025`; banco e WireMock não são publicados no host. A linha de comando roda sob demanda, na mesma imagem: `docker compose run --rm cli fechar-mes --condominio ipe --competencia 2026-12`. O roteiro fecha dezembro e cria reservas, então rode-o com o banco vazio (`docker compose down -v` antes de subir de novo).

| Módulo | Círculo | Testes |
|---|---|---|
| `bloco-entidades` | Entidades: rateio, cobrança e encargos, reserva, calendário bancário | 29, sem nenhum *framework* |
| `bloco-casos-de-uso` | Casos de uso, portas e modelos de pedido e de resposta | 37, com repositórios em memória e apresentadores espiões |
| `bloco-adaptadores` | REST, picocli, agendador, JDBC, cliente de boleto, e-mail | 12: WireMock, `@WebMvcTest`, comandos e o T19 |
| `bloco-aplicacao` | Componente principal (Spring Boot), migrações, segurança | 17 de integração no PostgreSQL |
| `bloco-testes-arquitetura` | ArchUnit e compilação do T20 | 11 |

Todos os acessos à API usam `Authorization: Bearer <token>`. Os usuários de exemplo vêm do `application.yml`:

| Usuário | Papel | Token |
|---|---|---|
| `sindico` | Síndico do Ipê Amarelo | `BLOCO_TOKEN_SINDICO` (também usado pela linha de comando) |
| `administradora` | Administradora: cadastra condomínios e age em todos | `BLOCO_TOKEN_ADMINISTRADORA` |
| `morador302`, `morador504`, `morador1101` | Condôminos das unidades 302, 504 e 1101 | `BLOCO_TOKEN_CONDOMINOS` seguido de `-302`, `-504` ou `-1101` |

O provedor de boleto é simulado: `./scripts/pagar-boleto.sh <unidade> <competencia> <data> <valor>` envia o *webhook* de pagamento assinado com o `WEBHOOK_SECRET`, e `./scripts/reservas-simultaneas.sh <area> <dia> <unidade> <unidade>` dispara as duas reservas ao mesmo tempo.

| Variável | Para quê |
|---|---|
| `DB_USER`, `DB_PASSWORD` | Usuário do banco |
| `WEBHOOK_SECRET` | Segredo HMAC-SHA256 do *webhook* de pagamento; sem ele a aplicação não sobe |
| `BLOCO_TOKEN_SINDICO`, `BLOCO_TOKEN_ADMINISTRADORA`, `BLOCO_TOKEN_CONDOMINOS` | Tokens dos usuários de exemplo; um token com menos de 16 caracteres desativa o usuário |
| `BLOCO_RELOGIO_INICIO` | Instante em que o relógio começa (no exemplo, 05/01/2027 às 10:00); vazio usa o relógio real |

Para rodar fora do Docker, suba só o banco, o WireMock e o Mailpit, publique as portas e use `./mvnw -pl bloco-aplicacao -am spring-boot:run` com as mesmas variáveis, mais `DB_URL` e `BOLETO_URL`.

## 25. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Identificação do condomínio | `CondominioId` é um apelido curto (`ipe`), e as unidades têm UUID | As rotas e os comandos da seção 14 usam `ipe`; a unidade aparece por UUID na API e pela identificação (`504`) nas respostas |
| Unidades do exemplo | 101 a 504 (20 unidades tipo, 1/28) e 1101, 1102, 1201, 1202 (coberturas, 2/28) | A seção 15 cita os apartamentos 302, 504 e 1101 sem listar os demais |
| Saída dos casos de uso | Cada caso de uso devolve a apresentação como uma ação, executada por `Transacao` só depois do *commit* | O apresentador nunca mostra "fechado" para um mês cuja transação depois falhou |
| Transação | Porta `UnidadeDeTrabalho`, implementada por `TransacaoSpring` (`TransactionTemplate`) no componente principal | O caso de uso diz onde está a transação sem conhecer o Spring (T20) |
| Persistência | `JdbcClient` com SQL escrito à mão; `SELECT ... FOR UPDATE` no condomínio ao fechar o mês e na cobrança ao registrar pagamento | Não há JPA em nenhum círculo, e duas execuções do fechamento (agendador e terminal) não rateiam o mesmo mês duas vezes |
| Políticas do condomínio | Fundo de reserva, dia de vencimento, multa e juros vêm da tabela `condominio`, com as regras do Código Civil como padrão | Cada convenção pode ter números próprios; a multa acima de 2% é recusada pela entidade e pelo banco |
| Competência futura | Fechar uma competência que ainda não começou é recusado (`competencia-futura`) | Evita ratear um mês sem as despesas lançadas |
| Status `VENCIDA` e `REALIZADA` | Derivados da data no momento da consulta, sem ser gravados | Nenhum *job* precisa virar status à meia-noite |
| Pagamento | O valor precisa ser o devido na data do pagamento; diferente vira 422 `pagamento-divergente`, e o *webhook* repetido responde 200 `ja-paga` | Sem pagamento parcial no MVP (T10) |
| Sugestão de datas | As duas próximas datas livres do mesmo tipo (fim de semana ou dia útil) dentro do limite de 60 dias | Reproduz "17/01, 23/01" da seção 15.5 |
| Cancelamento depois da cobrança | Se a taxa já foi para um boleto emitido e o cancelamento é sem custo, o próximo boleto leva um estorno (item negativo) | Boleto emitido não é alterado |
| Tokens | Usuários e tokens no `application.yml`; só o SHA-256 dos tokens fica em memória | O MVP não tem cadastro de pessoas, e a seção 17 pede token na API e na linha de comando |
| Dependências dos adaptadores | `spring-webmvc`, `spring-jdbc`, `jakarta.mail`, picocli e Jackson; o Spring Security fica só no componente principal | O `Solicitante` chega aos *controllers* como parâmetro, resolvido em `bloco-aplicacao` |
| Artefato executável | O `spring-boot-maven-plugin` gera `bloco-aplicacao-*-exec.jar`, e o `Dockerfile` copia esse arquivo | Assim o jar comum continua sendo o artefato do módulo, usado pelos testes de arquitetura |
| Saúde da aplicação | `/actuator/health` não depende do servidor de e-mail | O aviso por e-mail não pode derrubar a API |
| Modelos sem entidades (T22) | A regra dos modelos olha campos, parâmetros e retornos; por isso a montagem de `RespostaFechamento` ficou no caso de uso | A resposta não recebe entidades nem para se montar |
| *Endpoints* a mais | `GET /api/v1/condominios/{c}/unidades` | Os scripts e os testes precisam achar o UUID de uma unidade pela identificação |
| E-mails de lembrete | Não implementados; o Mailpit recebe os avisos de boleto emitido | A seção 19.1 cita lembretes, mas nenhuma regra ou caso de uso os descreve |
