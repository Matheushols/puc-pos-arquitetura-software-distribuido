# Rango: plataforma de delivery de comida (backend em camadas)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em camadas**
> Primeiro backend da série do curso. O domínio segue os marketplaces de delivery de comida que já existem no mercado (iFood, Rappi, Uber Eats). O nome "Rango", os restaurantes, as pessoas e os cupons deste documento são fictícios.

**Status:** implementado. As dez etapas do [plano](#20-plano-de-implementação) estão concluídas, com 180 testes verdes, a arquitetura verificada por ArchUnit e 93,5% das linhas da camada de negócio cobertas. As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#24-decisões-de-implementação).

---

## English

**Rango** is a food delivery marketplace. Customers find restaurants that deliver to their address, build an order, apply a coupon and follow its status. Restaurants manage their menu, pause orders when the kitchen is full and move each order through to delivery.

**Tech stack:** Java 21, Spring Boot 3.5, Spring Data JPA, PostgreSQL, H2, Flyway, OpenAPI (Swagger UI), JUnit 5, Mockito, ArchUnit, JaCoCo.

### Highlights

- **Closed layers** (presentation, business and persistence), checked by architecture tests in every build.
- **Business rules in plain Java:** delivery area, distance-based fees, minimum order, coupons and opening hours that run past midnight.
- **Consistent error responses** in the Problem Details format.
- **Automatic cancellation** of orders the restaurant does not confirm within 10 minutes.
- **180 automated tests,** covering 93.5% of the lines in the business layer.

Online payment is simulated.

### How to run

Requires Java 21.

```bash
./mvnw verify             # all tests
./mvnw spring-boot:run    # http://localhost:8080, with an in-memory database and sample data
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
7. [Arquitetura em camadas](#7-arquitetura-em-camadas)
8. [ADR-001: adotar arquitetura em camadas](#8-adr-001-adotar-arquitetura-em-camadas)
9. [Estrutura de pacotes](#9-estrutura-de-pacotes)
10. [Modelo de dados](#10-modelo-de-dados)
11. [Ciclo de vida do pedido](#11-ciclo-de-vida-do-pedido)
12. [API REST](#12-api-rest)
13. [Fluxo de criação de pedido pelas camadas](#13-fluxo-de-criação-de-pedido-pelas-camadas)
14. [Tratamento de erros](#14-tratamento-de-erros)
15. [Segurança](#15-segurança)
16. [Estratégia de testes](#16-estratégia-de-testes)
17. [Stack e configuração](#17-stack-e-configuração)
18. [Dados de exemplo](#18-dados-de-exemplo)
19. [Como rodar](#19-como-rodar)
20. [Plano de implementação](#20-plano-de-implementação)
21. [Evolução nas próximas unidades](#21-evolução-nas-próximas-unidades)
22. [Glossário](#22-glossário)
23. [Referências](#23-referências)
24. [Decisões de implementação](#24-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Restaurantes pequenos e médios querem vender por delivery sem ter que montar um canal próprio. Os clientes, por sua vez, querem ver num só lugar quais restaurantes entregam no endereço deles, quanto vai custar a entrega e em que etapa o pedido está.

### 1.2 Proposta

O **Rango** é um marketplace de delivery de comida com dois lados:

- **Cliente:** encontra restaurantes abertos que entregam no seu endereço, monta o pedido a partir do cardápio, aplica um cupom, escolhe a forma de pagamento e acompanha o status até a entrega.
- **Restaurante:** mantém o cardápio, marca itens como esgotados, pausa a loja quando a cozinha lota e conduz cada pedido até a entrega.

### 1.3 O que vem do mercado

| Funcionalidade comum nos apps de delivery | No Rango (MVP) |
|---|---|
| Mostrar só os restaurantes que entregam no endereço do cliente | Sim |
| Taxa de entrega que varia com a distância | Sim |
| Pedido mínimo por restaurante | Sim |
| Cupons de percentual, de valor fixo e de frete grátis | Sim |
| Loja pausada e item esgotado | Sim |
| Acompanhamento do status do pedido | Sim, por consulta REST (o tempo real fica para a Unidade 3) |
| Avaliação do restaurante depois da entrega | Sim |
| Pagamento por PIX, cartão ou dinheiro com troco | Sim, com o pagamento online simulado |
| Entregadores parceiros e rastreamento no mapa | Não (ver [seção 21](#21-evolução-nas-próximas-unidades)) |
| Gateway de pagamento real, antifraude, split | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Cliente** | Cadastra-se, cadastra endereços, busca restaurantes, simula e cria pedidos, cancela pedidos, avalia |
| **Restaurante** (lojista) | Mantém o cardápio, pausa e retoma a loja, confirma ou recusa pedidos e avança o status |
| **Administrador** da plataforma | Cadastra restaurantes e cupons |
| **Sistema** (agendador) | Cancela pedidos que o restaurante não confirmou a tempo |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Catálogo de restaurantes e cardápio
- Clientes e endereços com coordenadas
- Busca por restaurantes que entregam num endereço
- Cotação e criação de pedido, com taxa de entrega, cupom e pagamento
- Ciclo de vida do pedido, com histórico de status
- Cancelamento pelo cliente, recusa pelo restaurante e cancelamento automático
- Avaliação e nota média do restaurante

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Autenticação e autorização (login, papéis) | Mantém o foco no estilo arquitetural | Evolução de segurança (ver [seção 15](#15-segurança)) |
| Entregadores e roteirização | É outro subdomínio | Unidade 4 (microsserviço de entregas) |
| Notificações push, e-mail e SMS | Pedem integração assíncrona | Unidade 1, estilo baseado em eventos |
| Rastreamento em tempo real | Pede canal bidirecional | Unidade 3, WebSocket |
| Geocodificação de CEP | Depende de API externa | O cliente informa a latitude e a longitude |

---

## 4. Requisitos funcionais

Prioridade: **M** = obrigatório (*must*), **S** = desejável (*should*).

| ID | Requisito | Ator | Prioridade |
|---|---|---|---|
| RF01 | Cadastrar restaurante: nome, CNPJ, categoria, localização, raio de entrega, pedido mínimo, taxas e horário | Administrador | M |
| RF02 | Pausar e retomar o restaurante | Restaurante | M |
| RF03 | Cadastrar item de cardápio: nome, descrição, categoria e preço | Restaurante | M |
| RF04 | Marcar item como disponível ou esgotado | Restaurante | M |
| RF05 | Consultar o cardápio agrupado por categoria | Cliente | M |
| RF06 | Cadastrar cliente | Cliente | M |
| RF07 | Cadastrar endereço com latitude e longitude | Cliente | M |
| RF08 | Listar os restaurantes que entregam num endereço, com distância, taxa estimada e indicação de aberto ou fechado | Cliente | M |
| RF09 | Simular um pedido (cotação) sem gravar | Cliente | M |
| RF10 | Criar pedido | Cliente | M |
| RF11 | Consultar um pedido com o histórico de status | Cliente e Restaurante | M |
| RF12 | Listar os pedidos de um cliente | Cliente | M |
| RF13 | Listar a fila de pedidos do restaurante, com filtro por status | Restaurante | M |
| RF14 | Avançar o status: confirmar, iniciar preparo, despachar, entregar | Restaurante | M |
| RF15 | Cancelar pedido (cliente) ou recusar pedido (restaurante), sempre com motivo | Cliente e Restaurante | M |
| RF16 | Cadastrar cupom | Administrador | M |
| RF17 | Avaliar um pedido entregue | Cliente | M |
| RF18 | Cancelar automaticamente o pedido que não for confirmado em 10 minutos | Sistema | S |

---

## 5. Regras de negócio

Todas as regras ficam na **camada de negócio**. Nenhuma delas pode aparecer no controller nem no repositório.

### Restaurante e cardápio

- **RN01: horário de funcionamento.** O restaurante está aberto quando a hora atual está em `[abertura, fechamento)`, no fuso `America/Sao_Paulo`. Se `fechamento < abertura`, o intervalo cruza a meia-noite: com horário de 18:00 às 02:00, 01:30 está aberto e 02:00 está fechado. Restaurante pausado conta como fechado.
- **RN02: raio de entrega.** A distância em linha reta entre o restaurante e o endereço, calculada pela fórmula de Haversine com raio da Terra de 6.371 km, tem que ser menor ou igual a `raioEntregaKm`.
- **RN03: itens do mesmo restaurante.** Todos os itens de um pedido pertencem ao restaurante do pedido.
- **RN04: itens válidos.** O pedido tem pelo menos um item. Cada item está disponível, tem quantidade entre 1 e 20 e observação de até 140 caracteres.
- **RN05: preço congelado.** O nome e o preço unitário do item são copiados para o pedido na criação. Mudanças posteriores no cardápio não alteram pedidos já feitos.

### Valores

- **RN06: pedido mínimo.** O subtotal, antes de qualquer desconto, é maior ou igual ao `pedidoMinimo` do restaurante.
- **RN07: taxa de entrega.**
  `taxa = taxaBase + max(0, distânciaKm − 2,0) × valorPorKm`
  A conta usa a distância sem arredondar, e só o resultado é arredondado para 2 casas (`HALF_UP`). Até 2 km, a taxa é só a base.
- **RN08: o servidor calcula tudo.** O cliente nunca envia preço, subtotal, taxa, desconto ou total. Se esses campos vierem na requisição, são ignorados.
- **RN09: total.** `total = subtotal + taxaEntrega − desconto`, e nunca menor que zero.
- **RN10: dinheiro.** Valores monetários usam `BigDecimal` com 2 casas em todas as camadas. `double` e `float` são proibidos para dinheiro.

### Cupons

- **RN11: validade do cupom.** Para ser aceito, o cupom precisa existir e estar ativo, o momento atual não pode passar de `validoAte`, o subtotal precisa alcançar o `pedidoMinimo` do cupom, o cliente não pode ter usado esse cupom antes e `usosRealizados` precisa ser menor que `limiteUsos`.
- **RN12: cálculo do desconto.**

  | Tipo | Desconto |
  |---|---|
  | `PERCENTUAL` | `subtotal × valor / 100`, arredondado para 2 casas e limitado a `valorMaximoDesconto` |
  | `VALOR_FIXO` | `min(valor, subtotal)` |
  | `FRETE_GRATIS` | igual à taxa de entrega |

- **RN13: devolução do cupom.** Quando um pedido com cupom é cancelado, o uso é apagado e `usosRealizados` volta uma unidade.

### Pagamento

- **RN14: formas de pagamento.** O pedido aceita `PIX`, `CARTAO_CREDITO` ou `DINHEIRO`. No MVP, PIX e cartão são simulados e sempre aprovados. Com `DINHEIRO`, o campo `trocoPara` é opcional, mas, se vier preenchido, tem que ser maior ou igual ao total.

### Ciclo de vida

- **RN15: máquina de estados.** O pedido só muda de status pelas transições da [seção 11](#11-ciclo-de-vida-do-pedido). Qualquer outra transição é rejeitada.
- **RN16: cancelamento.**
  - O cliente pode cancelar o pedido em `CRIADO` ou `CONFIRMADO`.
  - O restaurante só pode recusar o pedido em `CRIADO`.
  - A partir de `EM_PREPARO`, o pedido não pode mais ser cancelado no MVP.
  - O motivo é obrigatório, com 5 a 200 caracteres.
- **RN17: cancelamento automático.** Um pedido que fica em `CRIADO` por mais de 10 minutos é cancelado pelo sistema, com o motivo "Restaurante não confirmou a tempo".
- **RN18: histórico.** Toda mudança de status grava o status anterior, o novo status, a data e hora (UTC) e o ator (`CLIENTE`, `RESTAURANTE` ou `SISTEMA`).

### Avaliação

- **RN19: avaliação.** Só pedidos `ENTREGUE` podem ser avaliados, em até 7 dias depois da entrega e uma única vez por pedido. A nota é um inteiro de 1 a 5, com comentário opcional de até 500 caracteres.
- **RN20: nota média.** A cada avaliação, a nota do restaurante é atualizada pela média incremental:
  `novaMedia = (media × total + nota) / (total + 1)`, arredondada para 1 casa.

### Concorrência

- **RN21: bloqueio otimista.** `Pedido` e `Cupom` têm versão (`@Version`). Se duas atualizações concorrentes tocarem o mesmo registro, a segunda falha com `409 Conflict` e o cliente pode tentar de novo. É isso que impede, por exemplo, que um cupom de uso limitado passe do limite.

---

## 6. Atributos de qualidade

Os cenários seguem o formato de *Software Architecture in Practice* (Bass, Clements e Kazman): fonte, estímulo, artefato, ambiente, resposta e medida.

### 6.1 Cenários principais

**Modificabilidade: trocar o banco**

| Parte | Valor |
|---|---|
| Fonte | Equipe de desenvolvimento |
| Estímulo | Trocar o H2 pelo PostgreSQL |
| Artefato | Camada de persistência e configuração |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Nenhuma classe das camadas de apresentação ou de negócio é alterada |
| Medida | A troca é feita só com configuração (perfil `prod`) e migrações, sem mudar código Java |

**Desempenho: criar pedido**

| Parte | Valor |
|---|---|
| Fonte | Cliente no app |
| Estímulo | `POST /api/v1/pedidos` com 10 itens e um cupom |
| Artefato | Sistema inteiro |
| Ambiente | Operação normal, local, com H2 |
| Resposta | Pedido gravado e retornado com os valores calculados |
| Medida | p95 abaixo de 300 ms |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Correção | Cálculo monetário com `BigDecimal` (RN10) e datas gravadas como `Instant` em UTC |
| Testabilidade | As regras de negócio podem ser testadas sem Spring e sem banco. A cobertura de linhas na camada de negócio é de pelo menos 80% |
| Conformidade arquitetural | Uma dependência que viola as camadas quebra o build (ArchUnit) |
| Observabilidade | `/actuator/health` disponível e logs de transição de status com o id do pedido |
| Segurança | Entrada validada, entidades nunca expostas e erros sem stack trace (ver [seção 15](#15-segurança)) |
| Privacidade (LGPD) | Telefone e endereço não aparecem nos logs |

---

## 7. Arquitetura em camadas

### 7.1 O estilo

O Rango é um **monólito em camadas** (*layered architecture*, ou *n-tier*): uma única unidade implantável, um único banco e o código **particionado tecnicamente**. Cada camada tem uma responsabilidade técnica (apresentação, negócio, persistência), e não um pedaço do domínio. A divisão por domínio fica para a Unidade 2, com DDD.

```mermaid
flowchart TB
    cliente([App do cliente / Painel do restaurante])

    subgraph app [Rango - unidade implantável única]
        direction TB
        P["Apresentação<br/>Controllers REST, DTOs, tratamento de erros"]
        N["Negócio<br/>Serviços, regras, transações"]
        D["Persistência<br/>Repositórios Spring Data JPA"]
        M[["Modelo (transversal)<br/>Entidades JPA e enums"]]
    end

    db[(Banco de dados<br/>H2 em dev / PostgreSQL em prod)]

    cliente -->|HTTP/JSON| P
    P --> N
    N --> D
    D --> db
    P -.-> M
    N -.-> M
    D -.-> M
```

### 7.2 Responsabilidades e dependências

| Camada | Pacote | Contém | Pode depender de | Não pode |
|---|---|---|---|---|
| Apresentação | `presentation` | `@RestController`, DTOs de entrada e saída, mappers, `@RestControllerAdvice` | Negócio, Modelo | Acessar repositórios, conter regra de negócio |
| Negócio | `business` | `@Service`, regras (`CalculadoraEntrega`, `PoliticaCupom`, `MaquinaEstadosPedido`, `HorarioFuncionamento`), exceções de negócio, `@Transactional` | Persistência, Modelo | Conhecer HTTP (`ResponseEntity`, `HttpStatus`, DTOs) |
| Persistência | `persistence` | Interfaces `JpaRepository` e consultas | Modelo | Conter regra de negócio, chamar serviços |
| Modelo | `model` | Entidades `@Entity`, enums, *value objects* | Nada do projeto | Depender de qualquer camada |

### 7.3 Camadas fechadas e isolamento

Todas as camadas são **fechadas**: uma requisição atravessa as camadas uma a uma, sem pular nenhuma. O controller nunca chama um repositório direto, mesmo num `GET` simples.

O ganho é o **isolamento entre camadas**: dá para trocar a persistência (JPA por JDBC, H2 por PostgreSQL) sem mexer na apresentação, e dá para trocar REST por GraphQL sem mexer nas regras. O teste `ArquiteturaCamadasTest` garante isso de forma automática.

### 7.4 Anti-padrão "sinkhole"

Um *architecture sinkhole* acontece quando a requisição só atravessa as camadas, sem nenhuma lógica em nenhuma delas. Richards e Ford sugerem a regra 80/20: se essas requisições passarem de uns 20% do total, o estilo em camadas talvez não seja o mais adequado.

No Rango, os candidatos a sinkhole são poucos: `GET /restaurantes/{id}`, `GET /pedidos/{id}` e `GET /clientes/{id}/pedidos`. As consultas mais frequentes têm lógica de verdade:

- `GET /restaurantes?enderecoId=` calcula a distância, filtra pelo raio, calcula a taxa e diz se o restaurante está aberto.
- `GET /cardapio` agrupa os itens por categoria e oculta os esgotados.

As escritas, como criar pedido e mudar status, concentram as regras. A proporção fica dentro do limite, o que reforça a escolha do estilo.

### 7.5 Pontos fortes e fracos

| Pontos fortes para o Rango | Pontos fracos (aceitos no MVP) |
|---|---|
| Simples de entender, de começar e de ensinar | Escalabilidade e elasticidade: escala o sistema inteiro, mesmo que só a busca esteja sob carga |
| Custo baixo: um deploy e um banco | Tolerância a falhas: um erro de memória derruba tudo |
| Transações ACID simples, por exemplo o pedido e o uso do cupom na mesma transação | Implantabilidade: qualquer mudança exige reimplantar tudo |
| Combina com a equipe pequena e o prazo curto do MVP | Uma mudança de domínio, como "adicionar gorjeta", atravessa todas as camadas |

---

## 8. ADR-001: adotar arquitetura em camadas

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-02 |
| **Contexto** | MVP de um marketplace de delivery com equipe pequena (1 a 3 pessoas), prazo curto, um banco relacional e transações que envolvem várias entidades (pedido, itens, uso de cupom). Ainda não se sabe que parte do sistema vai precisar escalar. |
| **Decisão** | Implementar o Rango como um monólito em camadas fechadas (apresentação, negócio, persistência), com Spring Boot. As regras de dependência são verificadas por ArchUnit no build. |
| **Alternativas consideradas** | **Microsserviços:** custo operacional alto e transações distribuídas para um MVP. **Microkernel:** o núcleo do produto ainda não está estável o bastante para definir pontos de extensão. **Arquitetura limpa:** mais indireção do que o MVP precisa, e será revisitada na Unidade 2. |
| **Consequências** | (+) Entrega rápida, transações simples, fácil de testar ponta a ponta. (−) Escala e implanta tudo de uma vez. Mudanças de domínio atravessam as camadas. Reavaliar se o sinkhole passar de 20% das requisições ou se a busca precisar escalar separadamente. |

---

## 9. Estrutura de pacotes

```
src/main/java/br/pucminas/rango
├── RangoApplication.java
├── presentation
│   ├── Api.java                         (prefixo /api/v1)
│   ├── ApiExceptionHandler.java         (exceções → Problem Details)
│   ├── ConfiguracaoOpenApi.java
│   ├── ClienteController.java   CupomController.java   PedidoController.java   RestauranteController.java
│   ├── dto
│   │   ├── CriarPedidoRequest.java      ItemPedidoRequest.java    PagamentoRequest.java
│   │   ├── PedidoResponse.java          PedidoResumoResponse.java CotacaoResponse.java   HistoricoStatusResponse.java
│   │   ├── RestauranteRequest.java      RestauranteResponse.java  RestauranteResumoResponse.java  RestauranteRefResponse.java
│   │   ├── ItemCardapioRequest.java     ItemCardapioResponse.java CardapioResponse.java  DisponibilidadeRequest.java
│   │   ├── ClienteRequest.java          ClienteResponse.java      EnderecoRequest.java   EnderecoResponse.java
│   │   ├── CupomRequest.java            CupomResponse.java        AvaliacaoRequest.java  AvaliacaoResponse.java
│   │   └── CancelamentoRequest.java     PaginaResponse.java
│   └── mapper
│       └── ClienteMapper.java   CupomMapper.java   PedidoMapper.java   RestauranteMapper.java
├── business
│   ├── ClienteService.java   CupomService.java   RestauranteService.java   AvaliacaoService.java
│   ├── PedidoService.java                  (criação, consultas e ciclo de vida)
│   ├── CotadorPedido.java                  (carrega o pedido e aplica as regras de preço, na ordem da seção 13)
│   ├── PedidoCalculado.java   Violacoes.java   CotacaoPedido.java   RestauranteProximo.java   SecaoCardapio.java
│   ├── CancelamentoAutomaticoJob.java      (@Scheduled, RN17)
│   ├── ConfiguracaoNegocio.java            (registra as regras como beans, sem anotar as regras)
│   ├── ConfiguracaoAgendamento.java   RangoProperties.java
│   ├── comando                             (entrada dos serviços, sem nada de HTTP)
│   │   └── NovoRestaurante  NovoItemCardapio  NovoCliente  NovoEndereco  NovoCupom  SolicitacaoPedido  ItemSolicitado
│   ├── regras                              (Java puro)
│   │   ├── HorarioFuncionamento.java       (RN01)
│   │   ├── CalculadoraEntrega.java         (RN02, RN07: Haversine e taxa)   Coordenada.java
│   │   ├── PoliticaCupom.java              (RN11, RN12)
│   │   ├── MaquinaEstadosPedido.java       (RN15, RN16)   AcaoPedido.java
│   │   ├── ValidadorPedido.java            (RN03, RN04, RN06, RN14)
│   │   ├── PoliticaAvaliacao.java          (RN19, RN20)
│   │   └── Cotacao.java                    (record: subtotal, taxa, desconto, total; RN09)
│   └── excecao
│       ├── RecursoNaoEncontradoException.java   RecursoDuplicadoException.java (409)
│       ├── RegraNegocioException.java      (base das violações 422)
│       ├── ForaDoRaioException.java   RestauranteFechadoException.java
│       ├── PedidoMinimoException.java CupomInvalidoException.java   ItemIndisponivelException.java
│       ├── TransicaoInvalidaException.java (409)
│       └── Formatos.java                   (R$ e km no formato brasileiro, para as mensagens)
├── persistence
│   ├── RestauranteRepository.java   ItemCardapioRepository.java
│   ├── ClienteRepository.java       EnderecoRepository.java
│   ├── CupomRepository.java         UsoCupomRepository.java
│   └── PedidoRepository.java        AvaliacaoRepository.java
└── model
    ├── Restaurante.java  ItemCardapio.java  Cliente.java  Endereco.java
    ├── Cupom.java  UsoCupom.java  Pedido.java  ItemPedido.java
    ├── HistoricoStatus.java  Avaliacao.java
    ├── embutidos: Localizacao, CondicoesEntrega, Horario, ValoresPedido, PagamentoPedido
    └── enums: CategoriaRestaurante, StatusPedido, FormaPagamento, TipoCupom, AtorStatus

src/main/resources
├── application.yml   application-dev.yml   application-prod.yml
├── db/migration      V1__schema.sql
└── db/exemplo        V2__dados_exemplo.sql   (só no perfil dev)
```

> As regras de cálculo (`regras/*`) são classes Java puras, sem anotações do Spring nem acesso a banco. Os serviços buscam os dados nos repositórios, chamam as regras e gravam o resultado. É isso que permite testar as regras sem subir o contexto.

---

## 10. Modelo de dados

```mermaid
erDiagram
    RESTAURANTE ||--o{ ITEM_CARDAPIO : oferece
    RESTAURANTE ||--o{ PEDIDO : recebe
    CLIENTE ||--o{ ENDERECO : possui
    CLIENTE ||--o{ PEDIDO : faz
    PEDIDO ||--|{ ITEM_PEDIDO : contem
    PEDIDO ||--|{ HISTORICO_STATUS : registra
    PEDIDO ||--o| AVALIACAO : recebe
    CUPOM ||--o{ USO_CUPOM : "e usado em"
    CLIENTE ||--o{ USO_CUPOM : usa
    PEDIDO ||--o| USO_CUPOM : aplica

    RESTAURANTE {
        bigint id PK
        varchar nome
        varchar cnpj UK
        varchar categoria
        decimal latitude
        decimal longitude
        decimal raio_entrega_km
        decimal pedido_minimo
        decimal taxa_base
        decimal valor_por_km
        time abertura
        time fechamento
        boolean pausado
        decimal nota_media
        int total_avaliacoes
    }
    ITEM_CARDAPIO {
        bigint id PK
        bigint restaurante_id FK
        varchar nome
        varchar descricao
        varchar categoria
        decimal preco
        boolean disponivel
    }
    CLIENTE {
        bigint id PK
        varchar nome
        varchar email UK
        varchar telefone
    }
    ENDERECO {
        bigint id PK
        bigint cliente_id FK
        varchar apelido
        varchar logradouro
        varchar numero
        varchar bairro
        varchar cidade
        varchar cep
        decimal latitude
        decimal longitude
    }
    CUPOM {
        bigint id PK
        varchar codigo UK
        varchar tipo
        decimal valor
        decimal valor_maximo_desconto
        decimal pedido_minimo
        timestamp valido_ate
        int limite_usos
        int usos_realizados
        boolean ativo
        bigint versao
    }
    USO_CUPOM {
        bigint id PK
        bigint cupom_id FK
        bigint cliente_id FK
        bigint pedido_id FK
    }
    PEDIDO {
        bigint id PK
        bigint cliente_id FK
        bigint restaurante_id FK
        varchar status
        varchar endereco_entrega
        decimal distancia_km
        decimal subtotal
        decimal taxa_entrega
        decimal desconto
        decimal total
        varchar cupom_codigo
        varchar forma_pagamento
        decimal troco_para
        varchar motivo_cancelamento
        timestamp criado_em
        timestamp entregue_em
        bigint versao
    }
    ITEM_PEDIDO {
        bigint id PK
        bigint pedido_id FK
        bigint item_cardapio_id FK
        varchar nome
        decimal preco_unitario
        int quantidade
        varchar observacao
    }
    HISTORICO_STATUS {
        bigint id PK
        bigint pedido_id FK
        varchar status_anterior
        varchar status_novo
        varchar ator
        timestamp ocorrido_em
    }
    AVALIACAO {
        bigint id PK
        bigint pedido_id FK
        int nota
        varchar comentario
        timestamp criada_em
    }
```

**Restrições de banco** (reforçam as regras, mas não as substituem):

- `USO_CUPOM`: `UNIQUE (cupom_id, cliente_id)`, para RN11.
- `AVALIACAO`: `UNIQUE (pedido_id)`, para RN19.
- `ITEM_PEDIDO.quantidade`: `CHECK (quantidade BETWEEN 1 AND 20)`, para RN04.
- `PEDIDO.endereco_entrega` guarda o endereço como texto, copiado na criação. Se o cliente mudar o endereço depois, o pedido não muda (mesmo princípio de RN05).
- Colunas monetárias: `DECIMAL(10,2)`. Coordenadas: `DECIMAL(9,6)`.

---

## 11. Ciclo de vida do pedido

```mermaid
stateDiagram-v2
    [*] --> CRIADO: cliente cria
    CRIADO --> CONFIRMADO: restaurante confirma
    CRIADO --> CANCELADO: cliente cancela / restaurante recusa / sistema (10 min)
    CONFIRMADO --> EM_PREPARO: restaurante inicia preparo
    CONFIRMADO --> CANCELADO: cliente cancela
    EM_PREPARO --> SAIU_PARA_ENTREGA: restaurante despacha
    SAIU_PARA_ENTREGA --> ENTREGUE: restaurante confirma entrega
    ENTREGUE --> [*]
    CANCELADO --> [*]
```

| De | Para | Ação | Quem | Endpoint |
|---|---|---|---|---|
| — | `CRIADO` | Criar pedido | Cliente | `POST /pedidos` |
| `CRIADO` | `CONFIRMADO` | Confirmar | Restaurante | `POST /pedidos/{id}/confirmar` |
| `CRIADO` | `CANCELADO` | Recusar | Restaurante | `POST /pedidos/{id}/recusar` |
| `CRIADO`, `CONFIRMADO` | `CANCELADO` | Cancelar | Cliente | `POST /pedidos/{id}/cancelar` |
| `CRIADO` | `CANCELADO` | Expirar após 10 min | Sistema | job agendado |
| `CONFIRMADO` | `EM_PREPARO` | Iniciar preparo | Restaurante | `POST /pedidos/{id}/iniciar-preparo` |
| `EM_PREPARO` | `SAIU_PARA_ENTREGA` | Despachar | Restaurante | `POST /pedidos/{id}/despachar` |
| `SAIU_PARA_ENTREGA` | `ENTREGUE` | Confirmar entrega | Restaurante | `POST /pedidos/{id}/entregar` |

Qualquer combinação fora desta tabela gera `TransicaoInvalidaException`, que vira **409 Conflict**.

> As transições ficam numa única classe (`MaquinaEstadosPedido`), na camada de negócio. Os endpoints são ações (`/confirmar`, `/despachar`) e não um `PATCH status=...` genérico. Assim, a API não deixa o cliente pedir uma transição arbitrária.

---

## 12. API REST

### 12.1 Convenções

- **Base:** `/api/v1`
- **Formato:** JSON com chaves em `camelCase`.
- **Dinheiro:** número em reais com 2 casas, por exemplo `87.87`.
- **Datas:** ISO-8601 em UTC, por exemplo `2026-12-03T02:30:00Z`.
- **Erros:** *Problem Details* (RFC 9457), com `type`, `title`, `status`, `detail` e `instance`.
- **Documentação:** Swagger UI em `/swagger-ui.html`, com o OpenAPI em `/v3/api-docs`.
- **Paginação nas listas:** `?page=0&size=20`.

### 12.2 Endpoints

**Restaurantes e cardápio**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/restaurantes` | Cadastra restaurante | 201 | RF01 |
| GET | `/restaurantes?enderecoId={id}&categoria=&apenasAbertos=true` | Restaurantes que entregam no endereço, ordenados por distância | 200 | RF08 |
| GET | `/restaurantes/{id}` | Detalhe | 200 | — |
| POST | `/restaurantes/{id}/pausa` | Pausa a loja | 204 | RF02 |
| DELETE | `/restaurantes/{id}/pausa` | Retoma a loja | 204 | RF02 |
| POST | `/restaurantes/{id}/itens` | Cadastra item | 201 | RF03 |
| PUT | `/restaurantes/{id}/itens/{itemId}/disponibilidade` | `{"disponivel": false}` | 204 | RF04 |
| GET | `/restaurantes/{id}/cardapio` | Cardápio agrupado por categoria, só com itens disponíveis | 200 | RF05 |
| GET | `/restaurantes/{id}/pedidos?status=CRIADO` | Fila do restaurante | 200 | RF13 |

**Clientes**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/clientes` | Cadastra cliente | 201 | RF06 |
| POST | `/clientes/{id}/enderecos` | Cadastra endereço | 201 | RF07 |
| GET | `/clientes/{id}` | Detalhe (destino do `Location` do cadastro) | 200 | — |
| GET | `/clientes/{id}/enderecos` | Lista endereços | 200 | — |
| GET | `/clientes/{id}/pedidos` | Histórico de pedidos | 200 | RF12 |

**Pedidos**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/pedidos/cotacao` | Calcula os valores sem gravar | 200 | RF09 |
| POST | `/pedidos` | Cria pedido | 201 | RF10 |
| GET | `/pedidos/{id}` | Pedido com itens e histórico | 200 | RF11 |
| POST | `/pedidos/{id}/confirmar` | `CRIADO → CONFIRMADO` | 200 | RF14 |
| POST | `/pedidos/{id}/iniciar-preparo` | `CONFIRMADO → EM_PREPARO` | 200 | RF14 |
| POST | `/pedidos/{id}/despachar` | `EM_PREPARO → SAIU_PARA_ENTREGA` | 200 | RF14 |
| POST | `/pedidos/{id}/entregar` | `SAIU_PARA_ENTREGA → ENTREGUE` | 200 | RF14 |
| POST | `/pedidos/{id}/cancelar` | Cancelamento pelo cliente (`{"motivo": "..."}`) | 200 | RF15 |
| POST | `/pedidos/{id}/recusar` | Recusa pelo restaurante (`{"motivo": "..."}`) | 200 | RF15 |
| POST | `/pedidos/{id}/avaliacao` | `{"nota": 5, "comentario": "..."}` | 201 | RF17 |

**Cupons**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/cupons` | Cadastra cupom | 201 | RF16 |
| GET | `/cupons/{codigo}` | Consulta cupom | 200 | — |

### 12.3 Exemplo: criar pedido

A cliente Ana está no campus Coração Eucarístico da PUC Minas e pede no Brasa Burger, na Savassi, que fica a 6,33 km.

**Requisição**

```http
POST /api/v1/pedidos
Content-Type: application/json
```

```json
{
  "clienteId": 1,
  "restauranteId": 1,
  "enderecoId": 1,
  "itens": [
    { "itemId": 1, "quantidade": 2, "observacao": "sem cebola" },
    { "itemId": 3, "quantidade": 1 }
  ],
  "cupom": "BEMVINDO10",
  "pagamento": { "forma": "DINHEIRO", "trocoPara": 100.00 }
}
```

**Resposta: `201 Created`**, com `Location: /api/v1/pedidos/42`

```json
{
  "id": 42,
  "status": "CRIADO",
  "restaurante": { "id": 1, "nome": "Brasa Burger" },
  "enderecoEntrega": "Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte",
  "distanciaKm": 6.33,
  "itens": [
    { "itemId": 1, "nome": "Smash Duplo", "precoUnitario": 34.90, "quantidade": 2, "observacao": "sem cebola", "totalItem": 69.80 },
    { "itemId": 3, "nome": "Batata Rústica", "precoUnitario": 16.50, "quantidade": 1, "observacao": null, "totalItem": 16.50 }
  ],
  "valores": {
    "subtotal": 86.30,
    "taxaEntrega": 10.20,
    "desconto": 8.63,
    "total": 87.87
  },
  "cupom": "BEMVINDO10",
  "pagamento": { "forma": "DINHEIRO", "trocoPara": 100.00, "troco": 12.13 },
  "criadoEm": "2026-12-03T02:30:00Z",
  "historico": [
    { "de": null, "para": "CRIADO", "ator": "CLIENTE", "em": "2026-12-03T02:30:00Z" }
  ]
}
```

**Como os valores foram calculados**

| Passo | Regra | Conta | Resultado |
|---|---|---|---|
| Distância | RN02 | Haversine (-19,9385; -43,9343) → (-19,9228; -43,9925) | 6,3295 km ≤ raio de 7 km |
| Horário | RN01 | 23:30 em BH, horário 18:00 às 02:00 | aberto |
| Subtotal | RN05 | 2 × 34,90 + 1 × 16,50 | 86,30 |
| Pedido mínimo | RN06 | 86,30 ≥ 25,00 | ok |
| Taxa | RN07 | 5,00 + (6,3295 − 2,0) × 1,20 = 10,1954 | **10,20** |
| Desconto | RN12 | 10% de 86,30 = 8,63 (teto de 15,00) | **8,63** |
| Total | RN09 | 86,30 + 10,20 − 8,63 | **87,87** |
| Troco | RN14 | 100,00 − 87,87 | 12,13 |

### 12.4 Exemplo: cotação com frete grátis

```http
POST /api/v1/pedidos/cotacao
```

O corpo é igual ao do exemplo anterior, mas com `"cupom": "FRETEGRATIS"`. A resposta é `200 OK`. Na cotação, as regras que impediriam o pedido (restaurante fechado, fora do raio, pedido mínimo, cupom inválido, troco insuficiente) não geram erro: aparecem em `avisos`, e o cupom inválido não dá desconto. Ids inexistentes e itens inválidos continuam gerando 404 e 422.

```json
{
  "subtotal": 86.30,
  "taxaEntrega": 10.20,
  "desconto": 10.20,
  "total": 86.30,
  "distanciaKm": 6.33,
  "restauranteAberto": true,
  "avisos": []
}
```

### 12.5 Exemplo: endereço fora do raio (422)

O pedido é para o Sushi Kaze, cujo raio é de 5 km, com entrega no mesmo endereço da PUC.

```json
{
  "type": "/erros/fora-do-raio-de-entrega",
  "title": "Endereço fora do raio de entrega",
  "status": 422,
  "detail": "O restaurante Sushi Kaze entrega até 5,0 km e o endereço está a 6,6 km.",
  "instance": "/api/v1/pedidos"
}
```

### 12.6 Exemplo: transição inválida (409)

```http
POST /api/v1/pedidos/42/cancelar
```

O pedido 42 já está em `EM_PREPARO`.

```json
{
  "type": "/erros/transicao-invalida",
  "title": "Transição de status inválida",
  "status": 409,
  "detail": "Pedido 42 está em EM_PREPARO e não pode ser cancelado.",
  "instance": "/api/v1/pedidos/42/cancelar"
}
```

### 12.7 Exemplo: buscar restaurantes

```http
GET /api/v1/restaurantes?enderecoId=1&apenasAbertos=false
```

```json
{
  "content": [
    { "id": 1, "nome": "Brasa Burger", "categoria": "LANCHES", "distanciaKm": 6.33, "taxaEntrega": 10.20, "aberto": true, "notaMedia": 4.7 },
    { "id": 3, "nome": "Cantina Pampulha", "categoria": "ITALIANA", "distanciaKm": 7.65, "taxaEntrega": 10.78, "aberto": false, "notaMedia": 4.5 }
  ],
  "page": 0, "size": 20, "totalElements": 2
}
```

O Sushi Kaze, a 6,63 km com raio de 5 km, não aparece na lista.

---

## 13. Fluxo de criação de pedido pelas camadas

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant PC as PedidoController<br/>(apresentação)
    participant PS as PedidoService<br/>(negócio)
    participant R as Regras<br/>(negócio, Java puro)
    participant Repo as Repositórios<br/>(persistência)
    participant DB as Banco

    C->>PC: POST /api/v1/pedidos (JSON)
    PC->>PC: valida o DTO (@Valid)
    PC->>PS: criarPedido(comando)
    Note over PS: @Transactional
    PS->>Repo: buscar restaurante, endereço, itens, cupom
    Repo->>DB: SELECT
    DB-->>Repo: linhas
    Repo-->>PS: entidades
    PS->>R: HorarioFuncionamento.estaAberto(agora)
    PS->>R: CalculadoraEntrega.distancia() e taxa()
    PS->>R: PoliticaCupom.validar() e desconto()
    R-->>PS: Cotacao(subtotal, taxa, desconto, total)
    PS->>Repo: salvar Pedido, ItemPedido, HistoricoStatus, UsoCupom
    Repo->>DB: INSERT / UPDATE cupom (versão)
    PS-->>PC: Pedido
    PC->>PC: mapeia para PedidoResponse
    PC-->>C: 201 Created + Location
```

Se qualquer regra falhar, a exceção de negócio sobe até o `ApiExceptionHandler`, a transação é desfeita e nada é gravado, nem o uso do cupom.

---

## 14. Tratamento de erros

| Exceção (camada de negócio) | HTTP | `title` |
|---|---|---|
| `MethodArgumentNotValidException` (apresentação) | 400 | Requisição inválida |
| `RecursoNaoEncontradoException` | 404 | Recurso não encontrado |
| `TransicaoInvalidaException` | 409 | Transição de status inválida |
| `RecursoDuplicadoException` (CNPJ, e-mail ou código de cupom repetido) | 409 | Recurso já cadastrado |
| `ObjectOptimisticLockingFailureException` e `DataIntegrityViolationException` | 409 | Conflito de atualização, tente novamente |
| `RestauranteFechadoException` | 422 | Restaurante fechado |
| `ForaDoRaioException` | 422 | Endereço fora do raio de entrega |
| `PedidoMinimoException` | 422 | Pedido abaixo do mínimo |
| `ItemIndisponivelException` | 422 | Item indisponível |
| `CupomInvalidoException` | 422 | Cupom inválido (o `detail` diz qual condição falhou) |
| Outra `RegraNegocioException` (troco, motivo, avaliação, item de outro restaurante) | 422 | Regra de negócio violada |
| Qualquer outra | 500 | Erro interno (sem detalhes técnicos na resposta, com log completo no servidor) |

> **Por que 422 e não 400?** O 400 é para requisição mal formada, como um campo obrigatório ausente. O 422 é para uma requisição bem formada que viola uma regra de negócio. Essa separação mostra em que camada o erro nasceu: o 400 vem da apresentação e o 422 vem do negócio.

As exceções de negócio **não conhecem HTTP**. Quem decide o código de status é só o `ApiExceptionHandler`, na camada de apresentação.

---

## 15. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco OWASP | Como aparece no Rango | Tratamento |
|---|---|---|
| **Controle de acesso quebrado** (*Broken Access Control*) | No MVP não há autenticação: qualquer pessoa pode confirmar o pedido de qualquer restaurante | **Limitação conhecida e documentada.** Na evolução: Spring Security com JWT, papéis `CLIENTE`, `RESTAURANTE` e `ADMIN`, e verificação de que o pedido pertence a quem está chamando |
| **Design inseguro** (*Insecure Design*) | O cliente poderia tentar mandar o preço ou o total | O servidor calcula todos os valores (RN08) e os DTOs não têm esses campos |
| **Injeção** (*Injection*) | Filtros de busca | Spring Data com parâmetros e nenhuma consulta montada por concatenação de strings |
| **Atribuição em massa e exposição de dados** | Fazer o bind da requisição direto na entidade | DTOs de entrada e saída separados. Entidades JPA nunca saem da camada de negócio para a resposta |
| **Configuração incorreta** (*Security Misconfiguration*) | Console do H2, actuator e stack traces | `spring.h2.console.enabled=false` em `prod`, actuator expondo só `health` e `server.error.include-stacktrace=never` |
| **Falhas de log e monitoramento** | Mudanças de status sem rastro | Histórico de status (RN18) e logs estruturados com o id do pedido, sem telefone nem endereço (LGPD) |

---

## 16. Estratégia de testes

### 16.1 Pirâmide

| Nível | Ferramenta | Alvo | Sobe o Spring? |
|---|---|---|---|
| Unitário | JUnit 5 e AssertJ | `regras/*` (cálculos e estados) | Não |
| Unitário com mocks | Mockito | `*Service` | Não |
| Fatia web | `@WebMvcTest` | Controllers, validação, mapeamento de erros | Só a web |
| Fatia de dados | `@DataJpaTest` | Consultas e restrições do banco | Só o JPA |
| Integração | `@SpringBootTest` com MockMvc | Fluxo completo com H2 | Sim |
| Arquitetura | ArchUnit | Regras de dependência entre camadas | Não |

### 16.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Horário 18:00 às 02:00, agora 01:59 | aberto |
| T02 | Horário 18:00 às 02:00, agora 02:00 | fechado |
| T03 | Restaurante pausado dentro do horário | fechado |
| T04 | Distância exatamente igual ao raio | aceito |
| T05 | Distância de 1,5 km | taxa = taxa base |
| T06 | Distância de 6,3295 km (Brasa Burger → PUC, sem arredondar), base 5,00, R$ 1,20/km | taxa 10,20 |
| T07 | Cupom de 10% sobre subtotal de 200,00 com teto de 15,00 | desconto 15,00 |
| T08 | Cupom de valor fixo de 30,00 sobre subtotal de 20,00 | desconto 20,00 |
| T09 | Cupom já usado pelo mesmo cliente | 422, cupom inválido |
| T10 | Cupom com `usosRealizados == limiteUsos` | 422 |
| T11 | Subtotal abaixo do pedido mínimo | 422 |
| T12 | Item de outro restaurante no pedido | 422 |
| T13 | Item esgotado | 422 |
| T14 | `trocoPara` menor que o total | 422 |
| T15 | Requisição com `"total": 1.00` | valor ignorado e total recalculado |
| T16 | Cliente cancela em `EM_PREPARO` | 409 |
| T17 | Restaurante recusa em `CONFIRMADO` | 409 |
| T18 | Cancelar pedido com cupom | uso apagado e `usosRealizados − 1` |
| T19 | Pedido em `CRIADO` há 11 minutos e o job roda | `CANCELADO` com ator `SISTEMA` |
| T20 | Avaliar pedido que ainda não foi entregue | 422 |
| T21 | Avaliar o mesmo pedido duas vezes | 422 |
| T22 | Nota média 4,5 com 2 avaliações, nova nota 3 | 4,0 |
| T23 | Controller importa um repositório | ArchUnit falha |
| T24 | Fluxo completo: criar, confirmar, preparar, despachar, entregar, avaliar | 200/201 em cada passo |

### 16.3 Regra de arquitetura

Os pacotes ficam qualificados com `br.pucminas.rango`: o padrão `..persistence..` sozinho também casaria com `jakarta.persistence`, que toda entidade importa. Além das três regras abaixo, o teste verifica que o modelo não depende de nenhuma camada e que nenhum controller devolve uma entidade. O T23 roda sempre: `ViolacaoDeCamadaTest` avalia a regra contra um controller de teste que importa um repositório e espera a violação.

```java
@AnalyzeClasses(packages = "br.pucminas.rango", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaCamadasTest {

    @ArchTest
    static final ArchRule camadasFechadas = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Apresentacao").definedBy("br.pucminas.rango.presentation..")
            .layer("Negocio").definedBy("br.pucminas.rango.business..")
            .layer("Persistencia").definedBy("br.pucminas.rango.persistence..")
            .whereLayer("Apresentacao").mayNotBeAccessedByAnyLayer()
            .whereLayer("Negocio").mayOnlyBeAccessedByLayers("Apresentacao")
            .whereLayer("Persistencia").mayOnlyBeAccessedByLayers("Negocio");

    @ArchTest
    static final ArchRule negocioNaoConheceHttp = noClasses()
            .that().resideInAPackage("br.pucminas.rango.business..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.http..", "br.pucminas.rango.presentation..");

    @ArchTest
    static final ArchRule regrasSaoJavaPuro = noClasses()
            .that().resideInAPackage("br.pucminas.rango.business.regras..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "br.pucminas.rango.persistence..");
}
```

---

## 17. Stack e configuração

| Item | Escolha |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.5.x (Web, Data JPA, Validation, Actuator) |
| Build | Maven 3.9+ |
| Banco | H2 em memória (perfil `dev`) e PostgreSQL 16 (perfil `prod`) |
| Migrações | Flyway |
| Documentação da API | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, AssertJ, Spring Test, ArchUnit, JaCoCo (mínimo de 80% de linhas no negócio) |

**`application.yml`**

```yaml
spring:
  application.name: rango
  profiles.default: dev
  jpa:
    open-in-view: false
    hibernate.ddl-auto: validate
  flyway.enabled: true
  data.web.pageable.max-page-size: 100
  web:
    locale: pt_BR            # mensagens de validação sempre em português
    locale-resolver: fixed

server:
  error:
    include-stacktrace: never
    include-message: never

management.endpoints.web.exposure.include: health

rango:
  fuso-horario: America/Sao_Paulo
  agendamento:
    habilitado: true
    intervalo: PT1M
  pedido:
    minutos-para-confirmacao: 10
    distancia-isenta-km: 2.0
    dias-para-avaliar: 7
```

**`application-prod.yml`**

```yaml
spring:
  datasource:
    url: ${DATABASE_URL}
    username: ${DATABASE_USER}
    password: ${DATABASE_PASSWORD}
  h2.console.enabled: false
```

O perfil `dev` usa H2 em memória (modo PostgreSQL), liga o console do H2 e inclui `classpath:db/exemplo` nas migrações. O perfil `test`, usado pelos testes, dá a cada contexto um banco próprio e desliga o agendador.

`open-in-view: false` obriga a camada de negócio a carregar tudo o que a apresentação vai precisar dentro da transação. Assim nenhuma consulta escapa para a camada de apresentação.

---

## 18. Dados de exemplo

Carregados por `db/exemplo/V2__dados_exemplo.sql`, que só entra no perfil `dev`: o perfil `prod` aplica apenas o esquema. Os restaurantes são fictícios, com coordenadas aproximadas em Belo Horizonte. As notas iniciais são 4,7 (Brasa Burger, 120 avaliações), 4,8 (Sushi Kaze, 85) e 4,5 (Cantina Pampulha, 64).

**Restaurantes**

| id | Nome | Bairro | Lat, Long | Raio | Mínimo | Base | R$/km | Horário |
|---|---|---|---|---|---|---|---|---|
| 1 | Brasa Burger | Savassi | -19.9385, -43.9343 | 7 km | 25,00 | 5,00 | 1,20 | 18:00–02:00 |
| 2 | Sushi Kaze | Funcionários | -19.9330, -43.9300 | 5 km | 60,00 | 6,90 | 1,50 | 11:30–23:00 |
| 3 | Cantina Pampulha | Pampulha | -19.8580, -43.9680 | 10 km | 40,00 | 4,00 | 1,20 | 11:00–15:00 |

**Cardápio (resumo)**

| id | Restaurante | Item | Categoria | Preço | Disponível |
|---|---|---|---|---|---|
| 1 | Brasa Burger | Smash Duplo | Burgers | 34,90 | sim |
| 2 | Brasa Burger | Smash Simples | Burgers | 26,90 | sim |
| 3 | Brasa Burger | Batata Rústica | Acompanhamentos | 16,50 | sim |
| 4 | Brasa Burger | Milkshake de Doce de Leite | Bebidas | 19,90 | não |
| 5 | Sushi Kaze | Combo 20 peças | Combinados | 79,90 | sim |
| 6 | Sushi Kaze | Temaki Salmão | Temakis | 32,00 | sim |
| 7 | Cantina Pampulha | Lasanha à Bolonhesa | Massas | 52,00 | sim |
| 8 | Cantina Pampulha | Nhoque ao Sugo | Massas | 44,00 | sim |

**Cliente e endereços**

| id | Cliente | Endereço | Lat, Long |
|---|---|---|---|
| 1 | Ana Souza (`ana.souza@exemplo.com`) | Av. Dom José Gaspar, 500 – Coração Eucarístico (PUC Minas) | -19.9228, -43.9925 |
| 2 | Ana Souza | Praça Sete – Centro | -19.9191, -43.9386 |

**Cupons**

| Código | Tipo | Valor | Teto | Mínimo | Limite | Validade |
|---|---|---|---|---|---|---|
| `BEMVINDO10` | PERCENTUAL | 10% | 15,00 | 30,00 | 1.000 | 2027-12-31 |
| `FRETEGRATIS` | FRETE_GRATIS | — | — | 50,00 | 500 | 2027-06-30 |
| `DESCONTO5` | VALOR_FIXO | 5,00 | — | 20,00 | 200 | 2027-03-31 |

**Distâncias para conferência (Haversine)**

| Restaurante → Endereço | Distância | Dentro do raio? | Taxa |
|---|---|---|---|
| Brasa Burger → PUC | 6,33 km | sim (7 km) | 10,20 |
| Brasa Burger → Praça Sete | 2,20 km | sim | 5,24 |
| Sushi Kaze → PUC | 6,63 km | **não** (5 km) | — |
| Sushi Kaze → Praça Sete | 1,79 km | sim | 6,90 |
| Cantina Pampulha → PUC | 7,65 km | sim (10 km) | 10,78 |
| Cantina Pampulha → Praça Sete | 7,46 km | sim | 10,55 |

---

## 19. Como rodar

Pré-requisito: Java 21. O Maven vem pelo wrapper (`./mvnw`, ou `mvnw.cmd` no Windows), que baixa a versão 3.9.9 na primeira execução.

```bash
# testes (unitários, fatias, integração e arquitetura) e cobertura mínima do negócio
./mvnw verify

# subir em http://localhost:8080 (perfil dev, H2 em memória e dados de exemplo)
./mvnw spring-boot:run

# subir contra o PostgreSQL
DATABASE_URL=jdbc:postgresql://localhost:5432/rango DATABASE_USER=rango DATABASE_PASSWORD=... \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

- Documentação interativa: http://localhost:8080/swagger-ui.html
- Saúde: http://localhost:8080/actuator/health
- Console do H2 (só no `dev`): http://localhost:8080/h2-console, com a URL `jdbc:h2:mem:rango` e usuário `sa`
- Relatório de cobertura, depois do `verify`: `target/site/jacoco/index.html`
- O CI (`.github/workflows/rango-camadas.yml`) roda o `verify` a cada mudança nesta pasta

**Roteiro de teste rápido**

```bash
# 1. restaurantes que entregam na PUC
curl "localhost:8080/api/v1/restaurantes?enderecoId=1&apenasAbertos=false"

# 2. cotação
curl -X POST localhost:8080/api/v1/pedidos/cotacao -H "Content-Type: application/json" \
  -d '{"clienteId":1,"restauranteId":1,"enderecoId":1,"itens":[{"itemId":1,"quantidade":2},{"itemId":3,"quantidade":1}],"cupom":"BEMVINDO10","pagamento":{"forma":"PIX"}}'

# 3. criar pedido (mesmo corpo) e seguir o ciclo
curl -X POST localhost:8080/api/v1/pedidos -H "Content-Type: application/json" -d '...'
curl -X POST localhost:8080/api/v1/pedidos/1/confirmar
curl -X POST localhost:8080/api/v1/pedidos/1/iniciar-preparo
curl -X POST localhost:8080/api/v1/pedidos/1/despachar
curl -X POST localhost:8080/api/v1/pedidos/1/entregar
curl -X POST localhost:8080/api/v1/pedidos/1/avaliacao -H "Content-Type: application/json" \
  -d '{"nota":5,"comentario":"Chegou quente!"}'

# 4. histórico de status e nota atualizada
curl localhost:8080/api/v1/pedidos/1
curl localhost:8080/api/v1/restaurantes/1
```

> O Brasa Burger abre das 18:00 às 02:00. Fora desse horário, a criação do pedido retorna 422 (restaurante fechado). Para testar em outro horário, use a Cantina Pampulha, que abre das 11:00 às 15:00, ou ajuste o horário nos dados de exemplo.

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando | Status |
|---|---|---|---|
| 1 | Projeto Maven, perfis `dev` e `prod`, Flyway, `V1__schema.sql` | `mvn verify` passa com o contexto subindo | Concluída (`RangoApplicationTest`) |
| 2 | Pacote `model`: entidades e enums | `@DataJpaTest` grava e lê cada entidade | Concluída (`ModeloPersistenciaTest`) |
| 3 | Pacote `persistence`: repositórios e consultas | Consulta de fila por restaurante e status testada | Concluída (`ConsultasPersistenciaTest`) |
| 4 | `business.regras`: `HorarioFuncionamento`, `CalculadoraEntrega`, `PoliticaCupom`, `MaquinaEstadosPedido` | T01–T10, T16 e T17 verdes, sem Spring | Concluída, com `ValidadorPedido` e `Cotacao` (T11–T14) |
| 5 | Serviços: restaurante, cliente, cupom, pedido e avaliação | Testes com Mockito verdes, T18 e T22 | Concluída, com `PoliticaAvaliacao` (T20–T22) |
| 6 | Apresentação: DTOs, controllers, `ApiExceptionHandler` | `@WebMvcTest` cobrindo 400, 404, 409 e 422 | Concluída (T15 incluído) |
| 7 | `ArquiteturaCamadasTest` | T23 falha de propósito e volta a passar | Concluída: a violação foi injetada num controller real, quebrou o build e foi revertida; o T23 roda sempre em `ViolacaoDeCamadaTest` |
| 8 | Job de cancelamento automático | T19 verde | Concluída (`CancelamentoAutomaticoJobTest`) |
| 9 | `V2__dados_exemplo.sql` e teste de integração ponta a ponta | T24 verde | Concluída (`FluxoCompletoIntegracaoTest`, que também cobre 12.3 a 12.7) |
| 10 | springdoc e revisão deste README | Swagger lista todos os endpoints | Concluída (`DocumentacaoApiTest`), com cobertura no build e CI |

---

## 21. Evolução nas próximas unidades

O mesmo domínio vai ser reaproveitado ao longo do módulo, para comparar os estilos sobre um problema conhecido.

| Unidade / estilo | Como o Rango evolui |
|---|---|
| **U1: pipelines** (*pipes and filters*) | Importação do cardápio por CSV: ler, validar, normalizar preços, detectar duplicados, gravar. Cada etapa é um filtro independente |
| **U1: microkernel** | Núcleo de pedidos com plugins de **formas de pagamento** e de **tipos de cupom**. Um novo tipo, como "leve 3 pague 2", entra sem mudar o núcleo |
| **U1: baseado em serviços** | Separar em serviços grandes (Catálogo, Pedidos, Clientes) que ainda compartilham o banco |
| **U1: baseado em eventos** | `PedidoCriado`, `PedidoConfirmado` e `PedidoEntregue` disparam notificações e atualizam a nota sem acoplar os serviços |
| **U1: baseado em espaços** | Picos de demanda (almoço, promoções relâmpago): cardápio e restaurantes num grid de dados em memória |
| **U1: orquestração de serviços** | Um orquestrador conduz o pedido: reserva o cupom, autoriza o pagamento e notifica o restaurante, com compensação em caso de falha |
| **U2: MVC e MVVM** | Separar o painel do restaurante (visão) da API |
| **U2: DDD** | `Pedido` como raiz de agregado, `Dinheiro` e `Distancia` como *value objects*, contextos delimitados Catálogo, Pedidos, Pagamentos e Entregas |
| **U2: Arquitetura limpa** | Inverter a dependência da persistência (portas e adaptadores). As regras de `business.regras` já estão quase prontas para virar casos de uso |
| **U3: APIs** | REST v1 (já existe), **GraphQL** para o cardápio (o app pede só os campos que mostra), **WebSocket** para o status em tempo real e **gRPC** entre serviços |
| **U4: microsserviços** | Serviços de Pedidos, Catálogo, Pagamentos e Entregas, cada um com seu banco. Kubernetes e observabilidade com ferramentas do ecossistema CNCF |
| **U4: IA na arquitetura** | Gerar e revisar ADRs (como a ADR-001 acima) e POCs com apoio de IA |

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Camada fechada | Camada que não pode ser pulada: a requisição passa obrigatoriamente por ela |
| Camada aberta | Camada que pode ser pulada. Não é usada no Rango |
| Sinkhole | Requisição que atravessa as camadas sem lógica em nenhuma delas |
| Cotação | Cálculo dos valores do pedido sem gravar nada |
| Haversine | Fórmula da distância entre dois pontos na superfície de uma esfera, a partir de latitude e longitude |
| Raio de entrega | Distância máxima, em linha reta, que o restaurante atende |
| Bloqueio otimista | Controle de concorrência por número de versão, sem trancar o registro |
| ADR | *Architecture Decision Record*, o registro curto de uma decisão de arquitetura, do contexto e das consequências |
| Problem Details | Formato padrão de erro em APIs HTTP (RFC 9457) |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso), capítulos 1, 4, 5, 6, 7 e 8.
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1 (atributos de qualidade e cenários).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo em camadas, camadas abertas e fechadas, anti-padrão sinkhole e os demais estilos da Unidade 1).
- GORTON, I. *Foundations of Scalable Systems*, capítulo 1.
- MARTIN, R. *Clean Architecture* (Unidade 2).
- EVANS, E. *Domain-Driven Design* (Unidade 2).
- GOUGH, J.; BRYANT, D.; AUBURN, M. *Mastering API Architecture* (Unidade 3).
- MASSE, M. *REST API Design Rulebook* (Unidade 3).
- NEWMAN, S. *Building Microservices* (Unidade 4).

**Normas e guias**

- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- OWASP Top Ten (bibliografia do Módulo 01): https://owasp.org/www-project-top-ten/
- ArchUnit, guia do usuário: https://www.archunit.org/userguide/html/000_Index.html

---

## 24. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher um caminho.

| Tema | Decisão | Motivo |
|---|---|---|
| Entrada dos serviços | Os controllers convertem os DTOs em registros de `business.comando` (`SolicitacaoPedido`, `NovoRestaurante`...) | A camada de negócio não pode conhecer os DTOs da apresentação |
| Cotação | As violações de regra viram `avisos` em vez de erro. A criação usa o mesmo cálculo (`CotadorPedido`) e recusa a primeira violação, na ordem horário, raio, mínimo, cupom e troco | A cotação existe para mostrar ao cliente o que impede o pedido. Um cálculo só para as duas operações evita divergência |
| Regras como beans | As classes de `regras` não têm anotação. `ConfiguracaoNegocio` cria os beans com os parâmetros do `application.yml` | Mantém as regras em Java puro (verificado pelo ArchUnit) |
| Relógio | Um `Clock` injetado em tudo o que depende de data e hora | Horário de funcionamento, validade de cupom, prazo de avaliação e expiração ficam testáveis |
| Distância e taxa | A distância vai para o pedido e para a resposta com 2 casas, mas a taxa usa o valor sem arredondar (6,3295 km dá 10,20; 6,329 daria 10,19) | Segue a RN07. O exemplo da seção 12.3 foi corrigido para mostrar a distância completa |
| Dados de exemplo | `V2` fica em `db/exemplo` e só o perfil `dev` a inclui | Evita levar restaurantes e cupons fictícios para produção |
| Duplicidade | CNPJ, e-mail e código de cupom repetidos geram 409 (`RecursoDuplicadoException`). Violação de restrição única no banco também vira 409 | É conflito com o estado atual, não regra de negócio |
| Código do cupom | Guardado e buscado em maiúsculas | O cliente digita `bemvindo10` ou `BEMVINDO10` |
| Horário igual | Abertura igual ao fechamento significa aberto o dia todo | Caso não coberto pela RN01 |
| Troco | `trocoPara` só é guardado quando a forma é `DINHEIRO` | Não faz sentido em PIX ou cartão |
| Coleções do pedido | Itens e histórico são `Set` ordenados por id, carregados com `@EntityGraph` numa consulta só | Com `open-in-view: false`, tudo o que a resposta usa precisa vir dentro da transação |
| Testes | Perfil `test` com um banco H2 por contexto, sem dados de exemplo e sem agendador | Testes que gravam dados não interferem uns nos outros |
| Mensagens | Validação com locale fixo `pt_BR` | As mensagens de 400 não dependem do idioma da JVM |
