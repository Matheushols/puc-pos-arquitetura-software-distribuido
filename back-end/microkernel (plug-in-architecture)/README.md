# Despacha: cotação e envio de frete multi-transportadora (backend em microkernel)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 1 – Estilo baseado em microkernel**
> Terceiro backend da série do curso. O domínio segue as plataformas de frete para lojas online que já existem no mercado, como Melhor Envio e Frenet: a loja informa o pacote e o CEP, e a plataforma devolve as opções de várias transportadoras de uma vez. O nome "Despacha", a loja e as três transportadoras deste documento são fictícios.

**Status:** implementado. As dez etapas do [plano](#20-plano-de-implementação) estão concluídas, com 125 testes verdes, os casos T01 a T28 cobertos, as regras da seção 8.1 verificadas pelo Maven e pelo ArchUnit e 95,7% das linhas do núcleo cobertas. Para rodar, veja [Como rodar](#24-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#25-decisões-de-implementação).

---

## English

**Despacha** is a shipping platform for online stores. It asks several carriers for quotes at the same time, applies the store's own rules, such as free shipping above a certain amount, and creates the shipment with a tracking code and label. Each carrier is a plug-in, so adding one does not change the core.

**Tech stack:** Java 21, Spring Boot 3.5, Maven multi-module, Java `ServiceLoader`, PostgreSQL, H2, Flyway, ArchUnit.

### Highlights

- **Framework-free core:** the quoting rules are plain Java, with a versioned contract for plug-ins.
- **Parallel quotes** on virtual threads, with a time limit and a circuit breaker for each plug-in, so a slow carrier does not block the checkout.
- **Shared contract tests** that every new carrier plug-in must pass.
- **125 automated tests,** covering 95.7% of the core's lines.

The carriers are fictional and calculate prices locally.

### How to run

Requires JDK 21.

```bash
./mvnw verify                                  # all tests
./mvnw install -DskipTests
./mvnw -pl despacha-app spring-boot:run        # http://localhost:8080, with sample data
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
7. [Arquitetura microkernel](#7-arquitetura-microkernel)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [O contrato do plugin](#9-o-contrato-do-plugin)
10. [Os plugins do MVP](#10-os-plugins-do-mvp)
11. [ADR-003: adotar microkernel com plugins por transportadora](#11-adr-003-adotar-microkernel-com-plugins-por-transportadora)
12. [Estrutura de módulos e pacotes](#12-estrutura-de-módulos-e-pacotes)
13. [Ciclos de vida](#13-ciclos-de-vida)
14. [API REST](#14-api-rest)
15. [Exemplo completo: duas cotações e um envio](#15-exemplo-completo-duas-cotações-e-um-envio)
16. [Tratamento de erros](#16-tratamento-de-erros)
17. [Segurança](#17-segurança)
18. [Estratégia de testes](#18-estratégia-de-testes)
19. [Stack e configuração](#19-stack-e-configuração)
20. [Plano de implementação](#20-plano-de-implementação)
21. [Evolução nas próximas unidades](#21-evolução-nas-próximas-unidades)
22. [Glossário](#22-glossário)
23. [Referências](#23-referências)
24. [Como rodar](#24-como-rodar)
25. [Decisões de implementação](#25-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Uma loja online pequena envia por várias transportadoras, porque nenhuma é a mais barata e a mais rápida para todo destino. Cada transportadora tem a sua tabela de preço, os seus prazos, os seus limites de peso e tamanho, as suas regiões atendidas e o seu jeito de gerar etiqueta. Sem um sistema, alguém consulta uma por uma a cada venda. E o cliente, no checkout, vê uma única opção de frete, que muitas vezes não é a melhor.

### 1.2 Proposta

O **Despacha** recebe o pacote, o CEP de destino e o valor do pedido, consulta **todas as transportadoras ativas da loja ao mesmo tempo** e devolve as opções ordenadas, já com as regras da loja aplicadas (por exemplo, frete grátis acima de um valor). Quando o cliente escolhe uma opção, o Despacha cria o envio na transportadora e devolve o código de rastreio e a etiqueta.

Cada transportadora é um **plugin**. Entrar uma transportadora nova, mudar a tabela de uma delas ou tirar outra do ar não exige mudar o núcleo.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de frete | No Despacha (MVP) |
|---|---|
| Cotação simultânea em várias transportadoras | Sim |
| Peso cubado (volume convertido em peso) | Sim |
| Transportadoras ligadas e desligadas por loja | Sim |
| Regra de frete grátis por valor mínimo | Sim |
| Destaque da opção mais barata e da mais rápida | Sim |
| Retirada em ponto parceiro | Sim (um dos plugins) |
| Uma transportadora fora do ar não derruba o checkout | Sim |
| Geração de etiqueta e código de rastreio | Sim, simulados pelos plugins |
| Integração real com APIs de transportadoras | Não: os três plugins calculam localmente |
| Vários volumes por pedido, seguro, coleta agendada | Não |
| Rastreamento contínuo do envio | Não (ver [seção 21](#21-evolução-nas-próximas-unidades)) |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Lojista** | Cadastra a loja, ativa e configura transportadoras, define regras de frete, cria envios |
| **Checkout da loja** (sistema cliente) | Pede cotações para mostrar ao comprador |
| **Administrador da plataforma** | Instala e atualiza plugins, mantém a tabela de faixas de CEP |
| **Plugin de transportadora** | Responde cotações, cria e cancela envios |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Núcleo de cotação: validação do pacote, peso cubado, resolução de CEP, chamada paralela aos plugins, isolamento de falhas, ordenação e regras da loja
- Registro de plugins: descoberta, verificação de compatibilidade do contrato, ativação por loja e validação da configuração
- Três plugins de transportadoras fictícias, cada um com uma lógica de preço diferente
- Criação e cancelamento de envios a partir de uma cotação válida
- Histórico das cotações, com o resultado de cada plugin

### 3.2 Fora do escopo

| Item | Por quê | Quando entra |
|---|---|---|
| Autenticação e chaves de API por loja | Mantém o foco no estilo | Evolução de segurança |
| Instalar plugin sem reiniciar a aplicação | Exige isolamento de classloader (OSGi ou similar) | Evolução do microkernel |
| APIs reais de transportadoras | Credenciais e contratos comerciais | Plugin novo, sem mudar o núcleo |
| Rastreamento contínuo | Pede eventos ou consulta periódica | Unidade 1, estilo baseado em eventos |
| Vários volumes, seguro e coleta | Aumenta o contrato do plugin | Versão 2 do contrato |

---

## 4. Requisitos funcionais

Prioridade: **M** = obrigatório (*must*), **S** = desejável (*should*).

| ID | Requisito | Prioridade |
|---|---|---|
| RF01 | Cadastrar loja com CEP de origem | M |
| RF02 | Listar os plugins instalados, com versão e esquema de configuração | M |
| RF03 | Ativar um plugin para uma loja, com configuração validada pelo próprio plugin | M |
| RF04 | Desativar um plugin para uma loja | M |
| RF05 | Cadastrar e alterar a regra de frete grátis da loja | M |
| RF06 | Cotar frete: pacote, CEP de destino e valor do pedido | M |
| RF07 | Consultar uma cotação com as opções e o resultado de cada plugin | M |
| RF08 | Criar envio a partir de uma opção de uma cotação válida | M |
| RF09 | Consultar e cancelar um envio | M |
| RF10 | Consultar a saúde dos plugins (disponível ou suspenso pelo disjuntor) | S |

---

## 5. Regras de negócio

As regras **RN01 a RN17 são do núcleo** e valem para todas as transportadoras. As regras de preço e de atendimento de cada transportadora ficam **dentro do plugin** dela ([seção 10](#10-os-plugins-do-mvp)). Essa separação é o coração do estilo.

### Pacote

- **RN01: limites gerais.** Peso real maior que 0 e até 30 kg. Cada lado entre 1 e 100 cm. Valor do pedido maior que zero. Fora disso, a cotação é recusada antes de chamar qualquer plugin (422).
- **RN02: peso cubado.** `pesoCubado = comprimento × largura × altura / 6000` (cm³ por kg, o fator usado no transporte rodoviário).
- **RN03: peso taxado.** `pesoTaxado = max(pesoReal, pesoCubado)`, arredondado **para cima** para o próximo múltiplo de 0,5 kg. É o peso que os plugins usam para preço e limites.

### CEP

- **RN04: CEP válido.** 8 dígitos. O núcleo resolve o CEP de origem e o de destino pela tabela de faixas de CEP e entrega ao plugin um **destino resolvido**: UF, cidade, se é capital e as coordenadas da cidade. CEP sem faixa conhecida gera 422.
- **RN05: plugins não resolvem CEP.** Todos recebem o mesmo destino resolvido. Isso evita que cada transportadora tenha a sua própria versão de onde fica um CEP.

### Chamada aos plugins

- **RN06: só os ativos.** O núcleo chama apenas os plugins ativos para a loja e que não estejam suspensos pelo disjuntor (RN10).
- **RN07: em paralelo.** Os plugins são chamados ao mesmo tempo, cada um na sua thread virtual. O tempo da cotação é o do plugin mais lento, não a soma.
- **RN08: tempo limite.** Cada plugin tem até 2 segundos. Depois disso, o resultado dele é registrado como `TEMPO_ESGOTADO` e a cotação segue sem ele.
- **RN09: falha isolada.** Se um plugin lançar exceção, o resultado é `FALHOU` e a cotação segue com os outros. A resposta traz um aviso, sem detalhes técnicos.
- **RN10: disjuntor.** Depois de 5 falhas ou tempos esgotados seguidos, o plugin fica **suspenso por 60 segundos** e não é chamado. Depois disso, a próxima chamada testa se ele voltou.
- **RN11: dados imutáveis.** O plugin recebe o pedido de cotação como objeto imutável e não tem acesso ao banco, à loja nem aos outros plugins.

### Resultado

- **RN12: opções válidas.** O núcleo descarta, com registro, qualquer opção de plugin com preço negativo ou prazo menor que 1 dia útil. Isso protege o checkout de um plugin com defeito.
- **RN13: frete grátis.** A regra da loja tem `valorMinimo` e `modalidade` (`QUALQUER` ou `DOMICILIO`). Se o valor do pedido for maior ou igual ao mínimo, **a opção mais barata da modalidade permitida** passa a custar 0,00. O preço original fica guardado.
- **RN14: ordenação.** As opções saem ordenadas por preço final, depois por prazo e depois pelo nome da transportadora.
- **RN15: destaques.** A opção de menor preço final recebe a etiqueta `MAIS_BARATA` e a de menor prazo, `MAIS_RAPIDA`. Em caso de empate, vale a primeira da ordenação. Uma opção pode ter as duas etiquetas.
- **RN16: nenhuma opção.** Se nenhum plugin atender, a resposta é 422 com o motivo de cada plugin.

### Envio

- **RN17: cotação congelada.** Uma cotação vale 30 minutos. O envio só pode ser criado a partir de uma opção de uma cotação válida, e o preço cobrado é o da cotação, mesmo que a tabela da transportadora mude depois. O plugin que criou a opção é quem cria o envio. Uma cotação gera no máximo um envio.

### Plugins

- **RN18: compatibilidade.** Cada plugin declara a versão do contrato que implementa. O núcleo carrega só plugins com a **mesma versão maior** do contrato (hoje, 1.x). Os outros são ignorados na inicialização, com registro no log.
- **RN19: configuração validada pelo plugin.** Ao ativar um plugin para uma loja, o núcleo passa a configuração ao próprio plugin para validar. Configuração inválida impede a ativação (422) com a mensagem do plugin.
- **RN20: identificador único.** Dois plugins com o mesmo identificador impedem a aplicação de subir. É melhor falhar na inicialização do que cotar com o plugin errado.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Extensibilidade: transportadora nova**

| Parte | Valor |
|---|---|
| Fonte | Equipe de desenvolvimento |
| Estímulo | Adicionar uma quarta transportadora |
| Artefato | Sistema |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Um módulo de plugin novo é criado e incluído no build. O núcleo, a API e os outros plugins não mudam |
| Medida | Zero linhas alteradas fora do módulo novo |

**Disponibilidade: transportadora fora do ar**

| Parte | Valor |
|---|---|
| Fonte | Plugin de transportadora |
| Estímulo | Para de responder |
| Artefato | Núcleo de cotação |
| Ambiente | Operação normal, com o checkout pedindo cotações |
| Resposta | A cotação sai com as outras transportadoras e um aviso. Depois de 5 falhas, o disjuntor suspende o plugin |
| Medida | Nenhuma cotação passa de 2,5 segundos e nenhuma cotação falha por causa de um único plugin |

**Desempenho: cotação no checkout**

| Parte | Valor |
|---|---|
| Fonte | Checkout da loja |
| Estímulo | `POST /cotacoes` com 3 plugins ativos |
| Artefato | Sistema |
| Ambiente | Operação normal |
| Resposta | Opções ordenadas e com regras aplicadas |
| Medida | p95 abaixo de 300 ms com plugins de cálculo local |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Testabilidade | Cada plugin é testado sozinho, só com o contrato. O núcleo é testado com plugins falsos (que demoram, falham ou devolvem valores inválidos) |
| Conformidade arquitetural | Um plugin que depender do núcleo, de outro plugin ou do Spring quebra o build |
| Correção | Dinheiro em `BigDecimal` com 2 casas e pesos em `BigDecimal` com 2 casas |
| Observabilidade | Cada cotação guarda o resultado e o tempo de cada plugin |

---

## 7. Arquitetura microkernel

### 7.1 O estilo

No estilo **microkernel**, também chamado de arquitetura de plugins, o sistema tem duas partes:

- **Núcleo** (*core system*): a funcionalidade mínima e estável, que não muda quando uma variação aparece.
- **Componentes de plugin** (*plug-in components*): módulos independentes com o que varia. Cada plugin estende o núcleo por um **contrato** e não conhece os outros plugins.

O núcleo encontra os plugins por um **registro** e conversa com eles só pelo contrato. Exemplos conhecidos são os navegadores com extensões, o VS Code e o Eclipse. Richards e Ford dão o exemplo de um sistema de sinistros de seguro, em que as regras de cada estado americano são plugins.

### 7.2 O que é núcleo e o que é plugin no Despacha

| Fica no núcleo (estável) | Fica nos plugins (variável) |
|---|---|
| Validar o pacote e calcular o peso taxado | Tabela de preço de cada transportadora |
| Resolver os CEPs | Quais destinos cada uma atende |
| Chamar os plugins em paralelo, com tempo limite e disjuntor | Limites de peso e de tamanho de cada uma |
| Aplicar o frete grátis, ordenar e destacar opções | Prazos de entrega |
| Guardar cotações e envios | Formato do código de rastreio e da etiqueta |
| Validar a resposta de cada plugin | Configuração própria (tabelas, taxas, cidades com ponto) |

A pergunta que separa os dois lados é: **"isso muda quando entra uma transportadora nova?"** Se muda, é plugin.

### 7.3 Decisões do estilo

| Decisão | Opções (Richards e Ford) | Escolha no Despacha |
|---|---|---|
| Como o plugin é ligado | Em tempo de compilação ou em tempo de execução | **Inicialização:** cada plugin é um JAR separado, descoberto pelo `ServiceLoader` do Java quando a aplicação sobe. Trocar plugin exige reiniciar, mas não recompilar o núcleo |
| Como o núcleo chama o plugin | Ponto a ponto (chamada de método), mensageria ou REST | **Ponto a ponto**, chamada de método no mesmo processo |
| Registro | Mapa simples, serviço de registro ou repositório | **Registro em memória**, montado na inicialização, mais uma tabela por loja com plugins ativos e a configuração |
| Contrato | Padrão, próprio ou com adaptador | **Contrato próprio e versionado** (`despacha-spi` 1.x), com adaptador para integrações externas no futuro |
| Dados do plugin | Plugin com banco próprio ou dados vindos do núcleo | **Sem banco:** a configuração vem do núcleo a cada chamada |

### 7.4 Comparação com os estilos anteriores

| | Camadas (Rango) | Pipeline (Lastro) | Microkernel (Despacha) |
|---|---|---|---|
| Como o código se divide | Por responsabilidade técnica | Por etapa do processamento | Em núcleo estável e variações (plugins) |
| O que é fácil mudar | A tecnologia de uma camada | A sequência de etapas | O conjunto de variações |
| Adicionar comportamento | Atravessa as camadas | Novo filtro na linha | Novo plugin, sem tocar no núcleo |
| Dependência entre partes | Cada camada conhece a de baixo | Filtros só conhecem as mensagens | Plugins só conhecem o contrato |
| Risco típico | Sinkhole | Filtro lento dita o ritmo | Contrato mal desenhado engessa todos os plugins |

### 7.5 Pontos fortes e fracos

Avaliação segundo as características que Richards e Ford atribuem ao estilo microkernel:

| Pontos fortes para o Despacha | Pontos fracos (aceitos no MVP) |
|---|---|
| **Extensibilidade:** transportadora nova é um módulo novo | **Escalabilidade e elasticidade:** é um monólito, tudo escala junto |
| **Testabilidade:** plugins testados isolados, núcleo testado com plugins falsos | **Tolerância a falhas limitada:** isolamos erros e lentidão, mas um plugin que consome toda a memória derruba o processo |
| **Simplicidade e custo baixo:** um deploy, chamadas de método | **O contrato é caro de mudar:** uma versão 2 obriga todos os plugins a migrar |
| **Isolamento de variação:** a lógica de cada transportadora fica num lugar só | **Implantabilidade:** trocar um plugin exige reiniciar a aplicação |

---

## 8. Visão arquitetural da solução

Esta seção reúne os diagramas que definem a solução: os módulos e as dependências entre eles, as entidades do núcleo e do contrato, as entidades persistidas e a interação numa cotação.

### 8.1 Módulos e dependências

```mermaid
flowchart TB
    checkout([Checkout da loja])
    lojista([Lojista])

    subgraph app ["despacha-app (unidade implantável)"]
        api["API REST<br/>controllers e DTOs"]
        subgraph nucleo ["despacha-nucleo"]
            cot["Serviço de cotação"]
            env["Serviço de envio"]
            reg["Registro de plugins"]
            disj["Disjuntores"]
            cep["Resolvedor de CEP"]
            regras["Regras da loja"]
        end
        per["Persistência JPA"]
    end

    spi[["despacha-spi<br/>contrato 1.x"]]

    subgraph plugins ["Plugins (JARs separados)"]
        p1["plugin-rota-postal"]
        p2["plugin-jato-expresso"]
        p3["plugin-ponto-retira"]
        p4["plugin-moto-ja<br/>(etapa 10)"]
    end

    db[(Banco)]

    checkout -->|HTTP| api
    lojista -->|HTTP| api
    api --> cot
    api --> env
    api --> reg
    cot --> cep
    cot --> regras
    cot --> disj
    cot --> reg
    env --> reg
    cot --> per
    env --> per
    per --> db
    nucleo -->|usa| spi
    p1 -->|implementa| spi
    p2 -->|implementa| spi
    p3 -->|implementa| spi
    p4 -->|implementa| spi
    reg -.->|"descobre via ServiceLoader"| plugins
```

**Regras de dependência** (verificadas com ArchUnit e pela própria estrutura Maven):

1. `despacha-spi` não depende de nenhum outro módulo do projeto nem do Spring.
2. Cada plugin depende **só** de `despacha-spi`. Não enxerga o núcleo, a API, o banco nem os outros plugins.
3. `despacha-nucleo` depende de `despacha-spi`, mas de **nenhum plugin**. O núcleo nunca escreve o nome de uma transportadora.
4. Só `despacha-app` junta tudo: núcleo, persistência, API e os JARs de plugin no classpath.

Na implementação, os JARs de plugin entram no `despacha-app` com escopo `runtime`: estão no classpath para o `ServiceLoader`, mas nem a casca consegue importar uma classe de plugin. O `maven-enforcer-plugin`, configurado em `plugins/pom.xml`, recusa qualquer dependência de um plugin que não seja `despacha-spi` (e `despacha-spi-testes` no escopo de teste).

### 8.2 Diagrama de entidades do núcleo e do contrato

O diagrama mostra as classes que formam o contrato (`despacha-spi`), as entidades de domínio do núcleo e como um plugin se encaixa.

```mermaid
classDiagram
    direction LR

    namespace contrato_spi {
        class PluginTransportadora {
            <<interface>>
            +descrever() DescricaoPlugin
            +validarConfiguracao(Map config) void
            +cotar(PedidoCotacao pedido, Map config) ResultadoCotacao
            +criarEnvio(PedidoEnvio pedido, Map config) EnvioCriado
            +cancelarEnvio(String codigoRastreio, Map config) void
        }
        class DescricaoPlugin {
            <<record>>
            +String id
            +String nome
            +String versao
            +String versaoContrato
            +List~CampoConfiguracao~ esquemaConfiguracao
        }
        class PedidoCotacao {
            <<record>>
            +Local origem
            +Local destino
            +Pacote pacote
            +BigDecimal valorPedido
        }
        class Local {
            <<record>>
            +String cep
            +String uf
            +String cidade
            +boolean capital
            +BigDecimal latitude
            +BigDecimal longitude
        }
        class Pacote {
            <<record>>
            +int comprimentoCm
            +int larguraCm
            +int alturaCm
            +BigDecimal pesoRealKg
            +BigDecimal pesoTaxadoKg
            +int somaDimensoes()
            +int maiorLado()
        }
        class ResultadoCotacao {
            <<sealed interface>>
        }
        class Atende {
            <<record>>
            +List~OpcaoOferecida~ opcoes
        }
        class NaoAtende {
            <<record>>
            +String motivo
        }
        class OpcaoOferecida {
            <<record>>
            +String servico
            +Modalidade modalidade
            +BigDecimal preco
            +int prazoDiasUteis
        }
        class Modalidade {
            <<enumeration>>
            DOMICILIO
            RETIRADA
        }
    }

    namespace nucleo {
        class ServicoCotacao {
            +cotar(lojaId, SolicitacaoCotacao) Cotacao
        }
        class RegistroPlugins {
            -Map~String, PluginTransportadora~ plugins
            +ativosDaLoja(lojaId) List~PluginTransportadora~
            +buscar(pluginId) PluginTransportadora
        }
        class Disjuntor {
            -int falhasSeguidas
            -Instant suspensoAte
            +permiteChamada() boolean
            +registrarSucesso() void
            +registrarFalha() void
        }
        class Cotacao {
            +Long id
            +Pacote pacote
            +Local destino
            +BigDecimal valorPedido
            +Instant expiraEm
        }
        class OpcaoFrete {
            +Long id
            +String pluginId
            +BigDecimal precoOriginal
            +BigDecimal precoFinal
            +boolean gratis
            +Set~Destaque~ destaques
        }
        class ResultadoPlugin {
            +String pluginId
            +StatusResultado status
            +String motivo
            +long duracaoMs
        }
        class Envio {
            +Long id
            +String codigoRastreio
            +StatusEnvio status
        }
        class RegraFreteGratis {
            +BigDecimal valorMinimo
            +ModalidadeGratis modalidade
        }
    }

    namespace plugins {
        class RotaPostalPlugin {
            -TabelaPrecos tabela
        }
        class JatoExpressoPlugin {
            -CalculadoraDistancia distancia
        }
        class PontoRetiraPlugin {
            -Set~String~ cidadesComPonto
        }
    }

    PluginTransportadora ..> DescricaoPlugin
    PluginTransportadora ..> PedidoCotacao
    PluginTransportadora ..> ResultadoCotacao
    PedidoCotacao *-- Local : origem e destino
    PedidoCotacao *-- Pacote
    ResultadoCotacao <|.. Atende
    ResultadoCotacao <|.. NaoAtende
    Atende *-- OpcaoOferecida
    OpcaoOferecida --> Modalidade

    RotaPostalPlugin ..|> PluginTransportadora
    JatoExpressoPlugin ..|> PluginTransportadora
    PontoRetiraPlugin ..|> PluginTransportadora

    ServicoCotacao --> RegistroPlugins
    ServicoCotacao --> RegraFreteGratis
    RegistroPlugins o-- PluginTransportadora
    RegistroPlugins *-- Disjuntor : um por plugin
    ServicoCotacao ..> Cotacao : cria
    Cotacao *-- OpcaoFrete
    Cotacao *-- ResultadoPlugin
    Cotacao --> Pacote
    Envio --> OpcaoFrete
```

**Como ler o diagrama:**

- O lado do contrato (`contrato_spi`) só tem uma interface e *records* imutáveis. É tudo o que um plugin vê.
- `ResultadoCotacao` é uma interface selada com exatamente dois casos: `Atende` (com uma ou mais opções) ou `NaoAtende` (com o motivo). O núcleo trata os dois sem precisar de `instanceof` espalhado.
- Os três plugins só se ligam ao resto por `implementa PluginTransportadora`. Não há nenhuma seta do núcleo para eles.
- `OpcaoOferecida` (o que o plugin devolve) e `OpcaoFrete` (o que o núcleo guarda) são classes diferentes de propósito. O núcleo valida a primeira (RN12), aplica as regras da loja e só então cria a segunda, com `precoFinal`, `gratis` e `destaques`.

### 8.3 Diagrama de entidades persistidas

```mermaid
erDiagram
    LOJA ||--o{ PLUGIN_ATIVO : ativa
    LOJA ||--o| REGRA_FRETE_GRATIS : define
    LOJA ||--o{ COTACAO : solicita
    PLUGIN_INSTALADO ||--o{ PLUGIN_ATIVO : "e ativado em"
    PLUGIN_INSTALADO ||--o{ RESULTADO_PLUGIN : responde
    COTACAO ||--|{ RESULTADO_PLUGIN : registra
    COTACAO ||--o{ OPCAO_FRETE : oferece
    COTACAO ||--o| ENVIO : gera
    OPCAO_FRETE ||--o| ENVIO : "escolhida em"
    CIDADE ||--|{ FAIXA_CEP : contem

    LOJA {
        bigint id PK
        varchar nome
        varchar cnpj UK
        varchar cep_origem
    }
    PLUGIN_INSTALADO {
        varchar id PK
        varchar nome
        varchar versao
        varchar versao_contrato
        timestamp carregado_em
    }
    PLUGIN_ATIVO {
        bigint id PK
        bigint loja_id FK
        varchar plugin_id FK
        boolean ativo
        text configuracao_json
        timestamp ativado_em
    }
    REGRA_FRETE_GRATIS {
        bigint id PK
        bigint loja_id FK
        decimal valor_minimo
        varchar modalidade
        boolean ativa
    }
    CIDADE {
        bigint id PK
        varchar nome
        char uf
        boolean capital
        decimal latitude
        decimal longitude
    }
    FAIXA_CEP {
        bigint id PK
        bigint cidade_id FK
        char cep_inicio
        char cep_fim
    }
    COTACAO {
        bigint id PK
        bigint loja_id FK
        char cep_origem
        char cep_destino
        int comprimento_cm
        int largura_cm
        int altura_cm
        decimal peso_real_kg
        decimal peso_cubado_kg
        decimal peso_taxado_kg
        decimal valor_pedido
        timestamp criada_em
        timestamp expira_em
    }
    RESULTADO_PLUGIN {
        bigint id PK
        bigint cotacao_id FK
        varchar plugin_id FK
        varchar status
        varchar motivo
        int duracao_ms
    }
    OPCAO_FRETE {
        bigint id PK
        bigint cotacao_id FK
        varchar plugin_id
        varchar servico
        varchar modalidade
        decimal preco_original
        decimal preco_final
        boolean gratis
        int prazo_dias_uteis
        varchar destaques
        int posicao
    }
    ENVIO {
        bigint id PK
        bigint cotacao_id FK
        bigint opcao_id FK
        varchar numero_pedido_loja
        varchar codigo_rastreio UK
        text etiqueta
        varchar status
        timestamp criado_em
        timestamp cancelado_em
    }
```

**Restrições de banco:**

- `PLUGIN_ATIVO`: `UNIQUE (loja_id, plugin_id)`.
- `ENVIO`: `UNIQUE (cotacao_id)`, para "uma cotação gera no máximo um envio" (RN17).
- `ENVIO`: `UNIQUE (codigo_rastreio)`.
- `FAIXA_CEP`: as faixas não se sobrepõem (verificado na carga da tabela).
- Dinheiro e peso em `DECIMAL(10,2)`. Coordenadas em `DECIMAL(9,6)`.
- **Na implementação:** as colunas `char(n)` viraram `varchar(n)` (mesmo tamanho), porque o Hibernate valida o tipo e o H2 e o PostgreSQL tratam `char` de jeitos diferentes. `OPCAO_FRETE` ganhou a coluna `transportadora`, com o nome da transportadora no momento da cotação, congelado como o preço. `ENVIO.id` vem da sequência `envio_seq`, reservada antes de chamar o plugin para que ele possa usar o número no código de rastreio. `PLUGIN_INSTALADO` é atualizada pela aplicação na inicialização, com os plugins que o registro carregou.
- **Não existe tabela por transportadora.** Tudo o que é específico de um plugin vive em `PLUGIN_ATIVO.configuracao_json`, validado pelo próprio plugin (RN19). É isso que permite instalar um plugin novo sem migração de banco.

### 8.4 Interação numa cotação

```mermaid
sequenceDiagram
    autonumber
    participant C as Checkout
    participant API as CotacaoController
    participant SC as ServicoCotacao
    participant CEP as ResolvedorCep
    participant R as RegistroPlugins
    participant P1 as Rota Postal
    participant P2 as Jato Expresso
    participant P3 as Ponto Retira
    participant DB as Banco

    C->>API: POST /cotacoes
    API->>SC: cotar(loja, solicitação)
    SC->>SC: valida pacote, calcula peso taxado (RN01–RN03)
    SC->>CEP: resolver(origem, destino)
    CEP-->>SC: Local origem, Local destino
    SC->>R: ativosDaLoja(loja)
    R-->>SC: [P1, P2, P3] (disjuntores fechados)
    par em paralelo, até 2 s cada
        SC->>P1: cotar(pedido, config)
        P1-->>SC: Atende([Econômico])
    and
        SC->>P2: cotar(pedido, config)
        P2-->>SC: Atende([Expresso])
    and
        SC->>P3: cotar(pedido, config)
        P3-->>SC: Atende([Retirada])
    end
    SC->>SC: valida opções, frete grátis, ordena, destaca (RN12–RN15)
    SC->>DB: grava Cotação, Opções e Resultados
    SC-->>API: Cotação
    API-->>C: 201 Created
```

Se um plugin demorar mais de 2 segundos, o bloco `par` termina sem ele, o resultado dele fica `TEMPO_ESGOTADO`, e o disjuntor desse plugin conta uma falha.

---

## 9. O contrato do plugin

O contrato fica no módulo `despacha-spi`, versão **1.0**. É a única coisa que os plugins compartilham com o núcleo.

```java
public interface PluginTransportadora {

    /** Identidade e esquema de configuração. Chamado uma vez, na inicialização. */
    DescricaoPlugin descrever();

    /** Lança ConfiguracaoInvalidaException com mensagem legível se a configuração estiver errada. */
    void validarConfiguracao(Map<String, String> configuracao);

    /** Não pode ter efeito colateral. Deve responder em até 2 segundos. */
    ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao);

    /** Cria o envio na transportadora e devolve o código de rastreio e a etiqueta. */
    EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao);

    void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao);
}

public sealed interface ResultadoCotacao permits Atende, NaoAtende { }
public record Atende(List<OpcaoOferecida> opcoes) implements ResultadoCotacao { }
public record NaoAtende(String motivo) implements ResultadoCotacao { }
```

**Regras do contrato:**

| Regra | Por quê |
|---|---|
| Só *records* imutáveis atravessam o contrato | O plugin não consegue alterar o pedido nem o resultado de outro plugin |
| A configuração chega como `Map<String, String>` | O núcleo não conhece a estrutura de nenhuma configuração |
| `cotar` não tem efeito colateral | Pode ser chamado de novo, em paralelo ou descartado por tempo sem deixar lixo |
| `NaoAtende` é uma resposta normal, não uma exceção | "Não entrego nesse CEP" é regra de negócio, não erro |
| Exceção em `cotar` é tratada como falha do plugin | Conta para o disjuntor (RN09, RN10) |
| Versão maior muda só com quebra de compatibilidade | RN18. Acrescentar um campo opcional muda a versão menor |

**O que mais o `despacha-spi` traz** (tudo Java puro):

| Tipo | Para quê |
|---|---|
| `Contrato` | A constante `VERSAO = "1.0"` e `versaoMaior(...)`, usada pelo registro na RN18 |
| `CampoConfiguracao(nome, descricao, obrigatorio, secreto)` | Uma linha do esquema de configuração. Campo `secreto` é cifrado no banco e nunca volta na API |
| `PedidoEnvio(numeroEnvio, data, numeroPedidoLoja, servico, modalidade, origem, destino, pacote, precoCobrado)` | O pedido de envio. `numeroEnvio` é reservado pelo núcleo e pode entrar no código de rastreio |
| `EnvioCriado(codigoRastreio, etiqueta)` | A resposta do plugin ao criar o envio |
| `LeitorConfiguracao` | Ajuda opcional para o plugin ler números e listas da configuração e falhar com `ConfiguracaoInvalidaException` legível. O núcleo não usa |

A bateria comum de testes de contrato fica num módulo à parte, `despacha-spi-testes`, com a classe abstrata `ContratoPluginTest` e os locais e pacotes da seção 15 (`Exemplos`).

**Registro do plugin** (descoberta pelo `ServiceLoader`): cada JAR de plugin traz o arquivo
`META-INF/services/br.pucminas.despacha.spi.PluginTransportadora`
com o nome da classe que implementa o contrato.

---

## 10. Os plugins do MVP

As três transportadoras são fictícias e foram escolhidas para que cada plugin tenha uma lógica de preço bem diferente. Assim fica claro que o núcleo não sabe nada de como cada uma calcula.

### 10.1 Rota Postal: tabela por região e faixa de peso

Rede nacional, entrega em domicílio, prazo médio.

| Item | Regra |
|---|---|
| Região | `LOCAL` se a UF de destino é a mesma da origem. `REGIONAL` se a UF de destino está na lista de vizinhas da configuração. `NACIONAL` nos outros casos |
| Preço | Tabela da configuração, por região e faixa de peso taxado (até 1, 2, 5 e 10 kg). Acima de 10 kg, o valor da faixa de 10 kg mais um adicional por kg |
| Prazo | `LOCAL` 3, `REGIONAL` 5, `NACIONAL` 8 dias úteis, mais 2 se o destino não for capital |
| Limites | Peso taxado até 30 kg, maior lado até 100 cm, soma das dimensões até 200 cm |
| Serviço | `Econômico`, modalidade `DOMICILIO` |

**Tabela de preços configurada na loja do exemplo (R$)**

| Região | Até 1 kg | Até 2 kg | Até 5 kg | Até 10 kg | Kg adicional |
|---|---|---|---|---|---|
| LOCAL | 15,90 | 18,90 | 26,90 | 39,90 | 3,50 |
| REGIONAL | 22,90 | 27,50 | 38,90 | 59,90 | 5,00 |
| NACIONAL | 29,90 | 36,50 | 52,90 | 84,90 | 7,50 |

UFs vizinhas configuradas para origem MG: SP, RJ, ES, BA, GO, DF.

**Configuração:** `ufsVizinhas` (`"SP,RJ,ES,BA,GO,DF"`) e uma chave por região, com os cinco valores da linha separados por `;`: `tabela.LOCAL = "15.90;18.90;26.90;39.90;3.50"`, `tabela.REGIONAL` e `tabela.NACIONAL`. Acima de 10 kg, cada quilo começado conta inteiro: 10,5 kg cobram um kg adicional.

### 10.2 Jato Expresso: preço por quilômetro, só capitais

Entrega rápida, só para capitais.

| Item | Regra |
|---|---|
| Atendimento | Só destinos que são capital. Nos outros, `NaoAtende("Destino não é capital")` |
| Distância | Distância em linha reta entre as cidades (Haversine, raio de 6.371 km) multiplicada por 1,3, uma estimativa da distância por estrada |
| Preço | `18,00 + distânciaKm × 0,035 + pesoTaxado × 2,50`, arredondado para 2 casas |
| Prazo | `teto(distânciaKm / 800)` dias úteis, no mínimo 1 |
| Limites | Peso taxado até 10 kg |
| Serviço | `Expresso`, modalidade `DOMICILIO` |

Os valores 18,00, 0,035, 2,50 e 1,3 vêm da configuração.

**Configuração:** `taxaBase`, `valorPorKm`, `valorPorKg`, `fatorRodoviario`, `pesoMaximoKg` e `kmPorDiaUtil`, como no exemplo da [seção 19](#19-stack-e-configuração). A distância em linha reta é arredondada para 2 casas antes de multiplicar pelo fator.

### 10.3 Ponto Retira: retirada em ponto parceiro

O comprador busca o pacote num ponto parceiro (papelaria, farmácia). É mais barato, mas tem limites apertados.

| Item | Regra (na ordem em que é verificada) |
|---|---|
| Dimensões | Maior lado até 40 cm e soma das dimensões até 90 cm |
| Peso | Peso taxado até 5 kg |
| Cobertura | A cidade de destino precisa estar na lista de cidades com ponto da configuração |
| Preço | 12,90 se o destino é na mesma UF, 19,90 se é em outra, mais 1,50 por kg de peso taxado acima de 1 kg |
| Prazo | 4 dias úteis na mesma UF e 7 em outra |
| Serviço | `Retirada`, modalidade `RETIRADA` |

Cidades com ponto na configuração do exemplo: Belo Horizonte, Salvador, Vitória e Rio de Janeiro.

**Configuração:** `cidadesComPonto = "Belo Horizonte/MG; Salvador/BA; Vitória/ES; Rio de Janeiro/RJ"`. A comparação ignora acentos e maiúsculas. Os valores de preço e prazo da tabela acima ficam no código do plugin.

### 10.4 Moto Já: o quarto plugin (etapa 10)

Criado depois que os outros três e o núcleo estavam prontos, para comprovar o cenário de extensibilidade da [seção 6.1](#61-cenários-principais). Entrega por motoboy no mesmo dia, só dentro da cidade de origem.

| Item | Regra |
|---|---|
| Atendimento | Só quando o destino é a mesma cidade e UF da origem |
| Limites | Maior lado até 60 cm e peso taxado até `pesoMaximoKg` |
| Preço | `valorBase + pesoTaxado × valorPorKg` |
| Prazo | 1 dia útil |
| Serviço | `Mesmo dia`, modalidade `DOMICILIO` |

Fora do módulo `plugins/plugin-moto-ja`, a mudança foi só incluí-lo no build: uma linha em `plugins/pom.xml` e a dependência `runtime` em `despacha-app/pom.xml`. Nenhuma linha do núcleo, da API, do banco ou dos outros plugins mudou. A loja do exemplo não o ativa, por isso as cotações da seção 15 não mudam.

---

## 11. ADR-003: adotar microkernel com plugins por transportadora

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-06 |
| **Contexto** | A plataforma vai integrar muitas transportadoras, que entram, saem e mudam tabelas com frequência. A lógica de cada uma é diferente e não tem relação com as outras. O fluxo de cotação (validar, resolver CEP, consultar, aplicar regras, ordenar) é estável. Uma transportadora lenta ou fora do ar não pode derrubar o checkout das lojas. |
| **Decisão** | Separar um núcleo estável de cotação e envio e um contrato versionado (`despacha-spi`). Cada transportadora é um plugin num JAR próprio que depende só do contrato, descoberto pelo `ServiceLoader` na inicialização. O núcleo chama os plugins em paralelo, com tempo limite e disjuntor por plugin. |
| **Alternativas consideradas** | **`if`/`switch` por transportadora no serviço de cotação:** cada transportadora nova mexe no código central e nos testes de todas. **Camadas com uma classe por transportadora dentro do mesmo módulo:** melhora a organização, mas nada impede uma transportadora de usar o banco ou outra transportadora. **Um microsserviço por transportadora:** isola de verdade e escala separado, mas custa rede, deploy e monitoramento para cada uma, cedo demais para o MVP. **OSGi para trocar plugins sem reiniciar:** flexível, mas complexo para a necessidade atual. |
| **Consequências** | (+) Transportadora nova sem tocar no núcleo. Falhas e lentidão isoladas por plugin. Plugins testáveis sozinhos. Banco sem tabela por transportadora. (−) O contrato vira um ponto delicado: mudar a versão maior afeta todos os plugins. Trocar plugin exige reiniciar. Um plugin com vazamento de memória ainda derruba o processo. Reavaliar com microsserviços quando houver plugins com integração externa pesada ou que precisem escalar separadamente. |

---

## 12. Estrutura de módulos e pacotes

```
microkernel (plug-in-architecture)/        (projeto Maven multimódulo, artifactId despacha)
├── pom.xml                                (pai: versões e módulos; Boot só gerencia versões)
├── despacha-spi/                          (contrato 1.x, Java puro, sem dependências)
│   └── br/pucminas/despacha/spi
│       ├── PluginTransportadora  Contrato  DescricaoPlugin  CampoConfiguracao
│       ├── PedidoCotacao  Local  Pacote
│       ├── ResultadoCotacao  Atende  NaoAtende  OpcaoOferecida  Modalidade
│       ├── PedidoEnvio  EnvioCriado
│       └── ConfiguracaoInvalidaException  LeitorConfiguracao
├── despacha-spi-testes/                   (bateria de contrato: ContratoPluginTest, Exemplos)
├── despacha-nucleo/                       (depende só de despacha-spi; cobertura mínima de 80%)
│   └── br/pucminas/despacha/nucleo
│       ├── cotacao/   ServicoCotacao  CalculadoraPeso  ValidadorOpcoes  AplicadorFreteGratis
│       │              OrdenadorOpcoes  MarcadorDestaques  ParametrosCotacao  SolicitacaoCotacao
│       ├── envio/     ServicoEnvio
│       ├── loja/      ServicoLojas
│       ├── plugins/   RegistroPlugins  Disjuntor  ExecutorPlugins  PluginCarregado  PluginDaLoja
│       ├── cep/       ResolvedorCep  TabelaCep (porta)  FaixaCep  CidadeCep
│       ├── dominio/   Cotacao  OpcaoFrete  ResultadoPlugin  Envio  RegraFreteGratis  Loja  PluginAtivo
│       │              enums e portas: LojaRepositorio  PluginAtivoRepositorio  CotacaoRepositorio ...
│       └── erros/     uma exceção por situação da seção 16
├── despacha-app/                          (Spring Boot: junta tudo)
│   └── br/pucminas/despacha/app
│       ├── DespachaApplication
│       ├── api/          LojaController  PluginController  CotacaoController  EnvioController
│       │                 ApiExceptionHandler  Respostas  dto/
│       ├── persistencia/ entidades JPA, repositórios Spring Data, adaptadores das portas,
│       │                 CifradorDeSegredos  ProtecaoDeSegredos  SincronizadorDeReferencias
│       └── config/       ConfiguracaoNucleo (monta núcleo e registro como beans)  DespachaProperties
│   └── resources/db/     migration/ (esquema e tabela de CEP)  exemplo/ (loja da seção 15, perfil dev)
└── plugins/                               (pom com o enforcer: plugin só depende do contrato)
    ├── plugin-rota-postal/                RotaPostalPlugin  TabelaPrecos  Regiao
    ├── plugin-jato-expresso/              JatoExpressoPlugin  CalculadoraDistancia  Tarifa
    ├── plugin-ponto-retira/               PontoRetiraPlugin  CidadesComPonto
    └── plugin-moto-ja/                    MotoJaPlugin
        (cada um com META-INF/services/br.pucminas.despacha.spi.PluginTransportadora)
```

O próprio Maven garante parte das regras: como `plugin-rota-postal` só declara `despacha-spi` como dependência, ele **não compila** se tentar importar uma classe do núcleo, e o enforcer recusa o build se alguém acrescentar essa dependência. O ArchUnit cobre o que o Maven não cobre (por exemplo, que o núcleo não use o Spring).

---

## 13. Ciclos de vida

### 13.1 Plugin numa loja

```mermaid
stateDiagram-v2
    [*] --> INSTALADO: JAR encontrado na inicialização e contrato compatível
    INSTALADO --> ATIVO: lojista ativa com configuração válida
    ATIVO --> INATIVO: lojista desativa
    INATIVO --> ATIVO: lojista reativa
    ATIVO --> SUSPENSO: 5 falhas seguidas (disjuntor abre)
    SUSPENSO --> ATIVO: 60 s depois, chamada de teste com sucesso
    SUSPENSO --> SUSPENSO: chamada de teste falha (mais 60 s)
```

`SUSPENSO` é um estado do disjuntor em memória, vale para todas as lojas e não é gravado no banco. Numa cotação feita enquanto o plugin está suspenso, o resultado dele aparece com o status `SUSPENSO` e um aviso, e o plugin não é chamado. `GET /plugins/saude` mostra o estado (`DISPONIVEL` ou `SUSPENSO`), as falhas seguidas e até quando dura a suspensão.

### 13.2 Envio

```mermaid
stateDiagram-v2
    [*] --> CRIADO: plugin devolveu código e etiqueta
    CRIADO --> CANCELADO: lojista cancela (plugin confirma)
    CANCELADO --> [*]
```

O MVP não acompanha o envio depois de criado. Os estados `POSTADO`, `EM_TRANSITO` e `ENTREGUE` entram com o rastreamento (ver [seção 21](#21-evolução-nas-próximas-unidades)).

---

## 14. API REST

### 14.1 Convenções

- **Base:** `/api/v1`
- **Formato:** JSON em `camelCase`. Dinheiro e peso como número com 2 casas. CEP como texto de 8 dígitos.
- **Erros:** *Problem Details* (RFC 9457).

### 14.2 Endpoints

**Lojas e plugins**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/lojas` | Cadastra loja: `{"nome", "cnpj" (14 dígitos), "cepOrigem"}` | 201 | RF01 |
| GET | `/lojas/{id}` | Detalhe da loja (o `Location` do cadastro) | 200 | RF01 |
| GET | `/plugins` | Plugins instalados, com versão, contrato e esquema de configuração | 200 | RF02 |
| GET | `/plugins/saude` | Estado do disjuntor de cada plugin | 200 | RF10 |
| PUT | `/lojas/{id}/plugins/{pluginId}` | Ativa ou atualiza a configuração: `{"configuracao": {"chave": "valor"}}` | 200 | RF03 |
| DELETE | `/lojas/{id}/plugins/{pluginId}` | Desativa | 204 | RF04 |
| PUT | `/lojas/{id}/regra-frete-gratis` | `{"valorMinimo": 200.00, "modalidade": "DOMICILIO"}` | 200 | RF05 |

**Cotações e envios**

| Método | Caminho | Descrição | Sucesso | RF |
|---|---|---|---|---|
| POST | `/lojas/{id}/cotacoes` | Cota o frete | 201 | RF06 |
| GET | `/cotacoes/{id}` | Opções e resultado por plugin | 200 | RF07 |
| POST | `/cotacoes/{id}/envio` | `{"opcaoId": 7, "numeroPedidoLoja": "FI-10452"}` | 201 | RF08 |
| GET | `/envios/{id}` | Detalhe do envio | 200 | RF09 |
| POST | `/envios/{id}/cancelar` | Cancela na transportadora | 200 | RF09 |

---

## 15. Exemplo completo: duas cotações e um envio

### 15.1 O cenário

A **Flor de Ipê Cosméticos Naturais** é uma loja online de Belo Horizonte (CEP de origem `30130-000`). As três transportadoras estão ativas, com as configurações da [seção 10](#10-os-plugins-do-mvp). A regra de frete grátis da loja é: pedidos a partir de **R$ 200,00**, na opção mais barata **com entrega em domicílio**.

**Cidades e faixas de CEP usadas no exemplo** (tabela simplificada)

| Cidade | UF | Capital | Faixa de CEP | Lat, Long |
|---|---|---|---|---|
| Belo Horizonte | MG | sim | 30000-000 a 31999-999 | -19,9167; -43,9345 |
| Montes Claros | MG | não | 39400-000 a 39409-999 | -16,7282; -43,8578 |
| Salvador | BA | sim | 40000-000 a 42599-999 | -12,9714; -38,5014 |

### 15.2 Cotação A: kit de presentes para Salvador

**Requisição**

```http
POST /api/v1/lojas/1/cotacoes
Content-Type: application/json
```

```json
{
  "cepDestino": "40140110",
  "valorPedido": 249.90,
  "pacote": { "comprimentoCm": 30, "larguraCm": 20, "alturaCm": 15, "pesoRealKg": 1.80 }
}
```

**O que o núcleo calcula**

| Passo | Regra | Conta | Resultado |
|---|---|---|---|
| Peso cubado | RN02 | 30 × 20 × 15 / 6000 | 1,50 kg |
| Peso taxado | RN03 | max(1,80; 1,50) = 1,80, arredondado para cima em 0,5 | **2,00 kg** |
| Destino | RN04 | 40140-110 | Salvador, BA, capital |

**O que cada plugin responde**

| Plugin | Conta | Resposta |
|---|---|---|
| Rota Postal | MG → BA = `REGIONAL`; faixa até 2 kg = 27,50; prazo 5 (capital, sem acréscimo) | Atende: Econômico, **27,50**, 5 dias |
| Jato Expresso | Linha reta 965,2 km × 1,3 = 1.254,76 km; 18,00 + 1.254,76 × 0,035 + 2,00 × 2,50 = 66,92; prazo teto(1.254,76 / 800) = 2 | Atende: Expresso, **66,92**, 2 dias |
| Ponto Retira | Maior lado 30 ≤ 40, soma 65 ≤ 90, peso 2,00 ≤ 5, Salvador tem ponto; outra UF: 19,90 + 1,50 × (2,00 − 1,00) = 21,40; prazo 7 | Atende: Retirada, **21,40**, 7 dias |

**O que o núcleo faz com as respostas**

| Passo | Regra | Resultado |
|---|---|---|
| Frete grátis | RN13 | 249,90 ≥ 200,00. A opção mais barata **em domicílio** é a Rota Postal (27,50). Ela passa a custar 0,00. A Ponto Retira, mesmo mais barata, é retirada e não entra |
| Ordenação | RN14 | Rota Postal 0,00 · Ponto Retira 21,40 · Jato Expresso 66,92 |
| Destaques | RN15 | `MAIS_BARATA`: Rota Postal. `MAIS_RAPIDA`: Jato Expresso |

**Resposta: `201 Created`**

```json
{
  "id": 501,
  "expiraEm": "2026-12-06T15:00:00Z",
  "destino": { "cep": "40140110", "cidade": "Salvador", "uf": "BA", "capital": true },
  "pacote": { "pesoRealKg": 1.80, "pesoCubadoKg": 1.50, "pesoTaxadoKg": 2.00 },
  "opcoes": [
    { "id": 7, "transportadora": "Rota Postal", "servico": "Econômico", "modalidade": "DOMICILIO",
      "precoOriginal": 27.50, "precoFinal": 0.00, "gratis": true, "prazoDiasUteis": 5, "destaques": ["MAIS_BARATA"] },
    { "id": 8, "transportadora": "Ponto Retira", "servico": "Retirada", "modalidade": "RETIRADA",
      "precoOriginal": 21.40, "precoFinal": 21.40, "gratis": false, "prazoDiasUteis": 7, "destaques": [] },
    { "id": 9, "transportadora": "Jato Expresso", "servico": "Expresso", "modalidade": "DOMICILIO",
      "precoOriginal": 66.92, "precoFinal": 66.92, "gratis": false, "prazoDiasUteis": 2, "destaques": ["MAIS_RAPIDA"] }
  ],
  "resultadosPorPlugin": [
    { "plugin": "rota-postal",   "status": "ATENDE", "duracaoMs": 3 },
    { "plugin": "jato-expresso", "status": "ATENDE", "duracaoMs": 4 },
    { "plugin": "ponto-retira",  "status": "ATENDE", "duracaoMs": 2 }
  ],
  "avisos": []
}
```

### 15.3 Cotação B: caixa grande e leve para Montes Claros

```json
{
  "cepDestino": "39400001",
  "valorPedido": 159.00,
  "pacote": { "comprimentoCm": 40, "larguraCm": 30, "alturaCm": 30, "pesoRealKg": 2.00 }
}
```

| Passo | Conta | Resultado |
|---|---|---|
| Peso cubado | 40 × 30 × 30 / 6000 | 6,00 kg |
| Peso taxado | max(2,00; 6,00) | **6,00 kg**: o volume pesa mais que o peso real |
| Destino | 39400-001 | Montes Claros, MG, interior |
| Rota Postal | MG → MG = `LOCAL`; faixa até 10 kg = 39,90; prazo 3 + 2 (interior) = 5 | Atende: **39,90**, 5 dias |
| Jato Expresso | Montes Claros não é capital | NaoAtende: "Destino não é capital" |
| Ponto Retira | Maior lado 40 ≤ 40, mas soma 100 > 90 (primeira verificação que falha) | NaoAtende: "Soma das dimensões (100 cm) acima de 90 cm" |
| Frete grátis | 159,00 < 200,00 | não se aplica |

**Resposta (resumo)**

```json
{
  "id": 502,
  "pacote": { "pesoRealKg": 2.00, "pesoCubadoKg": 6.00, "pesoTaxadoKg": 6.00 },
  "opcoes": [
    { "id": 10, "transportadora": "Rota Postal", "servico": "Econômico", "precoFinal": 39.90,
      "gratis": false, "prazoDiasUteis": 5, "destaques": ["MAIS_BARATA", "MAIS_RAPIDA"] }
  ],
  "resultadosPorPlugin": [
    { "plugin": "rota-postal",   "status": "ATENDE" },
    { "plugin": "jato-expresso", "status": "NAO_ATENDE", "motivo": "Destino não é capital" },
    { "plugin": "ponto-retira",  "status": "NAO_ATENDE", "motivo": "Soma das dimensões (100 cm) acima de 90 cm" }
  ]
}
```

A cotação B mostra duas ideias do domínio:

- O **peso cubado** existe porque uma caixa grande ocupa espaço no caminhão mesmo sendo leve. Aqui ele triplicou o peso cobrado.
- Duas transportadoras não atenderam, cada uma pelo seu motivo, e o núcleo só registrou os motivos. Ele não sabe o que é "capital" para a Jato Expresso nem qual é o limite da Ponto Retira.

### 15.4 Cotação A com uma transportadora fora do ar

Suponha que o plugin Jato Expresso fique travado. A mesma cotação A responde em pouco mais de 2 segundos:

```json
{
  "opcoes": [ "... Rota Postal (grátis) e Ponto Retira ..." ],
  "resultadosPorPlugin": [
    { "plugin": "rota-postal",   "status": "ATENDE",          "duracaoMs": 3 },
    { "plugin": "jato-expresso", "status": "TEMPO_ESGOTADO",  "duracaoMs": 2000 },
    { "plugin": "ponto-retira",  "status": "ATENDE",          "duracaoMs": 2 }
  ],
  "avisos": ["Jato Expresso não respondeu a tempo e ficou fora desta cotação."]
}
```

Depois da quinta falha seguida, o disjuntor da Jato Expresso abre. Durante 60 segundos, as cotações nem chamam esse plugin e voltam a responder em milissegundos.

### 15.5 Criando o envio

O comprador da cotação A escolheu a opção grátis (id 7).

```http
POST /api/v1/cotacoes/501/envio
Content-Type: application/json

{ "opcaoId": 7, "numeroPedidoLoja": "FI-10452" }
```

O núcleo confere que a cotação está válida (RN17) e pede ao **mesmo plugin** que gerou a opção, o Rota Postal, para criar o envio.

```json
{
  "id": 88,
  "cotacaoId": 501,
  "transportadora": "Rota Postal",
  "servico": "Econômico",
  "precoCobrado": 0.00,
  "codigoRastreio": "RP2026120600088",
  "status": "CRIADO",
  "etiqueta": "(conteúdo da etiqueta gerado pelo plugin)"
}
```

---

## 16. Tratamento de erros

| Situação | Onde | HTTP | `title` |
|---|---|---|---|
| Campo ausente ou com formato inválido | API | 400 | Requisição inválida |
| Pacote fora dos limites gerais | Núcleo, antes dos plugins | 422 | Pacote fora dos limites |
| CEP sem faixa conhecida | Núcleo | 422 | CEP não encontrado |
| Nenhuma transportadora atende | Núcleo, depois dos plugins | 422 | Nenhuma transportadora atende (o `detail` lista os motivos) |
| Nenhum plugin ativo para a loja | Núcleo | 422 | Loja sem transportadoras ativas |
| Configuração de plugin inválida | Plugin, chamado pelo núcleo | 422 | Configuração inválida (com a mensagem do plugin) |
| Plugin inexistente | Núcleo | 404 | Plugin não instalado |
| Cotação expirada | Núcleo | 410 | Cotação expirada |
| Cotação já usada em um envio | Núcleo | 409 | Cotação já utilizada |
| Plugin falhou ao criar o envio | Núcleo | 502 | Transportadora indisponível |
| Opção que não pertence à cotação, loja, cotação ou envio inexistente | Núcleo | 404 | Recurso não encontrado |
| CNPJ já cadastrado | Núcleo | 409 | Loja já cadastrada |
| Cancelar um envio já cancelado | Núcleo | 409 | Envio já cancelado |
| Plugin falhou ao cancelar o envio | Núcleo | 502 | Transportadora indisponível |
| Plugin falhou, demorou ou deu resposta inválida numa cotação | Núcleo | — | Não é erro: o plugin fica de fora e a resposta traz um aviso |

Na implementação, o `type` de cada problema é `/erros/<situação>` (por exemplo, `/erros/cotacao-expirada`) e o `instance` é o caminho da requisição. O 422 de "Nenhuma transportadora atende" traz também a extensão `motivos`, com uma linha por transportadora no formato `"Jato Expresso: Destino não é capital"`.

**Por que 502 ao criar o envio, e não um aviso como na cotação?** Na cotação há outras opções, então seguir sem uma transportadora é aceitável. No envio, a opção já foi escolhida: se a transportadora não responde, não há envio, e a loja precisa saber. O 502 (*Bad Gateway*) diz que a falha foi de um serviço do qual o Despacha depende.

---

## 17. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01. Num microkernel, o plugin é código de terceiros rodando dentro do processo, e isso muda o modelo de ameaça.

| Risco | Como aparece no Despacha | Tratamento |
|---|---|---|
| **Software and Data Integrity Failures** | Um JAR de plugin adulterado roda com os mesmos poderes do núcleo | Só o administrador instala plugins. Os JARs vêm de um repositório interno e têm o hash conferido no build |
| **Vulnerable and Outdated Components** | Cada plugin traz as suas próprias dependências | Análise de dependências (OWASP Dependency-Check) em todos os módulos de plugin no build |
| **Broken Access Control** | Sem login no MVP, qualquer um com acesso à API ativa plugins ou cria envios | **Limitação conhecida.** Na evolução: chave de API por loja e perfil de administrador para `/plugins` |
| **Exposição de segredos** | A configuração de um plugin real terá token da transportadora | `configuracao_json` com campos marcados como secretos no esquema do plugin são guardados cifrados e nunca voltam nas respostas da API. Implementado com AES-GCM (IV aleatório por valor) e chave em `DESPACHA_CHAVE_CONFIGURACAO`; na resposta o valor vira `********` |
| **Injection** | Texto de configuração e CEP | CEP validado como 8 dígitos. Consultas parametrizadas. A configuração é só `Map<String, String>` e quem a interpreta é o plugin |
| **Negação de serviço por plugin** | Um plugin lento segura threads e trava o checkout | Tempo limite por chamada (RN08) e disjuntor (RN10) |
| **Mensagens de erro reveladoras** | Exceção de plugin com detalhes internos | O aviso ao cliente é genérico. O detalhe fica no log do servidor |

---

## 18. Estratégia de testes

### 18.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário de plugin | Cada plugin | Só com o módulo `despacha-spi`: pedido de entrada, resultado esperado |
| Teste de contrato | Todos os plugins | Uma bateria comum, herdada por cada módulo de plugin: descrever sem erro, `cotar` sem efeito colateral, respostas com preço ≥ 0 e prazo ≥ 1 |
| Unitário do núcleo | Peso, frete grátis, ordenação, destaques, disjuntor | Sem Spring e sem plugins reais |
| Núcleo com plugins falsos | `ServicoCotacao` | Plugins de teste que demoram 3 s, lançam exceção, devolvem preço negativo ou sempre `NaoAtende` |
| Integração | App completo com os 3 plugins e H2 | As cotações A e B da seção 15 dão exatamente os valores do documento |
| Arquitetura | ArchUnit e Maven | Regras da seção 8.1 |

### 18.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | 30 × 20 × 15 cm, 1,80 kg | cubado 1,50, taxado 2,00 |
| T02 | 40 × 30 × 30 cm, 2,00 kg | cubado 6,00, taxado 6,00 |
| T03 | Taxado 2,01 kg | arredonda para 2,50 |
| T04 | Peso real 31 kg | 422 antes de chamar plugins |
| T05 | CEP 99999-999 sem faixa | 422 |
| T06 | Rota Postal, MG → BA, 2,00 kg | 27,50 e 5 dias |
| T07 | Rota Postal, MG → MG interior, 6,00 kg | 39,90 e 5 dias |
| T08 | Rota Postal, 12 kg nacional | 84,90 + 2 × 7,50 = 99,90 |
| T09 | Jato Expresso, BH → Salvador, 2,00 kg | 66,92 e 2 dias |
| T10 | Jato Expresso para cidade do interior | NaoAtende |
| T11 | Ponto Retira com soma 100 cm | NaoAtende com motivo de dimensões |
| T12 | Ponto Retira para cidade sem ponto | NaoAtende com motivo de cobertura |
| T13 | Pedido ≥ mínimo, regra `DOMICILIO`, retirada é a mais barata | grátis vai para a domicílio mais barata |
| T14 | Pedido ≥ mínimo, regra `QUALQUER` | grátis vai para a mais barata de todas |
| T15 | Pedido 199,99 com mínimo de 200,00 | sem frete grátis |
| T16 | Duas opções com mesmo preço | desempate por prazo e depois nome |
| T17 | Plugin falso demora 3 s | `TEMPO_ESGOTADO`, cotação em até 2,5 s |
| T18 | Plugin falso lança exceção | `FALHOU`, aviso, outras opções presentes |
| T19 | 5 falhas seguidas | disjuntor aberto, plugin não chamado por 60 s |
| T20 | Plugin falso devolve preço negativo | opção descartada (RN12) |
| T21 | Todos os plugins `NaoAtende` | 422 com os motivos |
| T22 | Plugin com contrato 2.0 no classpath | não é carregado, aplicação sobe |
| T23 | Dois plugins com o mesmo id | aplicação não sobe (RN20) |
| T24 | Ativar Rota Postal sem tabela de preços | 422 com a mensagem do plugin |
| T25 | Envio com cotação de 31 minutos | 410 |
| T26 | Segundo envio para a mesma cotação | 409 |
| T27 | Plugin importa classe do núcleo | não compila (Maven) |
| T28 | Núcleo importa classe de um plugin | ArchUnit falha |

**Onde cada caso está:** T06–T12 nos testes de cada módulo de plugin, que também herdam a bateria de contrato. T01–T05, T13–T23, T25 e T26 nos testes do núcleo, com plugins falsos (`PluginFalso`: demora, lança exceção, devolve preço negativo ou sempre `NaoAtende`) e portas em memória, sem Spring. T24, T25 e T26 também pela API, em `ErrosDaApiTest` e `CotacoesSecao15IntegracaoTest`, que confere as cotações A e B e o envio da seção 15 com os três plugins reais e H2. T27 é o enforcer em `plugins/pom.xml` mais a própria estrutura Maven. T28 é `ArquiteturaMicrokernelTest`, e `ViolacaoDoMicrokernelTest` prova que a regra pega uma classe do núcleo que importa um plugin.

### 18.3 Regras de arquitetura

```java
@AnalyzeClasses(packages = "br.pucminas.despacha", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaMicrokernelTest {

    @ArchTest
    static final ArchRule nucleoNaoConhecePlugins = noClasses()
            .that().resideInAPackage("..despacha.nucleo..")
            .should().dependOnClassesThat().resideInAPackage("..despacha.plugins..");

    @ArchTest
    static final ArchRule nucleoSemSpring = noClasses()
            .that().resideInAPackage("..despacha.nucleo..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework..");

    @ArchTest
    static final ArchRule spiIsolado = noClasses()
            .that().resideInAPackage("..despacha.spi..")
            .should().dependOnClassesThat().resideInAnyPackage("..despacha.nucleo..", "..despacha.app..", "..despacha.plugins..");

    @ArchTest
    static final ArchRule pluginsSoConhecemOContrato = classes()
            .that().resideInAPackage("..despacha.plugins..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..despacha.spi..", "..despacha.plugins..", "java..");
}
```

Na implementação, as regras ficam em `RegrasDoMicrokernel` e são um pouco mais estritas: o núcleo só pode depender de si mesmo, do contrato e de `java..`; os plugins não podem depender uns dos outros (regra de *slices*); e nem o `despacha-app` pode depender de uma classe de plugin.

A última regra também garante, junto com o Maven, que um plugin não dependa de outro: cada módulo de plugin está num pacote próprio (`plugins.rotapostal`, `plugins.jatoexpresso` e `plugins.pontoretira`) e só declara `despacha-spi` como dependência.

---

## 19. Stack e configuração

| Item | Escolha |
|---|---|
| Linguagem | Java 21 (*records*, interfaces seladas, threads virtuais) |
| Build | Maven multimódulo |
| Contrato e núcleo | Java puro, sem framework |
| Descoberta de plugins | `java.util.ServiceLoader` |
| Casca | Spring Boot 3.5.x (Web, Data JPA, Validation, Actuator) |
| Banco | H2 (desenvolvimento) e PostgreSQL 16 (produção), com Flyway |
| Testes | JUnit 5, AssertJ, Spring Test, ArchUnit |

**`application.yml` (trecho)**

```yaml
despacha:
  contrato:
    versao-maior-aceita: 1
  cotacao:
    validade-minutos: 30
    fator-cubagem: 6000
    arredondamento-peso-kg: 0.5
    limites:
      peso-maximo-kg: 30
      lado-minimo-cm: 1
      lado-maximo-cm: 100
  plugins:
    tempo-limite-ms: 2000
    disjuntor:
      falhas-para-abrir: 5
      segundos-aberto: 60
```

**Configuração do plugin Jato Expresso numa loja** (exemplo de `configuracao_json`)

```json
{
  "taxaBase": "18.00",
  "valorPorKm": "0.035",
  "valorPorKg": "2.50",
  "fatorRodoviario": "1.3",
  "pesoMaximoKg": "10",
  "kmPorDiaUtil": "800"
}
```

---

## 20. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Projeto multimódulo e `despacha-spi` | O contrato compila sem dependências |
| 2 | Plugin Rota Postal e bateria de testes de contrato | T06–T08 verdes |
| 3 | Plugins Jato Expresso e Ponto Retira | T09–T12 verdes |
| 4 | Núcleo: peso, CEP, frete grátis, ordenação, destaques | T01–T05 e T13–T16 verdes |
| 5 | `RegistroPlugins`, `ExecutorPlugins` e `Disjuntor` | T17–T23 verdes, com plugins falsos |
| 6 | Persistência e API de lojas, plugins e cotações | T24 verde |
| 7 | Envios | T25 e T26 verdes |
| 8 | Teste de integração com as cotações da seção 15 | Valores idênticos aos do documento |
| 9 | ArchUnit e checagem do Maven | T27 e T28 verdes |
| 10 | Quarto plugin de exemplo, criado sem tocar no núcleo | Cenário de extensibilidade comprovado |

Todas as etapas estão concluídas. O GitHub Actions (`.github/workflows/despacha-microkernel.yml`) roda `./mvnw -B verify` a cada mudança no projeto.

---

## 21. Evolução nas próximas unidades

| Unidade / estilo | Como o Despacha evolui |
|---|---|
| **Extensão do próprio microkernel** | Quarto plugin com a API real de uma transportadora, usando um **adaptador**: o plugin traduz o contrato do Despacha para o da transportadora |
| **U1: baseado em eventos** | Rastreamento: `EnvioCriado`, `EnvioPostado` e `EnvioEntregue` como eventos. A loja e o comprador são avisados sem o núcleo conhecer cada canal |
| **U1: baseado em espaços** | Black Friday: cotações em memória e tabelas dos plugins em grade de dados para aguentar picos |
| **U2: DDD** | `Pacote`, `Peso` e `Cep` como *value objects*. Contextos de Cotação, Envio e Catálogo de Transportadoras |
| **U2: Arquitetura limpa** | O contrato do plugin já é uma porta. As portas de repositório do núcleo completam a separação |
| **U3: APIs** | Plugins que chamam APIs REST de transportadoras, e **webhooks** para receber atualizações de rastreamento |
| **U4: microsserviços** | Plugins pesados viram serviços remotos que implementam o mesmo contrato via HTTP. O núcleo passa a chamar o plugin pela rede, e o desenho continua o mesmo |
| **U4: IA na arquitetura** | Gerar o esqueleto de um plugin novo a partir da documentação da API da transportadora e revisá-lo contra o contrato |

---

## 22. Glossário

| Termo | Significado |
|---|---|
| Núcleo (*core system*) | Parte estável do sistema, com o fluxo que não muda quando entra uma variação |
| Plugin | Módulo independente que estende o núcleo por um contrato |
| Contrato (SPI) | *Service Provider Interface*: a interface que o núcleo define e os plugins implementam |
| Registro de plugins | Componente que sabe quais plugins existem e onde encontrá-los |
| `ServiceLoader` | Mecanismo padrão do Java para descobrir implementações de uma interface no classpath |
| Peso cubado | Peso equivalente ao volume do pacote, usado porque caixas grandes ocupam espaço mesmo sendo leves |
| Peso taxado | O maior entre o peso real e o cubado. É o peso cobrado |
| Disjuntor (*circuit breaker*) | Mecanismo que para de chamar um componente que falha seguidamente, por um tempo, para não travar o sistema |
| Interface selada | Interface Java que lista exatamente quais classes podem implementá-la |
| Adaptador | Componente que traduz um contrato em outro, usado para encaixar uma API externa no contrato do plugin |

---

## 23. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo microkernel: núcleo, plugins, registro, contratos e características do estilo).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1 (cenários de atributos de qualidade).
- NEWMAN, S. *Building Microservices* (Unidade 4, para a evolução dos plugins para serviços remotos).

**Normas e guias**

- Java SE 21, `java.util.ServiceLoader`: https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/ServiceLoader.html
- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- OWASP Top Ten: https://owasp.org/www-project-top-ten/
- OWASP Dependency-Check: https://owasp.org/www-project-dependency-check/
- ArchUnit, guia do usuário: https://www.archunit.org/userguide/html/000_Index.html

---

## 24. Como rodar

Pré-requisito: JDK 21. O Maven vem pelo *wrapper*.

```bash
./mvnw verify                                  # todos os módulos, testes, ArchUnit, enforcer e cobertura
./mvnw install -DskipTests                     # instala os módulos no repositório local
./mvnw -pl despacha-app spring-boot:run        # sobe em http://localhost:8080 com o perfil dev
```

O perfil `dev` usa H2 em memória e carrega a loja da seção 15 (id 1) com as três transportadoras ativas e a regra de frete grátis. A cotação A sai assim:

```bash
curl -X POST localhost:8080/api/v1/lojas/1/cotacoes -H 'Content-Type: application/json' \
  -d '{"cepDestino":"40140110","valorPedido":249.90,"pacote":{"comprimentoCm":30,"larguraCm":20,"alturaCm":15,"pesoRealKg":1.80}}'
```

| Endereço | O que tem |
|---|---|
| `/swagger-ui.html` | Documentação da API (springdoc) |
| `/h2-console` | Console do banco no perfil dev (`jdbc:h2:mem:despacha`, usuário `sa`) |
| `/actuator/health` | Saúde da aplicação |
| `/api/v1/plugins/saude` | Disjuntores de cada plugin |

No perfil `prod`, a aplicação lê `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` e `DESPACHA_CHAVE_CONFIGURACAO` (chave AES de 16, 24 ou 32 bytes em Base64).

**Para criar uma transportadora nova:** copie um módulo de `plugins/`, troque o pacote, implemente `PluginTransportadora`, declare a classe em `META-INF/services/br.pucminas.despacha.spi.PluginTransportadora`, estenda `ContratoPluginTest` nos testes e inclua o módulo em `plugins/pom.xml` e como dependência `runtime` em `despacha-app/pom.xml`.

---

## 25. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Ordem dos resultados por plugin | A ordem de ativação na loja | É a ordem dos exemplos da seção 15 e não depende do nome |
| Desempate final da ordenação | Depois do nome da transportadora, o nome do serviço | A ordem fica sempre determinística |
| Plugin que responde `Atende` só com opções inválidas | Resultado `FALHOU`, com aviso "devolveu uma resposta inválida" | Para o checkout é o mesmo que falhar. Não conta para o disjuntor, que mede disponibilidade |
| Plugin suspenso pelo disjuntor | Resultado `SUSPENSO`, duração 0 e aviso | O histórico mostra por que a transportadora ficou de fora |
| Meio-aberto do disjuntor | Só uma chamada de teste passa por vez | Evita que várias cotações simultâneas batam num plugin que talvez ainda esteja fora |
| Motivo de `NaoAtende` | Limitado a 255 caracteres; vazio vira "Não atende" | Protege a coluna `motivo` de um plugin prolixo |
| Envio com plugin suspenso ou fora do ar | 502, pela mesma regra de tempo limite e disjuntor da cotação | Não há outra opção para cair, como diz a seção 16 |
| Duas requisições de envio para a mesma cotação | A restrição `UNIQUE (cotacao_id)` decide; quem perde pede ao plugin para cancelar o envio que criou e recebe 409 | RN17 sem deixar envio órfão na transportadora |
| Configuração usada no envio e no cancelamento | A configuração atual da loja para aquele plugin, mesmo se ele foi desativado depois da cotação | A cotação congelada continua honrada (RN17) |
| CEP de origem da loja | Validado no cadastro (422 se não estiver na tabela) | Sem isso, nenhuma cotação da loja funcionaria |
| Faixas de CEP | 32 cidades: as 27 capitais e algumas do interior, com faixas simplificadas. A sobreposição é verificada na inicialização | A seção 15 só precisa de três cidades; as outras deixam a API utilizável |
| Data do código de rastreio | Fuso `America/Sao_Paulo` | A data impressa na etiqueta é a do Brasil |
| `GET /lojas/{id}` | Acrescentado | O `Location` do cadastro precisa apontar para algum lugar |
| Logs do núcleo | `System.Logger` do próprio Java | O núcleo não pode depender de biblioteca de log; o Spring Boot encaminha esses registros para o log da aplicação |

