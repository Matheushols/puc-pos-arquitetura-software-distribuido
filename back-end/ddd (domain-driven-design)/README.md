# Chave: plataforma de aluguel residencial (Domain-Driven Design)

**[Read this in English](#english)** · **[Ler em português](#português)**

> **Módulo 02 – Arquitetura de Back End · Unidade 2 – Padrão DDD**
> Terceiro backend da Unidade 2. O domínio segue as plataformas de aluguel residencial que já existem no mercado, como QuintoAndar e Loft: o proprietário anuncia, o inquilino propõe, a plataforma analisa, formaliza o contrato, cobra o aluguel todo mês, repassa ao proprietário, reajusta uma vez por ano e cuida da saída. O nome "Chave", os imóveis, as pessoas e os valores deste documento são fictícios.
> **Tecnologias (todas gratuitas e de código aberto):** Spring Boot, Spring Modulith (Apache 2.0), jMolecules (Apache 2.0), ArchUnit, PostgreSQL, WireMock, Mailpit e Docker Compose.

**Status:** implementado. As dez etapas do [plano](#23-plano-de-implementação) estão concluídas, com 97 testes verdes e os casos T01 a T23 cobertos. O exemplo da seção 18 roda inteiro pela API num teste de integração (de proposta a acerto da caução), contra PostgreSQL de verdade (Testcontainers) e WireMock; as fronteiras dos módulos são verificadas pelo Spring Modulith e os papéis do DDD pelo ArchUnit com as regras do jMolecules; e o roteiro da seção 22.7 foi repetido no Compose com `scripts/roteiro.sh`. Para rodar, veja [Como rodar](#26-como-rodar). As escolhas feitas onde a especificação era omissa estão em [Decisões de implementação](#27-decisões-de-implementação).

> **Aviso:** as regras jurídicas deste documento seguem a Lei do Inquilinato (Lei 8.245/1991) no que ela tem de mais conhecido, para fins didáticos. Percentuais de multa por atraso, taxa de administração e índices de reajuste usados no exemplo são **contratuais ou ilustrativos**. Uma implementação real precisa de revisão jurídica.

---

## English

**Chave** is a residential rental platform that covers the whole life of a lease: listing, proposal, tenant screening, contract, monthly billing, payouts to the owner, yearly adjustment, inspections and deposit settlement. It is a modular monolith designed with Domain-Driven Design.

**Tech stack:** Java 21, Spring Boot, Spring Modulith, jMolecules, PostgreSQL, WireMock, Mailpit, ArchUnit, Testcontainers, Docker Compose.

### Highlights

- **Four bounded contexts** (listings, leasing, finance and inspections), each with its own database schema.
- **Domain events between contexts,** stored and reprocessed if a consumer fails.
- **Anti-corruption layers** isolate the domain from the external services for price indexes, digital signature and payment, which are simulated.
- **Business rules in the domain model:** late fees, yearly adjustment, proportional termination penalty and deposit settlement.
- **Personal data encrypted** with AES-GCM.
- **97 automated tests,** including an 18-month lease run from proposal to deposit settlement.

### How to run

Requires JDK 21 and Docker.

```bash
./mvnw verify          # all tests
cp .env.exemplo .env   # then change the passwords and generate the key: openssl rand -base64 32
docker compose up --build
./scripts/roteiro.sh   # end-to-end walkthrough
```

The application runs on `http://localhost:8080` and the test mailbox on `http://localhost:8025`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

1. [Visão do produto](#1-visão-do-produto)
2. [Atores](#2-atores)
3. [Escopo do MVP](#3-escopo-do-mvp)
4. [Requisitos funcionais](#4-requisitos-funcionais)
5. [O padrão DDD](#5-o-padrão-ddd)
6. [Linguagem ubíqua](#6-linguagem-ubíqua)
7. [DDD estratégico: subdomínios e contextos delimitados](#7-ddd-estratégico-subdomínios-e-contextos-delimitados)
8. [Mapa de contextos](#8-mapa-de-contextos)
9. [DDD tático: os blocos de construção](#9-ddd-tático-os-blocos-de-construção)
10. [Regras de negócio por agregado](#10-regras-de-negócio-por-agregado)
11. [Visão arquitetural da solução](#11-visão-arquitetural-da-solução)
12. [Eventos de domínio](#12-eventos-de-domínio)
13. [Atributos de qualidade](#13-atributos-de-qualidade)
14. [ADR-U2-03: monólito modular orientado a domínio](#14-adr-u2-03-monólito-modular-orientado-a-domínio)
15. [Estrutura de pacotes](#15-estrutura-de-pacotes)
16. [Ciclos de vida](#16-ciclos-de-vida)
17. [API REST](#17-api-rest)
18. [Exemplo completo: 18 meses de um contrato](#18-exemplo-completo-18-meses-de-um-contrato)
19. [Tratamento de erros](#19-tratamento-de-erros)
20. [Segurança e LGPD](#20-segurança-e-lgpd)
21. [Estratégia de testes](#21-estratégia-de-testes)
22. [Como rodar com Docker](#22-como-rodar-com-docker)
23. [Plano de implementação](#23-plano-de-implementação)
24. [Ponte para a Arquitetura Limpa](#24-ponte-para-a-arquitetura-limpa)
25. [Referências](#25-referências)
26. [Como rodar](#26-como-rodar)
27. [Decisões de implementação](#27-decisões-de-implementação)

---

## 1. Visão do produto

### 1.1 Problema

Alugar um imóvel parece simples, mas envolve muitas regras, muitas pessoas e um contrato que dura anos:

- o proprietário quer anunciar e receber em dia, sem cuidar da burocracia;
- o inquilino quer negociar o valor, escolher a garantia e ter clareza sobre o que paga;
- a lei impõe regras: só **uma** modalidade de garantia por contrato, caução de no máximo **três** aluguéis, multa por saída antecipada **proporcional** ao tempo que falta, reajuste no máximo **anual**;
- todo mês há cobrança, atraso, multa, repasse e taxa;
- no fim, há vistoria, comparação com a entrada e acerto de contas.

Quando essas regras ficam espalhadas em telas, planilhas e cabeças diferentes, os erros aparecem: contrato com duas garantias, reajuste aplicado antes de completar um ano, multa rescisória cobrada inteira em vez de proporcional, caução devolvida sem descontar o que era devido.

### 1.2 Proposta

A **Chave** concentra essas regras num **modelo de domínio** explícito, construído com a linguagem do próprio negócio. Cada regra mora num lugar só, perto dos dados que ela protege, e o software fala a mesma língua de quem trabalha com locação.

### 1.3 O que vem do mercado

| Funcionalidade comum em plataformas de aluguel | Na Chave (MVP) |
|---|---|
| Anúncio do imóvel com fotos e valor | Sim (fotos guardadas só como referência) |
| Proposta e contraproposta pelo app | Sim |
| Análise do inquilino | Sim, com regra de renda simples |
| Escolha da garantia | Sim: caução, fiador ou seguro-fiança |
| Contrato digital | Sim, com assinatura simulada |
| Cobrança mensal e repasse ao proprietário | Sim, com taxa de administração |
| Reajuste anual automático por índice | Sim, com índice vindo de fonte externa simulada |
| Vistoria de entrada e de saída | Sim |
| Rescisão antecipada com multa proporcional | Sim |
| Manutenção, condomínio, IPTU, seguro incêndio | Não |

---

## 2. Atores

| Ator | Responsabilidades |
|---|---|
| **Proprietário** | Anuncia, responde propostas, recebe repasses, acompanha o contrato |
| **Inquilino** | Propõe, escolhe a garantia, assina, paga, pede rescisão |
| **Fiador** | Assina como garantidor, quando essa for a garantia escolhida |
| **Analista** | Aprova ou recusa o inquilino |
| **Vistoriador** | Faz a vistoria de entrada e de saída |
| **Sistema** | Gera cobranças, aplica reajustes, faz repasses, envia avisos |

---

## 3. Escopo do MVP

### 3.1 Dentro do escopo

- Os quatro contextos delimitados: **Anúncios**, **Locação**, **Financeiro** e **Vistorias**
- O ciclo completo: anúncio, proposta, análise, garantia, contrato, cobrança, repasse, reajuste, rescisão, vistoria de saída e acerto da caução
- Uma aplicação única (monólito modular) com os contextos separados em módulos, verificados por teste

### 3.2 Fora do escopo

| Item | Por quê |
|---|---|
| Pagamento real e boleto registrado | Integração com banco. A cobrança é simulada |
| Assinatura digital real | Integração com provedor. A assinatura é simulada |
| Despesas do imóvel (condomínio, IPTU) | Outro conjunto de regras. Fica como evolução do Financeiro |
| Ação de despejo e cobrança judicial | Fora do produto |
| Separar os contextos em serviços | Não é necessário agora (ver ADR, seção 14) |

---

## 4. Requisitos funcionais

| ID | Requisito | Contexto |
|---|---|---|
| RF01 | Cadastrar imóvel e publicar anúncio com valor pedido | Anúncios |
| RF02 | Fazer proposta, contraproposta, aceitar ou recusar | Locação |
| RF03 | Analisar o inquilino | Locação |
| RF04 | Escolher a garantia | Locação |
| RF05 | Gerar e assinar o contrato | Locação |
| RF06 | Registrar a vistoria de entrada | Vistorias |
| RF07 | Gerar a cobrança mensal, com o primeiro mês proporcional | Financeiro |
| RF08 | Registrar o pagamento, com multa e juros por atraso | Financeiro |
| RF09 | Repassar ao proprietário descontando a taxa de administração | Financeiro |
| RF10 | Reajustar o aluguel a cada 12 meses pelo índice do contrato | Locação |
| RF11 | Pedir a rescisão antecipada e calcular a multa | Locação |
| RF12 | Registrar a vistoria de saída e os reparos | Vistorias |
| RF13 | Acertar a caução: descontar débitos e devolver o saldo | Financeiro |

---

## 5. O padrão DDD

### 5.1 O que é

O **Domain-Driven Design**, apresentado por Eric Evans em 2003, é uma forma de construir software complexo **colocando o domínio do negócio no centro**. Ele tem duas metades:

| Metade | Pergunta que responde | Ferramentas |
|---|---|---|
| **Estratégica** | Como dividir um domínio grande e como as partes se relacionam? | Linguagem ubíqua, subdomínios, contextos delimitados, mapa de contextos |
| **Tática** | Como modelar o código dentro de cada parte? | Entidades, objetos de valor, agregados, eventos de domínio, repositórios, serviços de domínio, fábricas |

### 5.2 Quando vale a pena

DDD custa esforço: conversas com especialistas do negócio, modelagem cuidadosa, mais classes. Ele se paga quando **a complexidade está nas regras do negócio**, e não na tecnologia. A Chave é esse caso: o difícil não é guardar um contrato no banco, é saber quando ele pode ser reajustado, quanto custa sair antes e o que pode ser descontado da caução.

Um sistema de cadastro simples, com pouca regra, não precisa de DDD: o MVC do Navalha resolve.

### 5.3 Comparação com os padrões anteriores da Unidade 2

| | MVC (Navalha) | MVVM (Plantão) | **DDD (Chave)** |
|---|---|---|---|
| Foco | Separar tela, ação e modelo | Separar a tela do seu estado | **Modelar o domínio e dividi-lo** |
| O "Model" é | Entidades e serviços | Entidades e serviços | **O centro do sistema, com linguagem e fronteiras próprias** |
| Onde ficam as regras | No modelo (entidade rica) | No modelo e no ViewModel (apresentação) | **Dentro dos agregados**, protegendo invariantes |
| Divisão do sistema | Por papel técnico | Por papel técnico | **Por contexto de negócio** |

O DDD não substitui o MVC nem o MVVM: ele organiza o **Model**. A Chave expõe uma API REST, mas poderia ter telas em MVC por cima do mesmo modelo.

---

## 6. Linguagem ubíqua

A **linguagem ubíqua** é o vocabulário combinado entre a equipe de negócio e a de desenvolvimento, usado **igual** nas conversas, nos documentos e no código. Se o especialista diz "repasse", a classe se chama `Repasse`, e não `TransferenciaProprietario`.

| Termo | Significado na Chave | No código |
|---|---|---|
| **Anúncio** | Oferta pública de um imóvel para locação, com o valor pedido | `Anuncio` |
| **Proposta** | Oferta de um interessado para alugar um anúncio, com valor e data de entrada | `Proposta` |
| **Contraproposta** | Resposta do proprietário com outro valor. A negociação alterna até alguém aceitar ou recusar | `Proposta.contrapropor(...)` |
| **Análise** | Verificação do inquilino antes do contrato | `AnaliseInquilino` |
| **Garantia** | Forma de proteger o proprietário contra a falta de pagamento. **Só uma por contrato** | `Garantia` (caução, fiança, seguro-fiança) |
| **Caução** | Garantia em dinheiro, de no máximo 3 aluguéis | `Caucao` |
| **Contrato** | O acordo de locação assinado, com valor, prazo, índice e garantia | `Contrato` |
| **Aluguel vigente** | O valor do aluguel naquele momento, depois dos reajustes | `Contrato.aluguelVigente()` |
| **Reajuste** | Correção anual do aluguel pelo índice do contrato | `Reajuste` |
| **Índice de reajuste** | Indicador de inflação acordado no contrato (IPCA ou IGP-M) | `IndiceReajuste` |
| **Competência** | O mês a que uma cobrança se refere | `Competencia` |
| **Cobrança** | O valor devido por uma competência | `Cobranca` |
| **Encargos de atraso** | Multa e juros por pagamento depois do vencimento | `EncargosAtraso` |
| **Repasse** | O valor recebido do inquilino transferido ao proprietário, menos a taxa de administração | `Repasse` |
| **Taxa de administração** | Percentual que a plataforma retém de cada aluguel recebido | `TaxaAdministracao` |
| **Rescisão** | Fim do contrato antes do prazo | `Rescisao` |
| **Multa rescisória** | Multa paga pelo inquilino ao sair antes do prazo, proporcional ao tempo que falta | `Contrato.calcularMultaRescisoria(...)` |
| **Vistoria** | Registro do estado do imóvel na entrada ou na saída | `Vistoria` |
| **Acerto de caução** | Desconto dos débitos e devolução do saldo da caução ao inquilino | `AcertoCaucao` |

**A mesma palavra pode mudar de sentido entre contextos.** "Imóvel" no contexto Anúncios tem fotos, descrição e características. No contexto Locação, é só um endereço e o identificador do anúncio de origem. No Financeiro, nem aparece: só existe o contrato. Essa diferença é proposital (seção 7).

---

## 7. DDD estratégico: subdomínios e contextos delimitados

### 7.1 Subdomínios

| Subdomínio | Tipo | Por quê |
|---|---|---|
| **Locação** (negociação, contrato, reajuste, rescisão) | **Principal** (*core*) | É o que diferencia a plataforma: regras bem modeladas aqui significam menos erro, menos conflito e mais confiança. Merece o melhor time e o modelo mais cuidadoso |
| **Financeiro** (cobrança, repasse, caução) | **Suporte** | Necessário e com regras próprias, mas parecido com o de qualquer empresa que cobra mensalidades |
| **Vistorias** | **Suporte** | Necessário, mas simples: registrar ambientes, itens e estado |
| **Anúncios** | **Suporte** | Catálogo com busca. Importante para o negócio, mas não é onde mora a complexidade |
| **Índices de inflação**, **identidade**, **e-mail** | **Genérico** | Problemas resolvidos por outros: índices vêm de fonte externa, e-mail de um servidor SMTP |

### 7.2 Contextos delimitados

Um **contexto delimitado** (*bounded context*) é a fronteira dentro da qual um modelo e a sua linguagem valem sem ambiguidade.

| Contexto | Responsabilidade | Agregados |
|---|---|---|
| **Anúncios** | Imóveis anunciados, valor pedido, disponibilidade | `Anuncio` |
| **Locação** | Proposta, análise, garantia, contrato, reajuste, rescisão | `Proposta`, `Contrato` |
| **Financeiro** | Cobranças, pagamentos, repasses, acerto de caução | `Cobranca`, `Repasse`, `ContaCaucao` |
| **Vistorias** | Vistorias de entrada e de saída, reparos | `Vistoria` |

Cada contexto tem o seu próprio modelo. O `Contrato` do contexto Locação é um agregado cheio de regras. O Financeiro **não** importa essa classe: ele guarda o que precisa saber de um contrato (aluguel vigente, dia de vencimento, taxa) numa estrutura própria, atualizada por eventos.

---

## 8. Mapa de contextos

O **mapa de contextos** mostra como os contextos se relacionam e quem depende de quem.

```mermaid
flowchart LR
    subgraph externo [Externo]
        BCB["Fonte de índices<br/>(séries públicas de inflação)"]
        ASS["Provedor de assinatura<br/>(simulado)"]
        PAG["Provedor de pagamento<br/>(simulado)"]
    end

    AN["Anúncios<br/>(suporte)"]
    LO["Locação<br/>(principal)"]
    FI["Financeiro<br/>(suporte)"]
    VI["Vistorias<br/>(suporte)"]
    K[["Núcleo compartilhado<br/>Dinheiro, Cpf, Periodo, Endereco"]]

    AN -- "Cliente/Fornecedor<br/>AnuncioPublicado, AnuncioRetirado" --> LO
    LO -- "Linguagem publicada<br/>ContratoAssinado, AluguelReajustado,<br/>RescisaoSolicitada, ContratoEncerrado" --> FI
    LO -- "Linguagem publicada<br/>ContratoAssinado, RescisaoSolicitada" --> VI
    VI -- "Linguagem publicada<br/>VistoriaDeSaidaConcluida" --> FI
    LO -- "ContratoAssinado → AnuncioAlugado" --> AN
    BCB -- "Camada anticorrupção" --> LO
    ASS -- "Camada anticorrupção" --> LO
    PAG -- "Camada anticorrupção" --> FI
    K -.- AN & LO & FI & VI
```

| Relação | Entre | Significado |
|---|---|---|
| **Cliente/Fornecedor** | Anúncios → Locação | Locação depende dos anúncios para criar propostas. Anúncios se compromete a publicar `AnuncioPublicado` com os campos que Locação precisa |
| **Linguagem publicada** (*published language*) | Locação → Financeiro, Locação → Vistorias, Vistorias → Financeiro | Os eventos têm formato documentado e versionado. Quem consome adapta-se a eles, e o produtor não muda o formato sem nova versão |
| **Camada anticorrupção** (*anticorruption layer*) | Fonte de índices → Locação | A fonte externa tem códigos de série, datas em texto e números com vírgula. Um tradutor transforma tudo em `IndiceReajuste` e `PercentualAcumulado` do modelo da Chave, e nada do formato externo entra no domínio |
| **Camada anticorrupção** | Provedores de assinatura e pagamento | Mesma ideia: o domínio conhece `AssinaturaConcluida` e `PagamentoRecebido`, e não o formato de cada provedor |
| **Núcleo compartilhado** (*shared kernel*) | Todos | Objetos de valor pequenos e estáveis (`Dinheiro`, `Cpf`, `Periodo`, `Endereco`), compartilhados por acordo. Mudar o núcleo exige combinar com todos os contextos, por isso ele é mantido mínimo |

---

## 9. DDD tático: os blocos de construção

### 9.1 Visão geral

| Bloco | O que é | Exemplo na Chave |
|---|---|---|
| **Entidade** | Objeto com identidade que dura no tempo, mesmo que os atributos mudem | `Reajuste` dentro do contrato, `RodadaNegociacao` dentro da proposta |
| **Objeto de valor** | Objeto definido só pelos seus atributos, imutável, sem identidade | `Dinheiro`, `Periodo`, `Cpf`, `Competencia`, `IndiceReajuste`, `Garantia` |
| **Agregado** | Grupo de entidades e objetos de valor tratado como uma unidade de consistência, com uma **raiz** que é a única porta de entrada | `Contrato` (com garantia, reajustes e rescisão) |
| **Evento de domínio** | Algo que aconteceu e importa ao negócio, no passado | `ContratoAssinado`, `AluguelReajustado` |
| **Repositório** | Coleção de agregados, sem detalhe de banco no domínio | `Contratos` (interface no domínio) |
| **Serviço de domínio** | Regra que não pertence naturalmente a um único agregado | `PoliticaAnaliseInquilino`, `CalculadoraAcertoCaucao` |
| **Fábrica** | Criação de agregados complexos, garantindo que já nasçam válidos | `FabricaContrato.aPartirDe(proposta, analise, garantia)` |
| **Serviço de aplicação** | Coordena um caso de uso: carrega agregados, chama o domínio, salva, publica eventos. **Não tem regra de negócio** | `AssinarContrato`, `AplicarReajustesDoDia` |

### 9.2 Regras de desenho dos agregados

Seguindo Vaughn Vernon (*Implementing Domain-Driven Design*):

1. **Proteger invariantes dentro do agregado.** Tudo o que precisa ser verdade **ao mesmo tempo** fica no mesmo agregado. "Um contrato tem exatamente uma garantia" é regra do `Contrato`.
2. **Agregados pequenos.** A `Proposta` e o `Contrato` são agregados separados: depois que o contrato nasce, a negociação não precisa mais mudar junto com ele.
3. **Referência a outros agregados só pelo identificador.** O `Contrato` guarda `PropostaId` e `AnuncioId`, e não um objeto `Proposta` carregado.
4. **Uma transação muda um agregado.** Mudanças em outros agregados acontecem **depois**, por eventos de domínio. Quando o contrato é assinado, o anúncio vira "alugado" numa transação própria, reagindo ao evento.

### 9.3 Objetos de valor: exemplo

```java
@ValueObject
public record Dinheiro(BigDecimal valor) {

    public Dinheiro {
        Objects.requireNonNull(valor);
        if (valor.scale() > 2) throw new IllegalArgumentException("Dinheiro tem no máximo 2 casas");
        valor = valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    public Dinheiro mais(Dinheiro outro)       { return new Dinheiro(valor.add(outro.valor)); }
    public Dinheiro menos(Dinheiro outro)      { return new Dinheiro(valor.subtract(outro.valor)); }
    public Dinheiro vezes(BigDecimal fator)    { return new Dinheiro(valor.multiply(fator).setScale(2, RoundingMode.HALF_UP)); }
    public Dinheiro proporcional(long parte, long total) {
        return new Dinheiro(valor.multiply(BigDecimal.valueOf(parte))
                                 .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP));
    }
    public boolean maiorQue(Dinheiro outro)    { return valor.compareTo(outro.valor) > 0; }
}
```

`Dinheiro` é imutável, valida a si mesmo e concentra o arredondamento num lugar só. Nenhum lugar do domínio faz conta com `BigDecimal` solto.

### 9.4 O agregado `Contrato`

```java
@AggregateRoot
public class Contrato {

    @Identity private ContratoId id;
    private PropostaId propostaId;
    private AnuncioId anuncioId;
    private Partes partes;                     // proprietário e inquilino (objeto de valor)
    private Periodo vigencia;                  // início e fim
    private Dinheiro aluguelInicial;
    private int diaVencimento;
    private IndiceReajuste indice;             // IPCA ou IGP-M
    private Garantia garantia;                 // exatamente uma
    private MultaRescisoriaPactuada multa;     // em número de aluguéis (padrão: 3)
    private List<Reajuste> reajustes = new ArrayList<>();
    private Rescisao rescisao;                 // nula enquanto vigente
    private StatusContrato status;

    public Dinheiro aluguelVigente() {
        return reajustes.isEmpty() ? aluguelInicial : reajustes.getLast().novoValor();
    }

    public AluguelReajustado reajustar(LocalDate data, PercentualAcumulado percentual) {
        exigirStatus(VIGENTE);
        LocalDate ultimo = reajustes.isEmpty() ? vigencia.inicio() : reajustes.getLast().data();
        if (data.isBefore(ultimo.plusYears(1))) throw new ReajusteAntesDeUmAno(ultimo, data);   // RN-L08
        Dinheiro novo = aluguelVigente().vezes(BigDecimal.ONE.add(percentual.comoFracao()));
        reajustes.add(new Reajuste(data, aluguelVigente(), novo, indice, percentual));
        return new AluguelReajustado(id, data, novo);
    }

    public Dinheiro calcularMultaRescisoria(LocalDate devolucao, boolean transferenciaPeloEmpregador) {
        if (transferenciaPeloEmpregador) return Dinheiro.ZERO;                                    // RN-L11
        long total = vigencia.meses();
        long restantes = vigencia.mesesRestantesApos(devolucao);
        return aluguelVigente().vezes(BigDecimal.valueOf(multa.aluguéis()))
                               .proporcional(restantes, total);                                  // RN-L10
    }
}
```

O serviço de aplicação nunca calcula o reajuste nem a multa: ele **pede** ao contrato. É assim que a regra fica num lugar só.

### 9.5 A `Garantia` como objeto de valor fechado

```java
@ValueObject
public sealed interface Garantia permits Caucao, Fianca, SeguroFianca {
    Modalidade modalidade();
}

public record Caucao(Dinheiro valor) implements Garantia {
    public Caucao {
        if (valor.valor().signum() <= 0) throw new IllegalArgumentException("Caução precisa ser positiva");
    }
    public Modalidade modalidade() { return Modalidade.CAUCAO; }
}
```

Como o `Contrato` tem **um** campo `Garantia` (e não uma lista), "mais de uma garantia" é **impossível de representar**: a regra legal vira uma restrição de tipo. O limite de 3 aluguéis da caução é verificado pela `FabricaContrato`, que conhece o aluguel.

---

## 10. Regras de negócio por agregado

As regras são identificadas pelo contexto: **A** (Anúncios), **L** (Locação), **F** (Financeiro), **V** (Vistorias).

### 10.1 Anúncios: agregado `Anuncio`

- **RN-A01:** um imóvel só pode ter um anúncio ativo.
- **RN-A02:** um anúncio `ALUGADO` sai da busca e não aceita propostas novas. Ele passa a `ALUGADO` ao receber o evento `ContratoAssinado` e volta a `DISPONIVEL` com `ContratoEncerrado`, se o proprietário quiser.

### 10.2 Locação: agregado `Proposta`

- **RN-L01: negociação em rodadas.** O interessado propõe um valor. O proprietário aceita, recusa ou contrapropõe. O interessado aceita, recusa ou contrapropõe, e assim por diante, até **5 rodadas**.
- **RN-L02: validade de cada rodada.** Cada proposta ou contraproposta vale **48 horas**. Sem resposta, a proposta expira.
- **RN-L03: uma proposta aceita por anúncio.** Quando uma proposta é aceita, as outras em andamento para o mesmo anúncio são encerradas.

### 10.3 Locação: análise e garantia

- **RN-L04: análise de renda.** A renda mensal comprovada (do inquilino, ou somada com a de até um corresponsável) precisa ser de pelo menos **3 vezes o aluguel** acordado. Serviço de domínio `PoliticaAnaliseInquilino`.
- **RN-L05: modalidades de garantia.** Caução, fiança ou seguro-fiança. **Só uma por contrato** (art. 37, parágrafo único, da Lei 8.245/1991).
- **RN-L06: limite da caução.** Caução em dinheiro de no máximo **3 aluguéis** (art. 38, § 2º). Ela fica em conta própria e é devolvida, com os rendimentos, no fim do contrato, descontados os débitos.

### 10.4 Locação: agregado `Contrato`

- **RN-L07: nascimento.** O contrato só pode ser criado a partir de uma proposta aceita, uma análise aprovada e uma garantia válida (`FabricaContrato`). Começa `AGUARDANDO_ASSINATURA` e passa a `VIGENTE` quando todas as partes assinam.
- **RN-L08: reajuste anual.** O aluguel só pode ser reajustado depois de **12 meses** do início ou do último reajuste, pelo índice do contrato acumulado nos 12 meses anteriores.
- **RN-L09: aluguel vencido.** Com garantia, o aluguel é cobrado **depois** de usado: o aluguel de um mês vence no dia de vencimento do mês seguinte (art. 42 da Lei 8.245/1991 proíbe cobrar adiantado, salvo exceções).
- **RN-L10: multa rescisória proporcional.** Se o inquilino devolver o imóvel antes do fim do prazo, paga a multa pactuada (padrão da plataforma: **3 aluguéis vigentes**) **proporcional aos meses que faltam** (art. 4º da Lei 8.245/1991).
- **RN-L11: dispensa da multa.** O inquilino é dispensado da multa se a devolução acontecer por **transferência de trabalho determinada pelo empregador** para outra cidade, com aviso de pelo menos **30 dias** (art. 4º, parágrafo único).
- **RN-L12: aviso de saída.** A rescisão é pedida com data de devolução. A partir do pedido, o contrato fica `EM_RESCISAO` até a vistoria de saída.

### 10.5 Financeiro: agregados `Cobranca`, `Repasse` e `ContaCaucao`

- **RN-F01: primeira cobrança proporcional.** A primeira competência cobra só os dias entre o início do contrato e o fim do mês: `aluguel × dias usados / dias do mês`.
- **RN-F02: última cobrança proporcional.** Da mesma forma, o último mês cobra só até o dia anterior à devolução.
- **RN-F03: encargos de atraso (contratuais).** Pagamento depois do vencimento: **multa de 10%** e **juros de 1% ao mês, proporcionais aos dias**. Os percentuais vêm do contrato e foram copiados para o Financeiro no evento `ContratoAssinado`.
- **RN-F04: repasse.** O proprietário recebe o valor pago pelo inquilino **menos 8% de taxa de administração**, 2 dias úteis depois do recebimento. Multa e juros também são repassados, com a mesma taxa.
- **RN-F05: acerto de caução.** No fim do contrato: saldo da caução (com rendimentos) **menos** multa rescisória, aluguéis em aberto e reparos da vistoria de saída. Se sobrar, devolve ao inquilino. Se faltar, gera uma cobrança da diferença.

### 10.6 Vistorias: agregado `Vistoria`

- **RN-V01: vistoria de entrada** é obrigatória antes da entrega das chaves.
- **RN-V02: vistoria de saída** compara ambiente por ambiente com a de entrada. Itens em pior estado, **descontado o desgaste natural do uso**, viram reparos com valor orçado.
- **RN-V03:** o inquilino pode contestar um reparo em até 5 dias. Itens contestados não entram no acerto até serem resolvidos.

---

## 11. Visão arquitetural da solução

### 11.1 Monólito modular

A Chave é **uma aplicação** com **um módulo por contexto delimitado**. Os módulos só se falam por **eventos de domínio** e por um pequeno conjunto de interfaces públicas. O **Spring Modulith** verifica essas fronteiras num teste e guarda os eventos publicados numa tabela até serem processados (o mesmo papel do *outbox* do Volta, já pronto).

```mermaid
flowchart TB
    cli([Apps do proprietário e do inquilino])
    adm([Painel interno: analista e vistoriador])

    subgraph app ["Chave (aplicação única Spring Boot)"]
        api["API REST<br/>uma por módulo"]
        subgraph mods [Módulos = contextos delimitados]
            an["anuncios"]
            lo["locacao<br/>(principal)"]
            fi["financeiro"]
            vi["vistorias"]
        end
        k[["comum<br/>(núcleo compartilhado)"]]
        ev[("Registro de publicação de eventos<br/>Spring Modulith")]
        acl["acl/indices, acl/assinatura, acl/pagamento<br/>(camadas anticorrupção)"]
    end

    pg[(PostgreSQL<br/>um esquema por módulo)]
    wm[(WireMock<br/>índices, assinatura, pagamento)]
    mail[(Mailpit)]

    cli & adm --> api --> an & lo & fi & vi
    an & lo & fi & vi -->|publicam e recebem| ev
    an & lo & fi & vi -.-> k
    lo & fi --> acl --> wm
    an & lo & fi & vi --> pg
    fi & lo --> mail
```

### 11.2 Camadas dentro de cada módulo

```mermaid
flowchart TB
    subgraph modulo ["módulo (ex.: locacao)"]
        api2["api<br/>controllers e DTOs"]
        apl["aplicacao<br/>serviços de aplicação (casos de uso)"]
        dom["dominio<br/>agregados, objetos de valor, eventos,<br/>serviços de domínio, interfaces de repositório"]
        inf["infraestrutura<br/>repositórios JPA, tradutores"]
    end
    api2 --> apl --> dom
    inf -->|implementa| dom
    apl --> inf
```

O **domínio** não depende de nada fora dele. A infraestrutura **implementa** as interfaces que o domínio declara (por exemplo, `Contratos`). É o primeiro passo em direção à Arquitetura Limpa, o próximo tema.

### 11.3 Diagrama de entidades: contexto Locação

```mermaid
classDiagram
    direction LR

    class Proposta {
        <<AggregateRoot>>
        +PropostaId id
        +AnuncioId anuncioId
        +PessoaId interessado
        +PessoaId proprietario
        +LocalDate entradaDesejada
        +StatusProposta status
        +List~RodadaNegociacao~ rodadas
        +propor(Dinheiro, Instant)
        +contrapropor(Lado, Dinheiro, Instant)
        +aceitar(Lado, Instant) PropostaAceita
        +recusar(Lado, Instant)
        +expirar(Instant)
        +valorAcordado() Dinheiro
    }
    class RodadaNegociacao {
        <<Entity>>
        +int numero
        +Lado autor
        +Dinheiro valor
        +Instant em
        +Instant validaAte
    }

    class Contrato {
        <<AggregateRoot>>
        +ContratoId id
        +PropostaId propostaId
        +AnuncioId anuncioId
        +Partes partes
        +Periodo vigencia
        +Dinheiro aluguelInicial
        +int diaVencimento
        +IndiceReajuste indice
        +Garantia garantia
        +MultaRescisoriaPactuada multa
        +EncargosPactuados encargos
        +List~Reajuste~ reajustes
        +Rescisao rescisao
        +StatusContrato status
        +registrarAssinatura(PessoaId, Instant)
        +aluguelVigente() Dinheiro
        +reajustar(LocalDate, PercentualAcumulado) AluguelReajustado
        +solicitarRescisao(LocalDate, Motivo, Instant) RescisaoSolicitada
        +calcularMultaRescisoria(LocalDate, boolean) Dinheiro
        +encerrar(LocalDate) ContratoEncerrado
    }
    class Reajuste {
        <<Entity>>
        +LocalDate data
        +Dinheiro valorAnterior
        +Dinheiro novoValor
        +IndiceReajuste indice
        +PercentualAcumulado percentual
    }
    class Rescisao {
        <<ValueObject>>
        +LocalDate devolucao
        +Motivo motivo
        +Dinheiro multa
        +Instant solicitadaEm
    }
    class Garantia {
        <<ValueObject sealed>>
    }
    class Caucao {
        <<ValueObject>>
        +Dinheiro valor
    }
    class Fianca {
        <<ValueObject>>
        +Cpf fiador
        +Dinheiro rendaFiador
    }
    class SeguroFianca {
        <<ValueObject>>
        +String apolice
        +Dinheiro premioMensal
    }
    class Partes {
        <<ValueObject>>
        +PessoaId proprietario
        +PessoaId inquilino
    }
    class Periodo {
        <<ValueObject>>
        +LocalDate inicio
        +LocalDate fim
        +long meses()
        +long mesesRestantesApos(LocalDate)
    }
    class IndiceReajuste {
        <<ValueObject enum>>
        IPCA
        IGPM
    }

    class FabricaContrato {
        <<Factory>>
        +aPartirDe(Proposta, AnaliseInquilino, Garantia, Periodo, IndiceReajuste) Contrato
    }
    class PoliticaAnaliseInquilino {
        <<DomainService>>
        +analisar(Dinheiro aluguel, List~Renda~) AnaliseInquilino
    }
    class Contratos {
        <<Repository>>
        +porId(ContratoId) Optional~Contrato~
        +vigentesComAniversarioEm(LocalDate) List~Contrato~
        +salvar(Contrato)
    }
    class Propostas {
        <<Repository>>
    }
    class FonteIndices {
        <<interface do domínio>>
        +acumulado12Meses(IndiceReajuste, YearMonth) PercentualAcumulado
    }

    Proposta "1" *-- "1..5" RodadaNegociacao
    Contrato "1" *-- "0..*" Reajuste
    Contrato "1" *-- "0..1" Rescisao
    Contrato "1" *-- "1" Garantia
    Contrato *-- Partes
    Contrato *-- Periodo
    Contrato --> IndiceReajuste
    Garantia <|.. Caucao
    Garantia <|.. Fianca
    Garantia <|.. SeguroFianca
    FabricaContrato ..> Contrato : cria
    FabricaContrato ..> Proposta
    Contrato ..> Proposta : só PropostaId
    Contratos ..> Contrato
    Propostas ..> Proposta
```

**Como ler:**

- Os estereótipos (`AggregateRoot`, `Entity`, `ValueObject`, `Repository`, `Factory`, `DomainService`) são as anotações do **jMolecules** no código. Elas documentam o papel de cada classe e permitem ao ArchUnit verificar regras do DDD (por exemplo, "um objeto de valor não tem identidade" e "um repositório só existe para raízes de agregado").
- Há **dois agregados** e nenhuma seta de objeto entre eles: o contrato conhece a proposta **só pelo id** (regra 3 da seção 9.2).
- `FonteIndices` é uma interface **do domínio**. Quem a implementa é a camada anticorrupção (seção 8), que fala com a fonte externa.

### 11.4 Diagrama de entidades: contextos Financeiro, Vistorias e Anúncios

```mermaid
classDiagram
    direction LR

    namespace Financeiro {
        class ContratoFinanceiro {
            <<projeção local>>
            +ContratoId contratoId
            +Dinheiro aluguelVigente
            +int diaVencimento
            +EncargosPactuados encargos
            +BigDecimal taxaAdministracao
        }
        class Cobranca {
            <<AggregateRoot>>
            +CobrancaId id
            +ContratoId contratoId
            +Competencia competencia
            +Dinheiro valor
            +LocalDate vencimento
            +StatusCobranca status
            +registrarPagamento(LocalDate, Dinheiro) PagamentoRegistrado
            +encargosEm(LocalDate) EncargosAtraso
        }
        class EncargosAtraso {
            <<ValueObject>>
            +Dinheiro multa
            +Dinheiro juros
            +total() Dinheiro
        }
        class Repasse {
            <<AggregateRoot>>
            +RepasseId id
            +CobrancaId cobrancaId
            +Dinheiro bruto
            +Dinheiro taxa
            +Dinheiro liquido
            +LocalDate previsto
        }
        class ContaCaucao {
            <<AggregateRoot>>
            +ContratoId contratoId
            +Dinheiro depositado
            +Dinheiro rendimentos
            +acertar(List~Debito~) AcertoCaucao
        }
    }

    namespace Vistorias {
        class Vistoria {
            <<AggregateRoot>>
            +VistoriaId id
            +ContratoId contratoId
            +TipoVistoria tipo
            +List~Ambiente~ ambientes
            +List~Reparo~ reparos
            +concluir(Instant) VistoriaConcluida
        }
        class Ambiente {
            <<Entity>>
            +String nome
            +List~ItemVistoriado~ itens
        }
        class Reparo {
            <<Entity>>
            +String descricao
            +Dinheiro orcamento
            +boolean contestado
        }
    }

    namespace Anuncios {
        class Anuncio {
            <<AggregateRoot>>
            +AnuncioId id
            +Endereco endereco
            +Caracteristicas caracteristicas
            +Dinheiro valorPedido
            +StatusAnuncio status
            +publicar()
            +marcarAlugado(ContratoId)
            +retirar()
        }
    }

    Cobranca ..> ContratoFinanceiro
    Cobranca *-- EncargosAtraso
    Repasse ..> Cobranca : só CobrancaId
    Vistoria "1" *-- "*" Ambiente
    Vistoria "1" *-- "*" Reparo
```

`ContratoFinanceiro` é uma **projeção local**: o Financeiro guarda só o que precisa de um contrato, alimentado pelos eventos `ContratoAssinado` e `AluguelReajustado`. Ele não importa o agregado `Contrato` da Locação.

### 11.5 Diagrama de entidades persistidas

Um banco PostgreSQL, **um esquema por contexto**. Nenhuma chave estrangeira cruza esquemas: entre contextos, a ligação é só pelo identificador.

```mermaid
erDiagram
    ANUNCIO {
        uuid id PK "anuncios"
        varchar logradouro
        varchar bairro
        varchar cidade
        smallint quartos
        decimal area_m2
        decimal valor_pedido
        varchar status
        uuid contrato_id
    }

    PROPOSTA ||--|{ RODADA_NEGOCIACAO : tem
    PROPOSTA {
        uuid id PK "locacao"
        uuid anuncio_id
        uuid interessado_id
        uuid proprietario_id
        date entrada_desejada
        varchar status
        bigint versao
    }
    RODADA_NEGOCIACAO {
        uuid proposta_id PK,FK "locacao"
        smallint numero PK
        varchar autor
        decimal valor
        timestamptz em
        timestamptz valida_ate
    }
    CONTRATO ||--o{ REAJUSTE : sofre
    CONTRATO {
        uuid id PK "locacao"
        uuid proposta_id UK
        uuid anuncio_id
        uuid proprietario_id
        uuid inquilino_id
        date inicio
        date fim
        decimal aluguel_inicial
        smallint dia_vencimento
        varchar indice
        varchar garantia_modalidade
        jsonb garantia_dados
        smallint multa_alugueis
        decimal encargo_multa_pct
        decimal encargo_juros_mes_pct
        date rescisao_devolucao
        varchar rescisao_motivo
        decimal rescisao_multa
        varchar status
        bigint versao
    }
    REAJUSTE {
        uuid contrato_id PK,FK "locacao"
        date data PK
        decimal valor_anterior
        decimal novo_valor
        varchar indice
        decimal percentual
    }

    COBRANCA ||--o| REPASSE : gera
    CONTRATO_FINANCEIRO {
        uuid contrato_id PK "financeiro"
        decimal aluguel_vigente
        smallint dia_vencimento
        decimal multa_pct
        decimal juros_mes_pct
        decimal taxa_adm_pct
    }
    COBRANCA {
        uuid id PK "financeiro"
        uuid contrato_id
        char competencia
        decimal valor
        date vencimento
        date pago_em
        decimal valor_pago
        decimal multa
        decimal juros
        varchar status
    }
    REPASSE {
        uuid id PK "financeiro"
        uuid cobranca_id FK
        decimal bruto
        decimal taxa
        decimal liquido
        date previsto
        varchar status
    }
    CONTA_CAUCAO {
        uuid contrato_id PK "financeiro"
        decimal depositado
        decimal rendimentos
        decimal devolvido
        varchar status
    }

    VISTORIA ||--|{ AMBIENTE : percorre
    VISTORIA ||--o{ REPARO : aponta
    VISTORIA {
        uuid id PK "vistorias"
        uuid contrato_id
        varchar tipo
        varchar vistoriador
        timestamptz concluida_em
    }
    AMBIENTE {
        uuid id PK "vistorias"
        uuid vistoria_id FK
        varchar nome
        jsonb itens
    }
    REPARO {
        uuid id PK "vistorias"
        uuid vistoria_id FK
        varchar descricao
        decimal orcamento
        boolean contestado
    }

    EVENT_PUBLICATION {
        uuid id PK "Spring Modulith"
        varchar listener_id
        varchar event_type
        text serialized_event
        timestamptz publication_date
        timestamptz completion_date
    }
```

**Restrições:**

- `COBRANCA`: `UNIQUE (contrato_id, competencia)`. Uma cobrança por mês.
- `CONTRATO.proposta_id`: único. Uma proposta gera no máximo um contrato.
- `CONTRATO.garantia_modalidade`: `NOT NULL` com `CHECK` nas três modalidades. É a regra "uma garantia" chegando ao banco.
- `ANUNCIO`: índice único parcial garantindo um anúncio ativo por imóvel.
- `REAJUSTE`: chave `(contrato_id, data)`.
- `EVENT_PUBLICATION`: criada pelo Spring Modulith. Guarda cada evento até que todos os ouvintes o processem.

### 11.6 Sequência: o contrato é assinado

```mermaid
sequenceDiagram
    autonumber
    participant P as Provedor de assinatura
    participant ACL as acl/assinatura
    participant APP as AssinarContrato (aplicação, Locação)
    participant C as Contrato (agregado)
    participant R as Contratos (repositório)
    participant M as Spring Modulith
    participant AN as Anúncios
    participant FI as Financeiro
    participant VI as Vistorias

    P->>ACL: callback "documento assinado" (formato do provedor)
    ACL->>APP: AssinaturaConcluida(contratoId, pessoaId) — modelo da Chave
    APP->>R: porId(contratoId)
    APP->>C: registrarAssinatura(inquilino, agora)
    C-->>APP: status VIGENTE + evento ContratoAssinado
    APP->>R: salvar(contrato)
    APP->>M: publica ContratoAssinado (gravado na mesma transação)
    Note over APP,M: commit
    par cada módulo reage na sua transação
        M->>AN: Anuncio.marcarAlugado
    and
        M->>FI: cria ContratoFinanceiro, ContaCaucao e agenda a 1ª cobrança
    and
        M->>VI: agenda a vistoria de entrada
    end
```

Uma transação muda **um** agregado (o contrato). Os outros mudam depois, cada um na sua transação. Se o Financeiro falhar, o evento continua registrado em `EVENT_PUBLICATION` e é reprocessado: o contrato não fica assinado "pela metade".

---

## 12. Eventos de domínio

| Evento | Publicado por | Consumido por | Dados principais |
|---|---|---|---|
| `AnuncioPublicado` | Anúncios | Locação | anuncioId, proprietário, valor pedido, endereço |
| `PropostaAceita` | Locação | Locação (análise) | propostaId, valor acordado |
| `ContratoAssinado` | Locação | Anúncios, Financeiro, Vistorias | contratoId, partes, vigência, aluguel, vencimento, encargos, garantia |
| `AluguelReajustado` | Locação | Financeiro | contratoId, data, novo valor |
| `RescisaoSolicitada` | Locação | Financeiro, Vistorias | contratoId, devolução, multa |
| `VistoriaDeSaidaConcluida` | Vistorias | Financeiro, Locação | contratoId, reparos e valores |
| `ContratoEncerrado` | Locação | Anúncios, Financeiro | contratoId, data |
| `PagamentoRegistrado` | Financeiro | Financeiro (repasse) | cobrançaId, valor, data |
| `CaucaoAcertada` | Financeiro | Locação | contratoId, devolvido ou cobrado |

Eventos de domínio são nomeados **no passado** e na **linguagem ubíqua**. São parte da linguagem publicada da seção 8: mudanças de formato exigem versão nova.

---

## 13. Atributos de qualidade

### 13.1 Cenários principais

No formato de *Software Architecture in Practice* (Bass, Clements e Kazman):

**Modificabilidade: mudança na lei ou no contrato padrão**

| Parte | Valor |
|---|---|
| Fonte | Jurídico |
| Estímulo | A multa rescisória padrão muda de 3 para 2 aluguéis em contratos novos |
| Artefato | Contexto Locação |
| Ambiente | Tempo de desenvolvimento |
| Resposta | Muda o valor padrão em `MultaRescisoriaPactuada`. Contratos antigos mantêm o valor gravado |
| Medida | Uma classe alterada, nenhum outro contexto afetado |

**Correção: regras legais sempre respeitadas**

| Parte | Valor |
|---|---|
| Fonte | Qualquer caso de uso ou integração |
| Estímulo | Tenta reajustar antes de 12 meses, ou criar contrato com caução de 4 aluguéis |
| Artefato | Agregado `Contrato` e `FabricaContrato` |
| Ambiente | Operação normal |
| Resposta | A operação é recusada **pelo próprio domínio**, venha a chamada da API, de um job ou de um teste |
| Medida | Nenhum caminho do sistema consegue gravar um contrato inválido |

**Evolução: separar um contexto em serviço**

| Parte | Valor |
|---|---|
| Fonte | Crescimento do Financeiro |
| Estímulo | O Financeiro precisa escalar separado |
| Artefato | Módulo `financeiro` |
| Ambiente | Evolução da arquitetura |
| Resposta | O módulo vira um serviço próprio, com o mesmo modelo e os mesmos eventos, agora por um broker |
| Medida | Sem mudar o domínio dos outros contextos |

### 13.2 Outros requisitos

| Atributo | Requisito |
|---|---|
| Conformidade arquitetural | O teste do Spring Modulith falha se um módulo acessar o interior de outro |
| Rastreabilidade | Todo reajuste guarda índice, percentual e valores. Toda rescisão guarda motivo e cálculo |
| Correção | Valores com `Dinheiro`. Datas com `LocalDate` no fuso `America/Sao_Paulo` |
| Privacidade | CPF, renda e dados do fiador só no contexto Locação, cifrados |

---

## 14. ADR-U2-03: monólito modular orientado a domínio

| Campo | Conteúdo |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-12-14 |
| **Contexto** | O domínio de locação tem regras legais e contratuais que precisam ficar corretas e explicáveis por anos. Há quatro áreas com linguagens e ritmos diferentes. A equipe é pequena e ainda está aprendendo o domínio, então as fronteiras entre contextos podem mudar. Só ferramentas gratuitas. |
| **Decisão** | DDD estratégico (linguagem ubíqua, quatro contextos delimitados, mapa de contextos) e tático (agregados, objetos de valor, eventos, repositórios, fábricas, serviços de domínio). Implementação como **monólito modular**: um módulo por contexto com **Spring Modulith**, eventos entre módulos com registro de publicação, um esquema de banco por contexto, papéis do DDD marcados com **jMolecules** e verificados com ArchUnit. |
| **Alternativas consideradas** | **Microsserviços por contexto (como a Trilha):** isolamento máximo, mas mover uma fronteira errada entre serviços é caro, e as fronteiras ainda estão sendo descobertas. **Monólito sem módulos:** mais simples no início, mas as regras de um contexto vazariam para os outros. **Axon Framework:** muito completo para DDD com eventos, mas o servidor de eventos e parte das ferramentas têm edição comercial, o que fere a regra de licença do projeto. |
| **Consequências** | (+) Regras no domínio, protegidas por agregados. Fronteiras verificadas por teste. Eventos confiáveis sem broker. Caminho aberto para extrair um contexto em serviço depois. (−) Mais classes e mais conversas de modelagem do que um CRUD. Consistência eventual entre contextos dentro do mesmo processo. Um único banco (com esquemas separados) e uma única publicação. |

---

## 15. Estrutura de pacotes

```
br/pucminas/chave
├── ChaveApplication.java
├── comum                          ← núcleo compartilhado
│   └── Dinheiro, Cpf, Periodo, Endereco, Competencia, PessoaId
├── anuncios                       ← módulo (contexto delimitado)
│   ├── api/
│   ├── aplicacao/
│   ├── dominio/          Anuncio, AnuncioId, StatusAnuncio, Anuncios, eventos
│   └── infraestrutura/
├── locacao                        ← módulo principal
│   ├── api/              PropostaController, ContratoController
│   ├── aplicacao/        FazerProposta, ResponderProposta, AnalisarInquilino,
│   │                     AssinarContrato, AplicarReajustesDoDia, SolicitarRescisao
│   ├── dominio/
│   │   ├── proposta/     Proposta, RodadaNegociacao, Propostas
│   │   ├── contrato/     Contrato, Reajuste, Rescisao, Garantia, Caucao, Fianca, SeguroFianca,
│   │   │                 FabricaContrato, Contratos, IndiceReajuste, PercentualAcumulado
│   │   ├── analise/      PoliticaAnaliseInquilino, AnaliseInquilino, Renda
│   │   ├── eventos/      PropostaAceita, ContratoAssinado, AluguelReajustado, RescisaoSolicitada, ...
│   │   └── portas/       FonteIndices, ProvedorAssinatura
│   └── infraestrutura/   repositórios JPA, acl/indices, acl/assinatura
├── financeiro
│   ├── dominio/          Cobranca, EncargosAtraso, Repasse, ContaCaucao, AcertoCaucao,
│   │                     ContratoFinanceiro, CalculadoraAcertoCaucao
│   ├── aplicacao/        ouvintes de ContratoAssinado, AluguelReajustado, ...
│   └── infraestrutura/   acl/pagamento
└── vistorias
    ├── dominio/          Vistoria, Ambiente, Reparo
    └── ...
```

**Regras verificadas:**

| Regra | Ferramenta |
|---|---|
| Um módulo só acessa o pacote raiz público de outro módulo (eventos e ids), nunca o interior | Spring Modulith (`ApplicationModules.verify()`) |
| `dominio` não depende de `infraestrutura`, `api`, Spring Web nem JPA | ArchUnit |
| Repositórios só para classes `@AggregateRoot` | jMolecules + ArchUnit |
| Objetos de valor imutáveis (records ou campos `final`) | jMolecules + ArchUnit |
| Agregados referenciam outros agregados só por id | jMolecules + ArchUnit |

> **Nota prática:** as anotações de JPA nas entidades fariam o domínio depender da infraestrutura. Para manter o domínio limpo, a Chave usa o **jMolecules com o plugin de integração com JPA** (gera o mapeamento a partir das anotações de DDD no build), ou, onde isso não bastar, classes de persistência separadas na infraestrutura com tradução. A escolha é por agregado e está registrada no código.

---

## 16. Ciclos de vida

### 16.1 Proposta

```mermaid
stateDiagram-v2
    [*] --> EM_NEGOCIACAO: interessado propõe
    EM_NEGOCIACAO --> EM_NEGOCIACAO: contraproposta (até 5 rodadas)
    EM_NEGOCIACAO --> ACEITA: uma das partes aceita
    EM_NEGOCIACAO --> RECUSADA: uma das partes recusa
    EM_NEGOCIACAO --> EXPIRADA: 48 h sem resposta
    EM_NEGOCIACAO --> ENCERRADA: outra proposta do anúncio foi aceita
    ACEITA --> [*]
    RECUSADA --> [*]
    EXPIRADA --> [*]
    ENCERRADA --> [*]
```

### 16.2 Contrato

```mermaid
stateDiagram-v2
    [*] --> AGUARDANDO_ASSINATURA: FabricaContrato
    AGUARDANDO_ASSINATURA --> VIGENTE: todas as partes assinaram
    AGUARDANDO_ASSINATURA --> CANCELADO: prazo de assinatura vencido
    VIGENTE --> VIGENTE: reajuste anual
    VIGENTE --> EM_RESCISAO: rescisão solicitada
    VIGENTE --> EM_ENCERRAMENTO: fim do prazo sem renovação
    EM_RESCISAO --> ENCERRADO: vistoria de saída e acerto da caução
    EM_ENCERRAMENTO --> ENCERRADO: vistoria de saída e acerto da caução
    ENCERRADO --> [*]
    CANCELADO --> [*]
```

### 16.3 Cobrança

```mermaid
stateDiagram-v2
    [*] --> ABERTA: gerada 10 dias antes do vencimento
    ABERTA --> PAGA: pagamento até o vencimento
    ABERTA --> VENCIDA: passou o vencimento
    VENCIDA --> PAGA_COM_ENCARGOS: pagamento com multa e juros
    ABERTA --> COMPENSADA: descontada no acerto da caução
    VENCIDA --> COMPENSADA: descontada no acerto da caução
    PAGA --> [*]
    PAGA_COM_ENCARGOS --> [*]
    COMPENSADA --> [*]
```

---

## 17. API REST

As rotas seguem a linguagem ubíqua e são organizadas por contexto.

| Método | Rota | Contexto | Caso de uso |
|---|---|---|---|
| POST | `/api/v1/anuncios` | Anúncios | Publicar anúncio |
| GET | `/api/v1/anuncios?cidade=&quartos=` | Anúncios | Buscar |
| POST | `/api/v1/anuncios/{id}/propostas` | Locação | Fazer proposta |
| POST | `/api/v1/propostas/{id}/contrapropostas` | Locação | Contrapropor |
| POST | `/api/v1/propostas/{id}/aceite` | Locação | Aceitar |
| POST | `/api/v1/propostas/{id}/analise` | Locação | Enviar rendas para análise |
| POST | `/api/v1/propostas/{id}/contrato` | Locação | Escolher garantia e gerar contrato |
| GET | `/api/v1/contratos/{id}` | Locação | Ver contrato, aluguel vigente e reajustes |
| GET | `/api/v1/contratos/{id}/simulacao-rescisao?devolucao=` | Locação | Simular multa |
| POST | `/api/v1/contratos/{id}/rescisao` | Locação | Solicitar rescisão |
| GET | `/api/v1/contratos/{id}/cobrancas` | Financeiro | Cobranças e encargos |
| GET | `/api/v1/proprietarios/{id}/repasses` | Financeiro | Repasses |
| POST | `/api/v1/vistorias/{id}/conclusao` | Vistorias | Concluir vistoria |
| POST | `/api/v1/vistorias/{id}/reparos/{reparoId}/contestacao` | Vistorias | Contestar reparo |
| POST | `/webhooks/assinatura`, `/webhooks/pagamento` | ACL | Retorno dos provedores |

---

## 18. Exemplo completo: 18 meses de um contrato

### 18.1 O cenário

| Pessoa ou imóvel | Dados |
|---|---|
| **Imóvel** | Apartamento de 2 quartos, 68 m², no bairro Funcionários, em Belo Horizonte |
| **Proprietário** | Sr. Antônio |
| **Inquilina** | Carla Ribeiro, renda mensal de R$ 9.500,00 |
| **Anúncio** | Valor pedido de R$ 2.950,00 |

### 18.2 Negociação (agregado `Proposta`)

| Rodada | Quem | Valor | Quando |
|---|---|---|---|
| 1 | Carla propõe | R$ 2.700,00 | 04/01/2027 |
| 2 | Sr. Antônio contrapropõe | R$ 2.800,00 | 05/01/2027 |
| — | Carla aceita | **R$ 2.800,00** | 05/01/2027 |

Evento: `PropostaAceita`. Duas outras propostas em andamento para o mesmo anúncio são encerradas (RN-L03).

### 18.3 Análise e garantia

| Regra | Conta | Resultado |
|---|---|---|
| RN-L04 (renda ≥ 3 aluguéis) | 3 × 2.800,00 = 8.400,00. Renda de 9.500,00 ≥ 8.400,00 | Aprovada |
| RN-L05 (uma garantia) | Carla escolhe **caução** | Só caução no contrato |
| RN-L06 (caução ≤ 3 aluguéis) | Máximo 8.400,00. Carla deposita 2 aluguéis = **5.600,00** | Válida |

### 18.4 O contrato

| Item | Valor |
|---|---|
| Vigência | 15/01/2027 a 14/07/2029 (**30 meses**) |
| Aluguel inicial | R$ 2.800,00 |
| Vencimento | dia 10 do mês seguinte ao uso (RN-L09) |
| Índice de reajuste | IPCA |
| Garantia | Caução de R$ 5.600,00 |
| Multa rescisória pactuada | 3 aluguéis vigentes, proporcional (RN-L10) |
| Encargos de atraso | multa de 10% e juros de 1% ao mês (contratuais) |
| Taxa de administração | 8% |

Carla assina em 12/01/2027. O `Contrato` vira `VIGENTE` e publica `ContratoAssinado`. Anúncios marca o anúncio como alugado. Financeiro cria a projeção do contrato e a conta da caução. Vistorias agenda a vistoria de entrada para 14/01.

### 18.5 Primeiras cobranças e repasses

| Competência | Regra | Conta | Valor | Vencimento |
|---|---|---|---|---|
| Jan/2027 | RN-F01 (proporcional) | 2.800,00 × 17 dias / 31 dias (de 15 a 31/01) | **1.535,48** | 10/02/2027 |
| Fev/2027 | — | mês cheio | 2.800,00 | 10/03/2027 |

**Repasse de um mês cheio (RN-F04):**

| Item | Valor |
|---|---|
| Recebido da inquilina | 2.800,00 |
| Taxa de administração (8%) | − 224,00 |
| **Repasse ao Sr. Antônio** | **2.576,00** |

### 18.6 O reajuste de janeiro de 2028

Em 15/01/2028, o job `AplicarReajustesDoDia` encontra o contrato (`Contratos.vigentesComAniversarioEm`).

1. Pede à `FonteIndices` o IPCA acumulado em 12 meses. A camada anticorrupção busca a série na fonte externa (simulada pelo WireMock), converte os valores mensais e devolve um `PercentualAcumulado`. **Valor ilustrativo usado no exemplo: 4,50%**.
2. O serviço de aplicação chama `contrato.reajustar(15/01/2028, 4,50%)`.
3. O agregado confere que passaram 12 meses desde o início (RN-L08) e calcula: 2.800,00 × 1,045 = **2.926,00**.
4. Publica `AluguelReajustado`. O Financeiro atualiza a projeção, e a cobrança da competência de fevereiro de 2028 em diante já usa o novo valor.

Se alguém tentasse reajustar em 10/01/2028, o agregado lançaria `ReajusteAntesDeUmAno`, venha a chamada de onde vier.

### 18.7 Um atraso em abril de 2028

A cobrança da competência de março de 2028 (R$ 2.926,00) vence na segunda-feira, 10/04/2028. Carla paga na terça-feira, 18/04, com **8 dias** de atraso.

| Item | Regra | Conta | Valor |
|---|---|---|---|
| Aluguel | — | — | 2.926,00 |
| Multa | RN-F03 | 2.926,00 × 10% | 292,60 |
| Juros | RN-F03 | 2.926,00 × 1% × 8 / 30 | 7,80 |
| **Total pago** | | | **3.226,40** |

`Cobranca.encargosEm(18/04/2028)` devolve um `EncargosAtraso(multa = 292,60, juros = 7,80)`. O repasse desse mês é 3.226,40 − 8% = 2.968,29.

### 18.8 A rescisão antecipada

Em 10/06/2028, Carla avisa que vai sair em **15/07/2028**: comprou um apartamento. Não é transferência de trabalho, então a multa não é dispensada (RN-L11).

`GET /api/v1/contratos/{id}/simulacao-rescisao?devolucao=2028-07-15`:

| Item | Regra | Conta | Valor |
|---|---|---|---|
| Prazo total | — | 15/01/2027 a 14/07/2029 | 30 meses |
| Meses cumpridos | — | 15/01/2027 a 14/07/2028 | 18 meses |
| Meses restantes | — | 30 − 18 | 12 meses |
| Multa pactuada | — | 3 × 2.926,00 (aluguel vigente) | 8.778,00 |
| **Multa proporcional** | RN-L10 | 8.778,00 × 12 / 30 | **3.511,20** |

Carla confirma. O contrato vai para `EM_RESCISAO` e publica `RescisaoSolicitada`. Vistorias agenda a vistoria de saída para 15/07.

### 18.9 Vistoria de saída e acerto da caução

Na vistoria de saída, o vistoriador compara com a vistoria de entrada e aponta um reparo: **pintura da parede do quarto com manchas, orçada em R$ 450,00**. Desgaste natural do piso não entra (RN-V02). Carla não contesta. A vistoria publica `VistoriaDeSaidaConcluida`.

O `ContaCaucao.acertar(...)` (RN-F05):

| Item | Conta | Valor |
|---|---|---|
| Caução depositada | — | 5.600,00 |
| Multa rescisória | seção 18.8 | − 3.511,20 |
| Aluguel proporcional de julho/2028 | RN-F02: 2.926,00 × 14 / 31 (de 01 a 14/07) | − 1.321,42 |
| Reparo da vistoria | pintura | − 450,00 |
| **Saldo devolvido a Carla** | 5.600,00 − 5.282,62 | **317,38** |

Mais os rendimentos da caução no período, que dependem da aplicação e não estão no exemplo.

O Financeiro publica `CaucaoAcertada`, e a Locação encerra o contrato (`ContratoEncerrado`). O anúncio pode voltar a ficar disponível.

### 18.10 O que o DDD garantiu neste exemplo

| Situação | Onde a regra morava | O que teria dado errado sem ela |
|---|---|---|
| Só uma garantia | Tipo `Garantia` (um campo, não uma lista) | Contrato com caução e fiador ao mesmo tempo, proibido por lei |
| Caução de 5.600,00 | `FabricaContrato` | Caução de 4 aluguéis aceita |
| Reajuste só em 15/01/2028 | `Contrato.reajustar` | Job rodando duas vezes ou em data errada reajustando antes da hora |
| Multa de 3.511,20, não 8.778,00 | `Contrato.calcularMultaRescisoria` | Cobrança da multa cheia, contrária ao art. 4º |
| Financeiro sem importar `Contrato` | Projeção local por eventos | Mudança no agregado quebrando o Financeiro |

---

## 19. Tratamento de erros

As violações de regra de domínio são **exceções com nome na linguagem ubíqua**, traduzidas para HTTP só na camada `api`.

| Exceção de domínio | Regra | HTTP |
|---|---|---|
| `PropostaExpirada` | RN-L02 | 410 |
| `LimiteDeRodadasAtingido` | RN-L01 | 422 |
| `RendaInsuficiente` | RN-L04 | 422 |
| `CaucaoAcimaDoLimite` | RN-L06 | 422 |
| `ReajusteAntesDeUmAno` | RN-L08 | 409 |
| `ContratoNaoVigente` | várias | 409 |
| `DevolucaoForaDaVigencia` | RN-L12 | 422 |
| `AvisoInsuficienteParaDispensa` | RN-L11 | 422 |
| `CobrancaJaPaga` | — | 409 |
| Erros de formato | — | 400 |

Respostas em *Problem Details* (RFC 9457), com `type` igual ao nome da regra (`/erros/reajuste-antes-de-um-ano`).

---

## 20. Segurança e LGPD

Esta seção liga com o OWASP Top Ten, visto no Módulo 01.

| Risco | Como aparece na Chave | Tratamento |
|---|---|---|
| **Broken Access Control** | Inquilino vendo contratos de outros, proprietário vendo dados de renda do inquilino | Cada caso de uso confere se o usuário é parte do contrato. Renda e dados do fiador só para o analista |
| **Dados pessoais (LGPD)** | CPF, renda, comprovantes, dados do fiador | Ficam só no contexto Locação, cifrados. Os eventos levam `PessoaId`, não CPF |
| **Webhooks forjados** | Assinatura ou pagamento falsos | Assinatura HMAC dos provedores, verificada na camada anticorrupção |
| **Injection** | Filtros de busca de anúncios | Consultas parametrizadas |
| **Integridade dos cálculos** | Alguém altera o aluguel direto no banco | O usuário de banco da aplicação não altera `reajuste`, e `contrato.versao` registra cada mudança. Toda alteração de valor passa pelo agregado e gera evento |
| **Retenção de dados** | Comprovantes de renda guardados para sempre | Comprovantes apagados 90 dias depois da decisão de análise, mantendo só o resultado |

---

## 21. Estratégia de testes

### 21.1 Pirâmide

| Nível | Alvo | Como |
|---|---|---|
| **Unitário de domínio** | Agregados, objetos de valor, serviços de domínio, fábricas | JUnit puro. A maior parte dos testes |
| Aplicação | Serviços de aplicação com repositórios em memória | JUnit, sem Spring |
| **Módulo** | Cada módulo isolado, com os eventos que publica e consome | `@ApplicationModuleTest` do Spring Modulith e `Scenario` (publica um evento e espera o efeito) |
| **Fronteiras** | Estrutura dos módulos | `ApplicationModules.of(ChaveApplication.class).verify()` |
| Regras de DDD | Papéis do jMolecules | ArchUnit com as regras do jMolecules |
| Camada anticorrupção | Tradução do formato externo | WireMock com respostas reais de exemplo |
| Integração | Persistência | Testcontainers com PostgreSQL |
| Documentação | Mapa de módulos | O Spring Modulith gera diagramas dos módulos a partir do código, comparados com a seção 11 |

### 21.2 Casos de teste essenciais

| # | Cenário | Esperado |
|---|---|---|
| T01 | `Dinheiro` com 3 casas | exceção |
| T02 | 6ª rodada de negociação | `LimiteDeRodadasAtingido` |
| T03 | Resposta 49 h depois da rodada | `PropostaExpirada` |
| T04 | Renda 8.399,99 para aluguel 2.800,00 | `RendaInsuficiente` |
| T05 | Caução de 8.400,01 para aluguel 2.800,00 | `CaucaoAcimaDoLimite` |
| T06 | Duas garantias | não compila (um único campo `Garantia`) |
| T07 | Reajuste em 14/01/2028 | `ReajusteAntesDeUmAno` |
| T08 | Reajuste em 15/01/2028 com 4,50% | 2.926,00 |
| T09 | Segundo reajuste em 15/01/2029 | baseado em 2.926,00 |
| T10 | Primeira competência com início em 15/01 | 1.535,48 |
| T11 | Pagamento com 8 dias de atraso sobre 2.926,00 | multa 292,60, juros 7,80, total 3.226,40 |
| T12 | Repasse de 2.800,00 | 2.576,00 |
| T13 | Multa rescisória com 12 de 30 meses restantes | 3.511,20 |
| T14 | Transferência pelo empregador com 30 dias de aviso | multa zero |
| T15 | Transferência com 20 dias de aviso | `AvisoInsuficienteParaDispensa` |
| T16 | Acerto da caução do exemplo | 317,38 devolvidos |
| T17 | Débitos maiores que a caução | cobrança da diferença |
| T18 | Reparo contestado | fora do acerto até resolver |
| T19 | `ContratoAssinado` publicado | anúncio alugado, projeção financeira criada, vistoria agendada (`Scenario`) |
| T20 | Ouvinte do Financeiro falha | evento continua em `EVENT_PUBLICATION` e é reprocessado |
| T21 | Classe do Financeiro importa `locacao.dominio.contrato.Contrato` | `verify()` do Spring Modulith falha |
| T22 | Repositório para uma entidade que não é raiz | regra do jMolecules falha |
| T23 | Fonte de índices devolve "4,5" com vírgula e código de série | ACL converte para `PercentualAcumulado(4.50)` |

### 21.3 Exemplo de teste de domínio

```java
@Test
void multaRescisoriaEhProporcionalAosMesesRestantes() {
    Contrato contrato = umContrato()
        .vigencia(LocalDate.of(2027, 1, 15), LocalDate.of(2029, 7, 14))
        .aluguel("2800.00").multaDeAlugueis(3).vigente().build();
    contrato.reajustar(LocalDate.of(2028, 1, 15), PercentualAcumulado.de("4.50"));

    Dinheiro multa = contrato.calcularMultaRescisoria(LocalDate.of(2028, 7, 15), false);

    assertThat(multa).isEqualTo(Dinheiro.de("3511.20"));
}
```

O teste lê como a regra de negócio, na linguagem ubíqua, sem nenhuma infraestrutura.

---

## 22. Como rodar com Docker

Seguindo o padrão da série (e a regra de licença: tudo gratuito):

```bash
cp .env.exemplo .env
docker compose up --build
```

### 22.1 Contêineres e portas

| Contêiner | Imagem | Publicada no host | Papel |
|---|---|---|---|
| `app` | build local | **8080** | Aplicação (os quatro módulos) |
| `postgres` | `postgres:16-alpine` | não | Banco, um esquema por contexto |
| `wiremock` | `wiremock/wiremock:3.9.1` | não | Fonte de índices, assinatura e pagamento simulados |
| `mailpit` | `axllent/mailpit:v1.21` | **8025** | E-mails de cobrança, reajuste e rescisão |

### 22.2 `docker-compose.yml`

```yaml
name: chave

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: chave
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      TZ: America/Sao_Paulo
    volumes:
      - pg-dados:/var/lib/postgresql/data
      - ./docker/db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d chave"]
      interval: 5s
      timeout: 3s
      retries: 20
    networks: [chave]

  wiremock:
    image: wiremock/wiremock:3.9.1
    command: ["--global-response-templating", "--disable-banner"]
    volumes:
      - ./docker/wiremock:/home/wiremock:ro
    networks: [chave]

  mailpit:
    image: axllent/mailpit:v1.21
    ports:
      - "8025:8025"
    networks: [chave]

  app:
    build: .
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: jdbc:postgresql://postgres:5432/chave
      DB_USER: ${DB_USER}
      DB_PASSWORD: ${DB_PASSWORD}
      INDICES_URL: http://wiremock:8080/indices
      ASSINATURA_URL: http://wiremock:8080/assinatura
      PAGAMENTO_URL: http://wiremock:8080/pagamento
      WEBHOOK_SECRET: ${WEBHOOK_SECRET}
      SMTP_HOST: mailpit
      SMTP_PORT: "1025"
      CHAVE_CIFRA_DADOS: ${CHAVE_CIFRA_DADOS}
      TZ: America/Sao_Paulo
    depends_on:
      postgres: { condition: service_healthy }
      wiremock: { condition: service_started }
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
    networks: [chave]

volumes:
  pg-dados:

networks:
  chave:
```

### 22.3 `docker/db/init/01_esquemas.sql`

```sql
CREATE SCHEMA anuncios;
CREATE SCHEMA locacao;
CREATE SCHEMA financeiro;
CREATE SCHEMA vistorias;
CREATE SCHEMA modulith;   -- tabela event_publication do Spring Modulith
```

Cada módulo tem as suas migrações Flyway, aplicadas só no seu esquema.

### 22.4 `Dockerfile`

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S chave && adduser -S chave -G chave
WORKDIR /app
COPY --from=build /src/target/*.jar /app/app.jar
USER chave
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

### 22.5 `application-docker.yml` (trecho)

```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  jpa:
    open-in-view: false
  modulith:
    events:
      jdbc:
        schema: modulith
      republish-outstanding-events-on-restart: true

chave:
  fuso: America/Sao_Paulo
  taxa-administracao-pct: 8
  encargos-padrao:
    multa-pct: 10
    juros-mes-pct: 1
  multa-rescisoria-padrao-alugueis: 3
  analise:
    renda-minima-em-alugueis: 3
  caucao:
    maximo-em-alugueis: 3
```

`republish-outstanding-events-on-restart: true` faz o Spring Modulith reprocessar, ao subir, os eventos que ficaram sem conclusão (T20).

### 22.6 `.env.exemplo`

```dotenv
DB_USER=chave
DB_PASSWORD=troque-esta-senha
WEBHOOK_SECRET=troque-este-segredo
CHAVE_CIFRA_DADOS=troque-por-uma-chave-de-32-bytes-em-base64
```

### 22.7 Roteiro de teste depois de subir

O WireMock tem um mapeamento que devolve o IPCA acumulado ilustrativo de **4,50%** para o mês de referência do exemplo. Um *endpoint* administrativo de demonstração (`POST /admin/relogio`) avança o relógio da aplicação, só no perfil `docker`.

1. Publicar o anúncio de R$ 2.950,00.
2. Fazer a proposta de 2.700,00, contrapropor 2.800,00 e aceitar.
3. Enviar a renda de 9.500,00 e escolher caução de 5.600,00. Tentar 8.400,01 antes e ver o erro `CaucaoAcimaDoLimite`.
4. Simular a assinatura (`./scripts/assinar.sh <contratoId>`). Ver no log os três módulos reagindo a `ContratoAssinado`.
5. Consultar as cobranças: a primeira deve ser 1.535,48.
6. Avançar o relógio para 15/01/2028 e rodar o job de reajuste: aluguel vigente 2.926,00.
7. Tentar reajustar de novo no mesmo dia: `ReajusteAntesDeUmAno`.
8. Registrar o pagamento de abril com 8 dias de atraso: 3.226,40.
9. Simular a rescisão com devolução em 15/07/2028: multa 3.511,20.
10. Concluir a vistoria de saída com o reparo de 450,00 e ver o acerto: 317,38 devolvidos.
11. Abrir o Mailpit (`http://localhost:8025`) e ver os e-mails de reajuste, rescisão e acerto.

---

## 23. Plano de implementação

| Etapa | Entrega | Pronto quando |
|---|---|---|
| 1 | Projeto com Spring Modulith, jMolecules, esquemas e Compose | `verify()` passa com os quatro módulos vazios |
| 2 | Núcleo compartilhado (`Dinheiro`, `Periodo`, `Competencia`) | T01 verde |
| 3 | `Proposta` e a negociação | T02 e T03 verdes |
| 4 | Análise, garantia e `FabricaContrato` | T04–T06 verdes |
| 5 | `Contrato`: reajuste e rescisão | T07–T09 e T13–T15 verdes |
| 6 | Camada anticorrupção de índices | T23 verde |
| 7 | Financeiro: cobrança, encargos, repasse | T10–T12 verdes |
| 8 | Eventos entre módulos | T19 e T20 verdes |
| 9 | Vistorias e acerto da caução | T16–T18 verdes |
| 10 | Regras de arquitetura | T21 e T22 verdes |

---

## 24. Ponte para a Arquitetura Limpa

O DDD deu à Chave um **domínio rico e bem dividido**. Ainda há pontos em que o domínio encosta em framework:

| Ponto | Hoje | Na Arquitetura Limpa |
|---|---|---|
| Persistência | Anotações JPA geradas pelo jMolecules ou classes de persistência separadas | Domínio sem nenhuma dependência de JPA, sempre com adaptadores de persistência |
| Eventos | Publicados pelo Spring (`ApplicationEventPublisher`) | Domínio declara uma porta `PublicadorEventos`, e o Spring é só um adaptador |
| Casos de uso | Serviços de aplicação com `@Service` e `@Transactional` | Casos de uso em Java puro, com transação aplicada por fora |
| Entrada | Só API REST | API REST, *jobs*, *bot* ou fila são adaptadores de entrada iguais |

O próximo tema, **Arquitetura Limpa**, fecha a Unidade 2 levando essa separação até o fim: as regras no centro, e tudo o mais (banco, web, framework, provedores) como detalhe plugável.

---

## 25. Referências

**Bibliografia do Módulo 02**

- MENDES, Marco. *Arquitetura de Sistemas de Software* (apostila do curso).
- EVANS, E. *Domain-Driven Design: Tackling Complexity in the Heart of Software* (linguagem ubíqua, contextos delimitados, mapa de contextos, agregados, entidades, objetos de valor, repositórios, fábricas, serviços).
- VERNON, V. *Implementing Domain-Driven Design* (regras de desenho de agregados, eventos de domínio).
- RICHARDS, M.; FORD, N. *Fundamentals of Software Architecture* (particionamento por domínio, monólito modular).
- MARTIN, R. *Clean Architecture* (para a ponte com o próximo tema).

**Documentação e legislação**

- Spring Modulith: https://docs.spring.io/spring-modulith/reference/
- jMolecules: https://github.com/xmolecules/jmolecules
- jMolecules, integrações (JPA, ArchUnit): https://github.com/xmolecules/jmolecules-integrations
- ArchUnit: https://www.archunit.org/userguide/html/000_Index.html
- Lei nº 8.245/1991 (Lei do Inquilinato): https://www.planalto.gov.br/ccivil_03/leis/l8245.htm
- Banco Central do Brasil, Sistema Gerenciador de Séries Temporais (fonte pública de índices): https://www3.bcb.gov.br/sgspub/
- RFC 9457, *Problem Details for HTTP APIs*: https://www.rfc-editor.org/rfc/rfc9457
- OWASP Top Ten: https://owasp.org/www-project-top-ten/

---

## 26. Como rodar

Pré-requisitos: JDK 21 e Docker (os testes sobem o PostgreSQL com Testcontainers, na mesma imagem do Compose). O Maven vem pelo *wrapper*.

```bash
./mvnw verify          # 97 testes: domínio, ACL com WireMock, integração, eventos e arquitetura
cp .env.exemplo .env   # depois troque as senhas e gere a chave: openssl rand -base64 32
docker compose up --build
./scripts/roteiro.sh   # o roteiro da seção 22.7, com os valores esperados ao lado dos obtidos
```

A aplicação fica em `http://localhost:8080` e o Mailpit em `http://localhost:8025`; banco e WireMock não são publicados no host. O `.env.exemplo` traz uma chave de mentira de propósito: a aplicação se recusa a subir sem uma `CHAVE_CIFRA_DADOS` de 32 bytes em base64, e a mensagem de erro diz como gerar uma. O roteiro publica um anúncio no endereço do exemplo, então rode-o com o banco vazio (`docker compose down -v` antes de subir de novo).

| Usuário | Papel | Usa para |
|---|---|---|
| `antonio` | Proprietário | Anúncio, contrapropostas, repasses |
| `carla` | Inquilina | Proposta, garantia, cobranças, rescisão, contestação de reparo |
| `bruno`, `diana` | Interessados | Outras propostas (RN-L03) e testes de acesso |
| `marina` | `ANALISTA` | Análise de renda, decisão de reparo contestado |
| `paulo` | `VISTORIADOR` | Vistorias de entrada e de saída |
| `operacao` | `OPERACAO` | `/admin/**`: relógio e execução dos *jobs* |

Todos entram por HTTP Basic com a senha `SENHA_INICIAL`. Os provedores externos são simulados: `./scripts/assinar.sh <contratoId>` assina o contrato pelas duas partes e `./scripts/pagar.sh <cobrancaId> <data> <valor>` paga uma cobrança, os dois com a assinatura HMAC do `WEBHOOK_SECRET`.

O relógio da aplicação começa em `RELOGIO_INICIO` (no exemplo, 04/01/2027 às 09:00) e anda normalmente; no perfil `docker`, `POST /admin/relogio` com `{"agora": "2028-01-15T06:00:00-03:00"}` muda a data. Os *jobs* rodam sozinhos nos horários do cron e também sob demanda:

| *Endpoint* | *Job* |
|---|---|
| `POST /admin/locacao/reajustes` | Reajustes do dia (RN-L08) |
| `POST /admin/locacao/contratos/{id}/reajuste` | Reajuste de um contrato, hoje |
| `POST /admin/locacao/pendencias` | Propostas vencidas, contratos não assinados, fim do prazo, retenção das rendas |
| `POST /admin/financeiro/cobrancas` | Cobranças a 10 dias do vencimento e cobranças vencidas |
| `POST /admin/financeiro/repasses` | Repasses previstos para hoje |

| Variável | Para quê |
|---|---|
| `DB_USER`, `DB_PASSWORD` | Dono das tabelas; roda as migrações do Flyway |
| `DB_APP_USER`, `DB_APP_PASSWORD` | Usuário com que a aplicação se conecta; não altera nem apaga reajustes |
| `WEBHOOK_SECRET` | Segredo HMAC-SHA256 dos *webhooks* de assinatura e pagamento |
| `CHAVE_CIFRA_DADOS` | Chave AES-256 (base64) de CPF, renda e dados do fiador |
| `SENHA_INICIAL` | Senha dos usuários de exemplo |
| `RELOGIO_INICIO` | Instante em que o relógio começa; vazio usa o relógio real |

Os diagramas dos módulos gerados pelo Spring Modulith (C4, PlantUML) ficam em `target/spring-modulith-docs` depois do `./mvnw verify`. Para rodar fora do Docker, suba só o banco, o WireMock e o Mailpit, publique as portas e use `./mvnw spring-boot:run` com as mesmas variáveis, mais `DB_URL`, `INDICES_URL` e `ASSINATURA_URL`.

## 27. Decisões de implementação

Pontos em que a especificação era omissa ou em que a implementação precisou escolher:

| Ponto | Escolha | Por quê |
|---|---|---|
| Persistência | `JdbcClient` com SQL escrito à mão, sem JPA; cada agregado tem uma fábrica `reconstituir` e um campo `versao` para bloqueio otimista (conflito vira 409 `alteracao-concorrente`) | O domínio fica sem anotações de persistência, como pede a regra de camadas, e o repositório grava o agregado inteiro. A seção 22.5 citava `spring.jpa`, que não se aplica |
| Linguagem publicada | Os eventos entre contextos ficam num módulo aberto `linguagem`, um pacote por produtor | Locação e Financeiro ouvem um ao outro (`ContratoAssinado` para lá, `CaucaoAcertada` para cá); com os eventos dentro de cada módulo, o Spring Modulith acusaria ciclo |
| Núcleo compartilhado | `comum` (`Dinheiro`, `Periodo`, `Competencia`, identificadores, exceção de domínio) e `plataforma` (segurança, relógio, erros, cifra, migrações), os dois abertos | São os únicos tipos que todos os contextos usam; o resto de cada contexto só é visto pelo próprio módulo |
| Migrações | Uma instância do Flyway por esquema, com o histórico dentro do esquema do módulo | A seção 22.3 pede migrações aplicadas só no esquema de cada módulo |
| Dois usuários de banco | `DB_USER` é dono das tabelas e roda o Flyway; a aplicação conecta como `DB_APP_USER`, criado por `docker/db/init`, com só `SELECT, INSERT` em `reajuste` e `rodada_negociacao` | A seção 20 pede que a aplicação não altere reajustes. Um teste confirma que `UPDATE` e `DELETE` são recusados pelo banco |
| Reajuste e cobrança | A competência usa o aluguel vigente no seu primeiro dia de uso: a de janeiro de 2028 ainda sai por 2.800,00 e a de fevereiro já sai por 2.926,00 | É o que a seção 18.6 descreve ("a cobrança da competência de fevereiro de 2028 em diante") |
| Geração das cobranças | O *job* cria cada cobrança 10 dias antes do vencimento e recupera as competências que ficaram para trás | Se o *job* não rodou num dia, nenhuma competência se perde |
| Pagamento | O provedor informa o valor em centavos; o pagamento precisa ser igual ao devido no dia (`ValorPagoDiferenteDoDevido`), e `GET /api/v1/cobrancas/{id}/valor-devido?em=` diz quanto é | Sem pagamento parcial no MVP, os encargos da RN-F03 são calculados pela própria `Cobranca` |
| Dias úteis do repasse | Segunda a sexta, sem feriados | Feriados exigiriam um calendário externo, fora do MVP |
| Acerto da caução | Ao concluir a vistoria de saída, o Financeiro cria as competências que faltam até a devolução (julho proporcional), desconta as cobranças em aberto, a multa e os reparos, e compensa essas cobranças na mesma transação | Exceção consciente a "um agregado por transação": uma cobrança nunca fica ao mesmo tempo compensada e em aberto. Toda garantia tem conta de caução (com zero depositado quando não é caução), e os rendimentos ficam em zero, como no exemplo |
| Contestação de reparo (RN-V03) | O vistoriador aponta os reparos na vistoria de saída ainda aberta; o inquilino contesta em até 5 dias do apontamento e antes da conclusão; a conclusão leva ao acerto só os reparos não contestados. Um reparo contestado que a analista mantém depois publica `ReparoMantidoAposContestacao`, e o Financeiro cria uma cobrança `REPARO` | Mantém o acerto imediato do roteiro (passo 10) e a regra de que item contestado não entra no acerto |
| Estado dos itens (RN-V02) | `NOVO`, `BOM`, `DESGASTE_NATURAL`, `DANIFICADO`; só vira reparo o item `DANIFICADO` que não estava danificado na entrada | O desgaste natural é um estado próprio, então nunca vira reparo |
| *Endpoints* a mais | `POST /api/v1/vistorias/{id}/reparos`, `.../reparos/{reparoId}/resolucao`, `GET /api/v1/contratos/{id}/vistorias`, `GET /api/v1/contratos/{id}/caucao`, `GET /api/v1/cobrancas/{id}/valor-devido` e os de `/admin` | A tabela da seção 17 não tinha como apontar reparo, decidir contestação nem ver o acerto |
| *Webhooks* | HMAC-SHA256 em hexadecimal do corpo cru, no cabeçalho `X-Assinatura`; assinatura com `{"event":"signer.completed","reference":<contratoId>,"signer":{"role":"locador"}}` e pagamento com `{"event":"charge.paid","charge_id":...,"paid_at":...,"amount_cents":...}` | O formato do provedor (papéis em português do contrato, valores em centavos) só existe na camada anticorrupção |
| WireMock | Cada mapeamento declara o próprio `response-template`, sem `--global-response-templating`; não há mapeamento nem `PAGAMENTO_URL` para pagamento | O provedor de pagamento só chama o *webhook* da Chave. Os testes sobem o WireMock dentro da JVM com os mesmos arquivos de `docker/wiremock` |
| Cliente HTTP | `spring.http.client.factory: simple` (HTTP/1.1), com *timeouts* de 2 s e 10 s | O cliente do JDK tenta *upgrade* para HTTP/2 em `POST`, e o Jetty do WireMock fecha a conexão |
| Usuários | Configurados no `application.yml`, com HTTP Basic sem sessão e senha `SENHA_INICIAL` | O MVP não tem cadastro de pessoas; os papéis da equipe são `ANALISTA`, `VISTORIADOR` e `OPERACAO` |
| Relógio | `RelogioAjustavel` como `Clock` da aplicação; nos testes ele fica parado na data de cada passo | O exemplo de 18 meses roda em segundos e com as datas da seção 18 |
| T06 (duas garantias) | Teste por reflexão: `Contrato` tem um único campo do tipo `Garantia`, um tipo selado | "Não compila" não vira teste automático; o teste prova a estrutura que impede o caso |
| T19 (`Scenario`) | `Scenario` com `@EnableScenarios` num `@SpringBootTest`, em vez de `@ApplicationModuleTest` | O teste precisa de três módulos reagindo ao mesmo evento; o exemplo completo também confere os efeitos pela API |
| T20 (ouvinte que falha) | O teste faz o repositório do Financeiro falhar uma vez, confere o evento pendente em `modulith.event_publication` e o reenvia com `IncompleteEventPublications` | Na aplicação, o reenvio acontece ao subir (`republish-outstanding-events-on-restart`) |
| T22 (repositório de entidade) | Regra própria de ArchUnit, ao lado de `JMoleculesDddRules.all()`, com uma *fixture* que a viola | O jMolecules não traz regra para repositórios |
| Documentação dos módulos | Diagramas C4 em PlantUML gerados pelo `Documenter`; sem os *canvases* | Os *canvases* leem os metadados de configuração e falham ao interpretá-los nesta versão |
