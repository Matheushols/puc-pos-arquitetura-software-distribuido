# Ordenha: a plataforma de dados de uma cooperativa de leite (princípios de arquitetura de dados)

> **Módulo 03 – Arquitetura de Gerenciamento de Dados · Unidade 1 – Conceitos e princípios de arquitetura de dados**
> Primeiro documento da série do Módulo 03. O domínio segue as grandes cooperativas de laticínios do mercado mineiro: caminhões coletam leite nas fazendas, um laboratório da rede oficial analisa amostras de cada produtor e a cooperativa **paga pela qualidade**. O nome "Ordenha", a cooperativa, os produtores, a tabela de preços e os valores deste documento são fictícios.
> **Linguagem:** **Go**, a pedido, no lugar do Java usado na série do Módulo 02.
> **Tecnologias (todas gratuitas e de código aberto):** Go 1.23, PostgreSQL, dbt Core, Soda Core, OpenMetadata, OpenSearch e Docker Compose.

**Status:** especificação do processo. Ainda não há código.

> **Aviso regulatório:** as regras de qualidade do leite deste documento são **simplificações didáticas** inspiradas nas Instruções Normativas 76 e 77/2018 do MAPA. A tabela de pagamento é fictícia. Uma implementação real precisa de validação com o setor de qualidade e com a legislação vigente.

