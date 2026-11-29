# Mirante

Painel diário composto por três módulos independentes, cada um desenvolvido, construído e publicado por conta própria.

O objetivo do projeto não é o painel: é demonstrar, em código executável, a **arquitetura de micro front-ends** — aquela em que a tela que o usuário vê é a composição de aplicações que não compartilham repositório de build, nem framework, nem linguagem, nem ciclo de publicação.

É o quinto de uma série. Os quatro anteriores discutem *onde* e *quando* o HTML é produzido. Este muda o eixo da pergunta: **quem produz cada parte dele**.

---

## Sumário

- [Autoria e política do repositório](#autoria-e-política-do-repositório)
- [O ponto principal da arquitetura](#o-ponto-principal-da-arquitetura)
- [As três fatias verticais](#as-três-fatias-verticais)
- [Composição](#composição)
- [Mecanismo de integração](#mecanismo-de-integração)
- [O contrato entre as partes](#o-contrato-entre-as-partes)
- [Comunicação entre módulos](#comunicação-entre-módulos)
- [Monorepo e nomenclatura de pastas](#monorepo-e-nomenclatura-de-pastas)
- [Estrutura de pastas](#estrutura-de-pastas)
- [APIs por fatia](#apis-por-fatia)
- [Direção visual](#direção-visual)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Publicação independente](#publicação-independente)
- [Como comprovar que são micro front-ends](#como-comprovar-que-são-micro-front-ends)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Autoria e política do repositório

Este projeto é de autoria individual. O código precisa ser compreendido e defendido por quem assina o repositório — cada decisão registrada aqui deve ser explicável oralmente, sem consulta.

Regras que valem para todo o histórico:

- **Nenhuma coautoria de ferramenta de IA.** Commits não levam `Co-Authored-By` de assistente, nem rodapé de geração automática, nem menção a assistente em mensagem de commit, descrição de pull request, comentário de código ou documentação.
- **Nenhum crédito de ferramenta em metadados.** Se o editor ou alguma extensão inserir rodapé automático, remova antes de commitar. Confira com `git log --format='%B' -n 10` depois dos primeiros commits.
- **Nada entra sem ser entendido.** Trecho que você não saberia reescrever ou justificar não entra no repositório.
- **O README acompanha o código.** Divergência entre documento e implementação é defeito.

---

## O ponto principal da arquitetura

Se houver uma frase a defender na apresentação, é esta:

> **Micro front-ends existem para resolver um problema organizacional, não um problema técnico.** A independência de publicação é o objetivo; a independência de framework é consequência.

Tudo o mais decorre daí. Vale desdobrar, porque é o que separa um projeto que entendeu a arquitetura de um que só carregou três aplicações na mesma página.

**O que a arquitetura entrega**

Cada time publica quando quiser, sem esperar os outros e sem coordenar janela de deploy. Cada time escolhe a tecnologia que domina. Um módulo com defeito degrada só a si mesmo. Um sistema legado pode ser substituído por partes, sem reescrita total — que é o benefício que o material da disciplina destaca em primeiro lugar.

**O que a arquitetura exige em troca**

As regras que o material enumera não são recomendação, são condição de existência:

- Baixo ou nenhum acoplamento entre módulos.
- Alta coesão dentro de cada módulo.
- Nenhum módulo assume responsabilidade de outro.
- Nenhum módulo interfere nem é interferido por outro.
- Base de código independente.
- Pipeline de build, teste e publicação separada e independente.

Quebrar qualquer uma dessas devolve você a um monólito distribuído: todo o custo da arquitetura, nenhum dos benefícios. É o resultado mais comum de projetos que adotam micro front-ends sem necessidade.

**O custo que este projeto não esconde**

O material diz, e é verdade: a arquitetura adiciona complexidade. Este repositório sustenta sete aplicações onde uma bastaria. Se o produto fosse mantido por uma pessoa só — e ele é —, a decisão correta no mundo real seria um monólito. O projeto existe para demonstrar a arquitetura e medir seu custo, e o README registra isso em vez de fingir o contrário. **Saber quando não usar é parte da competência que o trabalho avalia.**

---

## As três fatias verticais

Micro front-ends se justificam quando o time é dono do produto de ponta a ponta. Por isso cada módulo aqui não é só uma interface: é uma **fatia vertical**, com front-end, serviço próprio e fonte de dados própria.

| Fatia | Front-end | Serviço | Linguagem do serviço | Fonte de dados |
|---|---|---|---|---|
| **Acervo** | Vue 3 | Laravel | PHP | Art Institute of Chicago |
| **Sismos** | React 19 | Express 5 | TypeScript | USGS |
| **Clima** | Angular 22 | FastAPI | Python | Open-Meteo |

Três front-ends, três serviços, três linguagens, três APIs, três pipelines. Nenhuma fatia importa código de outra.

### Por que cada escolha

As combinações não são aleatórias. Cada uma tem uma razão que sustenta pergunta de banca.

**Acervo em Vue com Laravel.** A API do Art Institute **não libera CORS**: uma requisição feita do navegador falha. Esse módulo, portanto, não tem alternativa a um serviço próprio na frente — o Laravel existe por necessidade técnica verificável, não por preferência. No front, o Vue cobre o caso de uso que o material aponta para ele: componente pequeno e autocontido.

**Sismos em React com Express.** O serviço agrega, filtra por magnitude e cacheia o feed do USGS antes de entregar, reduzindo o que o navegador precisa processar. O React responde pelo módulo com mais dados em tela, que é onde o material o posiciona.

**Clima em Angular com FastAPI.** O Angular traz roteamento, injeção de dependência e RxJS de fábrica, úteis num módulo que atualiza em intervalo. O FastAPI converte unidades e traduz os códigos de condição do tempo para português — trabalho de apresentação que não pertence ao navegador.

Note que a API do Clima **permite** chamada direta do navegador. O serviço existe por outra razão, e isso é dito no documento de propósito: a decisão de ter ou não um serviço é tomada por fatia, com justificativa própria. Arquitetura aplicada por igual a tudo é dogma, não arquitetura.

---

## Composição

```
                        ┌─────────────────────────────────┐
                        │            CASCA                │
                        │  layout, rotas, barra, tokens   │
                        │  não conhece regra de negócio   │
                        └───────────────┬─────────────────┘
                                        │ carrega em tempo de execução
             ┌──────────────────────────┼──────────────────────────┐
             ▼                          ▼                          ▼
   ┌───────────────────┐      ┌───────────────────┐      ┌───────────────────┐
   │  ACERVO (Vue)     │      │  SISMOS (React)   │      │  CLIMA (Angular)  │
   │  bundle próprio   │      │  bundle próprio   │      │  bundle próprio   │
   └─────────┬─────────┘      └─────────┬─────────┘      └─────────┬─────────┘
             │                          │                          │
             ▼                          ▼                          ▼
   ┌───────────────────┐      ┌───────────────────┐      ┌───────────────────┐
   │  Laravel (PHP)    │      │  Express (TS)     │      │  FastAPI (Python) │
   └─────────┬─────────┘      └─────────┬─────────┘      └─────────┬─────────┘
             │                          │                          │
             ▼                          ▼                          ▼
      api.artic.edu            earthquake.usgs.gov        api.open-meteo.com
```

Leia o diagrama na vertical: cada coluna é um time, de cima a baixo. **Nenhuma seta atravessa na horizontal.** A ausência de seta lateral é o desenho da arquitetura.

A casca é deliberadamente burra. Ela conhece layout, rotas, a barra superior e os tokens visuais. Não conhece sismo, obra nem temperatura. Se a casca precisar saber o que um módulo faz, o acoplamento voltou.

---

## Mecanismo de integração

O material lista quatro formas de implementação. Vale conhecer as quatro e justificar a escolhida — é pergunta provável na apresentação.

| Forma | Como funciona | Por que não foi escolhida aqui |
|---|---|---|
| **Tempo de build** | Cada módulo é publicado como pacote npm e declarado nas dependências da casca | Mata a independência de publicação: atualizar um módulo exige rebuildar a casca. É a forma que mais se parece com monólito |
| **Funções JavaScript** | Cada bundle registra uma função de entrada no `window`; a casca chama a função da rota atual | **Escolhida.** É o modelo do single-spa |
| **Web components** | Cada módulo vira uma tag customizada | Boa alternativa e genuinamente agnóstica, mas o Angular exige configuração adicional e o ganho sobre a anterior é pequeno neste escopo |
| **iframes** | Cada módulo roda isolado em seu próprio documento | Isolamento máximo, integração mínima: estilos não se compartilham, altura é problema, e a comunicação depende de proxy de mensagens |

A escolha é **single-spa**, que implementa a forma por funções JavaScript e existe exatamente para orquestrar frameworks diferentes na mesma página. Adaptadores oficiais cobrem os três: `single-spa-react`, `single-spa-vue` e `single-spa-angular`.

Cada módulo expõe três funções de ciclo de vida — `bootstrap`, `mount`, `unmount` — e nada mais. Esse é o contrato inteiro.

---

## O contrato entre as partes

Micro front-ends vivem ou morrem pela disciplina sobre o que é compartilhado. A regra deste projeto:

**É compartilhado**

- Os tokens visuais, publicados como pacote no monorepo. São variáveis CSS, não componentes.
- O contrato de eventos, descrito em um arquivo de tipos.
- As funções de ciclo de vida que o single-spa exige.

**Não é compartilhado, em nenhuma hipótese**

- Estado da aplicação. Não há store global.
- Biblioteca de componentes. Três frameworks, três implementações do mesmo botão — e isso é aceito.
- Cliente HTTP, utilitários, formatação de data. Cada fatia tem os seus.
- Dependências em versão travada entre módulos.

A duplicação é consciente. Compartilhar código entre micro front-ends recria o acoplamento que a arquitetura existe para eliminar: se mudar o botão compartilhado obriga a republicar os três módulos, os três deixaram de ser independentes. **Um pouco de código repetido é mais barato que um deploy acoplado** — e saber defender isso é o teste de que a arquitetura foi entendida.

Tokens visuais são a exceção justificada: são valores, não comportamento, e mudam raramente.

---

## Comunicação entre módulos

Nenhum módulo chama outro diretamente. A comunicação, quando necessária, passa por um **barramento de eventos** publicado pela casca, usando eventos customizados do próprio navegador.

```
Módulo A ──▶ despacha evento no window ──▶ Módulo B escuta (se quiser)
```

Três regras:

1. Quem despacha não sabe quem escuta, nem se alguém escuta.
2. Evento carrega dado serializável, nunca função nem referência de objeto.
3. Módulo que deixa de escutar um evento não quebra quem despacha.

Exemplo neste projeto: a fatia Clima despacha a localidade escolhida pelo usuário; a fatia Sismos pode usá-la para centralizar seu mapa. Se o módulo Clima for removido do painel, o de Sismos continua funcionando com o padrão. **Essa é a prova de desacoplamento** e deve ser demonstrada ao vivo.

---

## Monorepo e nomenclatura de pastas

O projeto usa **um repositório para múltiplos pacotes**, que é a definição de monorepo no material: cada pacote representa um projeto, com isolamento de código, possibilidade de dependência entre pacotes e versionamento próprio.

Há uma tensão aparente aqui, e é bom antecipá-la: monorepo não contradiz independência. O que precisa ser independente é o **pipeline de build e publicação**, não a localização do código. Cada aplicação constrói e publica sozinha; estarem na mesma pasta apenas facilita rodar tudo localmente e compartilhar configuração de ferramenta.

### Regras de nomenclatura

| Elemento | Regra | Exemplo |
|---|---|---|
| Pasta de aplicação | `<dominio>-front` ou `<dominio>-servico`, minúsculas, sem acento | `acervo-front`, `acervo-servico` |
| Pasta de pacote compartilhado | Substantivo no plural, minúsculas | `pacotes/tokens`, `pacotes/contratos` |
| Nome do pacote npm | `@mirante/<nome-da-pasta>` | `@mirante/acervo-front` |
| Porta de desenvolvimento | Faixa fixa por fatia, documentada | Acervo 4101/4201, Sismos 4102/4202, Clima 4103/4203 |
| Arquivo de componente | Convenção do framework da fatia | `CardObra.vue`, `ListaSismos.tsx`, `clima-painel.component.ts` |
| Variável e função | Português, camelCase | `obrasDoDia`, `buscarPrevisao` |
| Evento do barramento | `mirante:<dominio>:<fato>`, passado | `mirante:clima:localidade-alterada` |
| Branch | `<fatia>/<assunto-curto>` | `sismos/filtro-magnitude` |
| Escopo do commit | Nome da fatia ou `casca`, `tokens`, `infra` | `feat(acervo): ...` |

Duas regras que resolvem quase toda dúvida:

**O nome da pasta diz o domínio antes de dizer a tecnologia.** É `acervo-front`, não `vue-app`. Se o time trocar Vue por outra coisa, o nome continua certo — e o nome refletir a tecnologia é o primeiro sintoma de uma arquitetura organizada pelo eixo errado.

**O prefixo de domínio é o mesmo em toda a pilha.** `acervo-front`, `acervo-servico`, escopo de commit `acervo`, eventos `mirante:acervo:*`, branch `acervo/*`. Dá para rastrear uma fatia inteira por uma palavra, no código e no histórico.

---

## Estrutura de pastas

```
mirante/
├── apps/
│   ├── casca/                       # single-spa: layout, rotas, barra, registro dos módulos
│   │   ├── src/
│   │   │   ├── indice.ts            # registra as aplicações
│   │   │   ├── barramento.ts        # eventos entre módulos
│   │   │   └── layout/
│   │   └── package.json
│   │
│   ├── acervo-front/                # Vue 3 + Vite
│   ├── acervo-servico/              # Laravel — proxy e cache da API do Art Institute
│   │
│   ├── sismos-front/                # React 19 + Vite
│   ├── sismos-servico/              # Express 5 + TypeScript — agrega e filtra o feed do USGS
│   │
│   ├── clima-front/                 # Angular 22
│   └── clima-servico/               # FastAPI — converte unidades e traduz condições
│
├── pacotes/
│   ├── tokens/                      # variáveis CSS compartilhadas — único código comum
│   └── contratos/                   # tipos dos eventos do barramento
│
├── infra/
│   ├── docker-compose.yml
│   └── nginx.conf                   # serve a casca e encaminha /api/<fatia>
│
├── .github/workflows/
│   ├── acervo.yml                   # dispara só quando apps/acervo-* muda
│   ├── sismos.yml
│   ├── clima.yml
│   └── casca.yml
│
└── README.md
```

Repare nas quatro esteiras separadas, cada uma disparada por mudança em sua própria pasta. **É aqui que a independência de publicação deixa de ser discurso e vira arquivo.** Se houvesse uma esteira só construindo tudo, o projeto seria um monólito com pastas bonitas.

---

## APIs por fatia

Todas públicas e sem autenticação. As três foram verificadas.

### Acervo — Art Institute of Chicago

```
GET https://api.artic.edu/api/v1/artworks/search
GET https://api.artic.edu/api/v1/artworks/{id}
```

Imagens em `https://www.artic.edu/iiif/2/{image_id}/full/{largura},/0/default.jpg`. Metadados sob CC0. A API pede o cabeçalho `AIC-User-Agent`.

**Esta API recusa requisição vinda do navegador** — não libera CORS e tem verificação de bot. Do servidor, responde normalmente. É o motivo de existir o `acervo-servico`, e vale demonstrar na apresentação: chame a API pelo console do navegador e mostre o erro; chame pelo serviço e mostre o sucesso.

O serviço expõe `GET /api/acervo/destaque`, devolvendo apenas os campos que o front precisa. Cachear por algumas horas: metadados de acervo mudam raramente.

### Sismos — USGS

```
GET https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/{magnitude}_{periodo}.geojson
```

Feeds regenerados de minuto em minuto. Cada evento traz magnitude, local, profundidade, horário, significância e alerta.

Armadilhas que o serviço deve tratar antes de entregar ao front: `mag` pode ser nulo; `alert` é nulo na maioria dos eventos; as coordenadas vêm na ordem **longitude, latitude**; o terceiro número é profundidade em quilômetros; `time` é epoch em milissegundos UTC.

O serviço expõe `GET /api/sismos?magnitude=&janela=`, já normalizado e ordenado, com cache de 60 segundos — que é o intervalo de regeneração do feed.

### Clima — Open-Meteo

```
GET https://api.open-meteo.com/v1/forecast?latitude=&longitude=&current=temperature_2m,weather_code
GET https://geocoding-api.open-meteo.com/v1/search?name=&language=pt
```

Sem chave e com CORS liberado. O serviço expõe `GET /api/clima?cidade=`, resolvendo a geocodificação, convertendo unidades e traduzindo o código de condição para texto em português.

---

## Direção visual

O desafio visual desta arquitetura é específico e vale ser tratado como tema do projeto: **três aplicações construídas em frameworks diferentes precisam parecer um produto só.** A resposta é um contrato de tokens, não uma biblioteca de componentes.

A direção é sóbria e de acabamento alto. Pouca cor, muito espaço, hierarquia tipográfica fazendo o trabalho pesado.

### Paleta

| Token | Valor | Uso |
|---|---|---|
| `--fundo` | `#F4F5F7` | fundo da casca |
| `--painel` | `#FFFFFF` | superfície de cada módulo |
| `--tinta` | `#1A1D21` | texto principal |
| `--suave` | `#636B74` | texto secundário e rótulos |
| `--linha` | `#DCE0E5` | bordas de um pixel |
| `--acento` | `#0F6B52` | foco de teclado e estado ativo da casca |

Os painéis se distinguem do fundo por **borda de um pixel, sem sombra e sem canto arredondado**. Sombra suave em cartão idêntico é o visual genérico de qualquer painel administrativo; a borda nítida é mais precisa e envelhece melhor.

### A cor de propriedade

Cada fatia tem uma cor, usada **exclusivamente** numa régua de três pixels no topo do seu painel:

| Fatia | Token | Valor |
|---|---|---|
| Acervo | `--dono-acervo` | `#8A4FD1` |
| Sismos | `--dono-sismos` | `#C2410C` |
| Clima | `--dono-clima` | `#0E7490` |

Isso não é enfeite: é a expressão visual da arquitetura. Olhando o painel, você sabe onde termina a responsabilidade de um time e começa a de outro. É o único lugar em que essas cores aparecem.

### Tipografia

Duas faces com papéis muito distintos, o que dá sofisticação sem precisar de ornamento:

- **Instrument Serif** para títulos de módulo e números de destaque. Serifada de contraste alto, usada em tamanho grande e com entrelinha curta.
- **Instrument Sans** para interface, rótulos, tabelas e texto corrido, com números tabulares ativados.

A serifada aparece pouco e grande; a sem-serifa faz todo o resto. Medida de linha abaixo de 70 caracteres. Nada em caixa alta.

### Layout

```
┌──────────────────────────────────────────────────────────────┐
│  Mirante                                      28 de novembro │
├──────────────────────────────────────────────────────────────┤
│ ▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔ roxo ▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔  │
│  Obra do dia                                                 │
│  [ imagem ]   Título em serifada                             │
│               artista, data, técnica                         │
├────────────────────────────────┬─────────────────────────────┤
│ ▔▔▔▔▔▔▔▔ laranja ▔▔▔▔▔▔▔▔▔▔▔▔ │ ▔▔▔▔▔▔▔▔ azul ▔▔▔▔▔▔▔▔▔▔▔▔  │
│  Atividade sísmica             │  Clima                      │
│  M 4.2  Hualien, TW   há 6 min │      18°                    │
│  M 2.8  Islândia     há 12 min │      parcialmente nublado   │
│  M 1.0  Irwindale, CA há 9 min │      Belo Horizonte         │
└────────────────────────────────┴─────────────────────────────┘
```

Acervo ocupa a largura inteira porque é o módulo com imagem. Sismos e Clima dividem a linha de baixo. Abaixo de 900 px tudo empilha, na mesma ordem.

### Modo costura

Um interruptor na barra da casca que revela as fronteiras: cada painel ganha contorno tracejado na cor do seu dono, com uma etiqueta indicando o módulo, o framework e a versão publicada.

É a melhor ferramenta de apresentação do projeto. Em um clique, o avaliador vê que o que parecia uma tela é a composição de três aplicações distintas. Guarde a preferência em `localStorage`, na casca.

### Movimento

Um só momento: ao montar, cada painel aparece em sequência com um atraso curto entre eles, na ordem em que o single-spa os monta. Isso comunica que os módulos chegam em tempos diferentes, que é a verdade da arquitetura. Nada mais se move sozinho. `prefers-reduced-motion` desliga.

---

## Padrões de código

Valem para as sete aplicações, mesmo em linguagens diferentes.

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Uma língua por identificador: nada de `buscarArtworks` nem `getObras`.

**Funções e componentes**

- Uma responsabilidade cada. Se o nome precisa de "e", são duas.
- Retorno antecipado em vez de aninhar condições.
- No máximo três parâmetros; acima disso, um objeto nomeado.
- Componente acima de cerca de 150 linhas provavelmente contém outro dentro.

**Fronteiras**

- O front nunca chama API externa direto quando há serviço na fatia. Fala só com o próprio serviço.
- O serviço normaliza: o front recebe o formato do domínio, nunca o JSON cru da origem.
- Validação de entrada em todo parâmetro que vem da URL, mesmo sem autenticação no projeto.

**Serviços**

- Tempo limite explícito em toda chamada externa. Sem isso, uma origem lenta trava a fatia.
- Falha de origem externa devolve erro tratado com status adequado, nunca stack trace.
- Cada serviço expõe `GET /saude` para a composição de contêineres saber se subiu.

**Comentários**

- Explicam **por que**, nunca **o que**.
- Decisão arquitetural merece comentário; operação óbvia, não.
- Nada de código comentado no repositório.

**Antes de cada commit**

- Lint e verificação de tipos da fatia tocada, sem erro.
- A fatia sobe e responde isolada, sem depender das outras.
- Nenhum `console.log`, `dd()` ou `print()` esquecido.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída.** Cada item do plano vira exatamente um commit, com o projeto funcionando antes e depois dele.

Num monorepo com sete aplicações, o histórico é o que permite enxergar quem mexeu em quê. Por isso a regra mais importante aqui:

> **Nenhum commit atravessa fatias.** Mudou Acervo e Sismos? São dois commits. Se um commit precisa tocar duas fatias ao mesmo tempo para o projeto continuar funcionando, existe acoplamento entre elas, e o acoplamento é o defeito a corrigir — não a regra.

A única exceção legítima é mudança em `pacotes/tokens` ou `pacotes/contratos`, que por definição afeta vários módulos. Esses commits usam o escopo `tokens` ou `contratos` e descrevem o impacto no corpo.

### Formato

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

Escopos válidos: `casca`, `acervo`, `sismos`, `clima`, `tokens`, `contratos`, `infra`, `docs`.

| Tipo | Quando |
|---|---|
| `feat` | funcionalidade visível |
| `fix` | correção de comportamento |
| `refactor` | muda estrutura sem mudar comportamento |
| `style` | formatação e CSS |
| `docs` | README e comentários |
| `chore` | configuração, dependências, esteiras |
| `perf` | melhoria de desempenho medida |
| `test` | testes |

Aceitáveis:

```
feat(acervo): adiciona proxy da api do art institute no servico
fix(sismos): trata magnitude nula vinda do feed do usgs
feat(casca): registra os tres modulos no single-spa
refactor(clima): move traducao de condicao para o servico
chore(infra): adiciona docker-compose com as sete aplicacoes
docs(readme): registra o contrato de eventos entre modulos
```

Recusados:

```
ajustes                              → não diz nada
feat: atualiza acervo e sismos       → atravessa fatias
WIP                                  → não vai para o repositório
fix: corrigido bug                   → qual bug, e por quê
```

### Regras do histórico

- Mensagem em português, sem acento, no imperativo: "adiciona", não "adicionado".
- Assunto sem ponto final e sem maiúscula depois do tipo.
- Corpo quando a decisão não for óbvia: explique o motivo e a alternativa descartada.
- **Nenhuma linha de coautoria ou crédito de ferramenta**, conforme a política do repositório.
- Branch por fatia (`sismos/filtro-magnitude`), integrada com merge sem fast-forward, para que o histórico mostre o agrupamento por time.

---

## Plano de tarefas

Cada linha é um commit. A ordem garante que exista algo demonstrável desde cedo e que as fatias nasçam independentes.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Estrutura do monorepo, pastas e configuração de ferramenta | `chore: inicializa monorepo com apps e pacotes` |
| 2 | Pacote de tokens com paleta, tipografia e espaçamento | `feat(tokens): adiciona variaveis visuais compartilhadas` |
| 3 | Casca com layout, barra e tokens aplicados, sem módulos | `feat(casca): adiciona layout base e barra superior` |
| 4 | `sismos-servico` em Express consumindo o USGS | `feat(sismos): adiciona servico que agrega o feed do usgs` |
| 5 | `sismos-front` em React, rodando isolado | `feat(sismos): adiciona front-end em react` |
| 6 | Registrar Sismos na casca pelo single-spa | `feat(casca): registra o modulo de sismos no single-spa` |
| 7 | `acervo-servico` em Laravel, com proxy e cache | `feat(acervo): adiciona servico com proxy da api do art institute` |
| 8 | `acervo-front` em Vue, rodando isolado | `feat(acervo): adiciona front-end em vue` |
| 9 | Registrar Acervo na casca | `feat(casca): registra o modulo de acervo no single-spa` |
| 10 | `clima-servico` em FastAPI, com geocodificação e tradução | `feat(clima): adiciona servico de previsao em fastapi` |
| 11 | `clima-front` em Angular, rodando isolado | `feat(clima): adiciona front-end em angular` |
| 12 | Registrar Clima na casca | `feat(casca): registra o modulo de clima no single-spa` |
| 13 | Barramento de eventos e contrato de tipos | `feat(contratos): define barramento de eventos entre modulos` |
| 14 | Clima despacha localidade; Sismos escuta | `feat(sismos): reage a mudanca de localidade do modulo de clima` |
| 15 | Modo costura na casca | `feat(casca): adiciona modo costura revelando fronteiras` |
| 16 | Tratamento de falha isolada por módulo | `fix(casca): isola falha de modulo sem derrubar o painel` |
| 17 | `docker-compose` com as sete aplicações | `chore(infra): adiciona docker-compose com as sete aplicacoes` |
| 18 | Quatro esteiras independentes por caminho alterado | `chore(infra): adiciona esteiras independentes por fatia` |
| 19 | Responsividade e acessibilidade em todas as fatias | `fix(a11y): corrige foco, contraste e ordem de leitura` |
| 20 | Medições e comparação final no README | `docs(readme): registra medicoes e comparacao da serie` |

A tarefa 16 merece atenção: é ela que prova a promessa central da arquitetura. Derrube um serviço de propósito e o painel precisa continuar de pé, exibindo o estado de erro apenas no módulo afetado.

---

## Como executar

Sete aplicações em três linguagens tornam a execução por contêiner praticamente obrigatória.

```bash
git clone https://github.com/<usuario>/mirante-microfrontends.git
cd mirante-microfrontends

docker compose -f infra/docker-compose.yml up
```

Abra `http://localhost:4000`.

Para trabalhar numa fatia isolada — que é o modo normal de trabalho nesta arquitetura:

```bash
cd apps/sismos-servico && npm install && npm run dev     # porta 4202
cd apps/sismos-front   && npm install && npm run dev     # porta 4102
```

Cada front-end precisa abrir sozinho, fora da casca. **Módulo que só funciona dentro da casca está acoplado a ela**, e isso é defeito. Vale testar de tempos em tempos.

| Fatia | Front | Serviço |
|---|---|---|
| Acervo | 4101 | 4201 |
| Sismos | 4102 | 4202 |
| Clima | 4103 | 4203 |
| Casca | 4000 | — |

---

## Publicação independente

Quatro esteiras, cada uma disparada por mudança no seu próprio caminho. Mexer em `apps/clima-front` não pode construir nem republicar o Acervo.

| Esteira | Dispara quando muda | Publica |
|---|---|---|
| `acervo.yml` | `apps/acervo-front/**`, `apps/acervo-servico/**` | bundle do front e imagem do serviço |
| `sismos.yml` | `apps/sismos-*/**` | idem |
| `clima.yml` | `apps/clima-*/**` | idem |
| `casca.yml` | `apps/casca/**`, `pacotes/tokens/**` | a casca |

A casca descobre os módulos em tempo de execução, por um mapa de importação que aponta para a URL publicada de cada bundle. É isso que permite republicar um módulo sem tocar na casca — e é o coração da independência de deploy.

**Demonstração sugerida:** publique uma mudança visível no módulo de Clima e recarregue o painel. O módulo mudou; a casca e os outros dois não foram reconstruídos. Mostre o registro das esteiras provando que só uma rodou.

---

## Como comprovar que são micro front-ends

Roteiro para a defesa:

1. **Abra cada front-end na sua própria porta**, fora da casca. Os três funcionam sozinhos.
2. **Ative o modo costura.** As três fronteiras aparecem, com framework e versão de cada módulo.
3. **Veja a aba Rede ao carregar o painel.** Três bundles distintos, de origens distintas, mais as chamadas de cada fatia ao seu próprio serviço.
4. **Derrube um serviço** com `docker compose stop clima-servico`. O painel continua: só o módulo de Clima mostra erro. Falha isolada é a promessa da arquitetura.
5. **Publique só uma fatia** e mostre no registro das esteiras que apenas uma rodou.
6. **Mostre três frameworks convivendo**: inspecione o DOM e aponte as marcas de React, Vue e Angular na mesma página.
7. **Demonstre o desacoplamento**: mude a localidade no Clima e veja Sismos reagir pelo evento. Depois remova o módulo de Clima do registro e mostre que Sismos continua funcionando.
8. **Prove por que o Laravel existe**: chame a API do Art Institute pelo console do navegador e mostre o erro de CORS; chame pelo serviço e mostre o sucesso.

---

## Vantagens e custos desta arquitetura

**O que se ganha**

- **Publicação independente.** Cada time entrega no seu ritmo, sem janela coordenada.
- **Liberdade de tecnologia.** Cada fatia escolhe o que domina, e dá para adotar algo novo em um módulo sem comprometer o resto.
- **Falha isolada.** Um módulo quebrado degrada a si mesmo.
- **Migração gradual.** Legado sai por partes, sem reescrita total.
- **Autonomia real de time**, que é o benefício que paga a conta.

**O que se paga**

- **Complexidade operacional.** Sete aplicações, três linguagens, quatro esteiras, um orquestrador local.
- **Duplicação deliberada.** O mesmo botão existe três vezes.
- **Peso no navegador.** Três frameworks carregados na mesma página. É o custo mais concreto e deve ser medido, não estimado.
- **Depuração atravessando fronteiras.** Um defeito pode estar no módulo, na casca, no contrato ou no serviço.
- **Consistência visual vira disciplina**, não consequência. Sem contrato de tokens, o produto se desfaz em três estilos.

**O veredito honesto para este projeto:** com uma pessoa mantendo tudo, um monólito seria a decisão certa. A arquitetura só se paga a partir de vários times com domínios separados. O projeto existe para demonstrá-la e medir seu custo — e dizer isso na apresentação demonstra mais maturidade do que defender a escolha a qualquer preço.

---

## Escopo

**Dentro**

- Casca em single-spa, com layout, rotas e barramento de eventos
- Três fatias verticais completas, cada uma com front, serviço e API próprios
- Pacote de tokens compartilhado
- Barramento de eventos com contrato tipado
- Modo costura
- Falha isolada por módulo
- `docker-compose` para execução local
- Quatro esteiras independentes

**Fora**

- Autenticação e sessão compartilhada entre módulos
- Banco de dados
- Renderização no servidor dos módulos
- Testes automatizados de integração entre fatias
- Mais de uma rota por módulo

**Evoluções possíveis**

- Medir o peso real de três frameworks na mesma página e comparar com uma implementação monolítica equivalente. É a medição mais interessante que este projeto permite.
- Reimplementar uma fatia com web components e comparar as duas formas de integração.
- Substituir uma fatia por outra em framework diferente, sem tocar nas demais — a prova definitiva da arquitetura.

---

## Critérios de pronto

- [ ] Cada front-end abre e funciona sozinho, na sua porta, fora da casca
- [ ] A casca não contém nenhuma regra de negócio das fatias
- [ ] Nenhuma fatia importa código de outra fatia
- [ ] Nenhum commit do histórico atravessa fatias, exceto em `tokens` e `contratos`
- [ ] Derrubar um serviço não derruba o painel
- [ ] Mudar uma fatia dispara apenas a esteira dela
- [ ] O modo costura mostra as três fronteiras com framework e versão
- [ ] O evento de localidade funciona e o Sismos continua de pé sem o Clima
- [ ] Todo serviço tem `GET /saude` e tempo limite nas chamadas externas
- [ ] Nenhum `any` nos serviços em TypeScript; tipos declarados nos contratos
- [ ] Layout íntegro em 360 px, 768 px e 1440 px nas três fatias
- [ ] Navegação por teclado contínua atravessando os três módulos
- [ ] Peso total de JavaScript medido e registrado no README
- [ ] Nenhuma linha de coautoria de ferramenta em todo o histórico

---

## Licença e créditos

Código sob licença MIT.

Dados do **Art Institute of Chicago** (metadados em CC0), do **United States Geological Survey** (domínio público) e do **Open-Meteo**. Tipografia Instrument Serif e Instrument Sans, sob SIL Open Font License. Projeto acadêmico, sem vínculo com as instituições citadas.
