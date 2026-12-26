# Trilha: plataforma de cursos online (backend em microsserviços)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em microsserviços**
> Oitavo e último backend da série da Unidade 1. O domínio segue as plataformas de cursos online que já existem no mercado, como Hotmart, Alura e Udemy: instrutores publicam cursos, alunos assinam ou compram, assistem, recebem certificado, e os instrutores recebem repasse. O nome "Trilha", os cursos, as pessoas e os valores deste documento são fictícios.
> **Tecnologias combinadas:** Spring Boot e Python (FastAPI), PostgreSQL, MongoDB, Redis, OpenSearch, Kafka, Keycloak, Spring Cloud Gateway, OpenTelemetry, Jaeger, Prometheus, Grafana e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#22-plano-de-implementação) estão concluídas, com 108 testes verdes (88 nos módulos Java e 20 no serviço de Certificados, em Python) e os casos T01 a T22 e T24 cobertos por testes automatizados. Cada serviço roda contra a infraestrutura real em Testcontainers (PostgreSQL, MongoDB, Redis, Kafka, OpenSearch e Mailpit), os contratos de evento são conferidos pelos dois lados e o isolamento entre serviços é verificado pelo Maven e pelo ArchUnit. O roteiro da seção 21.10 foi conferido de ponta a ponta no Docker Compose, inclusive com o OpenSearch parado e com a saga de reembolso, e o T23 foi conferido no Jaeger: a conclusão de um curso aparece num único rastro, do gateway ao e-mail do certificado. Para rodar, veja [Como rodar](#26-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#27-decisões-de-implementação).

---

## English

**Trilha** is an online course platform with subscriptions, single-course purchases, refunds, lesson progress, reviews, search, certificates and instructor payouts. It is split into eight microservices, seven in Java and one in Python, each with its own database.

**Tech stack:** Java 21, Spring Boot, Spring Cloud Gateway, Python, FastAPI, Apache Kafka, PostgreSQL, MongoDB, Redis, OpenSearch, Keycloak, OpenTelemetry, Jaeger, Prometheus, Grafana, Docker Compose.

### Highlights

- **The right database for each service:** documents for the catalog, search index for discovery, relational data for payments.
- **Reliable events:** transactional outbox, idempotent consumers, dead-letter queues and event contracts tested on both sides.
- **Graceful degradation:** circuit breakers with a fallback on the two synchronous calls between services.
- **Refund saga** that coordinates several services.
- **PDF certificates** with a public verification page.
- **Full observability:** a single trace follows a course completion from the gateway to the certificate email.
- **108 automated tests** against real infrastructure in containers.

The payment provider is simulated.

### How to run

Requires JDK 21, Python 3.12 and Docker.

```bash
./mvnw verify                      # tests for the Java modules
cp .env.exemplo .env               # change the values before starting
docker compose up --build          # the core services
docker compose --profile busca --profile observabilidade up --build     # everything
```

