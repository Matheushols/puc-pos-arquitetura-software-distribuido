# Largada: inscrições e dia de prova de corridas de rua (plataforma CNCF e *serverless*)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 4 – Arquiteturas de Serviços**
> Segundo backend da Unidade 4. Cobre a **plataforma CNCF** (Kubernetes e o ecossistema nativo de nuvem) e o ***serverless***. O domínio segue as plataformas de inscrição em corridas de rua que já existem no mercado, como Ticket Sports e Minhas Inscrições: organizadores publicam provas, corredores se inscrevem, correm com chip de cronometragem e depois recebem resultado, fotos e certificado. O nome "Largada", a prova, as pessoas e os valores deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Java 21 e Spring Boot (com imagem nativa GraalVM nas funções), k3s, Helm, Argo CD, Argo Rollouts, Istio, Knative, KEDA, NATS, CloudNativePG, SeaweedFS, Sealed Secrets, Prometheus, Grafana, OpenTelemetry, Gitea e Docker Compose.

**Status:** implementado e verificado num cluster k3s local (modo completo, Docker Desktop no Windows, 16 GB). Os testes de todos os módulos passam (unitários, ArchUnit e Testcontainers), assim como as validações dos manifestos e da política de segredos (T20). No cluster foram verificados a pré-escala por horário (T07), o *canary* abortado pela taxa de erro (T13) e promovido na 1.8.1 (T14), a abertura dentro do SLO (p99 de 667 ms e 0% de erro a 100 inscrições por segundo), o processador escalado pelo KEDA a partir da fila e de volta a zero (T09, T10), o resultado oficial com revisões, as funções nativas saindo do zero para ler os peitos de 2.000 fotos e gerar 1.095 certificados (T11, T12) e a `AuthorizationPolicy` de Pagamentos (T16). As diferenças em relação à especificação estão na seção 28.

---

## English

**Largada** manages registration and race day for street races: sign-ups with limited places, chip timing, live results, photos searchable by bib number and PDF certificates. It runs on a Kubernetes cluster that starts inside Docker, with each part scaling on its own metric.

**Tech stack:** Java 21, Spring Boot, GraalVM native images, k3s, Helm, Argo CD, Argo Rollouts, Istio, Knative, KEDA, NATS JetStream, CloudNativePG, SeaweedFS, Prometheus, Grafana, OpenTelemetry.

### Highlights

- **GitOps:** Argo CD installs the whole platform from a Git repository.
- **Safe releases:** a canary deployment is aborted automatically when the error rate measured in Prometheus rises.
- **Scaling to fit the load:** capacity is added before registration opens, the timing processor scales with its queue, and serverless functions start from zero.
- **Tested under load:** at 100 registrations per second, the 99th percentile was 667 ms with no errors.
- **Secure by default:** service-to-service traffic is encrypted and authorized by Istio, and secrets are sealed in Git.

Payments and timing mats are simulated.

### How to run

Requires Docker with privileged containers and 8 GB of free RAM (4 GB in reduced mode). The first start takes 15 to 25 minutes.

```bash
cp .env.exemplo .env          # MODO=completo (full) or reduzido (reduced); change the Gitea password
./subir.sh
export KUBECONFIG=$(pwd)/kubeconfig.yaml
kubectl -n argocd get applications            # all should be Synced and Healthy
```

