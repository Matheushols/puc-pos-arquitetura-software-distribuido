# Cuidar: a malha de dados de uma operadora de planos de saúde (Data Mesh)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 03 – Arquitetura de Gerenciamento de Dados · Unidade 1 – Conceitos de Data Mesh**
> Segundo documento da série do Módulo 03. O domínio segue as operadoras de planos de saúde de porte médio do mercado brasileiro: várias áreas com dados próprios, muitos consumidores e dados de saúde sensíveis. O nome "Cuidar", a operadora, os planos, as pessoas e os valores deste documento são fictícios.
> **Linguagem:** Go (plataforma de autoatendimento e *pipelines* dos domínios).
> **Tecnologias (todas gratuitas, de código aberto e locais):** Go 1.24, DuckDB, Parquet, SeaweedFS, Open Policy Agent (embutido no Go), contratos no padrão ODCS, PostgreSQL e Docker Compose.
> **Premissa de projeto:** roda num computador comum, com pouco tráfego. A arquitetura foi escolhida para **gastar o mínimo de memória e CPU**: menos de 1 GB de RAM para o ambiente inteiro (seção 22).

**Status:** implementado e verificado com Docker Compose (Docker Desktop no Windows). Os casos T01 a T15 passam: testes em Go com um SeaweedFS real, 26 testes das políticas em Rego e um roteiro de ponta a ponta que reproduz a seção 19 (sinistralidade de 82,0% e custo por vida de R$ 336,20). Parado, o ambiente usa menos de 200 MB. Como rodar está na seção 27, e as diferenças em relação à especificação, na 28.

> **Aviso regulatório:** os padrões da ANS (TISS) e as regras de dados de saúde aparecem de forma **simplificada e didática**. Uma implementação real precisa de validação com as áreas de regulação e de privacidade.

---

## English

**Cuidar** is a data mesh for a health insurance company. Each business area owns and publishes its data as products, with a contract, quality checks and service levels. A self-service command-line tool written in Go does the work, and governance rules are checked by code.

**Tech stack:** Go 1.24, DuckDB, Parquet, SeaweedFS (S3), Open Policy Agent (Rego), Open Data Contract Standard (ODCS), PostgreSQL, Docker Compose.

### Highlights

- **Policies as code:** publishing is refused when a product exposes identifiable health data.
- **Safe contract changes:** an incompatible change requires a new major version, and the tool lists the affected consumers.
- **Least-privilege access:** each area writes only to its own storage, and consumers can read only the versions they registered for.
- **Pseudonymized data** for analysis, with a separate key for each product.
- **Data catalog** with owners, measured quality, lineage and consumers.
- **Light footprint:** less than 200 MB of memory when idle.

The company and people are fictional, and the health sector rules are simplified.

### How to run

Requires Docker with 1 GB of free RAM.

```bash
cp .env.exemplo .env     # change the passwords and secrets
docker compose up -d --build --wait
```