All requests go through the gateway at `http://localhost:8080`.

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
7. [Arquitetura de microsserviços](#7-arquitetura-de-microsserviços)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [Padrões de microsserviços aplicados](#9-padrões-de-microsserviços-aplicados)
10. [Gestão descentralizada de dados](#10-gestão-descentralizada-de-dados)
11. [Governança descentralizada](#11-governança-descentralizada)
12. [Observabilidade](#12-observabilidade)
13. [ADR-008: adotar microsserviços com banco por serviço](#13-adr-008-adotar-microsserviços-com-banco-por-serviço)
14. [Estrutura de repositório](#14-estrutura-de-repositório)
15. [Ciclos de vida](#15-ciclos-de-vida)
16. [API REST e eventos](#16-api-rest-e-eventos)
17. [Exemplo completo: um mês na plataforma](#17-exemplo-completo-um-mês-na-plataforma)
18. [Tratamento de erros](#18-tratamento-de-erros)
19. [Segurança](#19-segurança)
20. [Estratégia de testes](#20-estratégia-de-testes)
21. [Como rodar com Docker](#21-como-rodar-com-docker)
22. [Plano de implementação](#22-plano-de-implementação)
23. [Fechamento da série e evolução](#23-fechamento-da-série-e-evolução)
24. [Glossário](#24-glossário)
25. [Referências](#25-referências)
26. [Como rodar](#26-como-rodar)
27. [Decisões de implementação](#27-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma plataforma de cursos online junta áreas de negócio muito diferentes:

| Área | Característica |
|---|---|
| Catálogo | Instrutores editam cursos com estrutura aninhada (curso, módulos, aulas). Muda pouco, é lido o tempo todo |
| Busca | Texto livre, filtros, ordenação por relevância e nota |
| Assinaturas e pagamentos | Dinheiro, regras legais de reembolso, integração com meios de pagamento |
| Aprendizado | Cada aluno assistindo envia o progresso a cada 15 segundos. É de longe o maior volume |
| Certificados | Poucos acessos, mas uma página pública de verificação que precisa estar sempre no ar |
| Avaliações | Notas e comentários, com moderação |
| Repasses | Fechamento mensal do que cada instrutor recebe |
| Notificações | E-mails e push disparados por quase tudo |

Num único sistema, o volume do Aprendizado disputa recursos com o Pagamento, uma mudança no Catálogo exige publicar tudo, e um time não consegue evoluir a sua área sem coordenar com todos os outros.

### 1.2 Proposta

A **Trilha** divide a plataforma em **microsserviços**: serviços pequenos, cada um dono de uma área de negócio e dos seus dados, publicados e escalados de forma independente, conversando por APIs e eventos. Cada time escolhe o banco (e até a linguagem) que melhor serve ao seu serviço, dentro de alguns padrões comuns.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de cursos | Na Trilha (MVP) |
|---|---|
| Assinatura mensal com acesso a todo o catálogo | Sim |
| Compra avulsa de um curso | Sim |
| Reembolso em 7 dias | Sim (direito de arrependimento, art. 49 do CDC) |
| Busca com filtros e ordenação | Sim |
| Progresso por aula, "continuar de onde parou" | Sim |
| Certificado com código de verificação público | Sim |
| Avaliações com nota e comentário | Sim |
| Repasse aos instrutores | Sim |
| Login com perfis de aluno, instrutor e administrador | Sim (Keycloak) |
| Hospedagem e *streaming* do vídeo | Não: o vídeo fica num provedor externo, a Trilha guarda só a referência |
| Comunidade, fórum, *live*, aplicativo móvel nativo | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Aluno** | Busca, assina ou compra, assiste, avalia, recebe certificado, pede reembolso |
| **Instrutor** | Publica cursos e aulas, acompanha avaliações e repasses |
| **Administrador** | Aprova cursos, modera avaliações, fecha repasses |
| **Público** | Verifica a autenticidade de um certificado |
| **Gateway de pagamento** (simulado) | Confirma cobranças e estornos por webhook |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Oito microsserviços, cada um com o seu banco
- API gateway com autenticação por Keycloak (OAuth 2 e OpenID Connect)
- Kafka para os eventos entre serviços
- Rastreamento distribuído, métricas e painéis
- Docker Compose com perfis para subir só o necessário

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| *Streaming* de vídeo | Serviço especializado | Provedor externo (a Trilha guarda o id do vídeo) |
| Kubernetes | O Compose já mostra a topologia. O Kubernetes é tema da Unidade 4 | Unidade 4 |
| Malha de serviços (*service mesh*) | Complexidade sem necessidade no MVP | Unidade 4 |
| Nota fiscal dos repasses | Integração fiscal | Evolução |

---

## 4. Requisitos funcionais

| ID | Requisito | Serviço | Prioridade |
|---|---|---|---|
| RF01 | Cadastrar e editar curso, módulos e aulas | Catálogo | M |
| RF02 | Publicar curso (com aprovação do administrador) | Catálogo | M |
| RF03 | Buscar cursos por texto, categoria, nível e nota | Busca | M |
| RF04 | Assinar o plano mensal | Assinaturas | M |
| RF05 | Comprar um curso avulso | Assinaturas | M |
| RF06 | Pedir reembolso em até 7 dias | Assinaturas | M |
| RF07 | Matricular-se num curso (assinante ou comprador) | Aprendizado | M |
| RF08 | Registrar o progresso de uma aula | Aprendizado | M |
| RF09 | Consultar "continuar de onde parei" | Aprendizado | M |
| RF10 | Emitir certificado ao concluir | Certificados | M |
| RF11 | Verificar um certificado pelo código (público) | Certificados | M |
| RF12 | Avaliar um curso | Avaliações | M |
| RF13 | Fechar o repasse mensal dos instrutores | Repasses | M |
| RF14 | Notificar alunos e instrutores | Notificações | M |
| RF15 | Ver o rastro de uma requisição por todos os serviços | Observabilidade | M |

---

## 5. Regras de negócio

Cada regra pertence a **um** serviço. É essa divisão que permite a cada time mudar as suas regras sem coordenar com os outros.

### Catálogo

- **RN01: estrutura.** Um curso tem de 1 a 20 módulos, e cada módulo de 1 a 30 aulas. Cada aula tem duração em segundos e o id do vídeo no provedor externo.
- **RN02: publicação.** Um curso só é publicado depois de aprovado pelo administrador. Mudanças num curso publicado (nova aula, nova descrição) geram uma nova **versão** do curso. Os alunos já matriculados passam a ver a versão nova.

### Assinaturas e Pagamentos

- **RN03: plano mensal.** R$ 49,90 por mês, renovado automaticamente na mesma data, com acesso a todos os cursos publicados.
- **RN04: compra avulsa.** Preço definido pelo instrutor, entre R$ 29,90 e R$ 997,00. Acesso vitalício àquele curso.
- **RN05: reembolso.** O aluno pode pedir reembolso integral em até **7 dias corridos** da contratação (direito de arrependimento de compras fora do estabelecimento, art. 49 do CDC). O reembolso desfaz o acesso, o repasse provisório e, se houver, o certificado (seção 9.4).
- **RN06: inadimplência.** Se a renovação da assinatura falhar, há 3 novas tentativas em 5 dias. Sem sucesso, a assinatura é suspensa e as matrículas por assinatura ficam bloqueadas, sem perder o progresso.

### Aprendizado

- **RN07: progresso.** O player envia a posição a cada 15 segundos. Uma aula está **concluída** quando o aluno assistiu pelo menos **90%** da duração.
- **RN08: curso concluído.** Todas as aulas concluídas.
- **RN09: minutos para repasse.** Para cada aluno e aula, contam-se no mês os minutos efetivamente assistidos, **limitados à duração da aula**. Ver a mesma aula várias vezes não aumenta o repasse do instrutor.

### Certificados

- **RN10: emissão.** Emitido automaticamente quando o curso é concluído, com nome do aluno, curso, instrutor, carga horária (duração total arredondada **para cima** em horas) e data. Recebe um **código público** de 12 caracteres.
- **RN11: verificação.** Qualquer pessoa consulta o código e vê se o certificado é `VALIDO` ou `REVOGADO`.
- **RN12: revogação.** Um certificado é revogado se o acesso ao curso for desfeito por reembolso.

### Avaliações

- **RN13: quem pode avaliar.** Aluno matriculado com pelo menos **30% do curso** assistido. Uma avaliação por aluno por curso, editável.
- **RN14: nota do curso.** Média das notas (1 a 5), com 1 casa decimal. Cursos com menos de 5 avaliações mostram "novo".

### Repasses

- **RN15: compra avulsa.** O instrutor recebe **70% do valor líquido** da venda (valor pago menos 4% de taxa do meio de pagamento), lançado como **provisório** e confirmado depois dos 7 dias de reembolso.
- **RN16: assinatura.** Do valor líquido arrecadado com assinaturas no mês, **50% formam um fundo** dividido entre os instrutores na proporção dos minutos assistidos dos seus cursos por assinantes (RN09).
- **RN17: fechamento.** O repasse do mês é fechado no 5º dia do mês seguinte.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Implantabilidade: um time publica sozinho**

| Parte | Valor |
|---|---|
| Fonte | Time de Avaliações |
| Estímulo | Publica uma regra nova de moderação às 15h de uma terça |
| Artefato | Serviço de Avaliações |
| Ambiente | Produção, com tráfego normal |
| Resposta | Só o serviço de Avaliações é publicado. Nenhum outro time é envolvido |
| Medida | Publicação em menos de 15 minutos, sem indisponibilidade nos outros serviços |

**Escalabilidade: noite de pico de estudo**

| Parte | Valor |
|---|---|
| Fonte | 40.000 alunos assistindo ao mesmo tempo |
| Estímulo | Progresso a cada 15 s: cerca de 2.700 escritas por segundo |
| Artefato | Serviço de Aprendizado |
| Ambiente | Pico das 20h às 23h |
| Resposta | Só o Aprendizado escala. Catálogo e Pagamentos continuam com o mesmo número de instâncias |
| Medida | p95 do registro de progresso abaixo de 50 ms |

**Tolerância a falhas: Busca fora do ar**

| Parte | Valor |
|---|---|
| Fonte | Falha no OpenSearch |
| Estímulo | A Busca para de responder |
| Artefato | Plataforma |
| Ambiente | Operação normal |
| Resposta | Alunos continuam assistindo, comprando e emitindo certificados. A tela de busca mostra os cursos em destaque a partir do Catálogo |
| Medida | Nenhuma outra funcionalidade afetada |

**Observabilidade: onde está a lentidão?**

| Parte | Valor |
|---|---|
| Fonte | Suporte |
| Estímulo | "A página do meu curso demora 4 segundos" |
| Artefato | Rastreamento distribuído |
| Ambiente | Produção |
| Resposta | O rastro da requisição mostra o tempo em cada serviço e em cada banco |
| Medida | Serviço culpado identificado em menos de 5 minutos |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Autonomia | Cada serviço tem repositório de banco próprio, *pipeline* de publicação próprio e versão própria |
| Consistência | Eventual entre serviços, forte dentro de cada um |
| Segurança | Toda requisição externa autenticada no gateway. Serviços validam o token de novo e checam o perfil |
| Privacidade (LGPD) | Dados pessoais só no Keycloak e nos serviços que precisam. Eventos levam ids, não nome nem e-mail (exceto Certificados, que recebe o nome para imprimir) |

---

## 7. Arquitetura de microsserviços

### 7.1 O estilo

Richards e Ford descrevem **microsserviços** como um estilo distribuído fortemente inspirado no **contexto delimitado** (*bounded context*) do DDD: cada serviço modela **um** domínio ou processo de negócio e inclui **tudo** o que precisa para funcionar, inclusive o banco de dados. O objetivo principal é o **desacoplamento**, mesmo que isso custe duplicação.

| Característica | Na Trilha |
|---|---|
| **Contexto delimitado** | Cada serviço é dono de uma área: Catálogo, Busca, Assinaturas, Aprendizado, Certificados, Avaliações, Repasses, Notificações |
| **Banco por serviço** | Nenhum serviço lê o banco de outro (seção 10) |
| **Granularidade** | Um serviço por contexto, com propósito claro. Quando dois serviços conversam demais ou precisam de transação entre si, é sinal de que deveriam ser um só |
| **Duplicação em vez de acoplamento** | Cada serviço guarda a cópia dos dados alheios de que precisa, atualizada por eventos |
| **Implantação independente** | Imagem, versão e publicação próprias |
| **Governança descentralizada** | Cada time escolhe banco e, com justificativa, linguagem (seção 11) |
| **Infraestrutura automatizada** | Contêineres, testes automatizados e *pipeline* por serviço |

### 7.2 Comunicação

| Tipo | Quando | Na Trilha |
|---|---|---|
| **Síncrona (REST)** | O cliente precisa da resposta agora | App → gateway → serviço. Entre serviços, só em dois casos justificados (seção 9.5) |
| **Assíncrona (eventos no Kafka)** | Um serviço avisa um fato e os outros reagem | Quase toda a colaboração entre serviços |
| **Coreografia** | Fluxos simples entre poucos serviços | Matrícula, conclusão, certificado, reembolso |
| **Orquestração** | Fluxos longos com muitas decisões | Não há no MVP. O fechamento de repasse poderia virar um fluxo orquestrado (como no Aval) se crescer |

### 7.3 A série inteira lado a lado

| | Camadas | Pipeline | Microkernel | Serviços | Eventos | Espaços | Orquestração | **Microsserviços** |
|---|---|---|---|---|---|---|---|---|
| Projeto | Rango | Lastro | Despacha | Pulso | Volta | Plateia | Aval | **Trilha** |
| Divisão | Técnica | Etapas | Núcleo e plugins | Domínio | Reações | Unidades idênticas | Taxonomia | **Contexto delimitado** |
| Implantáveis | 1 | 1 | 1 | 5 | 7 | 2 a 20 cópias | 10 | **9** |
| Bancos | 1 | 1 | 1 | 1 (esquemas) | 1 por serviço | 1 + grade | 1 por serviço | **1 por serviço, tipos diferentes** |
| Escala | Tudo junto | Tudo junto | Tudo junto | Por serviço | Por consumidor | Por unidade | Por serviço e *worker* | **Por serviço** |
| Complexidade operacional | Baixa | Baixa | Baixa | Média | Alta | Muito alta | Alta | **Muito alta** |

### 7.4 Pontos fortes e fracos

Avaliação segundo as características que Richards e Ford atribuem ao estilo:

| Pontos fortes para a Trilha | Pontos fracos (tratados ou aceitos) |
|---|---|
| **Implantabilidade:** cada time publica sozinho | **Desempenho:** chamadas pela rede e conversões. Tratado evitando chamadas síncronas entre serviços |
| **Escalabilidade e elasticidade:** o Aprendizado escala sozinho | **Complexidade operacional:** muitos processos, bancos e ferramentas. Tratado com contêineres e observabilidade desde o início |
| **Tolerância a falhas:** a queda de um serviço não derruba os outros | **Consistência eventual:** uma nota nova leva alguns segundos para aparecer na busca |
| **Evolução:** um serviço pode ser reescrito sem afetar os outros | **Custo:** mais infraestrutura que um monólito |
| **Testabilidade de cada serviço:** suítes pequenas | **Teste de ponta a ponta difícil:** tratado com testes de contrato e um roteiro no Compose |
| **Autonomia dos times** | **Transações entre serviços:** tratadas com saga (seção 9.4) |

### 7.5 Quando **não** usar microsserviços

Se a Trilha fosse uma escola pequena, com 300 alunos, um time de 3 pessoas e 20 cursos, um monólito em camadas como o Rango ou um conjunto de serviços como o Pulso seria muito mais barato e simples. Microsserviços resolvem problemas de **escala de organização** (vários times) e de **escala de carga diferente por área**. Sem esses problemas, o custo não se paga.

---

## 8. Visão arquitetural da solução

### 8.1 Topologia

```mermaid
flowchart TB
    web([Site e app])
    pub([Público: verificação de certificado])
    gw_pag([Gateway de pagamento])

    kc["Keycloak<br/>identidade e tokens"]
    gw["API Gateway<br/>Spring Cloud Gateway<br/>valida token, roteia, limita"]

    subgraph servicos [Microsserviços]
        cat["Catálogo<br/>Java"]
        bus["Busca<br/>Java"]
        ass["Assinaturas<br/>Java"]
        apr["Aprendizado<br/>Java"]
        cer["Certificados<br/>Python"]
        ava["Avaliações<br/>Java"]
        rep["Repasses<br/>Java"]
        not["Notificações<br/>Java"]
    end

    subgraph dados [Bancos - um por serviço]
        mg[(MongoDB<br/>catálogo)]
        os[(OpenSearch<br/>busca)]
        pga[(PostgreSQL<br/>assinaturas)]
        rd[(Redis<br/>progresso quente)]
        pgp[(PostgreSQL<br/>aprendizado)]
        pgc[(PostgreSQL<br/>certificados)]
        pgv[(PostgreSQL<br/>avaliações)]
        pgr[(PostgreSQL<br/>repasses)]
    end

    k{{Kafka}}

    web -->|login| kc
    web -->|token| gw
    pub --> gw
    gw_pag -->|webhook| gw
    gw --> cat & bus & ass & apr & cer & ava & rep

    cat --- mg
    bus --- os
    ass --- pga
    apr --- rd
    apr --- pgp
    cer --- pgc
    ava --- pgv
    rep --- pgr

    cat & ass & apr & cer & ava & rep -->|publicam| k
    k -->|assinam| bus & apr & cer & ava & rep & not
```

### 8.2 Contextos delimitados e as relações entre eles

```mermaid
flowchart LR
    CAT[Catálogo]
    BUS[Busca]
    ASS[Assinaturas]
    APR[Aprendizado]
    CER[Certificados]
    AVA[Avaliações]
    REP[Repasses]
    NOT[Notificações]

    CAT -- "CursoPublicado, CursoAtualizado" --> BUS
    CAT -- "CursoPublicado (estrutura de aulas)" --> APR
    CAT -- "CursoPublicado (instrutor, preço)" --> REP
    AVA -- "NotaDoCursoAtualizada" --> BUS
    ASS -- "AcessoConcedido, AcessoRevogado" --> APR
    ASS -- "VendaAvulsaConfirmada, AssinaturaCobrada, Reembolsado" --> REP
    APR -- "CursoConcluido" --> CER
    APR -- "ProgressoMarcado (30%)" --> AVA
    APR -- "MinutosAssistidosDoDia" --> REP
    CER -- "CertificadoEmitido, CertificadoRevogado" --> NOT
    ASS -- "PagamentoFalhou, Reembolsado" --> NOT
    REP -- "RepasseFechado" --> NOT
```

Cada seta é um **evento**. Nenhum serviço chama o outro para saber algo que pode receber por evento.

### 8.3 Diagrama de entidades por serviço

```mermaid
classDiagram
    direction TB

    namespace Catalogo {
        class Curso {
            <<documento MongoDB>>
            +String id
            +String instrutorId
            +String titulo
            +String categoria
            +Nivel nivel
            +BigDecimal precoAvulso
            +int versao
            +StatusCurso status
            +List~Modulo~ modulos
            +int duracaoTotalSegundos()
        }
        class Modulo {
            +String titulo
            +int ordem
            +List~Aula~ aulas
        }
        class Aula {
            +String id
            +String titulo
            +int duracaoSegundos
            +String videoId
        }
    }

    namespace Assinaturas {
        class Assinatura {
            +UUID id
            +String alunoId
            +BigDecimal valor
            +LocalDate proximaCobranca
            +StatusAssinatura status
        }
        class CompraAvulsa {
            +UUID id
            +String alunoId
            +String cursoId
            +BigDecimal valor
            +Instant pagaEm
            +StatusCompra status
        }
        class Cobranca {
            +UUID id
            +BigDecimal valor
            +BigDecimal taxa
            +String idGateway
            +StatusCobranca status
        }
    }

    namespace Aprendizado {
        class Matricula {
            +UUID id
            +String alunoId
            +String cursoId
            +OrigemAcesso origem
            +StatusMatricula status
            +BigDecimal percentual
        }
        class ProgressoAula {
            +String aulaId
            +int segundosAssistidos
            +int ultimaPosicao
            +boolean concluida
        }
        class EstruturaCursoLocal {
            <<cópia por evento>>
            +String cursoId
            +Map~String,Integer~ duracaoPorAula
        }
    }

    namespace Certificados {
        class Certificado {
            <<Python / SQLAlchemy>>
            +UUID id
            +str codigoPublico
            +str nomeAluno
            +str tituloCurso
            +int cargaHoras
            +date concluidoEm
            +str status
        }
    }

    namespace Avaliacoes {
        class Avaliacao {
            +UUID id
            +String alunoId
            +String cursoId
            +int nota
            +String comentario
            +StatusModeracao moderacao
        }
        class ElegibilidadeLocal {
            <<cópia por evento>>
            +String alunoId
            +String cursoId
        }
    }

    namespace Repasses {
        class LancamentoRepasse {
            +UUID id
            +String instrutorId
            +String origem
            +BigDecimal valor
            +StatusLancamento status
            +YearMonth competencia
        }
        class MinutosMes {
            +String instrutorId
            +String cursoId
            +YearMonth competencia
            +long minutos
        }
        class FechamentoMes {
            +YearMonth competencia
            +BigDecimal receitaLiquidaAssinaturas
            +BigDecimal fundo
            +long minutosTotais
        }
    }

    Curso "1" *-- "1..20" Modulo
    Modulo "1" *-- "1..30" Aula
    Assinatura "1" --> "*" Cobranca
    CompraAvulsa "1" --> "1..*" Cobranca
    Matricula "1" *-- "*" ProgressoAula
    Matricula ..> EstruturaCursoLocal
    Avaliacao ..> ElegibilidadeLocal
    FechamentoMes "1" --> "*" LancamentoRepasse
    FechamentoMes ..> MinutosMes
```

**Como ler:**

- Não há nenhuma seta **entre** namespaces. As ligações entre serviços são só pelos ids (`alunoId`, `cursoId`, `instrutorId`) que viajam nos eventos.
- As classes `<<cópia por evento>>` são dados de outro serviço guardados localmente: o Aprendizado guarda a duração de cada aula (vinda do Catálogo) para saber quando uma aula está concluída sem chamar o Catálogo a cada 15 segundos.
- O `Curso` é um **documento**: os módulos e aulas estão dentro dele. É o motivo de o Catálogo usar MongoDB (seção 10.2).

### 8.4 Diagrama de entidades persistidas (os bancos relacionais)

```mermaid
erDiagram
    ASSINATURA ||--o{ COBRANCA : gera
    COMPRA_AVULSA ||--o{ COBRANCA : gera
    ASSINATURA {
        uuid id PK "trilha_assinaturas"
        varchar aluno_id UK
        decimal valor
        date inicio
        date proxima_cobranca
        varchar status
    }
    COMPRA_AVULSA {
        uuid id PK "trilha_assinaturas"
        varchar aluno_id
        varchar curso_id
        decimal valor
        timestamp paga_em
        varchar status
    }
    COBRANCA {
        uuid id PK "trilha_assinaturas"
        uuid assinatura_id FK
        uuid compra_id FK
        decimal valor
        decimal taxa
        varchar id_gateway UK
        varchar status
    }

    MATRICULA ||--o{ PROGRESSO_AULA : registra
    MATRICULA {
        uuid id PK "trilha_aprendizado"
        varchar aluno_id
        varchar curso_id
        varchar origem
        varchar status
        decimal percentual
        timestamp concluida_em
    }
    PROGRESSO_AULA {
        uuid matricula_id PK,FK "trilha_aprendizado"
        varchar aula_id PK
        int segundos_assistidos
        int ultima_posicao
        boolean concluida
        timestamp atualizado_em
    }
    MINUTOS_DIA {
        varchar aluno_id PK "trilha_aprendizado"
        varchar aula_id PK
        date dia PK
        int segundos
    }

    CERTIFICADO {
        uuid id PK "trilha_certificados"
        char codigo_publico UK
        varchar aluno_id
        varchar curso_id
        varchar nome_aluno
        varchar titulo_curso
        int carga_horas
        date concluido_em
        varchar status
    }

    AVALIACAO {
        uuid id PK "trilha_avaliacoes"
        varchar aluno_id
        varchar curso_id
        smallint nota
        varchar comentario
        varchar moderacao
    }

    FECHAMENTO_MES ||--o{ LANCAMENTO_REPASSE : consolida
    FECHAMENTO_MES {
        char competencia PK "trilha_repasses"
        decimal receita_liquida_assinaturas
        decimal fundo
        bigint minutos_totais
        varchar status
    }
    LANCAMENTO_REPASSE {
        uuid id PK "trilha_repasses"
        varchar instrutor_id
        char competencia FK
        varchar origem
        varchar origem_id
        decimal valor
        varchar status
    }
    MINUTOS_MES {
        varchar instrutor_id PK "trilha_repasses"
        varchar curso_id PK
        char competencia PK
        bigint minutos
    }
```

**Restrições:**

- `ASSINATURA.aluno_id`: único para assinaturas não canceladas.
- `MATRICULA`: `UNIQUE (aluno_id, curso_id)`.
- `AVALIACAO`: `UNIQUE (aluno_id, curso_id)`, para RN13.
- `CERTIFICADO.codigo_publico`: único. `UNIQUE (aluno_id, curso_id)` entre certificados válidos.
- `LANCAMENTO_REPASSE`: `UNIQUE (origem, origem_id)`. A mesma venda não gera dois lançamentos.
- `MINUTOS_DIA`: chave `(aluno_id, aula_id, dia)`, usada para aplicar o limite da RN09.

**O Catálogo** guarda cada curso como um documento MongoDB na coleção `cursos`, com índice em `instrutorId` e `status`. **A Busca** guarda um índice OpenSearch `cursos` com `titulo`, `descricao`, `categoria`, `nivel`, `nota`, `totalAvaliacoes`, `precoAvulso` e `duracaoHoras`. **O Aprendizado** guarda no Redis o *hash* `progresso:{matriculaId}` com a última posição de cada aula.

### 8.5 Sequência: concluir um curso e receber o certificado

```mermaid
sequenceDiagram
    autonumber
    participant P as Player
    participant G as API Gateway
    participant AP as Aprendizado
    participant R as Redis
    participant DB as PostgreSQL (aprendizado)
    participant K as Kafka
    participant CE as Certificados (Python)
    participant N as Notificações

    P->>G: PUT /progresso (aula 42, posição 830 s) + token
    G->>G: valida token (Keycloak)
    G->>AP: encaminha com traceparent
    AP->>R: HSET progresso:{matricula} aula-42 830
    AP->>AP: 830 / 840 s = 98,8% ≥ 90%: aula concluída
    AP->>DB: grava conclusão da aula + outbox (CursoConcluido: última aula)
    AP-->>P: 200
    DB-->>K: relay publica CursoConcluido
    K->>CE: CursoConcluido (com nome do aluno e carga 10 h)
    CE->>CE: gera código público, grava certificado
    CE->>K: CertificadoEmitido
    K->>N: CertificadoEmitido
    N-->>P: e-mail "Parabéns, seu certificado está pronto"
```

O mesmo `traceparent` (padrão W3C Trace Context) segue do gateway até o envio do e-mail, passando pelo Kafka. No Jaeger, a conclusão aparece como **um único rastro** que atravessa quatro serviços.

---

## 9. Padrões de microsserviços aplicados

A Unidade 4 do curso trata dos padrões de microsserviços. Esta tabela mostra os que a Trilha usa e onde.

| Padrão | Problema | Na Trilha |
|---|---|---|
| **API Gateway** | Clientes não devem conhecer cada serviço | Spring Cloud Gateway: roteamento, validação de token, limite de requisições, CORS |
| **Banco por serviço** | Acoplamento pelo esquema | Cada serviço com o seu banco e o seu usuário (seção 10) |
| **Persistência poliglota** | Um tipo de banco não serve a todos | MongoDB, OpenSearch, Redis e PostgreSQL |
| **CQRS** | A leitura precisa de um formato diferente da escrita | A Busca é o lado de leitura do Catálogo e das Avaliações |
| **Outbox transacional** | Gravar e publicar sem perder o evento | Em todos os serviços que publicam (como no Volta) |
| **Consumidor idempotente** | Evento entregue mais de uma vez | Tabela `evento_processado` em cada consumidor |
| **Saga por coreografia** | Desfazer uma operação que atravessa serviços | Reembolso (seção 9.4) |
| **Disjuntor e tempo limite** | Uma chamada lenta trava quem chama | Resilience4j nas duas chamadas síncronas (seção 9.5) |
| **Rastreamento distribuído** | Seguir uma requisição por vários serviços | OpenTelemetry + Jaeger (seção 12) |
| **Verificação de saúde** | Saber se um serviço está pronto | `/actuator/health` e `/health` no Python |
| **Configuração externa** | Mesma imagem em vários ambientes | Variáveis de ambiente |

### 9.1 API Gateway

| Rota | Serviço | Perfil exigido |
|---|---|---|
| `/api/v1/cursos/**` (GET) | Catálogo | público |
| `/api/v1/cursos/**` (POST, PUT) | Catálogo | instrutor |
| `/api/v1/busca/**` | Busca | público |
| `/api/v1/assinaturas/**`, `/api/v1/compras/**` | Assinaturas | aluno |
| `/api/v1/pagamentos/webhook` | Assinaturas | assinatura HMAC do gateway de pagamento |
| `/api/v1/matriculas/**`, `/api/v1/progresso/**` | Aprendizado | aluno |
| `/api/v1/certificados/verificar/{codigo}` | Certificados | público |
| `/api/v1/certificados/**` | Certificados | aluno |
| `/api/v1/avaliacoes/**` | Avaliações | público para ler, aluno para escrever |
| `/api/v1/repasses/**` | Repasses | instrutor (só os seus) e administrador |

O gateway **não tem regra de negócio**: valida o token, encaminha e aplica limites. Cada serviço valida o token **de novo** e decide o que o usuário pode fazer (defesa em profundidade).

### 9.2 CQRS: a Busca

A Busca não tem dono de nenhum dado. Ela monta um índice **só para leitura**, a partir de eventos:

| Evento | Origem | Efeito no índice |
|---|---|---|
| `CursoPublicado` | Catálogo | Cria o documento do curso |
| `CursoAtualizado` | Catálogo | Atualiza título, descrição, preço, duração |
| `CursoDespublicado` | Catálogo | Remove |
| `NotaDoCursoAtualizada` | Avaliações | Atualiza `nota` e `totalAvaliacoes` |

Se o índice se perder, ele é reconstruído lendo os tópicos desde o início (retenção de 30 dias, mais um evento de "estado atual" publicado pelo Catálogo e pelas Avaliações toda madrugada).

### 9.3 Outbox, idempotência e DLQ

Iguais aos do Volta (seção 10 daquele documento): evento gravado na tabela `outbox` na mesma transação, *relay* que publica, consumidor que registra `evento_processado`, DLQ por tópico. No Certificados, em Python, o mesmo padrão é implementado com SQLAlchemy e `confluent-kafka`. **O padrão é comum, a biblioteca não**: cada time implementa na sua linguagem, seguindo o mesmo contrato de evento.

### 9.4 Saga por coreografia: o reembolso

```mermaid
sequenceDiagram
    autonumber
    actor A as Aluno
    participant AS as Assinaturas
    participant K as Kafka
    participant AP as Aprendizado
    participant CE as Certificados
    participant RE as Repasses
    participant N as Notificações

    A->>AS: POST /compras/{id}/reembolso (dentro de 7 dias)
    AS->>AS: valida prazo, pede estorno ao gateway
    AS->>K: Reembolsado (compraId, alunoId, cursoId)
    par cada serviço desfaz a sua parte
        K->>AP: revoga matrícula (progresso guardado, acesso bloqueado)
        AP->>K: AcessoRevogado
    and
        K->>RE: cancela lançamento provisório
    and
        K->>CE: revoga certificado, se houver
        CE->>K: CertificadoRevogado
    and
        K->>N: "Reembolso de R$ 197,00 solicitado"
    end
```

**Por que coreografia aqui, e não orquestração como no Aval?** O reembolso tem passos **independentes**: revogar o acesso, cancelar o repasse e revogar o certificado não dependem uns dos outros, e nenhum pode falhar por regra de negócio (só por falha técnica, tratada com novas tentativas e DLQ). Não há decisão de caminho nem espera humana. Um orquestrador acrescentaria um ponto central sem ganho.

### 9.5 As duas chamadas síncronas entre serviços

A regra é evitar, mas há dois casos em que a resposta é necessária **na hora**:

| Chamada | Por quê | Proteção | Se falhar |
|---|---|---|---|
| Aprendizado → Assinaturas: "este aluno tem acesso a este curso?" | Ao matricular, o aluno espera a resposta | Tempo limite de 300 ms, disjuntor, cache de 5 min da resposta positiva | Matrícula recusada com "tente em instantes". O progresso de quem já está matriculado não depende disso |
| Busca → Catálogo: "cursos em destaque" | Plano B quando o OpenSearch está fora | Tempo limite de 500 ms, disjuntor | Página de busca sem resultados e com aviso |

A primeira poderia ser evitada guardando no Aprendizado uma cópia dos acessos (por eventos `AcessoConcedido`). E é isso que acontece: a chamada síncrona é só o **plano B** para o caso de o evento ainda não ter chegado (compra feita há 1 segundo). É o equilíbrio entre consistência eventual e experiência do usuário.

---

## 10. Gestão descentralizada de dados

### 10.1 Regra

Cada serviço é o **único dono** dos seus dados. Nenhum outro serviço lê ou escreve no banco dele. Quem precisa de um dado de outro serviço:

1. recebe por **evento** e guarda uma cópia local (o caso normal); ou
2. pergunta pela **API** (só nos casos da seção 9.5).

### 10.2 Por que cada banco

| Serviço | Banco | Por quê |
|---|---|---|
| Catálogo | **MongoDB** | O curso é naturalmente um documento aninhado (módulos e aulas dentro). Lido inteiro de uma vez. Estrutura que muda com frequência (novos campos por categoria) |
| Busca | **OpenSearch** | Busca textual com relevância, filtros e agregações (contagem por categoria) |
| Assinaturas | **PostgreSQL** | Dinheiro: transações ACID, restrições e auditoria |
| Aprendizado | **Redis + PostgreSQL** | O Redis recebe as 2.700 escritas por segundo de posição. A cada aula concluída e a cada 5 minutos, o estado é gravado no PostgreSQL, que é a fonte da verdade. O Redis pode ser perdido sem perder conclusões |
| Certificados | **PostgreSQL** | Poucos registros, que precisam durar para sempre |
| Avaliações | **PostgreSQL** | Relacional simples, com moderação |
| Repasses | **PostgreSQL** | Dinheiro e fechamento mensal |
| Notificações | nenhum | Só reage e envia. O registro de envio fica nos logs |

### 10.3 Dados duplicados de propósito

| Dado | Dono | Copiado em | Para quê |
|---|---|---|---|
| Duração das aulas | Catálogo | Aprendizado | Saber se a aula foi concluída |
| Instrutor e preço do curso | Catálogo | Repasses | Calcular repasse |
| Título e descrição | Catálogo | Busca | Buscar |
| Nota média | Avaliações | Busca | Ordenar por nota |
| Acesso do aluno ao curso | Assinaturas | Aprendizado | Liberar o player |
| "Aluno assistiu 30%" | Aprendizado | Avaliações | Permitir avaliar |
| Nome do aluno e título do curso | Keycloak e Catálogo | Certificados | Imprimir o certificado. Uma vez emitido, o certificado **não** muda se o curso mudar de nome |

### 10.4 Relatórios que cruzam serviços

"Quantos alunos que compraram o curso X concluíram em 30 dias?" envolve Assinaturas e Aprendizado. Sem banco compartilhado (diferente do Pulso), a resposta vem de um **repositório analítico** alimentado pelos eventos de todos os serviços. No MVP, esse repositório não existe. Ele fica como evolução (seção 23), e a pergunta é respondida pelos painéis de cada serviço.

---

## 11. Governança descentralizada

A Unidade 4 do curso trata da **governança técnica descentralizada**: cada time tem liberdade para escolher a sua tecnologia, dentro de alguns padrões obrigatórios.

### 11.1 O que é obrigatório para todos

| Padrão | Por quê |
|---|---|
| Contêiner Docker com usuário sem privilégios | Implantação uniforme |
| Verificação de saúde HTTP | O orquestrador de contêineres sabe se o serviço está vivo |
| Métricas no formato Prometheus | Painéis comuns |
| Rastreamento com OpenTelemetry e `traceparent` propagado em HTTP e Kafka | Um rastro atravessa serviços de linguagens diferentes |
| Logs em JSON na saída padrão, com `trace_id` | Busca de logs por requisição |
| Eventos no formato do envelope comum (o mesmo do Volta) e documentados em AsyncAPI | Qualquer time consome qualquer evento |
| APIs documentadas em OpenAPI | Contratos claros |
| Token validado em todo serviço | Segurança |
| Testes de contrato para eventos e APIs | Um time não quebra o outro |

### 11.2 O que cada time escolhe

| Escolha | Exemplo na Trilha |
|---|---|
| Banco | MongoDB no Catálogo, OpenSearch na Busca, Redis no Aprendizado |
| Linguagem | **Python (FastAPI)** no Certificados |
| Bibliotecas e estrutura interna | Camadas no Catálogo, arquitetura limpa nos Repasses |

### 11.3 Por que Python no Certificados

| Motivo | |
|---|---|
| Geração de PDF | O time escolheu WeasyPrint, que gera PDF a partir de HTML e CSS, com tipografia de qualidade para o certificado |
| Time | O time de Certificados é o mesmo de dados e conhece melhor Python |
| Risco baixo | Serviço pequeno, pouco acessado, com contrato simples (um evento entra, um evento sai, uma consulta pública) |

**O custo dessa liberdade**, que Richards e Ford também apontam: mais de uma linguagem exige mais de uma esteira de build, de imagem base e de política de atualização de dependências. Por isso a Trilha limita a **duas linguagens** (Java e Python). Uma terceira exige uma ADR própria.

---

## 12. Observabilidade

Com nove serviços, "olhar o log" deixa de funcionar. A Trilha adota os três pilares, com ferramentas do ecossistema da **CNCF** (Cloud Native Computing Foundation), tema da Unidade 4.

| Pilar | Ferramenta | O que responde |
|---|---|---|
| **Rastros** | OpenTelemetry (instrumentação e *collector*) + **Jaeger** | Por onde passou esta requisição, quanto tempo em cada serviço e banco |
| **Métricas** | **Prometheus** + **Grafana** | Quantas requisições, quantos erros, qual latência, qual atraso de consumo no Kafka |
| **Logs** | JSON na saída padrão com `trace_id` | O que aconteceu dentro de um serviço numa requisição específica |

### 12.1 Como o rastro atravessa tudo

```mermaid
flowchart LR
    gw[Gateway] -- "HTTP + traceparent" --> ap[Aprendizado]
    ap -- "outbox: traceparent no envelope" --> k{{Kafka}}
    k -- "cabeçalho traceparent" --> ce["Certificados (Python)"]
    ce -- "traceparent" --> k
    k --> no[Notificações]
    gw & ap & ce & no -. "spans via OTLP" .-> col[OpenTelemetry Collector]
    col --> j[Jaeger]
    col --> p[Prometheus]
    p --> g[Grafana]
```

### 12.2 Painéis mínimos no Grafana

| Painel | Métricas |
|---|---|
| Visão geral | Requisições por segundo, taxa de erro e p95 por serviço (método RED) |
| Kafka | Atraso de consumo por grupo e tópico. Tamanho das DLQs |
| Aprendizado | Escritas de progresso por segundo, uso do Redis, tempo de gravação no PostgreSQL |
| Negócio | Assinaturas novas por dia, reembolsos, certificados emitidos |

### 12.3 Alertas

| Alerta | Condição |
|---|---|
| Serviço com erro | Taxa de erro acima de 2% por 5 minutos |
| Lentidão | p95 acima do objetivo do serviço por 10 minutos |
| Consumidor atrasado | Atraso de consumo acima de 10.000 mensagens por 5 minutos |
| DLQ crescendo | Qualquer mensagem nova numa DLQ |

---

## 13. ADR-008: adotar microsserviços com banco por serviço

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-11 |
| **Contexto** | A plataforma tem oito áreas de negócio com cargas muito diferentes (o progresso de aulas é ordens de grandeza maior que o resto) e seis times que precisam publicar de forma independente. As áreas têm necessidades de dados diferentes (documentos, busca textual, alto volume de escrita, transações financeiras). A plataforma precisa continuar no ar mesmo com uma área com problema. |
| **Decisão** | Microsserviços por contexto delimitado, cada um com o seu banco escolhido pelo time. Comunicação preferencialmente por eventos no Kafka, com outbox e consumidores idempotentes. Duas chamadas síncronas, protegidas por tempo limite e disjuntor. API Gateway com Keycloak. Governança com padrões obrigatórios mínimos e liberdade de banco e linguagem (no máximo duas). Observabilidade com OpenTelemetry, Jaeger, Prometheus e Grafana. |
| **Alternativas consideradas** | **Serviços com banco compartilhado (como o Pulso):** mais simples e com relatórios fáceis, mas o volume do Aprendizado pesaria no banco de todos, e os times dependeriam uns dos outros para mudar tabelas. **Monólito modular:** um único implantável com módulos bem separados. É o melhor ponto de partida para muitas empresas e seria a recomendação se houvesse um ou dois times. Não atende à escala diferente do Aprendizado nem à publicação independente de seis times. **Microsserviços menores (um por entidade):** "Cobrança", "Assinatura", "Compra" separados criariam transações distribuídas para cada pagamento. |
| **Consequências** | (+) Publicação e escala independentes. Cada área com o banco certo. Falhas isoladas. Times autônomos. (−) Consistência eventual. Muita infraestrutura. Relatórios entre serviços exigem um repositório analítico. Observabilidade passa a ser obrigatória, não opcional. Reavaliar a junção de serviços se dois deles passarem a mudar sempre juntos. |

---

## 14. Estrutura de repositório

A Trilha usa um repositório com uma pasta por serviço (*monorepo*) para facilitar o curso. Em produção, cada serviço poderia ter o seu repositório. O que importa é que **cada pasta tem build, imagem e publicação próprios**.

```
trilha/
├── docker-compose.yml
├── .env.exemplo
├── infra/
│   ├── postgres/init/01_bancos.sql
│   ├── keycloak/realm-trilha.json
│   ├── kafka/criar-topicos.sh
│   ├── otel/collector.yaml
│   ├── prometheus/prometheus.yml
│   └── grafana/provisioning/          (fontes de dados e painéis)
├── contratos/
│   ├── eventos/asyncapi.yaml           (todos os eventos, com exemplos)
│   └── apis/*.openapi.yaml
├── gateway/                            (Java, Spring Cloud Gateway)
├── servico-catalogo/                   (Java, MongoDB)
├── servico-busca/                      (Java, OpenSearch)
├── servico-assinaturas/                (Java, PostgreSQL)
├── servico-aprendizado/                (Java, Redis + PostgreSQL)
├── servico-certificados/               (Python, FastAPI, PostgreSQL)
│   ├── Dockerfile
│   ├── pyproject.toml
│   └── app/  api.py  consumidor.py  emissor.py  pdf.py  modelos.py
├── servico-avaliacoes/                 (Java, PostgreSQL)
├── servico-repasses/                   (Java, PostgreSQL)
└── servico-notificacoes/               (Java)
```

**Não existe uma biblioteca compartilhada de domínio.** O único artefato compartilhado é a pasta `contratos/`, com a **descrição** dos eventos e APIs. Cada serviço gera ou escreve as suas próprias classes a partir dela.

---

## 15. Ciclos de vida

### 15.1 Assinatura (Assinaturas)

```mermaid
stateDiagram-v2
    [*] --> ATIVA: primeira cobrança aprovada
    ATIVA --> ATIVA: renovação mensal aprovada
    ATIVA --> EM_ATRASO: renovação recusada
    EM_ATRASO --> ATIVA: nova tentativa aprovada (até 3 em 5 dias)
    EM_ATRASO --> SUSPENSA: tentativas esgotadas (RN06)
    SUSPENSA --> ATIVA: aluno atualiza o cartão e paga
    ATIVA --> CANCELADA: aluno cancela (acesso até o fim do período pago)
    ATIVA --> REEMBOLSADA: reembolso em até 7 dias (RN05)
    CANCELADA --> [*]
    REEMBOLSADA --> [*]
```

### 15.2 Matrícula (Aprendizado)

```mermaid
stateDiagram-v2
    [*] --> ATIVA: AcessoConcedido
    ATIVA --> CONCLUIDA: todas as aulas concluídas (RN08)
    ATIVA --> BLOQUEADA: assinatura suspensa
    BLOQUEADA --> ATIVA: assinatura reativada
    ATIVA --> REVOGADA: reembolso
    CONCLUIDA --> REVOGADA: reembolso
    CONCLUIDA --> [*]
    REVOGADA --> [*]
```

### 15.3 Lançamento de repasse (Repasses)

```mermaid
stateDiagram-v2
    [*] --> PROVISORIO: venda avulsa confirmada
    PROVISORIO --> CONFIRMADO: 7 dias sem reembolso
    PROVISORIO --> CANCELADO: reembolso
    [*] --> CONFIRMADO: fundo de assinaturas no fechamento
    CONFIRMADO --> PAGO: fechamento do mês (RN17)
    PAGO --> [*]
    CANCELADO --> [*]
```

---

## 16. API REST e eventos

### 16.1 Endpoints principais (pelo gateway)

| Método | Caminho | Serviço | Descrição |
|---|---|---|---|
| POST | `/api/v1/cursos` | Catálogo | Cria curso (instrutor) |
| POST | `/api/v1/cursos/{id}/publicacao` | Catálogo | Pede publicação |
| GET | `/api/v1/cursos/{id}` | Catálogo | Curso com módulos e aulas |
| GET | `/api/v1/busca?q=&categoria=&nivel=&ordem=nota` | Busca | Busca |
| POST | `/api/v1/assinaturas` | Assinaturas | Assina o plano mensal |
| POST | `/api/v1/compras` | Assinaturas | `{cursoId}`: compra avulsa |
| POST | `/api/v1/compras/{id}/reembolso` | Assinaturas | Reembolso (até 7 dias) |
| POST | `/api/v1/pagamentos/webhook` | Assinaturas | Retorno do gateway de pagamento |
| POST | `/api/v1/matriculas` | Aprendizado | `{cursoId}` |
| PUT | `/api/v1/progresso` | Aprendizado | `{matriculaId, aulaId, posicaoSegundos}` |
| GET | `/api/v1/matriculas/{id}/continuar` | Aprendizado | Próxima aula e posição |
| GET | `/api/v1/certificados/verificar/{codigo}` | Certificados | Verificação pública |
| GET | `/api/v1/certificados/{id}/pdf` | Certificados | PDF do certificado |
| PUT | `/api/v1/cursos/{id}/avaliacao` | Avaliações | `{nota, comentario}` |
| GET | `/api/v1/repasses/{competencia}` | Repasses | Extrato do instrutor |

### 16.2 Eventos

| Tópico | Eventos | Produtor | Consumidores |
|---|---|---|---|
| `catalogo` | `CursoPublicado`, `CursoAtualizado`, `CursoDespublicado` | Catálogo | Busca, Aprendizado, Repasses |
| `assinaturas` | `AssinaturaCobrada`, `VendaAvulsaConfirmada`, `AcessoConcedido`, `PagamentoFalhou`, `AssinaturaSuspensa`, `Reembolsado` | Assinaturas | Aprendizado, Repasses, Notificações |
| `aprendizado` | `ProgressoMarcado`, `CursoConcluido`, `AcessoRevogado`, `MinutosAssistidosDoDia` | Aprendizado | Certificados, Avaliações, Repasses, Notificações |
| `certificados` | `CertificadoEmitido`, `CertificadoRevogado` | Certificados | Notificações |
| `avaliacoes` | `NotaDoCursoAtualizada` | Avaliações | Busca |
| `repasses` | `RepasseFechado` | Repasses | Notificações |

Todos com chave de partição pelo id principal (aluno ou curso), envelope comum (`eventoId`, `tipo`, `versao`, `ocorridoEm`, `correlacaoId`, `traceparent`, `dados`) e DLQ `<tópico>.dlq`.

**`MinutosAssistidosDoDia`** é um evento **agregado**: em vez de mandar 2.700 eventos por segundo para os Repasses, o Aprendizado consolida à meia-noite os minutos de cada aluno em cada aula (já com o limite da RN09) e publica um evento por aluno e curso. É um exemplo de como desenhar eventos pensando em quem consome.

---

## 17. Exemplo completo: um mês na plataforma

### 17.1 O cenário

| Pessoa | Papel |
|---|---|
| **Paulo Mendes** | Instrutor. Publicou o curso **"Docker do zero"** (6 módulos, 42 aulas, 560 minutos), com preço avulso de **R$ 197,00** |
| **Beatriz Souza** | Aluna, assina o plano mensal |
| **Diego Rocha** | Aluno, compra o curso avulso e depois pede reembolso |

### 17.2 Beatriz: assinatura, curso e certificado

| Data | Fato | Serviço | Eventos |
|---|---|---|---|
| 01/12 (ter) | Assina o plano mensal: R$ 49,90 | Assinaturas | `AssinaturaCobrada`, `AcessoConcedido` |
| 01/12 | Busca "docker" e encontra o curso | Busca | — |
| 01/12 | Matricula-se | Aprendizado | — |
| 01/12 a 18/12 | Assiste às aulas (progresso a cada 15 s) | Aprendizado | `MinutosAssistidosDoDia` (diário) |
| 05/12 | Passa de 30% do curso | Aprendizado | `ProgressoMarcado` (habilita avaliação) |
| 19/12 (sáb) | Conclui a aula 42: 830 s de 840 s = 98,8% ≥ 90% (RN07) | Aprendizado | `CursoConcluido` |
| 19/12 | Certificado emitido: carga de teto(560 / 60) = **10 horas** (RN10), código `TRL-7K2M-9QXA` | Certificados | `CertificadoEmitido` |
| 19/12 | Avalia com nota 5 | Avaliações | `NotaDoCursoAtualizada` |

Verificação pública do certificado:

```http
GET /api/v1/certificados/verificar/TRL-7K2M-9QXA
```

```json
{
  "codigo": "TRL-7K2M-9QXA",
  "status": "VALIDO",
  "aluno": "Beatriz Souza",
  "curso": "Docker do zero",
  "instrutor": "Paulo Mendes",
  "cargaHoras": 10,
  "concluidoEm": "2026-12-19"
}
```

### 17.3 Diego: compra avulsa e reembolso

| Data | Fato | Efeito |
|---|---|---|
| 03/12 (qui) | Compra o curso por R$ 197,00 | `VendaAvulsaConfirmada`. Repasses lança **provisório** para Paulo: 197,00 × (1 − 4%) × 70% = **R$ 132,38** (RN15) |
| 03/12 a 07/12 | Assiste a 12% do curso | — |
| 08/12 (ter) | Pede reembolso: 5 dias depois da compra, dentro dos 7 (RN05) | Saga da seção 9.4 |
| 08/12 | Assinaturas estorna R$ 197,00 e publica `Reembolsado` | — |
| 08/12 | Aprendizado revoga a matrícula (o progresso fica guardado, mas o acesso é bloqueado) | `AcessoRevogado` |
| 08/12 | Repasses cancela o lançamento de R$ 132,38 | — |
| 08/12 | Certificados: não há certificado para revogar | — |

Se o Diego tivesse concluído o curso e recebido o certificado antes de pedir o reembolso, o certificado seria **revogado** (RN12), e a verificação pública mostraria `"status": "REVOGADO"`.

### 17.4 O repasse de dezembro de Paulo

Fechamento em **05/01/2027** (RN17), com os números da plataforma inteira em dezembro:

| Item | Conta | Valor |
|---|---|---|
| Assinantes ativos cobrados em dezembro | — | 5.000 |
| Receita bruta de assinaturas | 5.000 × 49,90 | 249.500,00 |
| Receita líquida | 249.500,00 × (1 − 4%) | 239.520,00 |
| **Fundo de repasse** (RN16) | 239.520,00 × 50% | **119.760,00** |
| Minutos assistidos por assinantes na plataforma (com limite da RN09) | — | 1.200.000 |
| Valor por minuto | 119.760,00 / 1.200.000 | 0,0998 |
| Minutos dos cursos de Paulo por assinantes | — | 36.000 (3% do total) |
| **Parte de Paulo no fundo** | 36.000 × 0,0998 | **3.592,80** |

Os 560 minutos da Beatriz estão dentro dos 36.000 e valem, sozinhos, 560 × 0,0998 = R$ 55,89 para o Paulo.

Supondo que Paulo também tenha **3 vendas avulsas** confirmadas no mês (sem reembolso), cada uma de R$ 132,38:

| Origem | Valor |
|---|---|
| Fundo de assinaturas | 3.592,80 |
| Vendas avulsas (3 × 132,38) | 397,14 |
| **Total do repasse de dezembro** | **3.989,94** |

A venda do Diego não entra: foi cancelada pelo reembolso.

### 17.5 O rastro de uma conclusão no Jaeger

```text
trace_id 4bf92f3577b34da6a3ce929d0e0e4736                       total 412 ms
├─ gateway            PUT /api/v1/progresso                      18 ms
│  └─ aprendizado     registrarProgresso                         14 ms
│     ├─ redis        HSET progresso:...                          1 ms
│     └─ postgres     INSERT progresso_aula, outbox               6 ms
├─ aprendizado        relay outbox → kafka (CursoConcluido)        9 ms   (+180 ms de espera do relay)
├─ certificados       consumir CursoConcluido (Python)           121 ms
│  ├─ postgres        INSERT certificado                          7 ms
│  └─ weasyprint      gerar PDF                                   96 ms
└─ notificacoes       consumir CertificadoEmitido                 22 ms
   └─ smtp            enviar e-mail                                17 ms
```

A geração do PDF é a parte mais lenta, e o rastro mostra isso sem que ninguém precise abrir log. Como ela acontece de forma assíncrona, a Beatriz não espera por ela: o player já tinha recebido o 200 em 18 ms.

### 17.6 A Busca cai durante a noite

Às 21h de 19/12, o OpenSearch para. O que acontece:

| Funcionalidade | Situação |
|---|---|
| Assistir, registrar progresso, concluir | Normal |
| Comprar e assinar | Normal |
| Certificados e avaliações | Normal |
| Busca | Plano B: o gateway encaminha, a Busca não consegue o índice e chama o Catálogo para os cursos em destaque (seção 9.5) |
| Nota da Beatriz na busca | Fica na fila do Kafka. Quando o OpenSearch volta, a Busca processa `NotaDoCursoAtualizada` e o índice é atualizado |

---

## 18. Tratamento de erros

| Situação | Onde | Resultado |
|---|---|---|
| Token ausente ou expirado | Gateway | 401 |
| Perfil sem permissão | Serviço | 403 |
| Instrutor tenta ver o repasse de outro instrutor | Repasses | 403 |
| Reembolso depois de 7 dias | Assinaturas | 422 |
| Matrícula sem acesso | Aprendizado | 403 |
| Matrícula logo depois da compra, evento ainda não chegou | Aprendizado | Consulta síncrona às Assinaturas (seção 9.5) e matrícula criada |
| Assinaturas fora do ar nesse momento | Aprendizado | 503 com `Retry-After` |
| Avaliação antes de 30% | Avaliações | 422 |
| Código de certificado inexistente | Certificados | 404 |
| Serviço de destino fora do ar | Gateway | 503 só para as rotas daquele serviço |
| Evento inválido | Consumidor | DLQ |
| Webhook de pagamento repetido | Assinaturas | 200 sem efeito (`id_gateway` único) |

Todas as respostas de erro seguem o *Problem Details* (RFC 9457), **inclusive no serviço em Python**: é um dos padrões obrigatórios da seção 11.1.

---

## 19. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01. Pela primeira vez na série, a autenticação é implementada de verdade.

### 19.1 Autenticação e autorização com Keycloak

| Item | Configuração |
|---|---|
| Realm | `trilha` |
| Clientes | `trilha-web` (público, fluxo *Authorization Code* com PKCE) e `trilha-servicos` (confidencial, para chamadas entre serviços com *client credentials*) |
| Perfis (*realm roles*) | `aluno`, `instrutor`, `admin` |
| Token | JWT assinado, validade de 5 minutos, *refresh token* de 30 minutos |
| Validação | Gateway e **cada serviço** validam assinatura, emissor, público e validade usando as chaves públicas do Keycloak (JWKS) |

### 19.2 Riscos

| Risco | Como aparece na Trilha | Tratamento |
|---|---|---|
| **Broken Access Control** | Aluno acessando curso sem acesso; instrutor vendo repasse de outro | Cada serviço checa o dono do recurso pelo `sub` do token, não só o perfil |
| **Identification and Authentication Failures** | Senhas e sessões | Delegado ao Keycloak: política de senha, bloqueio por tentativas, MFA opcional para instrutores |
| **Chamadas internas sem identidade** | Um serviço comprometido chama outro como se fosse o usuário | Chamadas síncronas entre serviços usam token próprio (*client credentials*) com escopo mínimo |
| **Software and Data Integrity Failures** | Webhook de pagamento falso | Assinatura HMAC do gateway de pagamento |
| **Vulnerable and Outdated Components** | Duas linguagens, muitas dependências | Varredura de dependências e de imagens em cada *pipeline* (OWASP Dependency-Check para Java, `pip-audit` para Python) |
| **Security Misconfiguration** | Bancos e painéis expostos | Nenhum banco nem painel publicado no host fora do perfil `observabilidade`. Keycloak em modo de desenvolvimento **só** no Compose local |
| **Security Logging and Monitoring Failures** | Ataque espalhado por vários serviços | `trace_id` em todos os logs e alertas da seção 12.3 |
| **Dados pessoais (LGPD)** | Nome e e-mail espalhados | Ficam no Keycloak. Os serviços guardam só o `sub`. Exceção justificada: o Certificados guarda o nome impresso |

---

## 20. Estratégia de testes

### 20.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Regras de cada serviço (conclusão, carga horária, repasse, reembolso) | JUnit ou pytest, sem infraestrutura |
| Integração por serviço | Cada serviço com o seu banco e o Kafka | Testcontainers (Java e Python) |
| **Contrato de API** | Consumidor e provedor das duas chamadas síncronas | Spring Cloud Contract ou Pact |
| **Contrato de evento** | Todos os eventos | Exemplos do `asyncapi.yaml` validados por produtores e consumidores, nas duas linguagens |
| Ponta a ponta | Fluxos da seção 17 | Compose completo, poucos testes |
| Resiliência | Serviço ou banco parado | `docker compose stop` durante o roteiro |
| Observabilidade | Rastro atravessa serviços | Teste verifica no Jaeger que um `CursoConcluido` gera um rastro com spans de 4 serviços |

### 20.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Aula de 840 s, posição 756 s (90%) | concluída |
| T02 | Aula de 840 s, posição 755 s | não concluída |
| T03 | Curso de 560 min | carga de 10 h |
| T04 | Curso de 540 min | carga de 9 h |
| T05 | Aluno assiste a mesma aula de 14 min 3 vezes no mês | conta 14 min (RN09) |
| T06 | Venda avulsa de R$ 197,00 | lançamento provisório de R$ 132,38 |
| T07 | Fundo de dezembro com os números da seção 17.4 | R$ 119.760,00 e Paulo com R$ 3.592,80 |
| T08 | Reembolso no 7º dia | aceito |
| T09 | Reembolso no 8º dia | 422 |
| T10 | Reembolso com certificado emitido | certificado `REVOGADO` |
| T11 | Reembolso | lançamento provisório cancelado, matrícula revogada |
| T12 | Avaliação com 29% assistido | 422 |
| T13 | Segunda avaliação do mesmo aluno | atualiza a existente |
| T14 | Curso com 4 avaliações | aparece como "novo" |
| T15 | `CursoConcluido` entregue duas vezes | um certificado |
| T16 | Matrícula 1 s depois da compra | aceita via chamada síncrona |
| T17 | Assinaturas fora do ar e evento ainda não chegou | 503 |
| T18 | OpenSearch parado | busca cai para o plano B, demais funções normais |
| T19 | Redis do Aprendizado apagado | progresso continua do último ponto gravado no PostgreSQL (no máximo 5 min antes) e conclusões intactas |
| T20 | Token de aluno em `/repasses` | 403 |
| T21 | Instrutor A pede repasse do instrutor B | 403 |
| T22 | Erro no Certificados (Python) | resposta em *Problem Details* |
| T23 | Rastro de uma conclusão | spans de gateway, aprendizado, certificados e notificações com o mesmo `trace_id` |
| T24 | Campo removido de um evento publicado | teste de contrato de evento falha |

---

## 21. Como rodar com Docker

### 21.1 Perfis

São 21 contêineres no total. Para caber num notebook comum, o Compose usa **perfis**:

| Perfil | Sobe | Memória aproximada |
|---|---|---|
| (nenhum, padrão) | Gateway, Keycloak, Kafka, PostgreSQL, MongoDB, Redis e os 7 serviços sem a Busca | ~5 GB |
| `busca` | OpenSearch e o serviço de Busca | +1,5 GB |
| `observabilidade` | OpenTelemetry Collector, Jaeger, Prometheus e Grafana | +1 GB |

```bash
cp .env.exemplo .env

# essencial
docker compose up --build

# tudo
docker compose --profile busca --profile observabilidade up --build
```

Sem o perfil `observabilidade`, os serviços continuam funcionando: o exportador do OpenTelemetry só registra que o *collector* não está acessível.

### 21.2 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Perfil |
|---|---|---|---|
| `gateway` | build local | **8080** | padrão |
| `keycloak` | `quay.io/keycloak/keycloak:26.0.7` | **8180** | padrão |
| `postgres` | `postgres:16-alpine` | não | padrão |
| `mongo` | `mongo:7.0` | não | padrão |
| `redis` | `redis:7.4-alpine` | não | padrão |
| `kafka`, `kafka-init` | `apache/kafka:3.9.0` | não | padrão |
| `catalogo`, `assinaturas`, `aprendizado`, `avaliacoes`, `repasses`, `notificacoes` | build local (Java) | não | padrão |
| `certificados` | build local (Python) | não | padrão |
| `mailpit` | `axllent/mailpit:v1.21` | **8025** | padrão (caixa de e-mail de teste) |
| `opensearch` | `opensearchproject/opensearch:2.18.0` | não | `busca` |
| `busca` | build local (Java) | não | `busca` |
| `otel-collector` | `otel/opentelemetry-collector-contrib:0.115.1` | não | `observabilidade` |
| `jaeger` | `jaegertracing/all-in-one:1.64.0` | **16686** | `observabilidade` |
| `prometheus` | `prom/prometheus:v3.0.1` | **9090** | `observabilidade` |
| `grafana` | `grafana/grafana:11.4.0` | **3000** | `observabilidade` |

O Keycloak publica a porta 8180 porque o navegador precisa chegar à tela de login. Num ambiente real, ele ficaria atrás do mesmo domínio do site.

### 21.3 `docker-compose.yml`

```yaml
name: trilha

x-java: &java
  build:
    context: .
    dockerfile: infra/docker/Dockerfile.java
  restart: unless-stopped
  networks: [trilha]
  healthcheck:
    test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
    interval: 10s
    timeout: 3s
    retries: 12
    start_period: 40s

x-ambiente: &ambiente
  SPRING_PROFILES_ACTIVE: docker
  KAFKA_BOOTSTRAP: kafka:9092
  JWT_ISSUER: http://localhost:8180/realms/trilha
  JWK_SET_URI: http://keycloak:8180/realms/trilha/protocol/openid-connect/certs
  OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4318
  OTEL_METRICS_EXPORTER: none
  DB_PASSWORD: ${TRILHA_DB_PASSWORD}

x-espera-base: &espera-base
  postgres: { condition: service_healthy }
  kafka-init: { condition: service_completed_successfully }
  keycloak: { condition: service_healthy }

services:
  # ---------- infraestrutura ----------
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: ${POSTGRES_ADMIN_USER}
      POSTGRES_PASSWORD: ${POSTGRES_ADMIN_PASSWORD}
      TRILHA_DB_PASSWORD: ${TRILHA_DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./infra/postgres/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_ADMIN_USER}"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [trilha]

  mongo:
    image: mongo:7.0
    environment:
      MONGO_INITDB_ROOT_USERNAME: ${MONGO_USER}
      MONGO_INITDB_ROOT_PASSWORD: ${MONGO_PASSWORD}
    volumes:
      - mongo-dados:/data/db
    healthcheck:
      test: ["CMD", "mongosh", "--quiet", "--eval", "db.adminCommand('ping').ok"]
      interval: 10s
      timeout: 5s
      retries: 12
    networks: [trilha]

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--requirepass", "${REDIS_PASSWORD}"]
    environment:
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "redis-cli -a $$REDIS_PASSWORD ping | grep PONG"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [trilha]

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
    networks: [trilha]

  kafka-init:
    image: apache/kafka:3.9.0
    depends_on:
      kafka: { condition: service_healthy }
    volumes:
      - ./infra/kafka/criar-topicos.sh:/criar-topicos.sh:ro
    entrypoint: ["/bin/sh", "/criar-topicos.sh"]
    restart: "no"
    networks: [trilha]

  keycloak:
    image: quay.io/keycloak/keycloak:26.0.7
    command: ["start-dev", "--import-realm", "--http-port=8180", "--health-enabled=true"]
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: ${KEYCLOAK_ADMIN}
      KC_BOOTSTRAP_ADMIN_PASSWORD: ${KEYCLOAK_ADMIN_PASSWORD}
      KC_DB: postgres
      KC_DB_URL: jdbc:postgresql://postgres:5432/keycloak
      KC_DB_USERNAME: keycloak
      KC_DB_PASSWORD: ${TRILHA_DB_PASSWORD}
      KC_HOSTNAME: http://localhost:8180
      KC_HOSTNAME_BACKCHANNEL_DYNAMIC: "true"
    volumes:
      - ./infra/keycloak:/opt/keycloak/data/import:ro
    depends_on:
      postgres: { condition: service_healthy }
    healthcheck:
      test: ["CMD-SHELL", "exec 3<>/dev/tcp/127.0.0.1/9000 && echo -e 'GET /health/ready HTTP/1.1\\r\\nHost: localhost\\r\\nConnection: close\\r\\n\\r\\n' >&3 && grep -q UP <&3"]
      interval: 10s
      timeout: 5s
      retries: 30
      start_period: 60s
    ports:
      - "8180:8180"
    networks: [trilha]

  mailpit:
    image: axllent/mailpit:v1.21
    ports:
      - "8025:8025"
    networks: [trilha]

  # ---------- microsserviços ----------
  catalogo:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-catalogo } }
    environment:
      <<: *ambiente
      OTEL_SERVICE_NAME: catalogo
      MONGO_URI: mongodb://${MONGO_USER}:${MONGO_PASSWORD}@mongo:27017/trilha_catalogo?authSource=admin
    depends_on:
      mongo: { condition: service_healthy }
      kafka-init: { condition: service_completed_successfully }
      keycloak: { condition: service_healthy }

  assinaturas:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-assinaturas } }
    environment: { <<: *ambiente, OTEL_SERVICE_NAME: assinaturas, DB_URL: "jdbc:postgresql://postgres:5432/trilha_assinaturas", DB_USER: svc_assinaturas, WEBHOOK_SECRET: "${PAGAMENTO_WEBHOOK_SECRET}" }
    depends_on: *espera-base

  aprendizado:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-aprendizado } }
    environment:
      <<: *ambiente
      OTEL_SERVICE_NAME: aprendizado
      DB_URL: jdbc:postgresql://postgres:5432/trilha_aprendizado
      DB_USER: svc_aprendizado
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
      ASSINATURAS_URL: http://assinaturas:8080
    depends_on:
      <<: *espera-base
      redis: { condition: service_healthy }

  avaliacoes:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-avaliacoes } }
    environment: { <<: *ambiente, OTEL_SERVICE_NAME: avaliacoes, DB_URL: "jdbc:postgresql://postgres:5432/trilha_avaliacoes", DB_USER: svc_avaliacoes }
    depends_on: *espera-base

  repasses:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-repasses } }
    environment: { <<: *ambiente, OTEL_SERVICE_NAME: repasses, DB_URL: "jdbc:postgresql://postgres:5432/trilha_repasses", DB_USER: svc_repasses }
    depends_on: *espera-base

  notificacoes:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-notificacoes } }
    environment: { <<: *ambiente, OTEL_SERVICE_NAME: notificacoes, SMTP_HOST: mailpit, SMTP_PORT: "1025" }
    depends_on:
      kafka-init: { condition: service_completed_successfully }

  certificados:
    build:
      context: ./servico-certificados
      dockerfile: Dockerfile
    restart: unless-stopped
    environment:
      DATABASE_URL: postgresql+psycopg://svc_certificados:${TRILHA_DB_PASSWORD}@postgres:5432/trilha_certificados
      KAFKA_BOOTSTRAP: kafka:9092
      JWT_ISSUER: http://localhost:8180/realms/trilha
      JWK_SET_URI: http://keycloak:8180/realms/trilha/protocol/openid-connect/certs
      OTEL_SERVICE_NAME: certificados
      OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4318
      OTEL_METRICS_EXPORTER: none
    depends_on: *espera-base
    healthcheck:
      test: ["CMD", "python", "-c", "import urllib.request; urllib.request.urlopen('http://localhost:8000/health')"]
      interval: 10s
      timeout: 3s
      retries: 12
      start_period: 20s
    networks: [trilha]

  busca:
    <<: *java
    profiles: [busca]
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: servico-busca } }
    environment: { <<: *ambiente, OTEL_SERVICE_NAME: busca, OPENSEARCH_URL: "http://opensearch:9200", CATALOGO_URL: "http://catalogo:8080" }
    depends_on:
      opensearch: { condition: service_healthy }
      kafka-init: { condition: service_completed_successfully }

  opensearch:
    image: opensearchproject/opensearch:2.18.0
    profiles: [busca]
    environment:
      discovery.type: single-node
      DISABLE_SECURITY_PLUGIN: "true"
      OPENSEARCH_JAVA_OPTS: -Xms512m -Xmx512m
    volumes:
      - os-dados:/usr/share/opensearch/data
    healthcheck:
      test: ["CMD-SHELL", "curl -fs http://localhost:9200/_cluster/health || exit 1"]
      interval: 10s
      timeout: 5s
      retries: 20
    networks: [trilha]

  gateway:
    <<: *java
    build: { context: ., dockerfile: infra/docker/Dockerfile.java, args: { MODULO: gateway } }
    environment:
      SPRING_PROFILES_ACTIVE: docker
      JWT_ISSUER: http://localhost:8180/realms/trilha
      JWK_SET_URI: http://keycloak:8180/realms/trilha/protocol/openid-connect/certs
      OTEL_SERVICE_NAME: gateway
      OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4318
      OTEL_METRICS_EXPORTER: none
    depends_on:
      catalogo: { condition: service_healthy }
      assinaturas: { condition: service_healthy }
      aprendizado: { condition: service_healthy }
      certificados: { condition: service_healthy }
      avaliacoes: { condition: service_healthy }
      repasses: { condition: service_healthy }
    ports:
      - "8080:8080"

  # ---------- observabilidade ----------
  otel-collector:
    image: otel/opentelemetry-collector-contrib:0.115.1
    profiles: [observabilidade]
    command: ["--config=/etc/otel/collector.yaml"]
    volumes:
      - ./infra/otel/collector.yaml:/etc/otel/collector.yaml:ro
    networks: [trilha]

  jaeger:
    image: jaegertracing/all-in-one:1.64.0
    profiles: [observabilidade]
    ports:
      - "16686:16686"
    networks: [trilha]

  prometheus:
    image: prom/prometheus:v3.0.1
    profiles: [observabilidade]
    volumes:
      - ./infra/prometheus/prometheus.yml:/etc/prometheus/prometheus.yml:ro
    ports:
      - "9090:9090"
    networks: [trilha]

  grafana:
    image: grafana/grafana:11.4.0
    profiles: [observabilidade]
    environment:
      GF_SECURITY_ADMIN_PASSWORD: ${GRAFANA_PASSWORD}
    volumes:
      - ./infra/grafana/provisioning:/etc/grafana/provisioning:ro
    ports:
      - "3000:3000"
    networks: [trilha]

volumes:
  pg-dados:
  mongo-dados:
  kafka-dados:
  os-dados:

networks:
  trilha:
```

**Observações:**

- **Todos os bancos relacionais estão num único contêiner PostgreSQL**, cada serviço com o seu banco e o seu usuário (o mesmo arranjo do Volta). É uma economia **só do ambiente local**: em produção, cada serviço teria a sua instância, para que a carga de um não afete os outros.
- O token é emitido com o endereço que o navegador usa (`http://localhost:8180`), então os serviços validam esse **emissor**, mas buscam as chaves públicas pelo nome interno (`JWK_SET_URI` com `keycloak:8180`). Sem essa separação, a validação do token falha dentro da rede do Docker.
- O healthcheck do Keycloak usa a porta de gerenciamento 9000 e o `/dev/tcp` do bash, porque a imagem oficial não traz `curl` nem `wget`.
- O `OTEL_METRICS_EXPORTER: none` desliga o envio de métricas por OTLP: as métricas são lidas pelo Prometheus diretamente de cada serviço (`/actuator/prometheus`). Os rastros vão para o *collector*.
- A Busca só existe no perfil `busca`. Sem ela, o gateway responde 503 nas rotas `/api/v1/busca` e todo o resto funciona, o que já demonstra o isolamento de falhas.

### 21.4 Dockerfiles

**`infra/docker/Dockerfile.java`** (todos os serviços Java):

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S trilha && adduser -S trilha -G trilha
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER trilha
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

**`servico-certificados/Dockerfile`** (Python):

```dockerfile
FROM python:3.12-slim AS base
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
RUN apt-get update && apt-get install -y --no-install-recommends \
      libpango-1.0-0 libpangoft2-1.0-0 fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
RUN useradd --create-home --uid 10001 trilha
WORKDIR /app
COPY pyproject.toml .
RUN pip install --no-cache-dir .
COPY app ./app
USER trilha
EXPOSE 8000
CMD ["opentelemetry-instrument", "uvicorn", "app.api:app", "--host", "0.0.0.0", "--port", "8000"]
```

As bibliotecas de sistema (`libpango`) são as que o WeasyPrint precisa para gerar o PDF. O `opentelemetry-instrument` instrumenta FastAPI, SQLAlchemy e o cliente Kafka sem mudar o código, e o rastro se junta aos dos serviços Java pelo mesmo `traceparent`.

### 21.5 `infra/postgres/init/01_bancos.sql`

```sql
\set senha `echo "$TRILHA_DB_PASSWORD"`

CREATE USER keycloak          PASSWORD :'senha';
CREATE USER svc_assinaturas   PASSWORD :'senha';
CREATE USER svc_aprendizado   PASSWORD :'senha';
CREATE USER svc_certificados  PASSWORD :'senha';
CREATE USER svc_avaliacoes    PASSWORD :'senha';
CREATE USER svc_repasses      PASSWORD :'senha';

CREATE DATABASE keycloak            OWNER keycloak;
CREATE DATABASE trilha_assinaturas  OWNER svc_assinaturas;
CREATE DATABASE trilha_aprendizado  OWNER svc_aprendizado;
CREATE DATABASE trilha_certificados OWNER svc_certificados;
CREATE DATABASE trilha_avaliacoes   OWNER svc_avaliacoes;
CREATE DATABASE trilha_repasses     OWNER svc_repasses;

REVOKE CONNECT ON DATABASE keycloak, trilha_assinaturas, trilha_aprendizado,
       trilha_certificados, trilha_avaliacoes, trilha_repasses FROM PUBLIC;
```

### 21.6 `infra/kafka/criar-topicos.sh`

```bash
#!/bin/sh
set -eu
KT=/opt/kafka/bin/kafka-topics.sh
B=kafka:9092
for t in catalogo assinaturas aprendizado certificados avaliacoes repasses; do
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t" \
      --partitions 6 --replication-factor 1 --config retention.ms=2592000000
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t.dlq" \
      --partitions 1 --replication-factor 1 --config retention.ms=7776000000
done
echo "Tópicos criados."
```

### 21.7 `infra/otel/collector.yaml`

```yaml
receivers:
  otlp:
    protocols:
      http:
        endpoint: 0.0.0.0:4318
      grpc:
        endpoint: 0.0.0.0:4317

processors:
  batch: {}

exporters:
  otlp/jaeger:
    endpoint: jaeger:4317
    tls:
      insecure: true

service:
  pipelines:
    traces:
      receivers: [otlp]
      processors: [batch]
      exporters: [otlp/jaeger]
```

### 21.8 `infra/prometheus/prometheus.yml`

```yaml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: servicos-java
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: [gateway:8080, catalogo:8080, assinaturas:8080, aprendizado:8080,
                  avaliacoes:8080, repasses:8080, notificacoes:8080, busca:8080]
  - job_name: certificados
    metrics_path: /metrics
    static_configs:
      - targets: [certificados:8000]
```

### 21.9 `.env.exemplo`

```dotenv
POSTGRES_ADMIN_USER=trilha_admin
POSTGRES_ADMIN_PASSWORD=troque-esta-senha
TRILHA_DB_PASSWORD=troque-esta-senha
MONGO_USER=trilha
MONGO_PASSWORD=troque-esta-senha
REDIS_PASSWORD=troque-esta-senha
KEYCLOAK_ADMIN=admin
KEYCLOAK_ADMIN_PASSWORD=troque-esta-senha
PAGAMENTO_WEBHOOK_SECRET=troque-este-segredo
GRAFANA_PASSWORD=troque-esta-senha
```

### 21.10 Roteiro de teste depois de subir

```bash
# 1. subir tudo e conferir
docker compose --profile busca --profile observabilidade up -d --build
docker compose ps

# 2. pegar um token de aluno (usuário de teste "beatriz" criado pelo realm importado)
TOKEN=$(curl -s -X POST localhost:8180/realms/trilha/protocol/openid-connect/token \
  -d grant_type=password -d client_id=trilha-cli -d username=beatriz -d password=<senha-de-teste> | jq -r .access_token)

# 3. buscar o curso de exemplo
curl "localhost:8080/api/v1/busca?q=docker"

# 4. assinar, matricular e registrar progresso
curl -X POST localhost:8080/api/v1/assinaturas -H "Authorization: Bearer $TOKEN"
curl -X POST localhost:8080/api/v1/matriculas -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"cursoId":"docker-do-zero"}'
./scripts/assistir-curso.sh $TOKEN <matriculaId>      # envia o progresso de todas as aulas

# 5. certificado e verificação pública
curl localhost:8080/api/v1/certificados/verificar/<codigo>

# 6. ver o e-mail no Mailpit e o rastro no Jaeger
#    http://localhost:8025   e   http://localhost:16686 (serviço "aprendizado")

# 7. isolamento de falhas
docker compose stop opensearch
curl "localhost:8080/api/v1/busca?q=docker"           # plano B: destaques do Catálogo
./scripts/assistir-aula.sh $TOKEN <matriculaId>       # continua funcionando

# 8. painéis
#    http://localhost:3000 (Grafana) e http://localhost:9090 (Prometheus)
```

O cliente `trilha-cli` com o fluxo de senha existe **só no realm de desenvolvimento**, para facilitar o roteiro. O site usa o fluxo *Authorization Code* com PKCE.

---

## 22. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Compose com infraestrutura, Keycloak com o realm e Kafka com tópicos | Login devolve token e os tópicos existem |
| 2 | Gateway com validação de token e rotas | T20 verde |
| 3 | Catálogo (MongoDB) e eventos de curso | Curso de exemplo publicado |
| 4 | Assinaturas e webhook de pagamento | T06, T08 e T09 verdes |
| 5 | Aprendizado (Redis + PostgreSQL) | T01, T02, T05, T16, T17 e T19 verdes |
| 6 | Certificados em Python | T03, T04, T15 e T22 verdes |
| 7 | Avaliações e Busca (CQRS) | T12–T14 e T18 verdes |
| 8 | Repasses e fechamento | T07 e T21 verdes |
| 9 | Saga de reembolso | T10 e T11 verdes |
| 10 | Observabilidade e contratos de evento | T23 e T24 verdes |

---

## 23. Fechamento da série e evolução

### 23.1 O que os oito backends ensinam juntos

A mesma pergunta atravessou toda a série: **o que este problema precisa, e quanto custa resolver?**

| Se o problema é... | O estilo que resolveu na série |
|---|---|
| Um sistema comum, uma equipe pequena | **Camadas** (Rango) |
| Dados passando por etapas fixas | **Pipeline** (Lastro) |
| Um núcleo estável com variações que mudam sempre | **Microkernel** (Despacha) |
| Poucas áreas de negócio, um banco, uma equipe pequena | **Serviços** (Pulso) |
| Reações independentes a fatos | **Eventos** (Volta) |
| Pico extremo sobre poucos dados | **Espaços** (Plateia) |
| Processo longo com ordem, esperas e compensações | **Orquestração** (Aval) |
| Muitas áreas, muitos times, cargas diferentes | **Microsserviços** (Trilha) |

Nenhum estilo é o melhor. Cada um troca simplicidade por alguma característica que o problema exige.

### 23.2 Evolução da Trilha nas próximas unidades

| Unidade | Evolução |
|---|---|
| **U2: DDD** | Os contextos já existem. Detalhar agregados (`Curso`, `Matricula`, `Assinatura`), *value objects* (`Dinheiro`, `Duracao`, `Competencia`) e o mapa de contextos com as relações (cliente-fornecedor, camada anticorrupção para o gateway de pagamento) |
| **U2: Arquitetura limpa** | Repasses já usa. Estender a Assinaturas, onde as regras de dinheiro pedem isolamento do framework |
| **U3: APIs** | GraphQL no gateway para a página do curso (que junta Catálogo, Avaliações e progresso). WebSocket para notificações ao vivo. gRPC na chamada síncrona Aprendizado → Assinaturas |
| **U4: CNCF** | Kubernetes com um *deployment* por serviço e autoescalonamento do Aprendizado. Malha de serviços para mTLS entre serviços. Repositório analítico alimentado por eventos para os relatórios da seção 10.4 |
| **U4: IA na arquitetura** | Revisar a granularidade dos serviços e gerar ADRs a partir dos rastros e métricas reais |

---

## 24. Glossário

| Termo | Significado |
|---|---|
| Microsserviço | Serviço pequeno, dono de um contexto de negócio e dos seus dados, publicado de forma independente |
| Contexto delimitado | Fronteira dentro da qual um modelo de domínio tem significado único (termo do DDD) |
| Banco por serviço | Cada serviço tem o seu banco, inacessível aos outros |
| Persistência poliglota | Usar tipos de banco diferentes conforme a necessidade de cada serviço |
| API Gateway | Ponto de entrada único que roteia, autentica e limita requisições |
| CQRS | Separar o modelo de escrita do modelo de leitura |
| Saga por coreografia | Transação entre serviços em que cada um reage a eventos e desfaz a sua parte |
| Disjuntor | Para de chamar um serviço que falha seguidamente, por um tempo |
| Governança descentralizada | Cada time decide a sua tecnologia, dentro de padrões mínimos comuns |
| OpenTelemetry | Padrão aberto da CNCF para rastros, métricas e logs |
| Rastro (*trace*) | Registro do caminho de uma requisição por todos os serviços |
| *Span* | Um trecho de um rastro (uma chamada, uma consulta) |
| `traceparent` | Cabeçalho W3C que carrega o id do rastro entre serviços |
| Keycloak | Servidor de identidade com OAuth 2 e OpenID Connect |
| JWT | Token assinado com as informações do usuário e dos perfis |
| PKCE | Proteção do fluxo de login para aplicações públicas (site e app) |
| CNCF | Cloud Native Computing Foundation, que mantém Kubernetes, Prometheus, OpenTelemetry, Jaeger e outros |
| Repasse | Valor pago ao instrutor pelas vendas e pelo uso dos seus cursos |

---

## 25. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo de microsserviços: contexto delimitado, granularidade, isolamento de dados, camada de API, coreografia e orquestração, transações e sagas, características do estilo).
- NEWMAN, S. *Building Microservices*, capítulos 1 a 4, 15 e 16 (modelagem de serviços, comunicação, decomposição, organização dos times).
- FOWLER, S. *Production-Ready Microservices*, capítulo 1.
- EVANS, E. *Domain-Driven Design* (contexto delimitado).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1.

**Documentação**

- Cloud Native Computing Foundation, *landscape*: https://landscape.cncf.io/
- OpenTelemetry: https://opentelemetry.io/docs/
- W3C Trace Context: https://www.w3.org/TR/trace-context/
- Jaeger: https://www.jaegertracing.io/docs/
- Prometheus: https://prometheus.io/docs/
- Keycloak: https://www.keycloak.org/documentation
- Spring Cloud Gateway: https://spring.io/projects/spring-cloud-gateway
- AsyncAPI: https://www.asyncapi.com/docs
- Padrões de microsserviços: https://microservices.io/patterns/
- Código de Defesa do Consumidor, art. 49 (direito de arrependimento): https://www.planalto.gov.br/ccivil_03/leis/l8078compilado.htm
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 26. Como rodar

Pré-requisitos: JDK 21, Python 3.12 e Docker (os testes sobem PostgreSQL, MongoDB, Redis, Kafka, OpenSearch e Mailpit com Testcontainers). O Maven vem pelo *wrapper*.

```bash
./mvnw verify                                   # os módulos Java e os seus testes
./mvnw -pl servico-aprendizado -am verify       # um serviço só, com as bibliotecas de que ele precisa

cd servico-certificados                         # o serviço em Python
python -m venv .venv && .venv/Scripts/pip install -e ".[teste]"   # no Linux: .venv/bin/pip
.venv/Scripts/pytest -q

cp .env.exemplo .env                            # troque os valores antes de subir
docker compose up --build                                               # o essencial
docker compose --profile busca --profile observabilidade up --build     # tudo
```

| Módulo | O que é |
|---|---|
| `trilha-plataforma` | O *chassis* dos serviços Java: envelope de evento, outbox e relay, consumidor idempotente com DLQ, Problem Details, segurança por token do Keycloak e cliente HTTP entre serviços com token de serviço. Nenhuma regra de negócio |
| `trilha-testes` | Contêineres com as imagens do Compose, tokens de teste, produtor e observador de eventos, verificação dos contratos (T24), relógio ajustável e regras ArchUnit |
| `contratos` | Os 17 esquemas JSON dos eventos com um exemplo de cada, o `asyncapi.yaml` e os OpenAPI das duas chamadas síncronas entre serviços |
| `gateway` | Spring Cloud Gateway: rotas, token e perfis por rota, limite de requisições, CORS, correlação e 503 por serviço |
| `servico-catalogo` | Cursos no MongoDB, com a outbox no próprio documento |
| `servico-assinaturas` | Plano mensal, compra avulsa, gateway de pagamento simulado com webhook assinado, renovação e reembolso |
| `servico-aprendizado` | Matrículas e progresso (Redis na escrita, PostgreSQL a cada 5 minutos), conclusão e minutos do dia |
| `servico-certificados` | Python (FastAPI): emissão na conclusão, PDF, verificação pública e revogação |
| `servico-avaliacoes` | Notas de 1 a 5, média com mínimo de 5 avaliações e moderação |
| `servico-repasses` | Livro de repasses: 70% das vendas avulsas e o fundo das assinaturas dividido por minutos assistidos |
| `servico-busca` | Projeção dos cursos no OpenSearch, com os destaques do Catálogo como plano B |
| `servico-notificacoes` | E-mails no Mailpit, com o endereço buscado no Keycloak |

Com o Compose no ar, toda chamada passa pelo gateway em `localhost:8080`. Os quatro usuários de teste do realm (`beatriz` e `diego`, alunos; `paulo`, instrutor; `ana`, admin) usam a senha `TRILHA_USUARIOS_SENHA` do `.env`. Os scripts do roteiro da seção 21.10 precisam de `curl`, `jq` e `openssl`:

```bash
TOKEN=$(./scripts/token.sh beatriz)
./scripts/assistir-aula.sh $TOKEN <matriculaId> aula-01 800   # uma aula
./scripts/assistir-curso.sh $TOKEN <matriculaId>              # todas as aulas, até o certificado
./scripts/webhook-pagamento.sh <idGateway> APROVADA           # o gateway de pagamento à mão
```

O gateway de pagamento é simulado dentro das Assinaturas: ele aceita a cobrança e, um segundo depois, chama o webhook assinado pelo gateway da Trilha, como faria um provedor real. O cartão `4000000000000002` é sempre recusado. Com `PAGAMENTO_SIMULADO_AUTOMATICO=false`, o webhook só chega pelo script.

Endereços: Mailpit em `http://localhost:8025`, Keycloak em `http://localhost:8180`, e, no perfil `observabilidade`, Jaeger em `http://localhost:16686`, Prometheus em `http://localhost:9090` e Grafana em `http://localhost:3000` (usuário `admin`, senha `GRAFANA_PASSWORD`), com o painel *Trilha - microsserviços* já provisionado.

---

## 27. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Código comum dos serviços Java | Um *chassis* (`trilha-plataforma`) com mensageria, erros e segurança, e uma configuração padrão (`trilha-padroes.yml`) carregada com a menor prioridade. O Maven proíbe um serviço de depender de outro | É o padrão *Microservice chassis*: o que é técnico se repete igual, o que é de negócio fica em cada serviço (seção 14) |
| Outbox do Catálogo | Os eventos pendentes ficam num vetor dentro do documento do curso, gravado na mesma operação | O MongoDB grava um documento de forma atômica sem precisar de transação |
| Assinatura vencida e cancelada | Um estado `ENCERRADA` para a assinatura cancelada que chegou ao fim do período pago | A seção 15 diz que o acesso vai até o fim do período, mas não nomeava o estado seguinte |
| Preço da compra avulsa | As Assinaturas consomem `CursoPublicado`, `CursoAtualizado` e `CursoDespublicado` e guardam o preço | A compra não depende do Catálogo estar no ar |
| Taxa do gateway nas assinaturas | Os 4% saem do bruto agregado do mês, antes de separar o fundo | A seção 5 dá a taxa por cobrança; somar antes evita centavos perdidos em arredondamentos |
| Venda avulsa ainda provisória no fechamento | Passa para a competência seguinte | O prazo de arrependimento (7 dias) ainda não acabou, e não se paga o que pode ser reembolsado |
| Fechamento repetido | O segundo fechamento da mesma competência devolve 409 | O fechamento marca os lançamentos como pagos; repeti-lo pagaria duas vezes |
| Índice da Busca fora do ar | O consumidor tenta de novo sem limite, a cada 5 segundos, em vez de mandar para a DLQ | Nenhum evento se perde, e o índice volta sozinho quando o OpenSearch volta (T18) |
| Curso despublicado na Busca | Fica no índice com `publicado=false` e sai dos resultados | Uma atualização atrasada não ressuscita o curso, porque a versão continua sendo conferida |
| Perfis no gateway | O gateway confere os perfis da tabela 9.1 além de cada serviço, e bloqueia `/api/v1/acessos` por completo | Defesa em profundidade; a consulta de acesso só existe entre serviços |
| E-mail dos alunos | As Notificações buscam nome e e-mail no Keycloak, pela conta de serviço com `view-users`, e guardam em cache | Os eventos levam só o id do aluno; dado pessoal fica no provedor de identidade |
| Revogação do certificado | Pelo `AcessoRevogado` (motivo `REEMBOLSO`) e pelo `Reembolsado` de uma compra avulsa com `cursoId` | Qualquer um dos dois que chegar primeiro revoga; o segundo não muda nada |
| Migrações do Certificados | Um executor próprio, com os mesmos nomes de arquivo do Flyway (`V1__...sql`), uma tabela de versões e uma trava consultiva do PostgreSQL | O Flyway é da JVM; o executor tem trinta linhas e o mesmo comportamento |
| Data da conclusão | `CursoConcluido.concluidoEm` é uma data (`2026-12-19`) no fuso de São Paulo | É o que o certificado imprime |
| Rastro no serviço em Python | O consumidor e o relay do Certificados abrem os próprios *spans* a partir do `traceparent` do evento, como o *chassis* faz no Java | A instrumentação automática do `confluent-kafka` não liga o processamento da mensagem ao rastro de quem a publicou (T23) |
| Limite de requisições no roteiro | Os scripts mandam o progresso de um curso inteiro de uma vez e esperam o `Retry-After` quando passam de 300 por minuto | Um player de verdade manda cerca de 4 por minuto; o limite da seção 19 fica como está |
| Segredos do realm | O segredo do cliente `trilha-servicos` e a senha dos usuários de teste entram no `realm-trilha.json` por `${TRILHA_SERVICOS_SECRET}` e `${TRILHA_USUARIOS_SENHA}` | Nenhum segredo fica no repositório (padrões da série) |