The API documentation is at `http://localhost:8080/api/provas/swagger-ui.html`. Run the tests with `./mvnw verify`.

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
6. [A plataforma CNCF](#6-a-plataforma-cncf)
7. [*Serverless*](#7-serverless)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [Kubernetes: os objetos de cada serviço](#9-kubernetes-os-objetos-de-cada-serviço)
10. [GitOps com Argo CD](#10-gitops-com-argo-cd)
11. [Malha de serviços com Istio](#11-malha-de-serviços-com-istio)
12. [Escala: HPA, KEDA e Knative](#12-escala-hpa-keda-e-knative)
13. [Observabilidade e SLOs](#13-observabilidade-e-slos)
14. [Atributos de qualidade](#14-atributos-de-qualidade)
15. [ADRs](#15-adrs)
16. [Estrutura do repositório](#16-estrutura-do-repositório)
17. [Ciclos de vida](#17-ciclos-de-vida)
18. [Exemplo completo: Meia Maratona de Curitiba](#18-exemplo-completo-meia-maratona-de-curitiba)
19. [Tratamento de erros e falhas](#19-tratamento-de-erros-e-falhas)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para o próximo backend](#24-ponte-para-o-próximo-backend)
25. [Glossário](#25-glossário)
26. [Referências](#26-referências)
27. [Como rodar](#27-como-rodar)
28. [Decisões de implementação](#28-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma plataforma de corridas de rua vive de **picos**:

| Momento | Carga | Duração |
|---|---|---|
| Abertura das inscrições de uma prova grande | Milhares de pessoas ao mesmo tempo, vagas esgotando em minutos | 15 a 30 minutos |
| Semanas comuns | Poucas inscrições por hora | O resto do mês |
| Dia da prova | Leituras de chip em rajada na largada e na chegada | 2 a 3 horas |
| Depois da prova | Dezenas de milhares de fotos e certificados para processar | 1 a 2 horas |

Dimensionar servidores para o pico e deixá-los ligados o mês inteiro custa caro. Dimensionar para a média faz o sistema cair justo na abertura das inscrições, que é quando a reputação da plataforma está em jogo.

### 1.2 Proposta

O **Largada** roda numa **plataforma nativa de nuvem** em que:

- cada parte **escala sozinha** pela métrica certa: requisições, tamanho da fila ou eventos;
- o que fica parado a maior parte do tempo **escala a zero**;
- tudo é **declarado no Git** e aplicado automaticamente;
- versões novas entram **aos poucos** e voltam sozinhas se derem erro;
- segurança entre serviços e novas tentativas ficam **na plataforma**, fora do código.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de corrida | No Largada (MVP) |
|---|---|
| Página da prova, percursos e categorias | Sim |
| Inscrição com pagamento por Pix ou cartão | Sim (pagamento simulado) |
| Lista de espera quando as vagas esgotam | Sim |
| Número de peito e chip | Sim |
| Cronometragem por tapetes com chip | Sim (tapetes simulados) |
| Resultado ao vivo e oficial, por categoria | Sim |
| Fotos com busca pelo número de peito | Sim |
| Certificado em PDF | Sim |
| Venda de kits e camisetas extras | Não |
| Treinos e assessoria | Não |

---

## 2. Atores

| Ator | Canal | Responsabilidades |
|---|---|---|
| **Corredor** | App e site | Inscreve-se, paga, acompanha resultado, baixa fotos e certificado |
| **Organizador** | Painel web | Cria a prova, define vagas, lotes de preço e categorias, oficializa o resultado |
| **Cronometrista** | Equipamento de tapete | Envia as leituras dos chips |
| **Fotógrafo** | Envio em lote | Envia as fotos da prova |
| **Time de plataforma** | Git, Argo CD, Grafana | Mantém o cluster e as ferramentas comuns |
| **Times de produto** | Git | Donos de cada serviço |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Serviços: **Provas**, **Inscrições**, **Pagamentos**, **Cronometragem** (receptor e processador), **Resultados** e **Fotos**
- Funções *serverless*: **Número na foto** e **Certificado**
- Cluster Kubernetes (k3s) com Argo CD, Argo Rollouts, Istio, Knative, KEDA, NATS, CloudNativePG, SeaweedFS, Prometheus e Grafana
- Tudo instalado por GitOps a partir de um repositório local (Gitea)
- Docker Compose que sobe o cluster e o repositório (seção 22)

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Nuvem pública (EKS, GKE, AKS) | O desenho é o mesmo, e o MVP roda local e gratuito. A seção 7.4 compara com serviços gerenciados |
| Várias regiões e recuperação de desastre | Fica como evolução |
| Escala automática de **nós** do cluster | Precisa de nuvem. Discutido na seção 12.5 |
| Telas | O repositório é só de backend |
| Reconhecimento facial nas fotos | Dado biométrico (LGPD). Só número de peito |

---

## 4. Requisitos funcionais

| ID | Requisito | Onde roda |
|---|---|---|
| RF01 | Publicar prova com vagas, lotes de preço e categorias | Provas |
| RF02 | Reservar vaga e inscrever, com prazo para pagar | Inscrições |
| RF03 | Pagar por Pix ou cartão | Pagamentos |
| RF04 | Lista de espera e oferta de vagas liberadas | Inscrições |
| RF05 | Gerar número de peito e associar chip | Inscrições |
| RF06 | Receber leituras dos tapetes | Cronometragem (receptor) |
| RF07 | Calcular tempos por ponto e resultado | Cronometragem (processador) |
| RF08 | Mostrar resultado ao vivo e oficial | Resultados |
| RF09 | Receber fotos e achar os números de peito em cada uma | Fotos + função Número na foto |
| RF10 | Gerar certificado em PDF quando o resultado é oficializado | Função Certificado |

---

## 5. Regras de negócio

### Inscrições

- **RN01: vaga reservada.** Ao iniciar a inscrição, a vaga fica **reservada por 15 minutos** para o pagamento. Sem pagamento, volta para a lista de espera.
- **RN02: uma inscrição por CPF.** Cada CPF se inscreve uma vez por prova.
- **RN03: lotes de preço.** O preço muda por lote (primeiro lote, segundo lote), por data ou por quantidade vendida.
- **RN04: lista de espera.** Com as vagas esgotadas, o corredor entra na lista de espera, em ordem de chegada. Uma vaga liberada é oferecida ao primeiro da lista, que tem **2 horas** para pagar.
- **RN05: número de peito.** Gerado na confirmação do pagamento, por faixa da categoria (por exemplo, 21 km de 1 a 12.000).

### Cronometragem

- **RN06: tempo líquido e bruto.** Tempo **bruto**: do tiro de largada até a chegada. Tempo **líquido**: da passagem do chip no tapete de largada até a chegada. A classificação geral usa o bruto, e a por categoria usa o líquido, conforme o regulamento da prova.
- **RN07: leituras repetidas.** Um tapete lê o mesmo chip várias vezes em poucos segundos. Vale a **primeira** leitura em cada tapete, dentro de uma janela de 10 segundos.
- **RN08: percurso completo.** Só entra no resultado quem passou por **todos os pontos de controle**, em ordem. Quem pular um ponto fica como "verificar", para o organizador decidir.
- **RN09: resultado oficial.** O resultado ao vivo é **extraoficial**. O organizador oficializa depois de revisar, e só então os certificados são gerados.

### Fotos

- **RN10: busca por número.** Cada foto pode ter vários números de peito. A busca do corredor mostra as fotos em que o número dele aparece.
- **RN11: sem biometria.** Não há reconhecimento facial.

---

## 6. A plataforma CNCF

### 6.1 O que é

A **Cloud Native Computing Foundation** (CNCF), da Linux Foundation, abriga os projetos de código aberto que formam a base das plataformas nativas de nuvem. O **Kubernetes** foi o primeiro. Os projetos passam por três níveis:

| Nível | Significado | Exemplos usados aqui |
|---|---|---|
| **Graduado** | Maduro, adotado amplamente, com processo de segurança e governança | Kubernetes, Helm, Argo, Istio, Prometheus, Knative, KEDA, containerd |
| **Incubado** | Em crescimento, já usado em produção por várias empresas | OpenTelemetry, NATS |
| **Sandbox** | Inicial, experimental | CloudNativePG |

O nível muda com o tempo. Antes de adotar, vale conferir o *landscape* da CNCF (referências).

### 6.2 O que é "nativo de nuvem"

Na definição da CNCF, sistemas nativos de nuvem usam **contêineres**, **malha de serviços**, **microsserviços**, **infraestrutura imutável** e **APIs declarativas** para serem **resilientes, gerenciáveis e observáveis**, e para permitir **mudanças frequentes e previsíveis com pouco esforço**.

O ponto central é o **modelo declarativo**: em vez de dizer "suba mais 3 servidores", declara-se "quero 5 réplicas", e a plataforma trabalha continuamente para que o estado real fique igual ao declarado (*reconciliação*).

### 6.3 As camadas do Largada

| Camada | Projeto | Papel | Licença |
|---|---|---|---|
| Orquestração de contêineres | **Kubernetes** (distribuição **k3s**) | Agenda, reinicia, escala e conecta os contêineres | Apache 2.0 |
| Empacotamento | **Helm** | Pacotes (*charts*) com os objetos de cada serviço | Apache 2.0 |
| Entrega contínua | **Argo CD** | GitOps: o cluster segue o Git | Apache 2.0 |
| Entrega progressiva | **Argo Rollouts** | *Canary* com análise automática | Apache 2.0 |
| Malha de serviços | **Istio** (modo *ambient*) | TLS mútuo, políticas, novas tentativas, divisão de tráfego | Apache 2.0 |
| *Serverless* | **Knative** (Serving e Eventing) | Funções que escalam a zero, eventos | Apache 2.0 |
| Escala por eventos | **KEDA** | Escala pela fila do NATS, pelo horário, por métricas | Apache 2.0 |
| Mensageria | **NATS** com JetStream | Filas e fluxos de leituras e eventos | Apache 2.0 |
| Banco | **CloudNativePG** | Operador de PostgreSQL: réplica, *failover*, *backup* | Apache 2.0 |
| Armazenamento de objetos | **SeaweedFS** | Fotos e PDFs, compatível com S3 | Apache 2.0 |
| Segredos | **Sealed Secrets** | Segredos cifrados, guardados no Git | Apache 2.0 |
| Métricas e alertas | **Prometheus** e **Grafana** | SLOs, painéis, alertas | Apache 2.0 e AGPL |
| Rastreamento | **OpenTelemetry** | Instrumentação padrão | Apache 2.0 |
| Repositório Git local | **Gitea** | Fonte da verdade do GitOps no ambiente local | MIT |

### 6.4 A "salada de ferramentas"

O mapa da CNCF tem centenas de projetos. Uma plataforma que adota um de cada vira um custo de manutenção maior do que o problema que resolve. As regras do Largada:

1. **Uma ferramenta por problema.** Um só *gateway* (Istio), uma só fila (NATS), um só jeito de entregar (Argo CD).
2. **Começar pelo menor conjunto.** O "modo reduzido" (seção 22.6) roda sem Istio e sem Argo Rollouts e ainda atende o produto.
3. **Cada ferramenta precisa de dono** no time de plataforma.
4. **Preferir graduado**. Incubado e *sandbox* só com justificativa em ADR (o CloudNativePG tem a sua: seção 15).
5. **Só código aberto e gratuito**, pela regra da série.

### 6.5 Plataforma como produto

O time de plataforma oferece aos times de produto um **caminho pavimentado**:

| O time de produto escreve | A plataforma cuida de |
|---|---|
| O código do serviço e o `Dockerfile` | Construir e publicar a imagem |
| Um `values.yaml` com nome, réplicas, recursos, rotas e métricas de escala | O *chart* Helm comum (`servico-padrao`) que gera todos os objetos |
| Os SLOs do serviço | Painéis, alertas e análise do *canary* |
| — | TLS mútuo, rastreamento, segredos, *backups* |

É a ideia de **plataforma interna de desenvolvimento**: o time de produto não precisa saber Kubernetes a fundo para colocar um serviço no ar com as boas práticas.

---

## 7. *Serverless*

### 7.1 O que é

*Serverless* não quer dizer "sem servidor": quer dizer que **quem escreve o código não gerencia servidores**. As características, segundo Amundsen:

- **escala automática**, inclusive **a zero**;
- **cobrança (ou consumo) por uso**, e não por capacidade reservada;
- **acionado por eventos** (uma requisição, uma mensagem, um arquivo novo);
- **sem estado** entre execuções.

Existem dois sabores:

| Sabor | Exemplo | No Largada |
|---|---|---|
| **Função como serviço** (FaaS) | AWS Lambda | — |
| **Contêiner *serverless*** | Google Cloud Run, Knative | **Knative Serving**: qualquer contêiner HTTP vira um serviço que escala a zero |

O **Cloud Run** é construído sobre a API do Knative, então um serviço Knative do Largada roda no Cloud Run com mudanças mínimas. Essa **portabilidade** é um motivo forte para usar Knative em vez de uma API proprietária.

### 7.2 Onde o Largada usa *serverless*

| Carga | Padrão de uso | Escolha |
|---|---|---|
| **Número na foto** | Zero por semanas, depois 80 mil fotos em 20 minutos | **Knative**, escala a zero |
| **Certificado** | Zero, depois milhares quando o resultado é oficializado | **Knative**, escala a zero |
| **Processador de cronometragem** | Zero fora do dia da prova, rajadas na largada e na chegada | **KEDA**, escala a zero pela fila |
| **Inscrições** | Base pequena constante, pico na abertura | Deployment com HPA, **mínimo de 2** (não escala a zero) |
| **Provas, Resultados** | Leitura constante | Deployment com HPA |

### 7.3 Quando **não** usar *serverless*

| Problema | Por que pesa | No Largada |
|---|---|---|
| **Partida a frio** | A primeira requisição depois do zero espera o contêiner subir. Uma JVM comum leva alguns segundos | Inscrições não pode esperar: fica com mínimo de 2. As funções usam **imagem nativa GraalVM**, que sobe em décimos de segundo |
| **Carga constante** | Pagar por uso sai mais caro que capacidade reservada quando o uso é alto o tempo todo | Provas e Resultados ficam em Deployment comum |
| **Conexões longas** | Funções têm tempo máximo de execução | WebSocket ao vivo ficaria fora (o resultado ao vivo usa consulta periódica de 10 s) |
| **Estado local** | Cada execução começa do zero | Tudo em banco, fila ou armazenamento de objetos |
| **Depuração** | Muitas execuções curtas e espalhadas | Rastreamento obrigatório com OpenTelemetry |
| **Dependência de fornecedor** | APIs proprietárias de FaaS | Knative e CloudEvents: portáveis |

### 7.4 Gerenciado contra próprio

| | Knative no próprio cluster (Largada) | Cloud Run ou Lambda |
|---|---|---|
| Escala a zero | Sim, mas o **nó** continua ligado (seção 12.5) | Sim, e não se paga nada parado |
| Operação | O time de plataforma mantém o Knative | O provedor mantém |
| Custo | Licença zero, paga-se a máquina | Por uso, com preço do provedor |
| Portabilidade | Alta | Cloud Run: alta (API Knative). Lambda: baixa |
| Para a série | **Roda local e grátis** | Precisa de conta em nuvem |

---

## 8. Visão arquitetural da solução

### 8.1 Topologia do cluster

```mermaid
flowchart TB
    corredor([Corredor: app e site])
    org([Organizador])
    tapete([Tapetes de cronometragem])
    foto([Fotógrafo])

    subgraph cluster ["Cluster Kubernetes (k3s)"]
        gw["Istio gateway<br/>entrada HTTP"]

        subgraph ns_largada ["namespace largada (malha ambient: mTLS)"]
            prov["Provas<br/>Deployment + HPA"]
            insc["Inscrições<br/>Rollout + HPA (mín. 2)<br/>+ KEDA cron"]
            pag["Pagamentos<br/>Deployment"]
            crr["Cronometragem receptor<br/>Deployment + HPA"]
            crp["Cronometragem processador<br/>KEDA: 0 a 10 pela fila"]
            res["Resultados<br/>Deployment + HPA"]
            fot["Fotos (envio e busca)<br/>Deployment"]
        end

        subgraph ns_funcoes ["namespace largada-funcoes (Knative)"]
            br{{"Broker Knative<br/>CloudEvents"}}
            fn1["Função Número na foto<br/>0 a 40"]
            fn2["Função Certificado<br/>0 a 20"]
        end

        subgraph ns_dados ["namespace dados"]
            pg[("CloudNativePG<br/>primário + réplica + pooler")]
            nats[["NATS JetStream"]]
            sw[("SeaweedFS (S3)<br/>fotos e PDFs")]
        end

        subgraph ns_plat ["plataforma"]
            argo["Argo CD + Argo Rollouts"]
            prom["Prometheus + Grafana"]
            keda["KEDA"]
            ss["Sealed Secrets"]
        end
    end

    git[("Gitea<br/>repositório GitOps")]
    reg[("Registro de imagens")]
    gpag["Gateway de pagamento<br/>(WireMock)"]

    corredor & org & foto --> gw
    tapete --> gw
    gw --> prov & insc & res & fot & crr
    insc --> pg
    insc --> pag --> gpag
    prov & res --> pg
    crr -->|"publica leituras"| nats
    nats -->|"consome"| crp
    crp --> pg
    fot --> sw
    fot -->|"foto.recebida"| br
    res -->|"resultado.oficializado"| br
    br --> fn1 & fn2
    fn1 --> sw & pg
    fn2 --> sw
    argo -.->|"observa"| git
    argo -.->|"aplica"| cluster
    cluster -.->|"puxa imagens"| reg
```

### 8.2 Diagrama de entidades do domínio

```mermaid
classDiagram
    direction LR

    class Prova {
        +UUID id
        +String nome
        +LocalDateTime largada
        +String cidade
        +int vagas
        +List~Lote~ lotes
        +List~PontoControle~ pontos
        +loteAtual(Instant, int vendidas) Lote
    }
    class Lote {
        +String nome
        +Dinheiro preco
        +Instant ate
        +int ateQuantidade
    }
    class PontoControle {
        +String codigo
        +int ordem
        +int distanciaM
    }
    class Inscricao {
        +UUID id
        +UUID provaId
        +String cpfHash
        +String categoria
        +Integer numeroPeito
        +String chip
        +Instant reservadaAte
        +StatusInscricao status
        +confirmarPagamento(int numero, String chip)
        +expirar()
    }
    class ListaEspera {
        +UUID provaId
        +long posicao
        +String cpfHash
        +Instant ofertaAte
    }
    class Leitura {
        +String chip
        +String ponto
        +Instant instante
        +String tapeteId
    }
    class Passagem {
        +UUID inscricaoId
        +String ponto
        +Instant instante
    }
    class Resultado {
        +UUID inscricaoId
        +Duration tempoBruto
        +Duration tempoLiquido
        +int posicaoGeral
        +int posicaoCategoria
        +StatusResultado status
    }
    class Foto {
        +UUID id
        +UUID provaId
        +String chaveS3
        +Set~Integer~ numeros
        +StatusFoto status
    }

    Prova "1" *-- "1..*" Lote
    Prova "1" *-- "2..*" PontoControle
    Prova "1" --> "*" Inscricao
    Prova "1" --> "*" ListaEspera
    Leitura ..> Passagem : primeira na janela de 10 s
    Inscricao "1" --> "*" Passagem
    Inscricao "1" --> "0..1" Resultado
    Prova "1" --> "*" Foto
```

### 8.3 Diagrama de entidades persistidas

```mermaid
erDiagram
    PROVA ||--|{ LOTE : tem
    PROVA ||--|{ PONTO_CONTROLE : tem
    PROVA ||--o{ INSCRICAO : recebe
    PROVA ||--o{ LISTA_ESPERA : forma
    INSCRICAO ||--o{ PASSAGEM : registra
    INSCRICAO ||--o| RESULTADO : obtem
    PROVA ||--o{ FOTO : possui
    FOTO ||--o{ FOTO_NUMERO : contem
    INSCRICAO ||--o| PAGAMENTO : paga

    PROVA {
        uuid id PK
        varchar nome
        timestamptz largada
        varchar cidade
        int vagas
        int vendidas
        varchar status
    }
    LOTE {
        uuid prova_id PK,FK
        varchar nome PK
        numeric preco
        timestamptz ate
        int ate_quantidade
    }
    PONTO_CONTROLE {
        uuid prova_id PK,FK
        varchar codigo PK
        smallint ordem
        int distancia_m
    }
    INSCRICAO {
        uuid id PK
        uuid prova_id FK
        varchar cpf_hash
        varchar nome_cifrado
        varchar categoria
        int numero_peito
        varchar chip UK
        numeric preco
        timestamptz reservada_ate
        varchar status
    }
    LISTA_ESPERA {
        uuid prova_id PK,FK
        bigint posicao PK
        varchar cpf_hash
        timestamptz oferta_ate
        varchar status
    }
    PAGAMENTO {
        uuid inscricao_id PK,FK
        varchar id_externo UK
        numeric valor
        varchar meio
        varchar status
    }
    PASSAGEM {
        uuid inscricao_id PK,FK
        varchar ponto PK
        timestamptz instante
        varchar tapete_id
    }
    RESULTADO {
        uuid inscricao_id PK,FK
        int tempo_bruto_ms
        int tempo_liquido_ms
        int posicao_geral
        int posicao_categoria
        varchar status
    }
    FOTO {
        uuid id PK
        uuid prova_id FK
        varchar chave_s3 UK
        varchar status
        timestamptz recebida_em
    }
    FOTO_NUMERO {
        uuid foto_id PK,FK
        int numero_peito PK
        real confianca
    }
```

**Restrições:**

- `INSCRICAO`: índice único `(prova_id, cpf_hash)` para a RN02 e `(prova_id, numero_peito)`.
- A reserva de vaga é um `UPDATE prova SET vendidas = vendidas + 1 WHERE id = ? AND vendidas < vagas`: atômico, sem trava longa, aguenta o pico (seção 18.2).
- `PASSAGEM`: chave `(inscricao_id, ponto)`. A primeira leitura vence com `INSERT ... ON CONFLICT DO NOTHING` (RN07).
- Fotos e PDFs ficam no SeaweedFS. O banco guarda só a chave do objeto.
- Bancos separados por serviço (`provas`, `inscricoes`, `cronometragem`, `fotos`) no mesmo *cluster* CloudNativePG, com usuários próprios.

### 8.4 Sequência: inscrição na abertura

```mermaid
sequenceDiagram
    autonumber
    participant C as Corredor
    participant G as Istio gateway
    participant I as Inscrições (uma das 18 réplicas)
    participant PG as PostgreSQL (via pooler)
    participant P as Pagamentos
    participant E as Gateway de pagamento

    C->>G: POST /inscricoes (prova, categoria)
    G->>I: encaminha (mTLS, balanceado)
    I->>PG: UPDATE prova SET vendidas = vendidas + 1 WHERE vendidas < vagas
    alt sobrou vaga
        I->>PG: INSERT inscricao (RESERVADA, reservada_ate = agora + 15 min)
        I->>P: criar cobrança Pix
        P->>E: cobrança
        E-->>P: QR Code
        I-->>C: 201 com QR Code e prazo
    else esgotou
        I->>PG: INSERT lista_espera
        I-->>C: 200 "você está na lista de espera, posição N"
    end
    E-->>P: webhook: pago
    P->>I: pagamento confirmado
    I->>PG: CONFIRMADA, número de peito, chip
```

### 8.5 Sequência: da foto ao número de peito

```mermaid
sequenceDiagram
    autonumber
    participant F as Fotógrafo
    participant S as Fotos
    participant SW as SeaweedFS
    participant B as Broker Knative
    participant K as Knative (ativador)
    participant N as Função Número na foto
    participant PG as PostgreSQL

    F->>S: envio em lote (URL assinada por foto)
    F->>SW: PUT da foto direto no armazenamento
    S->>B: CloudEvent largada.foto.recebida
    B->>K: entrega ao serviço da função
    Note over K,N: zero instâncias: o ativador segura a requisição e sobe uma
    K->>N: requisição
    N->>SW: GET da foto
    N->>N: acha regiões de número e lê os dígitos (OCR)
    N->>PG: INSERT foto_numero
    N-->>B: 200 (evento concluído)
    Note over N: 60 s sem eventos: volta a zero
```

---

## 9. Kubernetes: os objetos de cada serviço

### 9.1 Os objetos

| Objeto | Para quê | Exemplo no Largada |
|---|---|---|
| **Deployment** | Réplicas sem estado, atualização gradual | Provas, Resultados |
| **Rollout** (Argo) | Deployment com *canary* e análise | Inscrições |
| **Service** | Nome e balanceamento interno estável | `inscricoes.largada.svc` |
| **HorizontalPodAutoscaler** | Escala por CPU ou métrica | Inscrições, Provas, Resultados |
| **ScaledObject** (KEDA) | Escala por fila, horário, a zero | Processador de cronometragem, pré-escala de Inscrições |
| **Knative Service** | Contêiner *serverless* | Funções |
| **PodDisruptionBudget** | Mínimo de réplicas durante manutenção | Inscrições: no mínimo 2 sempre |
| **ConfigMap** e **Secret** | Configuração e segredos | URLs, senhas (via Sealed Secrets) |
| **NetworkPolicy** e **AuthorizationPolicy** | Quem pode falar com quem | Só Inscrições chama Pagamentos |
| **Cluster** (CloudNativePG) | PostgreSQL com réplica e *failover* | `largada-pg` |

### 9.2 Sondas e recursos

| Configuração | Valor padrão do *chart* | Por quê |
|---|---|---|
| `startupProbe` | `/actuator/health/liveness`, até 60 s | A JVM demora a subir. Sem ela, a sonda de vida mataria o contêiner antes de ele ficar pronto |
| `livenessProbe` | `/actuator/health/liveness` a cada 10 s | Reinicia se travar |
| `readinessProbe` | `/actuator/health/readiness` a cada 5 s | Só recebe tráfego quando pronto (banco conectado) |
| `resources.requests` | 250m de CPU, 384 MiB | Base para o agendador e para o HPA |
| `resources.limits` | sem limite de CPU, 512 MiB de memória | Limite de CPU causa estrangulamento em picos. Limite de memória evita que um vazamento afete o nó |
| `terminationGracePeriodSeconds` | 30 | Terminar requisições em andamento |
| `topologySpreadConstraints` | Espalhar réplicas entre nós | Um nó caindo não leva todas |

### 9.3 Rollout das Inscrições (trecho)

```yaml
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: inscricoes
  namespace: largada
spec:
  replicas: 2
  selector:
    matchLabels: { app: inscricoes }
  template:
    metadata:
      labels: { app: inscricoes }
    spec:
      containers:
        - name: app
          image: registro:5000/largada/inscricoes:1.7.2
          ports: [{ containerPort: 8080 }]
          envFrom: [{ secretRef: { name: inscricoes-db } }]
          resources:
            requests: { cpu: 250m, memory: 384Mi }
            limits: { memory: 512Mi }
          startupProbe:   { httpGet: { path: /actuator/health/liveness, port: 8080 }, failureThreshold: 12, periodSeconds: 5 }
          livenessProbe:  { httpGet: { path: /actuator/health/liveness, port: 8080 }, periodSeconds: 10 }
          readinessProbe: { httpGet: { path: /actuator/health/readiness, port: 8080 }, periodSeconds: 5 }
  strategy:
    canary:
      trafficRouting:
        istio:
          virtualService: { name: inscricoes, routes: [primaria] }
          destinationRule: { name: inscricoes, canarySubsetName: canary, stableSubsetName: estavel }
      steps:
        - setWeight: 10
        - pause: { duration: 5m }
        - setWeight: 50
        - pause: { duration: 10m }
      analysis:
        templates: [{ templateName: taxa-de-erro }]
        startingStep: 1
        args: [{ name: servico, value: inscricoes }]
```

### 9.4 Análise automática do *canary*

```yaml
apiVersion: argoproj.io/v1alpha1
kind: AnalysisTemplate
metadata:
  name: taxa-de-erro
  namespace: largada
spec:
  args: [{ name: servico }]
  metrics:
    - name: erros-5xx
      interval: 1m
      failureLimit: 2
      successCondition: result[0] < 0.01
      provider:
        prometheus:
          address: http://prometheus.monitoramento:9090
          query: |
            sum(rate(istio_requests_total{destination_service_name="{{args.servico}}",destination_version="canary",response_code=~"5.."}[1m]))
            /
            sum(rate(istio_requests_total{destination_service_name="{{args.servico}}",destination_version="canary"}[1m]))
```

A cada minuto, o Argo Rollouts pergunta ao Prometheus a **taxa de erro da versão nova**. Duas medições acima de 1% abortam o *rollout*, e o tráfego volta inteiro para a versão estável, **sem ninguém intervir**.

---

## 10. GitOps com Argo CD

### 10.1 Os princípios

O GitOps (definido pelo grupo OpenGitOps, da CNCF) tem quatro princípios:

1. **Declarativo:** o estado desejado é descrito, e não os passos para chegar nele.
2. **Versionado e imutável:** o estado desejado fica no Git, com histórico.
3. **Puxado automaticamente:** um agente no cluster **puxa** o estado do Git. Ninguém **empurra** com `kubectl apply`.
4. **Reconciliado continuamente:** o agente corrige qualquer diferença entre o Git e o cluster.

### 10.2 Como uma mudança chega à produção

```mermaid
sequenceDiagram
    autonumber
    participant D as Desenvolvedora
    participant G as Gitea (repositório de serviço)
    participant CI as Integração contínua
    participant R as Registro de imagens
    participant GO as Gitea (repositório GitOps)
    participant A as Argo CD
    participant K as Cluster

    D->>G: merge na main
    G->>CI: build e testes
    CI->>R: publica inscricoes:1.8.0
    CI->>GO: pull request: image 1.7.2 → 1.8.0
    D->>GO: aprova o merge
    A->>GO: verifica a cada 3 min (ou webhook)
    A->>K: aplica o Rollout com a nova imagem
    K->>K: Argo Rollouts: canary 10%, análise...
```

O pipeline de integração **não tem acesso ao cluster**: só publica a imagem e abre um *pull request* no repositório GitOps. Quem aplica é o Argo CD, de dentro do cluster. Isso reduz a superfície de ataque (nenhuma credencial do cluster fora dele).

### 10.3 *App of apps*

```yaml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: largada-raiz
  namespace: argocd
spec:
  project: default
  source:
    repoURL: http://gitea:3000/largada/gitops.git
    targetRevision: main
    path: aplicacoes
  destination:
    server: https://kubernetes.default.svc
    namespace: argocd
  syncPolicy:
    automated:
      prune: true
      selfHeal: true
```

A aplicação raiz aponta para a pasta `aplicacoes/`, que tem uma `Application` para cada componente (Istio, Knative, KEDA, NATS, CloudNativePG, cada serviço). Instalar o Argo CD e esta raiz é o **único passo manual**: o resto vem do Git.

| Opção | Efeito |
|---|---|
| `prune: true` | O que foi apagado do Git é apagado do cluster |
| `selfHeal: true` | Uma mudança feita à mão no cluster é **desfeita** pelo Argo CD |
| *Sync waves* | Ordem de instalação: primeiro CRDs e operadores (onda 0), depois dados (onda 1), depois serviços (onda 2) |

### 10.4 Segredos no Git

Senha em texto no Git é proibido. O **Sealed Secrets** resolve:

1. O controlador no cluster tem um par de chaves.
2. O desenvolvedor cifra o segredo com a **chave pública** (`kubeseal`), e o resultado (`SealedSecret`) vai para o Git.
3. Só o controlador, com a **chave privada**, consegue decifrar e criar o `Secret` no cluster.

---

## 11. Malha de serviços com Istio

### 11.1 O que a malha tira do código

No **Balcão** (backend 17), novas tentativas, tempo limite e *circuit breaker* ficavam **no código**, com Resilience4j. Aqui, parte disso vai para a **plataforma**:

| Preocupação | No código (Balcão) | Na malha (Largada) |
|---|---|---|
| TLS mútuo entre serviços | Configurado em cada serviço | **Automático** para todo o *namespace* |
| Quem pode chamar quem | Verificação no código | `AuthorizationPolicy` declarada |
| Novas tentativas e tempo limite | Resilience4j | `VirtualService` |
| Divisão de tráfego (*canary*) | Gateway de borda | `VirtualService` + Argo Rollouts |
| Métricas de requisição | Biblioteca no serviço | Geradas pela malha, iguais para todos |
| Plano B específico do negócio | **Código** | **Continua no código**: a malha não sabe que "sem desconto" é um plano B aceitável |

A malha cuida do que é **igual para todos**. O que depende de regra de negócio continua no serviço.

### 11.2 Modo *ambient*

O Istio tradicional coloca um *proxy* (Envoy) ao lado de cada contêiner (*sidecar*), o que gasta memória e CPU em cada réplica. No modo ***ambient***:

| Camada | Componente | Faz |
|---|---|---|
| L4 (todas as conexões) | **ztunnel**, um por nó | TLS mútuo, identidade, políticas por serviço |
| L7 (HTTP), só onde precisa | ***Waypoint***, um por *namespace* ou serviço | Novas tentativas, tempo limite, divisão de tráfego, políticas por rota |

No Largada, o *namespace* `largada` inteiro entra no modo *ambient*, e só Inscrições e Pagamentos têm *waypoint*, porque precisam de regras HTTP (*canary* e novas tentativas).

### 11.3 Políticas

```yaml
apiVersion: security.istio.io/v1
kind: AuthorizationPolicy
metadata:
  name: pagamentos-so-de-inscricoes
  namespace: largada
spec:
  targetRefs: [{ kind: Service, group: "", name: pagamentos }]
  action: ALLOW
  rules:
    - from:
        - source:
            principals: ["cluster.local/ns/largada/sa/inscricoes"]
```

Só a identidade (conta de serviço) das Inscrições chama Pagamentos. A identidade vem do certificado do TLS mútuo, e não de um IP ou de um cabeçalho que alguém possa forjar.

```yaml
apiVersion: networking.istio.io/v1
kind: VirtualService
metadata:
  name: pagamentos
  namespace: largada
spec:
  hosts: [pagamentos]
  http:
    - route: [{ destination: { host: pagamentos } }]
      timeout: 4s
      retries:
        attempts: 2
        perTryTimeout: 1500ms
        retryOn: connect-failure,refused-stream,unavailable,503
```

As novas tentativas só valem para erros **antes** de o pedido ser processado. A criação de cobrança também envia uma chave de idempotência ao gateway de pagamento, para que uma nova tentativa nunca gere duas cobranças.

---

## 12. Escala: HPA, KEDA e Knative

### 12.1 Três mecanismos, três tipos de carga

| Mecanismo | Escala por | Mínimo | Usado em |
|---|---|---|---|
| **HPA** (Kubernetes) | CPU, memória ou métrica | 1 ou mais | Inscrições, Provas, Resultados, receptor de cronometragem |
| **KEDA** | Fila, horário, consulta ao Prometheus e dezenas de outras fontes | **0** | Processador de cronometragem. Pré-escala das Inscrições |
| **Knative** (KPA) | Requisições simultâneas | **0** | Funções |

### 12.2 HPA das Inscrições

| Configuração | Valor |
|---|---|
| Alvo | 60% da CPU pedida |
| Mínimo e máximo | 2 e 30 |
| Subida | Até dobrar a cada 30 s |
| Descida | No máximo 2 réplicas a cada 5 min (evita "sobe e desce") |

Cada réplica atende cerca de **100 inscrições por segundo** a 60% de CPU (medido em teste de carga). No pico de 1.800 por segundo, são **18 réplicas**.

### 12.3 Pré-escala por horário (KEDA)

O HPA **reage**: ele precisa ver a CPU subir para agir, e cada réplica nova leva cerca de 40 s para ficar pronta. Na abertura das inscrições, a carga vai de quase nada a 1.800 por segundo em segundos. Como o horário é **conhecido**, o KEDA sobe as réplicas **antes**:

```yaml
apiVersion: keda.sh/v1alpha1
kind: ScaledObject
metadata:
  name: inscricoes-abertura
  namespace: largada
spec:
  scaleTargetRef: { apiVersion: argoproj.io/v1alpha1, kind: Rollout, name: inscricoes }
  minReplicaCount: 2
  maxReplicaCount: 30
  triggers:
    - type: cron
      metadata:
        timezone: America/Sao_Paulo
        start: "50 9 2 3 *"     # 02/03 às 09:50
        end: "0 11 2 3 *"       # até 11:00
        desiredReplicas: "12"
    - type: cpu
      metricType: Utilization
      metadata: { value: "60" }
```

O KEDA cria e gerencia o HPA: o gatilho de horário garante 12 réplicas a partir de 09:50, e o de CPU sobe além disso se precisar. O horário é gerado a partir da data de abertura cadastrada pelo organizador.

### 12.4 Processador de cronometragem (KEDA pela fila)

```yaml
apiVersion: keda.sh/v1alpha1
kind: ScaledObject
metadata:
  name: cronometragem-processador
  namespace: largada
spec:
  scaleTargetRef: { name: cronometragem-processador }
  minReplicaCount: 0
  maxReplicaCount: 10
  cooldownPeriod: 300
  triggers:
    - type: nats-jetstream
      metadata:
        natsServerMonitoringEndpoint: nats.dados.svc:8222
        account: "$G"
        stream: LEITURAS
        consumer: processador
        lagThreshold: "500"
```

Com a fila vazia por 5 minutos, o processador vai a **zero**. Quando chegam leituras, o KEDA sobe a primeira réplica, e depois uma para cada 500 mensagens pendentes.

### 12.5 Função Número na foto (Knative)

```yaml
apiVersion: serving.knative.dev/v1
kind: Service
metadata:
  name: numero-na-foto
  namespace: largada-funcoes
spec:
  template:
    metadata:
      annotations:
        autoscaling.knative.dev/min-scale: "0"
        autoscaling.knative.dev/max-scale: "40"
        autoscaling.knative.dev/target: "4"
        autoscaling.knative.dev/scale-to-zero-pod-retention-period: "60s"
    spec:
      containerConcurrency: 4
      timeoutSeconds: 30
      containers:
        - image: registro:5000/largada/numero-na-foto:1.2.0   # imagem nativa GraalVM
          resources:
            requests: { cpu: "1", memory: 256Mi }
            limits: { memory: 512Mi }
---
apiVersion: eventing.knative.dev/v1
kind: Trigger
metadata:
  name: foto-recebida
  namespace: largada-funcoes
spec:
  broker: default
  filter:
    attributes:
      type: br.largada.foto.recebida
  subscriber:
    ref: { apiVersion: serving.knative.dev/v1, kind: Service, name: numero-na-foto }
```

| Anotação | Efeito |
|---|---|
| `min-scale: 0` | Escala a zero |
| `target: 4` e `containerConcurrency: 4` | Cada instância atende 4 fotos ao mesmo tempo |
| `max-scale: 40` | Teto, para não esgotar o banco e o cluster |
| `scale-to-zero-pod-retention-period: 60s` | Espera 60 s sem uso antes de ir a zero |

**A partida a frio:** quando não há instância, o **ativador** do Knative segura a requisição, pede uma instância e a entrega quando ela fica pronta. Com JVM comum, isso leva alguns segundos. Com a **imagem nativa GraalVM**, cerca de um décimo de segundo (valores típicos, que variam com o código e a máquina). Para uma função acionada milhares de vezes em rajada, a diferença só pesa na primeira instância, mas a imagem nativa também gasta **menos memória**, o que permite mais instâncias no mesmo nó.

### 12.6 Escalar a zero não basta: e os nós?

Escalar *pods* a zero libera CPU e memória **no cluster**. Mas, num cluster próprio, as **máquinas** continuam ligadas e custando. O ganho real vem de:

- **compartilhar** os nós entre cargas com picos em horários diferentes (funções depois da prova, inscrições na abertura, cronometragem no domingo de manhã);
- em nuvem, um **escalonador de nós** (Cluster Autoscaler ou Karpenter) que desliga máquinas vazias;
- ou um serviço gerenciado (Cloud Run), em que o zero é realmente zero.

O documento compara os custos na seção 18.7.

---

## 13. Observabilidade e SLOs

### 13.1 Os sinais

| Sinal | Como | Onde ver |
|---|---|---|
| Métricas de requisição (taxa, erros, duração) | Geradas pelo Istio para todos os serviços | Prometheus e Grafana |
| Métricas de negócio (inscrições por minuto, vagas restantes, fila de leituras) | Micrometer nos serviços | Grafana |
| Métricas da plataforma (réplicas, *pods* pendentes, escala do Knative e do KEDA) | `kube-state-metrics` e os próprios componentes | Grafana |
| Rastreamento | OpenTelemetry nos serviços e no Istio | Coletor OpenTelemetry (exportador configurável) |
| Logs | JSON na saída padrão, com `trace_id` | `kubectl logs` no MVP |

### 13.2 SLOs da abertura das inscrições

| SLI | SLO | Janela |
|---|---|---|
| Inscrições com resposta sem erro 5xx | **99,5%** | Durante a abertura (1 hora) |
| Inscrições respondidas em até 800 ms | **95%** | Durante a abertura |
| Pagamento confirmado refletido na inscrição em até 10 s | **99%** | 30 dias |
| Leitura do tapete no resultado ao vivo em até 30 s | **99%** | Dia da prova |

O **orçamento de erro** da abertura é 0,5%: com 12 mil inscrições, até 60 podem falhar sem estourar o SLO. Um alerta dispara quando o consumo do orçamento passa de 10 vezes o ritmo normal em 5 minutos (alerta por taxa de consumo, como recomenda o livro de SRE do Google).

---

## 14. Atributos de qualidade

### 14.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Escalabilidade: abertura das inscrições**

| Parte | Valor |
|---|---|
| Fonte | 25 mil corredores |
| Estímulo | Inscrições abertas às 10:00 |
| Artefato | Inscrições, PostgreSQL |
| Ambiente | Pré-escala de 12 réplicas desde 09:50 |
| Resposta | Escala até 18 réplicas. Vagas vendidas sem venda acima do limite |
| Medida | SLOs da seção 13.2. Zero inscrições além das 12.000 vagas |

**Implantabilidade: versão com erro**

| Parte | Valor |
|---|---|
| Fonte | Time de Inscrições |
| Estímulo | Versão nova com erro em 7% das requisições |
| Artefato | Rollout |
| Ambiente | Lista de espera aberta, tráfego moderado |
| Resposta | *Canary* abortado automaticamente pela análise |
| Medida | No máximo 10% do tráfego exposto, por no máximo 3 minutos |

**Custo e elasticidade: fotos**

| Parte | Valor |
|---|---|
| Fonte | Fotógrafos |
| Estímulo | 80 mil fotos depois da prova |
| Artefato | Função Número na foto |
| Ambiente | Função em zero |
| Resposta | Escala até 40 instâncias, processa e volta a zero |
| Medida | Todas processadas em até 30 minutos. Zero instâncias 60 s depois da última |

**Disponibilidade: banco perde o primário**

| Parte | Valor |
|---|---|
| Fonte | Falha do nó |
| Estímulo | O *pod* primário do PostgreSQL some |
| Artefato | CloudNativePG |
| Ambiente | Semana comum |
| Resposta | Réplica promovida a primário. O *pooler* reconecta |
| Medida | Indisponibilidade de escrita abaixo de 30 s. Zero dados confirmados perdidos (replicação síncrona) |

### 14.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Reprodutibilidade | Cluster recriado do zero a partir do Git, sem passos manuais além da instalação do Argo CD |
| Auditoria | Toda mudança em produção é um *commit* com autor e revisão |
| Segurança | TLS mútuo em 100% do tráfego interno. Nenhum segredo em texto no Git |

---

## 15. ADRs

### ADR-U4-04: Kubernetes com GitOps como plataforma

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Contexto** | Cargas em pico, vários serviços e funções, times de produto que precisam publicar sem depender do time de plataforma. Só ferramentas gratuitas. |
| **Decisão** | Kubernetes (k3s no ambiente local), pacotes Helm com um *chart* comum, Argo CD com *app of apps*, Argo Rollouts para *canary* com análise, Sealed Secrets. |
| **Alternativas** | **Docker Compose em produção:** simples, mas sem escala automática, sem *canary*, sem reconciliação. **Docker Swarm:** mais simples que Kubernetes, mas ecossistema pequeno e sem KEDA ou Knative. **Nomad (HashiCorp):** licença BSL desde 2023, descartado pela regra de licença. **Flux (CNCF) no lugar do Argo CD:** equivalente em GitOps. Ficou o Argo CD pela interface visual (útil para o estudo) e pela integração com o Argo Rollouts. **Kubernetes gerenciado em nuvem:** mesmo desenho, mas com custo e conta em nuvem. |
| **Consequências** | (+) Escala, entrega progressiva, reprodutibilidade, auditoria pelo Git. (−) Muita coisa para aprender e operar. Exige um time de plataforma. Ambiente local pesado (8 GB ou mais). |

### ADR-U4-05: Istio *ambient* como malha

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Istio em modo *ambient*, com *waypoint* só onde há regras HTTP. |
| **Alternativas** | **Linkerd:** malha leve e simples, graduada na CNCF, mas desde 2024 as **versões estáveis** são distribuídas só pela edição paga da empresa mantenedora. O código aberto segue em versões *edge*. Descartado pela regra de licença (só gratuito). **Cilium Service Mesh:** forte em rede (eBPF), mas acrescentaria a troca do plugin de rede do cluster. **Sem malha** (tudo no código, como o Balcão): válido para poucos serviços. É o "modo reduzido" (seção 22.6). |
| **Consequências** | (+) TLS mútuo e políticas sem código. Métricas iguais para todos. Sem *sidecar* em cada *pod*. (−) Mais componentes no cluster. Depuração de rede mais difícil. |

### ADR-U4-06: Knative para funções e KEDA para filas

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | Knative Serving e Eventing para funções HTTP acionadas por CloudEvents. KEDA para consumidores de fila e escala por horário. NATS JetStream como fila. Imagem nativa GraalVM nas funções. |
| **Alternativas** | **OpenFaaS:** a edição comunitária tem limitações de uso comercial e recursos importantes só na versão paga. Descartado. **OpenWhisk:** sem atividade relevante. **Só KEDA** (inclusive para HTTP, com o *add-on* HTTP): ainda em versão beta. **Kafka no lugar do NATS:** já usado em outros backends da série. O NATS é mais leve para o cluster local e é um projeto CNCF. |
| **Consequências** | (+) Escala a zero onde faz sentido. API portável para o Cloud Run. (−) Dois mecanismos de escala para entender. Partida a frio nas funções. |

### ADR-U4-07: PostgreSQL com operador e armazenamento S3 próprio

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Decisão** | CloudNativePG (projeto *sandbox* da CNCF, Apache 2.0) para PostgreSQL com réplica síncrona e *pooler*. SeaweedFS (Apache 2.0) para objetos. |
| **Justificativa do *sandbox*** | É o operador de PostgreSQL mais ativo, mantido por uma comunidade grande, e cobre réplica, *failover* e *backup* de forma declarativa. A alternativa graduada não existe para PostgreSQL. |
| **Alternativas** | **MinIO:** compatível com S3 e muito usado, mas, nas mudanças de 2025, a distribuição gratuita deixou de publicar binários e imagens prontas e perdeu recursos de administração, o que conflita com a regra de licença da série. **Banco fora do cluster (gerenciado):** recomendado em produção na nuvem. No local, o operador mostra o padrão de operadores do Kubernetes. |

---

## 16. Estrutura do repositório

O Largada separa **código** de **implantação**, como pede o GitOps:

```
largada/                                  (repositório de código)
├── servico-provas/
├── servico-inscricoes/
├── servico-pagamentos/
├── cronometragem-receptor/
├── cronometragem-processador/
├── servico-resultados/
├── servico-fotos/
├── funcao-numero-na-foto/                 (imagem nativa GraalVM)
├── funcao-certificado/                    (imagem nativa GraalVM)
├── simuladores/                           (tapetes, fotógrafo, corredores)
└── docker-compose.yml                     (sobe o cluster local: seção 22)

largada-gitops/                            (repositório de implantação, vigiado pelo Argo CD)
├── bootstrap/
│   └── raiz.yaml                          (Application "largada-raiz")
├── aplicacoes/                            (uma Application por componente, com sync waves)
│   ├── 00-crds-e-operadores.yaml          (Argo Rollouts, KEDA, CloudNativePG, Sealed Secrets)
│   ├── 01-istio.yaml
│   ├── 02-knative.yaml
│   ├── 03-dados.yaml                      (NATS, PostgreSQL, SeaweedFS)
│   ├── 04-monitoramento.yaml              (Prometheus, Grafana)
│   └── 10-servicos.yaml                   (ApplicationSet: um app por pasta em servicos/)
├── charts/
│   └── servico-padrao/                    (o caminho pavimentado: Rollout ou Deployment, Service, HPA, PDB, políticas)
├── servicos/
│   ├── inscricoes/values.yaml
│   ├── provas/values.yaml
│   └── ...
├── funcoes/
│   ├── numero-na-foto.yaml
│   └── certificado.yaml
└── plataforma/
    ├── istio/                             (gateway, PeerAuthentication, AuthorizationPolicy)
    ├── analises/                          (AnalysisTemplates)
    └── segredos/                          (SealedSecrets)
```

**Exemplo de `servicos/inscricoes/values.yaml`** (o que o time de produto escreve):

```yaml
nome: inscricoes
imagem: registro:5000/largada/inscricoes:1.7.2
tipo: rollout                 # deployment | rollout
replicas: { minimo: 2, maximo: 30, cpuAlvo: 60 }
recursos: { cpu: 250m, memoria: 384Mi, limiteMemoria: 512Mi }
rota: { prefixo: /api/inscricoes }
canary: { analise: taxa-de-erro }
podeChamar: [pagamentos]
banco: { cluster: largada-pg, base: inscricoes }
```

---

## 17. Ciclos de vida

### 17.1 Inscrição

```mermaid
stateDiagram-v2
    [*] --> RESERVADA: vaga disponível
    [*] --> EM_ESPERA: vagas esgotadas
    EM_ESPERA --> OFERTADA: vaga liberada (2 h para pagar)
    OFERTADA --> RESERVADA: corredor aceita
    OFERTADA --> EM_ESPERA_ENCERRADA: 2 h sem resposta
    RESERVADA --> CONFIRMADA: pagamento (número de peito e chip)
    RESERVADA --> EXPIRADA: 15 min sem pagamento (vaga volta)
    CONFIRMADA --> CANCELADA: desistência dentro do prazo do regulamento
    CONFIRMADA --> [*]
    EXPIRADA --> [*]
    CANCELADA --> [*]
    EM_ESPERA_ENCERRADA --> [*]
```

### 17.2 Rollout com *canary*

```mermaid
stateDiagram-v2
    [*] --> ESTAVEL
    ESTAVEL --> CANARY_10: imagem nova no Git
    CANARY_10 --> CANARY_50: 5 min com análise aprovada
    CANARY_50 --> PROMOVIDO: 10 min com análise aprovada
    CANARY_10 --> ABORTADO: análise reprovada 2 vezes
    CANARY_50 --> ABORTADO: análise reprovada 2 vezes
    PROMOVIDO --> ESTAVEL
    ABORTADO --> ESTAVEL: 100% na versão anterior, aguarda correção no Git
```

### 17.3 Função *serverless*

```mermaid
stateDiagram-v2
    [*] --> ZERO
    ZERO --> SUBINDO: evento chega (ativador segura)
    SUBINDO --> ATIVA: instância pronta
    ATIVA --> ATIVA: mais eventos (escala até 40)
    ATIVA --> ZERO: 60 s sem eventos
```

---

## 18. Exemplo completo: Meia Maratona de Curitiba

> Prova, números de pessoas, tempos de processamento e preços de infraestrutura são **fictícios**, escolhidos para a conta.

### 18.1 A prova

| Meia Maratona de Curitiba (fictícia) | |
|---|---|
| Data | Domingo, 13/06/2027, largada às 07:00 |
| Vagas | 12.000 (21 km) |
| Pontos de controle | Largada, 5 km, 10 km, 15 km, chegada |
| Abertura das inscrições | Terça-feira, 02/03/2027, às 10:00 |
| Primeiro lote | R$ 149,00 até 6.000 inscrições. Depois, R$ 179,00 |

### 18.2 A abertura das inscrições (terça, 02/03)

| Hora | O que acontece | Réplicas de Inscrições |
|---|---|---|
| 09:30 | Movimento normal | 2 |
| 09:50 | KEDA: gatilho de horário | 2 → **12** (prontas às 09:51) |
| 10:00 | 25 mil pessoas abrem a página. Pico de **1.800 requisições por segundo** | 12 |
| 10:01 | CPU a 85%. O HPA sobe mais | 12 → 18 |
| 10:03 | Estável a cerca de 60% de CPU | **18** |
| 10:14 | **Vagas esgotadas**: 12.000 em 14 minutos, cerca de 857 por minuto | 18 |
| 10:14 em diante | Novas tentativas entram na lista de espera | 18 |
| 10:29 | Reservas sem pagamento expiram (RN01): **640 vagas** voltam e são oferecidas aos primeiros 640 da lista | 18 |
| 11:00 | Fim do gatilho de horário. O HPA começa a descer devagar (2 a cada 5 min) | 18 → 2 até 11:40 |

**Por que não vendeu vaga a mais com 18 réplicas ao mesmo tempo?** A reserva é um único `UPDATE ... WHERE vendidas < vagas`. O PostgreSQL garante que só 12.000 atualizações dão certo, por mais réplicas que existam (seção 8.3). As réplicas são **sem estado**: o estado está no banco.

**E o banco aguentou 18 réplicas?** Cada réplica tem até 10 conexões, mas elas passam pelo ***pooler*** (PgBouncer, gerenciado pelo CloudNativePG), que mantém só 40 conexões reais com o PostgreSQL. Sem o *pooler*, 18 × 10 = 180 conexões disputariam o banco.

**Resultado do SLO:** 0,21% de respostas com erro (dentro de 0,5%) e p95 de 640 ms (dentro de 800 ms).

### 18.3 A versão com erro (terça, 15:00)

Às 15:00, o time de Inscrições publica a versão **1.8.0**, que melhora a mensagem da lista de espera. Ela tem um erro: falha quando o nome tem apóstrofo (como "D'Ávila").

| Hora | O que acontece |
|---|---|
| 14:58 | *Merge* no repositório GitOps: imagem 1.7.2 → 1.8.0 |
| 15:00 | Argo CD aplica. Argo Rollouts manda **10%** do tráfego para a 1.8.0 |
| 15:01 | Análise: 7,2% de erros 5xx no *canary* (acima de 1%). Primeira falha |
| 15:02 | Análise: 6,9%. Segunda falha: **rollout abortado**. 100% de volta para a 1.7.2 |
| 15:10 | O time reverte o *commit* no Git. Argo CD mostra o Rollout saudável na 1.7.2 |
| 16:30 | Versão 1.8.1 com a correção: *canary* 10% → 50% → 100% sem erro |

Entre 15:00 e 15:02, só 10% das requisições foram para a versão com erro, e só as com apóstrofo falharam. O orçamento de erro mensal do serviço foi pouco consumido, e ninguém precisou acordar ninguém.

### 18.4 O dia da prova (domingo, 13/06)

**11.400** dos 12.000 inscritos largaram.

| Medida | Conta | Valor |
|---|---|---|
| Passagens válidas | 11.400 corredores × 5 pontos | **57.000** |
| Leituras brutas (cada tapete lê cerca de 3 vezes) | 57.000 × 3 | **171.000** |
| Pico na largada (pelotão passa em cerca de 8 min) | 11.400 × 3 ÷ 8 | **cerca de 4.275 leituras por minuto** |

| Hora | Processador de cronometragem |
|---|---|
| até 06:55 | **0 réplicas** (desde o último uso, há semanas) |
| 06:58 | Teste dos tapetes: primeiras mensagens na fila. KEDA sobe 1 réplica |
| 07:00 a 07:08 | Largada: fila chega a cerca de 2.400 pendentes. KEDA sobe a **5** |
| 07:15 a 08:00 | Passagens de 5 km e 10 km: entre 2 e 4 réplicas |
| 08:05 a 09:50 | Chegadas: até 5 réplicas no pico |
| 10:10 | Fila vazia há 5 minutos: volta a **0** |

O **receptor** (que recebe as leituras dos tapetes e publica no NATS) fica com mínimo de 2 réplicas durante a prova, e não escala a zero: perder a primeira leitura da largada esperando uma partida a frio não é aceitável. As leituras ficam **guardadas no JetStream** mesmo se o processador demorar, então nada se perde.

### 18.5 Resultado e certificados (domingo, 12:00)

| Hora | O que acontece |
|---|---|
| 08:05 em diante | Resultado ao vivo, extraoficial (RN09) |
| 11:30 | 23 corredores em "verificar" (pularam um ponto). O organizador revisa |
| 12:00 | Organizador **oficializa**. Resultados publica `br.largada.resultado.oficializado` |
| 12:00 | A função **Certificado** sai de 0 e gera os 11.377 PDFs (11.400 − 23 em verificação) |
| 12:09 | Certificados prontos. A função volta a 0 às 12:10 |

### 18.6 As fotos (domingo, 13:00)

Os fotógrafos enviam **80.000 fotos** entre 13:00 e 13:05.

| Medida | Conta | Valor |
|---|---|---|
| Tempo de processamento por foto | (medido) | 2,5 s |
| Fotos ao mesmo tempo por instância | `containerConcurrency` | 4 |
| Vazão por instância | 4 ÷ 2,5 | 1,6 fotos por segundo |
| Vazão com 40 instâncias | 40 × 1,6 | 64 fotos por segundo |
| Tempo total | 80.000 ÷ 64 | **1.250 s, cerca de 21 minutos** |

| Hora | Instâncias da função |
|---|---|
| até 13:00 | **0** |
| 13:00:01 | Primeiro evento: ativador segura, primeira instância pronta em cerca de 0,1 s (imagem nativa) |
| 13:01 | **40** (máximo) |
| 13:22 | Última foto processada |
| 13:23 | **0** |

Os eventos que chegam enquanto as 40 instâncias estão ocupadas ficam na fila do *broker* (NATS JetStream, no ambiente completo) e são entregues assim que uma instância libera.

### 18.7 A conta do custo

Para comparar, suponha um preço **hipotético** de **R$ 0,25 por vCPU por hora** (o valor real depende do provedor e do tipo de máquina).

| Forma | Conta | Custo |
|---|---|---|
| 40 instâncias de 1 vCPU **ligadas o mês todo**, prontas para as fotos | 40 × 730 h = 29.200 vCPU-h | **R$ 7.300,00 por mês** |
| ***Serverless***: 40 instâncias só durante o processamento (1.250 s + 60 s até zerar) | 40 × 1.310 s ÷ 3.600 = 14,6 vCPU-h | **R$ 3,64 por prova** |
| *Serverless*, 4 provas grandes no mês | 4 × 14,6 vCPU-h | **R$ 14,56 por mês** |

**A ressalva importante:** essa economia só acontece de verdade se a **capacidade liberada** for usada por outra coisa ou **desligada**. Num cluster próprio com máquinas fixas, a função a zero libera espaço para as outras cargas, mas a máquina continua paga. A economia completa vem com nós que escalam (em nuvem) ou com um serviço gerenciado como o Cloud Run (seção 12.6).

---

## 19. Tratamento de erros e falhas

| Situação | Quem trata | Resposta |
|---|---|---|
| Vagas esgotadas | Inscrições | `200` com posição na lista de espera (não é erro) |
| CPF já inscrito | Inscrições | `409` Problem Details |
| Gateway de pagamento fora | Malha (2 tentativas) e depois Inscrições | Reserva mantida, `503` com `Retry-After`. O prazo de 15 min não corre durante a falha |
| *Pod* travado | Kubernetes (sonda de vida) | Reiniciado |
| Nó cai | Kubernetes | *Pods* reagendados em outro nó. PDB garante o mínimo |
| Primário do PostgreSQL cai | CloudNativePG | Réplica promovida |
| *Canary* com erro | Argo Rollouts | Abortado, volta à versão estável |
| Mudança manual no cluster | Argo CD (`selfHeal`) | Desfeita, alerta para o time de plataforma |
| Função falha numa foto | Knative Eventing | Novas tentativas com espera (3 vezes). Depois, a foto vai para a fila de mensagens com erro e fica como `PENDENTE_REVISAO` |
| Leitura de chip desconhecido | Processador | Guardada em `leitura_orfa` para o cronometrista |
| Fila de leituras crescendo sem parar | Alerta no Prometheus | Atingiu o máximo de 10 réplicas: investigar o banco |

---

## 20. Segurança e LGPD

| Risco | Tratamento |
|---|---|
| **Credenciais do cluster fora dele** | GitOps por *pull*: o pipeline não tem credencial do cluster (seção 10.2) |
| **Segredos no Git** | Sealed Secrets |
| **Tráfego interno sem identidade** | TLS mútuo do Istio em todo o *namespace*. `PeerAuthentication` em modo `STRICT` |
| **Serviço chamando o que não deve** | `AuthorizationPolicy` por conta de serviço, e `NetworkPolicy` como segunda camada |
| **Contêiner com privilégios** | *Pod Security Standards* no nível `restricted`: sem *root*, sistema de arquivos só leitura, sem capacidades extras |
| **Imagem adulterada** | Imagens referenciadas por versão fixa. Em produção, por *digest* e com assinatura verificada (Sigstore cosign, CNCF) |
| **Acesso ao cluster** | RBAC: times de produto só leem os seus *namespaces*. Mudanças só pelo Git |
| **Dados pessoais (LGPD)** | CPF guardado como *hash*. Nome cifrado. Resultado público mostra nome e categoria, com opção do corredor de aparecer só pelo número |
| **Fotos** | Sem reconhecimento facial (RN11). URLs de foto assinadas e com validade. Pedido de remoção de foto atendido pelo organizador |
| **Dados de saúde** | Não coletados (atestado médico fica com o corredor, conforme o regulamento da prova) |

---

## 21. Estratégia de testes

### 21.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário | Regras (RN01–RN11), cálculo de tempos | JUnit |
| Componente | Cada serviço com banco e NATS | Testcontainers |
| Imagem nativa | Funções compiladas com GraalVM | Testes rodando na imagem nativa (`nativeTest`) |
| Manifestos | *Charts* e YAMLs | `helm lint`, `helm template` + `kubeconform` (validação de esquema), políticas com `conftest` |
| Plataforma | Cluster efêmero | k3s em contêiner no CI: instala tudo pelo Argo CD e roda os testes de fumaça |
| Carga | Abertura das inscrições | Simulador de 25 mil corredores com k6 (AGPL, gratuito) |
| Caos | Falhas de *pod*, nó e banco | Apagar *pods* e o primário do PostgreSQL durante a carga |

### 21.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | 12.500 reservas simultâneas para 12.000 vagas | exatamente 12.000 reservadas, 500 na espera |
| T02 | Reserva sem pagamento por 15 min | expira, vaga oferecida ao primeiro da espera |
| T03 | Mesmo CPF duas vezes | `409` |
| T04 | 3 leituras do mesmo chip em 4 s | 1 passagem |
| T05 | Corredor sem passagem no ponto de 10 km | "verificar", fora do resultado |
| T06 | Tempo líquido e bruto | conforme RN06 |
| T07 | Gatilho de horário 09:50 | 12 réplicas às 09:51 |
| T08 | CPU acima de 60% com 12 réplicas | HPA sobe |
| T09 | Fila vazia por 5 min | processador em 0 |
| T10 | 2.400 mensagens pendentes | 5 réplicas do processador |
| T11 | Função em zero recebe um evento | processa, volta a 0 depois de 60 s |
| T12 | 80 mil eventos | máximo de 40 instâncias, todas processadas |
| T13 | *Canary* com 7% de erro | abortado em até 3 min |
| T14 | *Canary* sem erro | promovido a 100% em 15 min |
| T15 | `kubectl scale` manual | desfeito pelo Argo CD |
| T16 | Serviço Provas chama Pagamentos | negado pela `AuthorizationPolicy` |
| T17 | Primário do PostgreSQL apagado | escrita volta em menos de 30 s, nenhum dado confirmado perdido |
| T18 | Apagar um *pod* de Inscrições durante a carga | PDB mantém 2. Nenhum erro fora do orçamento |
| T19 | Cluster recriado do zero | Argo CD instala tudo a partir do Git |
| T20 | Segredo em texto num *commit* | barrado pela verificação no CI |

---

## 22. Como rodar com Docker

### 22.1 O desafio

Kubernetes **não é** Docker Compose. Para manter a regra da série ("tudo sobe com Docker"), o Compose sobe:

- um **k3s** (Kubernetes completo e leve) **dentro de um contêiner**;
- um **registro de imagens**, de onde o cluster puxa as imagens dos serviços;
- um **Gitea**, que faz o papel do GitHub para o Argo CD;
- um contêiner de **preparação**, que instala o Argo CD e a aplicação raiz. O Argo CD instala todo o resto a partir do Git.

**Requisitos:** Docker com suporte a contêiner privilegiado (Linux, ou Docker Desktop em Windows e macOS), **8 GB de RAM livres** no modo completo e **4 GB** no modo reduzido.

**Por que mais de um comando?** As imagens dos serviços precisam estar no registro **antes** de o cluster tentar usá-las. O script `subir.sh` faz isso em três passos com o próprio Docker Compose.

### 22.2 Contêineres

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `registro` | `registry:2.8.3` | **5000** | Registro de imagens (CNCF Distribution) |
| `gitea` | `gitea/gitea:1.22.6` | **3000** | Repositório Git do GitOps |
| `k3s` | `rancher/k3s:v1.31.4-k3s1` | **6443** (API), **8080** (entrada HTTP) | O cluster |
| `preparacao` | `alpine/k8s:1.31.4` | — | Publica o repositório GitOps no Gitea, instala o Argo CD e a raiz, e termina |
| imagens dos serviços (perfil `imagens`) | build local | — | Só para construir e publicar no registro |

### 22.3 `docker-compose.yml`

```yaml
name: largada

x-imagem: &imagem
  profiles: [imagens]

services:
  registro:
    image: registry:2.8.3
    ports:
      - "5000:5000"
    volumes:
      - registro-dados:/var/lib/registry
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:5000/v2/"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [plataforma]

  gitea:
    image: gitea/gitea:1.22.6
    environment:
      GITEA__security__INSTALL_LOCK: "true"
      GITEA__server__ROOT_URL: http://gitea:3000/
      GITEA__service__DISABLE_REGISTRATION: "true"
    volumes:
      - gitea-dados:/data
    ports:
      - "127.0.0.1:3000:3000"
    healthcheck:
      test: ["CMD", "curl", "-fs", "http://localhost:3000/api/healthz"]
      interval: 10s
      timeout: 5s
      retries: 20
    networks: [plataforma]

  k3s:
    image: rancher/k3s:v1.31.4-k3s1
    privileged: true
    command:
      - server
      - --disable=traefik
      - --tls-san=k3s
      - --kubelet-arg=eviction-hard=memory.available<200Mi
    environment:
      K3S_KUBECONFIG_OUTPUT: /saida/kubeconfig.yaml
      K3S_KUBECONFIG_MODE: "644"
    tmpfs:
      - /run
      - /var/run
    volumes:
      - k3s-dados:/var/lib/rancher/k3s
      - kubeconfig:/saida
      - ./plataforma/k3s/registries.yaml:/etc/rancher/k3s/registries.yaml:ro
    ports:
      - "6443:6443"
      - "8080:80"
    healthcheck:
      test: ["CMD", "kubectl", "get", "--raw", "/readyz"]
      interval: 10s
      timeout: 5s
      retries: 30
    depends_on:
      registro: { condition: service_healthy }
    networks: [plataforma]

  preparacao:
    image: alpine/k8s:1.31.4
    entrypoint: ["/bin/sh", "/preparacao/preparar.sh"]
    environment:
      MODO: ${MODO}
      GITEA_ADMIN: ${GITEA_ADMIN}
      GITEA_SENHA: ${GITEA_SENHA}
    volumes:
      - kubeconfig:/saida:ro
      - ./plataforma/preparacao:/preparacao:ro
      - ./largada-gitops:/gitops:ro
    depends_on:
      k3s: { condition: service_healthy }
      gitea: { condition: service_healthy }
    restart: "no"
    networks: [plataforma]

  # ---------- imagens (só build e push) ----------
  img-inscricoes:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: servico-inscricoes } }
    image: localhost:5000/largada/inscricoes:${VERSAO}
  img-provas:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: servico-provas } }
    image: localhost:5000/largada/provas:${VERSAO}
  img-pagamentos:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: servico-pagamentos } }
    image: localhost:5000/largada/pagamentos:${VERSAO}
  img-cronometragem-receptor:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: cronometragem-receptor } }
    image: localhost:5000/largada/cronometragem-receptor:${VERSAO}
  img-cronometragem-processador:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: cronometragem-processador } }
    image: localhost:5000/largada/cronometragem-processador:${VERSAO}
  img-resultados:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: servico-resultados } }
    image: localhost:5000/largada/resultados:${VERSAO}
  img-fotos:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.jvm, args: { MODULO: servico-fotos } }
    image: localhost:5000/largada/fotos:${VERSAO}
  img-numero-na-foto:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.nativo, args: { MODULO: funcao-numero-na-foto } }
    image: localhost:5000/largada/numero-na-foto:${VERSAO}
  img-certificado:
    <<: *imagem
    build: { context: ., dockerfile: docker/Dockerfile.nativo, args: { MODULO: funcao-certificado } }
    image: localhost:5000/largada/certificado:${VERSAO}

volumes:
  registro-dados:
  gitea-dados:
  k3s-dados:
  kubeconfig:

networks:
  plataforma:
```

O registro tem dois nomes: `localhost:5000` (para o Docker do computador publicar) e `registro:5000` (para o k3s, dentro da rede do Compose, puxar). É o mesmo registro, e as imagens são as mesmas.

### 22.4 Arquivos de apoio

**`plataforma/k3s/registries.yaml`** (o k3s puxa do registro local, sem TLS, só no ambiente local):

```yaml
mirrors:
  "registro:5000":
    endpoint:
      - "http://registro:5000"
```

**`plataforma/preparacao/preparar.sh`**:

```sh
#!/bin/sh
set -eu
export KUBECONFIG=/tmp/kubeconfig
sed 's#https://127.0.0.1:6443#https://k3s:6443#' /saida/kubeconfig.yaml > "$KUBECONFIG"

# 1. publicar o repositório GitOps no Gitea (usuário admin criado pela CLI do Gitea na primeira vez)
cp -r /gitops /tmp/gitops && cd /tmp/gitops
git init -q -b main && git add . && git -c user.name=preparacao -c user.email=preparacao@largada.local commit -qm "estado inicial"
curl -fsS -u "$GITEA_ADMIN:$GITEA_SENHA" -H 'content-type: application/json' \
  -d '{"name":"gitops","private":false}' http://gitea:3000/api/v1/user/repos >/dev/null || true
git push -q -f "http://$GITEA_ADMIN:$GITEA_SENHA@gitea:3000/$GITEA_ADMIN/gitops.git" main

# 2. os pods do cluster não enxergam o DNS do Docker: ensinar ao CoreDNS onde está o Gitea
IP_GITEA=$(getent hosts gitea | awk '{print $1}')
kubectl -n kube-system create configmap coredns-custom --dry-run=client -o yaml \
  --from-literal=gitea.server="gitea:53 { hosts { $IP_GITEA gitea } }" | kubectl apply -f -
kubectl -n kube-system rollout restart deploy/coredns

# 3. instalar o Argo CD
helm repo add argo https://argoproj.github.io/argo-helm >/dev/null
helm upgrade --install argocd argo/argo-cd --version 7.7.11 -n argocd --create-namespace --wait

# 4. aplicar a raiz (modo completo ou reduzido)
kubectl apply -n argocd -f "/gitops/bootstrap/raiz-${MODO}.yaml"
echo "Argo CD instalado. O resto vem do Git. Acompanhe com: kubectl -n argocd get applications"
```

O usuário administrador do Gitea é criado na primeira subida pelo `subir.sh`, com `gitea admin user create`, a partir do `.env`.

**Por que o passo 2?** O k3s roda dentro de um contêiner. O próprio nó enxerga o DNS do Docker (por isso puxa imagens de `registro:5000` sem ajuste), mas os *pods* dentro do cluster usam o CoreDNS, que não conhece os nomes do Compose. O ConfigMap `coredns-custom` (recurso do k3s) acrescenta só o nome `gitea`, para o Argo CD alcançar o repositório.

**`docker/Dockerfile.jvm`** (serviços):

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S largada && adduser -S -u 10001 largada -G largada
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

**`docker/Dockerfile.nativo`** (funções, imagem nativa GraalVM):

```dockerfile
FROM ghcr.io/graalvm/native-image-community:21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN ./mvnw -q -B -pl ${MODULO} -am -Pnative native:compile -DskipTests

FROM gcr.io/distroless/base-debian12:nonroot
ARG MODULO
COPY --from=build /src/${MODULO}/target/app /app
EXPOSE 8080
ENTRYPOINT ["/app"]
```

A compilação nativa leva vários minutos e usa bastante memória (cerca de 4 GB por função). A imagem final é pequena e sobe em décimos de segundo.

### 22.5 `.env.exemplo`

```dotenv
MODO=completo
VERSAO=1.7.2
GITEA_ADMIN=largada
GITEA_SENHA=troque-esta-senha
```

### 22.6 Modo completo e modo reduzido

| Componente | Completo (8 GB) | Reduzido (4 GB) |
|---|---|---|
| Argo CD | Sim | Sim |
| Argo Rollouts | Sim | Não (Deployment comum) |
| Istio *ambient* | Sim | Não (Knative usa **Kourier** como rede, Apache 2.0) |
| Knative Serving | Sim | Sim |
| Knative Eventing | Broker com NATS JetStream | Broker em memória |
| KEDA, NATS, CloudNativePG (1 instância), SeaweedFS | Sim | Sim |
| Prometheus e Grafana | Sim | Só Prometheus |

O modo vem do `.env` (`MODO=reduzido`), e a preparação aplica a raiz correspondente (`raiz-reduzido.yaml`).

### 22.7 `subir.sh` e roteiro de teste

```bash
#!/bin/sh
set -eu
cp -n .env.exemplo .env 2>/dev/null || true
. ./.env

# 1. registro e Gitea
docker compose up -d registro gitea
docker compose exec -u git gitea gitea admin user create --admin \
  --username "$GITEA_ADMIN" --password "$GITEA_SENHA" --email admin@largada.local 2>/dev/null || true

# 2. construir e publicar as imagens no registro
docker compose --profile imagens build
docker compose --profile imagens push

# 3. cluster e preparação (Argo CD instala o resto)
docker compose up -d k3s preparacao
docker compose logs -f preparacao
```

```bash
# acompanhar a instalação pelo Argo CD (leva alguns minutos)
export KUBECONFIG=$(pwd)/kubeconfig.yaml
docker compose cp k3s:/saida/kubeconfig.yaml ./kubeconfig.yaml
kubectl -n argocd get applications -w

# serviços e funções
kubectl -n largada get rollouts,deploy,hpa,scaledobjects
kubectl -n largada-funcoes get ksvc               # funções em 0

# abertura das inscrições (simulador k6 com 25 mil usuários virtuais)
kubectl -n largada create job abertura --from=cronjob/simulador-abertura
kubectl -n largada get hpa inscricoes -w

# canary com erro: trocar a imagem para 1.8.0-com-erro no Gitea (http://localhost:3000)
kubectl argo rollouts -n largada get rollout inscricoes --watch

# dia da prova: tapetes simulados
kubectl -n largada create job prova --from=cronjob/simulador-tapetes
kubectl -n largada get scaledobject cronometragem-processador -w

# fotos: 80 mil eventos e a função saindo do zero
kubectl -n largada create job fotos --from=cronjob/simulador-fotografo
kubectl -n largada-funcoes get pods -w

# interfaces
kubectl -n argocd port-forward svc/argocd-server 8443:443        # Argo CD
kubectl -n monitoramento port-forward svc/grafana 3001:80        # Grafana
```

O arquivo `kubeconfig.yaml` aponta para `https://127.0.0.1:6443`, que é a porta publicada pelo contêiner do k3s. Ele dá acesso de administrador ao cluster local e não deve ser versionado (está no `.gitignore`).

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Compose com k3s, registro, Gitea e preparação | Argo CD instalado e raiz aplicada |
| 2 | Operadores e dados por GitOps (CloudNativePG, NATS, SeaweedFS, KEDA) | T19 verde para a camada de dados |
| 3 | *Chart* `servico-padrao` e serviços Provas, Inscrições, Pagamentos | T01–T03 verdes no cluster |
| 4 | HPA e pré-escala por horário | T07, T08 verdes. Teste de carga dentro dos SLOs |
| 5 | Cronometragem com NATS e KEDA | T04–T06, T09, T10 verdes |
| 6 | Knative, funções nativas, Eventing | T11, T12 verdes |
| 7 | Istio *ambient*, políticas, *waypoints* | T16 verde |
| 8 | Argo Rollouts com análise | T13, T14 verdes |
| 9 | Prometheus, Grafana, SLOs e alertas | Painel da abertura com orçamento de erro |
| 10 | Testes de caos e exemplo completo | T15, T17, T18, T20 verdes. Exemplo da seção 18 reproduzido |

---

## 24. Ponte para o próximo backend

| Backend | Contribuição |
|---|---|
| **08 Trilha** | Microsserviços como estilo, em Docker Compose |
| **17 Balcão** | Como chegar aos microsserviços a partir de um monólito: padrões, dados, governança |
| **18 Largada** | **Onde** os serviços rodam: plataforma nativa de nuvem, GitOps, malha, escala e *serverless* |
| **19 (próximo)** | **Como** o arquiteto trabalha com IA: modelagem, ADRs, POCs e casos de uso acelerados por IA, com revisão humana |

---

## 25. Glossário

| Termo | Significado |
|---|---|
| CNCF | Cloud Native Computing Foundation: abriga Kubernetes e o ecossistema nativo de nuvem |
| Kubernetes | Orquestrador de contêineres com modelo declarativo e reconciliação contínua |
| k3s | Distribuição leve e completa do Kubernetes |
| *Pod* | Menor unidade do Kubernetes: um ou mais contêineres juntos |
| Deployment | Objeto que mantém réplicas de um *pod* e faz atualização gradual |
| HPA | *Horizontal Pod Autoscaler*: escala réplicas por métrica |
| PDB | *PodDisruptionBudget*: mínimo de réplicas durante manutenção |
| Operador | Controlador que automatiza a operação de um sistema (como o PostgreSQL) no Kubernetes |
| Helm | Gerenciador de pacotes (*charts*) do Kubernetes |
| GitOps | Operação em que o Git é a fonte da verdade e um agente no cluster reconcilia o estado |
| *App of apps* | Aplicação do Argo CD que cria as outras aplicações |
| *Canary* | Entrega gradual de uma versão nova a uma parte do tráfego |
| Malha de serviços | Camada de infraestrutura que cuida da comunicação entre serviços |
| *Ambient* | Modo do Istio sem *proxy* ao lado de cada contêiner |
| *Serverless* | Modelo em que o código roda sob demanda, escala a zero e não exige gerenciar servidores |
| Partida a frio | Atraso da primeira execução depois de escalar a zero |
| KEDA | Escalonamento orientado a eventos (filas, horários, métricas) |
| Knative | Plataforma *serverless* sobre Kubernetes (Serving e Eventing) |
| CloudEvents | Especificação CNCF para descrever eventos de forma comum |
| SLO | Objetivo de nível de serviço |
| Orçamento de erro | Quanto de falha o SLO permite num período |
| Imagem nativa (GraalVM) | Programa Java compilado antes da execução, que sobe rápido e usa menos memória |
| Tempo bruto e líquido | Do tiro de largada, ou da passagem no tapete de largada, até a chegada |

---

## 26. Referências

**Bibliografia do Módulo 02 (Unidade 4)**

- AMUNDSEN, Mike. *What Is Serverless?*, capítulos 1 a 4.
- VENEMA, Wietse. *Building Serverless Applications with Google Cloud Run*, capítulo 1.
- DABIT, Nader. *Full Stack Serverless*, capítulo 1.
- NEWMAN, Sam. *Building Microservices*, 2ª ed. (implantação, Kubernetes, entrega progressiva).
- FOWLER, Susan. *Production-Ready Microservices*, capítulo 1.
- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- BEYER, B. et al. *Site Reliability Engineering* e *The Site Reliability Workbook* (SLOs, orçamento de erro, alertas por taxa de consumo).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice* (cenários de atributos de qualidade).

**Documentação**

- CNCF, definição de nativo de nuvem: https://github.com/cncf/toc/blob/main/DEFINITION.md
- CNCF Landscape: https://landscape.cncf.io/
- OpenGitOps, princípios: https://opengitops.dev/
- Kubernetes: https://kubernetes.io/docs/
- k3s: https://docs.k3s.io/
- Argo CD: https://argo-cd.readthedocs.io/
- Argo Rollouts: https://argoproj.github.io/argo-rollouts/
- Istio, modo *ambient*: https://istio.io/latest/docs/ambient/
- Knative: https://knative.dev/docs/
- KEDA, gatilhos de NATS JetStream e de horário: https://keda.sh/docs/latest/scalers/
- NATS JetStream: https://docs.nats.io/nats-concepts/jetstream
- CloudNativePG: https://cloudnative-pg.io/documentation/
- SeaweedFS: https://github.com/seaweedfs/seaweedfs
- Sealed Secrets: https://github.com/bitnami-labs/sealed-secrets
- CloudEvents: https://cloudevents.io/
- Spring Boot com GraalVM: https://docs.spring.io/spring-boot/reference/packaging/native-image/
- Google Cloud Run e Knative: https://cloud.google.com/run/docs

---

## 27. Como rodar

**Requisitos:** Docker com contêiner privilegiado (Linux, ou Docker Desktop no Windows e no macOS), **8 GB livres** no modo completo e **4 GB** no reduzido. A primeira subida baixa os *charts* e as imagens da plataforma e leva de 15 a 25 minutos; as duas imagens nativas pedem cerca de 6 GB de memória cada, uma de cada vez.

```bash
cp .env.exemplo .env          # MODO=completo ou reduzido; troque a senha do Gitea
./subir.sh                    # registro e Gitea, imagens, cluster, Argo CD
export KUBECONFIG=$(pwd)/kubeconfig.yaml
kubectl -n argocd get applications            # todas Synced e Healthy
```

`./subir.sh --sem-imagens` sobe o cluster sem construir as imagens (útil quando elas já estão no registro). Para publicar no Gitea uma mudança feita em `largada-gitops/`, rode `REPUBLICAR=sim ./subir.sh --sem-imagens`; sem isso, a preparação mantém o repositório que já está lá, com os commits feitos pelos scripts.

| Interface | Endereço |
|---|---|
| APIs (entrada do cluster) | `http://localhost:8080/api/...` |
| Swagger UI (todos os serviços, no seletor do topo) | `http://localhost:8080/api/provas/swagger-ui.html`; o botão *Authorize* recebe a chave do canal (`kubectl -n largada get secret chaves-de-canal -o yaml`) |
| Arquivos (fotos e certificados, URLs assinadas) | `http://s3.localhost:8080/...` |
| Gitea (repositório GitOps) | `http://localhost:3000` (usuário e senha do `.env`) |
| Argo CD | `kubectl -n argocd port-forward svc/argocd-server 8443:80` e `http://localhost:8443` (senha em `argocd-initial-admin-secret`) |
| Grafana (completo) | `kubectl -n monitoramento port-forward svc/grafana 3001:80`, painel "Largada: abertura e dia da prova" |

### Testes

```bash
./mvnw verify                                   # unitários, ArchUnit e Testcontainers (Docker necessário)
docker run --rm -v "$PWD:/p" -w /p alpine/k8s:1.31.4 sh scripts/verificar-gitops.sh   # manifestos e T20
```

Sem Java na máquina, o Maven roda em contêiner:

```bash
docker run --rm -v "$PWD:/src" -v /var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal -w /src maven:3.9-eclipse-temurin-21 mvn -B verify
```

### Roteiro no cluster

```bash
# abertura das inscrições: prova nova abrindo em 15 min, pré-escala escrita no Gitea (T07)
scripts/agendar-abertura.sh 15
kubectl -n largada get scaledobject,hpa inscricoes -w
kubectl -n largada create job abertura --from=cronjob/simulador-abertura      # k6; TAXA no ConfigMap simuladores

# canary com erro (T13) e a correção (T14)
scripts/trocar-imagem.sh inscricoes 1.8.0-com-erro
kubectl argo rollouts -n largada get rollout inscricoes --watch
scripts/trocar-imagem.sh inscricoes 1.8.1

# dia da prova (T09, T10) e fotos (T11, T12)
kubectl -n largada create job prova --from=cronjob/simulador-tapetes
kubectl -n largada get scaledobject cronometragem-processador -w
kubectl -n largada create job fotos --from=cronjob/simulador-fotografo
kubectl -n largada-funcoes get pods -w
```

Numa máquina de 16 GB, rode a abertura e o dia da prova em momentos separados, como acontece de verdade. Durante a janela de pré-escala, Inscrições fica com 12 réplicas ou mais e desce só 2 a cada 5 minutos, de propósito. Nesse intervalo, o processador e as funções não acham memória no nó. Para encerrar a janela antes da hora, volte o `preEscala` de `servicos/inscricoes/values.yaml` no Gitea. A taxa do k6 também pode baixar sem mexer no repositório: `kubectl create job ... --dry-run=client -o json`, com `TAXA` acrescentada ao `env` do contêiner.

Depois de reiniciar o Docker, rode `./subir.sh --sem-imagens`. A preparação recria os pods da malha que começaram antes do novo ztunnel; sem isso, as conexões deles ficam sem resposta.

---

## 28. Decisões de implementação

Onde a implementação difere da especificação, ou onde ela era omissa.

### 28.1 Plataforma

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| *Charts* do Istio | Repositório padrão | `https://blob.istio.io/istio-release/charts`, imagens de `docker.io/istio` e `global.platform=k3d` | O repositório antigo do Google responde 403 desde a migração de registro do Istio em 2026. O k3s guarda os binários de CNI em `/bin`, como o k3d |
| *Chart* do Sealed Secrets | `bitnami-labs` | `https://bitnami.github.io/sealed-secrets` | O endereço antigo responde 404 |
| Segredos | SealedSecrets no Git | Gerados e selados **pela preparação**, com a chave do próprio cluster, e enviados ao Gitea | Um SealedSecret só abre no cluster que tem a chave. Versionar segredos selados por outro cluster quebraria o "cluster do zero" (T19). Nenhum valor em texto existe no Git, e o CI barra qualquer `Secret` com conteúdo (`politicas/segredos.rego`) |
| Diferenças do Argo CD | Comparação padrão | `controller.diff.server.side: "true"` | Com a comparação no cliente, os campos que o servidor preenche deixavam `Deployment`, `StatefulSet` e `Cluster` sempre fora de sincronia |
| Hosts do Istio | `localhost` | `hosts: ["*"]` no `Gateway` e nos `VirtualService` | O *webhook* do Istio recusa nomes curtos (sem ponto), e `localhost` é um deles. A porta 8080 do host só chega ao cluster local |
| Entrada no modo reduzido | Kourier | Kourier só para o Knative (ClusterIP) e um **nginx** sem privilégios como entrada das APIs | O Kourier atende os `ksvc`, não os `Service` comuns dos serviços |
| CRDs do Knative | `serving-crds` + `serving-core` | Só `serving-core` e `eventing-core` | Os arquivos *core* já trazem os CRDs; aplicar os dois duplicava recursos no kustomize |
| Canal do Broker | NATS JetStream | `NatsJetStreamChannel` do `eventing-natss` (completo) e `InMemoryChannel` (reduzido), com `ackWait` de 2 min e 160 mensagens em voo | Um certificado leva mais que o padrão de 30 s quando 40 instâncias disputam a CPU de um laptop |
| CPU das funções | 1 CPU por instância (seção 18.6) | `requests` de 100m, sem limite de CPU | Um nó local não acomoda 40 × 1 CPU. O máximo de instâncias (40 e 20) e a concorrência (4) seguem a especificação |
| Análise do *canary* | 3 falhas | `failureLimit: 1`, consulta com `or vector(0)` e `isNaN` aceito como sucesso | Com 7% de erro, uma leitura acima de 1% já é conclusiva. Sem tráfego no *canary* a divisão é `NaN`, o que não é falha |
| Imagem nativa | GraalVM | `-H:+StaticExecutableWithDynamicLibC` sobre `distroless/base-debian12:nonroot` | A imagem distroless não tem `libz`. Fora a libc, tudo fica dentro do executável |
| Comparação das aplicações de serviço | Comparação no servidor | `argocd.argoproj.io/compare-options: ServerSideDiff=false` no `ApplicationSet` dos serviços | A comparação no servidor tira os pesos ignorados (que são do Argo Rollouts) antes do *dry run*, e o Istio recusa um `VirtualService` com peso total 0: a aplicação ficava `Unknown` e o *auto-sync* parava |
| *Waypoint* no namespace restrito | — | `gateways.seccompProfile: RuntimeDefault` nos valores do istiod | O namespace `largada` segue o PSS `restricted`, e o `istio-proxy` do *waypoint* não declarava perfil de *seccomp*: o pod nunca era criado |
| Etiqueta das imagens | Versão por etiqueta | `imagePullPolicy: Always` no *chart*, nas funções e nos simuladores | O `subir.sh` publica de novo a mesma etiqueta depois de uma correção, e o registro local responde em milissegundos |

### 28.2 Serviços

| Tema | Especificação | Implementação | Motivo |
|---|---|---|---|
| Biblioteca comum | Cada serviço com seu código | `plataforma-starter`, uma autoconfiguração do Spring Boot com eventos (JetStream), CloudEvents, chaves de canal, proteção de dados, armazenamento S3, problemas (RFC 9457) e padrões de observabilidade | É o "caminho pavimentado" (seção 9) do lado do código. Os padrões entram com a **menor** precedência (`PadroesDaPlataforma`), então cada serviço sobrescreve o que precisar |
| Publicação de eventos | "Publica depois do commit" | Inscrições usa *outbox* (tabela `saida`, publicador a cada 300 ms com `SKIP LOCKED`). Provas e Pagamentos publicam depois do commit e respondem `503` se o JetStream não confirmar, para o cliente repetir | Inscrições publica muitos eventos por segundo na abertura; os outros dois publicam poucos, e o cliente (organizador, gateway) já repete |
| Deduplicação | — | `Nats-Msg-Id` com ids estáveis (`inscricao-confirmada-{id}`, leituras por `prova:ponto:chip:instante`) | Uma publicação repetida vira uma mensagem só, dentro da janela do *stream* |
| Autenticação | Fora do MVP | Chave por canal no cabeçalho `X-Chave` (organizador, cronometrista, fotógrafo), comparada em tempo constante | Sem ela, qualquer um oficializaria um resultado. Corredor não tem chave: as rotas dele são públicas |
| RN07: leituras repetidas | Vale a primeira leitura, `ON CONFLICT DO NOTHING` | Vale o **instante mais cedo** (`ON CONFLICT ... DO UPDATE ... WHERE EXCLUDED.instante < passagem.instante`) | Com várias réplicas e reentregas, a primeira leitura a **chegar** nem sempre é a primeira a **acontecer**. O resultado fica igual em qualquer ordem de chegada |
| Leituras antes do tiro | — | Ignoradas, e um tiro registrado depois da largada prevista apaga as passagens anteriores e recalcula todos | Aquecimento sobre o tapete não é prova |
| Documentação da API | — | springdoc (OpenAPI 3.1) nos seis serviços, sob a rota pública de cada um (`/api/provas/v3/api-docs`, `/api/provas/swagger-ui.html`…); a UI de qualquer serviço lista os seis. Só `/api/**` entra no documento, e a chave do canal aparece como esquema `X-Chave` | A entrada só encaminha os prefixos dos serviços, então a documentação mora dentro deles. As rotas `/interno/**` só existem dentro da malha e ficam fora. O springdoc é opcional no starter: as funções nativas não o carregam |
| Migrações | Flyway | `baseline-on-migrate` com `baseline-version: 0` nos padrões da plataforma | O Pooler do CloudNativePG cria a função `user_search` em `public`, e o Flyway recusa um esquema que não está vazio. Com a linha de base em 0, a V1 roda normalmente |
| Banco da cronometragem | — | Um banco `cronometragem` para o processador e Resultados, com o esquema no módulo `cronometragem-nucleo` | O processador fica em zero quase sempre; corredores e provas chegam por Resultados, que está sempre de pé |
| Certificados e fotos para o Broker | — | *Outbox* nas duas tabelas (`certificado_pendente`, `foto.evento_em`), enviado em paralelo com *virtual threads* | Um Broker fora do ar só atrasa os eventos |
| Leitura do número de peito | OCR | Decodificador JPEG *baseline* e OCR próprios, em Java puro: limiar de Otsu, componentes conexos e comparação com os dígitos desenhados por traços | A imagem nativa distroless não tem as bibliotecas do AWT, e o Tesseract traria binários nativos. Progressivos são recusados e vão para revisão humana. O simulador do fotógrafo imprime os peitos com os mesmos traços: um peito real exigiria treinar os modelos com a fonte usada na gráfica |
| PDF do certificado | — | Escrito à mão (PDF 1.4, Helvetica sem embutir, `WinAnsiEncoding`) | Sem biblioteca, sem fonte na imagem, e com acentos corretos |
| Defeito da 1.8.0 | Mensagem nova quebra com apóstrofo | `ARG DEFEITO` no build da imagem `1.8.0-com-erro`; a 1.8.1 é a mesma imagem sem o defeito | O mesmo código gera as três versões do exemplo |
| T01 nos testes | 12.500 para 12.000 | 240 pedidos simultâneos para 200 vagas, no Testcontainers. A escala real roda com o k6 no cluster | Prova a mesma regra (um `UPDATE` atômico) em segundos |
| Pagamento no simulador da abertura | Gateway avisa "pago" por *webhook* | O k6 faz o papel do banco: 9 em cada 10 corredores do Pix pagam logo, e o aviso vai assinado com o segredo de Pagamentos (`X-Assinatura`). O WireMock só cria as cobranças | O WireMock não calcula HMAC. Sem o aviso, só o cartão confirmava, e 70% dos inscritos chegavam à largada sem chip. Os que não pagam exercitam RN01 e RN04 |
| SLO no k6 | p99 < 1 s nas inscrições | O limiar vale para `http_req_duration{name:inscricao}`; a semente do gerador de CPF é sorteada uma vez, no `setup` | O *webhook* não é o pedido do corredor. Sorteada no código de inicialização, a semente mudava a cada usuário virtual e repetia CPFs (`409 cpf-ja-inscrito`) |
| Testes na imagem nativa | `nativeTest` | Testes na JVM; a imagem nativa é validada subindo no cluster | O `nativeTest` dobraria o tempo do CI, que já não compila as imagens nativas |
