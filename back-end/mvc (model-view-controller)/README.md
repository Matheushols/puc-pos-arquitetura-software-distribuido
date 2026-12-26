# Navalha: agenda online para barbearias e salões (padrão MVC)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 2 – Padrão MVC**
> Primeiro backend da Unidade 2. O domínio segue os sistemas de agendamento para barbearias e salões que já existem no mercado, como Trinks, Booksy e AppBarber: o cliente escolhe serviço, profissional e horário numa página do salão, e o salão gerencia a agenda num painel. O nome "Navalha", a barbearia, as pessoas e os preços deste documento são fictícios.
> **Tecnologias:** Spring Boot com Spring MVC, Thymeleaf (telas geradas no servidor), HTMX (atualização parcial de página), PostgreSQL, Mailpit (caixa de e-mail de teste) e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#21-plano-de-implementação) estão concluídas, com 68 testes verdes e os casos T01 a T25 cobertos. Os testes de integração rodam contra PostgreSQL e Mailpit de verdade (Testcontainers), as regras de dependência da seção 13 são verificadas pelo ArchUnit e o roteiro da seção 20.6 foi repetido no Compose. Para rodar, veja [Como rodar](#25-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#26-decisões-de-implementação).

---

## English

**Navalha** is an online booking system for barbershops and salons. Customers choose a service, a professional and a free time slot on the salon's public page. The salon manages its schedule, no-shows and commissions in a private panel.

