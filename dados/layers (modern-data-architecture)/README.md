# Pedal: a plataforma de dados de bicicletas compartilhadas (arquitetura de dados moderna por camadas)

> **Módulo 03 – Arquitetura de Gerenciamento de Dados · Unidade 1 – Componentes e características da arquitetura de dados moderna**
> Terceiro documento da série do Módulo 03. O domínio segue os serviços de bicicletas compartilhadas que já existem nas capitais brasileiras: bicicletas e estações enviam eventos o tempo todo, e esses dados precisam virar operação, cobrança e relatórios. O nome "Pedal", as estações, as pessoas, as tarifas e os valores deste documento são fictícios.
> **Linguagem:** Go (ingestão e consulta) e SQL (transformações com dbt).
> **Tecnologias (todas gratuitas, de código aberto e locais):** Go 1.24, Mosquitto (MQTT), DuckDB, DuckLake, SeaweedFS, PostgreSQL, dbt Core com dbt-duckdb, supercronic e Docker Compose.
> **Premissa de projeto:** roda num computador comum, com pouco tráfego. Componentes embutidos ou sob demanda e limites de memória: menos de 1 GB de RAM com o ambiente parado (seção 22).

**Status:** implementado e verificado com Docker Compose (Docker Desktop no Windows). Os casos T01 a T16 passam: testes em Go com PostgreSQL e SeaweedFS reais, testes das camadas com o dbt real e um roteiro de ponta a ponta que reproduz a seção 19 (de R$ 9.888,00 para R$ 3.624,00, e o alerta da Marco Zero às 08:15). Parado, o ambiente usa de 210 a 260 MB. Como rodar está na seção 27, e as diferenças em relação à especificação, na 28.

