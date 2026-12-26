# Plantão: painel de pronto atendimento com classificação de risco (padrão MVVM)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 2 – Padrão MVVM**
> Segundo backend da Unidade 2. O domínio segue os sistemas de gestão de pronto atendimento que já existem no mercado: o paciente chega, passa pela triagem, recebe uma cor de prioridade e espera ser chamado, enquanto a equipe acompanha tudo num painel que se atualiza sozinho. O nome "Plantão", a unidade de saúde e os pacientes deste documento são fictícios.
> **Tecnologias:** Spring Boot, Vaadin Flow (telas escritas em Java, no próprio backend), PostgreSQL e Docker Compose.
> **Repositório só de backend:** não existe módulo de front-end. A tela é escrita em Java, dentro da mesma aplicação, e o Vaadin gera o código do navegador durante o build do próprio projeto Maven.

**Status:** implementado. As dez etapas do [plano](#21-plano-de-implementação) estão concluídas, com 106 testes verdes e os casos T01 a T22 cobertos. Os testes de integração rodam contra PostgreSQL de verdade (Testcontainers), com a aplicação conectada pelo seu próprio usuário de banco; as Views são testadas no servidor com Karibu Testing, sem navegador; as regras de dependência da seção 13 são verificadas pelo ArchUnit; e o roteiro da seção 20.6 foi repetido no Compose. Para rodar, veja [Como rodar](#25-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#26-decisões-de-implementação).

> **Aviso:** o Protocolo de Manchester é uma metodologia com direitos e treinamento próprios. O Plantão **não implementa** os fluxogramas de decisão do protocolo: ele registra a cor que o enfermeiro definiu na triagem e usa os tempos-alvo de cada cor para ordenar e alertar. A decisão clínica é sempre do profissional.

---

## English

**Plantão** is a live dashboard for emergency care units. Nurses record each patient's triage color, the queue is ordered by risk and target time, and every open screen updates instantly: the staff panel, the triage form and the waiting room TV.

**Tech stack:** Java 21, Spring Boot, Vaadin Flow, PostgreSQL, Karibu Testing, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Real-time screens:** server push updates every open view after each committed change.
- **Alerts** for patients who have waited longer than the target time for their color.
- **Safe concurrent calls:** optimistic locking prevents two doctors from calling the same patient.
- **Privacy:** personal data is encrypted with AES-GCM, the TV shows no personal data, and the application's database user cannot change the audit trail.
- **ViewModels in plain Java,** testable without a browser or a server.
- **106 automated tests** for the model, ViewModels, views, integration and architecture.

The system records the color chosen by the nurse. It does not make clinical decisions.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify          # all tests
cp .env.exemplo .env   # then change the passwords and generate the key: openssl rand -base64 32
docker compose up --build
```

Open `http://localhost:8080` and sign in as `recepcao`, `enfermeiro`, `helena`, `coordenador` or `tv`, with the password from `SENHA_INICIAL`.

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
7. [O padrão MVVM](#7-o-padrão-mvvm)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [Os ViewModels](#9-os-viewmodels)
10. [As Views e o vínculo de dados](#10-as-views-e-o-vínculo-de-dados)
11. [O modelo](#11-o-modelo)
12. [ADR-U2-02: MVVM com Vaadin no próprio backend](#12-adr-u2-02-mvvm-com-vaadin-no-próprio-backend)
13. [Estrutura de pacotes](#13-estrutura-de-pacotes)
14. [Ciclo de vida do atendimento](#14-ciclo-de-vida-do-atendimento)
15. [Telas e rotas](#15-telas-e-rotas)
16. [Exemplo completo: uma noite de sexta na UPA](#16-exemplo-completo-uma-noite-de-sexta-na-upa)
17. [Tratamento de erros](#17-tratamento-de-erros)
18. [Segurança e LGPD](#18-segurança-e-lgpd)
19. [Estratégia de testes](#19-estratégia-de-testes)
20. [Como rodar com Docker](#20-como-rodar-com-docker)
21. [Plano de implementação](#21-plano-de-implementação)
22. [Ponte para os próximos padrões](#22-ponte-para-os-próximos-padrões)
23. [Glossário](#23-glossário)
24. [Referências](#24-referências)
25. [Como rodar](#25-como-rodar)
26. [Decisões de implementação](#26-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Num pronto atendimento, a ordem de atendimento **não é a ordem de chegada**. Cada paciente passa pela **triagem** com um enfermeiro, que avalia a queixa e os sinais vitais e define uma **cor de prioridade**. Cada cor tem um **tempo-alvo** máximo de espera:

| Cor | Prioridade | Tempo-alvo |
|---|---|---|
| Vermelho | Emergência | imediato (vai direto para a sala de emergência) |
| Laranja | Muito urgente | 10 min |
| Amarelo | Urgente | 60 min |
| Verde | Pouco urgente | 120 min |
| Azul | Não urgente | 240 min |

Sem um sistema, a equipe usa fichas de papel numa caixinha por cor. Ninguém vê com facilidade quem está esperando há mais tempo do que deveria. Um paciente laranja pode ficar esquecido atrás de uma pilha de fichas, e um paciente que piora na sala de espera não é reavaliado a tempo.

### 1.2 Proposta

O **Plantão** é um conjunto de **painéis ao vivo**, abertos o plantão inteiro:

- **Painel da equipe:** fila ordenada por risco, cronômetro de espera de cada paciente, destaque para quem passou do tempo-alvo, consultórios livres e ocupados, e o botão "chamar próximo";
- **Tela de triagem:** registro da cor, dos sinais vitais e da queixa, e reclassificação;
- **TV da sala de espera:** a última senha chamada e o consultório, sem nenhum dado pessoal;
- **Indicadores do plantão:** espera média por cor e percentual atendido dentro do tempo-alvo.

Quando algo muda (uma triagem concluída, um paciente chamado, uma reclassificação), **todas as telas abertas** mudam sozinhas, na hora.

### 1.3 O que vem do mercado

| Funcionalidade comum em sistemas de pronto atendimento | No Plantão (MVP) |
|---|---|
| Registro da classificação de risco por cor | Sim |
| Fila ordenada por prioridade e tempo | Sim |
| Cronômetro e alerta de tempo-alvo estourado | Sim |
| Reclassificação com histórico | Sim |
| Chamada de senha na TV da sala de espera | Sim |
| Controle de consultórios | Sim |
| Indicadores de tempo de espera por cor | Sim |
| Prontuário eletrônico, prescrição, exames | Não |
| Fluxogramas oficiais do Protocolo de Manchester | Não (licenciados; ver aviso no topo) |
| Integração com o sistema do SUS | Não |

---

## 2. Atores

| Ator | Tela | Responsabilidades |
|---|---|---|
| **Recepção** | Recepção | Registra a chegada e gera a senha |
| **Enfermeiro de triagem** | Triagem | Classifica, reclassifica e reavalia pacientes |
| **Médico** | Painel da equipe | Chama o próximo paciente para o seu consultório e encerra o atendimento |
| **Coordenador do plantão** | Painel e indicadores | Abre e fecha consultórios, acompanha os alertas e os indicadores |
| **Pacientes e acompanhantes** | TV da sala de espera | Veem a senha chamada e o consultório |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Recepção, triagem, fila, chamada, encerramento e reclassificação
- Consultórios abertos, ocupados, fechados e "médico deslocado para a sala de emergência"
- Painéis ao vivo, atualizados por *server push*
- Indicadores do plantão
- Aplicação única Spring Boot com Vaadin Flow, sem módulo de front-end

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Prontuário, prescrição e exames | Outro sistema, muito maior |
| Fluxogramas oficiais do protocolo | Licenciados. O sistema registra a decisão do enfermeiro |
| Integração com sistemas públicos de saúde | Integração externa |
| Vários servidores da aplicação ao mesmo tempo | Vaadin guarda o estado da tela no servidor. Ver seção 12 |

---

## 4. Requisitos funcionais

| ID | Requisito | Ator | Prioridade |
|---|---|---|---|
| RF01 | Registrar chegada e gerar senha | Recepção | M |
| RF02 | Classificar o paciente: cor, queixa principal, sinais vitais | Enfermeiro | M |
| RF03 | Reclassificar o paciente, com justificativa | Enfermeiro | M |
| RF04 | Ver a fila ordenada, com o tempo de espera de cada paciente | Médico e coordenador | M |
| RF05 | Destacar quem passou do tempo-alvo e gerar alerta de reavaliação | Sistema | M |
| RF06 | Chamar o próximo paciente para um consultório | Médico | M |
| RF07 | Encerrar o atendimento (alta, internação, transferência, evasão) | Médico | M |
| RF08 | Abrir, fechar e deslocar consultórios | Coordenador | M |
| RF09 | Mostrar a senha chamada e o consultório na TV, com aviso sonoro | Sistema | M |
| RF10 | Mostrar indicadores do plantão | Coordenador | M |
| RF11 | Ver o histórico completo de um atendimento | Coordenador | S |

---

## 5. Regras de negócio

### Fila

- **RN01: ordem da fila.** Primeiro por **cor** (laranja, amarelo, verde, azul), depois por **horário em que o paciente entrou na cor atual**, do mais antigo para o mais novo.
- **RN02: vermelho não entra na fila.** Paciente vermelho vai direto para a **sala de emergência**, que tem equipe própria. Ele aparece no painel numa faixa separada, sem cronômetro de fila.
- **RN03: tempo de espera.** Contado a partir do fim da triagem. É exibido em minutos e atualizado a cada 15 segundos.

### Tempo-alvo e alertas

- **RN04: estouro.** Um paciente está **fora do tempo-alvo** quando o tempo desde que entrou na cor atual passa do tempo-alvo dessa cor.
- **RN05: sinal de atenção.** Ao chegar a **80% do tempo-alvo**, a linha do paciente fica em destaque de atenção.
- **RN06: reavaliação.** Ao estourar o tempo-alvo, o sistema gera um **alerta de reavaliação** para a triagem. O enfermeiro reavalia e mantém ou muda a cor. A reavaliação fica registrada.

### Reclassificação

- **RN07: reclassificar.** Exige justificativa. Se a cor ficar **mais grave**, o paciente passa a contar o tempo-alvo **a partir da reclassificação**, com o tempo-alvo da nova cor, e entra na fila na posição da nova cor. Se ficar **menos grave**, mantém o horário original de entrada na fila.
- **RN08: piora para vermelho.** Reclassificar para vermelho tira o paciente da fila e o envia para a sala de emergência.

### Consultórios e chamada

- **RN09: chamada.** "Chamar próximo" num consultório livre chama o **primeiro da fila** e ocupa o consultório. O médico pode chamar outro paciente da fila, mas precisa informar o motivo (por exemplo, "paciente pediátrico, consultório 1 é o pediátrico").
- **RN10: não comparecimento.** Paciente chamado 3 vezes, com 2 minutos entre chamadas, sem comparecer, é marcado como **evasão**.
- **RN11: consultório deslocado.** O coordenador pode marcar que o médico de um consultório foi deslocado para a sala de emergência. O consultório fica indisponível até ele voltar, e o painel mostra isso.

### Indicadores

- **RN12: indicadores do plantão.** Por cor: quantidade atendida, espera média (do fim da triagem até a chamada) e percentual chamado dentro do tempo-alvo. No total: percentual geral dentro do tempo-alvo e maior espera do plantão.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Atualidade: todos veem a mesma fila**

| Parte | Valor |
|---|---|
| Fonte | Enfermeiro de triagem |
| Estímulo | Conclui a classificação de um paciente laranja |
| Artefato | Painéis abertos |
| Ambiente | Plantão com 6 telas abertas |
| Resposta | O paciente aparece no topo da fila em todos os painéis, sem ninguém recarregar a página |
| Medida | Em menos de 1 segundo |

**Testabilidade: a lógica da tela sem a tela**

| Parte | Valor |
|---|---|
| Fonte | Desenvolvedor |
| Estímulo | Testar "a linha fica em atenção aos 80% e em estouro aos 100% do tempo-alvo" |
| Artefato | `LinhaFilaViewModel` |
| Ambiente | Teste unitário |
| Resposta | O teste avança um relógio falso e verifica as propriedades do ViewModel |
| Medida | Sem navegador, sem Vaadin, sem banco, em milissegundos |

**Disponibilidade: o painel não pode travar**

| Parte | Valor |
|---|---|
| Fonte | Falha de rede |
| Estímulo | A conexão de uma TV cai por 30 segundos |
| Artefato | TV da sala de espera |
| Ambiente | Plantão |
| Resposta | A TV reconecta sozinha e mostra o estado atual, sem precisar de alguém para recarregar |
| Medida | Reconexão automática em menos de 10 segundos depois que a rede volta |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Legibilidade | Cores com contraste suficiente e, além da cor, um texto ("LARANJA") e um ícone, para pessoas com daltonismo |
| Auditoria | Toda classificação, reclassificação, chamada e encerramento registra quem fez e quando |
| Privacidade (LGPD) | Dados de saúde são dados sensíveis. A TV não mostra nome nem queixa (seção 18) |
| Disponibilidade | O plantão funciona 24 horas. Publicações fora do horário de pico, e as telas reconectam sozinhas |

---

## 7. O padrão MVVM

### 7.1 O padrão

O **Model-View-ViewModel** foi criado na Microsoft, em 2005, para as interfaces do WPF. Ele resolve um problema que o MVC deixa em aberto em telas muito interativas: **onde fica o estado da tela** e **quem mantém a tela sincronizada com ele**.

| Papel | Responsabilidade | No Plantão |
|---|---|---|
| **Model** | Dados e regras do domínio | Atendimento, triagem, consultório, regras de fila e de tempo-alvo |
| **ViewModel** | O **estado da tela** e a **lógica de apresentação**: propriedades prontas para exibir (inclusive calculadas) e **comandos** que a tela pode disparar. Não conhece a tela | `PainelFilaViewModel`, `LinhaFilaViewModel`, `TvSalaEsperaViewModel` |
| **View** | Desenha os componentes e **se liga** (*binding*) às propriedades e comandos do ViewModel. Quase não tem código | `PainelFilaView`, `TvSalaEsperaView` |

O mecanismo central é o **vínculo de dados** (*data binding*): a View declara "este texto mostra a propriedade `tempoEspera` desta linha" e, quando a propriedade muda, o texto muda sozinho. Ninguém precisa "escolher a tela de novo", como faz o controller no MVC.

### 7.2 MVC e MVVM lado a lado

| | MVC (Navalha) | MVVM (Plantão) |
|---|---|---|
| Quem recebe a ação do usuário | Controller | View, que chama um **comando** do ViewModel |
| Quem guarda o estado da tela | Ninguém: a cada requisição a tela é gerada de novo | O **ViewModel**, que vive enquanto a tela está aberta |
| Como a tela muda | O controller escolhe uma View e a página (ou fragmento) é gerada de novo | A View observa o ViewModel e muda sozinha |
| Dados da tela | Um "pacote" montado a cada requisição | Propriedades observáveis, que mudam ao longo do tempo |
| Lógica de apresentação | Espalhada entre controller e template | Concentrada no ViewModel, testável |
| Melhor para | Telas de formulário, navegação por páginas | Telas abertas por muito tempo, muito interativas, com dados mudando sozinhos |

No Navalha, a seção 7.3 já apontava o "pacote de dados da tela" como a semente do ViewModel. Aqui ele ganha vida própria: tem estado, muda com o tempo, avisa quando muda e recebe comandos.

### 7.3 Regras do MVVM no Plantão

| Regra | Por quê |
|---|---|
| **O ViewModel não importa nada do Vaadin** | Assim ele é testável sem tela e poderia servir a outra tecnologia de tela |
| **A View não tem regra** | Ela só liga propriedades e comandos. Nada de `if (minutos > 10)` na View |
| **O ViewModel não acessa o banco** | Ele chama serviços do modelo e reage a eventos do modelo |
| **Propriedades calculadas ficam no ViewModel** | "Estourou o tempo-alvo?", "cor do destaque", "texto do cronômetro" |
| **Um ViewModel por tela aberta** | Cada painel aberto tem o seu estado (filtros, seleção), mas todos observam o mesmo modelo |
| **Tempo vem de um relógio injetado** | Testes controlam o tempo |

### 7.4 E onde fica o navegador?

O Vaadin Flow mantém, **no servidor**, uma árvore de componentes para cada tela aberta. O navegador é um "terminal" que desenha o que o servidor manda e devolve os cliques. Quando um componente muda no servidor, o Vaadin envia só a diferença ao navegador por uma conexão permanente (WebSocket, com *server push*).

Por isso o MVVM inteiro (Model, ViewModel e View) é **código Java no backend**, e o repositório continua sendo só de backend.

---

## 8. Visão arquitetural da solução

### 8.1 Componentes

```mermaid
flowchart TB
    subgraph nav [Navegadores - recepção, triagem, consultórios, coordenação, TV]
        b1([Tela 1])
        b2([Tela 2])
        b3([TV])
    end

    subgraph app ["Plantão (aplicação única Spring Boot + Vaadin Flow)"]
        direction TB
        subgraph V [View - componentes Vaadin em Java]
            vp[PainelFilaView]
            vt[TriagemView]
            vr[RecepcaoView]
            vtv[TvSalaEsperaView]
            vi[IndicadoresView]
        end
        subgraph VM [ViewModel - Java puro]
            mp[PainelFilaViewModel]
            ml[LinhaFilaViewModel]
            mc[ConsultorioViewModel]
            mt[TriagemViewModel]
            mr[RecepcaoViewModel]
            mtv[TvSalaEsperaViewModel]
            mi[IndicadoresViewModel]
        end
        subgraph M [Model]
            sv["ServicoAtendimento<br/>OrdenadorFila<br/>PoliticaTempoAlvo<br/>CalculadoraIndicadores"]
            ent["Entidades<br/>Paciente, Atendimento, Triagem,<br/>Reclassificacao, Consultorio, Chamada"]
            bus["Barramento de eventos do modelo<br/>(publica mudanças para os ViewModels)"]
            rel["Relógio"]
            rep[Repositórios]
        end
    end
    pg[(PostgreSQL)]

    b1 & b2 & b3 <-->|"WebSocket (server push)"| V
    vp -->|"vínculo de dados<br/>e comandos"| mp
    vp --> ml & mc
    vt --> mt
    vr --> mr
    vtv --> mtv
    vi --> mi
    mp & mt & mr & mtv & mi -->|comandos| sv
    bus -->|eventos| mp & mtv & mi
    rel -->|"tique a cada 15 s"| mp
    sv --> ent
    sv --> bus
    sv --> rep --> pg
```

**Setas permitidas:** View → ViewModel, ViewModel → Model. O Model avisa os ViewModels por **eventos**, sem conhecê-los. O ViewModel avisa a View por **propriedades observáveis**, sem conhecê-la. **Nunca:** View → Model, ViewModel → View, Model → ViewModel por chamada direta.

### 8.2 Diagrama de entidades: ViewModels e o mecanismo de vínculo

```mermaid
classDiagram
    direction LR

    class Propriedade~T~ {
        <<observável>>
        -T valor
        -List~Consumer~T~~ ouvintes
        +get() T
        +definir(T novo)
        +observar(Consumer~T~ ouvinte) Assinatura
    }
    class ListaObservavel~T~ {
        <<observável>>
        -List~T~ itens
        +itens() List~T~
        +substituir(List~T~ novos)
        +observar(Consumer~List~T~~ ouvinte) Assinatura
    }
    class Comando {
        <<interface>>
        +executar()
        +habilitado() Propriedade~Boolean~
    }

    class PainelFilaViewModel {
        +ListaObservavel~LinhaFilaViewModel~ fila
        +ListaObservavel~ConsultorioViewModel~ consultorios
        +ListaObservavel~AlertaViewModel~ alertas
        +Propriedade~Integer~ totalAguardando
        +Propriedade~String~ maiorEspera
        +Propriedade~Map~ contagemPorCor
        +Propriedade~Cor~ filtroCor
        +chamarProximo(consultorioId) Comando
        +chamarEspecifico(consultorioId, atendimentoId, motivo) Comando
        +aoEventoDoModelo(EventoFila)
        +aoTique(Instant agora)
    }
    class LinhaFilaViewModel {
        +String atendimentoId
        +String senha
        +String nomeExibicao
        +Propriedade~Cor~ cor
        +Propriedade~String~ queixa
        +Propriedade~Integer~ minutosNaCor
        +Propriedade~String~ textoEspera
        +Propriedade~Integer~ tempoAlvoMin
        +Propriedade~Situacao~ situacao
        +Propriedade~Integer~ percentualDoAlvo
        +recalcular(Instant agora)
    }
    class ConsultorioViewModel {
        +String id
        +String nome
        +Propriedade~EstadoConsultorio~ estado
        +Propriedade~String~ pacienteAtual
        +Propriedade~String~ desde
        +Propriedade~Boolean~ podeChamar
    }
    class TvSalaEsperaViewModel {
        +Propriedade~String~ senhaAtual
        +Propriedade~String~ consultorioAtual
        +ListaObservavel~String~ ultimasChamadas
        +Propriedade~Boolean~ tocarAviso
    }
    class TriagemViewModel {
        +Propriedade~String~ queixa
        +Propriedade~Cor~ corEscolhida
        +Propriedade~SinaisVitais~ sinais
        +Propriedade~String~ justificativa
        +Propriedade~Boolean~ exigeJustificativa
        +Propriedade~List~String~~ erros
        +classificar() Comando
        +reclassificar() Comando
    }
    class IndicadoresViewModel {
        +ListaObservavel~LinhaIndicador~ porCor
        +Propriedade~String~ percentualNoPrazo
        +Propriedade~String~ maiorEspera
    }
    class Situacao {
        <<enumeration>>
        NO_PRAZO
        ATENCAO
        FORA_DO_PRAZO
    }

    PainelFilaViewModel *-- LinhaFilaViewModel
    PainelFilaViewModel *-- ConsultorioViewModel
    PainelFilaViewModel ..> Comando
    TriagemViewModel ..> Comando
    LinhaFilaViewModel --> Situacao
    PainelFilaViewModel ..> Propriedade~T~
    PainelFilaViewModel ..> ListaObservavel~T~
    LinhaFilaViewModel ..> Propriedade~T~
```

**Como ler:**

- `Propriedade<T>` e `ListaObservavel<T>` são o **mecanismo de vínculo**: classes Java pequenas e próprias do projeto, sem Vaadin, que avisam os ouvintes quando o valor muda.
- `LinhaFilaViewModel` tem propriedades **brutas** (`minutosNaCor`, `tempoAlvoMin`) e **calculadas** (`textoEspera`, `situacao`, `percentualDoAlvo`). As calculadas são atualizadas por `recalcular(agora)`, chamado a cada tique do relógio.
- `nomeExibicao` não é o nome completo: no painel da equipe é o nome social ou o primeiro nome mais as iniciais, e na TV nem existe (seção 18).

### 8.3 Diagrama de entidades do modelo

```mermaid
classDiagram
    direction LR

    class Paciente {
        +UUID id
        +String nome
        +String nomeSocial
        +LocalDate nascimento
        +String cpf
        +String cns
    }
    class Atendimento {
        +UUID id
        +String senha
        +Instant chegada
        +Cor cor
        +Instant entradaNaCor
        +StatusAtendimento status
        +UUID consultorioId
        +Instant chamadoEm
        +int tentativasDeChamada
        +Desfecho desfecho
        +classificar(Triagem, Instant)
        +reclassificar(Cor, String justificativa, Instant)
        +chamar(Consultorio, Instant)
        +registrarNaoComparecimento(Instant)
        +encerrar(Desfecho, Instant)
        +minutosNaCor(Instant agora) long
        +foraDoTempoAlvo(Instant agora) boolean
    }
    class Triagem {
        +UUID id
        +String queixaPrincipal
        +SinaisVitais sinais
        +Cor cor
        +String enfermeiro
        +Instant concluidaEm
    }
    class SinaisVitais {
        <<value>>
        +Integer pressaoSistolica
        +Integer pressaoDiastolica
        +Integer frequenciaCardiaca
        +Integer saturacao
        +BigDecimal temperatura
        +Integer dor
    }
    class Reclassificacao {
        +Cor de
        +Cor para
        +String justificativa
        +String enfermeiro
        +Instant em
    }
    class Consultorio {
        +UUID id
        +String nome
        +EstadoConsultorio estado
        +UUID atendimentoAtual
        +ocupar(UUID atendimento)
        +liberar()
        +deslocar()
        +retornar()
    }
    class Cor {
        <<enumeration>>
        VERMELHO(0)
        LARANJA(10)
        AMARELO(60)
        VERDE(120)
        AZUL(240)
        +int tempoAlvoMin
        +boolean maisGraveQue(Cor)
    }
    class OrdenadorFila {
        <<serviço do modelo>>
        +ordenar(List~Atendimento~) List~Atendimento~
    }
    class PoliticaTempoAlvo {
        <<serviço do modelo>>
        +situacao(Atendimento, Instant) Situacao
        +precisaReavaliar(Atendimento, Instant) boolean
    }
    class ServicoAtendimento {
        <<serviço do modelo>>
        +registrarChegada(...)
        +classificar(...)
        +reclassificar(...)
        +chamarProximo(consultorioId)
        +encerrar(...)
        +filaAtual() List~Atendimento~
    }
    class EventoFila {
        <<sealed>>
    }

    Paciente "1" --> "*" Atendimento
    Atendimento "1" *-- "1" Triagem
    Atendimento "1" *-- "*" Reclassificacao
    Triagem *-- SinaisVitais
    Atendimento --> Cor
    Atendimento "*" --> "0..1" Consultorio
    ServicoAtendimento ..> OrdenadorFila
    ServicoAtendimento ..> PoliticaTempoAlvo
    ServicoAtendimento ..> EventoFila : publica
```

`EventoFila` é uma interface selada com os casos `PacienteClassificado`, `PacienteReclassificado`, `PacienteChamado`, `AtendimentoEncerrado`, `ConsultorioAlterado` e `ReavaliacaoNecessaria`. É assim que o modelo avisa os ViewModels sem conhecê-los.

### 8.4 Diagrama de entidades persistidas

```mermaid
erDiagram
    PACIENTE ||--o{ ATENDIMENTO : tem
    ATENDIMENTO ||--|| TRIAGEM : recebe
    ATENDIMENTO ||--o{ RECLASSIFICACAO : sofre
    ATENDIMENTO ||--o{ CHAMADA : registra
    CONSULTORIO ||--o{ CHAMADA : recebe
    ATENDIMENTO ||--o{ EVENTO_AUDITORIA : gera
    USUARIO ||--o{ EVENTO_AUDITORIA : executa

    PACIENTE {
        uuid id PK
        varchar nome_cifrado
        varchar nome_social
        date nascimento
        varchar cpf_cifrado
        char cpf_hash UK
        varchar cns
    }
    ATENDIMENTO {
        uuid id PK
        uuid paciente_id FK
        varchar senha
        date data_plantao
        timestamptz chegada
        varchar cor
        timestamptz entrada_na_cor
        varchar status
        uuid consultorio_id FK
        timestamptz chamado_em
        smallint tentativas_chamada
        varchar desfecho
        timestamptz encerrado_em
        bigint versao
    }
    TRIAGEM {
        uuid id PK
        uuid atendimento_id FK
        varchar queixa_principal
        smallint pa_sistolica
        smallint pa_diastolica
        smallint fc
        smallint saturacao
        decimal temperatura
        smallint dor
        varchar cor
        varchar enfermeiro
        timestamptz concluida_em
    }
    RECLASSIFICACAO {
        uuid id PK
        uuid atendimento_id FK
        varchar cor_de
        varchar cor_para
        varchar justificativa
        varchar enfermeiro
        timestamptz em
    }
    CONSULTORIO {
        uuid id PK
        varchar nome UK
        varchar estado
        uuid atendimento_atual
        bigint versao
    }
    CHAMADA {
        uuid id PK
        uuid atendimento_id FK
        uuid consultorio_id FK
        smallint tentativa
        varchar motivo_fora_da_ordem
        varchar medico
        timestamptz em
    }
    USUARIO {
        uuid id PK
        varchar login UK
        varchar nome
        varchar perfil
        varchar senha_hash
    }
    EVENTO_AUDITORIA {
        bigint id PK
        uuid atendimento_id FK
        uuid usuario_id FK
        varchar acao
        jsonb detalhe
        timestamptz em
    }
```

**Restrições de banco:**

- `ATENDIMENTO`: `UNIQUE (data_plantao, senha)`. A senha reinicia a cada dia.
- `CONSULTORIO.atendimento_atual`: único quando preenchido. Um paciente não ocupa dois consultórios.
- `ATENDIMENTO.versao` e `CONSULTORIO.versao`: bloqueio otimista. Dois médicos que clicam "chamar próximo" ao mesmo tempo não chamam o mesmo paciente (seção 11.3).
- `EVENTO_AUDITORIA`: só inserção. O usuário de banco da aplicação não tem permissão de `UPDATE` nem `DELETE` nessa tabela.

### 8.5 Sequência: a triagem classifica e todos os painéis mudam

```mermaid
sequenceDiagram
    autonumber
    actor E as Enfermeiro
    participant TV as TriagemView
    participant TVM as TriagemViewModel
    participant S as ServicoAtendimento (Model)
    participant DB as PostgreSQL
    participant B as Barramento de eventos
    participant PVM as PainelFilaViewModel (uma por tela aberta)
    participant PV as PainelFilaView
    participant N as Navegadores

    E->>TV: escolhe LARANJA, preenche sinais, clica "Classificar"
    TV->>TVM: comando classificar()
    TVM->>TVM: valida campos (propriedade "erros")
    TVM->>S: classificar(atendimento, triagem)
    S->>DB: grava triagem, cor e auditoria
    S->>B: publica PacienteClassificado
    B-->>PVM: aoEventoDoModelo(evento)
    PVM->>S: filaAtual()
    PVM->>PVM: monta LinhaFilaViewModels, ordena, recalcula contadores
    PVM-->>PV: propriedades e listas mudam (ouvintes)
    PV->>PV: ui.access(): atualiza a grade
    PV-->>N: server push só com a diferença
    TVM-->>TV: limpa o formulário (propriedades voltam ao vazio)
```

O enfermeiro não espera os painéis: o passo 4 responde logo, e a atualização das outras telas acontece em seguida, em segundo plano.

---

## 9. Os ViewModels

### 9.1 `LinhaFilaViewModel`: propriedades calculadas

```java
public final class LinhaFilaViewModel {

    private final Propriedade<Integer> minutosNaCor = new Propriedade<>(0);
    private final Propriedade<String> textoEspera = new Propriedade<>("");
    private final Propriedade<Situacao> situacao = new Propriedade<>(Situacao.NO_PRAZO);
    private final Propriedade<Integer> percentualDoAlvo = new Propriedade<>(0);
    private final Propriedade<Cor> cor;
    private Instant entradaNaCor;

    public void recalcular(Instant agora) {
        int minutos = (int) Duration.between(entradaNaCor, agora).toMinutes();
        int alvo = cor.get().tempoAlvoMin();
        int percentual = alvo == 0 ? 100 : minutos * 100 / alvo;

        minutosNaCor.definir(minutos);
        percentualDoAlvo.definir(percentual);
        textoEspera.definir(minutos + " min / alvo " + alvo + " min");
        situacao.definir(percentual > 100 ? Situacao.FORA_DO_PRAZO
                       : percentual >= 80 ? Situacao.ATENCAO
                       : Situacao.NO_PRAZO);           // RN04 e RN05
    }
}
```

`Propriedade.definir` só avisa os ouvintes se o valor **mudou**. Assim, o tique de 15 segundos não manda nada ao navegador quando os minutos não mudaram.

### 9.2 `PainelFilaViewModel`: comandos

```java
public Comando chamarProximo(UUID consultorioId) {
    return Comando.de(
        () -> servico.chamarProximo(consultorioId),
        consultorio(consultorioId).podeChamar());   // o botão fica desabilitado se não puder
}
```

O botão "Chamar próximo" na View só **liga** o clique a esse comando e a propriedade `habilitado()` ao estado do botão. A View não sabe quando um consultório pode chamar: o ViewModel sabe.

### 9.3 Como o ViewModel fica sabendo das mudanças

| Fonte | Mecanismo | O que o ViewModel faz |
|---|---|---|
| Ação de outro usuário em outra tela | Evento do modelo (`PacienteClassificado`, `PacienteChamado`...) pelo barramento | Atualiza a lista e os contadores |
| Passagem do tempo | Relógio com tique a cada 15 s | Chama `recalcular(agora)` em cada linha |
| Ação do próprio usuário | Comando | Chama o modelo. A mudança volta pelo evento, como para as outras telas |

O terceiro ponto é importante: a tela que fez a ação **não** se atualiza "por conta própria". Ela recebe o mesmo evento que as outras. Assim, todas as telas mostram sempre o que o modelo diz.

### 9.4 Ciclo de vida

Cada tela aberta tem a sua instância de ViewModel, criada quando a View é aberta. Ao fechar a aba, a View se desliga (`onDetach`), o ViewModel cancela as assinaturas no barramento e no relógio, e é descartado. Sem isso, cada aba fechada deixaria ouvintes pendurados na memória do servidor.

---

## 10. As Views e o vínculo de dados

### 10.1 Uma View como deve ser

```java
@Route("painel")
@RolesAllowed({"MEDICO", "COORDENADOR"})
public class PainelFilaView extends VerticalLayout {

    private final PainelFilaViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public PainelFilaView(PainelFilaViewModel vm) {
        this.vm = vm;
        Grid<LinhaFilaViewModel> grade = new Grid<>();
        grade.addColumn(LinhaFilaViewModel::senha).setHeader("Senha");
        grade.addComponentColumn(l -> Selos.cor(l.cor())).setHeader("Cor");
        grade.addComponentColumn(l -> Selos.espera(l.textoEspera(), l.situacao())).setHeader("Espera");
        grade.setPartNameGenerator(l -> l.situacao().get().name().toLowerCase());   // CSS por situação

        add(Cabecalho.contadores(vm.totalAguardando(), vm.maiorEspera()), grade, Consultorios.de(vm));

        vinculos.lista(vm.fila(), grade::setItems);
    }

    @Override protected void onAttach(AttachEvent e) { vinculos.ativar(e.getUI()); vm.ativar(); }
    @Override protected void onDetach(DetachEvent e) { vinculos.desativar(); vm.desativar(); }
}
```

A View não tem nenhum `if` de regra. Ela declara o que mostrar e a quais propriedades se ligar.

### 10.2 O adaptador de vínculo e as *threads*

As mudanças do ViewModel podem acontecer em qualquer *thread* (o evento de outra tela, o tique do relógio). O Vaadin exige que componentes só sejam alterados com a sessão da tela travada. A classe `Vinculos`, no pacote da View, resolve isso num lugar só:

```java
public <T> void texto(Propriedade<T> p, HasText alvo) {
    assinaturas.add(p.observar(v -> ui.access(() -> alvo.setText(String.valueOf(v)))));
}
```

`ui.access(...)` coloca a mudança na fila da tela, e o `@Push` do Vaadin envia a diferença ao navegador. **O ViewModel nunca chama `ui.access`**: ele não sabe que existe Vaadin (seção 7.3).

### 10.3 *Server push*

| Item | Configuração |
|---|---|
| Ativação | `@Push` na classe de configuração da aplicação |
| Transporte | WebSocket, com recurso automático para *long polling* se o WebSocket for bloqueado |
| Reconexão | Automática. Depois de reconectar, a View pede ao ViewModel o estado atual |

### 10.4 As telas

| View | ViewModel | Quem usa | Destaques |
|---|---|---|---|
| `RecepcaoView` | `RecepcaoViewModel` | Recepção | Busca de paciente, gera senha |
| `TriagemView` | `TriagemViewModel` | Enfermeiro | Escolha da cor com texto e ícone, sinais vitais, lista de alertas de reavaliação |
| `PainelFilaView` | `PainelFilaViewModel` | Médico e coordenador | Fila, cronômetros, consultórios, alertas |
| `TvSalaEsperaView` | `TvSalaEsperaViewModel` | TV | Senha e consultório em fonte grande, últimas 5 chamadas, aviso sonoro |
| `IndicadoresView` | `IndicadoresViewModel` | Coordenador | Tabela por cor e percentual no prazo |

---

## 11. O modelo

### 11.1 Ordenação da fila

```text
ordenar(atendimentos):
  só os com status AGUARDANDO
  ordenar por (cor.prioridade crescente, entradaNaCor crescente)
```

Com a RN07, um paciente reclassificado para uma cor mais grave ganha `entradaNaCor` = momento da reclassificação. Ele vai para a fila da nova cor e passa a contar o tempo-alvo dela a partir daí.

### 11.2 Por que eventos do modelo, e não consulta periódica

A alternativa seria cada tela perguntar ao banco "mudou alguma coisa?" a cada poucos segundos. Com 6 telas abertas, seriam centenas de consultas por minuto, quase todas inúteis, e ainda com atraso. Com eventos, o modelo avisa **uma vez**, no momento da mudança, e só os ViewModels interessados reagem.

No MVP, o barramento é um publicador em memória do próprio Spring (`ApplicationEventPublisher`), disparado **depois do *commit*** da transação (`@TransactionalEventListener(phase = AFTER_COMMIT)`). Assim, nenhuma tela mostra uma mudança que acabou sendo desfeita.

### 11.3 Dois médicos, um paciente

Dois médicos clicam "chamar próximo" no mesmo segundo, em consultórios diferentes. Os dois leem o mesmo primeiro da fila. O primeiro a gravar muda o `Atendimento` para `CHAMADO` e incrementa a `versao`. O segundo falha no bloqueio otimista. O `ServicoAtendimento` tenta de novo **uma vez**, agora com o próximo da fila, e chama esse paciente. Os dois médicos recebem pacientes diferentes, sem erro na tela.

---

## 12. ADR-U2-02: MVVM com Vaadin no próprio backend

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-13 |
| **Contexto** | As telas do pronto atendimento ficam abertas o plantão inteiro e precisam refletir mudanças de outras pessoas e a passagem do tempo, sem recarga. A lógica de apresentação (cores, alertas, cronômetros) é importante para a segurança do paciente e precisa ser testada. **O repositório do projeto é só de backend**: não pode haver uma aplicação de front-end separada. |
| **Decisão** | Padrão MVVM com **Vaadin Flow**: Views em Java com componentes Vaadin, ViewModels em Java puro com propriedades observáveis próprias, Model com serviços e eventos publicados depois do *commit*. *Server push* por WebSocket. Tudo numa única aplicação Spring Boot. |
| **Alternativas consideradas** | **SPA (React ou Angular) + API REST:** é o MVVM mais comum, mas exige um módulo de front-end separado, o que o repositório não permite. **Thymeleaf + HTMX com *Server-Sent Events* (evolução do Navalha):** cabe no backend, mas o estado da tela ficaria espalhado em fragmentos HTML, sem um ViewModel testável. **Vincular a View direto ao Model, sem ViewModel:** menos classes, mas a lógica de cor e alerta iria para a View e não teria teste sem navegador. |
| **Consequências** | (+) MVVM completo e testável sem sair do Java e do backend. Atualização ao vivo nativa. (−) O Vaadin guarda o estado de cada tela no servidor: memória por tela aberta e necessidade de **sessão fixa** (*sticky session*) se houver mais de uma instância. O barramento em memória só funciona com uma instância. Para escalar horizontalmente, o barramento passaria a usar `LISTEN/NOTIFY` do PostgreSQL ou um broker. Reavaliar se o sistema passar a atender várias unidades de saúde no mesmo servidor. |

---

## 13. Estrutura de pacotes

```
br/pucminas/plantao
├── PlantaoApplication.java              (@Push)
├── ui                                   ← VIEW (única camada que importa com.vaadin)
│   ├── views/        RecepcaoView, TriagemView, PainelFilaView, TvSalaEsperaView, IndicadoresView
│   ├── componentes/  Selos, Cabecalho, Consultorios
│   ├── vinculo/      Vinculos (adaptador Propriedade → componente Vaadin)
│   └── layout/       LayoutPrincipal
├── apresentacao                         ← VIEWMODEL (Java puro)
│   ├── observavel/   Propriedade, ListaObservavel, Comando, Assinatura
│   ├── fila/         PainelFilaViewModel, LinhaFilaViewModel, ConsultorioViewModel, AlertaViewModel
│   ├── triagem/      TriagemViewModel, RecepcaoViewModel
│   ├── tv/           TvSalaEsperaViewModel
│   └── indicadores/  IndicadoresViewModel
├── modelo                               ← MODEL
│   ├── entidades/    Paciente, Atendimento, Triagem, SinaisVitais, Reclassificacao, Consultorio, Cor
│   ├── servicos/     ServicoAtendimento, OrdenadorFila, PoliticaTempoAlvo, CalculadoraIndicadores
│   ├── eventos/      EventoFila e os seus casos
│   ├── relogio/      Relogio (interface) e RelogioSistema
│   └── repositorios/
└── seguranca/        configuração de login e perfis
```

**Regras de dependência** (ArchUnit):

1. Só `ui` importa `com.vaadin`.
2. `apresentacao` não importa `com.vaadin`, `org.springframework.data` nem `modelo.repositorios`.
3. `modelo` não importa `apresentacao` nem `ui`.
4. `ui` não importa `modelo.servicos` nem `modelo.repositorios`: a View só fala com o ViewModel.

---

## 14. Ciclo de vida do atendimento

```mermaid
stateDiagram-v2
    [*] --> AGUARDANDO_TRIAGEM: recepção registra a chegada
    AGUARDANDO_TRIAGEM --> AGUARDANDO: triagem (laranja, amarelo, verde ou azul)
    AGUARDANDO_TRIAGEM --> SALA_DE_EMERGENCIA: triagem vermelha
    AGUARDANDO --> AGUARDANDO: reclassificação (exceto para vermelho)
    AGUARDANDO --> SALA_DE_EMERGENCIA: reclassificação para vermelho
    AGUARDANDO --> CHAMADO: médico chama
    CHAMADO --> EM_ATENDIMENTO: paciente comparece
    CHAMADO --> CHAMADO: nova chamada (até 3)
    CHAMADO --> EVASAO: 3 chamadas sem comparecer (RN10)
    AGUARDANDO --> EVASAO: paciente avisa que vai embora
    EM_ATENDIMENTO --> ENCERRADO: alta, internação ou transferência
    SALA_DE_EMERGENCIA --> ENCERRADO: desfecho da emergência
    ENCERRADO --> [*]
    EVASAO --> [*]
```

---

## 15. Telas e rotas

Como as telas são Vaadin, as "rotas" são endereços de página, e não uma API.

| Rota | View | Perfis |
|---|---|---|
| `/login` | Tela de login | todos |
| `/recepcao` | `RecepcaoView` | RECEPCAO, COORDENADOR |
| `/triagem` | `TriagemView` | ENFERMEIRO, COORDENADOR |
| `/painel` | `PainelFilaView` | MEDICO, COORDENADOR |
| `/indicadores` | `IndicadoresView` | COORDENADOR |
| `/tv` | `TvSalaEsperaView` | TV (usuário técnico da sala de espera) |
| `/actuator/health` | Saúde da aplicação | interno |

---

## 16. Exemplo completo: uma noite de sexta na UPA

### 16.1 O cenário

A **UPA Vila Esperança**, em Belo Horizonte, na sexta-feira **18/12/2026**. Às 19:00 começam a funcionar dois consultórios:

| Consultório | Médico |
|---|---|
| C1 | Dra. Helena |
| C2 | Dr. Otávio |

A sala de emergência tem equipe própria. **Durações médias de atendimento** usadas na simulação: laranja 30 min, amarelo 25 min, verde 20 min, azul 15 min.

**Chegadas** (horário em que a triagem terminou):

| Senha | Iniciais | Cor | Triagem |
|---|---|---|---|
| P01 | A.S. | Amarelo | 19:02 |
| P02 | J.M. | Verde | 19:05 |
| P03 | R.C. | Verde | 19:08 |
| P04 | M.F. | Laranja | 19:10 |
| P05 | L.P. | Azul | 19:15 |
| P06 | C.R. | Amarelo | 19:20 |
| P07 | T.A. | Verde | 19:25 |
| P08 | E.N. | Verde | 19:45 |
| P09 | G.O. | Amarelo | 19:55 |
| P10 | V.B. | Verde | 20:05 |
| P11 | S.D. | Laranja | 20:15 |

**Fatos que mudam a noite:**

- Às 19:40 chega um paciente **vermelho** (acidente de moto). Ele vai direto para a sala de emergência, que pede reforço. O Dr. Otávio termina o atendimento em curso, às **19:55**, e é **deslocado** para a emergência até as **20:40** (RN11). O C2 fica indisponível.
- Às **20:20**, a P08 (verde, dor no peito que começou leve) é **reavaliada** e reclassificada para **laranja** (RN07).

### 16.2 A fila às 20:20

É o momento mais tenso da noite. O C1 está ocupado com a P09 até 20:37. O C2 está sem médico até 20:40. O painel mostra:

| Posição | Senha | Cor | Entrada na cor | Na cor há | Tempo-alvo | Situação |
|---|---|---|---|---|---|---|
| 1 | P11 | Laranja | 20:15 | 5 min | 10 min | no prazo |
| 2 | P08 | Laranja | 20:20 (reclassificada) | 0 min | 10 min | no prazo |
| 3 | P07 | Verde | 19:25 | 55 min | 120 min | no prazo |
| 4 | P10 | Verde | 20:05 | 15 min | 120 min | no prazo |
| 5 | P05 | Azul | 19:15 | 65 min | 240 min | no prazo |

**O efeito da reclassificação (RN01 e RN07):** a P08 estava atrás da P07 entre os verdes. Ao virar laranja, ela passa à frente de **todos os verdes e do azul**. Mas fica **atrás da P11**, que já era laranja desde as 20:15: dentro da mesma cor, vale a ordem de entrada na cor.

> Este é exatamente o tipo de detalhe que o MVVM deixa testável: `OrdenadorFila` e `LinhaFilaViewModel` recebem esse cenário num teste unitário (T05) e a ordem é verificada sem abrir tela nenhuma.

### 16.3 O que o painel mostra com o passar do tempo

| Hora | Evento | O que muda no painel (todas as telas) |
|---|---|---|
| 20:20 | P08 reclassificada | Linha da P08 sai do meio dos verdes e vai para logo abaixo da P11. Selo laranja |
| 20:23 | Tique do relógio | P11 chega a 8 min de 10: **80%**, linha em **atenção** (RN05) |
| 20:26 | Tique | P11 passa de 10 min: **fora do prazo**, linha em vermelho, alerta de reavaliação na triagem (RN06) |
| 20:28 | Tique | P08 chega a 8 min: atenção |
| 20:31 | Tique | P08 fora do prazo, segundo alerta |
| 20:37 | C1 libera. Dra. Helena clica "chamar próximo" | **P11** é chamada (primeira da fila). TV: "P11 – Consultório 1" com aviso sonoro |
| 20:40 | Dr. Otávio volta. Coordenador marca o C2 como disponível | Card do C2 fica verde e o botão "chamar" se habilita |
| 20:40 | Dr. Otávio chama | **P08** é chamada para o C2 |

A cada tique, só as linhas cujo minuto mudou geram tráfego para o navegador (seção 9.1).

### 16.4 Quem foi atendido quando

Seguindo as regras até o fim da fila:

| Senha | Cor na chamada | Triagem | Chamada | Consultório | Espera total | No tempo-alvo? |
|---|---|---|---|---|---|---|
| P01 | Amarelo | 19:02 | 19:02 | C1 | 0 min | sim |
| P02 | Verde | 19:05 | 19:05 | C2 | 0 min | sim |
| P04 | Laranja | 19:10 | 19:25 | C2 | 15 min | **não** (alvo 10) |
| P06 | Amarelo | 19:20 | 19:27 | C1 | 7 min | sim |
| P03 | Verde | 19:08 | 19:52 | C1 | 44 min | sim |
| P09 | Amarelo | 19:55 | 20:12 | C1 | 17 min | sim |
| P11 | Laranja | 20:15 | 20:37 | C1 | 22 min | **não** (alvo 10) |
| P08 | Laranja (desde 20:20) | 19:45 | 20:40 | C2 | 55 min (20 min na cor laranja) | **não** (alvo 10) |
| P07 | Verde | 19:25 | 21:07 | C1 | 102 min | sim |
| P10 | Verde | 20:05 | 21:10 | C2 | 65 min | sim |
| P05 | Azul | 19:15 | 21:27 | C1 | 132 min | sim |

A última consulta termina às 21:42. Para a P08, o tempo-alvo do laranja conta a partir da reclassificação (RN07): chamada às 20:40, 20 minutos depois de virar laranja, fora do alvo de 10.

### 16.5 Indicadores do plantão (19:00 às 22:00)

| Cor | Atendidos | Espera média | No tempo-alvo |
|---|---|---|---|
| Laranja | 3 | ≈ 31 min | 0 de 3 (0%) |
| Amarelo | 3 | 8 min | 3 de 3 (100%) |
| Verde | 4 | ≈ 53 min | 4 de 4 (100%) |
| Azul | 1 | 132 min | 1 de 1 (100%) |
| **Total** | **11** | | **8 de 11 (72,7%)** |

A espera média do laranja é (15 + 22 + 55) / 3 ≈ 30,7 minutos, contando a espera total da P08 desde a primeira triagem. A do verde é (0 + 44 + 102 + 65) / 4 = 52,75 minutos.

**O que o coordenador conclui:** os três laranjas estouraram, e não por falta de médicos no geral, mas porque o deslocamento do C2 para a emergência coincidiu com a chegada dos laranjas. O indicador aponta o problema real: o plantão precisa de um **terceiro médico de sobreaviso** para quando a emergência pede reforço. É a informação que o painel existe para dar.

### 16.6 A TV da sala de espera

Durante toda a noite, a TV mostra apenas:

```text
┌──────────────────────────────────────────┐
│   SENHA        P11                        │
│   CONSULTÓRIO  1                          │
│                                           │
│   Últimas chamadas:                       │
│   P09 – 1    P03 – 1    P06 – 1           │
└──────────────────────────────────────────┘
```

Sem nome, sem iniciais, sem cor e sem queixa (seção 18).

---

## 17. Tratamento de erros

| Situação | Onde | O que o usuário vê |
|---|---|---|
| Campo obrigatório da triagem vazio | `TriagemViewModel` (propriedade `erros`) | Mensagem ao lado do campo, botão desabilitado |
| Reclassificação sem justificativa | `TriagemViewModel` | Campo de justificativa obrigatório aparece em destaque |
| Sinal vital fora de faixa possível (saturação 120%) | `TriagemViewModel` | Mensagem "valor inválido" |
| Dois médicos chamam ao mesmo tempo | Modelo (bloqueio otimista e nova tentativa) | Cada um recebe um paciente diferente, sem erro |
| Chamar com a fila vazia | `PainelFilaViewModel` | Botão desabilitado (`podeChamar = false`) |
| Conexão da tela cai | Vaadin | Faixa "reconectando..." e, ao voltar, o estado atual |
| Sessão expirada | Vaadin + segurança | Volta para o login sem perder dados já gravados |
| Erro inesperado | Tratador de erros do Vaadin | Notificação genérica. Detalhe no log, sem dados do paciente |

---

## 18. Segurança e LGPD

Dados de saúde são **dados pessoais sensíveis** pela LGPD (art. 5º, II) e exigem cuidado redobrado. Esta seção também liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece no Plantão | Tratamento |
|---|---|---|
| **Exposição de dados sensíveis na TV** | Nome e queixa num lugar público | A `TvSalaEsperaViewModel` **não tem** propriedades de nome, iniciais, cor ou queixa. Não é a View que esconde: o dado nem chega à tela |
| **Exposição no painel** | Painel visível para quem passa no corredor | Painel mostra nome social ou primeiro nome e iniciais. O nome completo e o CPF só aparecem ao abrir o atendimento, para quem tem perfil |
| **Broken Access Control** | Recepção reclassificando paciente | `@RolesAllowed` em cada View e checagem de perfil em cada comando do modelo |
| **Usuário técnico da TV** | Alguém usa o login da TV para ver o painel | Perfil `TV` só acessa `/tv` |
| **Auditoria** (*Security Logging and Monitoring Failures*) | Quem mudou a cor de um paciente? | `EVENTO_AUDITORIA` só de inserção, com usuário, ação e horário |
| **Dados em repouso** | Cópia do banco vazada | Nome e CPF cifrados. CPF também com *hash* para busca |
| **Logs** | Queixa ou nome no log de erro | Logs só com ids de atendimento |
| **Sessão** | Computador do consultório esquecido aberto | Sessão expira em 30 min sem uso, exceto a TV. Troca de usuário rápida no mesmo computador |
| **CSRF e XSS** | Ataques comuns a aplicações web | O Vaadin protege com token de sincronização por padrão. Textos de componentes são escapados |

---

## 19. Estratégia de testes

### 19.1 Pirâmide

O MVVM muda o formato da pirâmide: como a lógica da tela está nos ViewModels, a maior parte dos testes de "tela" vira **teste unitário**.

| Nível | Alvo | Como |
|---|---|---|
| Unitário do modelo | `Atendimento`, `OrdenadorFila`, `PoliticaTempoAlvo`, `CalculadoraIndicadores` | JUnit puro |
| **Unitário do ViewModel** | Todos os ViewModels | JUnit puro, com relógio falso e serviço falso. Verifica propriedades, listas e comandos |
| Vínculo | `Vinculos` | Teste com uma UI do Vaadin simulada (Karibu Testing) |
| View | Telas montadas | Karibu Testing: monta a View no servidor e verifica componentes, sem navegador |
| Integração | Serviços com banco | Testcontainers com PostgreSQL |
| Ponta a ponta | Duas telas abertas | Playwright: classificar numa aba e ver a outra mudar |
| Arquitetura | Dependências entre `ui`, `apresentacao` e `modelo` | ArchUnit |

### 19.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Laranja há 7 min | `NO_PRAZO`, 70% |
| T02 | Laranja há 8 min | `ATENCAO`, 80% |
| T03 | Laranja há 11 min | `FORA_DO_PRAZO`, alerta de reavaliação |
| T04 | Verde há 96 min | `ATENCAO` (80% de 120) |
| T05 | P11 laranja desde 20:15 e P08 reclassificada para laranja às 20:20 | ordem P11, P08, depois os verdes |
| T06 | Reclassificação para cor menos grave | mantém o horário original na fila |
| T07 | Reclassificação para vermelho | sai da fila, vai para a sala de emergência |
| T08 | Reclassificação sem justificativa | comando desabilitado e erro na propriedade |
| T09 | Vermelho na triagem | não aparece na fila |
| T10 | Chamar próximo com C2 deslocado | comando do C2 desabilitado |
| T11 | Dois médicos chamam no mesmo instante | pacientes diferentes |
| T12 | 3 chamadas sem comparecer | `EVASAO` |
| T13 | Tique do relógio sem mudança de minuto | nenhum ouvinte avisado |
| T14 | `PacienteClassificado` com 3 ViewModels abertos | os 3 atualizam a lista |
| T15 | ViewModel desativado (aba fechada) | não recebe mais eventos |
| T16 | Transação desfeita depois de classificar | nenhum evento publicado (após o *commit*) |
| T17 | Indicadores da noite da seção 16 | 8 de 11 no prazo, 72,7%, laranja 0 de 3 |
| T18 | `TvSalaEsperaViewModel` | não tem nenhuma propriedade com nome ou cor (teste por reflexão) |
| T19 | Perfil RECEPCAO abre `/triagem` | acesso negado |
| T20 | Duas abas: classificar na aba 1 | aba 2 mostra o paciente em menos de 1 s (Playwright) |
| T21 | Classe de `apresentacao` importa `com.vaadin` | ArchUnit falha |
| T22 | Classe de `ui` importa `modelo.servicos` | ArchUnit falha |

### 19.3 Exemplo de teste de ViewModel

```java
@Test
void linhaEntraEmAtencaoAos80PorCentoDoAlvo() {
    var relogio = new RelogioFalso(Instant.parse("2026-12-18T23:15:00Z"));   // 20:15 em BH
    var linha = LinhaFilaViewModel.de(atendimentoLaranjaDesde(relogio.agora()));

    relogio.avancar(Duration.ofMinutes(8));
    linha.recalcular(relogio.agora());

    assertThat(linha.situacao().get()).isEqualTo(Situacao.ATENCAO);
    assertThat(linha.textoEspera().get()).isEqualTo("8 min / alvo 10 min");
}
```

Nenhum navegador, nenhum Vaadin, nenhum banco: é a principal vantagem do padrão.

---

## 20. Como rodar com Docker

Seguindo o padrão da série:

```bash
cp .env.exemplo .env
docker compose up --build
```

### 20.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `app` | build local | **8080** | Aplicação Spring Boot + Vaadin (todas as telas) |
| `postgres` | `postgres:16-alpine` | não | Banco |

### 20.2 `docker-compose.yml`

```yaml
name: plantao

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: plantao
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      TZ: America/Sao_Paulo
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d plantao"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [plantao]

  app:
    build: .
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://postgres:5432/plantao
      DB_USER: ${DB_USER}
      DB_PASSWORD: ${DB_PASSWORD}
      CHAVE_CIFRA_DADOS: ${CHAVE_CIFRA_DADOS}
      TZ: America/Sao_Paulo
    depends_on:
      postgres: { condition: service_healthy }
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/actuator/health"]
      interval: 10s
      timeout: 3s
      retries: 15
      start_period: 60s
    ports:
      - "8080:8080"
    restart: unless-stopped
    networks: [plantao]

volumes:
  pg-dados:

networks:
  plantao:
```

### 20.3 `Dockerfile`

```dockerfile
# Estágio 1: build de produção. O plugin do Vaadin baixa o Node.js sozinho durante o
# build Maven e gera o pacote do navegador. Não existe módulo de front-end no repositório.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -Pproduction package -DskipTests

# Estágio 2: só o JRE
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S plantao && adduser -S plantao -G plantao
WORKDIR /app
COPY --from=build /src/target/*.jar /app/app.jar
USER plantao
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

O perfil Maven `production` (o mesmo dos projetos gerados pelo Vaadin) compila o pacote do navegador uma vez no build. Em produção, a aplicação não precisa de Node.js.

### 20.4 `application-docker.yml`

```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  jpa:
    open-in-view: false
  flyway:
    enabled: true

vaadin:
  productionMode: true
  launch-browser: false

server:
  servlet:
    session:
      timeout: 30m

plantao:
  fuso: America/Sao_Paulo
  tique-segundos: 15
  atencao-percentual: 80
  chamadas-maximas: 3
  intervalo-chamadas-minutos: 2
```

### 20.5 `.env.exemplo`

```dotenv
DB_USER=plantao
DB_PASSWORD=troque-esta-senha
CHAVE_CIFRA_DADOS=troque-por-uma-chave-de-32-bytes-em-base64
```

### 20.6 Roteiro de teste depois de subir

A migração `V3__dados_exemplo.sql` cria os usuários de exemplo (recepção, enfermeiro, dois médicos, coordenador e TV), os consultórios C1 e C2 e os pacientes da seção 16 sem triagem.

1. Abrir **três janelas** do navegador lado a lado: `/triagem` (enfermeiro), `/painel` (médico) e `/tv` (usuário TV).
2. Na triagem, classificar a P01 como **amarelo**. A linha aparece no painel na hora, sem recarregar.
3. Classificar a P04 como **laranja** e ver que ela vai para o topo da fila no painel.
4. Esperar 8 minutos (ou usar o perfil `demo`, que acelera o relógio 20 vezes) e ver a linha da P04 entrar em **atenção** e depois **fora do prazo**, com o alerta aparecendo na triagem.
5. No painel, clicar **Chamar próximo** no C1. A TV mostra "P04 – Consultório 1".
6. Reclassificar um verde para laranja e ver a linha mudar de posição em todas as telas.
7. Desligar o Wi-Fi do computador da TV por 30 segundos e religar: a TV reconecta sozinha e mostra a última chamada.
8. Abrir `/indicadores` e ver a tabela por cor.

---

## 21. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Projeto Spring Boot + Vaadin, Compose, esquema e dados de exemplo | Login funciona no navegador |
| 2 | `Propriedade`, `ListaObservavel`, `Comando` | Testes do mecanismo de vínculo verdes |
| 3 | Modelo: `Atendimento`, `Cor`, `OrdenadorFila`, `PoliticaTempoAlvo` | T05–T09 e T12 verdes |
| 4 | `LinhaFilaViewModel` e `PainelFilaViewModel` com relógio | T01–T04, T10, T13 verdes |
| 5 | Eventos do modelo depois do *commit* | T14–T16 verdes |
| 6 | Views com `Vinculos` e `@Push` | T20 verde |
| 7 | Triagem, recepção e TV | T18 e T19 verdes |
| 8 | Concorrência na chamada | T11 verde |
| 9 | Indicadores | T17 verde |
| 10 | ArchUnit e auditoria | T21 e T22 verdes |

---

## 22. Ponte para os próximos padrões

| Próximo padrão | O que muda em relação ao Plantão |
|---|---|
| **DDD** | `Atendimento` é candidato natural a **raiz de agregado**, com `Triagem` e `Reclassificacao` dentro dele. `Cor`, `SinaisVitais` e `Senha` viram *value objects*. Os eventos `EventoFila` já são, na prática, **eventos de domínio** |
| **Arquitetura Limpa** | O MVVM organiza a **apresentação**. A Arquitetura Limpa organiza **o sistema inteiro** em círculos: o modelo deixa de depender do JPA e do Spring, e a View e o ViewModel passam a ser um adaptador de entrada entre outros (uma API para o painel de TV de outro fornecedor, por exemplo) |

---

## 23. Glossário

| Termo | Significado |
|---|---|
| MVVM | Model-View-ViewModel: padrão em que a View se liga a um ViewModel que guarda o estado e a lógica da tela |
| ViewModel | Objeto com o estado da tela, propriedades prontas para exibir e comandos, sem conhecer a tela |
| Vínculo de dados (*data binding*) | Ligação em que a mudança de uma propriedade atualiza automaticamente o componente da tela |
| Propriedade observável | Valor que avisa quem está interessado quando muda |
| Comando | Ação que a tela pode disparar, com um indicador de quando está habilitada |
| *Server push* | O servidor envia atualizações ao navegador sem que ele peça |
| Vaadin Flow | Framework Java em que as telas são escritas no servidor e o navegador só desenha |
| Sessão fixa (*sticky session*) | O balanceador manda sempre o mesmo usuário para o mesmo servidor |
| Classificação de risco | Triagem que define a prioridade de atendimento por gravidade, não por ordem de chegada |
| Tempo-alvo | Tempo máximo de espera recomendado para cada cor |
| Reclassificação | Mudança da cor de um paciente depois de nova avaliação |
| Evasão | Paciente que vai embora antes de ser atendido |
| Sala de emergência (sala vermelha) | Área para pacientes em risco imediato de vida |
| UPA | Unidade de Pronto Atendimento |

---

## 24. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- MARTIN, R. *Clean Architecture* (separação entre política e detalhe, para a ponte com o tema seguinte).
- EVANS, E. *Domain-Driven Design* (para a ponte com o DDD).
- BASS, L.; CLEMENTS, P.; KAZMAN, R. *Software Architecture in Practice*, 4ª ed., capítulo 1.

**Padrão MVVM**

- GOSSMAN, J. *Introduction to Model/View/ViewModel pattern for building WPF apps* (2005), o texto que apresentou o padrão.
- FOWLER, M. *Presentation Model* (2004): https://martinfowler.com/eaaDev/PresentationModel.html

**Documentação**

- Vaadin Flow: https://vaadin.com/docs/latest/flow
- Vaadin, *server push*: https://vaadin.com/docs/latest/flow/advanced/server-push
- Karibu Testing (testes de Views Vaadin sem navegador): https://github.com/mvysny/karibu-testing
- Spring, eventos transacionais: https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html
- Lei Geral de Proteção de Dados (Lei 13.709/2018): https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm
- Grupo Brasileiro de Classificação de Risco (Protocolo de Manchester no Brasil): https://gbcr.org.br/
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 25. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem o PostgreSQL com Testcontainers, na mesma imagem do Compose). O Maven vem pelo *wrapper*.

```bash
./mvnw verify          # 106 testes: modelo, ViewModels, Views (Karibu), integração e arquitetura
cp .env.exemplo .env   # depois troque as senhas e gere a chave: openssl rand -base64 32
docker compose up --build
```

A aplicação fica em `http://localhost:8080`; o banco não é publicado no host. O `.env.exemplo` traz uma chave de mentira de propósito: a aplicação se recusa a subir sem uma `CHAVE_CIFRA_DADOS` de 32 bytes em base64, e a mensagem de erro diz como gerar uma.

| Usuário | Perfil | Abre em |
|---|---|---|
| `recepcao` | Recepção | `/recepcao` |
| `enfermeiro` | Enfermeiro | `/triagem` |
| `helena`, `otavio` | Médico | `/painel` |
| `coordenador` | Coordenador | `/painel`, `/indicadores`, `/atendimento/{id}` |
| `tv` | TV da sala de espera | `/tv` |

Os usuários nascem na migração sem senha. Na primeira subida, quem ainda não tem senha recebe `SENHA_INICIAL`, gravada com BCrypt; trocar a variável depois não muda as senhas já gravadas (para recomeçar do zero, `docker compose down -v`).

O `.env.exemplo` já traz `RELOGIO_INICIO=2026-12-18T19:00:00-03:00`: o relógio da aplicação começa na sexta da seção 16 às 19:00 e anda normalmente a partir daí, então os onze pacientes de exemplo aparecem esperando triagem e o roteiro da seção 20.6 funciona sem mexer em datas. Deixe a variável vazia para usar o relógio real. Para ver a fila envelhecer em aula, use `SPRING_PROFILES_ACTIVE=docker,demo`: o relógio anda 20 vezes mais rápido, e o laranja estoura os 10 minutos em 30 segundos.

| Variável | Padrão | Para quê |
|---|---|---|
| `DB_USER`, `DB_PASSWORD` | — | Dono das tabelas; roda as migrações do Flyway |
| `DB_APP_USER`, `DB_APP_PASSWORD` | — | Usuário com que a aplicação se conecta; só insere na trilha de auditoria |
| `CHAVE_CIFRA_DADOS` | — | Chave AES-256 (base64) dos nomes, CPF e CNS |
| `SENHA_INICIAL` | — | Senha inicial dos usuários de exemplo |
| `RELOGIO_INICIO` | vazio | Instante em que o relógio da aplicação começa |
| `SPRING_PROFILES_ACTIVE` | `docker` | `docker,demo` acelera o relógio 20 vezes |

Para rodar fora do Docker, suba só o banco (`docker compose up postgres`, publicando a porta 5432) e use `./mvnw spring-boot:run` com as mesmas variáveis e `DB_URL=jdbc:postgresql://localhost:5432/plantao`.

## 26. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Versão do Vaadin | Fixada em **24.10.7** | A partir da 24.10.8, o Flow 24 entra em manutenção estendida e pede assinatura paga: sem licença, o modo de desenvolvimento abre o navegador pedindo chave e trava os testes, e a produção registra erro de licença a cada subida |
| Versão do Karibu Testing | 2.5.0 | As versões 2.6 em diante só funcionam com Vaadin 25 |
| Dois usuários de banco | `DB_USER` é dono das tabelas e roda o Flyway; a aplicação conecta como `DB_APP_USER`, criado por `docker/db/init`, com `SELECT, INSERT, UPDATE` nas tabelas e só `SELECT, INSERT` em `evento_auditoria` | A seção 18 pede trilha de auditoria que não se altera; com um usuário só, a aplicação poderia apagá-la. Um teste confirma que `UPDATE` e `DELETE` são recusados pelo banco |
| Serviços do modelo | `ServicoAtendimento` (chegada, triagem, reclassificação), `ServicoChamadas`, `ServicoConsultorios`, `ConsultasDoPlantao` (leitura) e `ServicoHistorico`, em vez de um serviço único | Cada um com seu `@RolesAllowed` e seu motivo para mudar; a leitura fica `readOnly` |
| Colunas a mais em `atendimento` | `ultima_chamada_em` (intervalo de 2 minutos da RN10) e `reavaliado_em` (o alerta da RN06 some quando a enfermeira reavalia sem mudar a cor) | As duas regras dependem de um instante que o diagrama da seção 8.4 não guardava |
| Pacientes de exemplo | Migração Java (`V4`) que cifra nome e CPF com a chave do ambiente | Um script SQL teria de trazer os dados em claro ou já cifrados com uma chave fixa no repositório |
| Busca por CPF | CPF cifrado com AES-GCM (aleatório) mais um HMAC-SHA256 com chave derivada, numa coluna única | A cifra aleatória não permite `WHERE`; o HMAC permite achar o paciente sem guardar o CPF em claro |
| Data do exemplo | Relógio ajustável por `RELOGIO_INICIO`; nos testes, um `RelogioFalso` que o teste avança e cujo tique o teste dispara | O exemplo mantém as datas da seção 16 e os testes de tempo não esperam de verdade |
| Erros do formulário | `Propriedade<Map<String, String>>` com o erro de cada campo, mostrado só depois que o campo foi tocado | A View liga cada campo ao seu erro; o formulário não abre já cheio de vermelho |
| Sinais vitais | Uma propriedade por sinal, em vez de `Propriedade<SinaisVitais>` | Cada campo da tela tem vínculo de mão dupla com a sua propriedade, e a validação aponta o campo certo |
| Linhas da fila | A recarga reaproveita o `LinhaFilaViewModel` de quem continua na fila | A grade não perde a seleção e só as células que mudaram vão para o navegador |
| Concorrência na chamada (T11) | `@Version` em `Atendimento` e `Consultorio`, com uma nova tentativa quando há conflito; o teste segura a linha do primeiro paciente até as duas chamadas estarem esperando no banco | O teste é determinístico: não depende da sorte do agendador de *threads* |
| T19 (perfil e tela) | Verificado com o mesmo `AccessAnnotationChecker` que o Vaadin usa ao navegar, e nos serviços pelo `@RolesAllowed` | Cobre a tela e a chamada direta ao serviço |
| T20 (duas janelas) | Teste de integração com dois `PainelFilaViewModel` e uma TV sobre o mesmo modelo, esperando com Awaitility menos de 1 s | Mostra o caminho do evento até o ViewModel sem depender de navegador no CI; o último passo (`ui.access` e *push*) é coberto pelos testes de `Vinculos` no Karibu |
| TV sem rede | Além do *push*, a TV consulta o servidor a cada 60 s | Se a reconexão do *push* falhar, a tela se corrige sozinha |
| Regra 1 do ArchUnit | `seguranca` também importa Vaadin (`VaadinSecurityConfigurer`), além de `ui` e da classe principal (`@Push`) | A configuração de segurança do Vaadin é feita pelo próprio Vaadin |
| `Situacao` | Em `modelo.dados`, não em `modelo.servicos` | A View mostra a situação da linha, e a regra 4 proíbe `ui` de depender de `modelo.servicos` |
