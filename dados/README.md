# Módulo 03 - Arquitetura de Gerenciamento de Dados (2026)

**[Read this in English](#english)** · **[Ler em português](#português)**

Curso: Pós-graduação EAD - 2026/1 (PUC Minas, Canvas, curso 256760)

## English

Data architecture projects from my postgraduate program at PUC Minas, Brazil. The course module covers data architecture principles, databases and data integration, AI in data platforms, and operations. Three projects are complete, and the other topics listed below are still pending.

| Topic | Project | Main technologies |
|---|---|---|
| Data architecture principles | [Ordenha](<principles (data-architecture-principles)/README.md#english>): quality-based payments for a dairy cooperative | Go, PostgreSQL, dbt, Soda, OpenMetadata |
| Data mesh | [Cuidar](<mesh (data-mesh)/README.md#english>): data products for a health insurer | Go, DuckDB, Parquet, SeaweedFS, Open Policy Agent |
| Modern data architecture (layers) | [Pedal](<layers (modern-data-architecture)/README.md#english>): bike-sharing data platform | Go, MQTT, DuckLake, dbt, SeaweedFS |

All projects run locally with Docker and use only free, open-source tools. The rest of this document is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Estrutura do módulo

### Unidade 1 - Conceitos e princípios de arquitetura de dados
- Conceitos e princípios de arquitetura de dados (partes 1 e 2)
- Conceitos de Data Mesh (partes 1 e 2)
- Componentes e características da arquitetura de dados moderna (arquitetura por camadas)
- Atividade Objetiva 1 (15 pts)

### Unidade 2 - Sistemas de gestão de banco de dados, integração e ingestão de dados
- SGBD relacionais e NoSQL
- DW, data lake, ETL e ELT
- Integração de dados
- Atividade Objetiva 2 (15 pts)

### Unidade 3 - Inteligência artificial na construção e operação de uma arquitetura de dados
- Preparando a plataforma de dados para IA
- Criação e otimização de pipelines de dados com IA
- Consumo e exploração de dados com IA
- Atividade Objetiva 3 (15 pts)

### Unidade 4 - Melhores práticas de implantação e operação
- Arquiteturas de referência
- Gestão de arquitetura de dados
- Atividade Objetiva 4 (15 pts)

### Encerramento
- Pesquisa de satisfação (pré-requisito)
- Prova Final (40 pts)

## Bibliografia

- RYZKO, Dominik. *Modern Big Data Architectures: A Multi-Agent Systems Perspective*. Wiley, 2020.
- WALLIS, Ian. *Data Strategy: From Definition to Execution*. BCS, 2021.
- DEHGHANI, Zhamak. *Data Mesh: Delivering Data-Driven Value at Scale*. O'Reilly, 2022.
- STRENGHOLT, Piethein. *Data Management at Scale: Modern Data Architecture with Data Mesh and Data Fabric*. O'Reilly, 2023.

Os livros estão no O'Reilly com a conta acadêmica da PUC.

## Série de especificações (um .md por tópico)

| Nº | Tópico | Unidade | Aplicação | Status |
|---|---|---|---|---|
| 01 | Princípios de arquitetura de dados | 1 | Ordenha: cooperativa de leite (Go + dbt + Soda + OpenMetadata) | Implementado: [principles (data-architecture-principles)](<principles (data-architecture-principles)/README.md>) |
| 02 | Data Mesh | 1 | Cuidar: operadora de saúde (Go + DuckDB + Parquet + SeaweedFS + OPA embutido + ODCS; ambiente leve) | Implementado: [mesh (data-mesh)](<mesh (data-mesh)/README.md>) |
| 03 | Arquitetura de dados moderna (camadas) | 1 | Pedal: bicicletas compartilhadas (Go + MQTT + DuckLake + dbt-duckdb + SeaweedFS; medallion) | Implementado: [layers (modern-data-architecture)](<layers (modern-data-architecture)/README.md>) |
| 04 | SGBD relacionais e NoSQL | 2 | — | Pendente |
| 05 | DW, data lake, ETL e ELT | 2 | — | Pendente |
| 06 | Integração de dados | 2 | — | Pendente |
| 07 | Plataforma de dados preparada para IA | 3 | — | Pendente |
| 08 | Pipelines de dados com IA | 3 | — | Pendente |
| 09 | Consumo e exploração de dados com IA | 3 | — | Pendente |
| 10 | Arquiteturas de referência | 4 | — | Pendente |
| 11 | Gestão de arquitetura de dados | 4 | — | Pendente |

Mesmas regras da série do Módulo 02: ideia aprovada antes de escrever, aplicação real de mercado, tema nunca repetido, visão arquitetural com diagramas de entidades, Docker, só ferramentas gratuitas e de código aberto.

Recursos: a partir do 02 (24/12/2026), o ambiente deve **minimizar a sobrecarga no computador** (roda local, pouco tráfego): preferir componentes embutidos e sob demanda, limites de memória no Compose, e deixar ferramentas pesadas (Trino, catálogos com servidor) como evolução.