---

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [Os dados e os seus problemas](#2-os-dados-e-os-seus-problemas)
3. [Atores e consumidores](#3-atores-e-consumidores)
4. [Escopo do MVP](#4-escopo-do-mvp)
5. [Requisitos funcionais](#5-requisitos-funcionais)
6. [Regras de negócio](#6-regras-de-negócio)
7. [A arquitetura de dados moderna](#7-a-arquitetura-de-dados-moderna)
8. [Do data warehouse ao lakehouse](#8-do-data-warehouse-ao-lakehouse)
9. [As camadas: bronze, prata e ouro](#9-as-camadas-bronze-prata-e-ouro)
10. [Lote, fluxo e microlote](#10-lote-fluxo-e-microlote)
11. [Visão arquitetural da solução](#11-visão-arquitetural-da-solução)
12. [O formato de tabela: DuckLake](#12-o-formato-de-tabela-ducklake)
13. [Evolução de esquema e reprocessamento](#13-evolução-de-esquema-e-reprocessamento)
14. [Orquestração, metadados e observabilidade](#14-orquestração-metadados-e-observabilidade)
15. [Atributos de qualidade](#15-atributos-de-qualidade)
16. [ADRs](#16-adrs)
17. [Estrutura do repositório](#17-estrutura-do-repositório)
18. [Ciclos de vida](#18-ciclos-de-vida)
19. [Exemplo completo: segunda-feira na estação Marco Zero](#19-exemplo-completo-segunda-feira-na-estação-marco-zero)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Fechamento da Unidade 1](#24-fechamento-da-unidade-1)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 O negócio

O **Pedal** opera em **Recife**, com **4.000 bicicletas** (1.500 elétricas) e **300 estações**. O usuário desbloqueia a bicicleta pelo app numa estação, pedala e devolve em qualquer estação com vaga.

Para funcionar, a empresa precisa de dados para:

| Uso | Exemplo | Com que atraso pode chegar |
|---|---|---|
| **Operação** | "A estação Marco Zero vai ficar vazia em 25 minutos: mande o caminhão" | Poucos minutos |
| **Cobrança** | Duração de cada viagem, plano do usuário, multas | Até o fim do dia |
| **Manutenção** | Bicicletas com bateria fraca ou com defeito relatado | Até 1 hora |
| **Prefeitura** | Viagens por bairro, quilômetros pedalados, CO₂ evitado | Mensal |
| **Planejamento** | Onde abrir novas estações | Mensal |

### 1.2 A proposta

Uma plataforma de dados em **camadas**: o dado chega como veio, é limpo e organizado, e então é preparado para cada uso, com **um único armazenamento** barato e aberto, **transações**, **versões** e a possibilidade de **reprocessar** o histórico quando uma regra muda.

---

## 2. Os dados e os seus problemas

### 2.1 O volume

| Fonte | Frequência | Eventos por dia |
|---|---|---|
| GPS das bicicletas em viagem | a cada 30 s (18.000 viagens × 44 pontos em média) | 792.000 |
| Estado das estações (vagas, bicicletas, energia) | a cada 60 s × 300 estações | 432.000 |
| Bateria das elétricas | a cada 5 min × 1.500 bicicletas | 432.000 |
| Retiradas e devoluções nas docas | por viagem (início e fim) | 36.000 |
| **Total** | | **1.692.000** |

Em média, **cerca de 1.175 eventos por minuto**, com picos de 3 vezes isso no horário de ida e volta do trabalho. Em JSON, cerca de 300 bytes por evento: **cerca de 508 MB por dia** brutos. Em Parquet comprimido, cerca de um décimo: **cerca de 50 MB por dia**, ou **1,5 GB por mês**.

É pouco para os padrões de *big data*, e por isso o Pedal cabe num computador comum. Mas os **problemas** são os mesmos de qualquer plataforma de dados moderna.

### 2.2 Os problemas

| Problema | Exemplo real |
|---|---|
| **Duplicados** | A estação perde a conexão, guarda os eventos e, quando volta, reenvia tudo, inclusive o que já tinha chegado |
| **Fora de ordem** | O GPS de uma viagem chega depois da devolução, porque a bicicleta estava sem sinal |
| **Errados** | O GPS "pula" para o meio do mar por erro de posicionamento |
| **Incompletos** | Viagem sem devolução: o usuário largou a bicicleta fora da estação |
| **Esquema que muda** | As bicicletas novas mandam a temperatura da bateria. As antigas, não |
| **Usos diferentes** | A operação quer o estado agora. A prefeitura quer o mês fechado |
| **Regras que mudam** | A regra de "viagem abandonada" foi corrigida, e o histórico precisa ser recalculado |

---

## 3. Atores e consumidores

| Ator | Usa |
|---|---|
| **Bicicletas e estações** | Publicam eventos por MQTT |
| **Operação** (despachante dos caminhões de rebalanceamento) | Painel de previsão por estação |
| **Faturamento** | Viagens fechadas e cobranças do dia |
| **Manutenção** | Lista de bicicletas com problema |
| **Prefeitura** | Relatório mensal |
| **Time de dados** (3 pessoas) | Mantém a plataforma, as camadas e as regras |

O Pedal é uma empresa pequena, com um domínio só. Por isso a plataforma é **centralizada**, como no Ordenha (dados/01), e não uma malha de dados como no Cuidar (dados/02).

---

## 4. Escopo do MVP

### 4.1 Dentro do escopo

- Ingestão por MQTT, com gravação em microlotes de 1 minuto na camada **bronze** (Go)
- Camada **prata**: eventos limpos, sem duplicados, viagens montadas
- Camada **ouro**: previsão de saldo por estação, viagens para cobrança, manutenção, indicadores mensais
- Formato de tabela com transações, versões e viagem no tempo (DuckLake)
- Reprocessamento do histórico a partir do bronze
- API de consulta para o painel da operação (Go)

### 4.2 Fora do escopo

| Item | Por quê |
|---|---|
| Cobrança no cartão | O sistema de pagamentos recebe as viagens fechadas |
| Previsão com aprendizado de máquina | A previsão usa média histórica. IA entra na Unidade 3 |
| Painéis de BI | O consumo é por API e por SQL. Uma ferramenta de BI pode ler a camada ouro |
| Processamento de fluxo com estado (Flink, Kafka Streams) | Microlotes de 1 minuto bastam (seção 10) |

---

## 5. Requisitos funcionais

| ID | Requisito | Camada |
|---|---|---|
| RF01 | Receber eventos de bicicletas e estações e guardá-los sem perda | Bronze |
| RF02 | Remover duplicados e eventos inválidos, padronizar tipos e fusos | Prata |
| RF03 | Montar viagens a partir de retirada, pontos de GPS e devolução | Prata |
| RF04 | Detectar e fechar viagens abandonadas | Prata |
| RF05 | Prever o saldo de bicicletas por estação para os próximos 60 minutos | Ouro |
| RF06 | Calcular a cobrança de cada viagem | Ouro |
| RF07 | Listar bicicletas para manutenção | Ouro |
| RF08 | Gerar os indicadores mensais da prefeitura | Ouro |
| RF09 | Reprocessar prata e ouro a partir do bronze | Todas |
| RF10 | Consultar uma tabela como estava numa data passada | Todas |

---

## 6. Regras de negócio

### Eventos

- **RN01: identidade do evento.** Todo evento tem `evento_id` (gerado no equipamento). Dois eventos com o mesmo `evento_id` são o mesmo evento.
- **RN02: GPS plausível.** Um ponto de GPS que exigiria velocidade acima de **45 km/h** em relação ao ponto anterior da mesma viagem é inválido.
- **RN03: atraso aceito.** Eventos com até **6 horas** de atraso entram no processamento normal. Mais que isso, só no reprocessamento noturno.

### Viagens

- **RN04: viagem.** Uma viagem começa na retirada e termina na devolução numa estação.
- **RN05: viagem abandonada (regra corrigida em maio de 2027).** Sem devolução, a viagem é encerrada no **último ponto de GPS com movimento, mais 10 minutos**. *Regra anterior: encerrava 3 horas depois da retirada.*
- **RN06: distância.** Soma dos trechos entre pontos de GPS válidos.

### Tarifas (fictícias)

- **RN07: plano avulso.** R$ 8,00 a cada **60 minutos iniciados**.
- **RN08: assinantes** têm os primeiros 45 minutos de cada viagem incluídos no plano.

### Operação

- **RN09: previsão de saldo.** Saldo previsto = bicicletas agora + (devoluções médias − retiradas médias por minuto) × minutos, com as médias das **8 últimas semanas**, no mesmo dia da semana e na mesma faixa de 30 minutos.
- **RN10: alerta de estação vazia.** Alerta quando a previsão chega a zero em menos de 30 minutos.

---

## 7. A arquitetura de dados moderna

### 7.1 Os componentes

A arquitetura de dados moderna se organiza em **componentes** com responsabilidades separadas, que podem ser trocados de forma independente:

| Componente | Responsabilidade | No Pedal |
|---|---|---|
| **Fontes** | Gerar os dados | Bicicletas, estações, app |
| **Ingestão** | Trazer os dados para a plataforma sem perda | Serviço Go assinando MQTT |
| **Armazenamento** | Guardar barato, durável e em formato aberto | SeaweedFS (compatível com S3) com arquivos Parquet |
| **Formato de tabela** | Dar transações, esquema e versões aos arquivos | DuckLake |
| **Processamento** | Transformar os dados entre as camadas | DuckDB, executado pelo dbt |
| **Transformação e modelagem** | Regras de limpeza e de negócio, testadas e documentadas | dbt |
| **Orquestração** | Rodar as etapas na ordem e no horário certos | supercronic dentro do contêiner do dbt |
| **Consumo** | Entregar o dado a cada uso | API Go, SQL direto, arquivos para a prefeitura |
| **Metadados e governança** | Saber o que existe, de onde veio, com que qualidade | Documentação do dbt e catálogo do DuckLake (seção 14) |
| **Observabilidade** | Saber se os dados estão chegando e certos | Testes do dbt, métricas da ingestão |

### 7.2 As características

| Característica | O que significa | No Pedal |
|---|---|---|
| **Armazenamento separado do processamento** | Os dados ficam num lugar, e qualquer motor pode processá-los | Arquivos no S3. DuckDB hoje. Spark ou Trino amanhã, se precisar |
| **Formatos abertos** | Nenhum dado preso num banco proprietário | Parquet e um catálogo em PostgreSQL |
| **Elasticidade** | Usar recurso só quando há trabalho | Transformações sob demanda, nada processando parado |
| **Imutabilidade da origem** | O dado bruto não é alterado nem apagado | Bronze só recebe inserções |
| **Reprocessamento** | Recalcular o histórico quando uma regra muda | Prata e ouro reconstruídos a partir do bronze |
| **Transformação como código** | Regras versionadas, testadas e revisadas | Modelos dbt no Git |
| **Dados para vários usos** | Um armazenamento serve operação, cobrança e relatórios | Camada ouro com uma tabela por uso |

---

## 8. Do data warehouse ao lakehouse

### 8.1 As três gerações

| Geração | Ideia | Pontos fortes | Pontos fracos |
|---|---|---|---|
| **Data warehouse** (anos 1990) | Banco analítico com esquema definido antes de carregar (ETL) | Transações, desempenho, SQL, confiabilidade | Caro, armazenamento e processamento juntos, ruim para dados semiestruturados, formato fechado |
| **Data lake** (anos 2010) | Arquivos baratos em formato aberto, esquema definido na leitura | Barato, guarda qualquer dado, vários motores | Sem transações, sem controle de esquema, vira um "pântano de dados" |
| **Lakehouse** (2020 em diante) | Arquivos abertos no *lake* com uma **camada de tabela** por cima que dá transações, esquema e versões | O melhor dos dois: barato e aberto, mas confiável | Mais uma camada para entender e operar |

Os detalhes de *data warehouse*, *data lake*, ETL e ELT ficam para o **dados/05**. Aqui importa a ideia central do *lakehouse*: **um formato de tabela** sobre arquivos abertos.

### 8.2 O que um formato de tabela acrescenta

Um diretório de arquivos Parquet sozinho não sabe:

- quais arquivos formam a versão atual da tabela;
- se uma escrita terminou ou parou no meio;
- qual era o esquema ontem;
- como estava a tabela antes de um reprocessamento.

Um **formato de tabela** guarda essas informações (os **metadados da tabela**) e garante:

| Garantia | O que permite no Pedal |
|---|---|
| **Transações ACID** | Um microlote é gravado inteiro ou não é gravado. Quem lê nunca vê metade |
| **Versões (*snapshots*)** | Cada escrita cria uma versão nova da tabela |
| **Viagem no tempo** | Consultar a tabela como estava numa versão ou data passada |
| **Evolução de esquema** | Acrescentar uma coluna sem reescrever os dados antigos |
| **Exclusão e atualização** | Necessárias para a LGPD (seção 20), mesmo com arquivos imutáveis |

Os formatos mais usados no mercado são **Apache Iceberg**, **Delta Lake** e **Apache Hudi**. O Pedal usa o **DuckLake**, mais recente e mais leve (seção 12 e ADR-D03-02).

---

## 9. As camadas: bronze, prata e ouro

### 9.1 A arquitetura *medallion*

```mermaid
flowchart LR
    src(["Bicicletas e estações<br/>MQTT"])
    subgraph bronze ["Bronze: como chegou"]
        b1[("eventos_brutos<br/>só inserções, payload original")]
    end
    subgraph prata ["Prata: limpo e organizado"]
        s1[("eventos<br/>sem duplicados, tipados")]
        s2[("pontos_gps_validos")]
        s3[("viagens")]
        s4[("estado_estacoes")]
    end
    subgraph ouro ["Ouro: pronto para cada uso"]
        g1[("previsao_saldo_estacao")]
        g2[("cobranca_viagens")]
        g3[("manutencao_bicicletas")]
        g4[("indicadores_mensais_prefeitura")]
    end
    src --> b1 --> s1
    s1 --> s2 & s3 & s4
    s2 --> s3
    s3 --> g2 & g4
    s4 --> g1
    s3 --> g1
    s1 --> g3
```

### 9.2 O que cada camada faz e não faz

| | **Bronze** | **Prata** | **Ouro** |
|---|---|---|---|
| **Propósito** | Guardar tudo o que chegou, como chegou | Dado confiável e reutilizável | Dado pronto para um uso específico |
| **Transformação** | Nenhuma no conteúdo. Só acrescenta metadados de recebimento | Limpeza, tipos, duplicados, validação, montagem de entidades (viagem) | Agregações e regras de negócio de cada consumidor |
| **Esquema** | Flexível: o *payload* é guardado como JSON | Definido e controlado | Definido para o consumidor |
| **Quem lê** | Só a plataforma (e o reprocessamento) | Time de dados, analistas | Operação, faturamento, manutenção, prefeitura |
| **Alterações** | **Nunca**: só inserção | Reconstruível a partir do bronze | Reconstruível a partir da prata |
| **Retenção** | 2 anos (fonte de reprocessamento) | 2 anos | Conforme o uso |
| **Qualidade exigida** | Completude da ingestão | Unicidade, validade, integridade | Regras de negócio, consistência com a prata |

### 9.3 Por que não ir direto da fonte para o ouro

| Sem bronze | Com bronze |
|---|---|
| Um erro na regra de limpeza perde o dado original para sempre | Corrige-se a regra e reprocessa |
| Não dá para provar o que o equipamento enviou | O *payload* original está guardado |
| Cada consumidor limpa do seu jeito | A prata limpa uma vez para todos |

| Sem prata | Com prata |
|---|---|
| A lógica de "montar viagem" é repetida na cobrança, na prefeitura e na operação | É feita uma vez e reutilizada |
| Duplicados tratados em cada tabela ouro, cada uma de um jeito | Um lugar só |

---

## 10. Lote, fluxo e microlote

### 10.1 As arquiteturas

| Arquitetura | Ideia | Custo |
|---|---|---|
| **Lote** | Processa tudo de tempos em tempos (de hora em hora, de dia em dia) | Simples, mas atrasado |
| **Lambda** | Dois caminhos: um de **fluxo** (rápido e aproximado) e um de **lote** (lento e exato), juntos na hora de servir | Duas implementações da mesma regra, que divergem |
| **Kappa** | Só fluxo. Reprocessar é reler o fluxo desde o começo | Exige plataforma de fluxo com retenção longa e processamento com estado |
| **Microlote sobre *lakehouse*** | Lotes pequenos e frequentes (1 minuto), com o *lakehouse* como fonte de verdade e de reprocessamento | Atraso de minutos, uma implementação só |

### 10.2 A escolha do Pedal

O uso mais urgente, a operação, precisa de dados com **poucos minutos** de atraso, e não de milissegundos: um caminhão leva 15 minutos para chegar a uma estação. Por isso:

| Etapa | Frequência | Atraso típico |
|---|---|---|
| Ingestão para o bronze | Microlote a cada **1 minuto** | até 1 min |
| Bronze → prata → ouro operacional | A cada **5 minutos** (incremental) | até 6 min |
| Ouro de cobrança | A cada 5 min, fechamento à meia-noite | — |
| Reprocessamento de atrasados (RN03) e compactação | Todo dia às 03:00 | — |
| Ouro da prefeitura | Mensal | — |

Uma **implementação só** de cada regra (no dbt), sem caminho rápido separado: o problema da arquitetura Lambda não existe aqui.

---

## 11. Visão arquitetural da solução

### 11.1 Topologia

```mermaid
flowchart LR
    eq(["4.000 bicicletas<br/>300 estações"])
    mq["Mosquitto<br/>broker MQTT"]

    subgraph plataforma ["Plataforma Pedal"]
        ing["ingestao (Go)<br/>assina MQTT<br/>microlote a cada 1 min<br/>DuckDB embutido"]
        trf["transformacao<br/>dbt + DuckDB<br/>supercronic: 5 min e 03:00"]
        con["consulta (Go)<br/>API do painel<br/>DuckDB embutido (só leitura)"]
    end

    subgraph lake ["Lakehouse"]
        cat[("PostgreSQL<br/>catálogo do DuckLake<br/>(metadados das tabelas)")]
        s3[("SeaweedFS (S3)<br/>arquivos Parquet<br/>bronze, prata, ouro")]
    end

    op([Operação])
    fat["Faturamento"]
    pref([Prefeitura])

    eq -->|"MQTT"| mq --> ing
    ing -->|"INSERT (transação)"| cat & s3
    trf --> cat & s3
    con --> cat & s3
    op --> con
    fat -->|"SQL na camada ouro"| s3
    trf -->|"arquivo mensal"| pref
```

**O ponto central:** três processos (ingestão, transformação e consulta) usam **o mesmo** *lakehouse*, cada um com o seu DuckDB **embutido**. Não há servidor de banco analítico: o "banco" é o catálogo (PostgreSQL pequeno) mais os arquivos (SeaweedFS). É a **separação entre armazenamento e processamento** na prática.

### 11.2 Diagrama de entidades do domínio

```mermaid
classDiagram
    direction LR

    class Bicicleta {
        +string id
        +bool eletrica
        +string modelo
        +int versaoFirmware
    }
    class Estacao {
        +int id
        +string nome
        +string bairro
        +float latitude
        +float longitude
        +int docas
    }
    class Evento {
        +string eventoId
        +TipoEvento tipo
        +string origemId
        +time ocorridoEm
        +time recebidoEm
        +json payload
    }
    class PontoGps {
        +string viagemId
        +time instante
        +float latitude
        +float longitude
        +bool valido
        +string motivoInvalido
    }
    class Viagem {
        +string id
        +string bicicletaId
        +string usuarioPseudonimo
        +int estacaoOrigem
        +int estacaoDestino
        +time inicio
        +time fim
        +FimViagem tipoFim
        +float distanciaKm
    }
    class EstadoEstacao {
        +int estacaoId
        +time instante
        +int bicicletas
        +int vagas
    }
    class PrevisaoSaldo {
        +int estacaoId
        +time calculadaEm
        +int bicicletasAgora
        +float saldoPorMinuto
        +time vaziaEm
        +bool alerta
    }
    class Cobranca {
        +string viagemId
        +int minutos
        +string plano
        +decimal valor
        +string regraVersao
    }

    Evento ..> PontoGps : gera
    Evento ..> Viagem : monta
    Evento ..> EstadoEstacao : gera
    Bicicleta "1" --> "*" Viagem
    Estacao "1" --> "*" Viagem : origem e destino
    Viagem "1" *-- "*" PontoGps
    Estacao "1" --> "*" EstadoEstacao
    Estacao "1" --> "*" PrevisaoSaldo
    Viagem "1" --> "0..1" Cobranca
```

### 11.3 Diagrama de entidades persistidas (as tabelas do *lakehouse*)

```mermaid
erDiagram
    EVENTOS_BRUTOS ||--|| EVENTOS : limpa
    EVENTOS ||--o{ PONTOS_GPS : gera
    EVENTOS ||--o{ VIAGENS : monta
    VIAGENS ||--o{ PONTOS_GPS : contem
    EVENTOS ||--o{ ESTADO_ESTACOES : gera
    VIAGENS ||--o| COBRANCA_VIAGENS : cobra
    ESTADO_ESTACOES ||--o{ PREVISAO_SALDO_ESTACAO : alimenta

    EVENTOS_BRUTOS {
        varchar evento_id "bronze"
        varchar topico
        json payload
        timestamptz recebido_em
        varchar lote_id
    }
    EVENTOS {
        varchar evento_id PK "prata"
        varchar tipo
        varchar origem_id
        timestamptz ocorrido_em
        timestamptz recebido_em
        date dia "partição"
    }
    PONTOS_GPS {
        varchar viagem_id "prata"
        timestamptz instante
        double latitude
        double longitude
        boolean valido
        varchar motivo_invalido
    }
    VIAGENS {
        varchar viagem_id PK "prata"
        varchar bicicleta_id
        varchar usuario_pseudonimo
        int estacao_origem
        int estacao_destino
        timestamptz inicio
        timestamptz fim
        varchar tipo_fim
        double distancia_km
        varchar regra_abandono_versao
    }
    ESTADO_ESTACOES {
        int estacao_id "prata"
        timestamptz instante
        int bicicletas
        int vagas
    }
    PREVISAO_SALDO_ESTACAO {
        int estacao_id "ouro"
        timestamptz calculada_em
        int bicicletas_agora
        double saldo_por_minuto
        timestamptz vazia_em
        boolean alerta
    }
    COBRANCA_VIAGENS {
        varchar viagem_id PK "ouro"
        int minutos
        varchar plano
        decimal valor
        varchar regra_versao
    }
```

**Observações:**

- `EVENTOS_BRUTOS` não tem chave: guarda **tudo**, inclusive duplicados. A unicidade é garantida na prata.
- `EVENTOS` é particionada por `dia`, para que as transformações incrementais e as consultas leiam só os arquivos necessários.
- `VIAGENS.regra_abandono_versao` e `COBRANCA_VIAGENS.regra_versao` registram **qual versão da regra** gerou cada linha. É o que permite comparar antes e depois de um reprocessamento.
- O usuário aparece só como `usuario_pseudonimo` nas camadas analíticas (seção 20).

### 11.4 Sequência: do evento ao alerta da operação

```mermaid
sequenceDiagram
    autonumber
    participant E as Estação Marco Zero
    participant M as Mosquitto
    participant I as ingestao (Go)
    participant L as DuckLake (catálogo + S3)
    participant T as transformacao (dbt)
    participant C as consulta (Go)
    participant O as Operação

    E->>M: publica estado (bicicletas, vagas) a cada 60 s
    M->>I: entrega (QoS 1)
    I->>I: acumula em memória até 1 min
    I->>L: INSERT do microlote em bronze.eventos_brutos (uma transação)
    Note over T: a cada 5 minutos
    T->>L: dbt build --select prata+ ouro_operacional (incremental)
    L-->>T: nova versão de prata e ouro
    O->>C: GET /estacoes/marco-zero/previsao
    C->>L: lê ouro.previsao_saldo_estacao (última versão)
    C-->>O: vazia às 08:15, alerta
```

---

## 12. O formato de tabela: DuckLake

### 12.1 Como funciona

O **DuckLake** (MIT, lançado em 2025 pela equipe do DuckDB) é um formato de tabela *lakehouse* com uma ideia simples: os **dados** ficam em arquivos **Parquet** no armazenamento de objetos, e os **metadados** (quais arquivos formam cada versão de cada tabela, esquemas, estatísticas) ficam num **banco SQL comum**, e não em arquivos de metadados espalhados.

| | Iceberg e Delta Lake | DuckLake |
|---|---|---|
| Dados | Parquet no armazenamento | Parquet no armazenamento |
| Metadados | Arquivos JSON e Avro no armazenamento, mais um catálogo | Tabelas num banco SQL (PostgreSQL, SQLite ou DuckDB) |
| Transações | Pelo protocolo de arquivos e pelo catálogo | Pelas transações do próprio banco de metadados |
| Motores | Spark, Trino, Flink, DuckDB e muitos outros | DuckDB (por enquanto) |
| Maturidade | Anos de uso em produção | Recente (2025) |

### 12.2 Anexando o *lakehouse*

Os três processos usam o mesmo comando para "abrir" o *lakehouse*:

```sql
INSTALL ducklake; INSTALL httpfs; INSTALL postgres;
LOAD ducklake; LOAD httpfs;

CREATE SECRET armazenamento (
    TYPE s3, KEY_ID getenv('S3_CHAVE'), SECRET getenv('S3_SEGREDO'),
    ENDPOINT 'armazenamento:8333', URL_STYLE 'path', USE_SSL false
);

ATTACH 'ducklake:postgres:host=catalogo dbname=pedal user=lago password=...' AS lago
    (DATA_PATH 's3://lago/');

USE lago;
```

### 12.3 Viagem no tempo

```sql
-- a tabela de cobrança como está agora
SELECT SUM(valor) FROM ouro.cobranca_viagens WHERE dia BETWEEN '2027-04-10' AND '2027-05-09';

-- a mesma consulta na versão anterior ao reprocessamento
SELECT SUM(valor) FROM ouro.cobranca_viagens AT (VERSION => 41872)
WHERE dia BETWEEN '2027-04-10' AND '2027-05-09';

-- ou por data
SELECT SUM(valor) FROM ouro.cobranca_viagens AT (TIMESTAMP => TIMESTAMPTZ '2027-05-10 06:00:00-03')
WHERE dia BETWEEN '2027-04-10' AND '2027-05-09';

-- o histórico de versões da tabela
SELECT * FROM ducklake_snapshots('lago');
```

### 12.4 Manutenção

Cada microlote da ingestão cria uma versão nova e um arquivo Parquet pequeno: 1.440 por dia. Arquivos pequenos demais deixam as leituras lentas. A transformação noturna (03:00) roda:

| Tarefa | Comando | Efeito |
|---|---|---|
| Compactar | `CALL ducklake_merge_adjacent_files('lago')` | Junta arquivos pequenos em arquivos maiores |
| Expirar versões antigas | `CALL ducklake_expire_snapshots('lago', older_than => now() - INTERVAL 30 DAYS)` | Viagem no tempo limitada a 30 dias |
| Limpar arquivos órfãos | `CALL ducklake_cleanup_old_files('lago', older_than => now() - INTERVAL 30 DAYS)` | Libera espaço |

Os nomes das funções seguem a documentação do DuckLake no momento da escrita e devem ser conferidos na versão usada, porque o formato é recente e ainda muda.

---

## 13. Evolução de esquema e reprocessamento

### 13.1 Um campo novo nas bicicletas

Em abril de 2027, as **bicicletas elétricas do lote novo** passam a enviar `temperatura_bateria_c` no evento de bateria. As antigas não enviam.

| Camada | O que acontece |
|---|---|
| Bronze | Nada muda: o *payload* é JSON. O campo novo simplesmente está lá nos eventos novos |
| Prata | O modelo do dbt passa a extrair `payload->>'temperatura_bateria_c'`. Para o lote antigo, o valor é nulo. `ALTER TABLE ... ADD COLUMN` no DuckLake, sem reescrever os arquivos antigos |
| Ouro | `manutencao_bicicletas` ganha uma regra nova: temperatura acima de 55 °C vira alerta, só para quem envia o campo |

Nenhuma bicicleta antiga quebrou, e nenhum arquivo antigo foi reescrito.

### 13.2 Reprocessamento

O bronze guarda o *payload* original. Quando uma regra muda, prata e ouro são **reconstruídos** a partir dele:

```bash
# reprocessar 30 dias com a regra nova de viagem abandonada
dbt build --select prata.viagens+ --full-refresh --vars '{"desde": "2027-04-10", "ate": "2027-05-09"}'

# o mesmo período, relendo os payloads do bronze
dbt build --select prata.eventos+ --vars '{"desde": "2027-04-10", "ate": "2027-05-09"}'
```

Com `desde` e `ate`, só esses dias são trocados, mesmo com `--full-refresh`.

| Garantia | Como |
|---|---|
| O consumidor nunca vê dados pela metade | Cada tabela é trocada numa transação. Até o fim dela, a leitura vê a versão anterior |
| Dá para comparar antes e depois | Viagem no tempo (seção 12.3) e coluna `regra_versao` |
| Dá para voltar atrás | Consultar a versão anterior e, se for o caso, regravá-la |

---

## 14. Orquestração, metadados e observabilidade

### 14.1 Orquestração leve

Ferramentas de orquestração completas (Airflow, Dagster) são gratuitas, mas sobem servidor web, banco e agendador, com centenas de MB de RAM. Para 3 tarefas periódicas, o Pedal usa o **supercronic** (MIT), um agendador do tipo *cron* feito para contêineres, dentro do próprio contêiner do dbt:

```text
# docker/transformacao/crontab
# The dbt here is docker/transformacao/dbt, which runs one command at a time.
*/5 * * * * dbt build --select tag:operacional
0 3 * * *   dbt build --select tag:noturno --vars '{"atrasados": true}' && dbt run-operation manutencao_lago && dbt docs generate
0 6 1 * *   dbt build --select tag:mensal
```

O dbt cuida da **ordem** entre os modelos (pelas referências entre eles). O supercronic cuida do **horário**. Se o número de tarefas crescer, ou surgirem dependências entre sistemas diferentes, um orquestrador completo vira a escolha certa (ADR-D03-04).

### 14.2 Metadados

| Metadado | Onde está |
|---|---|
| Esquemas, versões, arquivos, estatísticas de cada tabela | Catálogo do DuckLake (PostgreSQL) |
| Descrição, dono e testes de cada modelo | `schema.yml` do dbt |
| Linhagem entre modelos | Grafo do dbt (`dbt docs generate`, página estática) |
| Execuções e resultados de testes | Tabela `plataforma.execucoes`, no próprio *lakehouse* |

A documentação do dbt é gerada como **página estática** e servida pelo serviço de consulta: nenhum servidor de catálogo a mais (o catálogo completo foi tema do dados/01).

### 14.3 Observabilidade dos dados

| Sinal | Regra | Ação |
|---|---|---|
| **Atualidade** | Último microlote no bronze com mais de 3 minutos | Alerta: a ingestão parou |
| **Volume** | Eventos dos últimos 15 minutos menos que 50% da média do mesmo horário | Alerta: fonte com problema |
| **Duplicados** | Taxa de duplicados acima de 5% numa hora | Aviso: alguma estação reenviando |
| **GPS inválido** | Acima de 2% dos pontos | Aviso: problema de GPS num lote de bicicletas |
| **Testes do dbt** | Qualquer teste com `severity: error` falhando | A camada ouro não é atualizada. O consumidor vê a última versão boa |

---

## 15. Atributos de qualidade

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Atualidade: alerta da operação**

| Parte | Valor |
|---|---|
| Fonte | Estações |
| Estímulo | Estado de cada estação a cada 60 s |
| Artefato | Ingestão, transformação operacional |
| Ambiente | Horário de pico |
| Resposta | Previsão de saldo atualizada |
| Medida | No máximo 6 minutos entre o evento e a previsão |

**Integridade: estação reenviando**

| Parte | Valor |
|---|---|
| Fonte | Estação que reiniciou |
| Estímulo | 3.200 eventos reenviados |
| Artefato | Prata |
| Ambiente | Operação normal |
| Resposta | Duplicados descartados pelo `evento_id` |
| Medida | Zero duplicados na prata. Bronze com todos os eventos recebidos |

**Modificabilidade: regra corrigida**

| Parte | Valor |
|---|---|
| Fonte | Faturamento |
| Estímulo | Correção da regra de viagem abandonada |
| Artefato | Prata e ouro |
| Ambiente | Produção |
| Resposta | 30 dias reprocessados a partir do bronze |
| Medida | Sem pedir dados às bicicletas, sem parar a leitura dos consumidores, comparação antes e depois disponível |

**Uso de recursos (premissa deste ambiente)**

| Parte | Valor |
|---|---|
| Fonte | Desenvolvedor |
| Estímulo | Sobe o ambiente |
| Artefato | Docker Compose |
| Ambiente | Notebook com 8 GB |
| Resposta | Ambiente pronto |
| Medida | Menos de 1 GB de RAM parado, menos de 1,5 GB durante uma transformação |

---

## 16. ADRs

### ADR-D03-01: arquitetura *medallion* sobre *lakehouse*

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Dados brutos com duplicados, atrasos e erros. Vários consumidores. Regras que mudam e exigem reprocessamento. |
| **Decisão** | Três camadas (bronze, prata, ouro) num *lakehouse*: arquivos Parquet abertos com um formato de tabela transacional. |
| **Alternativas** | **Banco relacional único (PostgreSQL):** simples, mas mistura dado bruto e tratado, e um reprocessamento grande disputa recursos com a operação. **Data warehouse em nuvem:** pago. **Data lake sem formato de tabela:** sem transações nem versões, e os consumidores veriam escritas pela metade. |
| **Consequências** | (+) Reprocessamento, versões, formato aberto, um armazenamento para todos os usos. (−) Mais conceitos para o time. Manutenção de arquivos pequenos. |

### ADR-D03-02: DuckLake como formato de tabela

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita, com reavaliação em 6 meses |
| **Contexto** | Ambiente local e leve, volume pequeno (1,5 GB por mês), um motor de processamento só. |
| **Decisão** | DuckLake, com o catálogo num PostgreSQL e os dados no SeaweedFS. |
| **Alternativas** | **Apache Iceberg** (Apache 2.0): o padrão de fato do mercado, aceito por quase todos os motores. Exige um catálogo (REST, como Lakekeeper ou Nessie) e, para escrita completa, um motor como Spark ou Trino, com vários GB de RAM. **Delta Lake** (Apache 2.0): maduro, muito ligado ao Spark. A biblioteca `delta-rs` permite usá-lo sem Spark, mas a escrita a partir do DuckDB ainda é limitada. **Apache Hudi:** forte em atualizações frequentes, pesado para este caso. |
| **Por que o DuckLake aqui** | Mesmo modelo de tabela (transações, versões, viagem no tempo, evolução de esquema), com um PostgreSQL pequeno no lugar de um catálogo e de um motor pesados. |
| **Riscos** | Formato recente, com mudanças entre versões e suporte só no DuckDB. Mitigação: os dados são **Parquet comum**, legíveis por qualquer ferramenta, e a migração para Iceberg é possível sem reprocessar o bronze. |
| **Consequências** | (+) Lakehouse completo com menos de 1 GB de RAM. (−) Dependência de um projeto novo. Reavaliar quando houver mais motores ou mais volume. |

### ADR-D03-03: microlotes de 1 minuto, sem processamento de fluxo

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Ingestão em microlotes de 1 minuto. Transformações incrementais a cada 5 minutos. |
| **Alternativas** | **Kafka + Flink (Kappa):** atraso de segundos, mas dois sistemas pesados e processamento com estado, para um uso (a operação) que aceita minutos. **Lambda:** duas implementações das mesmas regras. |
| **Consequências** | (+) Uma implementação de cada regra. Leve. (−) Atraso de até 6 minutos. Se surgir um uso de segundos, a ingestão em Go já recebe os eventos em tempo real e pode servir esse caso à parte. |

### ADR-D03-04: supercronic em vez de um orquestrador completo

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | supercronic (MIT) dentro do contêiner do dbt para 3 tarefas periódicas. O dbt resolve a ordem entre modelos. |
| **Alternativas** | **Apache Airflow** e **Dagster** (gratuitos): interface, novas tentativas, histórico, dependências entre sistemas. Pedem servidor e banco próprios. Ficam como evolução quando houver mais tarefas e dependências externas. |

### ADR-D03-05: MQTT com Mosquitto na entrada, ingestão em Go

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Bicicletas e estações publicam por MQTT num Mosquitto (EPL/EDL, gratuito, poucos MB de RAM). Um serviço Go assina os tópicos e grava os microlotes no bronze com o DuckDB embutido. |
| **Por que MQTT** | É o protocolo padrão para equipamentos com rede móvel instável: leve, com níveis de garantia de entrega (QoS) e sessões que guardam mensagens durante quedas. |
| **Por que Go** | Concorrência simples para receber e acumular mensagens, binário único, pouca memória. |
| **Alternativas** | **Kafka:** já usado em outros documentos da série, e mais pesado. Como fila entre o MQTT e o bronze, seria útil com vários consumidores em tempo real. **Gravar direto no bronze a cada evento:** milhões de transações e arquivos minúsculos. |

---

## 17. Estrutura do repositório

```
layers (modern-data-architecture)/
├── docker-compose.yml
├── go.mod                                um módulo Go para os três programas
├── servicos/
│   ├── comum/
│   │   ├── lago/                         DuckDB embutido e ATTACH do DuckLake
│   │   ├── relogio/                      relógio com deslocamento, para o exemplo de 2027
│   │   └── saude/
│   ├── ingestao/
│   │   ├── cmd/ingestao/main.go
│   │   └── internal/
│   │       ├── mqtt/                     assinatura (paho), QoS 1, sessão persistente
│   │       ├── lote/                     acumulador com limite de tempo e de tamanho
│   │       ├── bronze/                   INSERT do microlote numa transação
│   │       ├── metricas/                 eventos, microlotes, falhas, espera
│   │       └── integracao/               testes com PostgreSQL e SeaweedFS reais
│   └── consulta/
│       ├── cmd/consulta/main.go
│       └── internal/
│           ├── api/                      rotas, OpenAPI, Swagger UI e /docs
│           └── ouro/                     leitura da camada ouro
├── simulador/                            bicicletas, estações e app publicando MQTT; exemplo da seção 19
├── transformacao/                        (dbt)
│   ├── dbt_project.yml, profiles.yml
│   ├── seeds/                            cadastro de estações e bicicletas
│   ├── models/
│   │   ├── prata/                        eventos_lidos, eventos, pontos_gps, viagens, estado_estacoes
│   │   ├── ouro/                         previsao_saldo_estacao, cobranca_viagens, manutencao_bicicletas,
│   │   │                                 indicadores_mensais_prefeitura
│   │   └── plataforma/sinais.sql         volume, duplicados e GPS inválido
│   ├── macros/                           janela de reprocessamento, troca em transação, manutenção, exclusão (LGPD)
│   ├── tests/generic/                    chave_unica e regra
│   └── testes/                           pytest: o projeto dbt sobre um DuckLake em arquivo
├── docker/                               Dockerfiles e inicialização de cada contêiner
└── scripts/ponta-a-ponta.sh              seção 19 com os contêineres reais
```

---

## 18. Ciclos de vida

### 18.1 Um evento pelas camadas

```mermaid
stateDiagram-v2
    [*] --> PUBLICADO: equipamento publica no MQTT
    PUBLICADO --> EM_LOTE: ingestão recebe (QoS 1)
    EM_LOTE --> BRONZE: microlote gravado (transação)
    BRONZE --> DESCARTADO_DUPLICADO: evento_id já existe na prata
    BRONZE --> PRATA: limpo e tipado
    PRATA --> PRATA_INVALIDO: GPS implausível (guardado e marcado)
    PRATA --> OURO: agregado para um uso
    OURO --> [*]
    DESCARTADO_DUPLICADO --> [*]
    PRATA_INVALIDO --> [*]
```

O evento duplicado e o GPS inválido **continuam no bronze**. "Descartado" vale só para a prata e o ouro.

### 18.2 Viagem

```mermaid
stateDiagram-v2
    [*] --> EM_ANDAMENTO: retirada na doca
    EM_ANDAMENTO --> FINALIZADA: devolução numa estação
    EM_ANDAMENTO --> ABANDONADA: sem devolução (RN05: último movimento + 10 min)
    FINALIZADA --> COBRADA
    ABANDONADA --> COBRADA
    COBRADA --> RECALCULADA: reprocessamento com regra nova
    RECALCULADA --> COBRADA
    COBRADA --> [*]
```

### 18.3 Versão de uma tabela

```mermaid
stateDiagram-v2
    [*] --> ATUAL: escrita confirmada (nova versão)
    ATUAL --> HISTORICA: outra escrita cria a versão seguinte
    HISTORICA --> EXPIRADA: mais de 30 dias (ducklake_expire_snapshots)
    EXPIRADA --> REMOVIDA: arquivos sem uso apagados (cleanup)
    REMOVIDA --> [*]
```

---

## 19. Exemplo completo: segunda-feira na estação Marco Zero

> Estações, horários, tarifas e números de viagens são **fictícios**.

### 19.1 07:40: a estação que reiniciou

Na **segunda-feira, 10/05/2027**, a estação **Marco Zero** ficou sem conexão das 05:00 às 07:40 por uma falha no modem. Ela guardou os eventos e, ao voltar, **reenviou 3.200 eventos**, incluindo os de antes da falha que já tinham chegado.

| Camada | O que acontece |
|---|---|
| Bronze | Os 3.200 eventos são gravados em três microlotes (07:40, 07:41, 07:42), como chegaram |
| Prata (07:45) | O modelo `eventos` agrupa por `evento_id` (RN01): 1.140 eram repetidos e são descartados. Os 2.060 novos entram com o `ocorrido_em` original, e não com a hora de chegada |
| Observabilidade | A taxa de duplicados da hora passa de 5%: aviso "estação Marco Zero reenviando", só informativo |

O estado da estação durante as 2h40 de falha foi **reconstruído** com o horário certo, e a previsão das 07:50 usa o histórico completo.

### 19.2 07:50: a previsão de estação vazia

| Dado | Valor |
|---|---|
| Bicicletas na estação às 07:50 | 9 (de 24 docas) |
| Retiradas médias, segunda, 07:30–08:00, últimas 8 semanas | 0,62 por minuto |
| Devoluções médias, mesmo período | 0,26 por minuto |
| Saldo por minuto | 0,26 − 0,62 = **−0,36** |
| Minutos até zerar | 9 ÷ 0,36 = **25 minutos** |
| **Previsão de estação vazia** | **08:15** |

Como 25 minutos é menos que 30, sai o **alerta** (RN10). O despachante vê no painel às 07:51 e manda o caminhão de rebalanceamento, que está na estação Rua da Aurora, com 12 bicicletas. Ele chega às 08:05. A estação não ficou vazia.

### 19.3 08:12: o GPS que foi para o mar

Uma viagem da estação Marco Zero até a estação Boa Vista tem 44 pontos de GPS. Um deles, às 08:12:30, aparece a cerca de 2,7 km da rota, no mar, a leste do Recife Antigo.

| Verificação (RN02) | Valor |
|---|---|
| Distância até o ponto anterior | cerca de 2,7 km |
| Tempo desde o ponto anterior | 30 s |
| Velocidade necessária | 2,7 km ÷ 30 s ≈ **324 km/h** |
| Limite | 45 km/h |
| **Resultado** | Ponto **inválido**, motivo "velocidade implausível" |

| Distância da viagem (RN06) | |
|---|---|
| Somando todos os pontos (ida e volta ao ponto no mar) | cerca de **8,1 km** |
| Só com pontos válidos | cerca de **2,7 km** |

Sem a camada prata, os quilômetros pedalados do relatório da prefeitura sairiam inflados por pontos como esse.

### 19.4 A correção da regra de viagem abandonada

No mesmo dia, o Faturamento descobre que a regra antiga de viagem abandonada (encerrar 3 horas depois da retirada) cobrava **3 horas** de quem largou a bicicleta depois de 30 minutos. A regra é corrigida (RN05: último movimento + 10 minutos), e os **30 dias anteriores** são reprocessados.

| Viagens abandonadas entre 10/04 e 09/05 | Regra antiga | Regra nova |
|---|---|---|
| 412 viagens | Todas com 3 horas: 412 × R$ 24,00 = **R$ 9.888,00** | 371 viagens até 60 min (R$ 8,00) e 41 viagens de 61 a 120 min (R$ 16,00): **R$ 3.624,00** |
| **Diferença a devolver** | | **R$ 6.264,00** |

**Como o reprocessamento acontece:**

| Hora | O que acontece |
|---|---|
| 10:00 | A regra nova é aprovada no *pull request* do modelo `viagens.sql`, com `regra_abandono_versao = 2` |
| 10:05 | `dbt build --select prata.viagens+ --full-refresh` para os 30 dias, lendo do **bronze** |
| 10:05 a 10:09 | O painel da operação e o Faturamento continuam lendo a versão anterior (transação ainda aberta) |
| 10:09 | Nova versão de `viagens` e de `cobranca_viagens` confirmada |
| 10:15 | O Faturamento compara as duas versões com a viagem no tempo |

```sql
SELECT 'antes' AS versao, SUM(valor) FROM ouro.cobranca_viagens AT (VERSION => 41872)
WHERE tipo_fim = 'ABANDONADA' AND dia BETWEEN '2027-04-10' AND '2027-05-09'
UNION ALL
SELECT 'depois', SUM(valor) FROM ouro.cobranca_viagens
WHERE tipo_fim = 'ABANDONADA' AND dia BETWEEN '2027-04-10' AND '2027-05-09';
-- antes   9888.00
-- depois  3624.00
```

Os 412 usuários recebem o crédito da diferença. Nenhum dado foi pedido de novo às bicicletas: tudo veio do bronze.

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| **Trajetos revelam onde a pessoa mora e trabalha** | Nas camadas prata e ouro, o usuário aparece só como `usuario_pseudonimo`. A ligação com a pessoa fica no sistema de contas do app, fora do *lakehouse* |
| **Bronze guarda o *payload* original** | O equipamento envia só o identificador da viagem, e não o do usuário. A ligação viagem–usuário vem do app e entra pseudonimizada |
| **Indicadores públicos** | O relatório da prefeitura só tem agregados por bairro e faixa horária, com no mínimo 10 viagens por grupo |
| **Pedido de exclusão (LGPD)** | Arquivos Parquet são imutáveis, mas o formato de tabela permite `DELETE`: a exclusão cria uma versão nova sem os registros. A expiração de versões (30 dias) remove de vez os arquivos antigos |
| **Credenciais** | Uma credencial S3 por serviço: a ingestão escreve só no bronze, a consulta só lê |
| **MQTT** | Usuário e senha por tipo de equipamento. Em produção, TLS e certificado por equipamento, como no Rota Viva (Módulo 02) |

---

## 21. Estratégia de testes

| # | Cenário | Esperado |
|---|---|---|
| T01 | Mesmo evento recebido 2 vezes | 2 linhas no bronze, 1 na prata |
| T02 | 3.200 eventos reenviados, 1.140 repetidos | 2.060 novos na prata |
| T03 | Evento com `ocorrido_em` 2h antes de `recebido_em` | prata usa `ocorrido_em` |
| T04 | Ponto a 2,7 km do anterior em 30 s | inválido (324 km/h) |
| T05 | Distância da viagem do exemplo | cerca de 2,7 km |
| T06 | Viagem sem devolução, último movimento aos 38 min | fim aos 48 min, R$ 8,00 |
| T07 | Reprocessamento de 30 dias | R$ 9.888,00 antes, R$ 3.624,00 depois |
| T08 | Leitura durante o reprocessamento | vê a versão anterior inteira |
| T09 | Viagem no tempo por versão e por data | resultados iguais à versão daquele momento |
| T10 | Previsão da Marco Zero (9 bicicletas, −0,36/min) | vazia em 25 min, alerta |
| T11 | Evento com `temperatura_bateria_c` | coluna preenchida. Antigos: nulo |
| T12 | Microlote interrompido no meio | nada gravado (transação) |
| T13 | Ingestão parada por 4 min | alerta de atualidade |
| T14 | Teste de erro do dbt falhando | ouro não atualizado, consumidores com a última versão boa |
| T15 | Compactação noturna | número de arquivos do dia reduzido, consultas iguais |
| T16 | Uso de memória parado | menos de 1 GB |

Os testes de Go usam `testcontainers-go` com PostgreSQL e SeaweedFS. Os modelos do dbt rodam contra um DuckLake local em arquivo (`ducklake:dados.ducklake`), sem os contêineres da plataforma. Onde cada caso é verificado está na seção 27.

---

## 22. Como rodar com Docker

### 22.1 Pensado para gastar pouco

| Contêiner | Imagem | Fica rodando? | Limite de memória |
|---|---|---|---|
| `mosquitto` | `eclipse-mosquitto:2.0.20` | Sim | 128 MB |
| `catalogo` (PostgreSQL do DuckLake) | `postgres:16-alpine` | Sim | 128 MB |
| `armazenamento` (SeaweedFS) | `chrislusf/seaweedfs:4.59` | Sim | 256 MB |
| `ingestao` (Go + DuckDB) | build local | Sim | 256 MB |
| `consulta` (Go + DuckDB) | build local | Sim | 256 MB |
| `transformacao` (dbt + supercronic) | build local | Sim (dorme entre execuções) | 512 MB |
| `simulador` (perfil `simulador`) | build local | Opcional | 64 MB |

O DuckDB usa memória só **durante** as consultas e as transformações. Os limites do Compose são tetos. O uso parado fica bem abaixo da soma.

```bash
cp .env.exemplo .env
docker compose up --build
docker compose --profile simulador up -d simulador     # gera eventos de 4.000 bicicletas e 300 estações
```

### 22.2 `docker-compose.yml`

```yaml
name: pedal

x-lago: &lago
  LAGO_CATALOGO: postgres:host=catalogo dbname=pedal user=lago
  LAGO_DADOS: s3://lago/
  PGPASSWORD: ${CATALOGO_PASSWORD}
  S3_ENDPOINT: armazenamento:8333
  RELOGIO_DESLOCAMENTO: ${RELOGIO_DESLOCAMENTO:-0}

services:
  mosquitto:
    image: eclipse-mosquitto:2.0.20
    entrypoint: ["sh", "/iniciar.sh"]
    environment:
      MQTT_INGESTAO_SENHA: ${MQTT_INGESTAO_SENHA}
      MQTT_BICICLETAS_SENHA: ${MQTT_BICICLETAS_SENHA}
      MQTT_ESTACOES_SENHA: ${MQTT_ESTACOES_SENHA}
      MQTT_APP_SENHA: ${MQTT_APP_SENHA}
      MQTT_SAUDE_SENHA: ${MQTT_SAUDE_SENHA}
    volumes:
      - ./docker/mosquitto/iniciar.sh:/iniciar.sh:ro
      - ./docker/mosquitto/mosquitto.conf:/mosquitto/config/mosquitto.conf:ro
      - ./docker/mosquitto/acessos:/mosquitto/config/acessos:ro
      - mosquitto-dados:/mosquitto/data
    ports:
      - "127.0.0.1:${MQTT_PORTA:-1883}:1883"
    healthcheck:
      test: ["CMD-SHELL", "mosquitto_sub -h 127.0.0.1 -u saude -P \"$$MQTT_SAUDE_SENHA\" -t '$$SYS/broker/uptime' -C 1 -W 3"]
      interval: 30s
      timeout: 5s
      retries: 5
      start_period: 30s
      start_interval: 1s
    mem_limit: 128m
    restart: unless-stopped
    networks: [pedal]

  catalogo:
    image: postgres:16-alpine
    command: ["postgres", "-c", "shared_buffers=16MB", "-c", "max_connections=40"]
    environment:
      POSTGRES_DB: pedal
      POSTGRES_USER: lago
      POSTGRES_PASSWORD: ${CATALOGO_PASSWORD}
      CATALOGO_CONSULTA_PASSWORD: ${CATALOGO_CONSULTA_PASSWORD}
    volumes:
      - catalogo-dados:/var/lib/postgresql/data
      - ./docker/catalogo/leitura.sh:/docker-entrypoint-initdb.d/leitura.sh:ro
    healthcheck:
      # Over TCP: the temporary server that creates the roles only listens on the socket.
      test: ["CMD-SHELL", "pg_isready -h 127.0.0.1 -U lago -d pedal"]
      interval: 10s
      timeout: 3s
      retries: 20
      start_period: 60s
      start_interval: 1s
    mem_limit: 128m
    restart: unless-stopped
    networks: [pedal]

  armazenamento:
    image: chrislusf/seaweedfs:4.59
    entrypoint: ["sh", "/iniciar.sh"]
    environment:
      INGESTAO_S3_CHAVE: ${INGESTAO_S3_CHAVE}
      INGESTAO_S3_SEGREDO: ${INGESTAO_S3_SEGREDO}
      TRANSFORMACAO_S3_CHAVE: ${TRANSFORMACAO_S3_CHAVE}
      TRANSFORMACAO_S3_SEGREDO: ${TRANSFORMACAO_S3_SEGREDO}
      CONSULTA_S3_CHAVE: ${CONSULTA_S3_CHAVE}
      CONSULTA_S3_SEGREDO: ${CONSULTA_S3_SEGREDO}
      # One volume at a time for each bucket, and not seven.
      WEED_MASTER_VOLUME_GROWTH_COPY_1: "1"
      GOMEMLIMIT: 200MiB
    volumes:
      - armazenamento-dados:/data
      - ./docker/seaweedfs/iniciar.sh:/iniciar.sh:ro
    healthcheck:
      test: ["CMD-SHELL", "nc -z 127.0.0.1 8333 && wget -qO- http://127.0.0.1:8888/buckets/lago/ >/dev/null && wget -qO- http://127.0.0.1:8888/buckets/entregas/ >/dev/null"]
      interval: 30s
      timeout: 3s
      retries: 20
      start_period: 60s
      start_interval: 1s
    mem_limit: 256m
    restart: unless-stopped
    networks: [pedal]

  # Creates the lake on the first start, so the others wait for it.
  ingestao:
    build: { context: ., dockerfile: docker/Dockerfile.servicos, args: { PACOTE: ./servicos/ingestao/cmd/ingestao } }
    environment:
      <<: *lago
      S3_CHAVE: ${INGESTAO_S3_CHAVE}
      S3_SEGREDO: ${INGESTAO_S3_SEGREDO}
      MQTT_URL: tcp://mosquitto:1883
      MQTT_USUARIO: ingestao
      MQTT_SENHA: ${MQTT_INGESTAO_SENHA}
      LOTE_SEGUNDOS: ${LOTE_SEGUNDOS:-60}
      LOTE_MAX_EVENTOS: "20000"
      DUCKDB_MEMORIA_MAX: 128MB
      GOMEMLIMIT: 64MiB
    depends_on:
      mosquitto: { condition: service_healthy }
      catalogo: { condition: service_healthy }
      armazenamento: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "/app", "saude"]
      interval: 30s
      timeout: 3s
      retries: 5
      start_period: 60s
      start_interval: 1s
    # Time to write the last microbatch.
    stop_grace_period: 30s
    mem_limit: 256m
    restart: unless-stopped
    networks: [pedal]

  transformacao:
    build: { context: ., dockerfile: docker/transformacao/Dockerfile }
    environment:
      <<: *lago
      S3_CHAVE: ${TRANSFORMACAO_S3_CHAVE}
      S3_SEGREDO: ${TRANSFORMACAO_S3_SEGREDO}
      ENTREGAS: s3://entregas/
      DUCKDB_MEMORIA_MAX: 256MB
      AGENDA: ${AGENDA:-/etc/pedal/crontab}
    volumes:
      # The rules are read from here: changing a model does not need a new image.
      - ./transformacao:/dbt:ro
      - dbt-saida:/saida
    depends_on:
      ingestao: { condition: service_healthy }
    mem_limit: 512m
    restart: unless-stopped
    networks: [pedal]

  consulta:
    build: { context: ., dockerfile: docker/Dockerfile.servicos, args: { PACOTE: ./servicos/consulta/cmd/consulta } }
    environment:
      <<: *lago
      LAGO_CATALOGO: postgres:host=catalogo dbname=pedal user=consulta
      PGPASSWORD: ${CATALOGO_CONSULTA_PASSWORD}
      S3_CHAVE: ${CONSULTA_S3_CHAVE}
      S3_SEGREDO: ${CONSULTA_S3_SEGREDO}
      DUCKDB_MEMORIA_MAX: 128MB
      GOMEMLIMIT: 64MiB
      DOCS: /docs
    volumes:
      - dbt-saida:/docs:ro
    ports:
      - "127.0.0.1:${CONSULTA_PORTA:-8080}:8080"
    depends_on:
      ingestao: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "/app", "saude"]
      interval: 30s
      timeout: 3s
      retries: 5
      start_period: 60s
      start_interval: 1s
    mem_limit: 256m
    restart: unless-stopped
    networks: [pedal]

  simulador:
    build: { context: ., dockerfile: docker/Dockerfile.servicos, args: { PACOTE: ./simulador/cmd/simulador } }
    profiles: [simulador]
    environment:
      MQTT_URL: tcp://mosquitto:1883
      MQTT_BICICLETAS_SENHA: ${MQTT_BICICLETAS_SENHA}
      MQTT_ESTACOES_SENHA: ${MQTT_ESTACOES_SENHA}
      MQTT_APP_SENHA: ${MQTT_APP_SENHA}
      RELOGIO_DESLOCAMENTO: ${RELOGIO_DESLOCAMENTO:-0}
      BICICLETAS: "4000"
      ESTACOES: "300"
      GOMEMLIMIT: 48MiB
    depends_on:
      mosquitto: { condition: service_healthy }
    mem_limit: 64m
    networks: [pedal]

volumes:
  mosquitto-dados:
  catalogo-dados:
  armazenamento-dados:
  dbt-saida:

networks:
  pedal:
```

### 22.3 `docker/Dockerfile.servicos`

```dockerfile
FROM golang:1.24-bookworm AS build
# Package of the program, such as ./servicos/ingestao/cmd/ingestao
ARG PACOTE
WORKDIR /src
COPY go.mod go.sum ./
RUN --mount=type=cache,target=/go/pkg/mod go mod download
COPY servicos/ servicos/
COPY simulador/ simulador/
# DuckDB is a C++ library: the build needs cgo and gcc.
RUN --mount=type=cache,target=/go/pkg/mod --mount=type=cache,target=/root/.cache/go-build \
    CGO_ENABLED=1 go build -trimpath -ldflags="-s -w" -o /out/app "$PACOTE"
# The extensions go inside the image: nothing is downloaded when it runs. The simulator does not have the command.
RUN mkdir -p /out/duckdb && case "$PACOTE" in ./servicos/*) DUCKDB_EXTENSOES=/out/duckdb /out/app extensoes ;; esac

FROM gcr.io/distroless/cc-debian12:nonroot
COPY --from=build /out/duckdb /opt/duckdb
COPY transformacao/seeds/ /cadastro/
COPY --from=build /out/app /app
ENV DUCKDB_EXTENSOES=/opt/duckdb CADASTRO=/cadastro
USER nonroot
ENTRYPOINT ["/app"]
```

### 22.4 `docker/transformacao/Dockerfile`

```dockerfile
FROM python:3.12-slim AS base
ARG SUPERCRONIC_VERSAO=v0.2.52
ARG TARGETARCH
# The same DuckDB as in go.mod: every process must open the same version of the DuckLake catalog.
RUN pip install --no-cache-dir dbt-core==1.12.8 dbt-duckdb==1.12.0 duckdb==2.0.1 pytz==2025.2
COPY docker/transformacao/supercronic.sha256 /tmp/
RUN python -c "import urllib.request as u; u.urlretrieve('https://github.com/aptible/supercronic/releases/download/${SUPERCRONIC_VERSAO}/supercronic-linux-${TARGETARCH}', '/tmp/supercronic-linux-${TARGETARCH}')" \
 && cd /tmp && grep "linux-${TARGETARCH}$" supercronic.sha256 | sha256sum -c - \
 && install -m 755 "supercronic-linux-${TARGETARCH}" /usr/local/bin/supercronic && rm /tmp/supercronic*
# The extensions go inside the image: nothing is downloaded when it runs.
RUN python -c "import duckdb; c = duckdb.connect(config={'extension_directory': '/opt/duckdb'}); [c.execute('INSTALL ' + e) for e in ('ducklake', 'httpfs', 'postgres')]" \
 && useradd -m dbt && install -d -o dbt -g dbt /saida
COPY docker/transformacao/crontab /etc/pedal/crontab
COPY --chmod=755 docker/transformacao/dbt docker/transformacao/iniciar.sh /opt/pedal/
COPY transformacao/ /dbt/
ENV PATH=/opt/pedal:/usr/local/bin:/usr/bin:/bin DUCKDB_EXTENSOES=/opt/duckdb \
    DBT_PROFILES_DIR=/dbt DBT_TARGET_PATH=/saida DBT_LOG_PATH=/tmp/logs DBT_SEND_ANONYMOUS_USAGE_STATS=false \
    TZ=America/Recife PYTHONDONTWRITEBYTECODE=1
USER dbt
WORKDIR /dbt
CMD ["iniciar.sh"]

# docker build --target testes: the same image with pytest. Each test has its own DuckLake, so they run in parallel.
FROM base AS testes
USER root
RUN pip install --no-cache-dir pytest==8.4.2 pytest-xdist==3.8.0
USER dbt
CMD ["python", "-m", "pytest", "-q", "-n", "8", "-p", "no:cacheprovider", "testes"]

FROM base
```

O *checksum* do supercronic é conferido na construção da imagem.

### 22.5 `.env.exemplo`

```dotenv
# Use só letras e números nas senhas.
CATALOGO_PASSWORD=troque-esta-senha
CATALOGO_CONSULTA_PASSWORD=troque-esta-senha

# Uma credencial por serviço no armazenamento: a ingestão só grava no bronze, e a consulta só lê o ouro.
INGESTAO_S3_CHAVE=ingestao
INGESTAO_S3_SEGREDO=troque-este-segredo
TRANSFORMACAO_S3_CHAVE=transformacao
TRANSFORMACAO_S3_SEGREDO=troque-este-segredo
CONSULTA_S3_CHAVE=consulta
CONSULTA_S3_SEGREDO=troque-este-segredo

# Um usuário MQTT por tipo de equipamento: cada um só publica nos próprios tópicos.
MQTT_INGESTAO_SENHA=troque-esta-senha
MQTT_BICICLETAS_SENHA=troque-esta-senha
MQTT_ESTACOES_SENHA=troque-esta-senha
MQTT_APP_SENHA=troque-esta-senha
MQTT_SAUDE_SENHA=troque-esta-senha

CONSULTA_PORTA=8080
MQTT_PORTA=1883
LOTE_SEGUNDOS=60
# Segundos somados ao relógio de todos os serviços. O exemplo da seção 19 se passa em 2027. Zero usa a hora real.
RELOGIO_DESLOCAMENTO=0
```

### 22.6 Roteiro de teste depois de subir

```bash
# 1. subir e conferir a memória
docker compose up -d --build --wait
docker stats --no-stream

# 2. gerar eventos por alguns minutos
docker compose --profile simulador up -d simulador
docker compose logs -f ingestao | grep "microlote"          # um microlote por minuto

# 3. simular a estação Marco Zero reenviando 3.200 eventos
docker compose run --rm simulador reenviar --estacao marco-zero --eventos 3200 --repetidos 1140

# 4. rodar as transformações agora (sem esperar os 5 minutos)
docker compose exec transformacao dbt build --select tag:operacional

# 5. a previsão no painel
curl -s localhost:8080/estacoes/marco-zero/previsao

# 6. consultar o lakehouse com o DuckDB (inclusive viagem no tempo)
docker compose exec transformacao dbt show --inline "select count(*) from lago.prata.eventos"
docker compose exec transformacao dbt show --inline "select * from ducklake_snapshots('lago') order by snapshot_id desc" --limit 5

# 7. reprocessar com a regra nova de viagem abandonada
#    (com o simulador desta seção, use os dias em que ele rodou)
docker compose exec transformacao dbt build --select prata.viagens+ --full-refresh --vars '{"desde": "2027-04-10", "ate": "2027-05-09"}'

# 8. documentação e linhagem do dbt
docker compose exec transformacao dbt docs generate
#   abrir http://localhost:8080/docs
```

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Catálogo, armazenamento e DuckLake anexado | Tabela criada e lida por dois processos |
| 2 | Simulador e Mosquitto | Eventos chegando |
| 3 | Ingestão em Go com microlotes | T01 (parte bronze), T12 verdes |
| 4 | Prata: eventos, pontos de GPS, viagens | T01–T06 verdes |
| 5 | Ouro operacional e API de consulta | T10 verde |
| 6 | Cobrança e reprocessamento | T07–T09 verdes |
| 7 | Evolução de esquema | T11 verde |
| 8 | Observabilidade e manutenção do lago | T13–T15 verdes |
| 9 | Medição de recursos | T16 verde |
| 10 | Exemplo completo | Seção 19 reproduzida |

---

## 24. Fechamento da Unidade 1

| Documento | Pergunta | Resposta no exemplo |
|---|---|---|
| **dados/01 Ordenha** | Que **princípios** tornam um dado confiável? | Donos, definições únicas, qualidade medida, linhagem |
| **dados/02 Cuidar** | **Quem** cuida do dado numa organização grande? | Domínios donos de produtos de dados, com plataforma e governança federada |
| **dados/03 Pedal** | **Por onde** o dado passa até ficar pronto? | Camadas bronze, prata e ouro num *lakehouse* |

Os três se complementam: os princípios do Ordenha valem dentro de cada camada do Pedal. Numa empresa maior, cada domínio do Cuidar poderia ter as suas próprias camadas.

A **Unidade 2** desce um nível: os **sistemas de banco de dados** (relacionais e NoSQL, dados/04), o ***data warehouse***, o ***data lake*** e as formas de carga ETL e ELT (dados/05), e a **integração de dados** entre sistemas (dados/06).

---

## 25. Glossário

| Termo | Significado |
|---|---|
| Arquitetura *medallion* | Organização em camadas bronze (bruto), prata (limpo) e ouro (pronto para uso) |
| *Lakehouse* | Arquivos abertos num *data lake* com um formato de tabela que dá transações, esquema e versões |
| Formato de tabela | Camada de metadados sobre arquivos que define quais arquivos formam cada versão de uma tabela |
| DuckLake | Formato de tabela que guarda os metadados num banco SQL e os dados em Parquet |
| Iceberg, Delta Lake, Hudi | Outros formatos de tabela *lakehouse*, mais usados no mercado |
| Versão (*snapshot*) | Estado de uma tabela depois de uma escrita confirmada |
| Viagem no tempo | Consultar uma tabela como estava numa versão ou data passada |
| Evolução de esquema | Mudar o esquema de uma tabela sem reescrever os dados antigos |
| Reprocessamento | Reconstruir camadas a partir do dado bruto, com regras novas |
| Microlote | Lote pequeno e frequente (aqui, 1 minuto) |
| Lambda e Kappa | Arquiteturas que combinam lote e fluxo (Lambda) ou usam só fluxo (Kappa) |
| Separação entre armazenamento e processamento | Dados num lugar, processados por qualquer motor |
| Compactação | Juntar arquivos pequenos em arquivos maiores para leituras mais rápidas |
| MQTT | Protocolo leve de publicação e assinatura, padrão para equipamentos conectados |
| QoS (MQTT) | Nível de garantia de entrega: 0 (no máximo uma vez), 1 (pelo menos uma vez), 2 (exatamente uma vez) |
| Rebalanceamento | Levar bicicletas de estações cheias para estações vazias |

---

## 26. Referências

**Bibliografia do Módulo 03 (Unidade 1)**

- STRENGHOLT, Piethein. *Data Management at Scale*, 2ª ed. O'Reilly, 2023 (arquitetura moderna, camadas, *lakehouse*).
- RYZKO, Dominik. *Modern Big Data Architectures: A Multi-Agent Systems Perspective*. Wiley, 2020 (componentes de arquiteturas de *big data*, Lambda e Kappa).
- DEHGHANI, Zhamak. *Data Mesh*. O'Reilly, 2022.
- WALLIS, Ian. *Data Strategy*. BCS, 2021.
- ARMBRUST, M. et al. *Lakehouse: A New Generation of Open Platforms that Unify Data Warehousing and Advanced Analytics*. CIDR, 2021.
- KREPS, Jay. *Questioning the Lambda Architecture*. O'Reilly Radar, 2014 (origem da arquitetura Kappa).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).

**Documentação**

- DuckLake: https://ducklake.select/docs/
- DuckDB: https://duckdb.org/docs/
- go-duckdb: https://github.com/marcboeker/go-duckdb
- dbt-duckdb: https://github.com/duckdb/dbt-duckdb
- dbt Core: https://docs.getdbt.com/
- Apache Iceberg: https://iceberg.apache.org/docs/latest/
- Delta Lake: https://docs.delta.io/
- Eclipse Mosquitto: https://mosquitto.org/documentation/
- Eclipse Paho (cliente MQTT em Go): https://github.com/eclipse/paho.mqtt.golang
- SeaweedFS (S3): https://github.com/seaweedfs/seaweedfs/wiki/Amazon-S3-API
- supercronic: https://github.com/aptible/supercronic
- LGPD, Lei 13.709/2018: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm

---

## 27. Como rodar

**Requisitos:** Docker com 2 GB de RAM livres. Não é preciso ter Go nem Python.

```bash
cp .env.exemplo .env     # troque as senhas e os segredos
docker compose up -d --build --wait
docker compose --profile simulador up -d simulador
```

A primeira previsão sai em até 5 minutos. Para não esperar: `docker compose exec transformacao dbt build --select tag:operacional`. Sem 8 semanas de histórico, as médias usam as semanas que existem. No primeiro dia elas são zero, e só há alerta de estação já vazia.

As senhas do PostgreSQL são gravadas quando o volume é criado. As do MQTT e do armazenamento valem no `up` seguinte.

### API

O **Swagger UI** fica em <http://localhost:8080/swagger-ui/>. Um teste falha se o contrato e as rotas ficarem diferentes.

| Método e rota | Faz |
|---|---|
| `GET /estacoes/{id}/previsao` | Previsão de uma estação, por nome (`marco-zero`) ou número |
| `GET /previsoes?alerta=true` | Todas as estações, das mais urgentes para as menos |
| `GET /manutencao/bicicletas` | Bicicletas com bateria fraca, bateria quente ou defeito |
| `GET /indicadores/{mes}` | Indicadores de um mês fechado, para a prefeitura |
| `GET /observabilidade` | Atualidade, volume, duplicados, GPS inválido e testes falhando |
| `GET /docs/` | Documentação e linhagem do dbt, depois de `dbt docs generate` (roda toda noite) |

A API não pede senha: a porta abre só em `127.0.0.1`.

### Outros comandos

```bash
# manutenção do lago agora
docker compose exec transformacao dbt run-operation manutencao_lago
# pedido de exclusão (LGPD)
docker compose exec transformacao dbt run-operation excluir_usuario --args '{"pseudonimo": "u000123"}'
# métricas da ingestão (só na rede interna)
docker compose exec mosquitto wget -qO- http://ingestao:8081/metricas
```

### Testes

```bash
scripts/ponta-a-ponta.sh      # seção 19 com os contêineres reais; cerca de 2 minutos com as imagens prontas

# camadas: o projeto dbt sobre um DuckLake em arquivo; de 1 a 2 minutos
docker build --target testes -f docker/transformacao/Dockerfile -t pedal-testes . && docker run --rm pedal-testes

# com Go 1.24, gcc e Docker (Testcontainers)
export DUCKDB_EXTENSOES=/tmp/duckdb && mkdir -p $DUCKDB_EXTENSOES
go run ./servicos/ingestao/cmd/ingestao extensoes && go test ./...
```

O roteiro usa um projeto Compose próprio (`pedal-e2e`, portas 18080 e 11883) e apaga tudo no fim, sem tocar nos seus dados. Ele adianta o relógio dos serviços para 10/05/2027 (`RELOGIO_DESLOCAMENTO`).

| Caso | Onde é verificado |
|---|---|
| T01 | Camadas e integração em Go (parte do bronze) |
| T02, T04, T05, T07, T09, T10, T15 | Camadas e ponta a ponta |
| T03, T06, T11, T14 | Camadas |
| T08, T16 | Ponta a ponta |
| T12 | Integração em Go, com o armazenamento congelado no meio da gravação. De ponta a ponta, com a ingestão morta |
| T13 | API e ponta a ponta |

### O que foi medido

Docker Desktop no Windows, com 3 dias completos no bronze (5,1 milhões de eventos, 234 MB em Parquet) e o simulador ligado:

| Medida | Resultado |
|---|---|
| Memória com tudo parado | de 210 a 260 MB |
| Memória da transformação, no pior caso | 410 MB, com limite de 512 MB |
| Ciclo de 5 minutos | de 7 a 22 s |
| Reprocessar 1 dia a partir do bronze (1,7 milhão de eventos) | 42 s |
| Primeira carga dos 3 dias | 92 s |
| Microlote cheio (20.000 eventos) | aceito, com a ingestão em 110 MB |

---

## 28. Decisões de implementação

Onde a implementação difere da especificação, ou onde ela era omissa.

### 28.1 Regras

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Quando uma viagem é abandonada (RN05) | Diz quando ela **termina**, e não quando se decide | Depois de 3 horas sem movimento e sem devolução | Uma parada curta não encerra a viagem. Se a bicicleta for devolvida depois, a viagem e a cobrança são recalculadas |
| GPS plausível (RN02) | Comparado ao ponto anterior | Comparado ao ponto **válido** anterior | Senão, a volta do mar também seria inválida |
| Movimento | — | Mais de 15 m desde o ponto válido anterior | Menos que isso pode ser só erro do GPS |
| Previsão (RN09) | Médias arredondadas (−0,36) | Médias exatas na tabela, arredondadas na API | 149 retiradas e 62 devoluções em 8 semanas dão 24,8 minutos, que a API mostra como 25 e 08:15 |
| Plano do usuário | — | Vem do app, com o pseudônimo. Sem ele, a cobrança espera | O equipamento não sabe quem pedala (seção 20) |
| Relatório da prefeitura | Arquivo mensal | CSV no *bucket* `entregas`, e a API | Fora do `lago`, para a limpeza de arquivos órfãos não o apagar |

### 28.2 Camadas

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| `--full-refresh` com `desde` e `ate` | Reconstrói | Troca só os dias pedidos | Sem isso, o dbt apagaria os dias de fora do período |
| Reprocessar `prata.viagens+` | "Lendo do bronze" | Lê `prata.eventos`. Para reler os *payloads*, `prata.eventos+` | A regra de abandono não depende da limpeza. Há um teste de que os dois caminhos dão o mesmo resultado |
| Teste falhando (T14) | O ouro não é atualizado | Os testes da prata barram o ouro **até alguém corrigir**. As regras do ouro rodam antes do *commit* | Um teste que só olhasse as linhas novas passaria na execução seguinte |
| Execuções | `run_results.json` | Tabela `plataforma.execucoes` | Também diz a cada modelo de onde continuar, e aparece na API |
| Atualidade | — | Calculada pela API, pelas estatísticas do catálogo | Medida pelo dbt, ela pararia junto com a plataforma |
| Duplicados | Mais de 5% numa hora | Mais de 5% **e** pelo menos 20 repetidos, por equipamento | Uma mensagem repetida em dez não é uma estação reenviando |

### 28.3 Ingestão e segurança

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Confirmação do MQTT | QoS 1 | Só depois do microlote gravado | Se a ingestão cair, o broker reenvia, e a prata tira os repetidos |
| Limite do Mosquitto | 32 MB | 128 MB, com 25.000 mensagens em trânsito e fila de 150.000 | O padrão de 20 mensagens sem confirmação travaria os microlotes |
| Usuários do MQTT | Um para o simulador | Bicicletas, estações e app, cada um só nos seus tópicos | Seção 20 |
| Catálogo | Um usuário | A consulta tem um usuário só de leitura | A permissão do S3 não protege os metadados |
| Consulta | "Só lê" | Só lê `ouro` e `plataforma` | Os trajetos ficam na prata e no bronze |
| SeaweedFS | 3.80, todas as portas | 4.59, só a porta S3 | Mesmas razões do Cuidar (dados/02) |
| *Payload* que não é JSON | — | Guardado no bronze como texto e deixado fora da prata | Um equipamento com defeito não pode derrubar o microlote |

### 28.4 Ferramentas

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Módulos Go | Um por serviço | Um só | Os três compartilham o acesso ao lago |
| `Dockerfile.go` | — | `Dockerfile.servicos` | Com o módulo na raiz, o Go leria o arquivo como código |
| DuckDB | — | 2.0.1 no Go e no dbt, com 1 *thread* no dbt | A mesma versão do DuckLake nos três processos. Com 2 *threads*, faltou memória no volume real |
| `dbt` no contêiner | — | Um comando por vez | O agendador e uma pessoa gravam nas mesmas tabelas e dividem os 512 MB |

**Limites conhecidos:**

- A transação é por tabela: durante um reprocessamento, `viagens` pode estar na versão nova e `cobranca_viagens` ainda na anterior, por alguns segundos. Cada uma está sempre inteira.
- O mesmo `evento_id` em dois dias diferentes não é reconhecido como repetido: a busca olha só os dias dos eventos novos.
- Para períodos muito maiores que 3 dias no volume real, reprocesse `prata.eventos+` em partes de poucos dias. Mais que isso não foi medido com 512 MB.
- A exclusão (LGPD) mantém a cobrança, sem a pessoa e sem o trajeto. Os arquivos antigos só somem quando as versões expiram e a limpeza roda.
- A ingestão e a transformação usam o mesmo usuário no PostgreSQL. O que separa as duas é a credencial do S3.
- O MQTT não tem TLS neste ambiente. Em produção, seria preciso, com um certificado por equipamento.