The catalog is at `http://localhost:8090`, and the API documentation is at `http://localhost:8090/swagger-ui/`. Run the end-to-end test with `scripts/ponta-a-ponta.sh`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [O problema do time central](#2-o-problema-do-time-central)
3. [Atores e domínios](#3-atores-e-domínios)
4. [Escopo do MVP](#4-escopo-do-mvp)
5. [Requisitos funcionais](#5-requisitos-funcionais)
6. [Regras de negócio](#6-regras-de-negócio)
7. [Data Mesh: os quatro princípios](#7-data-mesh-os-quatro-princípios)
8. [Produtos de dados](#8-produtos-de-dados)
9. [Contratos de dados](#9-contratos-de-dados)
10. [A plataforma de autoatendimento](#10-a-plataforma-de-autoatendimento)
11. [Governança computacional federada](#11-governança-computacional-federada)
12. [Visão arquitetural da solução](#12-visão-arquitetural-da-solução)
13. [A mudança organizacional](#13-a-mudança-organizacional)
14. [Quando não usar Data Mesh](#14-quando-não-usar-data-mesh)
15. [Atributos de qualidade](#15-atributos-de-qualidade)
16. [ADRs](#16-adrs)
17. [Estrutura do repositório (Go)](#17-estrutura-do-repositório-go)
18. [Ciclos de vida](#18-ciclos-de-vida)
19. [Exemplo completo: a sinistralidade do plano Essencial](#19-exemplo-completo-a-sinistralidade-do-plano-essencial)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para a arquitetura de dados moderna](#24-ponte-para-a-arquitetura-de-dados-moderna)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 O negócio

A operadora **Cuidar** tem **600 mil beneficiários** em 14 planos. Por trás da carteirinha, o trabalho se divide entre áreas com dados muito diferentes:

| Área | O que faz | Dados que gera |
|---|---|---|
| **Beneficiários** | Vende, cadastra, controla carências | Cadastro, planos, entradas e saídas |
| **Rede credenciada** | Negocia com hospitais, clínicas e médicos | Prestadores, contratos, tabelas de preço |
| **Autorizações** | Aprova ou nega exames e procedimentos | Pedidos, pareceres, prazos |
| **Contas médicas** | Confere e paga o que os prestadores cobraram | Guias TISS, glosas, valores pagos |
| **Financeiro** | Fatura mensalidades | Faturas, pagamentos, inadimplência |

E muitos **consumidores** de dados:

| Consumidor | Precisa de |
|---|---|
| **Atuária** | Sinistralidade por plano, para calcular reajustes |
| **Prevenção** | Quem tem doença crônica, para programas de acompanhamento |
| **Regulação** | Relatórios obrigatórios à ANS |
| **Diretoria** | Indicadores de resultado |

### 1.2 A proposta

O **Cuidar** reorganiza os dados analíticos como uma **malha**: cada área passa a ser **dona e publicadora** dos seus dados como **produtos de dados**, com contrato, qualidade e dono. Um time de **plataforma** oferece as ferramentas para isso, e um **grupo de governança federada** define regras que são verificadas **por código**.

---

## 2. O problema do time central

### 2.1 Como está hoje

```mermaid
flowchart LR
    subgraph origem [Sistemas operacionais]
        s1[Beneficiários]
        s2[Rede]
        s3[Autorizações]
        s4[Contas médicas]
        s5[Financeiro]
    end
    tc["Time central de dados<br/>6 pessoas<br/>fila de 4 meses"]
    dw[("Data warehouse<br/>central")]
    subgraph cons [Consumidores]
        c1[Atuária]
        c2[Prevenção]
        c3[Regulação]
        c4[Diretoria]
    end
    s1 & s2 & s3 & s4 & s5 --> tc --> dw --> c1 & c2 & c3 & c4
```

| Sintoma | Causa |
|---|---|
| Fila de pedidos de 4 meses | Tudo passa pelas mesmas 6 pessoas |
| Relatórios quebram quando um sistema muda | Quem muda o sistema (a área) não sabe quem usa o dado. Quem mantém o *pipeline* (o time central) não sabe que o sistema mudou |
| A atuária e a diretoria discordam da sinistralidade | Cada uma pediu um relatório diferente ao time central, com regras diferentes |
| O time central não entende as regras de glosa | O conhecimento do dado está na área de Contas Médicas |

### 2.2 O diagnóstico

O time central é um **gargalo organizacional**, e não técnico. Contratar mais gente para ele adia o problema. Dehghani descreve exatamente esse cenário: a arquitetura centralizada separa **quem entende o dado** de **quem cuida dele**, e não escala com o número de fontes e de consumidores.

---

## 3. Atores e domínios

### 3.1 Domínios de dados

Seguindo a ideia de domínios do DDD (vista no Módulo 02, no Chave), os domínios de dados acompanham as **áreas de negócio**:

| Domínio | Time | Produtos de dados que publica |
|---|---|---|
| **Beneficiários** | Cadastro (3 pessoas + 1 engenheiro de dados) | `beneficiarios.vidas-mensais` |
| **Rede credenciada** | Rede (2 + 1 compartilhado) | `rede.prestadores` |
| **Autorizações** | Regulação médica | `autorizacoes.pedidos` |
| **Contas médicas** | Contas (4 + 1) | `contas.eventos-pagos`, `contas.despesa-assistencial-mensal` |
| **Financeiro** | Financeiro (3 + 1) | `financeiro.receita-mensal` |
| **Atuária** (consumidor e publicador) | Atuária | `atuaria.sinistralidade-por-plano` |
| **Prevenção** (consumidor e publicador) | Prevenção | `prevencao.cronicos-pseudonimizados` |

### 3.2 Papéis

| Papel | Responsabilidade |
|---|---|
| **Dono do produto de dados** | Decide o que o produto oferece, cuida da qualidade e do contrato, atende os consumidores. É alguém **da área** |
| **Engenheiro de dados do domínio** | Constrói e mantém o *pipeline* do produto com as ferramentas da plataforma |
| **Time de plataforma** | Mantém as ferramentas de autoatendimento. Não constrói produtos |
| **Grupo de governança federada** | Representantes dos domínios, da privacidade, da segurança e da plataforma. Define as regras globais |
| **Consumidor** | Usa produtos de dados conforme o contrato |

O antigo time central de 6 pessoas se dividiu: 2 formaram o **time de plataforma**, e 4 foram para os domínios de Contas, Beneficiários, Financeiro e Atuária como engenheiros de dados.

---

## 4. Escopo do MVP

### 4.1 Dentro do escopo

- 6 produtos de dados de 5 domínios, mais o produto da Atuária e o da Prevenção
- Contratos de dados no padrão **ODCS** (*Open Data Contract Standard*)
- Plataforma de autoatendimento em Go: a ferramenta de linha de comando `malha`
- Políticas de governança em Rego (OPA), verificadas na publicação
- Catálogo gerado a partir dos contratos
- Armazenamento compartilhado compatível com S3 (SeaweedFS), um *bucket* por domínio

### 4.2 Fora do escopo

| Item | Por quê |
|---|---|
| Camadas bruta, refinada e de consumo dentro de cada domínio | dados/03 (arquitetura moderna) |
| Motor de consulta distribuído (Trino) e formato de tabela (Iceberg) | Desnecessários para o volume e o tráfego deste ambiente. Entram como evolução (ADR-D02-02) |
| Catálogo com servidor próprio (DataHub, OpenMetadata) | Pesado para rodar local. O catálogo é gerado dos contratos (ADR-D02-03) |
| Envio real de arquivos à ANS | Outro sistema |

---

## 5. Requisitos funcionais

| ID | Requisito | Quem usa |
|---|---|---|
| RF01 | Criar um produto de dados a partir de um modelo, com contrato inicial | Engenheiro do domínio |
| RF02 | Validar o contrato (formato, campos obrigatórios, políticas) | Engenheiro, CI |
| RF03 | Verificar se uma mudança no contrato é compatível com a versão publicada | Engenheiro, CI |
| RF04 | Construir o produto (*pipeline* do domínio) | Domínio |
| RF05 | Medir a qualidade declarada no contrato antes de publicar | Plataforma |
| RF06 | Publicar uma nova versão do produto no armazenamento do domínio | Plataforma |
| RF07 | Registrar consumidores de cada produto | Consumidor |
| RF08 | Gerar o catálogo da malha | Plataforma |
| RF09 | Consultar produtos de vários domínios | Consumidor |

---

## 6. Regras de negócio

### Sinistralidade

- **RN01: definição.** Sinistralidade = despesas assistenciais ÷ receita de mensalidades, no mesmo período e plano.
- **RN02: despesa por data do atendimento.** A despesa é contada no mês **em que o atendimento aconteceu** (competência), e não no mês em que foi paga.
- **RN03: competência aberta.** Prestadores podem enviar contas até **90 dias** depois do atendimento. Um mês com menos de 90 dias é publicado como **competência aberta**, com o campo `completude_estimada`.
- **RN04: receita por competência.** A receita é a mensalidade **faturada** para o mês, e não a recebida.

### Dados de saúde

- **RN05: dado de saúde é sensível.** Diagnóstico (CID), procedimentos e resultados são dados pessoais sensíveis (LGPD, art. 11).
- **RN06: pseudonimização.** Um produto com dado de saúde **e** identificação de pessoa só pode ser publicado com o identificador **pseudonimizado** (*hash* com segredo próprio do produto).
- **RN07: agregação mínima.** Produtos agregados com dados de saúde não mostram grupos com menos de **10 pessoas**.

### Produtos de dados

- **RN08: todo produto tem dono, contrato e SLO.**
- **RN09: mudança incompatível exige nova versão maior.** Remover ou renomear um campo, ou mudar o tipo, exige uma versão maior (`v2`), publicada **ao lado** da anterior por pelo menos **60 dias**.
- **RN10: consumidores registrados são avisados** de toda mudança de versão.

---

## 7. Data Mesh: os quatro princípios

O **Data Mesh** foi proposto por Zhamak Dehghani (2019) como uma abordagem **sociotécnica** para dados analíticos em organizações grandes. Os quatro princípios só funcionam **juntos**:

```mermaid
flowchart TB
    p1["1. Propriedade por domínio<br/>quem entende o dado cuida dele"]
    p2["2. Dado como produto<br/>com dono, contrato, qualidade e SLO"]
    p3["3. Plataforma de autoatendimento<br/>para os domínios não reinventarem tudo"]
    p4["4. Governança computacional federada<br/>regras comuns, aplicadas por código"]
    p1 -->|"sem produto, vira silo"| p2
    p2 -->|"sem plataforma, cada domínio refaz o básico"| p3
    p3 -->|"sem governança, vira bagunça"| p4
    p4 -->|"sem domínios, volta a centralizar"| p1
```

### 7.1 Propriedade por domínio

A responsabilidade pelo dado **analítico** passa para o domínio que o gera. A área de Contas Médicas não entrega só o sistema de contas: entrega também os produtos de dados de despesa, porque é ela que sabe o que é uma glosa, quando uma conta está completa e o que significa cada campo da guia TISS.

| Antes | Depois |
|---|---|
| Domínio dono do sistema operacional, time central dono do dado analítico | Domínio dono dos dois |
| *Pipelines* organizados por tecnologia (ingestão, transformação, entrega) | *Pipelines* organizados por domínio |

### 7.2 Dado como produto

Um produto de dados tem as características que Dehghani resume em oito qualidades:

| Qualidade | O que significa | No Cuidar |
|---|---|---|
| **Descobrível** | Fácil de encontrar | Catálogo gerado dos contratos |
| **Endereçável** | Endereço estável e único | `s3://contas/despesa-assistencial-mensal/v1/` |
| **Compreensível** | Descrição, significado de cada campo, exemplos | Contrato ODCS com descrições |
| **Confiável** | Qualidade medida e SLO | Verificações de qualidade antes de publicar |
| **Nativamente acessível** | Na forma que o consumidor usa | Parquet, lido por DuckDB, Python, planilha |
| **Interoperável** | Mesmos identificadores e padrões entre produtos | `plano_id`, `competencia` com o mesmo formato em todos |
| **Valioso por si só** | Útil sem precisar de outros dados para fazer sentido | Cada produto tem o seu propósito descrito |
| **Seguro** | Acesso controlado, políticas aplicadas | Políticas do OPA, credencial por domínio |

### 7.3 Plataforma de autoatendimento

Se cada domínio tivesse de montar do zero armazenamento, formato, validação, publicação e catálogo, o custo seria enorme e os produtos não conversariam entre si. A **plataforma** oferece isso pronto, como **produto interno**, para que um engenheiro de domínio publique um produto sem pedir nada a ninguém (seção 10).

### 7.4 Governança computacional federada

**Federada:** as regras são decididas por um grupo com representantes dos domínios, e não por um comitê central distante. **Computacional:** as regras são **código** que a plataforma executa automaticamente, e não um documento que alguém precisa lembrar de seguir (seção 11).

---

## 8. Produtos de dados

### 8.1 Os três tipos

| Tipo | O que é | No Cuidar |
|---|---|---|
| **Alinhado à fonte** | Representa os fatos do domínio de origem, perto de como acontecem | `contas.eventos-pagos`, `beneficiarios.vidas-mensais`, `financeiro.receita-mensal` |
| **Agregado** | Combina ou resume produtos para um uso comum | `contas.despesa-assistencial-mensal` |
| **Alinhado ao consumidor** | Feito para um uso específico de um consumidor | `atuaria.sinistralidade-por-plano`, `prevencao.cronicos-pseudonimizados` |

### 8.2 Os produtos do MVP

| Produto | Tipo | Dono | Granularidade | SLO de atualização |
|---|---|---|---|---|
| `beneficiarios.vidas-mensais` | Fonte | Gerente de Cadastro | plano × competência | Dia 3 do mês seguinte |
| `rede.prestadores` | Fonte | Gerente de Rede | prestador | Diário |
| `contas.eventos-pagos` | Fonte | Gerente de Contas | evento (item de guia) | Diário |
| `contas.despesa-assistencial-mensal` | Agregado | Gerente de Contas | plano × competência × tipo de despesa | Diário (competência aberta até 90 dias) |
| `financeiro.receita-mensal` | Fonte | Gerente Financeiro | plano × competência | Dia 5 do mês seguinte |
| `atuaria.sinistralidade-por-plano` | Consumidor | Atuária | plano × competência | Dia 6 do mês seguinte |
| `prevencao.cronicos-pseudonimizados` | Consumidor | Prevenção | beneficiário pseudonimizado × condição | Semanal |

### 8.3 O *quantum* do produto de dados

Na linguagem de Dehghani, cada produto de dados é um **quantum arquitetural**: a menor unidade que pode ser implantada de forma independente, com tudo de que precisa. No Cuidar, cada produto é uma pasta com:

| Parte | Arquivo |
|---|---|
| Contrato | `contrato.yaml` (ODCS) |
| Transformação | `transformacao.sql` (DuckDB). Lê a origem com `origem.<tabela>` e outros produtos com `produto('dominio.nome')` |
| Apoio às verificações (opcional) | `apoio.sql` |
| Verificações de qualidade | No contrato (`quality`) |
| Dono, SLO, classificação | No contrato |
| Saídas | Arquivos Parquet versionados no *bucket* do domínio |

---

## 9. Contratos de dados

### 9.1 O que é um contrato

Um **contrato de dados** é um acordo entre quem publica e quem consome: **o que** o produto entrega (esquema e significado), **com que qualidade**, **com que frequência**, **quem responde** e **como muda**. É o equivalente, para dados, do OpenAPI de uma API REST (Hospeda, no Módulo 02).

O Cuidar usa o **ODCS** (*Open Data Contract Standard*), um padrão aberto mantido pela fundação Bitol, da Linux Foundation, em YAML.

### 9.2 Contrato de `contas.despesa-assistencial-mensal`

```yaml
apiVersion: v3.0.0
kind: DataContract
id: contas.despesa-assistencial-mensal
name: Despesa assistencial mensal por plano
version: 1.3.0
status: active
domain: contas-medicas
dataProduct: despesa-assistencial-mensal
description:
  purpose: >
    Despesa assistencial por plano, mês de atendimento (competência) e tipo de despesa, para cálculo de sinistralidade e acompanhamento de custos.
  limitations: >
    Competências com menos de 90 dias estão abertas: prestadores ainda podem enviar contas. Use o campo completude_estimada.
team:
  - username: gerente.contas
    role: dono
  - username: eng.dados.contas
    role: engenheiro
servers:
  - server: malha
    type: s3
    location: s3://contas/despesa-assistencial-mensal/v1/
    format: parquet
schema:
  - name: despesa_assistencial_mensal
    physicalType: table
    properties:
      - name: plano_id
        logicalType: string
        required: true
        primaryKey: true
        description: Código do plano, igual em todos os produtos da malha
      - name: competencia
        logicalType: string
        required: true
        primaryKey: true
        partitioned: true
        description: Mês do atendimento, no formato AAAA-MM
      - name: tipo_despesa
        logicalType: string
        required: true
        primaryKey: true
        description: internacao, consulta, exame ou terapia
      - name: valor_pago
        logicalType: number
        required: true
        description: Soma dos valores pagos aos prestadores, em reais, depois das glosas
      - name: competencia_aberta
        logicalType: boolean
        required: true
        description: Se a competência tem menos de 90 dias e ainda pode receber contas
      - name: completude_estimada
        logicalType: number
        description: Fração estimada das contas da competência já recebidas (0 a 1)
    quality:
      - type: sql
        description: Nenhum valor negativo
        query: >-
          SELECT COUNT(*) FROM despesa_assistencial_mensal WHERE valor_pago < 0
        mustBe: 0
      - type: sql
        description: Toda competência dos últimos 12 meses presente para cada plano ativo
        query: >-
          SELECT COUNT(*) FROM planos_ativos_12m p LEFT JOIN despesa_assistencial_mensal d USING (plano_id, competencia) WHERE d.plano_id IS NULL
        mustBe: 0
slaProperties:
  - property: frequency
    value: 1
    unit: d
  - property: latency
    value: 6
    unit: h
customProperties:
  - property: tipo
    value: agregado
  - property: classificacao
    value: interno
  - property: contemDadoSaude
    value: false
tags: [financeiro-assistencial, sem-dado-pessoal]
```

### 9.3 Compatibilidade entre versões

A plataforma compara o contrato novo com o publicado e classifica a mudança:

| Mudança | Classificação | Exige |
|---|---|---|
| Novo campo opcional | Compatível | Versão menor (1.3.0 → 1.4.0) |
| Descrição alterada | Compatível | Versão de correção (1.3.0 → 1.3.1) |
| Campo opcional vira obrigatório | Compatível para o consumidor | Versão menor |
| **Campo removido ou renomeado** | **Incompatível** | Versão maior (`v2`) em caminho novo, publicada ao lado da `v1` por 60 dias (RN09) |
| **Tipo alterado** | **Incompatível** | Idem |
| Campo obrigatório novo, campo que deixa de ser obrigatório, granularidade ou partição alterada | **Incompatível** | Idem |
| Verificação de qualidade removida ou com outra consulta | **Incompatível** | Idem: não dá para provar pelo texto que a consulta nova não é mais fraca |
| Verificação nova, SLO ou classificação alterada | Compatível | Versão menor |
| Qualidade relaxada (por exemplo, `mustBe: 0` vira `mustBeLessThan: 10`) | **Incompatível** | Idem e aviso aos consumidores |

---

## 10. A plataforma de autoatendimento

### 10.1 A ferramenta `malha`

Uma ferramenta de linha de comando em **Go**, distribuída como **um único binário** (e numa imagem de contêiner), que concentra o caminho pavimentado:

| Comando | O que faz |
|---|---|
| `malha criar <dominio>/<produto>` | Cria a pasta do produto a partir do modelo: contrato inicial e `transformacao.sql`. O contrato já nasce válido, como rascunho |
| `malha validar <produto>` | Valida o contrato: formato ODCS, endereço, campos obrigatórios da plataforma e **políticas** do OPA |
| `malha compatibilidade <produto>` | Compara com a última versão publicada e lista os consumidores afetados (seção 9.3) |
| `malha construir <produto>` | Gera o Parquet numa área temporária e confere o esquema, sem publicar |
| `malha qualidade <produto>` | Constrói e mostra cada verificação do contrato e da plataforma |
| `malha publicar <produto>` | Só se tudo acima passar: grava no *bucket* do domínio, no caminho da versão, e registra a publicação |
| `malha retirar <produto> v1` | Encerra uma versão maior, depois de 60 dias e sem consumidores (RN09) |
| `malha consumir <dominio.produto>` | Registra o consumidor (quem, para quê, quais campos usa) e libera a leitura |
| `malha avisos` | Versões novas dos produtos que o domínio consome, com o prazo da versão em uso (RN10) |
| `malha consultar "<sql>"` | Consulta os produtos do domínio e os que ele registrou |
| `malha testar-politicas` | Roda os testes em Rego. Uma política sem teste reprova |
| `malha catalogo` | Gera o catálogo HTML da malha e, com `--servir`, o serve numa porta local |

`validar`, `compatibilidade`, `construir`, `qualidade` e `publicar` aceitam `--contrato arquivo`, para experimentar outro contrato do mesmo produto.

### 10.2 O que a plataforma **não** faz

- Não escreve a transformação do domínio.
- Não decide o significado dos campos.
- Não aprova produtos: quem aprova é o dono do produto, desde que as políticas passem.

### 10.3 Por que um binário em Go

| Necessidade | Como o Go atende |
|---|---|
| Rodar no notebook do engenheiro e no CI do mesmo jeito | Binário único, sem dependências instaladas |
| Pouca memória | Processo pequeno, sem máquina virtual |
| Consultas sobre Parquet | DuckDB embutido (`duckdb-go`), sem servidor |
| Políticas | OPA embutido como biblioteca (`github.com/open-policy-agent/opa/v1/rego`), sem servidor |
| S3 | SDK compatível (`minio-go`, Apache 2.0, só o cliente) |

---

## 11. Governança computacional federada

### 11.1 O grupo federado

| Membro | Representa |
|---|---|
| Um dono de produto de cada domínio (rodízio semestral) | Os domínios |
| Encarregado de dados (DPO) | Privacidade |
| Segurança da informação | Segurança |
| Time de plataforma | Viabilidade técnica |
| Atuária e Regulação | Os principais consumidores |

O grupo se reúne a cada 15 dias e decide **regras globais**, que valem para todos os produtos. Tudo o que não é global fica com o domínio.

| Decisão global (do grupo) | Decisão local (do domínio) |
|---|---|
| Identificadores comuns (`plano_id`, `competencia`) | Campos específicos do produto |
| Classificação de dados e regras de privacidade | Transformação |
| Formato de publicação (Parquet) e padrão de contrato (ODCS) | Frequência de atualização, dentro dos mínimos |
| Regras de compatibilidade e versionamento | Verificações de qualidade adicionais |

### 11.2 Políticas como código

Cada regra global vira uma política em **Rego**, a linguagem do OPA, guardada no repositório da governança. A plataforma avalia todas as políticas contra o contrato em `malha validar` e de novo em `malha publicar`.

**Privacidade (RN05, RN06 e RN07):**

```rego
# Health data is sensitive personal data (LGPD, art. 11): RN05, RN06 and RN07.
package malha.privacidade

import rego.v1

campos_identificacao := {"beneficiario_id", "cpf", "carteirinha", "nome", "email", "telefone"}

campos_saude := {"cid", "procedimento", "resultado_exame"}

tem_campo_de_saude if {
	some prop in input.schema[_].properties
	prop.name in campos_saude
}

contem_dado_saude_declarado if {
	some cp in input.customProperties
	cp.property == "contemDadoSaude"
	cp.value == true
}

tem_saude if tem_campo_de_saude

tem_saude if contem_dado_saude_declarado

deny contains msg if {
	tem_campo_de_saude
	not contem_dado_saude_declarado
	msg := "RN05: o produto tem dado de saúde, mas não declara contemDadoSaude: true"
}

deny contains msg if {
	tem_saude
	some prop in input.schema[_].properties
	prop.name in campos_identificacao
	not "pseudonimizado" in object.get(prop, "tags", [])
	msg := sprintf("RN06: o campo '%s' identifica uma pessoa num produto com dado de saúde e precisa estar pseudonimizado", [prop.name])
}

# Without anything that points to a person there are no rows of people: the product is an aggregate and must say how many people are in each group.
deny contains msg if {
	tem_saude
	not tem_tag("pseudonimizado")
	not tem_identificacao
	not tem_tag("contagem-pessoas")
	msg := "RN07: produto agregado com dado de saúde precisa de um campo com a tag contagem-pessoas"
}

tem_identificacao if {
	some prop in input.schema[_].properties
	prop.name in campos_identificacao
}

tem_tag(tag) if {
	some prop in input.schema[_].properties
	tag in object.get(prop, "tags", [])
}
```

**Identificadores comuns:**

```rego
# Global identifiers have the same name, type and format in every product.
package malha.interoperabilidade

import rego.v1

identificadores := {"plano_id", "competencia"}

nomes_trocados := {
	"plano": "plano_id",
	"id_plano": "plano_id",
	"codigo_plano": "plano_id",
	"mes": "competencia",
	"mes_referencia": "competencia",
	"mes_competencia": "competencia",
}

deny contains msg if {
	some prop in input.schema[_].properties
	prop.name == "competencia"
	not regex.match(`AAAA-MM`, object.get(prop, "description", ""))
	msg := "'competencia' deve seguir o formato global AAAA-MM e dizê-lo na descrição"
}

deny contains msg if {
	some prop in input.schema[_].properties
	prop.name in identificadores
	prop.logicalType != "string"
	msg := sprintf("'%s' deve ser um texto (logicalType: string) em todos os produtos", [prop.name])
}

deny contains msg if {
	some prop in input.schema[_].properties
	certo := nomes_trocados[prop.name]
	msg := sprintf("o campo '%s' deve usar o nome global '%s'", [prop.name, certo])
}
```

**As políticas do MVP:**

| Política | Regra |
|---|---|
| `malha.contrato` | Todo produto tem dono, SLO, classificação e propósito |
| `malha.privacidade` | RN05, RN06, RN07 |
| `malha.interoperabilidade` | Identificadores globais com nome e formato iguais |
| `malha.versionamento` | Mudança incompatível só com versão maior (RN09) |

A política olha o **contrato**. O que só aparece nos **dados** a plataforma verifica sozinha, a partir das marcações do contrato, antes de publicar:

| Verificação automática | De onde vem |
|---|---|
| Os campos do resultado são exatamente os do contrato, com o mesmo tipo | `properties`. Um campo a mais poderia vazar dado |
| Campos obrigatórios preenchidos | `required` |
| Uma linha por chave | `primaryKey` |
| `competencia` no formato AAAA-MM | O nome do campo |
| O pseudônimo é mesmo um pseudônimo (RN06) | Tag `pseudonimizado` |
| Nenhum grupo com menos de 10 pessoas (RN07) | Tag `contagem-pessoas` |

### 11.3 O que muda com políticas como código

| Governança tradicional | Governança computacional |
|---|---|
| Documento de normas num portal | Política no repositório, executada na publicação |
| Comitê revisa cada relatório | Plataforma recusa o que viola a regra, com a mensagem do motivo |
| Descoberta do problema na auditoria | Descoberta antes de publicar |
| Mudança de norma demora meses para chegar a todos | Nova política vale para a próxima publicação de todos |

---

## 12. Visão arquitetural da solução

### 12.1 Topologia

```mermaid
flowchart LR
    subgraph dom_benef ["Domínio Beneficiários"]
        sb[("Sistema de cadastro<br/>(PostgreSQL)")]
        pb["transformacao.sql"]
    end
    subgraph dom_contas ["Domínio Contas médicas"]
        sc[("Sistema de contas<br/>(PostgreSQL)")]
        pc["transformacao.sql"]
    end
    subgraph dom_fin ["Domínio Financeiro"]
        sf[("Sistema financeiro<br/>(PostgreSQL)")]
        pf["transformacao.sql"]
    end

    subgraph plataforma ["Plataforma de autoatendimento"]
        malha["malha (Go)<br/>validar, compatibilidade, qualidade, publicar<br/>DuckDB e OPA embutidos"]
        pol[("Políticas Rego<br/>(repositório da governança)")]
        cat["Catálogo<br/>(gerado dos contratos)"]
    end

    s3[("SeaweedFS (S3)<br/>um bucket por domínio")]

    subgraph consumidores [Consumidores]
        at["Atuária<br/>produto alinhado ao consumidor"]
        pv["Prevenção"]
        di["Diretoria<br/>DuckDB, planilha"]
    end

    sb --> pb --> malha
    sc --> pc --> malha
    sf --> pf --> malha
    pol --> malha
    malha -->|"publica Parquet versionado"| s3
    malha --> cat
    s3 -->|"lê produtos (DuckDB)"| at & pv & di
    at -->|"publica sinistralidade"| malha
```

**O que não existe aqui, de propósito:** nenhum servidor de consulta, nenhum servidor de catálogo, nenhum servidor de políticas. O DuckDB, o OPA e o catálogo rodam **dentro** do processo da `malha`, só quando ela é chamada. Parado, o ambiente gasta só o PostgreSQL dos sistemas de origem e o SeaweedFS.

### 12.2 Diagrama de entidades: o modelo da malha

```mermaid
classDiagram
    direction LR

    class Dominio {
        +string nome
        +string bucket
        +string dono
    }
    class ProdutoDeDados {
        +string id
        +TipoProduto tipo
        +string proposito
        +string dono
        +string classificacao
        +bool contemDadoSaude
    }
    class Contrato {
        +string versao
        +StatusContrato status
        +List~Campo~ esquema
        +List~VerificacaoQualidade~ qualidade
        +SLO slo
    }
    class Campo {
        +string nome
        +string tipoLogico
        +bool obrigatorio
        +string descricao
        +List~string~ tags
    }
    class Publicacao {
        +string versaoContrato
        +string caminho
        +time publicadoEm
        +int linhas
        +ResultadoQualidade qualidade
    }
    class Consumidor {
        +string dominio
        +string proposito
        +List~string~ camposUsados
    }
    class Politica {
        +string pacote
        +string descricao
        +string aprovadaEm
    }

    Dominio "1" --> "*" ProdutoDeDados
    ProdutoDeDados "1" --> "1..*" Contrato : versões
    Contrato "1" *-- "1..*" Campo
    ProdutoDeDados "1" --> "*" Publicacao
    ProdutoDeDados "1" --> "*" Consumidor
    ProdutoDeDados ..> ProdutoDeDados : consome (entrada)
    Politica ..> Contrato : avalia
```

### 12.3 Diagrama de entidades persistidas

Os **dados** dos produtos ficam em Parquet no SeaweedFS. Os **metadados** da malha (versões, publicações, consumidores e retiradas) também ficam no armazenamento, sem mais um servidor: cada fato é um objeto JSON na pasta `_registro/` do *bucket* de **quem o declara**. O diagrama mostra o modelo lógico desses fatos.

```mermaid
erDiagram
    PRODUTO ||--|{ VERSAO_CONTRATO : tem
    PRODUTO ||--o{ PUBLICACAO : registra
    PRODUTO ||--o{ CONSUMIDOR : atende
    PRODUTO ||--o{ ENTRADA : consome
    PUBLICACAO ||--|{ RESULTADO_VERIFICACAO : mede

    PRODUTO {
        varchar id PK
        varchar dominio
        varchar tipo
        varchar dono
        varchar classificacao
        boolean contem_dado_saude
    }
    VERSAO_CONTRATO {
        varchar produto_id PK,FK
        varchar versao PK
        varchar status
        varchar hash_contrato
        timestamp aprovada_em
    }
    PUBLICACAO {
        varchar produto_id PK,FK
        timestamp publicada_em PK
        varchar versao_contrato
        varchar caminho
        bigint linhas
        varchar publicado_por
    }
    RESULTADO_VERIFICACAO {
        varchar produto_id PK
        timestamp publicada_em PK
        varchar verificacao PK
        bigint valor
        boolean aprovada
    }
    CONSUMIDOR {
        varchar produto_id PK,FK
        varchar dominio_consumidor PK
        varchar uso PK
        varchar proposito
        varchar campos_usados
        varchar versao_maior
    }
    ENTRADA {
        varchar produto_id PK,FK
        varchar produto_entrada PK
        varchar versao_maior
    }
```

**Observações:**

- `CONSUMIDOR.campos_usados` permite à `malha compatibilidade` dizer não só "a mudança é incompatível", mas **quem** será afetado.
- `ENTRADA` dá a linhagem entre produtos (de qual produto cada produto se alimenta).
- Um domínio só escreve no próprio *bucket*. Por isso ninguém publica em nome de outro, e dois comandos ao mesmo tempo não sobrescrevem um ao outro, o que aconteceria com um arquivo único de banco.
- `CONSUMIDOR.uso` é o produto ou relatório que precisa do dado. A mesma área pode ter mais de um.
- Os arquivos Parquet ficam em caminhos como `s3://contas/despesa-assistencial-mensal/v1/competencia=2027-03/parte-0.parquet`, particionados por competência.

### 12.4 Sequência: publicar uma nova versão de um produto

```mermaid
sequenceDiagram
    autonumber
    participant E as Engenheiro de Contas
    participant M as malha (Go)
    participant O as OPA (embutido)
    participant D as DuckDB (embutido)
    participant S as SeaweedFS
    participant R as Registro da malha

    E->>M: malha validar
    M->>O: avalia políticas sobre o contrato
    O-->>M: nenhuma violação
    E->>M: malha compatibilidade
    M->>R: última versão publicada e consumidores
    M-->>E: compatível (versão menor)
    E->>M: malha construir
    M->>D: executa transformacao.sql sobre a origem
    D-->>M: resultado em Parquet temporário
    E->>M: malha qualidade
    M->>D: executa as verificações do contrato
    D-->>M: todas aprovadas
    E->>M: malha publicar
    M->>S: grava Parquet no caminho da versão
    M->>R: registra publicação e resultados
    M-->>E: publicado
```

### 12.5 Sequência: o consumidor monta o seu produto

```mermaid
sequenceDiagram
    autonumber
    participant A as Analista da Atuária
    participant M as malha (Go)
    participant S as SeaweedFS
    participant D as DuckDB

    A->>M: malha consumir contas.despesa-assistencial-mensal (com os campos que usa)
    A->>M: malha consumir financeiro.receita-mensal
    A->>M: malha consumir beneficiarios.vidas-mensais
    A->>M: malha construir (atuaria.sinistralidade-por-plano)
    M->>D: SQL sobre os três produtos
    D->>S: lê os Parquet de cada domínio (só as partições necessárias)
    D-->>M: sinistralidade por plano e competência
    M->>M: qualidade e políticas
    M->>S: publica atuaria/sinistralidade-por-plano/v1
```

---

## 13. A mudança organizacional

Strengholt e Dehghani insistem: Data Mesh é **mais organização do que tecnologia**.

| Mudança | No Cuidar |
|---|---|
| Engenheiros de dados vão para os domínios | 4 dos 6 do time central foram para Contas, Beneficiários, Financeiro e Atuária |
| O time central vira time de plataforma | 2 pessoas, com o objetivo de reduzir o esforço dos domínios, medido pelo tempo para publicar um produto novo |
| Donos de produto de dados nas áreas | Gerentes das áreas assumem, com metas de qualidade e de satisfação dos consumidores |
| Orçamento por domínio | Cada área tem tempo reservado para cuidar dos seus produtos |
| Indicadores da malha | Tempo para publicar um produto novo, produtos com SLO cumprido, incidentes por mudança incompatível |

**O que costuma dar errado (e como o Cuidar se protege):**

| Risco | Proteção |
|---|---|
| Domínios sem gente para cuidar dos dados | Começar com 3 domínios maduros (Contas, Beneficiários, Financeiro), e não com todos |
| Cada domínio inventa o seu padrão | Políticas de interoperabilidade obrigatórias |
| Produtos que ninguém usa | Todo produto nasce de uma necessidade de consumidor registrada |
| Plataforma que vira o novo gargalo | A plataforma não aprova produtos: só verifica políticas automaticamente |

---

## 14. Quando não usar Data Mesh

| Sinal | Indica |
|---|---|
| Poucos domínios e poucas fontes | Um time central dá conta. É o caso do **Ordenha** (dados/01), que continua certo centralizado |
| Áreas sem pessoas com conhecimento técnico para cuidar de dados | O Data Mesh joga um peso que a área não consegue carregar |
| Organização pequena | O custo de plataforma e governança não se paga |
| Dados com um único consumidor | Um produto de dados com contrato pode ser exagero |
| Falta de patrocínio da diretoria | A mudança organizacional não acontece, e sobra só a tecnologia |

Data Mesh **não** é uma tecnologia que se compra. É uma forma de distribuir responsabilidade. Se o problema não for o gargalo do time central, ele provavelmente não é a resposta.

---

## 15. Atributos de qualidade

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Escalabilidade organizacional: produto novo**

| Parte | Valor |
|---|---|
| Fonte | Domínio de Autorizações |
| Estímulo | Quer publicar um produto novo |
| Artefato | Plataforma |
| Ambiente | Operação normal |
| Resposta | Produto criado, validado e publicado pelo próprio domínio |
| Medida | Menos de 2 dias, sem pedir nada ao time de plataforma (antes: 4 meses de fila) |

**Modificabilidade: mudança no sistema de origem**

| Parte | Valor |
|---|---|
| Fonte | Domínio de Contas |
| Estímulo | Renomear um campo |
| Artefato | Contrato |
| Ambiente | CI |
| Resposta | Mudança barrada como incompatível, com a lista de consumidores afetados |
| Medida | Zero consumidores quebrados em produção |

**Privacidade: dado de saúde**

| Parte | Valor |
|---|---|
| Fonte | Qualquer domínio |
| Estímulo | Publicar produto com CID e identificador em claro |
| Artefato | Políticas |
| Ambiente | Publicação |
| Resposta | Publicação recusada com a regra violada |
| Medida | 100% das publicações avaliadas pelas políticas |

**Uso de recursos (premissa deste ambiente)**

| Parte | Valor |
|---|---|
| Fonte | Desenvolvedor |
| Estímulo | Sobe o ambiente local |
| Artefato | Docker Compose |
| Ambiente | Notebook com 8 GB de RAM |
| Resposta | Ambiente pronto |
| Medida | Menos de 1 GB de RAM com tudo parado, menos de 1,5 GB durante uma publicação |

---

## 16. ADRs

### ADR-D02-01: Data Mesh com começo por 3 domínios

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Time central de 6 pessoas com fila de 4 meses. 5 domínios com sistemas próprios. Consumidores múltiplos. Dados de saúde. |
| **Decisão** | Adotar os quatro princípios. Começar por Contas, Beneficiários e Financeiro, que têm pessoas técnicas. Transformar o time central em plataforma e redistribuir os engenheiros. |
| **Alternativas** | **Aumentar o time central:** adia o gargalo. **Data warehouse central com mais automação:** resolve parte da fila, mas não o desencontro entre quem entende e quem cuida do dado. **Data fabric** (camada de integração e metadados ativos sobre as fontes, discutida por Strengholt): complementa o Data Mesh, mas sozinho não muda a responsabilidade pelos dados. |
| **Consequências** | (+) Fim da fila central. Conhecimento perto do dado. (−) Exige mudança de papéis e de orçamento. Risco de domínios despreparados, mitigado pelo começo gradual. |

### ADR-D02-02: DuckDB e Parquet em vez de Trino e Iceberg

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Ambiente local, pouco tráfego, volume de dezenas de milhões de linhas no total. Premissa de usar o mínimo de recursos do computador. |
| **Decisão** | Produtos em **Parquet**, versionados por caminho (`v1`, `v2`) e particionados por competência. Consultas com **DuckDB** embutido na `malha` e nos consumidores, lendo direto do S3. |
| **Alternativas** | **Trino + Iceberg + catálogo de tabelas (Lakekeeper ou Nessie):** o desenho de mercado para muitos consumidores simultâneos e tabelas com atualização frequente, todos gratuitos. Mas são 3 servidores Java a mais, com 2 a 4 GB de RAM, para um tráfego que não precisa deles. **Evolução natural** quando houver consultas concorrentes ou tabelas atualizadas em vários pontos. O contrato e os caminhos não mudam com a troca. **Banco relacional compartilhado:** mais simples, mas recria o acoplamento por banco. |
| **Consequências** | (+) Nada rodando quando não há uso. Um consumidor lê com uma linha de SQL. (−) Sem transações entre escritas concorrentes no mesmo produto (aceitável: um produto tem um único publicador). |

### ADR-D02-03: catálogo gerado dos contratos

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | O catálogo é uma página HTML estática gerada pela `malha catalogo` a partir dos contratos, publicações e consumidores. |
| **Alternativas** | **DataHub ou OpenMetadata** (gratuitos): busca, linhagem visual, conversas. Pedem de 6 a 8 GB de RAM com os motores de busca e filas. Ficam como evolução se a malha crescer para dezenas de domínios. |
| **Consequências** | (+) Zero servidores. O contrato é a única fonte. (−) Sem busca textual avançada nem conversas no catálogo. |

### ADR-D02-04: OPA embutido e plataforma em Go

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Políticas em Rego avaliadas pelo OPA **como biblioteca Go**, dentro da `malha`. Plataforma em **Go**, com DuckDB embutido (`duckdb-go`). |
| **Alternativas** | **OPA como servidor:** útil quando muitas aplicações consultam políticas em tempo real. Aqui só a `malha` consulta. **datacontract-cli** (MIT, Python): ótima ferramenta pronta para validar ODCS, e pode ser usada pelos domínios. A `malha` implementa as verificações de que a plataforma precisa e acrescenta as políticas e o registro de consumidores, num binário só. |
| **Consequências** | (+) Um binário, sem servidores de política. (−) `duckdb-go` usa cgo: a imagem precisa de bibliotecas C (seção 22.3). |

---

## 17. Estrutura do repositório (Go)

```
mesh (data-mesh)/
├── docker-compose.yml
├── plataforma/                              (time de plataforma)
│   ├── cmd/malha/                           os comandos
│   ├── internal/
│   │   ├── dominio/         domínios da malha (governanca/dominios.yaml)
│   │   ├── contrato/        leitura e validação ODCS, comparação de versões
│   │   ├── politicas/       avaliação e testes com o OPA
│   │   ├── analitico/       DuckDB: origem, S3, produto() e pseudonimo()
│   │   ├── qualidade/       verificações do contrato e da plataforma
│   │   ├── publicacao/      construir, publicar, consumir e retirar
│   │   ├── registro/        versões, publicações, consumidores e retiradas
│   │   ├── permissoes/      consumos registrados → identidades do SeaweedFS
│   │   ├── armazenamento/   cliente S3
│   │   ├── catalogo/        geração do HTML (html/template)
│   │   ├── api/             API de metadados, contrato OpenAPI e Swagger UI
│   │   ├── modelos/         modelo de novo produto (embed)
│   │   ├── relogio/         a data de hoje, para o exemplo se passar em 2027
│   │   └── integracao/      testes com um SeaweedFS real (Testcontainers)
│   └── go.mod
├── governanca/                              (grupo federado)
│   ├── dominios.yaml                        domínios, buckets e donos
│   ├── politicas/                           contrato, privacidade, interoperabilidade, versionamento
│   ├── politicas_test/                      testes das políticas (opa test)
│   └── atas/                                decisões do grupo
├── dominios/                                contrato.yaml, transformacao.sql, apoio.sql e exemplos/ de cada produto
│   ├── beneficiarios/vidas-mensais/
│   ├── rede-credenciada/prestadores/
│   ├── autorizacoes/pedidos/
│   ├── contas-medicas/eventos-pagos/
│   ├── contas-medicas/despesa-assistencial-mensal/
│   ├── financeiro/receita-mensal/
│   ├── atuaria/sinistralidade-por-plano/
│   ├── prevencao/cronicos-pseudonimizados/
│   └── regulacao/                           só consome
├── origens/                                 sistemas operacionais simulados (esquemas e dados fictícios)
├── scripts/ponta-a-ponta.sh                 a seção 19 com os contêineres reais
└── docker/
    ├── Dockerfile.malha
    └── seaweedfs/iniciar.sh
```

Cada pasta de produto pertence ao **domínio**. Em produção, seria um repositório por domínio, com o CI chamando a mesma `malha`.

---

## 18. Ciclos de vida

### 18.1 Produto de dados

```mermaid
stateDiagram-v2
    [*] --> PROPOSTO: necessidade de consumidor registrada
    PROPOSTO --> EM_CONSTRUCAO: malha criar
    EM_CONSTRUCAO --> ATIVO: primeira publicação (políticas e qualidade aprovadas)
    ATIVO --> ATIVO: versões compatíveis
    ATIVO --> EM_TRANSICAO: v2 publicada ao lado da v1 (60 dias)
    EM_TRANSICAO --> ATIVO: consumidores migrados, v1 retirada
    ATIVO --> DEPRECIADO: sem consumidores ou substituído
    DEPRECIADO --> RETIRADO: 60 dias depois do aviso
    RETIRADO --> [*]
```

### 18.2 Publicação

```mermaid
stateDiagram-v2
    [*] --> VALIDANDO
    VALIDANDO --> RECUSADA: política violada
    VALIDANDO --> VERIFICANDO_COMPATIBILIDADE
    VERIFICANDO_COMPATIBILIDADE --> RECUSADA: incompatível sem versão maior
    VERIFICANDO_COMPATIBILIDADE --> CONSTRUINDO
    CONSTRUINDO --> MEDINDO_QUALIDADE
    MEDINDO_QUALIDADE --> RECUSADA: verificação reprovada
    MEDINDO_QUALIDADE --> PUBLICADA
    PUBLICADA --> [*]
    RECUSADA --> [*]
```

---

## 19. Exemplo completo: a sinistralidade do plano Essencial

> Planos, valores e pessoas são **fictícios**.

### 19.1 A necessidade

Em abril de 2027, a **Atuária** precisa da sinistralidade de março do plano **Essencial Enfermaria** para preparar a proposta de reajuste. Antes da malha, isso seria um pedido ao time central, com fila de 4 meses.

### 19.2 Os produtos de entrada

| Produto | Dono | Dado de março do plano Essencial |
|---|---|---|
| `beneficiarios.vidas-mensais` | Cadastro | 48.000 vidas |
| `financeiro.receita-mensal` | Financeiro | R$ 19.680.000,00 faturados (48.000 × R$ 410,00 de mensalidade média) |
| `contas.despesa-assistencial-mensal` | Contas | Ver tabela abaixo |

**Despesa assistencial de março (por data do atendimento, RN02):**

| Tipo | Valor pago |
|---|---|
| Internação | R$ 9.200.000,00 |
| Consulta | R$ 2.150.000,00 |
| Exame | R$ 3.487.600,00 |
| Terapia | R$ 1.300.000,00 |
| **Total** | **R$ 16.137.600,00** |

### 19.3 O produto da Atuária

A analista **Renata**, da Atuária, registra o consumo dos três produtos e escreve a transformação do produto `atuaria.sinistralidade-por-plano`:

```sql
SELECT d.plano_id, d.competencia,
       CAST(SUM(d.valor_pago) AS DECIMAL(14, 2)) AS despesa_assistencial,
       r.receita_faturada, v.vidas,
       CAST(SUM(d.valor_pago) / r.receita_faturada AS DECIMAL(6, 4)) AS sinistralidade,
       CAST(SUM(d.valor_pago) / v.vidas AS DECIMAL(10, 2)) AS custo_por_vida,
       BOOL_OR(d.competencia_aberta) AS competencia_aberta,
       MIN(d.completude_estimada) AS completude_estimada
FROM produto('contas.despesa-assistencial-mensal') d
JOIN produto('financeiro.receita-mensal') r USING (plano_id, competencia)
JOIN produto('beneficiarios.vidas-mensais') v USING (plano_id, competencia)
GROUP BY d.plano_id, d.competencia, r.receita_faturada, v.vidas
```

A `malha` troca cada `produto(...)` pelos arquivos da versão que a Atuária registrou, só com os campos registrados, e guarda a linhagem.

**O resultado para março do plano Essencial:**

| Medida | Conta | Valor |
|---|---|---|
| Despesa assistencial | soma dos 4 tipos | R$ 16.137.600,00 |
| Receita faturada | | R$ 19.680.000,00 |
| **Sinistralidade** | 16.137.600 ÷ 19.680.000 | **82,0%** |
| Custo por vida | 16.137.600 ÷ 48.000 | R$ 336,20 |
| Competência aberta? | março tem menos de 90 dias em abril | **Sim**, completude estimada de 0,93 |

O produto deixa explícito que março **ainda está aberto** (RN03): faltam contas, e a sinistralidade tende a subir quando elas chegarem. A Atuária usa isso na proposta, em vez de descobrir depois. Isso só foi possível porque o domínio de Contas, que conhece o atraso das contas, colocou a informação no produto.

**Tempo total: 2 dias**, contra os 4 meses de fila.

### 19.4 A mudança que quebraria a Atuária

Em 20/04/2027 (uma terça), o engenheiro de Contas quer renomear `valor_pago` para `valor_liquido_pago`, para ficar igual ao nome no sistema novo de contas.

```text
$ malha compatibilidade
contas.despesa-assistencial-mensal 1.3.0 → 1.4.0

INCOMPATÍVEL
  - campo removido: valor_pago
  - campo novo obrigatório: valor_liquido_pago

Consumidores afetados (usam valor_pago):
  - atuaria.sinistralidade-por-plano (v1)
  - regulacao.relatorio-ans-trimestral (v1)

Para publicar, use uma versão maior (2.0.0) no caminho v2/ e mantenha a v1 por 60 dias (RN09).
```

O engenheiro publica a **v2** com o nome novo e mantém a **v1**, gerada a partir da mesma origem. A Atuária e a Regulação recebem o aviso (RN10) e migram dentro do prazo. **Nenhum relatório quebrou.**

### 19.5 A publicação que a política barrou

A Prevenção cria o produto `prevencao.cronicos-pseudonimizados` para o programa de acompanhamento de diabéticos e hipertensos. Na primeira versão, o contrato tinha:

```yaml
properties:
  - name: beneficiario_id
    logicalType: string
  - name: cid
    logicalType: string
  - name: ultima_consulta
    logicalType: date
```

```text
$ malha validar
prevencao.cronicos-pseudonimizados 0.1.0

RECUSADO pelas políticas:
  - malha.privacidade: RN06: o campo 'beneficiario_id' identifica uma pessoa num produto
    com dado de saúde e precisa estar pseudonimizado
  - malha.privacidade: RN05: o produto tem dado de saúde, mas não declara contemDadoSaude: true
```

A Prevenção corrige: troca `beneficiario_id` por `beneficiario_pseudonimo` (*hash* com o segredo do produto, guardado só com a Prevenção, para que ela consiga contatar o paciente pelo sistema operacional, mas os consumidores do produto não), marca a tag `pseudonimizado` e declara `contemDadoSaude: true`. A publicação passa.

O DPO não precisou revisar o produto à mão: a regra que ele ajudou a escrever no grupo federado foi aplicada sozinha.

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| Dado de saúde identificável | RN05 a RN07 como políticas obrigatórias |
| Acesso entre domínios | Cada domínio tem credencial própria no SeaweedFS: escreve só no seu *bucket*, lê os produtos de que é consumidor registrado |
| Segredo da pseudonimização | Um segredo por produto, guardado pelo domínio dono, nunca no contrato nem no repositório |
| Reidentificação por cruzamento | RN07 (grupos com menos de 10 pessoas não aparecem). O grupo federado avalia cruzamentos novos de produtos com dado de saúde |
| Credenciais no repositório | Arquivo `.env` local, fora do Git. Em produção, cofre de segredos |
| Auditoria | Toda publicação registra quem publicou, quando, qual versão e o resultado das políticas |

---

## 21. Estratégia de testes

| # | Cenário | Esperado |
|---|---|---|
| T01 | Contrato sem dono | `malha validar` recusa (política `malha.contrato`) |
| T02 | Produto com `cid` e `beneficiario_id` sem tag | recusado (RN06) |
| T03 | Produto com `cid` sem `contemDadoSaude: true` | recusado (RN05) |
| T04 | Agregado com grupo de 7 pessoas | verificação de qualidade reprova (RN07) |
| T05 | Novo campo opcional | compatível, versão menor |
| T06 | `valor_pago` renomeado | incompatível, lista Atuária e Regulação |
| T07 | Publicar incompatível sem versão maior | recusado |
| T08 | v2 publicada | v1 continua legível no caminho antigo |
| T09 | Valor negativo em `valor_pago` | verificação reprova, nada é publicado |
| T10 | Sinistralidade do exemplo | 0,82 e custo por vida 336,20 |
| T11 | Competência de março lida em abril | `competencia_aberta = true` |
| T12 | Domínio Financeiro tentando escrever no *bucket* de Contas | negado pelo SeaweedFS |
| T13 | Testes das políticas | `opa test governanca/` aprovado |
| T14 | Catálogo gerado | todos os produtos, donos, versões e consumidores presentes |
| T15 | Uso de memória do ambiente parado | menos de 1 GB (`docker stats`) |

As políticas têm **testes próprios** em Rego (`opa test`), mantidos pelo grupo federado: uma política sem teste não é aprovada.

---

## 22. Como rodar com Docker

### 22.1 Pensado para gastar pouco

| Decisão | Economia |
|---|---|
| DuckDB embutido em vez de Trino | Sem servidor Java de consulta (2 a 4 GB) |
| Parquet por caminho em vez de Iceberg + catálogo de tabelas | Sem mais um servidor |
| OPA como biblioteca em vez de servidor | Sem contêiner de políticas |
| Catálogo HTML estático em vez de DataHub ou OpenMetadata | Sem Kafka, motor de busca e banco do catálogo (6 a 8 GB) |
| Um PostgreSQL para os sistemas de origem simulados, com um banco por domínio | Um contêiner, e não cinco |
| `malha` e *pipelines* rodam sob demanda e terminam | Nada consome CPU parado |
| Limites de memória declarados no Compose | Nada cresce além do previsto |

| Contêiner | Fica rodando? | Memória (limite) |
|---|---|---|
| `origens` (PostgreSQL) | Sim | 256 MB |
| `armazenamento` (SeaweedFS) | Sim | 256 MB |
| `catalogo` (servidor HTML da `malha` e permissões) | Sim | 128 MB |
| `identidades` (escreve o arquivo inicial de identidades) | Não | — |
| `malha` (publicações, sob demanda) | Não | 512 MB durante a execução |

```bash
cp .env.exemplo .env     # troque as senhas e os segredos
docker compose up --build
```

### 22.2 `docker-compose.yml`

```yaml
name: cuidar

x-malha: &malha
  image: cuidar-malha
  build: { context: ., dockerfile: docker/Dockerfile.malha }
  networks: [malha]

x-ambiente: &ambiente
  S3_ENDPOINT: http://armazenamento:8333
  S3_REGIAO: local
  MALHA_HOJE: ${MALHA_HOJE}
  # Leaves the rest of the container for DuckDB, which has its own limit.
  GOMEMLIMIT: 128MiB

x-credenciais: &credenciais
  PLATAFORMA_S3_CHAVE: ${PLATAFORMA_S3_CHAVE}
  PLATAFORMA_S3_SEGREDO: ${PLATAFORMA_S3_SEGREDO}
  BENEFICIARIOS_S3_CHAVE: ${BENEFICIARIOS_S3_CHAVE}
  BENEFICIARIOS_S3_SEGREDO: ${BENEFICIARIOS_S3_SEGREDO}
  REDE_S3_CHAVE: ${REDE_S3_CHAVE}
  REDE_S3_SEGREDO: ${REDE_S3_SEGREDO}
  AUTORIZACOES_S3_CHAVE: ${AUTORIZACOES_S3_CHAVE}
  AUTORIZACOES_S3_SEGREDO: ${AUTORIZACOES_S3_SEGREDO}
  CONTAS_S3_CHAVE: ${CONTAS_S3_CHAVE}
  CONTAS_S3_SEGREDO: ${CONTAS_S3_SEGREDO}
  FINANCEIRO_S3_CHAVE: ${FINANCEIRO_S3_CHAVE}
  FINANCEIRO_S3_SEGREDO: ${FINANCEIRO_S3_SEGREDO}
  ATUARIA_S3_CHAVE: ${ATUARIA_S3_CHAVE}
  ATUARIA_S3_SEGREDO: ${ATUARIA_S3_SEGREDO}
  PREVENCAO_S3_CHAVE: ${PREVENCAO_S3_CHAVE}
  PREVENCAO_S3_SEGREDO: ${PREVENCAO_S3_SEGREDO}
  REGULACAO_S3_CHAVE: ${REGULACAO_S3_CHAVE}
  REGULACAO_S3_SEGREDO: ${REGULACAO_S3_SEGREDO}
  MALHA_IDENTIDADES: /identidades/s3.json

# On demand: runs one command and ends. Each domain has its own credential.
x-tarefa: &tarefa
  <<: *malha
  profiles: [tarefas]
  volumes:
    - ./dominios:/malha/dominios
    - ./governanca:/malha/governanca:ro
  depends_on:
    origens: { condition: service_healthy }
    catalogo: { condition: service_healthy }
  mem_limit: 512m

services:
  origens:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: ${ORIGENS_ADMIN}
      POSTGRES_PASSWORD: ${ORIGENS_ADMIN_PASSWORD}
      ORIGENS_LEITURA_PASSWORD: ${ORIGENS_LEITURA_PASSWORD}
    command: ["postgres", "-c", "shared_buffers=32MB", "-c", "max_connections=20"]
    volumes:
      - origens-dados:/var/lib/postgresql/data
      - ./origens:/docker-entrypoint-initdb.d:ro
    healthcheck:
      # Over TCP: the temporary server that loads the data only listens on the socket.
      test: ["CMD-SHELL", "pg_isready -h 127.0.0.1 -U ${ORIGENS_ADMIN} -d postgres"]
      interval: 10s
      timeout: 3s
      retries: 20
      start_period: 90s
      start_interval: 1s
    mem_limit: 256m
    restart: unless-stopped
    networks: [malha]

  # Writes the first identities, so that the storage can start.
  identidades:
    <<: *malha
    command: ["identidades"]
    environment:
      <<: *credenciais
    volumes:
      - ./governanca:/malha/governanca:ro
      - identidades:/identidades
    restart: "no"

  armazenamento:
    image: chrislusf/seaweedfs:4.59
    entrypoint: ["sh", "/iniciar.sh"]
    environment:
      # One volume at a time for each bucket, and not seven.
      WEED_MASTER_VOLUME_GROWTH_COPY_1: "1"
      GOMEMLIMIT: 200MiB
    volumes:
      - armazenamento-dados:/data
      - identidades:/identidades:ro
      - ./docker/seaweedfs/iniciar.sh:/iniciar.sh:ro
    depends_on:
      identidades: { condition: service_completed_successfully }
    healthcheck:
      test: ["CMD-SHELL", "nc -z 127.0.0.1 8333 && wget -qO- http://127.0.0.1:8888/ >/dev/null"]
      interval: 10s
      timeout: 3s
      retries: 20
      start_period: 30s
      start_interval: 1s
    mem_limit: 256m
    restart: unless-stopped
    networks: [malha]

  # The platform: creates the buckets, serves the catalog and turns the registered consumers into permissions.
  catalogo:
    <<: *malha
    command: ["catalogo", "--servir", ":8090"]
    environment:
      <<: [*ambiente, *credenciais]
      GOMEMLIMIT: 40MiB
      AWS_ACCESS_KEY_ID: ${PLATAFORMA_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${PLATAFORMA_S3_SEGREDO}
    volumes:
      - ./governanca:/malha/governanca:ro
      - identidades:/identidades
    ports:
      - "127.0.0.1:${CATALOGO_PORTA:-8090}:8090"
    depends_on:
      armazenamento: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "/usr/local/bin/malha", "saude"]
      interval: 30s
      timeout: 5s
      retries: 5
      start_period: 30s
      start_interval: 1s
    mem_limit: 128m
    restart: unless-stopped

  malha-beneficiarios:
    <<: *tarefa
    working_dir: /malha/dominios/beneficiarios
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${BENEFICIARIOS_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${BENEFICIARIOS_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/beneficiarios

  malha-rede:
    <<: *tarefa
    working_dir: /malha/dominios/rede-credenciada
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${REDE_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${REDE_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/rede

  malha-autorizacoes:
    <<: *tarefa
    working_dir: /malha/dominios/autorizacoes
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${AUTORIZACOES_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${AUTORIZACOES_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/autorizacoes
      PSEUDONIMO_SEGREDO: ${AUTORIZACOES_PSEUDONIMO_SEGREDO}

  malha-contas:
    <<: *tarefa
    working_dir: /malha/dominios/contas-medicas
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${CONTAS_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${CONTAS_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/contas
      PSEUDONIMO_SEGREDO: ${CONTAS_PSEUDONIMO_SEGREDO}

  malha-financeiro:
    <<: *tarefa
    working_dir: /malha/dominios/financeiro
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${FINANCEIRO_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${FINANCEIRO_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/financeiro

  malha-atuaria:
    <<: *tarefa
    working_dir: /malha/dominios/atuaria
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${ATUARIA_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${ATUARIA_S3_SEGREDO}

  malha-prevencao:
    <<: *tarefa
    working_dir: /malha/dominios/prevencao
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${PREVENCAO_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${PREVENCAO_S3_SEGREDO}
      ORIGENS_URL: postgres://leitura:${ORIGENS_LEITURA_PASSWORD}@origens:5432/contas
      PSEUDONIMO_SEGREDO: ${PREVENCAO_PSEUDONIMO_SEGREDO}

  malha-regulacao:
    <<: *tarefa
    working_dir: /malha/dominios/regulacao
    environment:
      <<: *ambiente
      MALHA_PLATAFORMA: http://catalogo:8090
      AWS_ACCESS_KEY_ID: ${REGULACAO_S3_CHAVE}
      AWS_SECRET_ACCESS_KEY: ${REGULACAO_S3_SEGREDO}

volumes:
  origens-dados:
  armazenamento-dados:
  identidades:

networks:
  malha:
```

O arquivo de identidades do SeaweedFS (`s3.json`) não fica no repositório: a `malha` o gera num volume, com as credenciais do `.env` e **uma identidade por domínio**, com escrita só no próprio *bucket* e leitura só das versões de que é consumidor registrado. Quando um domínio registra um consumo, o `catalogo` refaz o arquivo a partir do registro, e o `docker/seaweedfs/iniciar.sh` pede ao SeaweedFS que o leia de novo. A permissão segue o contrato.

Só a porta S3 escuta na rede. O *master*, o *filer* e os volumes do SeaweedFS não têm senha: abertos, deixariam qualquer contêiner contornar as permissões. Por isso ficam em `127.0.0.1`.

### 22.3 `docker/Dockerfile.malha`

```dockerfile
FROM golang:1.24-bookworm AS build
WORKDIR /src
COPY plataforma/go.mod plataforma/go.sum ./
RUN --mount=type=cache,target=/go/pkg/mod go mod download
COPY plataforma/ .
# DuckDB is a C++ library: the build needs cgo and gcc.
RUN --mount=type=cache,target=/go/pkg/mod --mount=type=cache,target=/root/.cache/go-build \
    CGO_ENABLED=1 go build -trimpath -ldflags="-s -w" -o /out/malha ./cmd/malha
# The extensions that read S3 and PostgreSQL go inside the image: nothing is downloaded when it runs.
RUN DUCKDB_EXTENSOES=/out/duckdb /out/malha extensoes && mkdir /out/identidades

FROM gcr.io/distroless/cc-debian12:nonroot
COPY --from=build /out/duckdb /opt/duckdb
COPY --from=build --chown=nonroot:nonroot /out/identidades /identidades
COPY --from=build /out/malha /usr/local/bin/malha
ENV DUCKDB_EXTENSOES=/opt/duckdb
USER nonroot
ENTRYPOINT ["/usr/local/bin/malha"]
```

A imagem fica com cerca de 250 MB: 75 MB são as extensões do DuckDB que leem S3 e PostgreSQL, embutidas para que nada seja baixado na hora de rodar. É maior que um binário Go comum, mas substitui três servidores.

### 22.4 `.env.exemplo`

```dotenv
# Use só letras e números nas senhas: a da origem entra numa URL de conexão.
ORIGENS_ADMIN=cuidar
ORIGENS_ADMIN_PASSWORD=troque-esta-senha
ORIGENS_LEITURA_PASSWORD=troque-esta-senha

# Uma credencial por domínio no armazenamento. A da plataforma cria os buckets.
PLATAFORMA_S3_CHAVE=plataforma
PLATAFORMA_S3_SEGREDO=troque-este-segredo
BENEFICIARIOS_S3_CHAVE=beneficiarios
BENEFICIARIOS_S3_SEGREDO=troque-este-segredo
REDE_S3_CHAVE=rede
REDE_S3_SEGREDO=troque-este-segredo
AUTORIZACOES_S3_CHAVE=autorizacoes
AUTORIZACOES_S3_SEGREDO=troque-este-segredo
CONTAS_S3_CHAVE=contas
CONTAS_S3_SEGREDO=troque-este-segredo
FINANCEIRO_S3_CHAVE=financeiro
FINANCEIRO_S3_SEGREDO=troque-este-segredo
ATUARIA_S3_CHAVE=atuaria
ATUARIA_S3_SEGREDO=troque-este-segredo
PREVENCAO_S3_CHAVE=prevencao
PREVENCAO_S3_SEGREDO=troque-este-segredo
REGULACAO_S3_CHAVE=regulacao
REGULACAO_S3_SEGREDO=troque-este-segredo

# Gere um para cada com: openssl rand -base64 32
# Trocar o segredo muda todos os pseudônimos do domínio.
AUTORIZACOES_PSEUDONIMO_SEGREDO=gere-com-openssl-rand-base64-32
CONTAS_PSEUDONIMO_SEGREDO=gere-com-openssl-rand-base64-32
PREVENCAO_PSEUDONIMO_SEGREDO=gere-com-openssl-rand-base64-32

CATALOGO_PORTA=8090
# O exemplo da seção 19 se passa em 2027. Vazio usa a data real.
MALHA_HOJE=2027-04-12
```

### 22.5 Roteiro de teste depois de subir

```bash
# 1. subir só o que fica rodando (origens, armazenamento, catálogo)
docker compose up -d --build --wait
docker stats --no-stream                    # conferir o uso de memória

# 2. cada domínio publica os seus produtos (com a própria credencial)
docker compose run --rm malha-contas        publicar despesa-assistencial-mensal
docker compose run --rm malha-financeiro    publicar receita-mensal
docker compose run --rm malha-beneficiarios publicar vidas-mensais

# 3. a Atuária registra o consumo e publica a sinistralidade
docker compose run --rm malha-atuaria consumir contas.despesa-assistencial-mensal --campos plano_id,competencia,valor_pago,competencia_aberta,completude_estimada
docker compose run --rm malha-atuaria consumir financeiro.receita-mensal
docker compose run --rm malha-atuaria consumir beneficiarios.vidas-mensais
docker compose run --rm malha-atuaria publicar sinistralidade-por-plano
docker compose run --rm malha-atuaria consultar "SELECT * FROM produto('atuaria.sinistralidade-por-plano') WHERE plano_id = 'ESSENCIAL-ENF' AND competencia = '2027-03'"
#   → sinistralidade 0.8200, custo por vida 336.20, competencia_aberta true, completude 0.93

# 4. a mudança incompatível, com a Regulação também como consumidora
docker compose run --rm malha-regulacao consumir contas.despesa-assistencial-mensal --para relatorio-ans-trimestral --campos plano_id,competencia,valor_pago
docker compose run --rm malha-contas compatibilidade despesa-assistencial-mensal --contrato exemplos/contrato-renomeado.yaml
#    a mesma mudança em versão maior, no dia 20/04, e o aviso à Atuária
docker compose run --rm -e MALHA_HOJE=2027-04-20 malha-contas publicar despesa-assistencial-mensal --contrato exemplos/v2/contrato.yaml
docker compose run --rm malha-atuaria avisos

# 5. a política de privacidade barrando a Prevenção, e depois a versão corrigida
docker compose run --rm malha-prevencao validar cronicos-pseudonimizados --contrato exemplos/contrato-sem-pseudonimo.yaml
docker compose run --rm malha-prevencao publicar cronicos-pseudonimizados
#    um grupo com 7 pessoas (RN07): a qualidade reprova
docker compose run --rm malha-prevencao publicar cronicos-pseudonimizados/exemplos/cronicos-por-plano

# 6. testes das políticas
docker compose run --rm malha-contas testar-politicas

# 7. os outros produtos e o catálogo
docker compose run --rm malha-contas        publicar eventos-pagos
docker compose run --rm malha-rede          publicar prestadores
docker compose run --rm malha-autorizacoes  publicar pedidos
#    abrir http://localhost:8090
```

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Origens simuladas e SeaweedFS com um *bucket* por domínio | T12 verde |
| 2 | `malha`: leitura e validação de contratos ODCS | T01 verde |
| 3 | Políticas em Rego com testes, OPA embutido | T02, T03, T13 verdes |
| 4 | Construção e qualidade com DuckDB | T04, T09 verdes |
| 5 | Publicação versionada e registro | T08 verde |
| 6 | Compatibilidade com consumidores registrados | T05–T07 verdes |
| 7 | Produtos de Contas, Financeiro e Beneficiários | Publicados |
| 8 | Produto da Atuária | T10, T11 verdes |
| 9 | Produto da Prevenção e catálogo | T14 verde |
| 10 | Medição de recursos | T15 verde |

---

## 24. Ponte para a arquitetura de dados moderna

O Cuidar define **quem** cuida dos dados e **como** eles são publicados entre domínios. Dentro de cada domínio, porém, o *pipeline* foi tratado como uma caixa: lê da origem, transforma, publica.

O **dados/03** abre essa caixa: a **arquitetura de dados moderna por camadas** (dados brutos, refinados e prontos para consumo), *lakehouse*, separação entre armazenamento e processamento, e os componentes que um domínio, ou uma plataforma central, usa para ir do dado bruto ao produto confiável.

| Documento | Pergunta principal |
|---|---|
| dados/01 Ordenha | Que princípios tornam um dado confiável? |
| dados/02 Cuidar | Quem é dono do dado e como ele é publicado entre áreas? |
| dados/03 (próximo) | Por quais camadas o dado passa até ficar pronto para uso? |

---

## 25. Glossário

| Termo | Significado |
|---|---|
| Data Mesh | Abordagem sociotécnica com propriedade por domínio, dado como produto, plataforma de autoatendimento e governança computacional federada |
| Domínio | Área de negócio responsável pelos seus dados operacionais e analíticos |
| Produto de dados | Conjunto de dados publicado com dono, contrato, qualidade, documentação e SLO |
| Alinhado à fonte, agregado, alinhado ao consumidor | Tipos de produto de dados conforme a proximidade da origem ou do uso |
| Contrato de dados | Acordo entre publicador e consumidor sobre esquema, significado, qualidade, frequência e mudanças |
| ODCS | *Open Data Contract Standard*, padrão aberto de contratos de dados |
| Plataforma de autoatendimento | Ferramentas comuns que permitem aos domínios publicar produtos sem depender de um time central |
| Governança computacional federada | Regras definidas por representantes dos domínios e aplicadas por código |
| Política como código | Regra escrita em linguagem executável (Rego) e verificada automaticamente |
| OPA | Open Policy Agent, motor de políticas de código aberto |
| Parquet | Formato de arquivo colunar, comprimido, usado para dados analíticos |
| DuckDB | Banco analítico embutido, que consulta Parquet sem servidor |
| Data fabric | Camada de integração e metadados ativos sobre as fontes, complementar ao Data Mesh |
| Sinistralidade | Despesa assistencial dividida pela receita de mensalidades |
| Competência | Mês a que um fato se refere (atendimento, faturamento) |
| Glosa | Valor cobrado pelo prestador e não pago pela operadora |
| Pseudonimização | Troca do identificador por um código que só quem tem o segredo consegue ligar à pessoa |
| TISS | Padrão da ANS para troca de informações entre operadoras e prestadores |

---

## 26. Referências

**Bibliografia do Módulo 03 (Unidade 1)**

- DEHGHANI, Zhamak. *Data Mesh: Delivering Data-Driven Value at Scale*. O'Reilly, 2022.
- STRENGHOLT, Piethein. *Data Management at Scale*, 2ª ed. O'Reilly, 2023 (Data Mesh, data fabric, mudança organizacional).
- WALLIS, Ian. *Data Strategy: From Definition to Execution*. BCS, 2021.
- RYZKO, Dominik. *Modern Big Data Architectures*. Wiley, 2020.
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).
- EVANS, Eric. *Domain-Driven Design* (domínios, vistos no Módulo 02).

**Documentação**

- Open Data Contract Standard (Bitol): https://bitol-io.github.io/open-data-contract-standard/
- Open Policy Agent e Rego: https://www.openpolicyagent.org/docs/latest/
- OPA como biblioteca Go: https://pkg.go.dev/github.com/open-policy-agent/opa/rego
- DuckDB (Parquet e S3): https://duckdb.org/docs/
- duckdb-go: https://github.com/duckdb/duckdb-go
- SeaweedFS (S3): https://github.com/seaweedfs/seaweedfs/wiki/Amazon-S3-API
- Apache Parquet: https://parquet.apache.org/
- datacontract-cli: https://cli.datacontract.com/
- ANS, padrão TISS: https://www.gov.br/ans/pt-br/assuntos/prestadores/padrao-para-troca-de-informacao-de-saude-suplementar-2013-tiss
- LGPD, Lei 13.709/2018: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm

---

## 27. Como rodar

**Requisitos:** Docker com 1 GB de RAM livre. Não é preciso ter Go.

```bash
cp .env.exemplo .env     # troque as senhas e os segredos
docker compose up -d --build --wait
```

Depois, siga o roteiro da seção 22.5. O catálogo fica em <http://localhost:8090>. As senhas da origem são gravadas quando o volume é criado: para trocá-las depois, recrie o volume. As do armazenamento valem no `up` seguinte.

O exemplo se passa em 12/04/2027 (`MALHA_HOJE` no `.env`). Para simular outro dia num comando: `docker compose run --rm -e MALHA_HOJE=2027-06-20 malha-contas ...`.

### API

O **Swagger UI** fica em <http://localhost:8090/swagger-ui/>, e o contrato, em `plataforma/internal/api/openapi.yaml`. Um teste falha se o contrato e as rotas ficarem diferentes. Publique os produtos antes (seção 22.5, passos 2 a 4): sem nada publicado, as listas vêm vazias.

| Método e rota | Faz |
|---|---|
| `GET /produtos?dominio=` | As versões em uso, com dono, classificação e SLO |
| `GET /produtos/{id}` | Campos, qualidade medida, linhagem e consumidores |
| `GET /produtos/{id}/versoes/v1/contrato` | O contrato publicado, em YAML |
| `GET /dominios`, `GET /dominios/{nome}/avisos` | Os domínios, e as versões novas do que cada um consome (RN10) |
| `GET /politicas` | As políticas em vigor |
| `POST /contratos/validacao` | Avalia as políticas sobre o contrato enviado, sem gravar |
| `POST /contratos/compatibilidade` | Compara com o publicado e lista os consumidores afetados, sem gravar |
| `POST /permissoes` | Refaz as permissões do armazenamento a partir dos consumos registrados |

A API só mostra **metadados** e não pede senha: a porta abre só em `127.0.0.1`. Os dados saem por `malha consultar`, com a credencial de cada domínio.

### Criar um produto

```bash
docker compose run --rm malha-financeiro criar financeiro/inadimplencia
# edite dominios/financeiro/inadimplencia/contrato.yaml e transformacao.sql
docker compose run --rm malha-financeiro validar inadimplencia
docker compose run --rm malha-financeiro qualidade inadimplencia
```

O contrato nasce como `draft` e versão 0.1.0. Para publicar, mude para `active`. No Linux, `criar` precisa de `--user "$(id -u)"` depois de `--rm`, para gravar na sua pasta.

No SQL de um produto:

| Expressão | O que é |
|---|---|
| `origem.<tabela>` | O sistema de origem do domínio, só para leitura |
| `produto('dominio.nome')` | Outro produto, na versão e com os campos que o domínio registrou |
| `pseudonimo(texto)` | HMAC-SHA256 do identificador, com chave própria do produto |
| `getvariable('hoje')` | A data de hoje |

Para a Prevenção chegar a um paciente a partir do pseudônimo, só ela, que tem o segredo:

```bash
docker compose run --rm malha-prevencao consultar --produto cronicos-pseudonimizados \
  "SELECT DISTINCT beneficiario_id FROM origem.evento WHERE pseudonimo(CAST(beneficiario_id AS VARCHAR)) = '<pseudônimo>'"
```

### Testes

```bash
scripts/ponta-a-ponta.sh          # seção 19 com os contêineres reais; cerca de 1 minuto com as imagens prontas

# com Go 1.24, gcc e Docker (Testcontainers), em plataforma/
export DUCKDB_EXTENSOES=/tmp/duckdb && go run ./cmd/malha extensoes && go test ./...
```

O roteiro usa um projeto Compose próprio (`cuidar-e2e`, porta 18090) e apaga tudo no fim, sem tocar nos seus dados.

| Caso | Onde é verificado |
|---|---|
| T01 a T03 | Políticas em Rego e `internal/integracao`. T02 também de ponta a ponta |
| T04, T10, T11, T14, T15 | Ponta a ponta |
| T05 | `internal/contrato` |
| T06 | `internal/contrato` e ponta a ponta |
| T07, T08, T12 | `internal/integracao` e ponta a ponta |
| T09 | `internal/integracao` |
| T13 | `internal/politicas`, ponta a ponta e, no CI, o `opa test` oficial |

### O que foi medido

Num computador com Docker Desktop no Windows:

| Medida | Resultado |
|---|---|
| Memória com tudo parado | 80 a 170 MB: PostgreSQL de 42 a 126 MB, SeaweedFS cerca de 35 MB, catálogo menos de 10 MB |
| Memória de uma publicação | até 117 MB medidos, com limite de 512 MB |
| Publicar 210 mil eventos | 3 s, com o contêiner |
| Primeira carga das origens (600 mil beneficiários, 210 mil eventos) | cerca de 15 s |

---

## 28. Decisões de implementação

Onde a implementação difere da especificação, ou onde ela era omissa.

### 28.1 Malha

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| *Pipeline* | Pasta `pipeline/` em Go por produto | Só SQL: `transformacao.sql` lê a origem e os produtos | Um domínio não recompila a plataforma. O DuckDB já lê o PostgreSQL e o S3 |
| Registro | Um arquivo DuckDB no armazenamento | Um objeto JSON por fato, no *bucket* de quem o declara | Um arquivo único exigiria que todos os domínios pudessem escrevê-lo, e duas publicações juntas se perderiam |
| Campos do consumidor | Declarados | Declarados **e aplicados** na leitura por `produto()`: um campo não registrado não aparece | Só assim a lista de afetados é confiável. No exemplo 12.5, a Atuária usava dois campos que não tinha declarado |
| Endereço no SQL | `read_parquet('s3://...')` | `produto('dominio.nome')`. O endereço direto é recusado | A linhagem sai do próprio SQL |
| Uso | — | Descoberto pelos produtos da pasta que leem o dado, ou informado com `--para` | A mensagem de incompatibilidade cita produtos, e não áreas |
| Aviso (RN10) | — | Mostrado a quem publica, em `malha avisos` e no catálogo | Envio por e-mail ou chat fica como evolução |
| Retirada (RN09) | 60 dias | `malha retirar` recusa antes do prazo, sem substituta ou com consumidor registrado | A regra vira código. Falta retirar um produto inteiro, sem substituto |
| Campo obrigatório novo | A tabela não cita, o exemplo 19.4 marca como incompatível | Incompatível | Segue o exemplo |
| Contrato mudou sem mudar a versão | — | Recusado, com a menor versão aceita | Dois contratos com o mesmo número não seriam um contrato |
| Produtos | 6 na estrutura, 8 na seção 3.1 | Os 8, mais a Regulação como consumidora | O exemplo 19.4 cita a Regulação |
| Completude estimada | 0,93, sem fórmula | Fração do valor que já tinha chegado, na mesma idade, nas competências encerradas | Dá 0,93 com os dados do exemplo |
| Origens | — | 210 mil eventos em 15 meses, com valores maiores que os reais | Fecha os totais do exemplo sem pesar |

### 28.2 Segurança

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| SeaweedFS | 3.80 | 4.59 | Nos testes, a 3.80 deixou um domínio ler um produto sem permissão de duas formas: com `../` no caminho e com `CopyObject`. A 4.59 recusa as duas, e há um teste para a cópia |
| Portas do SeaweedFS | Todas na rede | Só a S3 | As outras não têm senha |
| Pseudônimo | *Hash* com segredo do produto | HMAC com chave derivada do segredo do domínio e do nome do produto | Um segredo por domínio no `.env`, e pseudônimos diferentes em cada produto |
| RN06 | Tag no contrato | Tag e verificação do formato nos dados | A tag sozinha é só uma promessa |
| Mensagens de erro | — | Sem a senha da origem nem o segredo do S3 | O DuckDB repete o endereço da conexão nos erros |

**Limites conhecidos:**

- Registrar o consumo libera a leitura na hora, inclusive de produto com dado de saúde. Em produção, os produtos `restrito` pediriam a aprovação do dono.
- A permissão do SeaweedFS vale para a versão do produto, e não para cada campo. A restrição de campos é da `malha`.
- O usuário `leitura` lê os bancos de todos os domínios. Em produção, cada domínio teria o seu usuário.
- Uma publicação troca os arquivos um a um: quem lê no meio dela pode ver meses novos e antigos juntos. O Iceberg resolveria (ADR-D02-02).

### 28.3 Ferramentas

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Go | 1.23 | 1.24 | Exigência do cliente do DuckDB |
| `go-duckdb` | `marcboeker/go-duckdb` | `duckdb/duckdb-go` | O projeto mudou de endereço, e o antigo foi descontinuado |
| Imagem da `malha` | 60 MB | 250 MB | Extensões do DuckDB embutidas |
| API HTTP | — | Metadados e verificação de contratos, com Swagger UI | O processo tem a credencial de administrador: servir dados por ele contornaria as permissões dos consumidores |
| Catálogo | Opcional | Necessário | Também cria os *buckets* e aplica as permissões |
| Limite de memória do catálogo | 64 MB | 128 MB | Folga. O uso medido fica abaixo de 10 MB |