---

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [O problema: muitos dados, nenhuma arquitetura](#2-o-problema-muitos-dados-nenhuma-arquitetura)
3. [Atores e papéis de dados](#3-atores-e-papéis-de-dados)
4. [Escopo do MVP](#4-escopo-do-mvp)
5. [Requisitos funcionais](#5-requisitos-funcionais)
6. [Regras de negócio](#6-regras-de-negócio)
7. [Conceitos de arquitetura de dados](#7-conceitos-de-arquitetura-de-dados)
8. [Os princípios, um a um](#8-os-princípios-um-a-um)
9. [Estratégia de dados](#9-estratégia-de-dados)
10. [Glossário de negócio e definições únicas](#10-glossário-de-negócio-e-definições-únicas)
11. [Visão arquitetural da solução](#11-visão-arquitetural-da-solução)
12. [Qualidade de dados](#12-qualidade-de-dados)
13. [Linhagem](#13-linhagem)
14. [Metadados e catálogo](#14-metadados-e-catálogo)
15. [Atributos de qualidade](#15-atributos-de-qualidade)
16. [ADRs](#16-adrs)
17. [Estrutura do repositório (Go)](#17-estrutura-do-repositório-go)
18. [Ciclos de vida](#18-ciclos-de-vida)
19. [Exemplo completo: a contestação do Seu Geraldo](#19-exemplo-completo-a-contestação-do-seu-geraldo)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para o Data Mesh](#24-ponte-para-o-data-mesh)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)

---

## 1. Visão do produto

### 1.1 O negócio

A cooperativa **Ordenha** recebe leite de **2.400 fazendas** no sul de Minas. Todo dia:

1. O **caminhão-tanque** passa nas fazendas, mede o volume, confere a temperatura do tanque de resfriamento e colhe uma **amostra** com código de barras.
2. Duas vezes por mês, as amostras vão para um **laboratório da rede oficial** (RBQL), que mede **gordura**, **proteína**, **CCS** (contagem de células somáticas, indicador de saúde do úbere) e **CBT** (contagem bacteriana total, indicador de higiene e resfriamento).
3. No fim do mês, a cooperativa **paga cada produtor** pelo volume, com **bônus e descontos por qualidade**.

O pagamento soma cerca de **R$ 18 milhões por mês**. Para muitos produtores pequenos, é a principal renda da família.

### 1.2 A proposta

O **Ordenha** é a plataforma de dados da cooperativa: recebe coletas e análises, aplica regras de qualidade, calcula o pagamento com **memória de cálculo** e mostra a **linhagem** de cada valor, da amostra ao centavo. Mais do que um sistema, o documento mostra como **princípios de arquitetura de dados** transformam dados espalhados em dados confiáveis.

### 1.3 O que vem do mercado

| Prática comum em cooperativas de leite | No Ordenha (MVP) |
|---|---|
| Coletor eletrônico no caminhão (volume, temperatura, amostra) | Sim (coletor simulado) |
| Resultados do laboratório da RBQL por arquivo | Sim |
| Pagamento por qualidade (gordura, proteína, CCS, CBT) | Sim |
| Extrato do produtor com a memória de cálculo | Sim |
| Contestação de pagamento | Sim |
| Assistência técnica com recomendações por produtor | Não (evolução) |
| Logística de rotas dos caminhões | Não |

---

## 2. O problema: muitos dados, nenhuma arquitetura

### 2.1 Como está hoje

| Área | Onde guarda | O que chama de "qualidade do produtor" |
|---|---|---|
| **Captação** (caminhões) | Planilha por rota | Última análise recebida |
| **Laboratório interno** | Sistema do laboratório da RBQL + planilha | Média aritmética das análises do mês |
| **Financeiro** | ERP + planilha de pagamento | Média geométrica, mas só das análises que "chegaram a tempo" |
| **Assistência técnica** | Planilha própria | Média dos últimos 3 meses |

Resultado: **quatro números diferentes** para a qualidade do mesmo produtor no mesmo mês. Os sintomas:

- **12% dos pagamentos** são contestados todo mês, e cada contestação leva em média 9 dias para ser respondida;
- ninguém sabe dizer **de onde veio** o valor de um pagamento;
- uma amostra colhida com o tanque quente entra no cálculo como se fosse válida;
- os dados bancários dos produtores circulam em planilhas por e-mail.

### 2.2 O diagnóstico

O problema **não é falta de dados**: é falta de **arquitetura de dados**. Não há definições únicas, donos, regras de qualidade, linhagem nem controle de acesso. As seções 7 e 8 tratam disso.

---

## 3. Atores e papéis de dados

### 3.1 Atores

| Ator | Usa |
|---|---|
| **Motorista-coletor** | Coletor eletrônico no caminhão |
| **Laboratório RBQL** | Envia arquivo de resultados |
| **Analista de qualidade** | Confere amostras e regras |
| **Analista financeiro** | Fecha e aprova o pagamento |
| **Produtor** | Vê o extrato e contesta |
| **Diretoria** | Indicadores de qualidade e volume |

### 3.2 Papéis de dados

Arquitetura de dados começa por **quem responde por cada dado**. Os papéis seguem o DAMA-DMBOK:

| Papel | Responsabilidade | No Ordenha |
|---|---|---|
| **Dono do dado** (*data owner*) | Decide o que o dado significa, quem acessa e qual qualidade é aceitável. Responde pelo dado perante a diretoria | Gerente de Captação (coleta), Gerente de Qualidade (análises), Gerente Financeiro (preço e pagamento) |
| **Curador** (*data steward*) | Mantém definições, regras de qualidade e glossário no dia a dia. Trata problemas de qualidade | Um analista de cada área |
| **Custodiante** (*data custodian*) | Guarda e protege o dado tecnicamente: banco, cópias, acesso | Time de TI e dados |
| **Consumidor** | Usa o dado, conforme as regras de acesso | Financeiro, produtores, diretoria, assistência técnica |

| Dado | Dono | Curador |
|---|---|---|
| Coleta (volume, temperatura, horário) | Gerente de Captação | Analista de Captação |
| Amostra e análise | Gerente de Qualidade | Analista de Qualidade |
| Tabela de preço | Gerente Financeiro | Analista Financeiro |
| Pagamento | Gerente Financeiro | Analista Financeiro |
| Cadastro do produtor | Gerente de Relacionamento | Analista de Cadastro |

---

## 4. Escopo do MVP

### 4.1 Dentro do escopo

- Recebimento das coletas do coletor do caminhão (serviço em Go)
- Importação dos resultados do laboratório (serviço em Go)
- Transformações documentadas e testadas (dbt Core)
- Regras de qualidade declarativas (Soda Core) e validação na entrada (Go)
- Cálculo do pagamento com memória de cálculo (serviço em Go)
- Catálogo, glossário e linhagem (OpenMetadata)
- Contestação com a linhagem do valor contestado
- Docker Compose

### 4.2 Fora do escopo

| Item | Onde entra |
|---|---|
| Separar os dados por domínio com donos que publicam produtos de dados | Data Mesh, o **dados/02** |
| Camadas bruta, refinada e de consumo, *lakehouse* | **dados/03** |
| Data warehouse, ETL e ELT em profundidade | **dados/05** |
| Pagamento bancário (envio do arquivo ao banco) | Continua no ERP |

---

## 5. Requisitos funcionais

| ID | Requisito | Onde |
|---|---|---|
| RF01 | Receber a coleta do coletor do caminhão | `coleta-api` (Go) |
| RF02 | Importar o arquivo de resultados do laboratório | `laboratorio-importador` (Go) |
| RF03 | Validar coletas e análises na entrada | Go |
| RF04 | Aplicar regras de qualidade e marcar amostras inválidas | Soda Core + dbt |
| RF05 | Consolidar a qualidade mensal por produtor | dbt |
| RF06 | Calcular o pagamento com memória de cálculo | `pagamento` (Go) |
| RF07 | Mostrar o extrato ao produtor | `pagamento` (Go) |
| RF08 | Registrar e responder contestações com a linhagem | `pagamento` (Go) + OpenMetadata |
| RF09 | Manter glossário, donos e regras no catálogo | OpenMetadata |

---

## 6. Regras de negócio

### Coleta e amostra

- **RN01: temperatura na coleta.** O leite deve estar a **7 °C ou menos** no tanque da fazenda no momento da coleta. Acima disso, a coleta é registrada, mas a **amostra é inválida para o pagamento** e uma nova amostra é colhida na coleta seguinte.
- **RN02: volume plausível.** Um volume fora de **±40%** da média dos últimos 30 dias da fazenda gera alerta para o curador de Captação, sem bloquear.
- **RN03: amostra rastreável.** Toda amostra tem código de barras ligado a uma coleta, uma fazenda e um tanque.
- **RN04: análise a tempo.** O laboratório tem até **7 dias** para devolver a análise. Análise de amostra inválida não entra no pagamento.

### Qualidade mensal

- **RN05: duas análises válidas.** O produtor tem duas análises válidas por mês (quinzenas). Se uma for inválida, vale a **contraprova** colhida na coleta seguinte.
- **RN06: médias.** Gordura e proteína: **média aritmética** das análises válidas do mês. CCS e CBT: **média geométrica**, porque variam em ordens de grandeza.

### Pagamento (tabela fictícia, vigente desde 01/01/2027)

| Componente | Regra |
|---|---|
| Preço base | R$ 2,40 por litro |
| Gordura | Referência 3,50%. **R$ 0,02 por litro** a cada 0,1 ponto percentual inteiro acima (ou abaixo, como desconto) |
| Proteína | Referência 3,10%. **R$ 0,03 por litro** a cada 0,1 ponto percentual inteiro acima (ou abaixo) |
| CCS (mil células/mL) | Até 200: +R$ 0,04. De 201 a 400: +R$ 0,02. De 401 a 500: zero. Acima de 500: −R$ 0,04 |
| CBT (mil UFC/mL) | Até 100: +R$ 0,03. De 101 a 300: zero. Acima de 300: −R$ 0,05 |

- **RN07: volume pago.** O volume pago é o **medido no caminhão** na coleta (seção 10).
- **RN08: memória de cálculo.** Todo pagamento guarda as análises usadas, as médias, a versão da tabela de preço e cada componente.
- **RN09: contestação.** O produtor pode contestar até o dia 20 do mês seguinte. A resposta é dada em até **3 dias úteis**.

---

## 7. Conceitos de arquitetura de dados

### 7.1 O que é

**Arquitetura de dados** é o conjunto de decisões sobre **quais dados** a organização tem, **o que significam**, **onde ficam**, **como fluem**, **quem responde por eles** e **como são protegidos e usados**. Ela liga a **estratégia** do negócio aos **sistemas** que guardam e movem dados.

| Arquitetura de software (Módulo 02) | Arquitetura de dados (Módulo 03) |
|---|---|
| Componentes, responsabilidades, comunicação | Dados, significados, fluxos, donos |
| Atributos como desempenho e modificabilidade | Atributos como qualidade, linhagem, privacidade, disponibilidade |
| Decisões registradas em ADRs | Decisões registradas em ADRs **e** no catálogo (definições, regras, donos) |

### 7.2 Os níveis de modelo

| Nível | Responde | No Ordenha |
|---|---|---|
| **Conceitual** | Quais coisas existem para o negócio e como se relacionam | Produtor, Fazenda, Coleta, Amostra, Análise, Pagamento (seção 11.2) |
| **Lógico** | Atributos, chaves, regras, sem depender de banco | Entidades com atributos e restrições |
| **Físico** | Tabelas, tipos, índices, partições num banco específico | PostgreSQL (seção 11.3) |

### 7.3 DAMA-DMBOK

O **DAMA-DMBOK** (*Data Management Body of Knowledge*) organiza a gestão de dados em áreas de conhecimento ao redor da **governança de dados**. O Ordenha toca nas principais:

| Área | No Ordenha |
|---|---|
| Governança de dados | Donos, curadores, decisões no catálogo |
| Arquitetura de dados | Este documento |
| Modelagem e desenho | Modelos conceitual, lógico e físico |
| Armazenamento e operações | PostgreSQL, cópias de segurança |
| Segurança | Acesso por papel, cifragem de dados bancários |
| Integração e interoperabilidade | Coletor, laboratório, ERP |
| Metadados | OpenMetadata |
| Qualidade de dados | Soda Core, dbt, validação em Go |
| Dados mestres e de referência | Cadastro de produtores e fazendas, tabela de preço |
| Data warehouse e BI | Indicadores mensais (detalhados no dados/05) |

---

## 8. Os princípios, um a um

| # | Princípio | O que significa | Problema que resolve no Ordenha | Como se aplica |
|---|---|---|---|---|
| P1 | **Dado é um ativo** | Dados têm valor e custo, e são geridos como patrimônio | Ninguém tratava as análises como base de R$ 18 milhões por mês | Indicadores de qualidade dos dados no painel da diretoria |
| P2 | **Todo dado tem um dono** | Um responsável de negócio, e não a TI | Cada área "corrigia" o dado na própria planilha | Papéis da seção 3.2, registrados no catálogo |
| P3 | **Definição única** | Cada termo de negócio tem uma definição oficial | "Litro coletado" e "qualidade do mês" tinham 4 versões | Glossário (seção 10). Cálculos só pelos modelos oficiais |
| P4 | **Qualidade é medida, não presumida** | Regras explícitas, medidas e com responsável | Amostra com tanque quente entrava no pagamento | Regras na entrada (Go) e declarativas (Soda), seção 12 |
| P5 | **Linhagem rastreável** | Saber de onde veio e para onde vai cada dado | Contestação levava 9 dias | OpenMetadata com linhagem do pagamento (seção 13) |
| P6 | **Segurança e privacidade desde o desenho** | Acesso mínimo, dados sensíveis protegidos | Dados bancários em planilhas por e-mail | Cifragem, acesso por papel, nada sensível fora do banco |
| P7 | **Dado acessível a quem precisa** | Encontrar e usar dados sem pedir favor | Assistência técnica pedia planilhas ao laboratório | Catálogo pesquisável com descrição e dono |
| P8 | **Dados registrados uma vez, na origem** | Capturar no ponto em que o fato acontece | Volume digitado de novo no escritório | Coletor eletrônico grava na coleta |
| P9 | **Decisões documentadas e versionadas** | Regras e modelos no Git, com histórico | Tabela de preço mudava numa planilha sem registro | dbt e tabela de preço versionados, ADRs |
| P10 | **Interoperabilidade por padrões** | Formatos e contratos definidos com cada fonte | Arquivo do laboratório mudava de colunas sem aviso | Contrato do arquivo, validação na importação |

Wallis resume a relação: a **estratégia de dados** diz **por que** os dados importam para o negócio. Os **princípios** dizem **como** a organização vai tratá-los. A **arquitetura** diz **onde e com quê**.

---

## 9. Estratégia de dados

Seguindo o roteiro de Wallis (*Data Strategy: From Definition to Execution*): partir dos **objetivos do negócio**, chegar às **capacidades de dados** e aos **indicadores**.

| Objetivo do negócio | Capacidade de dados necessária | Indicador | Meta para 12 meses |
|---|---|---|---|
| Reduzir contestações e reter produtores | Pagamento com linhagem e memória de cálculo | % de pagamentos contestados | de 12% para 3% |
| Responder contestações rápido | Linhagem consultável | Tempo médio de resposta | de 9 para 1 dia útil |
| Melhorar a qualidade do leite captado | Indicadores confiáveis por produtor e por rota | CBT média da cooperativa | −20% |
| Cumprir a legislação | Regras de amostra e análise aplicadas sempre | Amostras inválidas usadas no pagamento | zero |
| Proteger os produtores | Dados pessoais e bancários sob controle | Cópias de dados bancários fora do banco | zero |

A estratégia também define **o que não fazer agora**: nada de *data lake*, nada de IA, nada de ferramentas pagas. Primeiro, dados confiáveis para o pagamento.

---

## 10. Glossário de negócio e definições únicas

Cada termo tem **dono**, **definição**, **cálculo** e **onde está implementado**. O glossário fica no OpenMetadata e cada termo é ligado às colunas que o implementam.

| Termo | Definição oficial | Dono | Implementado em |
|---|---|---|---|
| **Litro coletado** | Volume medido pela régua eletrônica do **caminhão** na coleta, já corrigido pela temperatura de referência. **Não** é o volume estimado pelo produtor nem o medido na plataforma da indústria | Gerente de Captação | `coleta.volume_litros` |
| **Amostra válida** | Amostra com código de barras ligado a uma coleta com temperatura de até 7 °C, analisada em até 7 dias | Gerente de Qualidade | `int_amostras_validadas.valida` |
| **Qualidade do mês** | Médias de RN06 calculadas só com amostras válidas do mês de referência | Gerente de Qualidade | `fct_qualidade_mensal` |
| **Preço do litro** | Preço base mais componentes de qualidade pela tabela vigente no mês | Gerente Financeiro | `pagamento.preco_litro` |
| **Pagamento bruto** | Litros coletados no mês × preço do litro | Gerente Financeiro | `pagamento.valor_bruto` |
| **Contraprova** | Nova amostra colhida porque a anterior foi inválida | Gerente de Qualidade | `amostra.contraprova_de` |

**A discussão do "litro coletado":** a Captação usava o volume do caminhão. A Indústria usava o volume na plataforma de recepção, cerca de 0,6% menor (perdas e espuma). O Financeiro pagava pelo do caminhão, mas conciliava pelo da plataforma. A definição oficial foi decidida pelo **dono** (Gerente de Captação) com o Financeiro, e registrada no glossário: paga-se pelo **caminhão**. A diferença para a plataforma vira um **indicador de perdas**, com nome próprio (`perda_transporte_pct`), e não uma segunda definição de "litro coletado".

---

## 11. Visão arquitetural da solução

### 11.1 Topologia

```mermaid
flowchart LR
    col([Coletor do caminhão])
    lab([Laboratório RBQL])
    prod([Produtor])
    fin([Analista financeiro])
    cur([Curadores e donos])

    subgraph ordenha ["Plataforma Ordenha"]
        capi["coleta-api<br/>Go"]
        limp["laboratorio-importador<br/>Go"]
        pg[("PostgreSQL<br/>operacional e analítico")]
        dbt["dbt Core<br/>modelos e testes"]
        soda["Soda Core<br/>regras de qualidade"]
        pag["pagamento<br/>Go: cálculo, extrato, contestação"]
    end

    om["OpenMetadata<br/>catálogo, glossário, linhagem, donos"]
    os[("OpenSearch<br/>busca do catálogo")]
    erp["ERP<br/>(envio ao banco)"]

    col -->|"POST /coletas"| capi --> pg
    lab -->|"arquivo CSV"| limp --> pg
    pg --> dbt --> pg
    soda --> pg
    pg --> pag
    pag -->|"arquivo de pagamento aprovado"| erp
    prod & fin --> pag
    cur --> om
    om --> os
    om -.->|"lê esquemas, manifesto do dbt, resultados do Soda"| pg
    pag -.->|"registra linhagem do cálculo"| om
```

**Divisão de responsabilidades:**

| Peça | Faz | Por que assim |
|---|---|---|
| Serviços em **Go** | Entrada de dados (validação na origem) e cálculo do pagamento (regra de negócio com memória de cálculo) | Regras que precisam de lógica, testes unitários e API |
| **dbt Core** | Transformações em SQL: limpar, validar amostras, consolidar a qualidade mensal | Transformações declarativas, documentadas e com linhagem automática |
| **Soda Core** | Regras de qualidade sobre as tabelas, com resultado por execução | Regras legíveis pelos curadores, separadas do código |
| **OpenMetadata** | Catálogo, glossário, donos, linhagem, resultados de qualidade | Um lugar só para "o que é, de quem é, de onde vem, está confiável?" |

### 11.2 Modelo conceitual (diagrama de entidades do domínio)

```mermaid
classDiagram
    direction LR

    class Produtor {
        +int id
        +string nome
        +string cpfHash
        +ContaBancaria conta
    }
    class Fazenda {
        +int id
        +string nome
        +string municipio
        +int rotaId
    }
    class Tanque {
        +int id
        +int capacidadeLitros
    }
    class Coleta {
        +uuid id
        +time instante
        +decimal volumeLitros
        +decimal temperaturaC
        +string caminhao
    }
    class Amostra {
        +string codigoBarras
        +time colhidaEm
        +string contraprovaDe
        +bool valida
        +string motivoInvalida
    }
    class Analise {
        +string codigoBarras
        +date analisadaEm
        +decimal gorduraPct
        +decimal proteinaPct
        +int ccsMil
        +int cbtMil
    }
    class TabelaPreco {
        +string versao
        +date vigenteDesde
        +decimal precoBase
    }
    class QualidadeMensal {
        +int produtorId
        +YearMonth mes
        +decimal gorduraMedia
        +decimal proteinaMedia
        +decimal ccsGeometrica
        +decimal cbtGeometrica
    }
    class Pagamento {
        +int produtorId
        +YearMonth mes
        +decimal litros
        +decimal precoLitro
        +decimal valorBruto
        +MemoriaCalculo memoria
    }
    class Contestacao {
        +uuid id
        +string motivo
        +StatusContestacao status
    }

    Produtor "1" --> "1..*" Fazenda
    Fazenda "1" --> "1..*" Tanque
    Tanque "1" --> "*" Coleta
    Coleta "1" --> "0..1" Amostra
    Amostra "1" --> "0..1" Analise
    Produtor "1" --> "*" QualidadeMensal
    QualidadeMensal ..> Analise : só válidas
    Pagamento ..> QualidadeMensal
    Pagamento ..> TabelaPreco
    Pagamento "1" --> "*" Contestacao
```

### 11.3 Modelo físico (diagrama de entidades persistidas)

```mermaid
erDiagram
    PRODUTOR ||--|{ FAZENDA : possui
    FAZENDA ||--|{ TANQUE : tem
    TANQUE ||--o{ COLETA : recebe
    COLETA ||--o| AMOSTRA : gera
    AMOSTRA ||--o| ANALISE : resulta
    PRODUTOR ||--o{ PAGAMENTO : recebe
    PAGAMENTO ||--|{ PAGAMENTO_COMPONENTE : detalha
    PAGAMENTO ||--|{ PAGAMENTO_ANALISE : usa
    TABELA_PRECO ||--o{ PAGAMENTO : aplicada_em
    PAGAMENTO ||--o{ CONTESTACAO : recebe

    PRODUTOR {
        int id PK
        varchar nome
        varchar cpf_hash UK
        bytea conta_bancaria_cifrada
    }
    FAZENDA {
        int id PK
        int produtor_id FK
        varchar nome
        varchar municipio
        int rota_id
    }
    TANQUE {
        int id PK
        int fazenda_id FK
        int capacidade_litros
    }
    COLETA {
        uuid id PK
        int tanque_id FK
        timestamptz instante
        numeric volume_litros
        numeric temperatura_c
        varchar caminhao
        timestamptz recebida_em
    }
    AMOSTRA {
        varchar codigo_barras PK
        uuid coleta_id FK,UK
        varchar contraprova_de FK
        timestamptz colhida_em
    }
    ANALISE {
        varchar codigo_barras PK,FK
        date analisada_em
        numeric gordura_pct
        numeric proteina_pct
        int ccs_mil
        int cbt_mil
        varchar arquivo_origem
        timestamptz importada_em
    }
    TABELA_PRECO {
        varchar versao PK
        date vigente_desde
        jsonb regras
        varchar aprovada_por
    }
    PAGAMENTO {
        int produtor_id PK,FK
        char mes PK
        int versao_calculo PK
        numeric litros
        numeric preco_litro
        numeric valor_bruto
        varchar tabela_versao FK
        varchar status
        timestamptz calculado_em
    }
    PAGAMENTO_COMPONENTE {
        int produtor_id PK
        char mes PK
        int versao_calculo PK
        varchar componente PK
        numeric valor_medido
        numeric valor_por_litro
    }
    PAGAMENTO_ANALISE {
        int produtor_id PK
        char mes PK
        int versao_calculo PK
        varchar codigo_barras PK
    }
    CONTESTACAO {
        uuid id PK
        int produtor_id FK
        char mes
        text motivo
        varchar status
        int versao_calculo_resultante
        timestamptz aberta_em
        timestamptz respondida_em
    }
```

**Observações:**

- **Os dados de origem não são alterados.** Uma amostra inválida continua na tabela `AMOSTRA` e na `ANALISE`. A validade é **calculada** pelo modelo `int_amostras_validadas` do dbt, com o motivo. Isso preserva a prova.
- **O pagamento é versionado** (`versao_calculo`): uma correção não apaga o cálculo anterior, cria uma nova versão. Contestação e auditoria enxergam as duas.
- `PAGAMENTO_ANALISE` registra **exatamente quais análises** entraram em cada cálculo. É a ligação da linhagem no nível do registro.
- `TABELA_PRECO.regras` guarda a tabela inteira de cada versão, aprovada pelo dono (Gerente Financeiro).

### 11.4 Os modelos do dbt

```
models/
├── origem/                       (fontes declaradas: coleta, amostra, analise, tabela_preco)
├── preparacao/
│   ├── prep_coletas.sql          tipos, unidades, fuso horário
│   └── prep_analises.sql
├── intermediario/
│   └── int_amostras_validadas.sql   aplica RN01, RN03, RN04, RN05 (válida, motivo, contraprova)
└── oficial/
    ├── fct_qualidade_mensal.sql     RN06: médias por produtor e mês, só amostras válidas
    └── fct_volume_mensal.sql        RN07: litros coletados por produtor e mês
```

Cada modelo tem **descrição**, **dono** e **testes** no arquivo `schema.yml`, e o dbt gera o manifesto que o OpenMetadata lê para montar a linhagem automática.

### 11.5 Sequência: do coletor ao pagamento

```mermaid
sequenceDiagram
    autonumber
    participant C as Coletor do caminhão
    participant CA as coleta-api (Go)
    participant L as laboratorio-importador (Go)
    participant PG as PostgreSQL
    participant D as dbt + Soda
    participant P as pagamento (Go)
    participant OM as OpenMetadata

    C->>CA: POST /coletas (fazenda, tanque, volume, temperatura, amostra)
    CA->>CA: valida formato, amostra única, tanque conhecido
    CA->>PG: INSERT coleta, amostra
    Note over L: duas vezes por mês
    L->>L: valida o arquivo contra o contrato
    L->>PG: INSERT analise (com arquivo de origem)
    Note over D: fechamento do mês
    D->>PG: dbt build (modelos + testes)
    D->>PG: soda scan (regras)
    D-->>OM: resultados de testes e regras
    P->>PG: lê fct_qualidade_mensal e fct_volume_mensal
    P->>P: aplica a tabela de preço vigente
    P->>PG: INSERT pagamento, componentes, análises usadas
    P-->>OM: linhagem: fct_qualidade_mensal → pagamento
```

---

## 12. Qualidade de dados

### 12.1 As dimensões

| Dimensão | Pergunta | Regra no Ordenha |
|---|---|---|
| **Completude** | Tem tudo? | Toda coleta tem temperatura. Todo produtor ativo tem 2 análises válidas no mês |
| **Validade** | Está dentro das regras? | Temperatura de até 7 °C (RN01). Gordura entre 2% e 6% |
| **Exatidão** | Corresponde à realidade? | Volume dentro de ±40% da média da fazenda (RN02) |
| **Consistência** | Concorda entre fontes? | Soma dos volumes das coletas de uma rota igual ao volume descarregado na plataforma, com tolerância de 1% |
| **Unicidade** | Sem repetição? | Código de barras único |
| **Atualidade** | Chegou a tempo? | Análise em até 7 dias (RN04) |
| **Integridade** | As ligações existem? | Toda análise tem amostra, toda amostra tem coleta |

### 12.2 Onde cada regra roda

| Camada | Ferramenta | Regras | Se falhar |
|---|---|---|---|
| **Entrada** (na origem, P8) | Go | Formato, tipos, chaves, código de barras único, tanque conhecido | Recusa o registro (`422`) |
| **Transformação** | dbt (testes) | Unicidade, não nulos, integridade entre modelos | O fechamento para |
| **Negócio** | dbt (modelo `int_amostras_validadas`) | RN01, RN04, RN05 | Amostra marcada como inválida, com motivo |
| **Monitoramento** | Soda Core | Completude, exatidão, consistência, atualidade | Alerta ao curador. Bloqueia o pagamento se for crítica |

**Validade não apaga dado.** Uma amostra inválida não é recusada na entrada, porque o fato aconteceu: o caminhão colheu, o laboratório analisou. Ela é guardada e **marcada**. Recusar na entrada é só para dado **malformado**.

### 12.3 Regras no Soda (trecho)

```yaml
checks for coleta:
  - missing_count(temperatura_c) = 0:
      name: Toda coleta tem temperatura
  - invalid_count(temperatura_c) = 0:
      name: Temperatura dentro da faixa física do sensor
      valid min: -5
      valid max: 40

checks for int_amostras_validadas:
  - failed rows:
      name: Amostras inválidas do mês (para o curador)
      fail query: |
        select codigo_barras, motivo_invalida
        from int_amostras_validadas
        where not valida and date_trunc('month', colhida_em) = date_trunc('month', current_date)
      warn: when > 0

checks for fct_qualidade_mensal:
  - row_count same as produtores_ativos_do_mes:
      name: Todo produtor ativo tem qualidade do mês
  - invalid_count(gordura_media) = 0:
      name: Gordura média plausível
      valid min: 2
      valid max: 6
```

Cada regra é ligada, no catálogo, à tabela e ao **dono** do dado. O painel de qualidade mostra, por dimensão, a porcentagem de regras aprovadas.

### 12.4 Validação na entrada em Go (trecho)

```go
type NovaColeta struct {
    FazendaID     int             `json:"fazendaId"`
    TanqueID      int             `json:"tanqueId"`
    Instante      time.Time       `json:"instante"`
    VolumeLitros  decimal.Decimal `json:"volumeLitros"`
    TemperaturaC  decimal.Decimal `json:"temperaturaC"`
    CodigoAmostra string          `json:"codigoAmostra"`
}

// Validar recusa só dado malformado. Temperatura acima de 7 °C é aceita:
// a amostra será marcada como inválida pelo modelo do dbt (RN01), e o fato fica registrado.
func (c NovaColeta) Validar(agora time.Time) []ErroCampo {
    var erros []ErroCampo
    if c.VolumeLitros.LessThanOrEqual(decimal.Zero) {
        erros = append(erros, ErroCampo{"volumeLitros", "deve ser maior que zero"})
    }
    if c.Instante.After(agora.Add(5 * time.Minute)) {
        erros = append(erros, ErroCampo{"instante", "no futuro"})
    }
    if !codigoBarrasValido(c.CodigoAmostra) {
        erros = append(erros, ErroCampo{"codigoAmostra", "dígito verificador inválido"})
    }
    return erros
}
```

Valores em dinheiro e medidas usam `decimal.Decimal` (biblioteca `shopspring/decimal`, MIT), e nunca `float64`, para não haver erro de arredondamento no pagamento.

---

## 13. Linhagem

### 13.1 Dois níveis

| Nível | Responde | Como |
|---|---|---|
| **Linhagem de tabelas e colunas** | "O pagamento usa quais tabelas e colunas?" | OpenMetadata: automática para os modelos do dbt. O serviço `pagamento` registra a etapa dele pela API do OpenMetadata |
| **Linhagem de registros** | "Este pagamento usou quais análises?" | `PAGAMENTO_ANALISE` e a memória de cálculo |

O primeiro nível explica **o processo**. O segundo explica **o caso**. A contestação precisa dos dois.

### 13.2 A linhagem do pagamento

```mermaid
flowchart LR
    c[("coleta")] --> pc["prep_coletas"]
    a[("amostra")] --> iav["int_amostras_validadas"]
    an[("analise")] --> pa["prep_analises"] --> iav
    pc --> iav
    pc --> fvm["fct_volume_mensal"]
    iav --> fqm["fct_qualidade_mensal"]
    tp[("tabela_preco")] --> pag["pagamento (Go)"]
    fqm --> pag
    fvm --> pag
    pag --> pcomp[("pagamento_componente")]
    pag --> pana[("pagamento_analise")]
    pag --> erp["arquivo para o ERP"]
```

### 13.3 Registro da linhagem pelo serviço em Go

Depois de cada fechamento, o serviço `pagamento` chama a API do OpenMetadata para declarar as arestas da etapa dele (as do dbt já vêm do manifesto):

```go
func (r *RegistroLinhagem) RegistrarFechamento(ctx context.Context) error {
    arestas := []Aresta{
        {De: "ordenha.analitico.fct_qualidade_mensal", Para: "ordenha.operacional.pagamento"},
        {De: "ordenha.analitico.fct_volume_mensal",    Para: "ordenha.operacional.pagamento"},
        {De: "ordenha.operacional.tabela_preco",       Para: "ordenha.operacional.pagamento"},
    }
    for _, a := range arestas {
        if err := r.om.AdicionarLinhagem(ctx, a, "Cálculo do pagamento mensal (serviço pagamento, Go)"); err != nil {
            return fmt.Errorf("linhagem %s -> %s: %w", a.De, a.Para, err)
        }
    }
    return nil
}
```

---

## 14. Metadados e catálogo

### 14.1 Os tipos de metadado

| Tipo | Exemplo | Origem |
|---|---|---|
| **Técnico** | Tabela `analise`, coluna `cbt_mil`, tipo `int` | Lido do PostgreSQL |
| **De negócio** | "CBT: contagem bacteriana total em milhares de UFC por mL. Indica higiene e resfriamento" | Escrito pelo curador |
| **Operacional** | Última carga às 06:10, 4.812 linhas, regras aprovadas 97% | dbt, Soda |
| **De governança** | Dono: Gerente de Qualidade. Classificação: interno | Catálogo |

### 14.2 O que o catálogo mostra

Para cada tabela e coluna: descrição, **dono**, **termo do glossário**, classificação (público, interno, confidencial, pessoal), linhagem, resultados de qualidade e quem consulta. Para os curadores, o catálogo também é onde se **discute** uma mudança de definição (conversas e tarefas por item).

| Classificação | Exemplos | Quem vê |
|---|---|---|
| Pública | Tabela de preço vigente | Todos, inclusive produtores |
| Interna | Análises, coletas, indicadores | Funcionários das áreas |
| Confidencial | Pagamentos | Financeiro e o próprio produtor |
| **Pessoal sensível** | CPF, conta bancária | Só o serviço de pagamento e o Financeiro, com registro de acesso |

---

## 15. Atributos de qualidade

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman), aplicado a dados:

**Rastreabilidade: contestação**

| Parte | Valor |
|---|---|
| Fonte | Produtor |
| Estímulo | Contesta o pagamento de março |
| Artefato | Pagamento, linhagem, memória de cálculo |
| Ambiente | Mês fechado |
| Resposta | Analista vê as análises usadas, as regras aplicadas e a linhagem |
| Medida | Resposta em até 1 dia útil (antes: 9 dias) |

**Corretude: amostra inválida**

| Parte | Valor |
|---|---|
| Fonte | Coletor |
| Estímulo | Coleta com tanque a 9 °C |
| Artefato | `int_amostras_validadas` |
| Ambiente | Operação normal |
| Resposta | Amostra marcada como inválida, contraprova exigida |
| Medida | Zero amostras inválidas no pagamento |

**Consistência: definição única**

| Parte | Valor |
|---|---|
| Fonte | Qualquer área |
| Estímulo | Pergunta "qual a qualidade do produtor X em março?" |
| Artefato | `fct_qualidade_mensal` |
| Ambiente | Qualquer momento |
| Resposta | O mesmo número para todos |
| Medida | Zero planilhas com cálculo próprio de qualidade usadas no pagamento ou nos indicadores |

**Privacidade**

| Parte | Valor |
|---|---|
| Fonte | Funcionário sem papel financeiro |
| Estímulo | Tenta ver a conta bancária de um produtor |
| Artefato | Banco e catálogo |
| Ambiente | Produção |
| Resposta | Acesso negado e registrado |
| Medida | 100% dos acessos a dados pessoais sensíveis registrados |

---

## 16. ADRs

### ADR-D01-01: definições, donos e regras no catálogo

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Quatro versões da mesma métrica, nenhum dono declarado, regras em planilhas. |
| **Decisão** | OpenMetadata como fonte oficial de glossário, donos, classificações e linhagem. Cálculos oficiais só nos modelos do dbt marcados como `oficial`. |
| **Alternativas** | **DataHub** (Apache 2.0): equivalente e também gratuito. Ficou o OpenMetadata pela interface de glossário com tarefas e pela integração com dbt e Soda sem extensões. **Apache Atlas**: mais antigo e ligado ao ecossistema Hadoop. **Planilha de dicionário de dados**: sem linhagem nem ligação com as tabelas. **Catálogos comerciais** (Collibra, Alation): pagos, descartados pela regra da série. |
| **Consequências** | (+) Um lugar para "o que é, de quem é, de onde vem". (−) Mais um sistema para operar, e pesado (precisa de OpenSearch). Exige disciplina dos curadores. |

### ADR-D01-02: transformações em dbt, entrada e pagamento em Go

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Transformações de consolidação são naturalmente SQL. Entrada de dados e cálculo de pagamento têm lógica, API e testes unitários. O time escolheu **Go** para os serviços. |
| **Decisão** | dbt Core (Apache 2.0) para preparar, validar e consolidar. Go para `coleta-api`, `laboratorio-importador` e `pagamento`. |
| **Por que Go** | Binário único e imagem mínima (distroless), partida instantânea, baixo consumo de memória, concorrência simples para a importação de arquivos grandes, tipagem estática. Bibliotecas maduras e com licenças permissivas: `chi` (rotas), `pgx` (PostgreSQL), `sqlc` (SQL tipado), `golang-migrate`, `shopspring/decimal`. |
| **Alternativas** | **Tudo em Go**, sem dbt: perde a linhagem automática e a documentação dos modelos. **Tudo em dbt**, inclusive o pagamento: a memória de cálculo e a API de contestação ficariam forçadas em SQL. **Java (como no Módulo 02)**: atenderia igualmente. A troca por Go foi uma escolha do time para este projeto. |
| **Consequências** | (+) Cada ferramenta no que faz melhor. (−) Duas linguagens (SQL e Go). A linhagem da etapa em Go é registrada pelo próprio serviço. |

### ADR-D01-03: validade calculada, dados de origem imutáveis

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Coletas, amostras e análises nunca são alteradas ou apagadas. Validade, motivos e contraprovas são **calculados** em modelos. Pagamentos são **versionados**. |
| **Por quê** | Prova em contestações e auditorias. Uma regra corrigida pode ser reaplicada ao histórico. |
| **Consequências** | (+) Auditoria completa. (−) Mais armazenamento (pequeno neste volume). |

### ADR-D01-04: ferramentas

| Campo | Conteúdo |
|---|---|
| **Decisão** | PostgreSQL, dbt Core, Soda Core, OpenMetadata, OpenSearch (busca do OpenMetadata). |
| **Descartadas pela regra de licença** | **dbt Cloud** e **Soda Cloud** (versões pagas: as versões Core bastam). **Elasticsearch** como busca do catálogo (o OpenMetadata aceita OpenSearch, Apache 2.0). Catálogos comerciais. |

---

## 17. Estrutura do repositório (Go)

```
ordenha/
├── docker-compose.yml
├── go.work                              (workspace com os três módulos Go)
├── servicos/
│   ├── coleta-api/
│   │   ├── cmd/coleta-api/main.go
│   │   ├── internal/
│   │   │   ├── coleta/                  domínio: NovaColeta, Validar, regras de entrada
│   │   │   ├── http/                    rotas (chi), Problem Details (RFC 9457)
│   │   │   └── armazenamento/           consultas geradas pelo sqlc (pgx)
│   │   └── go.mod
│   ├── laboratorio-importador/
│   │   ├── cmd/laboratorio-importador/main.go
│   │   ├── internal/
│   │   │   ├── contrato/                colunas e tipos esperados do arquivo do laboratório
│   │   │   ├── leitor/                  leitura em fluxo (encoding/csv), sem carregar tudo na memória
│   │   │   └── armazenamento/           COPY em lote (pgx.CopyFrom)
│   │   └── go.mod
│   └── pagamento/
│       ├── cmd/pagamento/main.go        API (extrato, contestação) e subcomando "fechar"
│       ├── internal/
│       │   ├── preco/                   tabela de preço por vigência, componentes, memória de cálculo
│       │   ├── fechamento/              lê os modelos oficiais, calcula, grava versão
│       │   ├── contestacao/
│       │   ├── linhagem/                cliente da API do OpenMetadata
│       │   └── armazenamento/
│       └── go.mod
├── banco/
│   └── migracoes/                       golang-migrate: esquemas operacional e analítico
├── dbt/
│   ├── dbt_project.yml
│   ├── models/                          origem, preparacao, intermediario, oficial (seção 11.4)
│   └── models/**/schema.yml             descrições, donos, testes
├── qualidade/
│   └── soda/                            configuração e regras (seção 12.3)
├── catalogo/
│   ├── glossario.yaml                   termos, donos e definições (carregados no OpenMetadata)
│   └── ingestao/                        conectores: PostgreSQL, dbt, Soda
└── docker/
    ├── Dockerfile.go
    └── Dockerfile.dbt
```

**Regras de dependência (verificadas no build):** os pacotes de domínio (`coleta`, `preco`) não importam `http` nem `armazenamento`. Um teste com `go list -deps` falha se isso mudar.

---

## 18. Ciclos de vida

### 18.1 Amostra

```mermaid
stateDiagram-v2
    [*] --> COLHIDA: coleta registrada
    COLHIDA --> INVALIDA: tanque acima de 7 °C (RN01)
    COLHIDA --> EM_ANALISE: enviada ao laboratório
    EM_ANALISE --> ANALISADA: resultado em até 7 dias
    EM_ANALISE --> INVALIDA: resultado após 7 dias (RN04)
    ANALISADA --> VALIDA: passa em todas as regras
    INVALIDA --> SUBSTITUIDA: contraprova colhida na coleta seguinte
    VALIDA --> [*]
    SUBSTITUIDA --> [*]
```

O estado é **calculado** pelo modelo `int_amostras_validadas`, e não gravado na tabela de origem (ADR-D01-03).

### 18.2 Pagamento

```mermaid
stateDiagram-v2
    [*] --> CALCULADO: fechamento do mês
    CALCULADO --> BLOQUEADO: regra crítica de qualidade falhou
    BLOQUEADO --> CALCULADO: curador resolve e o fechamento roda de novo
    CALCULADO --> APROVADO: analista financeiro aprova
    APROVADO --> ENVIADO: arquivo para o ERP
    ENVIADO --> CONTESTADO: produtor contesta
    CONTESTADO --> ENVIADO: contestação improcedente
    CONTESTADO --> RECALCULADO: procedente (nova versão do cálculo)
    RECALCULADO --> ENVIADO: diferença enviada no mês seguinte
```

### 18.3 Contestação

```mermaid
stateDiagram-v2
    [*] --> ABERTA
    ABERTA --> EM_ANALISE: analista assume
    EM_ANALISE --> PROCEDENTE: erro confirmado
    EM_ANALISE --> IMPROCEDENTE: cálculo confirmado
    PROCEDENTE --> RESPONDIDA: nova versão do pagamento
    IMPROCEDENTE --> RESPONDIDA: resposta com a memória de cálculo
    RESPONDIDA --> [*]
```

---

## 19. Exemplo completo: a contestação do Seu Geraldo

> Fazenda, produtor e tabela de preço são **fictícios**.

### 19.1 O produtor

**Seu Geraldo** tem uma fazenda em Carmo de Minas, com um tanque de 2.000 litros. Em **março de 2027**, entregou **420 litros por dia**, todos os 31 dias: **13.020 litros coletados**.

### 19.2 As amostras de março

| Amostra | Colhida | Temperatura do tanque | Gordura | Proteína | CCS (mil/mL) | CBT (mil UFC/mL) |
|---|---|---|---|---|---|---|
| A-0305 | 05/03 | 4,1 °C | 3,72% | 3,25% | 310 | 45 |
| A-0319 | 19/03 (sexta) | **9,0 °C** | 3,68% | 3,21% | 290 | **380** |
| A-0322 (contraprova de A-0319) | 22/03 | 3,8 °C | 3,70% | 3,22% | 300 | 60 |

No dia 19, o resfriador do tanque teve uma falha na madrugada, e o leite estava a 9 °C quando o caminhão chegou. A bactéria se multiplica com o leite quente, e a CBT daquela amostra deu 380.

### 19.3 O pagamento como era calculado antes do Ordenha

A planilha do Financeiro usou as duas análises da quinzena (A-0305 e A-0319), sem saber da temperatura, que ficava em outra planilha, da Captação:

| Componente | Medida | Faixa | Por litro |
|---|---|---|---|
| Base | | | R$ 2,40 |
| Gordura | (3,72 + 3,68) ÷ 2 = 3,70% | 2 décimos acima de 3,50 | +R$ 0,04 |
| Proteína | (3,25 + 3,21) ÷ 2 = 3,23% | 1 décimo inteiro acima de 3,10 | +R$ 0,03 |
| CCS | √(310 × 290) ≈ 299,8 | 201 a 400 | +R$ 0,02 |
| CBT | √(45 × 380) ≈ 130,8 | 101 a 300 | R$ 0,00 |
| **Preço do litro** | | | **R$ 2,49** |
| **Pagamento** | 13.020 × 2,49 | | **R$ 32.419,80** |

Seu Geraldo contestou: "Minha CBT sempre fica abaixo de 100. Perdi o bônus por causa de um dia em que o resfriador quebrou, e o caminhão levou o leite assim mesmo."

### 19.4 Com o Ordenha

**A regra de qualidade (RN01)** marca a amostra A-0319 como **inválida**: "temperatura do tanque 9,0 °C na coleta, acima de 7 °C". A contraprova A-0322 entra no lugar (RN05).

| Componente | Medida | Faixa | Por litro |
|---|---|---|---|
| Base | | | R$ 2,40 |
| Gordura | (3,72 + 3,70) ÷ 2 = 3,71% | 2 décimos inteiros acima | +R$ 0,04 |
| Proteína | (3,25 + 3,22) ÷ 2 = 3,235% | 1 décimo inteiro acima | +R$ 0,03 |
| CCS | √(310 × 300) ≈ 305,0 | 201 a 400 | +R$ 0,02 |
| CBT | √(45 × 60) ≈ 52,0 | até 100 | **+R$ 0,03** |
| **Preço do litro** | | | **R$ 2,52** |
| **Pagamento** | 13.020 × 2,52 | | **R$ 32.810,40** |

**Diferença: R$ 390,60** (13.020 litros × R$ 0,03 do bônus de CBT).

### 19.5 A contestação no Ordenha (abril de 2027)

Suponha que a contestação aconteça no primeiro mês do Ordenha, quando o pagamento de março ainda tinha sido feito pela planilha e importado como versão 1.

| Quando | O que acontece |
|---|---|
| 12/04, 08:15 | Seu Geraldo abre a contestação pelo extrato |
| 12/04, 09:00 | A analista financeira abre o pagamento de março. A **memória de cálculo** mostra as análises usadas (A-0305 e A-0319) e cada componente |
| 12/04, 09:05 | Pela **linhagem** no OpenMetadata, ela segue de `pagamento` para `fct_qualidade_mensal` e para `int_amostras_validadas`: a A-0319 está marcada como inválida, com o motivo, e a A-0322 existe como contraprova. O cálculo importado da planilha não tinha aplicado a regra |
| 12/04, 09:20 | Contestação **procedente**. O fechamento roda de novo e cria a **versão 2** do cálculo de março: R$ 32.810,40 |
| 12/04, 09:25 | Resposta ao produtor com a memória de cálculo das duas versões. Os R$ 390,60 entram no pagamento de abril |

**Tempo de resposta: cerca de 1 hora**, contra os 9 dias da média anterior. As duas versões continuam guardadas (ADR-D01-03): a auditoria vê o que foi pago, o que foi corrigido e por quê.

### 19.6 O que a cooperativa aprendeu com o caso

O curador de Qualidade levou o caso ao Gerente de Qualidade (o **dono**). Duas decisões, registradas no catálogo:

1. A regra RN01 entra no coletor do caminhão: com o tanque acima de 7 °C, o coletor avisa o motorista na hora para colher a contraprova na próxima coleta, sem esperar o fechamento.
2. Um novo indicador, "coletas acima de 7 °C por rota", entra no painel da assistência técnica: falha de resfriador é problema de manutenção que a cooperativa pode ajudar a resolver.

São dois exemplos dos princípios em ação: **dado registrado na origem** (P8) e **dado acessível a quem precisa** (P7).

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| Dados bancários e CPF | Conta bancária cifrada no banco (chave fora do banco). CPF guardado como *hash* para buscas. Classificados como "pessoal sensível" no catálogo |
| Acesso indevido | Papéis no PostgreSQL por área. O serviço `pagamento` é o único com acesso à conta bancária, e cada leitura é registrada |
| Planilhas por e-mail | Proibidas para dados pessoais. O arquivo para o ERP é gerado pelo serviço e enviado por canal controlado |
| Produtor vendo dados de outro | O extrato só mostra os dados do produtor autenticado |
| Catálogo expondo dado sensível | O OpenMetadata guarda **metadados**, e não os dados. Amostras de dados (*sample data*) desligadas para tabelas pessoais |
| Retenção | Coletas e análises: 5 anos (exigência fiscal e sanitária, a confirmar). Dados bancários: enquanto o produtor for ativo, mais o prazo legal |

---

## 21. Estratégia de testes

### 21.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário (Go) | `Validar`, cálculo de preço, médias, faixas | `go test` com tabelas de casos (*table-driven tests*) |
| Integração (Go) | Repositórios, COPY do importador | `testcontainers-go` com PostgreSQL |
| Modelos (dbt) | Testes de esquema e de dados | `dbt build` |
| Regras de qualidade | Soda | `soda scan` contra dados de teste |
| Contrato do arquivo do laboratório | Importador | Arquivos de exemplo válidos e inválidos |
| Ponta a ponta | Do coletor ao pagamento | Compose com dados de exemplo |
| Dependências (Go) | Domínio sem `http` e `armazenamento` | Teste com `go list -deps` |

### 21.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Coleta com volume zero | `422`, campo `volumeLitros` |
| T02 | Coleta com tanque a 9 °C | aceita (fato registrado) |
| T03 | Amostra de coleta a 9 °C | `int_amostras_validadas.valida = false`, motivo de temperatura |
| T04 | Análise 8 dias depois da coleta | inválida (RN04) |
| T05 | Código de barras repetido | `409` |
| T06 | Arquivo do laboratório com coluna a menos | importação recusada, nenhuma linha gravada |
| T07 | Média geométrica de CBT 45 e 60 | 51,96 |
| T08 | Gordura 3,71% | +R$ 0,04 (2 décimos inteiros) |
| T09 | Proteína 3,235% | +R$ 0,03 |
| T10 | CBT 130,8 | faixa 101 a 300, R$ 0,00 |
| T11 | Exemplo do Seu Geraldo com a contraprova | R$ 2,52 por litro, R$ 32.810,40 |
| T12 | Exemplo com a amostra inválida (cálculo antigo) | R$ 2,49 por litro, R$ 32.419,80 |
| T13 | Recálculo de março | versão 2 criada, versão 1 mantida |
| T14 | Produtor ativo sem análise válida no mês | regra crítica do Soda falha, pagamento bloqueado |
| T15 | Linhagem no OpenMetadata | `pagamento` liga a `fct_qualidade_mensal`, `fct_volume_mensal` e `tabela_preco` |
| T16 | Usuário da Captação lendo conta bancária | negado |

---

## 22. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

O catálogo (OpenMetadata) é pesado: fica no perfil `catalogo` e precisa de cerca de **6 GB de RAM** a mais.

```bash
docker compose --profile catalogo up --build
```

### 22.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `postgres` | `postgres:16-alpine` | não | Dados operacionais e analíticos |
| `migracoes` | `migrate/migrate:v4.18.1` | — | Cria os esquemas e termina |
| `coleta-api` | build local (Go) | **8080** | Coletas |
| `pagamento` | build local (Go) | **8081** | Extrato, contestação, fechamento |
| `laboratorio-importador` | build local (Go) | — | Roda sob demanda (`docker compose run`) |
| `dbt` | build local (`Dockerfile.dbt`) | — | Roda sob demanda |
| `carga-exemplos` | `postgres:16-alpine` | — | Carrega as coletas fictícias de março (sob demanda) |
| `soda` | build local | — | Roda sob demanda |
| `om-db` (perfil `catalogo`) | `postgres:16-alpine` | não | Banco do OpenMetadata |
| `opensearch` (perfil `catalogo`) | `opensearchproject/opensearch:2.18.0` | não | Busca do catálogo |
| `om-migracao` (perfil `catalogo`) | `docker.getcollate.io/openmetadata/server:${OM_VERSAO}` | — | Prepara o banco do OpenMetadata |
| `openmetadata` (perfil `catalogo`) | `docker.getcollate.io/openmetadata/server:${OM_VERSAO}` | **8585** (só `127.0.0.1`) | Catálogo |
| `om-ingestao` (perfil `catalogo`) | `docker.getcollate.io/openmetadata/ingestion:${OM_VERSAO}` | não | Conectores (PostgreSQL, dbt, Soda) |

### 22.2 `docker-compose.yml`

```yaml
name: ordenha

x-go: &go
  restart: unless-stopped
  networks: [dados]
  depends_on:
    migracoes: { condition: service_completed_successfully }
  healthcheck:
    test: ["CMD", "/app", "saude"]
    interval: 10s
    timeout: 3s
    retries: 10
    start_period: 5s

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: ordenha
      POSTGRES_USER: ${DB_ADMIN}
      POSTGRES_PASSWORD: ${DB_ADMIN_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_ADMIN} -d ordenha"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [dados]

  migracoes:
    image: migrate/migrate:v4.18.1
    command: ["-path", "/migracoes", "-database", "postgres://${DB_ADMIN}:${DB_ADMIN_PASSWORD}@postgres:5432/ordenha?sslmode=disable", "up"]
    volumes:
      - ./banco/migracoes:/migracoes:ro
    depends_on:
      postgres: { condition: service_healthy }
    restart: "no"
    networks: [dados]

  coleta-api:
    <<: *go
    build: { context: ., dockerfile: docker/Dockerfile.go, args: { SERVICO: coleta-api } }
    environment:
      DATABASE_URL: postgres://coleta:${COLETA_DB_PASSWORD}@postgres:5432/ordenha?sslmode=disable
      PORTA: "8080"
    ports:
      - "8080:8080"

  pagamento:
    <<: *go
    build: { context: ., dockerfile: docker/Dockerfile.go, args: { SERVICO: pagamento } }
    environment:
      DATABASE_URL: postgres://pagamento:${PAGAMENTO_DB_PASSWORD}@postgres:5432/ordenha?sslmode=disable
      PORTA: "8080"
      CHAVE_CIFRA_CONTA: ${CHAVE_CIFRA_CONTA}
      OPENMETADATA_URL: ${OPENMETADATA_URL}
      OPENMETADATA_TOKEN: ${OPENMETADATA_TOKEN}
    ports:
      - "8081:8080"

  laboratorio-importador:
    build: { context: ., dockerfile: docker/Dockerfile.go, args: { SERVICO: laboratorio-importador } }
    profiles: [tarefas]
    environment:
      DATABASE_URL: postgres://laboratorio:${LABORATORIO_DB_PASSWORD}@postgres:5432/ordenha?sslmode=disable
    volumes:
      - ./exemplos/laboratorio:/entrada:ro
    depends_on:
      migracoes: { condition: service_completed_successfully }
    networks: [dados]

  dbt:
    build: { context: ., dockerfile: docker/Dockerfile.dbt }
    profiles: [tarefas]
    environment:
      DBT_HOST: postgres
      DBT_USER: transformacao
      DBT_PASSWORD: ${TRANSFORMACAO_DB_PASSWORD}
    volumes:
      - ./dbt:/dbt
    depends_on:
      migracoes: { condition: service_completed_successfully }
    networks: [dados]

  soda:
    build: { context: ./qualidade/soda }
    profiles: [tarefas]
    environment:
      SODA_HOST: postgres
      SODA_USER: qualidade
      SODA_PASSWORD: ${QUALIDADE_DB_PASSWORD}
    depends_on:
      migracoes: { condition: service_completed_successfully }
    networks: [dados]

  carga-exemplos:
    image: postgres:16-alpine
    profiles: [tarefas]
    command: ["psql", "-v", "ON_ERROR_STOP=1", "-f", "/exemplos/coletas-2027-03.sql"]
    environment:
      PGHOST: postgres
      PGDATABASE: ordenha
      PGUSER: coleta
      PGPASSWORD: ${COLETA_DB_PASSWORD}
    volumes:
      - ./exemplos:/exemplos:ro
    depends_on:
      migracoes: { condition: service_completed_successfully }
    networks: [dados]

  # ---------- catálogo (opcional) ----------
  om-db:
    image: postgres:16-alpine
    profiles: [catalogo]
    environment:
      POSTGRES_DB: openmetadata_db
      POSTGRES_USER: openmetadata
      POSTGRES_PASSWORD: ${OM_DB_PASSWORD}
    volumes:
      - om-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U openmetadata -d openmetadata_db"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [dados]

  opensearch:
    image: opensearchproject/opensearch:2.18.0
    profiles: [catalogo]
    environment:
      discovery.type: single-node
      DISABLE_SECURITY_PLUGIN: "true"
      DISABLE_INSTALL_DEMO_CONFIG: "true"
      OPENSEARCH_JAVA_OPTS: -Xms1g -Xmx1g
    volumes:
      - opensearch-dados:/usr/share/opensearch/data
    healthcheck:
      test: ["CMD-SHELL", "curl -fs http://localhost:9200/_cluster/health | grep -qE '\"status\":\"(green|yellow)\"'"]
      interval: 10s
      timeout: 5s
      retries: 30
    networks: [dados]

  om-migracao:
    image: docker.getcollate.io/openmetadata/server:${OM_VERSAO}
    profiles: [catalogo]
    command: ["./bootstrap/openmetadata-ops.sh", "migrate"]
    environment: &om-ambiente
      DB_DRIVER_CLASS: org.postgresql.Driver
      DB_SCHEME: postgresql
      DB_HOST: om-db
      DB_PORT: "5432"
      DB_USER: openmetadata
      DB_USER_PASSWORD: ${OM_DB_PASSWORD}
      OM_DATABASE: openmetadata_db
      SEARCH_TYPE: opensearch
      ELASTICSEARCH_HOST: opensearch
      ELASTICSEARCH_PORT: "9200"
      ELASTICSEARCH_SCHEME: http
    depends_on:
      om-db: { condition: service_healthy }
      opensearch: { condition: service_healthy }
    restart: "no"
    networks: [dados]

  openmetadata:
    image: docker.getcollate.io/openmetadata/server:${OM_VERSAO}
    profiles: [catalogo]
    environment:
      <<: *om-ambiente
      PIPELINE_SERVICE_CLIENT_ENDPOINT: http://om-ingestao:8080
    ports:
      - "127.0.0.1:8585:8585"
    depends_on:
      om-migracao: { condition: service_completed_successfully }
    healthcheck:
      test: ["CMD-SHELL", "wget -qO- http://localhost:8586/healthcheck || exit 1"]
      interval: 15s
      timeout: 5s
      retries: 30
    networks: [dados]

  om-ingestao:
    image: docker.getcollate.io/openmetadata/ingestion:${OM_VERSAO}
    profiles: [catalogo]
    environment:
      AIRFLOW__API__AUTH_BACKENDS: airflow.api.auth.backend.basic_auth
      DB_HOST: om-db
      DB_PORT: "5432"
      AIRFLOW_DB: openmetadata_db
      DB_USER: openmetadata
      DB_PASSWORD: ${OM_DB_PASSWORD}
      DB_SCHEME: postgresql+psycopg2
    volumes:
      - ./catalogo/ingestao:/opt/ordenha/ingestao:ro
      - ./dbt/target:/opt/ordenha/dbt-target:ro
    depends_on:
      openmetadata: { condition: service_healthy }
    networks: [dados]

volumes:
  pg-dados:
  om-dados:
  opensearch-dados:

networks:
  dados:
```

A versão do OpenMetadata (`OM_VERSAO`) e as variáveis de ambiente dele devem ser conferidas na documentação da versão escolhida, porque mudam entre versões.

### 22.3 `docker/Dockerfile.go`

```dockerfile
FROM golang:1.23-alpine AS build
ARG SERVICO
WORKDIR /src
COPY go.work go.work.sum ./
COPY servicos/ servicos/
RUN cd servicos/${SERVICO} \
 && CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/app ./cmd/${SERVICO}

FROM gcr.io/distroless/static-debian12:nonroot
COPY --from=build /out/app /app
USER nonroot
EXPOSE 8080
ENTRYPOINT ["/app"]
```

A imagem final tem **só o binário** (cerca de 15 MB), sem *shell* e sem usuário *root*. Como a imagem não tem `wget` nem `curl`, a verificação de saúde do Compose usa o próprio binário: `/app saude` faz uma requisição a `localhost` e sai com código 0 ou 1.

### 22.4 `docker/Dockerfile.dbt`

```dockerfile
FROM python:3.12-slim
RUN pip install --no-cache-dir dbt-postgres==1.8.2 \
 && useradd -m dbt
USER dbt
WORKDIR /dbt
ENTRYPOINT ["dbt"]
CMD ["build", "--profiles-dir", "/dbt"]
```

### 22.5 `.env.exemplo`

```dotenv
DB_ADMIN=ordenha
DB_ADMIN_PASSWORD=troque-esta-senha
COLETA_DB_PASSWORD=troque-esta-senha
LABORATORIO_DB_PASSWORD=troque-esta-senha
TRANSFORMACAO_DB_PASSWORD=troque-esta-senha
QUALIDADE_DB_PASSWORD=troque-esta-senha
PAGAMENTO_DB_PASSWORD=troque-esta-senha
CHAVE_CIFRA_CONTA=gere-com-openssl-rand-base64-32
OM_VERSAO=1.5.11
OM_DB_PASSWORD=troque-esta-senha
OPENMETADATA_URL=http://openmetadata:8585/api
OPENMETADATA_TOKEN=gere-no-openmetadata-para-o-bot-de-ingestao
```

Os usuários do banco por serviço (`coleta`, `laboratorio`, `transformacao`, `qualidade`, `pagamento`) são criados pelas migrações, cada um só com as permissões de que precisa. O usuário `pagamento` é o único com acesso à coluna da conta bancária.

### 22.6 Roteiro de teste depois de subir

```bash
# 1. subir os serviços (sem o catálogo)
docker compose up -d --build

# 2. coletas de março do Seu Geraldo, incluindo a do dia 19 com o tanque a 9 °C
curl -s localhost:8080/coletas -H 'content-type: application/json' -d '{
  "fazendaId": 1042, "tanqueId": 1, "instante": "2027-03-19T06:40:00-03:00",
  "volumeLitros": "420", "temperaturaC": "9.0", "codigoAmostra": "A-0319"
}'
docker compose --profile tarefas run --rm carga-exemplos   # demais coletas e amostras de março (dados fictícios)

# 3. importar o arquivo do laboratório
docker compose --profile tarefas run --rm laboratorio-importador /entrada/rbql-2027-03.csv

# 4. transformar e verificar a qualidade
docker compose --profile tarefas run --rm dbt
docker compose --profile tarefas run --rm soda

# 5. fechar março e ver o extrato com a memória de cálculo
curl -s -X POST localhost:8081/fechamentos/2027-03
curl -s localhost:8081/produtores/1042/pagamentos/2027-03 | jq '.precoLitro, .valorBruto, .componentes, .analisesUsadas'
#   → 2.52, 32810.40, CBT ≈ 52,0 (+0,03), análises A-0305 e A-0322

# 6. catálogo, glossário e linhagem (opcional)
docker compose --profile catalogo up -d
#   abrir http://localhost:8585 e procurar "pagamento" → aba Linhagem
```

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Glossário, donos e classificações acordados | Documento assinado pelos donos |
| 2 | Migrações, usuários por serviço | Esquemas criados |
| 3 | `coleta-api` em Go | T01, T02, T05 verdes |
| 4 | `laboratorio-importador` em Go | T06 verde |
| 5 | Modelos do dbt com testes | T03, T04, T07 verdes |
| 6 | Regras do Soda | T14 verde |
| 7 | `pagamento` em Go: cálculo, versões, extrato | T08–T13 verdes |
| 8 | OpenMetadata: ingestão, glossário, linhagem | T15 verde |
| 9 | Acesso e cifragem | T16 verde |
| 10 | Exemplo completo | Seção 19 reproduzida |

---

## 24. Ponte para o Data Mesh

O Ordenha centralizou: **um time de dados** mantém os modelos, as regras e o catálogo para a cooperativa toda. Isso funciona bem neste tamanho. Mas já aparecem sinais de limite:

- a Captação quer publicar um indicador de rotas, e precisa pedir ao time de dados;
- a Assistência Técnica quer cruzar análises com visitas às fazendas, e o time de dados vira fila;
- os **donos** decidem as definições, mas quem **implementa** é sempre o time central.

O **Data Mesh** (dados/02) leva os princípios deste documento um passo adiante: em vez de um time central, cada **domínio** passa a ser dono **e** publicador dos seus dados como **produtos de dados**, sobre uma **plataforma comum de autoatendimento**, com **governança federada**. Os papéis, o glossário, as regras e a linhagem do Ordenha são exatamente a base que o Data Mesh pressupõe.

---

## 25. Glossário

| Termo | Significado |
|---|---|
| Arquitetura de dados | Decisões sobre quais dados existem, o que significam, onde ficam, como fluem, quem responde por eles e como são protegidos |
| DAMA-DMBOK | Corpo de conhecimento de gestão de dados da DAMA International |
| Dono do dado | Responsável de negócio pelo significado, acesso e qualidade de um dado |
| Curador (*steward*) | Mantém definições e regras de qualidade no dia a dia |
| Custodiante | Guarda e protege o dado tecnicamente |
| Glossário de negócio | Definições oficiais dos termos, com dono |
| Metadado | Dado sobre o dado: técnico, de negócio, operacional ou de governança |
| Catálogo de dados | Inventário pesquisável dos dados, com metadados, donos e linhagem |
| Linhagem | Caminho de um dado da origem ao uso |
| Dimensões de qualidade | Completude, validade, exatidão, consistência, unicidade, atualidade, integridade |
| Memória de cálculo | Registro de todos os valores e regras usados num cálculo |
| dbt | Ferramenta de transformação em SQL com testes, documentação e linhagem |
| RBQL | Rede Brasileira de Laboratórios de Controle da Qualidade do Leite |
| CCS | Contagem de células somáticas (saúde do úbere) |
| CBT | Contagem bacteriana total (higiene e resfriamento) |
| Contraprova | Nova amostra colhida porque a anterior foi inválida |
| Média geométrica | Raiz n-ésima do produto de n valores, usada para medidas que variam em ordens de grandeza |

---

## 26. Referências

**Bibliografia do Módulo 03 (Unidade 1)**

- WALLIS, Ian. *Data Strategy: From Definition to Execution*. BCS, 2021.
- STRENGHOLT, Piethein. *Data Management at Scale*, 2ª ed. O'Reilly, 2023 (princípios, governança, metadados, linhagem).
- DEHGHANI, Zhamak. *Data Mesh*. O'Reilly, 2022 (para a ponte com o dados/02).
- RYZKO, Dominik. *Modern Big Data Architectures*. Wiley, 2020.
- DAMA International. *DAMA-DMBOK: Data Management Body of Knowledge*, 2ª ed.
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).

**Documentação**

- dbt Core: https://docs.getdbt.com/
- Soda Core: https://docs.soda.io/soda-core/overview-main.html
- OpenMetadata: https://docs.open-metadata.org/
- Go: https://go.dev/doc/
- pgx: https://github.com/jackc/pgx
- sqlc: https://docs.sqlc.dev/
- chi: https://github.com/go-chi/chi
- golang-migrate: https://github.com/golang-migrate/migrate
- shopspring/decimal: https://github.com/shopspring/decimal
- testcontainers-go: https://golang.testcontainers.org/
- MAPA, Instruções Normativas 76 e 77/2018 (qualidade do leite): https://www.gov.br/agricultura/pt-br
- LGPD, Lei 13.709/2018: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm
