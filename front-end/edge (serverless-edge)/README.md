# Farol

**[Read this in English](#english)** · **[Ler em português](#português)**

Plataforma de feature flags e testes A/B executada na borda, sobre Cloudflare Workers.

O objetivo do projeto não é a plataforma: é demonstrar, em código executável, a **arquitetura serverless na borda** — aquela em que não existe servidor para manter de pé, o código roda próximo de quem pede, e a cobrança é por execução.

É o sétimo de uma série. Os anteriores tratam de onde, quando e por quem o HTML é produzido. Este trata de **decidir, no caminho entre a origem e o navegador, qual versão da página cada pessoa recebe**.

---

## English

**Farol** is a feature-flag and A/B testing platform that runs at the edge, on Cloudflare Workers. A Worker sits between the visitor and a static pricing page, picks each visitor's variant and rewrites the HTML before it reaches the browser, so the page never flickers and needs no tracking script. A small admin panel turns flags on and off, changes traffic percentages and shows conversion results.

**Tech stack:** TypeScript, Cloudflare Workers, Hono, HTMLRewriter, Workers KV, D1, Cloudflare Pages, Wrangler.

### Highlights

- **Deterministic assignment:** the variant is recalculated from a hash, so a visitor keeps the same one across requests.
- **Conversion tracking without client-side JavaScript:** the call-to-action link goes through the Worker, which records the conversion in D1 and redirects.
- **Emergency switch that fails closed:** if the configuration cannot be read, conditional blocks are removed from the HTML.
- **Optimistic concurrency in the panel:** a stale edit gets a 409 response with the current state.

### How to run

Requires Node 20 or later. Each process needs its own terminal.

```bash
cd worker
npm install
cp .dev.vars.example .dev.vars
npm run migrar      # creates the tables in the local D1
npm run semente     # loads the flag configuration into the local KV
npm run site        # terminal 1: static site on http://localhost:8788
npm run dev         # terminal 2: Worker on http://localhost:8787

cd ../painel
npm install
npm run dev         # terminal 3: admin panel on http://localhost:5173
```

Open the site through the Worker, at `http://localhost:8787/precos`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [O ponto principal da arquitetura](#o-ponto-principal-da-arquitetura)
- [O que é ligado e desligado](#o-que-é-ligado-e-desligado)
- [As três peças](#as-três-peças)
- [Os experimentos](#os-experimentos)
- [Fluxo de uma requisição](#fluxo-de-uma-requisição)
- [Limites da plataforma que moldam o desenho](#limites-da-plataforma-que-moldam-o-desenho)
- [Stack](#stack)
- [Modelo de dados](#modelo-de-dados)
- [Sorteio determinístico e consistência](#sorteio-determinístico-e-consistência)
- [Medição sem JavaScript](#medição-sem-javascript)
- [Convenções de nomenclatura](#convenções-de-nomenclatura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Direção visual](#direção-visual)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Deploy](#deploy)
- [Como comprovar a arquitetura](#como-comprovar-a-arquitetura)
- [Decisões de implementação](#decisões-de-implementação)
- [Comparação entre borda e cliente](#comparação-entre-borda-e-cliente)
- [Vantagens e custos](#vantagens-e-custos)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## O ponto principal da arquitetura

A frase a defender na apresentação:

> **Serverless na borda não é "backend sem servidor". É a possibilidade de pôr lógica no caminho da requisição, em todo lugar do mundo, sem que isso custe latência nem operação.**

A decisão de qual variante uma pessoa recebe precisa acontecer em três condições simultâneas, e só a borda atende às três:

**Antes do HTML chegar ao navegador.** Se a decisão for tomada por JavaScript no cliente, a página pinta a versão original e troca na frente do usuário. A piscada é visível, mede em métrica de layout e é o motivo técnico mais citado para mover experimentos para o servidor.

**Sem ida e volta extra.** Consultar um serviço de flags a partir do navegador acrescenta uma requisição bloqueante antes de a página poder ser exibida.

**Sem latência adicional no mundo todo.** Decidir na origem significa que todo visitante, em qualquer continente, espera a viagem até a região onde o servidor está. Na borda, o código já está perto.

O ganho secundário, mas o que sustenta a arquitetura no dia a dia, é operacional: **não há servidor para provisionar, escalar, atualizar ou vigiar**. O código sobe, roda em centenas de localidades e some quando não está sendo usado.

E o custo, que o documento não esconde: **a plataforma impõe limites duros**, e eles ditam o que pode ser construído. A seção sobre limites existe por isso — num projeto serverless, a restrição da plataforma é insumo de arquitetura, não detalhe de infraestrutura.

---

## O que é ligado e desligado

A dúvida mais comum sobre feature flags é o que exatamente está sendo acionado. A resposta é direta: **um pedaço de código que já está em produção, desligado.**

A flag não publica nada. As duas versões subiram juntas. A flag escolhe qual delas é servida.

Isto é o que separa **publicar** de **liberar**, e é o motivo de a prática existir. O código vai ao ar na terça, desligado. Na quarta é ligado para 5% e o time observa erro. Na quinta vai para 50% e roda contra a versão antiga. Na sexta, com dado na mão, vai para todos — sem publicar nada de novo. E se quebrar às 20h de um dia de pico, **desliga em três segundos**, sem deploy e sem reversão.

Neste projeto, o Worker atua em três níveis:

| Nível | O que acontece | Técnica |
|---|---|---|
| Página inteira | O mesmo endereço entrega outro documento | O Worker busca outro caminho na origem |
| Bloco | Um trecho é removido antes do envio; o navegador nunca o recebe | `HTMLRewriter` remove o elemento |
| Detalhe | Texto de um botão, atributo que muda a aparência | `HTMLRewriter` substitui conteúdo ou atributo |

**O custo da prática**, que vale registrar: o código precisa ser escrito para ser ligável, a funcionalidade existe nos dois estados ao mesmo tempo, e alguém precisa remover as flags velhas. Sem limpeza, em um ano o código vira um emaranhado de condicionais que ninguém sabe se ainda valem.

---

## As três peças

```
┌──────────────┐        ┌───────────────────────────────┐        ┌──────────────┐
│   Visitante  │ ─────▶ │   WORKER (borda)              │ ─────▶ │  Origem      │
│              │        │                               │        │  Pages       │
│              │        │  lê config ──▶ KV             │        │  site        │
│              │        │  sorteia variante             │        │  estático    │
│              │        │  reescreve o HTML             │        └──────────────┘
│              │ ◀───── │  registra exposição ──▶ D1    │
└──────────────┘        └───────────────────────────────┘
                                        ▲
                                        │ escreve config
                                ┌───────────────┐
                                │   PAINEL      │
                                │  liga, ajusta │
                                │  percentual,  │
                                │  lê resultado │
                                └───────────────┘
```

**1. O site.** Página de preços de um SaaS fictício, chamado **Cadência**. Estático, servido pelo Cloudflare Pages. É o objeto dos experimentos. Produto inventado — nenhuma semelhança com empresa existente é pretendida.

**2. O Worker.** Fica na frente do site. Decide a variante, reescreve o HTML em fluxo, grava exposição e conversão. É a peça que o trabalho avalia.

**3. O painel.** Interface para ligar e desligar flags, ajustar percentual e ler o resultado de cada experimento. Aplicação pequena, servida pelo mesmo Pages, protegida por token.

---

## Os experimentos

Quatro flags, escolhidas para exercitar técnicas diferentes e para serem experimentos que uma empresa de assinatura realmente roda.

| Flag | Pergunta que responde | Variantes | Técnica |
|---|---|---|---|
| `destaque-plano` | Qual plano deve levar o selo "mais escolhido"? | meio, superior | Troca de atributo; o CSS já prevê os dois |
| `ciclo-padrao` | Vale abrir já no anual, mostrando o desconto? | mensal, anual | Troca do bloco de preços |
| `cta-texto` | O botão converte mais prometendo início ou teste? | "Começar agora", "Testar 14 dias grátis" | Substituição de texto |
| `banner-promocao` | — | ligado, desligado | Remoção do bloco |

As três primeiras são experimentos com duas variantes e medição de conversão. A quarta não é experimento: existe para demonstrar o **interruptor de emergência**. Desligada, o bloco não chega ao navegador — não fica escondido por CSS, não chega.

O primeiro experimento é o mais interessante de defender, porque testa **ancoragem de preço**: destacar o plano do meio é prática consolidada, e medir se ela funciona neste caso é exatamente o tipo de pergunta que um experimento existe para responder.

---

## Fluxo de uma requisição

```
1.  GET /precos chega ao Worker na localidade mais próxima do visitante
2.  Worker lê a configuração das flags no KV             (leitura, cacheada na borda)
3.  Worker lê o cookie `farol_id`
       ausente  → gera identificador estável e marca para gravar o cookie
       presente → reaproveita
4.  Para cada flag ativa:
       hash(farol_id + chave-da-flag) → número de 0 a 99
       número < percentual → variante B, senão variante A
5.  Worker busca o documento na origem
       `ciclo-padrao` em B → busca /precos-anual
       caso contrário      → busca /precos
6.  Worker passa a resposta por HTMLRewriter e aplica as demais variantes
7.  Worker grava a exposição no D1, fora do caminho da resposta
8.  Resposta sai com o HTML final e o cookie
```

Dois pontos de arquitetura no passo 7. A gravação usa `waitUntil`, que permite a tarefa continuar **depois de a resposta já ter sido enviada** — o visitante não espera pelo registro. E a exposição é gravada no D1, não no KV, por um motivo que a próxima seção explica.

---

## Limites da plataforma que moldam o desenho

Num projeto serverless, os limites da plataforma não são detalhe operacional: **são o que decide a arquitetura**. Estes são os três que moldaram este projeto.

| Limite | Valor no plano gratuito | Consequência de projeto |
|---|---|---|
| CPU por invocação | 10 ms | Só cabe trabalho de entrada e saída. Hash e reescrita em fluxo cabem com folga; processamento pesado está fora de questão |
| Escritas no KV | 1.000 por dia | **O KV não pode receber exposições.** Guarda só a configuração, que é lida sempre e escrita raramente |
| Leituras no KV | 100.000 por dia | Confortável para ler a configuração a cada requisição |
| Linhas escritas no D1 | 100.000 por dia | É aqui que exposição e conversão moram |
| Requisições do Worker | 100.000 por dia | Suficiente com folga; ao estourar, a plataforma recusa até a virada do dia em UTC, sem cobrar |

A linha das escritas no KV é a mais instrutiva, e vale ser dita em voz alta na apresentação: **a escolha entre KV e D1 não foi preferência, foi imposição.** Registrar cada exposição no KV esgotaria a cota em poucos minutos de tráfego. O KV é bom para dado lido o tempo todo e escrito quase nunca — que é exatamente o perfil de uma configuração de flags. Reconhecer o perfil de cada armazenamento e colocar cada dado no lugar certo é o trabalho de arquitetura deste projeto.

---

## Stack

| Peça | Escolha | Por quê |
|---|---|---|
| Execução | Cloudflare Workers | Isolates do V8, partida a frio desprezível, execução em centenas de localidades |
| Roteamento no Worker | Hono | Leve o suficiente para não comprometer o orçamento de CPU |
| Reescrita de HTML | `HTMLRewriter` | API nativa da plataforma, opera em fluxo, sem carregar o documento na memória |
| Configuração | Workers KV | Leitura frequente, escrita rara, replicado na borda |
| Métricas | D1 | Banco relacional com cota de escrita compatível com registro por requisição |
| Site e painel | Cloudflare Pages | Estático e gratuito, na mesma conta |
| Linguagem | TypeScript | Mantida da série |
| Ferramenta | Wrangler 4 | CLI oficial, com execução local e publicação |

Nenhuma dependência exige plano pago. O conjunto inteiro cabe no plano gratuito da plataforma.

---

## Modelo de dados

### Configuração, no KV

Uma única chave, `config:flags`, com o documento inteiro. Ler uma chave custa uma operação; dividir em várias chaves multiplicaria leituras sem ganho.

```jsonc
{
  "versao": 7,
  "atualizadoEm": "2026-11-30T23:10:00Z",
  "flags": {
    "destaque-plano": {
      "ativa": true,
      "percentual": 50,
      "variantes": ["meio", "superior"],
      "descricao": "Qual plano leva o selo de mais escolhido"
    },
    "banner-promocao": {
      "ativa": false,
      "percentual": 100,
      "variantes": ["ligado", "desligado"],
      "descricao": "Faixa promocional no topo"
    }
  }
}
```

O campo `versao` serve para o painel detectar escrita concorrente e para invalidar o cache em memória do Worker.

Na implementação, `variantes[0]` é sempre a **variante padrão**, a que todos recebem com a flag desligada, e `variantes[1]` recebe `percentual`% do tráfego com a flag ligada. Por isso o `banner-promocao` declara `["desligado", "ligado"]` com percentual 100: ligada, todos veem a faixa; desligada, ninguém vê. A flag de troca de documento declara também o mapa `documentos`, do caminho pedido para o caminho alternativo. A semente completa está em [`worker/semente/flags.json`](worker/semente/flags.json).

### Métricas, no D1

```sql
CREATE TABLE exposicao (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  flag        TEXT    NOT NULL,
  variante    TEXT    NOT NULL,
  visitante   TEXT    NOT NULL,
  pais        TEXT,
  criado_em   INTEGER NOT NULL
);

CREATE TABLE conversao (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  flag        TEXT    NOT NULL,
  variante    TEXT    NOT NULL,
  visitante   TEXT    NOT NULL,
  plano       TEXT,
  criado_em   INTEGER NOT NULL
);

CREATE INDEX idx_exposicao_flag ON exposicao (flag, variante);
CREATE INDEX idx_conversao_flag ON conversao (flag, variante);
```

O identificador do visitante é um valor aleatório gerado pelo Worker, sem relação com pessoa identificável. Não há dado pessoal no projeto, e isso deve estar dito no painel.

---

## Sorteio determinístico e consistência

A regra que não pode ser quebrada: **a mesma pessoa vê sempre a mesma variante.** Alguém que recebe um preço e, ao recarregar, recebe outro, perde a confiança no produto — e o experimento perde a validade.

A consistência vem de duas coisas:

**Identificador estável.** Gerado na primeira visita e guardado em cookie com validade longa.

**Sorteio por hash, não por sorteio aleatório.** A variante é derivada de `hash(identificador + chave-da-flag)`, normalizada de 0 a 99. É determinístico: o mesmo par sempre produz o mesmo número, sem precisar guardar a atribuição em lugar nenhum.

Incluir a chave da flag no hash é detalhe importante: sem isso, quem cai na variante B de um experimento cairia na B de todos, e os experimentos ficariam correlacionados.

Mudar o percentual de um experimento em andamento reatribui parte das pessoas, o que contamina o resultado. O painel deve avisar quando isso for feito, e o documento registra a limitação: **a implementação correta disso exige atribuição persistida**, e está fora do escopo.

---

## Medição sem JavaScript

Conversão é medida sem uma linha de script no cliente.

O botão de cada plano aponta para `/assinar?plano=pro`. Essa rota passa pelo Worker, que lê o cookie, descobre quais variantes aquele visitante viu, grava a conversão no D1 e redireciona para a página de confirmação.

```
GET /assinar?plano=pro
   → Worker lê farol_id no cookie
   → recalcula as variantes com o mesmo hash
   → grava conversao(flag, variante, visitante, plano)
   → 302 para /obrigado
```

A escolha tem duas consequências boas. A medição funciona mesmo com JavaScript desativado ou bloqueado por extensão, o que corrige um viés conhecido de ferramentas de análise baseadas em script. E o site permanece sem nenhum JavaScript de rastreamento — o que, num projeto cujo tema é desempenho na borda, é coerente.

---

## Convenções de nomenclatura

| Elemento | Regra | Exemplo |
|---|---|---|
| Chave de flag | Português, minúsculas, hífen, sem acento | `destaque-plano` |
| Variante | Português, uma palavra | `meio`, `superior` |
| Pasta de código | Português, minúsculas, plural quando coleção | `componentes/`, `servicos/` |
| Arquivo de módulo | camelCase | `sorteio.ts`, `reescrita.ts` |
| Arquivo de componente | PascalCase | `CartaoPlano.tsx` |
| Variável e função | Português, camelCase | `variantesAtivas`, `sortearVariante` |
| Tipo e interface | PascalCase, sem prefixo | `Flag`, `ConfigFlags` |
| Constante de módulo | SCREAMING_SNAKE_CASE | `COOKIE_VISITANTE` |
| Booleano | Prefixo de estado | `estaAtiva`, `temCookie` |
| Tabela e coluna no D1 | snake_case, singular | `exposicao`, `criado_em` |
| Chave no KV | `<tipo>:<nome>` | `config:flags` |
| Atributo no HTML | `data-flag` e `data-variante` | `data-flag="banner-promocao"` |

Duas regras que resolvem a maioria das dúvidas:

**A chave da flag é contrato público.** Ela aparece no KV, no painel, no HTML do site e nas tabelas do D1. Renomear uma flag em uso quebra a ligação entre exposição e conversão já registradas, então o nome nasce definitivo.

**Marcação sempre por atributo de dado, nunca por classe de CSS.** O Worker encontra os pontos de reescrita por `data-flag`. Usar classe acoplaria a lógica de experimento à folha de estilo, e qualquer ajuste visual quebraria o experimento.

---

## Estrutura de pastas

O projeto vive em `front-end/edge (serverless-edge)/` no repositório da série. A estrutura real segue a planejada; os acréscimos estão marcados com `+`.

```
farol/
├── worker/
│   ├── src/
│   │   ├── indice.ts                 # entrada; rotas do Worker
│   │   ├── config.ts                 # leitura da configuração no KV, com cache
│   │   ├── sorteio.ts                # hash e atribuição de variante
│   │   ├── reescrita.ts              # manipuladores do HTMLRewriter
│   │   ├── metricas.ts               # gravação no D1
│   │   ├── admin.ts                  # API do painel, protegida por token
│   │   ├── origem.ts                 # + busca na origem (Pages)
│   │   ├── pagina.ts                 # + orquestra sorteio, documento, reescrita e exposição
│   │   ├── assinatura.ts             # + rota /assinar, que registra a conversão
│   │   ├── visitante.ts              # + cookie farol_id
│   │   └── tipos.ts
│   ├── test/sorteio.test.ts          # + testes do módulo puro de sorteio
│   ├── semente/flags.json            # + configuração inicial do KV
│   ├── migracoes/
│   │   └── 0001_cria_tabelas.sql
│   ├── .dev.vars.example             # + variáveis locais (o .dev.vars real é ignorado)
│   └── wrangler.jsonc
│
├── site/                             # Cadência, o SaaS fictício
│   ├── precos.html                   # variante padrão
│   ├── precos-anual.html             # variante de ciclo anual
│   ├── obrigado.html
│   ├── entrar.html                   # + destino do link "Entrar"
│   ├── comparacao/                   # + cópia com teste A/B no cliente (tarefa 21)
│   ├── fontes/                       # + fontes servidas pelo próprio site
│   └── estilos/
│       ├── fontes.css                # +
│       ├── tokens.css
│       └── precos.css
│
├── painel/                           # administração das flags
│   ├── src/
│   │   ├── paginas/
│   │   │   ├── Flags.tsx
│   │   │   ├── Experimento.tsx
│   │   │   └── Entrada.tsx           # + pedido do token
│   │   ├── componentes/
│   │   │   ├── LinhaFlag.tsx
│   │   │   ├── ControlePercentual.tsx
│   │   │   ├── SeloEstado.tsx
│   │   │   ├── TabelaResultado.tsx
│   │   │   ├── Interruptor.tsx       # +
│   │   │   └── DesligamentoEmergencia.tsx  # +
│   │   ├── ganchos/                  # + estado da configuração e rota por hash
│   │   ├── servicos/                 # + cliente da API e regras de exibição
│   │   └── estilos/
│   └── vite.config.ts
│
└── README.md
```

A separação em três pastas reflete três ciclos de vida distintos: o site muda quando o produto muda, o Worker quando a lógica de experimento muda, o painel quando a operação precisa de outra ferramenta. **Nenhum deles precisa ser publicado junto com os outros.**

---

## Direção visual

São **duas superfícies com caráter diferente**, e tratá-las igual seria erro. Uma é marketing, a outra é ferramenta de trabalho. O que compartilham é a base de tokens.

### Base comum

| Token | Valor | Uso |
|---|---|---|
| `--fundo` | `#FAFAFA` | plano de fundo |
| `--superficie` | `#FFFFFF` | cartões e painéis |
| `--borda` | `#E4E6EA` | divisórias de um pixel |
| `--texto` | `#16181D` | texto principal |
| `--texto-suave` | `#6B7280` | secundário e rótulos |
| `--acao` | `#0F766E` | ação principal e foco de teclado |

Cores de estado, exclusivas do painel, cada uma com um significado único:

| Token | Valor | Significa |
|---|---|---|
| `--ativa` | `#16A34A` | flag ligada |
| `--experimento` | `#D97706` | em experimento, com tráfego dividido |
| `--inativa` | `#9CA3AF` | desligada |
| `--risco` | `#DC2626` | ação destrutiva e desligamento de emergência |

Fundo claro e neutro, cartões separados por **borda de um pixel, sem sombra e sem canto arredondado exagerado**. É o acabamento de ferramenta profissional: sóbrio, denso e sem efeito decorativo.

### Tipografia

- **Plus Jakarta Sans** para tudo, pesos 400, 500, 600 e 700. Números com `font-variant-numeric: tabular-nums`, porque o painel é cheio de percentuais e taxas que precisam alinhar em coluna.
- **JetBrains Mono** exclusivamente para **chaves de flag e identificadores** — `destaque-plano`, `farol_id`. Monoespaçada aqui não é estilo: é sinalização de que aquilo é um identificador literal, que se copia e cola.

### O site: página de preços

Caráter de marketing. Respiro generoso, tipografia grande, uma linha de três planos com o do meio podendo ganhar destaque conforme a variante.

```
┌────────────────────────────────────────────────────────────┐
│  Cadência                                     Entrar       │
├────────────────────────────────────────────────────────────┤
│                                                            │
│            Planos que acompanham seu time                  │
│         Cobrança por pessoa. Cancele quando quiser.        │
│                                                            │
│                  ( Mensal )  ( Anual −20% )                │
│                                                            │
│   ┌───────────┐   ┌───────────┐   ┌───────────┐            │
│   │  Essencial│   │    Time   │   │  Empresa  │            │
│   │           │   │ ▸ mais    │   │           │            │
│   │   R$ 29   │   │  escolhido│   │   R$ 119  │            │
│   │           │   │   R$ 59   │   │           │            │
│   │ [ Começar]│   │ [ Começar]│   │ [ Falar  ]│            │
│   └───────────┘   └───────────┘   └───────────┘            │
└────────────────────────────────────────────────────────────┘
```

O selo de destaque e o texto do botão são os pontos reescritos pelo Worker, marcados com `data-flag` no HTML.

### O painel: ferramenta

Caráter oposto. Densidade alta, listagem antes de detalhe, estado legível num relance.

```
┌──────────────────────────────────────────────────────────────┐
│  Farol                                        Ambiente: prod │
├──────────────────────────────────────────────────────────────┤
│  Flag                  Estado         Tráfego    Exposições  │
│  ──────────────────────────────────────────────────────────  │
│  destaque-plano        ● experimento   50 / 50       12.482  │
│  ciclo-padrao          ● experimento   30 / 70        7.109  │
│  cta-texto             ● ativa           100%        18.330  │
│  banner-promocao       ○ desligada          —             0  │
└──────────────────────────────────────────────────────────────┘
```

Na tela de um experimento, a tabela de resultado traz exposições, conversões e taxa por variante, com a diferença entre elas em destaque. **Sem declarar vencedor:** com o volume de um projeto acadêmico, afirmar significância estatística seria desonesto. A tela mostra os números e diz que a amostra é pequena.

O desligamento de emergência fica visualmente separado dos demais controles, em `--risco`, e pede confirmação. É a ação que se usa sob pressão, e precisa ser achada sem procurar.

### Movimento

Um só: ao alterar o estado de uma flag, a linha correspondente confirma com uma transição breve de fundo. Confirmação de ação tem função; o resto fica parado. `prefers-reduced-motion` desliga.

---

## Padrões de código

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Uma língua por identificador.

**Funções e módulos**

- Uma responsabilidade cada. Se o nome precisa de "e", são duas.
- Retorno antecipado em vez de aninhar condições.
- `sorteio.ts` é função pura: mesma entrada, mesma saída, sem acesso a rede nem a armazenamento. É o módulo mais fácil de testar e o mais crítico do projeto.

**Dentro do Worker**

- Orçamento de CPU é restrição real: nada de laço sobre coleção grande nem de análise de documento inteiro em memória. Reescrita sempre em fluxo.
- Toda escrita de métrica vai em `waitUntil`, nunca no caminho da resposta.
- Falha ao ler a configuração **não derruba a página**: cai para a variante padrão e registra o erro. Um experimento que quebra o site é pior que nenhum experimento.
- Nenhuma regra de negócio do produto dentro do Worker. Ele decide variante e reescreve; não sabe o que é um plano.

**Comentários**

- Explicam **por que**, nunca **o que**.
- Decisão de arquitetura merece comentário; operação óbvia, não.
- Nada de código comentado no repositório.

**Antes de cada commit**

- Verificação de tipos e lint sem erro.
- `wrangler dev` sobe e as rotas respondem.
- Nenhum token ou segredo em arquivo versionado.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída**, com o projeto funcionando antes e depois dele.

### Formato

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

Escopos: `worker`, `site`, `painel`, `dados`, `infra`, `docs`.

| Tipo | Quando |
|---|---|
| `feat` | funcionalidade visível |
| `fix` | correção de comportamento |
| `refactor` | muda estrutura sem mudar comportamento |
| `style` | formatação e CSS |
| `docs` | README e comentários |
| `chore` | configuração, dependências |
| `perf` | melhoria de desempenho medida |
| `test` | testes |

Aceitáveis:

```
feat(worker): sorteia variante por hash do identificador do visitante
feat(worker): remove bloco do html quando a flag esta desligada
fix(dados): grava exposicao no d1 em vez do kv por limite de escrita
feat(painel): adiciona desligamento de emergencia com confirmacao
perf(worker): move gravacao de metrica para fora do caminho da resposta
```

Recusados:

```
ajustes                        → não diz nada
feat: worker e painel          → não é atômico
WIP                            → não vai para o repositório
fix: corrigido bug             → qual bug, e por quê
```

### Regras do histórico

- Mensagem em português, sem acento, no imperativo: "adiciona", não "adicionado".
- Assunto sem ponto final e sem maiúscula depois do tipo.
- Corpo quando a decisão não for óbvia: explique o motivo e a alternativa descartada.
- Nenhum rodapé gerado automaticamente por ferramenta; se o editor inserir, remova antes de commitar.
- Nenhum commit que adicione token ou segredo, nem para testar.

---

## Plano de tarefas

Cada linha é um commit. A ordem garante algo demonstrável desde cedo.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Worker inicial com Wrangler e rota de saúde | `chore(worker): inicializa worker com wrangler` |
| 2 | Página de preços estática do SaaS fictício | `feat(site): adiciona pagina de precos da cadencia` |
| 3 | Worker encaminha a origem sem alterar nada | `feat(worker): encaminha requisicoes para a origem` |
| 4 | Namespace no KV e leitura da configuração | `feat(worker): le configuracao das flags no kv` |
| 5 | Identificador do visitante em cookie | `feat(worker): gera identificador estavel do visitante` |
| 6 | Sorteio determinístico por hash | `feat(worker): sorteia variante por hash do identificador` |
| 7 | Reescrita de atributo: `destaque-plano` | `feat(worker): aplica variante de destaque de plano` |
| 8 | Substituição de texto: `cta-texto` | `feat(worker): aplica variante de texto do botao` |
| 9 | Remoção de bloco: `banner-promocao` | `feat(worker): remove bloco quando a flag esta desligada` |
| 10 | Troca de documento: `ciclo-padrao` | `feat(worker): entrega documento alternativo por variante` |
| 11 | Banco no D1 e migração das tabelas | `feat(dados): cria tabelas de exposicao e conversao` |
| 12 | Registro de exposição fora do caminho da resposta | `feat(worker): registra exposicao com waituntil` |
| 13 | Rota de conversão com redirecionamento | `feat(worker): registra conversao na rota de assinatura` |
| 14 | Tolerância a falha na leitura da configuração | `fix(worker): cai para variante padrao quando o kv falha` |
| 15 | API de administração protegida por token | `feat(worker): adiciona api de administracao com token` |
| 16 | Painel: listagem e alternância de flags | `feat(painel): adiciona listagem e alternancia de flags` |
| 17 | Painel: controle de percentual | `feat(painel): adiciona controle de percentual por flag` |
| 18 | Painel: tabela de resultado por variante | `feat(painel): exibe exposicoes e conversoes por variante` |
| 19 | Painel: desligamento de emergência | `feat(painel): adiciona desligamento de emergencia` |
| 20 | Acessibilidade nas duas superfícies | `fix(a11y): corrige foco, contraste e rotulos` |
| 21 | Medição contra teste A/B no cliente | `docs(readme): registra comparacao entre borda e cliente` |

A tarefa 21 é a conclusão do trabalho, e a seção seguinte explica como executá-la.

---

## Como executar

Requer Node 20 ou superior. São três processos, cada um num terminal:

```bash
cd "front-end/edge (serverless-edge)/worker"
npm install
cp .dev.vars.example .dev.vars      # origem local, origem do painel e token local
npm run migrar                      # cria as tabelas no D1 local
npm run semente                     # grava config:flags no KV local

npm run site                        # terminal 1: site da Cadência em http://localhost:8788
npm run dev                         # terminal 2: Worker em http://localhost:8787, com KV e D1 locais
```

```bash
cd "front-end/edge (serverless-edge)/painel"
npm install
npm run dev                         # terminal 3: painel em http://localhost:5173
```

O site deve ser aberto **pelo Worker**, em `http://localhost:8787/precos`. Aberto direto na porta 8788, ele aparece sem nenhuma reescrita, exatamente como foi publicado. O painel pede o token definido em `TOKEN_ADMIN` no `.dev.vars` e fala com o Worker por um proxy do Vite.

Verificações antes de cada commit:

```bash
cd worker && npm run typecheck && npm run lint && npm test
cd ../painel && npm run typecheck && npm run lint && npm run build
```

Para criar os recursos reais na conta da Cloudflare, uma única vez:

```bash
npx wrangler kv namespace create CONFIG
npx wrangler d1 create farol
# copie os identificadores devolvidos para wrangler.jsonc
```

---

## Deploy

```bash
cd worker
npx wrangler d1 migrations apply farol --remote
npx wrangler kv key put --binding=CONFIG config:flags --path=./semente/flags.json --remote
npx wrangler secret put TOKEN_ADMIN
npm run deploy                      # Worker
npm run deploy:site                 # site, projeto Pages "cadencia"

cd ../painel
VITE_API_URL=https://<endereco-do-worker> npm run deploy   # painel, projeto Pages "farol-painel"
```

`ORIGEM_URL` (onde o Worker busca o site) e `ORIGEM_PAINEL` (de onde o navegador pode chamar a API) ficam em `vars`, no `wrangler.jsonc`.

O site e o painel vão para o Cloudflare Pages; o Worker é publicado separadamente e configurado para interceptar as rotas do site.

Três pontos de configuração:

- O token de administração entra como **segredo**, com `wrangler secret put`, nunca no arquivo de configuração versionado.
- A rota do Worker precisa cobrir as páginas a serem reescritas, e **não** pode cobrir os arquivos estáticos — interceptar CSS e imagem desperdiça invocação sem motivo.
- A publicação do Worker é independente da do site. Mudar um texto da página de preços não republica o Worker, e vice-versa.

---

## Como comprovar a arquitetura

Roteiro para a defesa.

**Que as flags funcionam**

1. No painel, desligue `banner-promocao`. Recarregue o site e veja o código-fonte: **o bloco não está no HTML**. Não está escondido — não chegou.
2. Ponha `cta-texto` em 50% e abra o site em janelas anônimas diferentes. As duas variantes aparecem.
3. Recarregue a mesma janela dez vezes: a variante não muda. É o sorteio determinístico funcionando.
4. Desligue uma flag e recarregue: a mudança vale na hora, **sem nenhum deploy**.

**Que a decisão acontece na borda**

5. Abra a aba Rede: há uma única requisição de documento. Nenhuma chamada a serviço de flags, nenhum script de experimento.
6. Veja o código-fonte: a variante já está no HTML entregue.
7. Desative o JavaScript e recarregue. Os experimentos continuam funcionando, e a conversão continua sendo registrada.

**A medição que conclui o trabalho**

8. Implemente a mesma troca de variante por JavaScript no cliente, numa cópia da página.
9. Grave as duas com captura de quadros no painel de desempenho, em rede lenta.
10. Compare três coisas: **a piscada** visível na versão em cliente, o **deslocamento de layout** medido, e o **instante em que a variante final aparece**.

A diferença entre as duas colunas dessa tabela é o argumento inteiro desta arquitetura, medido em vez de afirmado.

---

## Decisões de implementação

Pontos que a especificação deixava em aberto e como foram resolvidos.

**O HTML declara o que muda; o Worker só obedece.** Para não haver regra de produto no Worker, cada ponto de reescrita carrega a própria instrução em atributos de dado:

| Técnica | Marcação | O que o Worker faz |
|---|---|---|
| Atributo | `data-flag="destaque-plano"` | grava `data-variante="<variante>"`; o CSS já prevê as duas aparências |
| Texto | `data-flag="cta-texto" data-texto-testar="Testar 14 dias grátis"` | troca o conteúdo pelo valor de `data-texto-<variante>`, quando existe |
| Remoção | `data-flag="banner-promocao" data-exibir-em="ligado"` | remove o elemento se a variante não for `ligado` |
| Documento | `documentos: { "/precos": "/precos-anual" }` na configuração | busca o caminho alternativo na origem, no mesmo endereço |

**A remoção falha fechada.** Se a configuração não puder ser lida, os blocos condicionais saem do HTML. O interruptor de emergência precisa valer justamente quando algo deu errado.

**A escolha explícita vence o sorteio.** `?<flag>=<variante>` força uma variante conhecida. É assim que o seletor "Mensal / Anual" funciona sem desfazer o experimento `ciclo-padrao`, e serve também para conferir uma variante à mão. Variantes forçadas não contam como exposição, porque não vieram do sorteio.

**Exposição é o que chegou ao navegador.** O Worker só registra as flags cujos elementos o `HTMLRewriter` de fato encontrou na página, ou cuja troca de documento foi decidida. A gravação espera o fim do fluxo e roda em `waitUntil`.

**A taxa é por visitante, não por visualização.** No painel, taxa = visitantes distintos que converteram depois de ver a variante ÷ visitantes distintos expostos. Recarregar a página não infla nenhum dos lados.

**Cache em memória de 5 segundos.** Cada isolate guarda a configuração por 5 s, e o isolate que recebe a escrita do painel se atualiza na hora. Em produção, o KV leva até cerca de 60 s para propagar a escrita às demais localidades: esse é o "na próxima requisição" real longe de onde a escrita aconteceu.

**Concorrência otimista.** Toda alteração envia a `versao` lida; se outra pessoa salvou antes, a API responde 409 com o estado atual. O desligamento de emergência é a exceção: ignora a versão, porque não pode falhar sob pressão.

**A resposta é privada.** O HTML reescrito sai com `Cache-Control: private, no-store`, para que nenhum cache compartilhado entregue a variante de uma pessoa a outra.

---

## Comparação entre borda e cliente

A cópia de controle está em [`site/comparacao/precos-cliente.html`](site/comparacao/precos-cliente.html). É a mesma página, com as mesmas variantes (`superior`, `testar`, faixa ligada), mas decididas por um script que consulta um "serviço de flags" (`flags.json`) e altera o DOM, como fazem as ferramentas de teste A/B no cliente. A versão na borda foi aberta com as mesmas variantes, forçadas por parâmetro.

### Medição local

Mediana de 15 carregamentos de cada versão, no Chrome, com viewport de 1440 px e rede local **sem limitação**. Tempos em ms desde o início da navegação.

| | Borda | Cliente |
|---|---:|---:|
| HTML completo recebido | 27 | 25 |
| Variante final presente no documento | **27** (já vem no HTML) | **69** (depois do script e da consulta) |
| Variante no primeiro DOM construído | `superior` | `meio`, a original |
| Requisições além do documento e dos estilos | 0 | 2 (`experimento-cliente.js`, `flags.json`) |
| Deslocamento dos planos causado pela troca | 0 px | 47 px para baixo (a faixa entra depois) |

Mesmo sem latência de rede, a versão no cliente leva cerca de 2,5 vezes mais para chegar à variante final, monta primeiro a variante errada e empurra o conteúdo quando a faixa entra. Em rede real, cada requisição extra acrescenta uma ida e volta, e a distância entre as colunas cresce na mesma proporção. Na borda, a distância continua zero: a decisão já está no HTML.

### Pintura e deslocamento, em rede local

Mediana de 12 carregamentos de cada versão, no Chrome, com viewport de 1440 px e rede local sem limitação. Tempos em ms.

| | Borda | Cliente |
|---|---:|---:|
| Primeira pintura com conteúdo | 68 | 72 |
| Variante final na tela | 68, a própria primeira pintura | 78 |
| Piscada (variante original pintada antes da troca) | 0 | 7 |
| CLS | 0 | 0,028 |

Sem latência, a piscada do cliente dura poucos milissegundos, mas já existe e já desloca o layout. O CLS de 0,028 vem quase todo da faixa promocional inserida depois da pintura. Na borda, os dois valores são zero em todos os carregamentos. A distância cresce com a rede: em conexão lenta, a piscada passa a durar o tempo de baixar o script e consultar o serviço de flags.

### O que ainda falta medir

Ainda não houve medição com a rede limitada, que exige o DevTools. Para fechar a tabela, como pede o roteiro:

1. Abra `http://localhost:8787/precos?destaque-plano=superior&cta-texto=testar&banner-promocao=ligado&ciclo-padrao=mensal` e `http://localhost:8787/comparacao/precos-cliente`.
2. No painel Desempenho do DevTools, com rede "Slow 4G" e capturas de tela ligadas, grave o carregamento de cada uma.
3. Anote a primeira pintura com conteúdo, o quadro em que a variante final aparece e o CLS.

| Em rede lenta | Borda | Cliente |
|---|---:|---:|
| Primeira pintura com conteúdo | a medir | a medir |
| Variante final visível | a medir | a medir |
| Piscada (variante original visível antes da troca) | não há, por construção | a medir |
| CLS | a medir | a medir |

---

## Vantagens e custos

**O que se ganha**

- **Sem servidor para operar.** Nada a provisionar, escalar ou atualizar.
- **Sem latência adicional.** O código já está perto de quem pede, no mundo todo.
- **Partida a frio desprezível**, por conta do modelo de isolates, diferente do modelo tradicional de funções.
- **Publicar deixa de ser liberar.** Lançamento gradual e desligamento imediato sem deploy.
- **Sem piscada e sem script**, porque a decisão acontece antes de o HTML sair.
- **Custo zero neste porte**, e proporcional ao uso depois.

**O que se paga**

- **Os limites da plataforma mandam.** CPU por invocação, cota de escrita por armazenamento, tamanho do pacote. Decisões de arquitetura nascem desses números.
- **Não é Node.** APIs da plataforma são as da Web; boa parte do ecossistema não roda sem adaptação.
- **Depuração distribuída.** O código executa em centenas de localidades, e reproduzir um caso específico é mais difícil do que num servidor único.
- **Dependência de fornecedor.** `HTMLRewriter`, KV e D1 não têm equivalente direto fora da plataforma; migrar significaria reescrever.
- **Dívida de flags.** Sem rotina de limpeza, o código acumula condicionais mortas. É custo de processo, não de tecnologia, e aparece depois.

---

## Escopo

**Dentro**

- Worker com sorteio determinístico, reescrita em quatro técnicas e tolerância a falha
- Configuração em KV, com cache em memória por versão
- Exposição e conversão em D1, gravadas fora do caminho da resposta
- Site estático da Cadência, com os pontos de reescrita marcados
- Painel com listagem, alternância, percentual, resultado e desligamento de emergência
- Medição comparativa contra teste A/B no cliente

**Fora**

- Autenticação de usuários; o painel é protegido apenas por token
- Segmentação por atributo de pessoa, como região ou plano contratado
- Significância estatística e decisão automática de vencedor
- Atribuição persistida, que permitiria mudar percentual sem contaminar o experimento
- Múltiplos ambientes

**Evoluções possíveis**

- Persistir a atribuição para permitir alterar percentual com segurança
- Segmentar por país, usando o dado de geografia que a plataforma já entrega na requisição
- Publicar o mesmo Worker em outra plataforma de funções e comparar partida a frio e latência a partir do Brasil

---

## Critérios de pronto

- [x] Flag desligada remove o bloco do HTML entregue, verificável no código-fonte
- [x] A mesma pessoa recebe sempre a mesma variante, em dez recarregamentos
- [x] Pessoas diferentes recebem variantes diferentes na proporção configurada
- [x] Alterar uma flag no painel vale na próxima requisição, sem deploy
- [x] Nenhuma requisição extra e nenhum script de experimento na aba Rede
- [x] Os experimentos funcionam com o JavaScript desativado
- [x] Conversão registrada com a variante correta do visitante
- [x] Falha na leitura do KV entrega a variante padrão, sem derrubar a página
- [x] Gravação de métrica fora do caminho da resposta
- [ ] Token de administração como segredo, ausente do repositório em todo o histórico — o repositório só tem o valor local de exemplo; o `wrangler secret put` entra no deploy
- [ ] Worker e site publicados de forma independente — os scripts de publicação são separados; o deploy na conta ainda não foi feito
- [x] Layout íntegro em 360 px, 768 px e 1440 px nas duas superfícies
- [x] Navegação por teclado completa, foco sempre visível
- [ ] Comparação contra teste no cliente medida e registrada no README — medições em rede local registradas, inclusive piscada e CLS; falta repetir em rede lenta
- [x] Um commit por tarefa, no padrão definido

---

## Licença e créditos

Código sob licença MIT.

**Cadência** é um produto fictício, criado para servir de objeto aos experimentos. Qualquer semelhança com empresa existente é coincidência. Tipografia Plus Jakarta Sans e JetBrains Mono, sob SIL Open Font License. Projeto acadêmico.