**Tech stack:** Java 21, Spring Boot, Spring MVC, Thymeleaf, HTMX, PostgreSQL, Mailpit, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **No double bookings:** an exclusion constraint in PostgreSQL rejects overlapping appointments.
- **Free slots calculated** from working hours, service duration and existing bookings.
- **Server-rendered pages with HTMX,** which update only the part of the screen that changed.
- **Deposit for customers who often miss appointments,** paid through simulated PIX with a signed webhook.
- **Emails** for confirmations, cancellations and reminders.
- **Security:** user roles, CSRF protection and a Content Security Policy.
- **68 automated tests,** including architecture rules.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify                                        # all tests
cp .env.exemplo .env && docker compose up --build
```

| Page | Address |
|---|---|
| Public booking page | `http://localhost:8080/s/esquina` |
| Management panel | `http://localhost:8080/painel` (user `gerente@esquina.com.br`, password from `PAINEL_SENHA`) |
| Test mailbox | `http://localhost:8025` |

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
7. [O padrão MVC](#7-o-padrão-mvc)
8. [Visão arquitetural da solução](#8-visão-arquitetural-da-solução)
9. [As telas (Views)](#9-as-telas-views)
10. [Os controllers](#10-os-controllers)
11. [O modelo](#11-o-modelo)
12. [ADR-U2-01: MVC com telas geradas no servidor](#12-adr-u2-01-mvc-com-telas-geradas-no-servidor)
13. [Estrutura de pacotes](#13-estrutura-de-pacotes)
14. [Ciclo de vida do agendamento](#14-ciclo-de-vida-do-agendamento)
15. [Rotas](#15-rotas)
16. [Exemplo completo: um sábado na barbearia](#16-exemplo-completo-um-sábado-na-barbearia)
17. [Tratamento de erros](#17-tratamento-de-erros)
18. [Segurança](#18-segurança)
19. [Estratégia de testes](#19-estratégia-de-testes)
20. [Como rodar com Docker](#20-como-rodar-com-docker)
21. [Plano de implementação](#21-plano-de-implementação)
22. [Ponte para os próximos padrões da Unidade 2](#22-ponte-para-os-próximos-padrões-da-unidade-2)
23. [Glossário](#23-glossário)
24. [Referências](#24-referências)
25. [Como rodar](#25-como-rodar)
26. [Decisões de implementação](#26-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Barbearias e salões pequenos marcam horário por WhatsApp, telefone e caderno. Os problemas se repetem:

- dois clientes marcados no mesmo horário com o mesmo barbeiro;
- o cliente pergunta "tem horário sábado?" e alguém precisa olhar o caderno de cada profissional;
- clientes esquecem e não aparecem, e o horário vazio é dinheiro perdido;
- no fim do mês, ninguém sabe ao certo quanto cada profissional produziu para calcular a comissão.

### 1.2 Proposta

O **Navalha** dá a cada salão uma **página pública de agendamento** e um **painel de gestão**:

- o cliente escolhe o serviço, o profissional (ou "qualquer um") e vê só os horários realmente livres;
- o salão vê a agenda do dia de cada profissional, marca atendimentos como concluídos ou faltas, cadastra serviços e jornadas;
- o sistema manda confirmação e lembrete por e-mail, exige sinal de quem costuma faltar e calcula as comissões do mês.

### 1.3 O que vem do mercado

| Funcionalidade comum em agendas de salão | No Navalha (MVP) |
|---|---|
| Página pública do salão para agendar | Sim |
| Horários livres calculados pela jornada e pelos serviços | Sim |
| Escolher profissional ou "qualquer profissional" | Sim |
| Confirmação e lembrete automático | Sim, por e-mail |
| Cancelamento pelo cliente com antecedência mínima | Sim, até 2 horas antes |
| Sinal para clientes que faltam | Sim, com PIX simulado |
| Agenda do dia por profissional | Sim |
| Comissões por profissional | Sim |
| Vários salões na mesma plataforma | Sim, cada um com o seu endereço (`/s/{salao}`) |
| Venda de produtos, estoque, caixa, nota fiscal | Não |
| Aplicativo móvel nativo | Não: as páginas são responsivas |

---

## 2. Atores

| Ator | Usa | Responsabilidades |
|---|---|---|
| **Cliente** | Página pública | Agenda, cancela, paga sinal quando exigido |
| **Profissional** | Painel (perfil profissional) | Vê a própria agenda, marca atendimento concluído ou falta |
| **Gerente do salão** | Painel (perfil gerente) | Cadastra serviços, profissionais, jornadas e bloqueios. Vê todas as agendas e o relatório de comissões |
| **Sistema** | Agendador interno | Envia lembretes, expira agendamentos sem sinal pago |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Página pública de agendamento por salão
- Painel do salão com agenda do dia, cadastros e relatório de comissões
- Cálculo de horários livres, bloqueio de sobreposição, cancelamento, faltas e sinal
- E-mails de confirmação, lembrete e cancelamento
- Aplicação única em Spring MVC, com telas geradas no servidor

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| API REST pública e aplicativo móvel | O foco é o MVC com telas no servidor. A API entra no padrão MVVM (próximo tema) |
| Pagamento real do sinal | Integração com provedor. O PIX é simulado |
| Lembrete por WhatsApp | Integração externa. O e-mail mostra o mesmo fluxo |
| Produtos, estoque e caixa | Outro módulo |

---

## 4. Requisitos funcionais

| ID | Requisito | Ator | Prioridade |
|---|---|---|---|
| RF01 | Cadastrar salão, endereço da página pública e fuso horário | Gerente | M |
| RF02 | Cadastrar serviços: nome, duração e preço | Gerente | M |
| RF03 | Cadastrar profissionais, serviços que cada um faz e percentual de comissão | Gerente | M |
| RF04 | Definir a jornada semanal e as pausas de cada profissional | Gerente | M |
| RF05 | Bloquear um período (folga, médico, curso) | Gerente | M |
| RF06 | Ver os horários livres de um dia por serviço e profissional | Cliente | M |
| RF07 | Agendar informando nome, e-mail e telefone | Cliente | M |
| RF08 | Pagar o sinal quando exigido | Cliente | M |
| RF09 | Cancelar pelo link recebido por e-mail | Cliente | M |
| RF10 | Ver a agenda do dia por profissional | Profissional e gerente | M |
| RF11 | Marcar atendimento como concluído ou falta | Profissional e gerente | M |
| RF12 | Encaixar um cliente no balcão | Gerente | M |
| RF13 | Relatório de comissões do mês | Gerente | M |
| RF14 | Enviar confirmação e lembrete 24 horas antes | Sistema | M |

---

## 5. Regras de negócio

### Horários

- **RN01: grade de 10 minutos.** Os agendamentos começam em múltiplos de 10 minutos (9:00, 9:10, 9:20...).
- **RN02: horário livre.** Um início `t` é livre para um serviço de duração `d` com um profissional quando todo o intervalo `[t, t + d)`:
  - está dentro da jornada daquele dia;
  - não cruza a pausa;
  - não cruza um bloqueio;
  - não cruza outro agendamento ativo.
- **RN03: antecedência mínima.** Pela página pública, só é possível agendar com pelo menos **1 hora** de antecedência. O gerente pode encaixar sem antecedência.
- **RN04: janela de agendamento.** Até **30 dias** à frente.
- **RN05: qualquer profissional.** Quando o cliente escolhe "qualquer profissional", a lista junta os horários livres de todos os que fazem o serviço. Ao confirmar, o sistema atribui o horário ao profissional com **menos atendimentos marcados no dia** (empate: ordem alfabética).
- **RN06: sem sobreposição.** Dois agendamentos ativos do mesmo profissional nunca se sobrepõem. Isso é garantido **pelo banco**, não só pelo código (seção 11.4).

### Cancelamento, faltas e sinal

- **RN07: cancelamento grátis.** O cliente pode cancelar sem custo até **2 horas antes** do início, pelo link do e-mail.
- **RN08: falta.** Se o cliente não aparece, o profissional marca **falta** a partir de **15 minutos** depois do início. Cancelamento com menos de 2 horas também conta como falta.
- **RN09: sinal.** Um cliente (identificado pelo e-mail) com **3 faltas nos últimos 90 dias** passa a ter de pagar um **sinal de 30%** do valor do serviço para confirmar novos agendamentos naquele salão.
- **RN10: prazo do sinal.** O agendamento com sinal fica `AGUARDANDO_SINAL` por **15 minutos**, segurando o horário. Sem pagamento, é expirado e o horário volta a ficar livre.
- **RN11: destino do sinal.** Se o cliente comparece, o sinal é **abatido** do valor no salão. Se falta ou cancela com menos de 2 horas, o sinal fica com o salão.

### Comissões

- **RN12: comissão.** Cada profissional tem um percentual. No fim do mês, a comissão é o percentual sobre a soma dos atendimentos **concluídos** mais os **sinais retidos** por falta nos agendamentos dele.
- **RN13: preço congelado.** O preço do serviço é copiado para o agendamento no momento da marcação. Mudar a tabela de preços não muda agendamentos já feitos.

---

## 6. Atributos de qualidade

### 6.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Correção: dois clientes, o mesmo horário**

| Parte | Valor |
|---|---|
| Fonte | Dois clientes na página pública |
| Estímulo | Confirmam o mesmo horário com o mesmo barbeiro no mesmo segundo |
| Artefato | Agendamento |
| Ambiente | Operação normal |
| Resposta | Só um agendamento é criado. O outro cliente vê a mensagem "este horário acabou de ser ocupado" com a lista atualizada |
| Medida | Zero sobreposições, garantido por restrição no banco |

**Usabilidade: escolher horário**

| Parte | Valor |
|---|---|
| Fonte | Cliente no celular |
| Estímulo | Troca o dia no calendário |
| Artefato | Página pública |
| Ambiente | Conexão 4G |
| Resposta | Só a lista de horários é atualizada, sem recarregar a página |
| Medida | Resposta em p95 abaixo de 300 ms e menos de 10 KB transferidos |

**Modificabilidade: mudar a tela sem mexer na regra**

| Parte | Valor |
|---|---|
| Fonte | Designer |
| Estímulo | Muda o layout da página pública |
| Artefato | Views |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Só templates e CSS mudam |
| Medida | Nenhuma classe Java alterada |

### 6.2 Outros requisitos não funcionais

| Atributo | Requisito |
|---|---|
| Acessibilidade | Páginas funcionam sem JavaScript (o HTMX só melhora). Formulários com rótulos e mensagens de erro ligadas aos campos |
| Responsividade | Página pública usável a partir de 360 px de largura |
| Fuso horário | Cada salão tem o seu fuso. Horários gravados em UTC e mostrados no fuso do salão |
| Privacidade (LGPD) | Dados do cliente visíveis só para o salão em que ele agendou |

---

## 7. O padrão MVC

### 7.1 O padrão

O **Model-View-Controller** separa uma aplicação interativa em três papéis:

| Papel | Responsabilidade | Não deve |
|---|---|---|
| **Model** | Os dados e as regras do domínio: o que é um agendamento, quando um horário está livre, como se calcula a comissão | Saber como é a tela ou de onde veio a requisição |
| **View** | Mostrar o estado do modelo ao usuário | Conter regra de negócio ou acessar o banco |
| **Controller** | Receber a ação do usuário, chamar o modelo e escolher a View que responde | Conter regra de negócio ou montar HTML |

O padrão nasceu no Smalltalk, no fim dos anos 1970, para interfaces de desktop. Na web, ele ganhou a forma de **MVC com controlador frontal** (*front controller*): uma requisição HTTP chega a um ponto único, que a entrega ao controller certo. O controller chama o modelo, coloca os dados num "pacote" para a tela e escolhe a View, que é transformada em HTML no servidor e devolvida ao navegador.

### 7.2 MVC no Spring

```mermaid
flowchart LR
    nav([Navegador]) -->|"1. GET /s/esquina/horarios?dia=2026-12-19"| ds["DispatcherServlet<br/>(controlador frontal)"]
    ds -->|"2. qual controller?"| hm[HandlerMapping]
    ds -->|"3. chama"| ctl["AgendaPublicaController<br/>(Controller)"]
    ctl -->|"4. pergunta"| svc["ServicoAgenda / CalculadoraHorarios<br/>(Model)"]
    svc --> repo[(Repositórios → PostgreSQL)]
    ctl -->|"5. põe dados no Model do Spring<br/>e devolve o nome da View"| ds
    ds -->|"6. qual template?"| vr[ViewResolver]
    ds -->|"7. renderiza"| tpl["horarios.html<br/>(View Thymeleaf)"]
    tpl -->|"8. HTML"| nav
```

### 7.3 As duas palavras "Model"

No Spring, `Model` é também o nome de um objeto: o **mapa de dados** que o controller entrega à View (`model.addAttribute("horarios", lista)`). Ele **não** é o Model do padrão. O documento usa:

| Termo | Significado |
|---|---|
| **Modelo** (ou Model do padrão) | Entidades, regras e serviços do domínio (`Agendamento`, `CalculadoraHorarios`, `ServicoAgenda`) |
| **Dados da tela** | O conteúdo do `Model` do Spring: objetos simples, já prontos para exibir (`HorarioLivreDTO`, `AgendaDoDiaDTO`) |

Essa distinção importa porque o "pacote para a tela" é a semente do **ViewModel**, peça central do próximo padrão, o MVVM.

### 7.4 Os erros mais comuns do MVC, e as regras para evitá-los

| Erro | Exemplo errado no Navalha | Regra |
|---|---|---|
| **Controller gordo** | O controller calcula os horários livres com laços e `if` | O controller só traduz HTTP: lê parâmetros, chama **um** método do modelo, escolhe a View |
| **Regra na View** | O template esconde o botão "cancelar" com `th:if="${ag.inicio.minusHours(2).isAfter(now)}"` | A View recebe um campo pronto (`podeCancelar`) calculado pelo modelo |
| **View acessando o banco** | Entidade JPA com relação preguiçosa carregada durante a renderização | `spring.jpa.open-in-view=false` e a View recebe DTOs, nunca entidades |
| **Modelo anêmico** | `Agendamento` só com *getters* e *setters*, regras espalhadas nos controllers | Regras de estado dentro da entidade (`agendamento.cancelar(agora)`) e regras de cálculo em serviços do modelo |
| **Formulário reenviado** | Usuário aperta F5 depois de agendar e cria outro agendamento | Padrão **Post/Redirect/Get** (seção 10.3) |

---

## 8. Visão arquitetural da solução

### 8.1 Componentes

```mermaid
flowchart TB
    cli([Cliente no navegador])
    sal([Profissional e gerente no navegador])

    subgraph app ["Navalha (aplicação única Spring Boot)"]
        direction TB
        subgraph V [View]
            tpub["Templates públicos<br/>salao, horarios, confirmar, cancelar"]
            tpai["Templates do painel<br/>agenda-dia, servicos, profissionais, comissoes"]
            frag["Fragmentos para HTMX<br/>lista de horários, linha da agenda"]
        end
        subgraph C [Controller]
            cpub["AgendaPublicaController"]
            ccan["CancelamentoController"]
            cpai["PainelAgendaController"]
            ccad["CadastroController"]
            crel["RelatorioController"]
            csin["SinalWebhookController"]
        end
        subgraph M [Model]
            serv["ServicoAgenda<br/>CalculadoraHorarios<br/>PoliticaFaltas<br/>CalculadoraComissao"]
            ent["Entidades<br/>Salao, Profissional, Servico, Jornada,<br/>Bloqueio, Cliente, Agendamento"]
            rep["Repositórios"]
        end
        job["Agendador<br/>lembretes e expiração de sinal"]
    end

    pg[(PostgreSQL)]
    mail[(Mailpit / SMTP)]
    pix([PIX simulado])

    cli --> cpub & ccan
    sal --> cpai & ccad & crel
    pix -->|webhook| csin
    cpub & ccan & cpai & ccad & crel & csin --> serv
    cpub & ccan --> tpub
    cpub --> frag
    cpai & ccad & crel --> tpai
    cpai --> frag
    serv --> ent
    serv --> rep --> pg
    job --> serv
    serv --> mail
```

**Setas permitidas:** Controller → Model e Controller → View. **Nunca:** View → Model, View → Repositório, Model → Controller, Model → View. O modelo não sabe que existe HTML.

### 8.2 Diagrama de entidades do modelo

```mermaid
classDiagram
    direction LR

    class Salao {
        +Long id
        +String slug
        +String nome
        +ZoneId fuso
        +int antecedenciaMinimaMin
        +int janelaDias
    }
    class Servico {
        +Long id
        +String nome
        +int duracaoMin
        +BigDecimal preco
        +boolean ativo
    }
    class Profissional {
        +Long id
        +String nome
        +BigDecimal percentualComissao
        +Set~Servico~ servicos
        +boolean ativo
        +faz(Servico) boolean
    }
    class Jornada {
        +DayOfWeek dia
        +LocalTime inicio
        +LocalTime fim
        +LocalTime pausaInicio
        +LocalTime pausaFim
    }
    class Bloqueio {
        +Instant inicio
        +Instant fim
        +String motivo
    }
    class Cliente {
        +Long id
        +String nome
        +String email
        +String telefone
    }
    class Agendamento {
        +Long id
        +Instant inicio
        +Instant fim
        +BigDecimal preco
        +BigDecimal sinal
        +StatusAgendamento status
        +String tokenCancelamento
        +Instant criadoEm
        +cancelarPeloCliente(Instant agora) ResultadoCancelamento
        +marcarConcluido(Instant agora)
        +marcarFalta(Instant agora)
        +confirmarSinal()
        +expirarSinal(Instant agora)
        +podeCancelarSemCusto(Instant agora) boolean
    }
    class StatusAgendamento {
        <<enumeration>>
        AGUARDANDO_SINAL
        CONFIRMADO
        CONCLUIDO
        CANCELADO
        FALTA
        EXPIRADO
    }

    class CalculadoraHorarios {
        <<serviço do modelo>>
        +livres(Profissional, Servico, LocalDate, Instant agora) List~LocalTime~
    }
    class ServicoAgenda {
        <<serviço do modelo>>
        +horariosDoDia(slug, servicoId, profissionalId, dia) List~HorarioLivre~
        +agendar(PedidoAgendamento) Agendamento
        +cancelar(token) ResultadoCancelamento
        +agendaDoDia(salaoId, dia) AgendaDoDia
    }
    class PoliticaFaltas {
        <<serviço do modelo>>
        +exigeSinal(Cliente, Salao, Instant agora) boolean
        +valorSinal(BigDecimal preco) BigDecimal
    }
    class CalculadoraComissao {
        <<serviço do modelo>>
        +doMes(Salao, YearMonth) List~ComissaoProfissional~
    }

    Salao "1" --> "*" Servico
    Salao "1" --> "*" Profissional
    Profissional "1" *-- "0..7" Jornada
    Profissional "1" --> "*" Bloqueio
    Profissional "*" --> "*" Servico
    Agendamento "*" --> "1" Profissional
    Agendamento "*" --> "1" Servico
    Agendamento "*" --> "1" Cliente
    Agendamento --> StatusAgendamento

    ServicoAgenda ..> CalculadoraHorarios
    ServicoAgenda ..> PoliticaFaltas
    CalculadoraHorarios ..> Jornada
    CalculadoraHorarios ..> Bloqueio
    CalculadoraHorarios ..> Agendamento
```

**Como ler:**

- `Agendamento` não é só um saco de dados: ele **sabe** quando pode ser cancelado sem custo e quais mudanças de estado são válidas (seção 14). É o oposto do "modelo anêmico" da seção 7.4.
- `CalculadoraHorarios` é Java puro: recebe jornada, bloqueios e agendamentos e devolve os horários livres. Não sabe de banco nem de HTTP, e por isso é testada sem subir nada.
- `ServicoAgenda` é a **porta de entrada do modelo** para os controllers: cada ação do usuário corresponde a um método dele, com a transação.

### 8.3 Diagrama de entidades persistidas

```mermaid
erDiagram
    SALAO ||--o{ SERVICO : oferece
    SALAO ||--o{ PROFISSIONAL : emprega
    SALAO ||--o{ CLIENTE : atende
    SALAO ||--o{ USUARIO_PAINEL : tem
    PROFISSIONAL ||--o{ JORNADA : trabalha
    PROFISSIONAL ||--o{ BLOQUEIO : tem
    PROFISSIONAL ||--o{ PROFISSIONAL_SERVICO : faz
    SERVICO ||--o{ PROFISSIONAL_SERVICO : "é feito por"
    PROFISSIONAL ||--o{ AGENDAMENTO : atende
    SERVICO ||--o{ AGENDAMENTO : "é usado em"
    CLIENTE ||--o{ AGENDAMENTO : marca
    AGENDAMENTO ||--o| PAGAMENTO_SINAL : exige

    SALAO {
        bigint id PK
        varchar slug UK
        varchar nome
        varchar fuso
        int antecedencia_minima_min
        int janela_dias
    }
    SERVICO {
        bigint id PK
        bigint salao_id FK
        varchar nome
        int duracao_min
        decimal preco
        boolean ativo
    }
    PROFISSIONAL {
        bigint id PK
        bigint salao_id FK
        varchar nome
        decimal percentual_comissao
        boolean ativo
    }
    PROFISSIONAL_SERVICO {
        bigint profissional_id PK,FK
        bigint servico_id PK,FK
    }
    JORNADA {
        bigint id PK
        bigint profissional_id FK
        smallint dia_semana
        time inicio
        time fim
        time pausa_inicio
        time pausa_fim
    }
    BLOQUEIO {
        bigint id PK
        bigint profissional_id FK
        timestamptz inicio
        timestamptz fim
        varchar motivo
    }
    CLIENTE {
        bigint id PK
        bigint salao_id FK
        varchar nome
        varchar email
        varchar telefone
    }
    AGENDAMENTO {
        bigint id PK
        bigint profissional_id FK
        bigint servico_id FK
        bigint cliente_id FK
        timestamptz inicio
        timestamptz fim
        decimal preco
        decimal sinal
        varchar status
        char token_cancelamento UK
        timestamptz criado_em
        timestamptz lembrete_enviado_em
        bigint versao
    }
    PAGAMENTO_SINAL {
        bigint id PK
        bigint agendamento_id FK
        decimal valor
        varchar id_pix UK
        varchar status
        timestamptz pago_em
    }
    USUARIO_PAINEL {
        bigint id PK
        bigint salao_id FK
        bigint profissional_id FK
        varchar email UK
        varchar senha_hash
        varchar perfil
    }
```

### 8.4 Restrição contra sobreposição

A regra RN06 é garantida por uma **restrição de exclusão** do PostgreSQL, que impede dois intervalos sobrepostos para o mesmo profissional entre os agendamentos ativos:

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE agendamento
  ADD CONSTRAINT agendamento_sem_sobreposicao
  EXCLUDE USING gist (
    profissional_id WITH =,
    tstzrange(inicio, fim, '[)') WITH &&
  )
  WHERE (status IN ('AGUARDANDO_SINAL', 'CONFIRMADO'));
```

O intervalo é fechado no início e aberto no fim (`'[)'`), então um corte das 10:00 às 10:30 e outro das 10:30 às 11:00 **não** se sobrepõem. A cláusula `WHERE` faz com que agendamentos cancelados, expirados, concluídos ou com falta não ocupem horário.

### 8.5 Sequência: escolher horário e agendar

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant N as Navegador (HTMX)
    participant AC as AgendaPublicaController
    participant SA as ServicoAgenda (Model)
    participant CH as CalculadoraHorarios (Model)
    participant DB as PostgreSQL
    participant V as Templates (View)

    C->>N: abre /s/esquina
    N->>AC: GET /s/esquina
    AC->>SA: dadosDaPaginaPublica("esquina")
    SA->>DB: salão, serviços, profissionais
    AC->>V: "publico/salao" + dados da tela
    V-->>N: página completa

    C->>N: escolhe "Corte + barba", "Qualquer", sábado 19/12
    N->>AC: GET /s/esquina/horarios?servico=3&prof=qualquer&dia=2026-12-19<br/>(cabeçalho HX-Request)
    AC->>SA: horariosDoDia(...)
    SA->>DB: jornadas, bloqueios e agendamentos do dia
    SA->>CH: livres(...) para cada profissional
    CH-->>SA: horários
    AC->>V: fragmento "publico/horarios :: lista"
    V-->>N: só a lista de horários (HTML parcial)

    C->>N: escolhe 12:10, preenche nome e e-mail, confirma
    N->>AC: POST /s/esquina/agendamentos (formulário + token CSRF)
    AC->>SA: agendar(pedido)
    SA->>DB: INSERT agendamento (restrição de exclusão)
    SA-->>AC: agendamento 4821
    AC-->>N: 303 See Other → /s/esquina/agendamentos/4821/confirmado
    N->>AC: GET .../confirmado
    AC->>V: "publico/confirmado"
    V-->>N: página de confirmação
```

---

## 9. As telas (Views)

### 9.1 Mapa das telas

| Tela | Template | Quem vê | Dados que recebe |
|---|---|---|---|
| Página do salão | `publico/salao.html` | Cliente | nome do salão, serviços, profissionais |
| Lista de horários | fragmento `publico/horarios.html :: lista` | Cliente | lista de `HorarioLivreDTO` (hora, profissional) |
| Formulário de confirmação | `publico/confirmar.html` | Cliente | serviço, profissional, horário, preço, sinal exigido |
| Pagar sinal | `publico/sinal.html` | Cliente | QR code PIX, valor, prazo de 15 min |
| Confirmado | `publico/confirmado.html` | Cliente | resumo e aviso de lembrete |
| Cancelar | `publico/cancelar.html` | Cliente | resumo e se ainda é grátis |
| Agenda do dia | `painel/agenda-dia.html` | Profissional e gerente | colunas por profissional, linhas de 10 min |
| Linha da agenda | fragmento `painel/agenda-dia.html :: linha` | Profissional e gerente | um agendamento após mudar de status |
| Serviços, profissionais, jornadas | `painel/cadastros/*.html` | Gerente | formulários |
| Comissões | `painel/comissoes.html` | Gerente | tabela do mês |

### 9.2 Layout e fragmentos

Os templates usam um **layout comum** (`layout/publico.html` e `layout/painel.html`) com cabeçalho e rodapé, e **fragmentos** reutilizáveis. O mesmo fragmento `horarios :: lista` é usado:

- dentro da página completa, na primeira carga;
- sozinho, como resposta às requisições do HTMX ao trocar de dia ou serviço.

### 9.3 HTMX: atualizar pedaços da página

O HTMX acrescenta atributos ao HTML para que um elemento faça uma requisição e troque um pedaço da página pela resposta, sem escrever JavaScript:

```html
<select name="servico"
        hx-get="/s/esquina/horarios"
        hx-include="[name='prof'],[name='dia']"
        hx-target="#horarios"
        hx-trigger="change">
  <option th:each="s : ${servicos}" th:value="${s.id}" th:text="|${s.nome} (${s.duracaoMin} min)|"></option>
</select>

<div id="horarios" th:replace="~{publico/horarios :: lista}"></div>
```

O servidor continua devolvendo **HTML**, não JSON. É o mesmo MVC: o controller escolhe uma View (agora um fragmento). Se o navegador estiver sem JavaScript, o formulário é enviado normalmente e a página inteira é devolvida.

### 9.4 A View só mostra

Exemplo do que a View **recebe pronto**, para não ter regra no template:

```java
public record LinhaAgendaDTO(
    String hora,              // "12:10"
    String cliente,           // "Júnior"
    String servico,           // "Corte + barba"
    String status,            // "CONFIRMADO"
    String classeCss,         // "status-confirmado"
    boolean podeMarcarFalta,  // calculado pelo modelo: agora ≥ início + 15 min
    boolean podeConcluir
) { }
```

---

## 10. Os controllers

### 10.1 Responsabilidades

| Controller | Ações | Chama no modelo |
|---|---|---|
| `AgendaPublicaController` | Página do salão, horários, confirmar, agendar | `ServicoAgenda` |
| `CancelamentoController` | Mostrar e confirmar cancelamento pelo token | `ServicoAgenda.cancelar` |
| `SinalWebhookController` | Receber confirmação do PIX simulado | `ServicoAgenda.confirmarSinal` |
| `PainelAgendaController` | Agenda do dia, concluir, falta, encaixe | `ServicoAgenda` |
| `CadastroController` | Serviços, profissionais, jornadas, bloqueios | `ServicoCadastro` |
| `RelatorioController` | Comissões do mês | `CalculadoraComissao` |

### 10.2 Um controller como deve ser

```java
@Controller
@RequestMapping("/s/{slug}")
class AgendaPublicaController {

    private final ServicoAgenda agenda;

    @GetMapping("/horarios")
    String horarios(@PathVariable String slug,
                    @RequestParam long servico,
                    @RequestParam(defaultValue = "qualquer") String prof,
                    @RequestParam LocalDate dia,
                    Model tela) {
        tela.addAttribute("horarios", agenda.horariosDoDia(slug, servico, prof, dia));
        return "publico/horarios :: lista";   // só o fragmento
    }

    @PostMapping("/agendamentos")
    String agendar(@PathVariable String slug,
                   @Valid @ModelAttribute("pedido") PedidoAgendamentoForm form,
                   BindingResult erros,
                   Model tela) {
        if (erros.hasErrors()) {
            tela.addAttribute("resumo", agenda.resumoParaConfirmar(slug, form));
            return "publico/confirmar";       // mostra os erros nos campos
        }
        Agendamento ag = agenda.agendar(form.paraPedido(slug));
        return ag.exigeSinal()
            ? "redirect:/s/" + slug + "/agendamentos/" + ag.getId() + "/sinal"
            : "redirect:/s/" + slug + "/agendamentos/" + ag.getId() + "/confirmado";
    }
}
```

Cada método tem a mesma forma: **ler a requisição, chamar o modelo uma vez, escolher a View**. Nenhum `if` de regra de negócio.

### 10.3 Post/Redirect/Get

Depois de um `POST` que muda dados, o controller nunca devolve uma página diretamente. Ele responde com **303 See Other** para uma URL de leitura, e o navegador faz um `GET`. Assim, apertar F5 na página de confirmação só recarrega a confirmação, sem criar outro agendamento.

### 10.4 Validação

| Onde | O quê | Exemplo |
|---|---|---|
| Formulário (*Bean Validation* no `PedidoAgendamentoForm`) | Formato | e-mail válido, nome com 2 a 80 caracteres, telefone com 10 ou 11 dígitos |
| Modelo (`ServicoAgenda`) | Regra de negócio | horário ainda livre, antecedência, janela de 30 dias |

Erros de formato voltam para o mesmo formulário com a mensagem ao lado do campo. Erros de regra voltam com uma mensagem no topo e a lista de horários atualizada.

---

## 11. O modelo

### 11.1 Cálculo dos horários livres

```text
livres(profissional, serviço, dia, agora):
  jornada ← jornada do profissional naquele dia da semana (sem jornada → nenhum horário)
  ocupados ← pausa + bloqueios do dia + agendamentos ativos do dia
  para t de jornada.inicio até jornada.fim − duração, de 10 em 10 minutos:
     se t < agora + antecedência: pula
     se [t, t + duração) não cruza nenhum intervalo de "ocupados": t é livre
```

O cálculo é feito no **fuso do salão** e convertido para UTC para comparar com os agendamentos gravados.

### 11.2 Transições do agendamento dentro da entidade

```java
public ResultadoCancelamento cancelarPeloCliente(Instant agora) {
    exigirStatus(CONFIRMADO, AGUARDANDO_SINAL);
    if (podeCancelarSemCusto(agora)) {
        this.status = CANCELADO;
        return ResultadoCancelamento.semCusto();
    }
    this.status = FALTA;                          // RN08: cancelamento tardio conta como falta
    return ResultadoCancelamento.comFalta(this.sinal);
}

public boolean podeCancelarSemCusto(Instant agora) {
    return agora.isBefore(inicio.minus(Duration.ofHours(2)));
}
```

### 11.3 Comissão

```text
para cada profissional:
  base = Σ preço dos agendamentos CONCLUIDO no mês + Σ sinal dos agendamentos FALTA no mês
  comissão = base × percentual
```

### 11.4 Por que a restrição de banco, e não só o código

O `ServicoAgenda` confere se o horário está livre antes de gravar. Mas entre conferir e gravar, outro cliente pode gravar o mesmo horário. Em vez de trancar a tabela, o Navalha deixa o **banco** recusar a segunda gravação (restrição de exclusão da seção 8.4). O `ServicoAgenda` captura o erro e devolve `HorarioOcupadoException`, que o controller transforma na mensagem "este horário acabou de ser ocupado".

---

## 12. ADR-U2-01: MVC com telas geradas no servidor

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-12 |
| **Contexto** | Produto para salões pequenos, com muitas telas simples (formulários, listas, agenda) e uma página pública que precisa carregar rápido em celulares e ser encontrada por buscadores. Equipe pequena, sem especialista em front-end. |
| **Decisão** | Padrão MVC com Spring MVC e Thymeleaf, telas geradas no servidor. HTMX para atualizar partes da página (horários, linha da agenda) sem escrever uma aplicação JavaScript. Modelo rico, controllers finos, Views sem regra. |
| **Alternativas consideradas** | **SPA (React, Angular) + API REST:** mais interatividade, mas duas bases de código, duplicação de validação e página pública mais pesada e menos amigável a buscadores. Fica para o MVVM, onde o tema pede uma tela muito interativa. **MVC sem HTMX:** funciona, mas cada troca de dia recarregaria a página inteira. |
| **Consequências** | (+) Uma só base de código. Páginas leves, que funcionam sem JavaScript. Validação num lugar só. (−) Interatividade limitada a trocas de fragmentos. O servidor gera todo o HTML, o que custa mais processamento que devolver JSON. Reavaliar se surgir um aplicativo móvel nativo, que precisaria de API. |

---

## 13. Estrutura de pacotes

```
br/pucminas/navalha
├── NavalhaApplication.java
├── web                                  ← CONTROLLER
│   ├── publico/   AgendaPublicaController, CancelamentoController, SinalWebhookController
│   ├── painel/    PainelAgendaController, CadastroController, RelatorioController
│   ├── form/      PedidoAgendamentoForm, ServicoForm, JornadaForm      (dados que chegam)
│   ├── tela/      HorarioLivreDTO, LinhaAgendaDTO, ComissaoDTO           (dados da tela)
│   └── ErrosWebHandler.java             (@ControllerAdvice: páginas de erro)
├── modelo                               ← MODEL
│   ├── entidades/ Salao, Servico, Profissional, Jornada, Bloqueio, Cliente, Agendamento
│   ├── servicos/  ServicoAgenda, ServicoCadastro, CalculadoraHorarios,
│   │              PoliticaFaltas, CalculadoraComissao
│   ├── excecoes/  HorarioOcupadoException, AntecedenciaInsuficienteException, ...
│   └── repositorios/
├── notificacao/   EnvioEmail (usa templates de e-mail do Thymeleaf)
└── agendador/     LembreteJob, ExpiracaoSinalJob

src/main/resources
├── templates                            ← VIEW
│   ├── layout/    publico.html, painel.html
│   ├── publico/   salao.html, horarios.html, confirmar.html, sinal.html, confirmado.html, cancelar.html
│   ├── painel/    agenda-dia.html, comissoes.html, cadastros/*.html
│   ├── email/     confirmacao.html, lembrete.html, cancelamento.html
│   └── erro/      404.html, 500.html
├── static/        css/, js/htmx.min.js
└── db/migration/  V1__esquema.sql, V2__exclusao.sql, V3__dados_exemplo.sql
```

**Regras de dependência** (ArchUnit):

1. `modelo` não depende de `web`, de `org.springframework.web` nem de `org.springframework.ui`.
2. `web` não depende de `modelo.repositorios`: o controller fala só com os serviços do modelo.
3. As classes em `web.tela` são *records* sem nenhuma dependência de `modelo.entidades`. A View nunca recebe uma entidade.
4. Nenhum template chama métodos de serviço (verificado por um teste que procura `@` de *bean* nos templates).

---

## 14. Ciclo de vida do agendamento

```mermaid
stateDiagram-v2
    [*] --> CONFIRMADO: agendado (cliente sem histórico de faltas)
    [*] --> AGUARDANDO_SINAL: agendado (3 faltas em 90 dias)
    AGUARDANDO_SINAL --> CONFIRMADO: sinal pago
    AGUARDANDO_SINAL --> EXPIRADO: 15 min sem pagamento
    CONFIRMADO --> CANCELADO: cliente cancela até 2 h antes
    CONFIRMADO --> FALTA: cliente cancela com menos de 2 h
    CONFIRMADO --> FALTA: profissional marca falta (≥ 15 min depois do início)
    CONFIRMADO --> CONCLUIDO: profissional marca atendido
    CANCELADO --> [*]
    EXPIRADO --> [*]
    FALTA --> [*]
    CONCLUIDO --> [*]
```

Só `AGUARDANDO_SINAL` e `CONFIRMADO` ocupam horário (seção 8.4).

---

## 15. Rotas

As rotas devolvem **páginas ou fragmentos HTML**, não JSON.

| Método | Rota | Controller | Responde |
|---|---|---|---|
| GET | `/s/{slug}` | AgendaPublica | página do salão |
| GET | `/s/{slug}/horarios?servico=&prof=&dia=` | AgendaPublica | fragmento com a lista |
| GET | `/s/{slug}/confirmar?servico=&prof=&inicio=` | AgendaPublica | formulário |
| POST | `/s/{slug}/agendamentos` | AgendaPublica | 303 para sinal ou confirmado |
| GET | `/s/{slug}/agendamentos/{id}/sinal` | AgendaPublica | QR code do PIX |
| GET | `/s/{slug}/agendamentos/{id}/confirmado` | AgendaPublica | confirmação |
| GET | `/cancelar/{token}` | Cancelamento | resumo e aviso de custo |
| POST | `/cancelar/{token}` | Cancelamento | 303 para resultado |
| POST | `/webhooks/pix` | SinalWebhook | 200 (o único ponto JSON, chamado pelo provedor) |
| GET | `/painel/agenda?dia=` | PainelAgenda | agenda do dia |
| POST | `/painel/agendamentos/{id}/concluir` | PainelAgenda | fragmento da linha |
| POST | `/painel/agendamentos/{id}/falta` | PainelAgenda | fragmento da linha |
| POST | `/painel/encaixes` | PainelAgenda | 303 para a agenda |
| GET, POST | `/painel/servicos`, `/painel/profissionais`, `/painel/profissionais/{id}/jornada`, `/painel/bloqueios` | Cadastro | formulários e 303 |
| GET | `/painel/comissoes?mes=2026-12` | Relatorio | relatório |

---

## 16. Exemplo completo: um sábado na barbearia

### 16.1 O cenário

A **Barbearia Esquina**, no bairro Santa Tereza, em Belo Horizonte, usa o Navalha no endereço `/s/esquina`.

**Serviços**

| Serviço | Duração | Preço |
|---|---|---|
| Corte | 30 min | R$ 50,00 |
| Barba | 20 min | R$ 35,00 |
| Corte + barba | 50 min | R$ 75,00 |
| Pigmentação | 40 min | R$ 60,00 |

**Profissionais no sábado, 19/12/2026**

| Profissional | Jornada | Pausa | Comissão |
|---|---|---|---|
| Rafael | 09:00–17:00 | 12:00–13:00 | 50% |
| Thiago | 09:00–14:00 | — | 45% |
| Marcos | 10:00–18:00 | 13:00–14:00 | 40% |

**Agenda já marcada às 08:00 de sábado**

| Rafael | Thiago | Marcos |
|---|---|---|
| 09:00–09:50 corte + barba | 09:00–09:30 corte | 10:00–10:50 corte + barba |
| 10:00–10:30 corte | 09:30–10:20 corte + barba | 11:00–11:30 corte |
| 10:30–11:00 corte | 10:20–10:50 corte | 11:30–12:10 pigmentação |
| 11:20–12:00 pigmentação | 11:00–11:50 corte + barba | 14:00–14:30 corte |
| 13:00–13:50 corte + barba | 12:30–13:00 corte | 15:10–16:00 corte + barba |
| 14:30–15:00 corte | | 16:00–16:30 corte |
| 15:00–15:20 barba | | 17:00–17:30 corte |
| 16:00–16:50 corte + barba | | |

### 16.2 Os horários livres

Às 08:00, o cliente **Júnior** abre a página, escolhe **Corte + barba (50 min)** e **Qualquer profissional**. Com a antecedência de 1 hora, os horários a partir das 09:00 valem.

| Profissional | Intervalos vagos no dia | Cabem 50 min? | Horários oferecidos |
|---|---|---|---|
| Rafael | 09:50–10:00 (10), 11:00–11:20 (20), 13:50–14:30 (40), 15:20–16:00 (40), 16:50–17:00 (10) | não | nenhum |
| Thiago | 10:50–11:00 (10), 11:50–12:30 (40), 13:00–14:00 (60) | só o último | **13:00, 13:10** |
| Marcos | 10:50–11:00 (10), 12:10–13:00 (50), 14:30–15:10 (40), 16:30–17:00 (30), 17:30–18:00 (30) | só 12:10–13:00 | **12:10** |

A lista mostrada ao Júnior: **12:10 (Marcos), 13:00 (Thiago), 13:10 (Thiago)**.

O intervalo de 12:10 a 13:00 do Marcos tem **exatamente** 50 minutos: o atendimento termina às 13:00, no início da pausa, e não a cruza, porque o intervalo é aberto no fim (RN02).

Se o Júnior escolhesse só **Corte (30 min)**, a lista seria bem maior:

| Profissional | Horários de corte |
|---|---|
| Rafael | 13:50, 14:00, 15:20, 15:30 |
| Thiago | 11:50, 12:00, 13:00, 13:10, 13:20, 13:30 |
| Marcos | 12:10, 12:20, 12:30, 14:30, 14:40, 16:30, 17:30 |

### 16.3 Júnior e Felipe querem 12:10 com o Marcos

Às 08:14m05s, Júnior e Felipe estão os dois na tela de confirmação do horário 12:10 com o Marcos, e clicam em "Confirmar" quase juntos.

| Instante | Júnior | Felipe |
|---|---|---|
| 08:14:05.310 | `INSERT` aceito: agendamento 4821, `CONFIRMADO` | — |
| 08:14:05.322 | — | `INSERT` recusado pela restrição `agendamento_sem_sobreposicao` |
| 08:14:05.330 | 303 → página de confirmação | Formulário de volta com a mensagem "Este horário acabou de ser ocupado. Veja os horários disponíveis:" e a lista atualizada: **13:00 e 13:10 (Thiago)** |

Felipe escolhe 13:00 com o Thiago.

### 16.4 O cliente com sinal

**Caio** faltou três vezes desde outubro na Esquina. Às 09:30, ele quer um corte + barba, mas os três horários que restavam já foram ocupados pelo Júnior (12:10, Marcos) e pelo Felipe (13:00, Thiago), e o das 13:10 com o Thiago deixou de caber. Ele marca então só um **Corte às 14:00 com o Rafael**.

| Passo | Resultado |
|---|---|
| `PoliticaFaltas.exigeSinal` | 3 faltas nos últimos 90 dias (RN09): **sim** |
| Valor do sinal | 50,00 × 30% = **R$ 15,00** |
| Agendamento | `AGUARDANDO_SINAL`, segura o horário até 09:45 (RN10) |
| Tela | QR code do PIX de R$ 15,00 e o aviso "o horário fica reservado por 15 minutos" |
| 09:38 | Webhook do PIX simulado: pago. Agendamento `CONFIRMADO` |
| 14:00 | Caio comparece. No salão, paga 50,00 − 15,00 = **R$ 35,00** (RN11) |

### 16.5 A falta do Júnior

O Júnior não aparece às 12:10. Às **12:25** (15 minutos depois, RN08), o Marcos clica em "Falta" na agenda do dia. O HTMX troca só a linha do agendamento, que fica cinza com o status `FALTA`. Como o Júnior não pagou sinal, nada é retido. É a **primeira** falta dele nos últimos 90 dias.

### 16.6 Comissões de dezembro

No dia 31/12, o gerente abre `/painel/comissoes?mes=2026-12`:

| Profissional | Cortes | Barbas | Corte + barba | Pigmentações | Concluídos (R$) | Sinais retidos (R$) | Base (R$) | % | **Comissão (R$)** |
|---|---|---|---|---|---|---|---|---|---|
| Rafael | 60 | 25 | 40 | 8 | 7.355,00 | — | 7.355,00 | 50% | **3.677,50** |
| Thiago | 45 | 30 | 20 | 5 | 5.100,00 | — | 5.100,00 | 45% | **2.295,00** |
| Marcos | 70 | 10 | 35 | 12 | 7.195,00 | 22,50 | 7.217,50 | 40% | **2.887,00** |

**Como chega aos números (Rafael):** 60 × 50,00 + 25 × 35,00 + 40 × 75,00 + 8 × 60,00 = 3.000,00 + 875,00 + 3.000,00 + 480,00 = **7.355,00**. Metade disso é 3.677,50.

**Marcos** teve um cliente que pagou sinal de R$ 22,50 e faltou no dia 22/12. O sinal retido entra na base da comissão dele (RN12): (7.195,00 + 22,50) × 40% = 2.887,00.

---

## 17. Tratamento de erros

Como as respostas são páginas, os erros também são **páginas** ou **mensagens dentro do formulário**.

| Situação | Onde | O que o usuário vê |
|---|---|---|
| Campo inválido no formulário | Bean Validation | Mesmo formulário, mensagem ao lado do campo |
| Horário ocupado entre a escolha e a confirmação | Modelo (restrição do banco) | Formulário com aviso no topo e a lista atualizada |
| Antecedência menor que 1 hora | Modelo | Aviso "escolha um horário a partir de 13:20" |
| Link de cancelamento inválido ou já usado | Modelo | Página "este agendamento não pode mais ser cancelado" |
| Cancelamento com menos de 2 h | Modelo | Página avisa que vai contar como falta e pede confirmação |
| Marcar falta antes de 15 min do início | Modelo | Botão "Falta" aparece desabilitado (`podeMarcarFalta = false`) e, se forçado, mensagem de erro |
| Salão inexistente | Controller | Página 404 do Navalha |
| Erro inesperado | `ErrosWebHandler` | Página 500 genérica, sem detalhes técnicos. Detalhe no log |
| Requisição HTMX com erro | `ErrosWebHandler` | Fragmento de alerta no lugar do alvo, com o código HTTP correto |

---

## 18. Segurança

Esta seção liga com o OWASP Top Ten, visto no Módulo 01. Aplicações MVC com telas no servidor têm riscos próprios.

| Risco | Como aparece no Navalha | Tratamento |
|---|---|---|
| **Cross-Site Request Forgery (CSRF)** | Um site malicioso faz o navegador do gerente enviar um `POST` para `/painel/bloqueios` | Token CSRF do Spring Security em todos os formulários (o Thymeleaf insere sozinho) e no cabeçalho das requisições HTMX |
| **Cross-Site Scripting (XSS)**, dentro de *Injection* | Cliente agenda com o nome `<script>...</script>`, que aparece na agenda do salão | `th:text` escapa tudo por padrão. `th:utext` (sem escape) é proibido por regra de revisão. Cabeçalho `Content-Security-Policy` sem scripts inline |
| **Broken Access Control** | Profissional de um salão vendo a agenda de outro, ou um profissional vendo comissões | Todo acesso ao painel filtra pelo `salao_id` do usuário logado. Comissões só para o perfil gerente |
| **Atribuição em massa** | Formulário com um campo extra `status=CONCLUIDO` | Formulários são classes próprias (`PedidoAgendamentoForm`) só com os campos permitidos. Entidades nunca são preenchidas direto da requisição |
| **Link de cancelamento adivinhável** | `/cancelar/4821` | Token aleatório de 32 caracteres, de uso único |
| **Identification and Authentication Failures** | Senha fraca no painel | Senhas com BCrypt, limite de tentativas, sessão com cookie `HttpOnly`, `Secure` e `SameSite=Lax` |
| **Webhook falso do PIX** | Alguém confirma um sinal sem pagar | Assinatura HMAC do provedor simulado |
| **Dados pessoais (LGPD)** | Telefone e e-mail dos clientes | Visíveis só para o salão em que o cliente agendou. Agenda do profissional mostra só o primeiro nome |

---

## 19. Estratégia de testes

### 19.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| Unitário do modelo | `CalculadoraHorarios`, `Agendamento`, `PoliticaFaltas`, `CalculadoraComissao` | JUnit puro |
| Controller | Rotas, escolha da View, redirecionamentos, validação | `@WebMvcTest` com MockMvc e o modelo simulado |
| View | Templates renderizam o esperado | MockMvc + verificação do HTML (Jsoup) |
| Banco | Restrição de exclusão, consultas | `@DataJpaTest` com PostgreSQL via Testcontainers (a restrição não existe no H2) |
| Ponta a ponta | Fluxo de agendamento no navegador | Playwright contra o Compose |
| Arquitetura | Dependências entre `web`, `modelo` e `tela` | ArchUnit |

### 19.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | Corte + barba, Rafael, sábado 19/12 | nenhum horário |
| T02 | Corte + barba, Thiago | 13:00 e 13:10 |
| T03 | Corte + barba, Marcos | 12:10 (termina exatamente no início da pausa) |
| T04 | Corte, Marcos, agora = 13:20 (antecedência até 14:20) | 14:30, 14:40, 16:30, 17:30 |
| T05 | Dia sem jornada (domingo) | nenhum horário |
| T06 | Bloqueio das 15:00 às 16:00 | horários dentro do bloqueio somem |
| T07 | Data a 31 dias | recusada (RN04) |
| T08 | Dois `INSERT` simultâneos no mesmo intervalo | um aceito, outro recusado pela restrição |
| T09 | Agendamentos 10:00–10:30 e 10:30–11:00 | ambos aceitos |
| T10 | Qualquer profissional, empate de atendimentos | profissional em ordem alfabética |
| T11 | Cancelar 2 h e 1 min antes | `CANCELADO` |
| T12 | Cancelar 1 h 59 min antes | `FALTA` |
| T13 | Marcar falta 14 min depois do início | recusado |
| T14 | Cliente com 3 faltas em 90 dias | `AGUARDANDO_SINAL`, sinal 22,50 para corte + barba |
| T15 | Cliente com 3 faltas, a mais antiga há 91 dias | sem sinal |
| T16 | Sinal não pago em 15 min | `EXPIRADO` e horário livre de novo |
| T17 | Comissões de dezembro do exemplo | 3.677,50, 2.295,00 e 2.887,00 |
| T18 | Mudança de preço depois de agendar | agendamento mantém o preço antigo |
| T19 | F5 depois de agendar | nenhum agendamento novo (PRG) |
| T20 | `POST` sem token CSRF | 403 |
| T21 | Nome do cliente com `<script>` | aparece escapado na agenda |
| T22 | Profissional do salão A abre a agenda do salão B | 403 |
| T23 | Requisição HTMX de horários | devolve só o fragmento, sem `<html>` |
| T24 | Controller importa um repositório | ArchUnit falha |
| T25 | View recebe uma entidade JPA | ArchUnit falha (os DTOs de tela não dependem de entidades) |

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
| `app` | build local | **8080** | Aplicação MVC (páginas e painel) |
| `postgres` | `postgres:16-alpine` | não | Banco |
| `mailpit` | `axllent/mailpit:v1.21` | **8025** | Caixa de e-mail de teste (confirmações e lembretes) |

### 20.2 `docker-compose.yml`

```yaml
name: navalha

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: navalha
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - pg-dados:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d navalha"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [navalha]

  mailpit:
    image: axllent/mailpit:v1.21
    ports:
      - "8025:8025"
    networks: [navalha]

  app:
    build: .
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://postgres:5432/navalha
      DB_USER: ${DB_USER}
      DB_PASSWORD: ${DB_PASSWORD}
      SMTP_HOST: mailpit
      SMTP_PORT: "1025"
      PIX_WEBHOOK_SECRET: ${PIX_WEBHOOK_SECRET}
      URL_PUBLICA: http://localhost:8080
    depends_on:
      postgres: { condition: service_healthy }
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
    networks: [navalha]

volumes:
  pg-dados:

networks:
  navalha:
```

### 20.3 `Dockerfile`

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S navalha && adduser -S navalha -G navalha
WORKDIR /app
COPY --from=build /src/target/*.jar /app/app.jar
USER navalha
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

Copiar o `pom.xml` e baixar as dependências **antes** de copiar o código faz o Docker reaproveitar essa camada: mudar um template não baixa tudo de novo.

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
  thymeleaf:
    cache: true
  mail:
    host: ${SMTP_HOST}
    port: ${SMTP_PORT}

server:
  error:
    include-stacktrace: never
  servlet:
    session:
      cookie:
        http-only: true
        same-site: lax

navalha:
  url-publica: ${URL_PUBLICA}
  lembrete-horas-antes: 24
  sinal:
    percentual: 30
    prazo-minutos: 15
  faltas:
    limite: 3
    janela-dias: 90
```

`open-in-view: false` é a regra da seção 7.4 virando configuração: se uma View tentar carregar dados do banco durante a renderização, dá erro na hora.

### 20.5 `.env.exemplo`

```dotenv
DB_USER=navalha
DB_PASSWORD=troque-esta-senha
PIX_WEBHOOK_SECRET=troque-este-segredo
```

### 20.6 Roteiro de teste depois de subir

A migração `V3__dados_exemplo.sql` cria a Barbearia Esquina, os serviços, os três barbeiros com as jornadas e a agenda da seção 16.1. Para testar, use a data de sábado 19/12/2026 ou ajuste as datas do script.

1. Abrir `http://localhost:8080/s/esquina`, escolher **Corte + barba**, **Qualquer profissional** e **19/12**. A lista deve mostrar 12:10 (Marcos), 13:00 e 13:10 (Thiago).
2. Trocar para **Corte** e ver a lista mudar **sem recarregar a página** (ferramentas do navegador → Rede: só um fragmento HTML).
3. Abrir duas abas, escolher 12:10 com o Marcos nas duas e confirmar em sequência. A segunda mostra o aviso de horário ocupado.
4. Abrir `http://localhost:8025` e ver o e-mail de confirmação com o link de cancelamento.
5. Entrar no painel (`http://localhost:8080/painel`, usuário gerente de exemplo do script) e ver a agenda do dia com as três colunas.
6. Marcar uma falta e ver só a linha mudar.
7. Abrir `/painel/comissoes?mes=2026-12`.
8. Desligar o JavaScript do navegador e repetir o passo 1: a página continua funcionando, com recarga completa.

---

## 21. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Compose, esquema, restrição de exclusão e dados de exemplo | T08 e T09 verdes |
| 2 | `CalculadoraHorarios` | T01–T07 verdes |
| 3 | Entidade `Agendamento` com transições | T11–T13 verdes |
| 4 | Página pública com Thymeleaf, sem HTMX | Agendar de ponta a ponta com recarga completa |
| 5 | HTMX nos horários e na agenda do dia | T23 verde |
| 6 | Sinal e política de faltas | T14–T16 verdes |
| 7 | Painel, login e cadastros | T20 e T22 verdes |
| 8 | E-mails e lembretes | Mailpit recebe confirmação e lembrete |
| 9 | Comissões | T17 verde |
| 10 | ArchUnit e testes de View | T24, T25 e T21 verdes |

---

## 22. Ponte para os próximos padrões da Unidade 2

| Próximo padrão | O que muda em relação ao Navalha |
|---|---|
| **MVVM** | O "pacote de dados da tela" da seção 7.3 vira um **ViewModel** com estado próprio, e a tela passa a se **ligar** a ele (*data binding*): quando o dado muda, a tela muda sozinha, sem o controller escolher uma View de novo. Faz sentido quando a tela é muito interativa e fica aberta por muito tempo, como um painel ao vivo |
| **DDD** | `Agendamento` já é uma entidade rica. Com DDD, ele vira a raiz de um **agregado**, a "agenda do profissional no dia" pode virar outro, e conceitos como `Intervalo`, `Duracao` e `Dinheiro` viram *value objects* |
| **Arquitetura Limpa** | O `modelo` ainda depende do Spring e do JPA (anotações nas entidades). Na Arquitetura Limpa, as regras ficam no centro, sem framework, e o MVC passa a ser só um **adaptador** de entrada entre outros possíveis (uma API, um *bot* de WhatsApp) |

---

## 23. Glossário

| Termo | Significado |
|---|---|
| MVC | Model-View-Controller: padrão que separa dados e regras, apresentação e tratamento das ações do usuário |
| Controlador frontal (*front controller*) | Ponto único que recebe todas as requisições e as distribui. No Spring, o `DispatcherServlet` |
| Template | Arquivo HTML com marcações que o servidor preenche com dados (Thymeleaf) |
| Fragmento | Parte de um template que pode ser renderizada sozinha |
| HTMX | Biblioteca que permite trocar partes da página por HTML vindo do servidor, usando atributos no próprio HTML |
| Post/Redirect/Get | Depois de um `POST`, redirecionar para um `GET`, para evitar reenvio do formulário |
| Modelo anêmico | Entidades sem comportamento, com as regras espalhadas em outras classes |
| DTO | Objeto simples só para transportar dados, sem regra |
| Restrição de exclusão | Restrição do PostgreSQL que impede linhas que "conflitam" segundo operadores escolhidos, como intervalos sobrepostos |
| CSRF | Ataque que faz o navegador da vítima enviar uma requisição autenticada sem ela saber |
| XSS | Ataque que injeta script numa página vista por outras pessoas |
| Sinal | Valor pago antecipadamente para garantir o horário |
| Encaixe | Agendamento feito pelo salão, fora da página pública |

---

## 24. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (estilo em camadas e separação de responsabilidades).
- MARTIN, R. *Clean Architecture* (Unidade 2: separação entre regras e entrega, para a ponte com o tema seguinte).
- EVANS, E. *Domain-Driven Design* (Unidade 2: modelo rico, para a ponte com o DDD).

**Documentação**

- Spring Framework, Web MVC: https://docs.spring.io/spring-framework/reference/web/webmvc.html
- Thymeleaf: https://www.thymeleaf.org/documentation.html
- HTMX: https://htmx.org/docs/
- PostgreSQL, restrições de exclusão: https://www.postgresql.org/docs/16/ddl-constraints.html#DDL-CONSTRAINTS-EXCLUSION
- OWASP, *Cross-Site Request Forgery Prevention Cheat Sheet*: https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html
- OWASP, *Cross Site Scripting Prevention Cheat Sheet*: https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 25. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem PostgreSQL e Mailpit com Testcontainers, nas mesmas imagens do Compose). O Maven vem pelo *wrapper*.

```bash
./mvnw verify                                        # 68 testes: unidade, integração, web e arquitetura
cp .env.exemplo .env && docker compose up --build    # app em :8080 e Mailpit em :8025; o banco não fica exposto
```

| Endereço | O que é |
|---|---|
| `http://localhost:8080/s/esquina` | Página pública da Barbearia Esquina |
| `http://localhost:8080/painel` | Painel; entre com `gerente@esquina.com.br` (ou `rafael@`, `thiago@`, `marcos@esquina.com.br`) e a senha de `PAINEL_SENHA` |
| `http://localhost:8025` | Mailpit: confirmações, cancelamentos e lembretes |

O `.env.exemplo` já traz `RELOGIO_INICIO=2026-12-19T08:00:00-03:00`: o relógio da aplicação começa no sábado da seção 16 às 08:00 e anda normalmente a partir daí, então o roteiro da seção 20.6 funciona sem mexer nas datas do script. Deixe a variável vazia para usar o relógio real. Como o relógio anda, para marcar uma falta (passo 6) espere até 15 minutos depois do início de um atendimento, ou suba de novo com um `RELOGIO_INICIO` mais tarde, como `2026-12-19T09:20:00-03:00`.

Os usuários do painel nascem no script sem senha. Na primeira subida, quem ainda não tem senha recebe `PAINEL_SENHA`, gravada com BCrypt; trocar a variável depois não muda as senhas já gravadas (para recomeçar, `docker compose down -v`).

Para ver o sinal (RN09), agende como **Caio** (`caio@exemplo.com`), que tem 3 faltas nos últimos 90 dias. A tela do sinal mostra o QR code e o PIX copia e cola e verifica o pagamento a cada 3 segundos. Com `PIX_SIMULADO=true`, o botão *Simular o pagamento do PIX* faz o papel do provedor: chama `POST /webhooks/pix` com o corpo assinado por HMAC, e a tela vai sozinha para a confirmação. O webhook também pode ser chamado à mão:

```bash
CORPO='{"idPix":"<idPix da tela>","valor":22.50,"status":"PAGO"}'
ASSINATURA=$(printf '%s' "$CORPO" | openssl dgst -sha256 -hmac 'troque-este-segredo' | sed 's/^.* //')
curl -i localhost:8080/webhooks/pix -H 'Content-Type: application/json' -H "X-Assinatura: sha256=$ASSINATURA" -d "$CORPO"
```

| Variável | Padrão | Para quê |
|---|---|---|
| `DB_USER`, `DB_PASSWORD` | — | Credenciais do PostgreSQL |
| `PIX_WEBHOOK_SECRET` | — | Segredo do HMAC do webhook do PIX |
| `PAINEL_SENHA` | — | Senha inicial dos usuários de exemplo do painel |
| `RELOGIO_INICIO` | vazio | Instante em que o relógio da aplicação começa |
| `PIX_SIMULADO` | `true` | Liga o botão que simula o provedor PIX; desligue em produção |
| `COOKIE_SEGURO` | `false` | Marca o cookie de sessão como `Secure`; ligue atrás de HTTPS |

## 26. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Data do exemplo | Relógio ajustável por `RELOGIO_INICIO`, que começa no instante dado e anda a partir dele; nos testes, um relógio controlado pelo próprio teste | O script de exemplo fica com as datas da seção 16, e o roteiro funciona em qualquer dia |
| Senha do painel | Usuários criados sem senha no script; a senha vem de `PAINEL_SENHA` na primeira subida | Nenhum segredo (nem um hash de senha conhecida) fica no repositório |
| Valores fora das entidades | `StatusAgendamento`, `Perfil` e `ResultadoCancelamento` ficam em `modelo.valores` | A regra 3 proíbe `web.tela` de depender de `modelo.entidades`, mas a tela precisa saber o status |
| Dados das telas de cadastro | Os cadastros recebem os *records* de `modelo.dados` direto; agenda, horários e comissões passam por `web.tela`, já formatados | Os cadastros só mostram o que foi digitado; formatar data, dinheiro e rótulo é trabalho da tela |
| Cancelar com sinal pendente | `AGUARDANDO_SINAL` cancela sem custo a qualquer momento | Nada foi pago, e o horário ainda não estava garantido |
| Sinal pago depois do prazo | O pagamento é registrado e o webhook responde `PAGO_APOS_EXPIRAR`; o agendamento continua `EXPIRADO` | O horário já pode ter outro dono; a devolução fica com o salão |
| Lembrete | Enviado 24 h antes só para agendamentos criados mais de 24 h antes do início | Quem agenda para daqui a duas horas acabou de receber a confirmação |
| Encaixe (RF12) | Só o gerente; sem antecedência mínima (aceita até 10 minutos atrás), sem sinal, com e-mail obrigatório | É o cliente que está no balcão; o e-mail leva o link de cancelamento |
| Confirmação e sinal | As páginas de confirmação e de sinal só abrem na sessão que criou o agendamento; fora dela, 404 | Os ids são sequenciais; sem isso, qualquer um veria nome e horário de outro cliente (LGPD) |
| Grade da agenda | Linhas de 10 minutos, do primeiro início ao último fim entre jornadas e agendamentos do dia | Um encaixe fora da jornada também aparece |
| Rota a mais | `GET/POST /painel/salao` para nome, endereço, fuso, antecedência e janela (RF01) | A seção 15 não listava a tela do salão |
| Jornada e bloqueio | Mudar a jornada ou criar um bloqueio não cancela agendamentos já feitos | O salão decide com o cliente; o sistema não desmarca ninguém sozinho |
| Limite de tentativas de login | 5 falhas bloqueiam o e-mail por 15 minutos, contadas em memória | Uma instância só no MVP; com várias, o contador iria para o banco |
| Cookie de sessão | `HttpOnly` e `SameSite=Lax` sempre; `Secure` por `COOKIE_SEGURO` | Em `http://localhost` um cookie `Secure` não volta e o login não funcionaria |
| PIX simulado | Um controller separado (`pixsimulado`), ligado por `PIX_SIMULADO`, que chama o webhook por HTTP com o corpo assinado | O caminho do webhook é o mesmo de um provedor real, inclusive a conferência do HMAC |
| Redirecionamentos | Todo `redirect:` responde 303 | Depois de um `POST`, o navegador sempre faz `GET` (PRG) |
| Erros em HTMX | Respostas 4xx e 5xx de HTMX trazem um aviso que vai para `#avisos` (`HX-Retarget`) | A linha ou a lista não é trocada por uma mensagem de erro |
| Comissões | Colunas de serviço na ordem do cadastro e profissionais em ordem de cadastro | É a ordem da tabela da seção 16.6 |
| Teste ponta a ponta | O fluxo no navegador (Playwright, seção 19.1) não foi automatizado; os testes web usam MockMvc com Jsoup sobre o HTML gerado, e o roteiro 20.6 foi repetido à mão no Compose | Evita um navegador no `verify`; o que o Playwright veria está coberto pelo HTML e pelos fragmentos |
