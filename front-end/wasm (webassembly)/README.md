# Lente

**[Read this in English](#english)** · **[Ler em português](#português)**

Editor de imagem que processa tudo no navegador, com os filtros pesados escritos em Rust e compilados para WebAssembly.

O objetivo do projeto não é o editor: é demonstrar, com medição, **o que WebAssembly resolve e o que ele não resolve** — e a mudança de arquitetura que ele viabiliza, que é trazer processamento pesado do servidor para a máquina de quem usa.

É o oitavo e último de uma série. Os sete anteriores tratam de onde o HTML é produzido e por quem. Este troca a pergunta: **onde o trabalho pesado acontece.**

---

## English

**Lente** is an image editor that does all its processing in the browser. The filters are written in Rust and compiled to WebAssembly, so images never leave the user's device. The project also measures when WebAssembly is worth using, comparing it with TypeScript and with processing on a server.

**Tech stack:** Rust, `wasm-bindgen`, `wasm-pack`, React 19, Vite 8, TypeScript, Web Workers, Comlink.

### Highlights

- **Three operations, each implemented in Rust and TypeScript with the same algorithm:** grayscale, Gaussian blur and dominant color palette (k-means).
- **Responsive interface:** the processing runs in a Web Worker.
- **Measured results:** WebAssembly was about 2 times faster than TypeScript for blur and palette, and made almost no difference for grayscale.
- **Small download:** the WebAssembly module is 10.6 KB with gzip.

### How to run

Requires Node 20 or later, Rust and `wasm-pack`.

```bash
rustup target add wasm32-unknown-unknown
cargo install wasm-pack

cd nucleo && wasm-pack build --target web --release && cd ..
cd app && npm install && npm run dev     # http://localhost:5173
```

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [O ponto principal](#o-ponto-principal)
- [A mudança de arquitetura](#a-mudança-de-arquitetura)
- [Onde WebAssembly não vale a pena](#onde-webassembly-não-vale-a-pena)
- [As três operações](#as-três-operações)
- [Arquitetura da aplicação](#arquitetura-da-aplicação)
- [A fronteira entre JavaScript e WebAssembly](#a-fronteira-entre-javascript-e-webassembly)
- [Stack](#stack)
- [A medição](#a-medição)
- [Convenções de nomenclatura](#convenções-de-nomenclatura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Direção visual](#direção-visual)
- [Padrões de código](#padrões-de-código)
- [Fluxo de trabalho e commits](#fluxo-de-trabalho-e-commits)
- [Plano de tarefas](#plano-de-tarefas)
- [Como executar](#como-executar)
- [Como comprovar os resultados](#como-comprovar-os-resultados)
- [Vantagens e custos](#vantagens-e-custos)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## O ponto principal

A frase a defender na apresentação:

> **WebAssembly não é uma arquitetura, é um alvo de compilação. Ele só se paga quando o gargalo é processamento, e quando o volume de trabalho justifica o custo de atravessar a fronteira com o JavaScript.**

Isso tem duas consequências que o projeto demonstra com número, não com afirmação.

A primeira é que **existe um ponto de virada**. Para uma operação barata, o tempo gasto copiando pixels entre JavaScript e WebAssembly é maior que o tempo economizado no cálculo. Abaixo desse ponto, WebAssembly perde. O projeto mede exatamente onde a curva cruza.

A segunda é que **WebAssembly não toca o DOM**. Qualquer interação com a página passa por JavaScript. Então ele não acelera interface, não acelera rede e não acelera renderização — ele acelera conta. Num editor de imagem, a conta é a parte cara, e por isso o domínio foi escolhido.

---

## A mudança de arquitetura

O ganho mais interessante não é velocidade: é **o trabalho mudar de lugar**.

O caminho convencional de uma ferramenta de imagem na web é: o usuário envia o arquivo, o servidor processa, o usuário baixa o resultado. Isso traz três custos que não são técnicos.

**Privacidade.** O arquivo sai do dispositivo. Para documento médico, jurídico, financeiro ou qualquer imagem pessoal, isso é um problema de verdade, e é o motivo de muitas ferramentas prometerem processamento local como diferencial.

**Custo por uso.** Cada imagem processada consome CPU de alguém que paga a conta. Mil usuários significam mil processamentos no servidor.

**Latência.** Subir dez megabytes, esperar e baixar de volta é lento mesmo quando o processamento é rápido.

Processando no cliente, os três desaparecem de uma vez: **o arquivo nunca sai do dispositivo, o custo marginal por imagem é zero e não há ida e volta.** A aplicação inteira pode ser servida como arquivo estático.

É este o argumento que sustenta ferramentas de edição na web construídas sobre WebAssembly, e o material da disciplina cita o caso em que o tempo de carga de um editor de design caiu a um terço depois da migração.

O que WebAssembly acrescenta nessa história é viabilidade: processar imagem grande em JavaScript puro é lento o bastante para a experiência não se sustentar. Ele é o que torna a decisão arquitetural possível, não o objetivo dela.

---

## Onde WebAssembly não vale a pena

Esta seção existe de propósito, e é o que separa um projeto que entendeu o assunto de um que só seguiu a moda.

Atravessar a fronteira entre JavaScript e WebAssembly custa. Os pixels precisam estar na memória linear do módulo, e colocá-los lá é trabalho. Para uma operação que percorre cada pixel uma única vez e faz uma conta simples, **esse custo domina o tempo total** e a versão em JavaScript ganha.

Por isso o projeto implementa de propósito uma operação barata — conversão para tons de cinza — ao lado de duas caras. O resultado esperado é que WebAssembly perca na barata e ganhe com folga nas outras duas.

Apresentar esse resultado é mais valioso do que esconder: mostra que a escolha foi medida, e não adotada por entusiasmo. Se todas as três colunas apontassem para o mesmo lado, o experimento não teria ensinado nada.

---

## As três operações

| Operação | Custo por pixel | Expectativa | Por que está aqui |
|---|---|---|---|
| **Tons de cinza** | Uma multiplicação e uma soma | JavaScript ganha ou empata | É o contraexemplo. Mostra o custo da fronteira |
| **Desfoque gaussiano** | Uma janela de vizinhança por pixel | WebAssembly ganha com folga | Convolução é o caso clássico. Implementado de forma separável (uma passada horizontal e uma vertical), então o trabalho cresce linearmente com o raio: 2 × (2r + 1) leituras por pixel |
| **Paleta dominante** | Várias passagens iterativas sobre todos os pixels | WebAssembly ganha muito | Agrupamento por k-médias, com dezenas de iterações sobre milhões de pontos |

A terceira é a mais interessante de defender: ela não transforma a imagem, **extrai informação dela** — as cores dominantes. É o tipo de análise que normalmente se faria no servidor, e que aqui roda no dispositivo sem o arquivo sair dele.

Cada operação tem duas implementações, uma em TypeScript e outra em Rust, **com o mesmo algoritmo**. Algoritmos diferentes invalidariam a comparação: estaríamos medindo a escolha do algoritmo, não a linguagem.

---

## Arquitetura da aplicação

```
┌─────────────────────────────────────────────────────────────────┐
│  THREAD PRINCIPAL                                               │
│                                                                 │
│   Interface  ·  canvas  ·  controles  ·  leitura do arquivo     │
│         │                                        ▲              │
│         │ postMessage (transfere o buffer)       │ resultado    │
└─────────┼────────────────────────────────────────┼──────────────┘
          ▼                                        │
┌─────────────────────────────────────────────────────────────────┐
│  WEB WORKER                                                     │
│                                                                 │
│   ┌──────────────────┐         ┌──────────────────────────┐     │
│   │  implementação   │         │  módulo WebAssembly      │     │
│   │  em TypeScript   │         │  (Rust compilado)        │     │
│   └──────────────────┘         │                          │     │
│                                │   memória linear:        │     │
│                                │   os pixels moram aqui   │     │
│                                └──────────────────────────┘     │
│   cronometragem das duas, mesmo buffer, mesma máquina           │
└─────────────────────────────────────────────────────────────────┘
```

Duas decisões merecem destaque.

**O processamento roda num Web Worker, não na thread principal.** Um desfoque sobre uma imagem de doze megapixels leva tempo suficiente para travar a interface, e página congelada é pior do que página lenta. No Worker, a barra de progresso continua se movendo e o botão de cancelar continua respondendo. Isto vale para as duas implementações — não é vantagem do WebAssembly, é higiene de arquitetura.

**O módulo WebAssembly vive dentro do Worker.** Instanciar o módulo custa, então ele é carregado uma vez e reaproveitado entre execuções. Medir com instanciação a cada chamada mediria a coisa errada.

---

## A fronteira entre JavaScript e WebAssembly

É aqui que a maioria dos projetos perde o desempenho que foi buscar, e é o trecho mais técnico do trabalho.

**O problema.** O módulo WebAssembly só enxerga a própria memória linear. Pixels que estão num `Uint8ClampedArray` do JavaScript não estão nessa memória. Alguém precisa colocá-los lá. Uma imagem de 4000 por 3000 tem 48 megabytes de dados em RGBA — copiar isso de ida e de volta a cada chamada é trabalho suficiente para apagar o ganho.

**A solução adotada.** Em vez de o JavaScript entregar um array e o Rust copiar, o fluxo é invertido:

1. O Rust aloca o buffer **dentro** da própria memória linear e devolve o endereço.
2. O JavaScript cria uma visão sobre aquela região da memória do módulo.
3. Os pixels são escritos **diretamente** nessa visão. Não há cópia extra.
4. A função de processamento recebe só o endereço e as dimensões.
5. O resultado é lido da mesma região.

Com isso, os pixels atravessam a fronteira uma vez, não a cada operação. Aplicar três filtros em sequência não multiplica o custo de transferência.

**Três armadilhas que o código precisa tratar:**

Crescer a memória do módulo invalida visões criadas antes. Se o Rust alocar de novo, qualquer `Uint8Array` que o JavaScript tenha guardado passa a apontar para lugar nenhum. A visão precisa ser recriada depois de qualquer alocação.

Transferir o buffer para o Worker com `postMessage` o torna inutilizável na thread principal. É o comportamento desejado, porque evita cópia, mas surpreende quem não espera.

O arquivo `.wasm` precisa ser baixado antes de qualquer coisa rodar. Esse peso entra na conta: para uma operação barata usada uma vez, o download nunca se paga. A medição registra o tamanho do módulo junto dos tempos.

---

## Stack

| Peça | Escolha | Por quê |
|---|---|---|
| Módulo | Rust, compilado para `wasm32-unknown-unknown` | Melhor ferramental da área, saída compacta, sem coletor de lixo embarcado |
| Ponte | `wasm-bindgen` com `wasm-pack` | Gera o pacote e as amarrações de tipo automaticamente |
| Interface | React 19 com Vite 8 | Base da série; a interface é a parte simples aqui |
| Integração | `wasm-pack --target web`, sem plugin | O módulo gerado se instancia com `init()` e o Vite reconhece o `new URL('nucleo_bg.wasm', import.meta.url)`, inclusive dentro do Worker. O `vite-plugin-wasm` só seria necessário com `--target bundler`, e exigiria também tratar `await` no topo do módulo do Worker |
| Worker | Web Worker nativo, com Comlink | Comlink some com o vaivém de mensagens e deixa a chamada parecer uma função comum |
| Linguagem da interface | TypeScript | Mantida da série |
| Medição de servidor | Express, apenas no aparato de medição | Produz a terceira coluna da comparação; não faz parte do produto |

**Por que Rust e não C++ ou AssemblyScript.** O material cita C++, C# e Rust como alternativas. C++ via Emscripten gera saída maior e tem ferramental mais áspero. AssemblyScript é mais fácil de aprender, mas por ser próximo do TypeScript produz ganhos menores e enfraqueceria a comparação. Rust tem o melhor equilíbrio entre tamanho do módulo, desempenho e qualidade das ferramentas — e é a linguagem mais associada a WebAssembly hoje.

---

## A medição

É a conclusão do trabalho, e precisa ser conduzida com rigor, senão não vale nada.

### As três colunas

| Caminho | O que mede |
|---|---|
| **TypeScript no cliente** | Linha de base, sem fronteira a atravessar |
| **WebAssembly no cliente** | O mesmo algoritmo compilado, incluindo o custo da fronteira |
| **Servidor** | O caminho convencional: subir, processar, baixar |

A terceira coluna é a que transforma o trabalho de comparação de linguagens em comparação de **arquiteturas**. Ela inclui o tempo de rede, que costuma dominar — e é o que torna o processamento local vantajoso mesmo quando o cálculo em si não é o gargalo.

### Regras do experimento

- **O mesmo algoritmo nas duas implementações.** Nada de otimizar um lado e não o outro.
- **Três tamanhos de imagem**: aproximadamente 1, 6 e 12 megapixels. É o que revela a curva, e não um ponto isolado.
- **Seis execuções por combinação**, descartando a primeira e ficando com cinco. A primeira paga o aquecimento do compilador de JavaScript e, no WebAssembly, a troca do código base (Liftoff) pelo otimizado (TurboFan); a instanciação do módulo acontece antes, uma vez só.
- **Mediana, não média.** Uma coleta de lixo no meio de uma execução distorce a média.
- **Registrar a máquina e o navegador.** Resultado sem contexto não é resultado.
- **Registrar o tamanho do módulo** `.wasm` transferido, comprimido.
- **Medir com `performance.now()`** dentro do Worker, isolando só o processamento.

### Tabela de resultado

Mediana de cinco execuções, depois de descartar a de aquecimento, sobre a build de produção (`npm run build && npm run preview`). WebAssembly mostra cálculo + travessia (escrever os pixels na memória do módulo e lê-los de volta); servidor mostra cálculo + rede. Ganho é TypeScript dividido por WebAssembly.

| Operação | Tamanho | TypeScript | WebAssembly | Servidor | Ganho |
|---|---|---|---|---|---|
| Tons de cinza | 1 MP | 1,80 ms | 1,90 ms (1,50 + 0,40) | 56,3 ms (2,73 + 53,5) | **0,9×** |
| Tons de cinza | 6 MP | 13,5 ms | 11,7 ms (9,20 + 2,60) | 219 ms (11,6 + 209) | 1,2× |
| Tons de cinza | 12 MP | 26,9 ms | 23,4 ms (18,3 + 5,00) | 445 ms (21,9 + 423) | 1,1× |
| Desfoque, raio 8 | 1 MP | 165 ms | 77,9 ms (77,5 + 0,40) | 193 ms (158 + 40,0) | 2,1× |
| Desfoque, raio 8 | 6 MP | 1.091 ms | 457 ms (454 + 2,70) | 1.016 ms (829 + 190) | 2,4× |
| Desfoque, raio 8 | 12 MP | 1.748 ms | 936 ms (931 + 5,50) | 2.040 ms (1.664 + 376) | 1,9× |
| Paleta, 8 cores | 1 MP | 572 ms | 266 ms (266 + 0,30) | 406 ms (363 + 43,1) | 2,2× |
| Paleta, 8 cores | 6 MP | 1.331 ms | 597 ms (595 + 1,30) | 1.052 ms (873 + 177) | 2,2× |
| Paleta, 8 cores | 12 MP | 3.828 ms | 1.728 ms (1.725 + 2,70) | 2.773 ms (2.431 + 341) | 2,2× |

**Contexto.** Google Chrome 158 no Windows 11, 16 núcleos lógicos, 32 GB de memória. Servidor de medição em Node, na mesma máquina, acessado por `localhost`. Imagens sintéticas de 1152 × 864, 3000 × 2000 e 4000 × 3000. Medido em 1º de dezembro de 2026.

**Módulo.** 22,5 KB sem compressão, **10,6 KB com gzip**. A 10 Mbit/s o download leva cerca de 9 ms: o desfoque e a paleta pagam esse peso já na primeira operação sobre 1 MP; os tons de cinza, nunca.

### O que os números dizem

A leitura esperada era: na primeira linha o WebAssembly não compensa, na última compensa muito, e o servidor perde nas três por causa da rede. Os números confirmam uma parte e desmentem outra.

**Confirmado: em tons de cinza o WebAssembly não compensa.** Com 1 MP ele perde (0,9×) e com imagens maiores ganha por margem desprezível (1,1× a 1,2×). Some-se o download do módulo e a operação barata nunca se paga. É o caso que a seção [Onde WebAssembly não vale a pena](#onde-webassembly-não-vale-a-pena) previu.

**Desmentido em parte: a fronteira custa menos do que o esperado.** Com a ponte sem cópia extra, a travessia é uma cópia contígua de memória: 5 ms para levar e trazer 48 MB. Nos tons de cinza o que pesa não é a fronteira, é o fato de o JIT do V8 gerar para um laço simples sobre um `Uint8ClampedArray` um código quase tão bom quanto o compilado do Rust. Quem perde para a fronteira é a operação barata em imagem pequena, onde 0,4 ms de travessia já é um quarto do total.

**Desmentido: o ganho nas operações caras é de 2×, não de uma ordem de grandeza.** Desfoque e paleta ficaram entre 1,9× e 2,4×. É ganho real e estável, mas modesto, e coerente com o que o projeto deixou de fora de propósito: sem instruções vetoriais e sem várias threads, o Rust compete com um JIT maduro só na qualidade do código escalar. As [evoluções possíveis](#escopo) são exatamente onde estaria a próxima ordem de grandeza.

**Confirmado com ressalva: o servidor perde para o WebAssembly nas três.** Nos tons de cinza a rede é 95% do tempo, mesmo em `localhost`. No desfoque o servidor perde até para o TypeScript do navegador. Na paleta ele vence o TypeScript, porque o Node calculou mais rápido que a aba, mas ainda perde para o WebAssembly. A ressalva é que esta é a medição mais favorável possível ao servidor: rede de loopback, sem latência e com banda de memória. Numa conexão real de 10 Mbit/s, só subir os 48 MB de 12 MP levaria cerca de 40 segundos.

**Aquecimento.** A primeira execução no WebAssembly chegou a custar mais que o dobro das seguintes (5,9 s contra 2,3 s na paleta de 12 MP, no servidor de desenvolvimento), porque o V8 começa com o código base e só depois troca pelo otimizado. É por isso que a primeira execução é descartada.

---

## Convenções de nomenclatura

| Elemento | Regra | Exemplo |
|---|---|---|
| Pasta de código | Português, minúsculas, plural quando coleção | `componentes/`, `operacoes/` |
| Arquivo de componente | PascalCase | `PainelResultado.tsx` |
| Módulo de operação | camelCase, verbo no infinitivo | `desfocar.ts`, `extrairPaleta.ts` |
| Função e variável em TypeScript | Português, camelCase | `aplicarDesfoque`, `pixelsOriginais` |
| Função e variável em Rust | Português, snake_case, como manda a linguagem | `aplicar_desfoque`, `pixels_originais` |
| Função exportada para JavaScript | snake_case no Rust, camelCase no JavaScript via `js_name` | `aplicar_desfoque` vira `aplicarDesfoque` |
| Tipo e interface | PascalCase, sem prefixo | `Operacao`, `ResultadoMedicao` |
| Constante de módulo | SCREAMING_SNAKE_CASE | `TAMANHOS_DE_TESTE` |
| Nome da pasta do módulo | `nucleo` | — |

Duas regras que resolvem as dúvidas recorrentes:

**Cada linguagem segue a convenção dela.** Rust usa snake_case porque é a norma da linguagem, e lutar contra isso gera aviso do compilador a cada linha. O `wasm-bindgen` não converte nomes sozinho: cada método exportado declara `#[wasm_bindgen(js_name = aplicarDesfoque)]`, e o lado do JavaScript recebe camelCase. Misturar estilos dentro de uma mesma linguagem é que seria erro.

**O nome do arquivo diz a operação, não a implementação.** Existe `operacoes/desfocar.ts` e `nucleo/src/desfocar.rs`. O mesmo nome dos dois lados torna óbvio que são o mesmo algoritmo em duas linguagens, que é a premissa do experimento.

---

## Estrutura de pastas

```
wasm (webassembly)/
├── nucleo/                          # módulo em Rust
│   ├── src/
│   │   ├── lib.rs                   # exportações e gestão de memória (struct Imagem)
│   │   ├── cinza.rs
│   │   ├── desfocar.rs
│   │   └── paleta.rs
│   ├── Cargo.toml
│   └── README.md                    # como compilar o módulo
│
├── app/
│   ├── src/
│   │   ├── paginas/
│   │   │   ├── Editor.tsx
│   │   │   └── Medicao.tsx
│   │   ├── componentes/
│   │   │   ├── AreaImagem.tsx
│   │   │   ├── BarraProgresso.tsx
│   │   │   ├── CampoNumero.tsx
│   │   │   ├── ControlesOperacao.tsx
│   │   │   ├── CustoModulo.tsx      # tamanho do .wasm e quando ele se paga
│   │   │   ├── GraficoComparacao.tsx
│   │   │   ├── ListaOperacoes.tsx
│   │   │   ├── MensagemErro.tsx
│   │   │   ├── PainelResultado.tsx  # barra inferior com o último tempo
│   │   │   ├── PaletaExtraida.tsx
│   │   │   └── SeletorArquivo.tsx
│   │   ├── operacoes/               # implementações em TypeScript
│   │   │   ├── cinza.ts
│   │   │   ├── desfocar.ts
│   │   │   ├── extrairPaleta.ts
│   │   │   ├── executar.ts          # despacha a operação; usado pelo worker e pelo servidor
│   │   │   ├── montarPaleta.ts
│   │   │   └── equivalencia.test.ts # compara os bytes das duas implementações
│   │   ├── worker/
│   │   │   ├── processador.ts       # roda as duas implementações
│   │   │   ├── ponte.ts             # alocação e visão sobre a memória
│   │   │   └── conexao.ts           # cria o worker e o cancelamento
│   │   ├── medicao/
│   │   │   ├── executor.ts          # repetições, descarte, mediana
│   │   │   ├── formato.ts
│   │   │   ├── imagemTeste.ts       # imagem sintética determinística
│   │   │   ├── modulo.ts            # tamanho do .wasm
│   │   │   ├── servidor.ts          # terceira coluna, vista do cliente
│   │   │   ├── contexto.ts          # máquina e navegador
│   │   │   └── resultados.ts
│   │   ├── arquivo/                 # leitura, limite de tamanho, exportação PNG
│   │   ├── hooks/
│   │   ├── estilos/
│   │   │   ├── tokens.css
│   │   │   └── global.css
│   │   └── tipos/
│   └── vite.config.ts
│
├── medicao/
│   └── servidor/                    # aparato para a terceira coluna
│       └── src/
│           ├── indice.ts
│           └── aplicacao.ts
│
└── README.md
```

A pasta `medicao/servidor` fica separada de propósito: **não faz parte do produto**. Ela existe só para produzir a coluna de comparação, e o documento deve deixar isso explícito para ninguém achar que o editor depende de servidor.

---

## Direção visual

A escolha é um ambiente escuro e **rigorosamente neutro em cor**. Isso não é estética: qualquer tom na interface contamina a percepção da imagem que está sendo editada. É o motivo de toda ferramenta séria de imagem ser cinza.

### Paleta

| Token | Valor | Uso |
|---|---|---|
| `--grafite` | `#141414` | entorno da imagem |
| `--painel` | `#1C1C1C` | barras de ferramenta e painéis |
| `--elevado` | `#262626` | controles e campos |
| `--borda` | `#2E2E2E` | divisórias de um pixel |
| `--contorno` | `#707070` | contorno de controles interativos, com 3:1 contra todas as superfícies |
| `--texto` | `#EDEDED` | texto principal |
| `--suave` | `#9A9A9A` | rótulos e secundário |
| `--foco` | `#5B8DEF` | somente o anel de foco de teclado |

Nenhum desses valores tem matiz. São cinzas verdadeiros, e o único azul da interface existe por exigência de acessibilidade, aparecendo apenas no foco de teclado. O `--contorno` entrou na implementação pelo mesmo motivo: a `--borda` tem 1,25:1 contra o painel, suficiente para uma divisória decorativa, mas abaixo dos 3:1 exigidos para a borda de um campo ou botão.

### As cores da medição

Aqui a cor volta, porque carrega informação. São as três séries do gráfico, e cada uma tem origem:

| Token | Valor | Série |
|---|---|---|
| `--serie-ts` | `#F2C14E` | TypeScript |
| `--serie-wasm` | `#654FF0` | WebAssembly |
| `--serie-servidor` | `#8A8A8A` | Servidor |

As duas primeiras ecoam as cores com que cada tecnologia é identificada; a terceira é neutra de propósito, porque o servidor é o caminho que o projeto argumenta ser o antigo.

Rodando o validador de paleta sobre o painel escuro, as três passam em contraste e em separação para daltonismo, e duas checagens falham por escolha: o amarelo é mais claro que a faixa recomendada e o cinza não tem croma. Por isso a identidade nunca depende só da cor: o gráfico tem legenda, o valor escrito na ponta de cada barra e a tabela com os mesmos números.

### Tipografia

**Inter Tight**, uma família só, pesos 400, 500 e 600, com `font-variant-numeric: tabular-nums`. A tela de medição é uma grade de números que precisam alinhar em coluna, e a escolha serve a isso. Compacta também mantém a página leve, o que importa numa aplicação cujo peso já carrega um módulo binário.

### Layout

```
┌──────────────────────────────────────────────────────────────┐
│  Lente                            Editor  │  Medição         │
├──────────────┬───────────────────────────────┬───────────────┤
│ Operações    │                               │ Parâmetros    │
│              │                               │               │
│ ▸ Cinza      │                               │ Raio   [ 8 ]  │
│ ▸ Desfoque   │         imagem                │               │
│ ▸ Paleta     │                               │ Motor         │
│              │                               │ ( ) TypeScript│
│              │                               │ (•) WebAssembly│
│              │                               │               │
│              │                               │ [ Aplicar ]   │
├──────────────┴───────────────────────────────┴───────────────┤
│  12,0 MP · TypeScript 2.840 ms · WebAssembly 214 ms · 13,3×  │
└──────────────────────────────────────────────────────────────┘
```

A imagem ocupa o centro e é a única coisa colorida da tela. A barra inferior mostra o último resultado de forma permanente — numa ferramenta cujo tema é desempenho, o número precisa estar sempre visível, não escondido atrás de um clique.

A tela de medição é separada: executa a bateria completa, mostra a tabela e o gráfico de barras das três séries por tamanho de imagem.

### Movimento

Um só: enquanto o Worker processa, uma barra de progresso indeterminada na borda superior da imagem. Ela existe porque é a prova visível de que a interface não travou, que é o argumento de rodar no Worker. `prefers-reduced-motion` troca por um texto de estado.

---

## Padrões de código

**Nomes**

- O nome diz o que a coisa é ou faz, sem abreviação que exija decodificar.
- Função é verbo, valor é substantivo, booleano afirma um estado.
- Cada linguagem na sua convenção, sem misturar dentro da mesma.

**Funções e módulos**

- Uma responsabilidade cada. Se o nome precisa de "e", são duas.
- Retorno antecipado em vez de aninhar condições.
- As funções de operação são puras: recebem pixels e parâmetros, devolvem pixels. Nada de tocar no DOM, nada de ler estado global. É o que permite medi-las com honestidade.

**No Rust**

- Sem `unsafe`, exceto se houver necessidade comprovada, e então com comentário explicando a invariante.
- Sem `panic!` em caminho alcançável: um pânico atravessa a fronteira como exceção opaca e derruba a operação sem explicação.
- Trabalhar sobre fatias, evitando alocação dentro do laço principal.
- Compilar com otimização para tamanho e velocidade, e registrar o tamanho resultante.

**Na fronteira**

- Nenhuma cópia de pixels que possa ser evitada.
- Recriar a visão sobre a memória depois de qualquer alocação.
- Nenhuma chamada à ponte dentro de laço: atravessar a fronteira por pixel é o erro mais caro possível.

**Na medição**

- Nenhum número relatado sem descartar a execução de aquecimento.
- Nenhuma comparação entre algoritmos diferentes.
- Contexto da máquina registrado junto do resultado.

**Antes de cada commit**

- `cargo clippy` e `cargo fmt` sem pendência.
- Verificação de tipos e lint do TypeScript sem erro.
- O módulo compila e a aplicação sobe.

---

## Fluxo de trabalho e commits

**Um commit por tarefa concluída**, com o projeto funcionando antes e depois dele.

### Formato

```
<tipo>(<escopo>): <assunto no imperativo, minúsculo, até 72 caracteres>

<corpo opcional: por que a mudança foi feita, não o que ela faz>
```

Escopos: `nucleo`, `app`, `worker`, `medicao`, `ui`, `infra`, `docs`.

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
feat(nucleo): implementa desfoque gaussiano em rust
feat(worker): aloca pixels na memoria do modulo sem copia extra
perf(nucleo): remove alocacao de dentro do laco principal
fix(worker): recria a visao de memoria apos realocacao
docs(readme): registra a medicao das tres operacoes
```

Recusados:

```
ajustes                         → não diz nada
feat: wasm e interface          → não é atômico
perf: ficou mais rapido         → sem número, não é perf
WIP                             → não vai para o repositório
```

### Regras do histórico

- Mensagem em português, sem acento, no imperativo.
- Assunto sem ponto final e sem maiúscula depois do tipo.
- Corpo quando a decisão não for óbvia.
- **Commit do tipo `perf` traz o número no corpo**: antes, depois e em qual imagem. Afirmação de desempenho sem medição não entra no histórico.
- Nenhum rodapé gerado automaticamente por ferramenta; se o editor inserir, remova antes de commitar.

---

## Plano de tarefas

Cada linha é um commit. A ordem garante que a comparação exista cedo, porque ela é o produto do trabalho.

| # | Tarefa | Commit sugerido |
|---|---|---|
| 1 | Aplicação em Vite com React e TypeScript | `chore(app): inicializa aplicacao em vite` |
| 2 | Abertura de arquivo e exibição em canvas | `feat(app): abre imagem local e exibe no canvas` |
| 3 | Tons de cinza em TypeScript | `feat(app): implementa tons de cinza em typescript` |
| 4 | Worker processando fora da thread principal | `feat(worker): move processamento para web worker` |
| 5 | Cronômetro e exibição do tempo | `feat(medicao): cronometra e exibe o tempo da operacao` |
| 6 | Módulo em Rust compilando para WebAssembly | `chore(nucleo): inicializa modulo rust com wasm-pack` |
| 7 | Tons de cinza em Rust | `feat(nucleo): implementa tons de cinza em rust` |
| 8 | Ponte sem cópia extra de pixels | `feat(worker): aloca pixels na memoria do modulo sem copia extra` |
| 9 | Seletor de motor na interface | `feat(ui): permite escolher entre typescript e webassembly` |
| 10 | Desfoque gaussiano nas duas linguagens | `feat(nucleo): implementa desfoque gaussiano em rust` |
| 11 | Paleta dominante nas duas linguagens | `feat(nucleo): implementa paleta dominante por k-medias` |
| 12 | Executor da bateria de medição | `feat(medicao): executa bateria com repeticao e mediana` |
| 13 | Tela de medição com tabela e gráfico | `feat(medicao): adiciona tela de comparacao` |
| 14 | Aparato de servidor para a terceira coluna | `chore(medicao): adiciona servidor para medir o caminho convencional` |
| 15 | Registro do tamanho do módulo transferido | `feat(medicao): registra o tamanho do modulo wasm` |
| 16 | Cancelamento de operação em andamento | `feat(worker): permite cancelar operacao em andamento` |
| 17 | Tratamento de erro e imagem grande demais | `fix(app): trata falha de memoria em imagem muito grande` |
| 18 | Acessibilidade e navegação por teclado | `fix(a11y): corrige foco, contraste e rotulos` |
| 19 | Rodar a bateria e registrar resultados | `docs(readme): registra os resultados medidos das tres operacoes` |

A tarefa 8 é a mais importante do projeto. Feita errado, todas as medições de WebAssembly saem piores do que deveriam, e a conclusão do trabalho fica errada.

---

## Como executar

Requisitos: Node 20 ou superior, Rust com o alvo `wasm32-unknown-unknown`, e `wasm-pack`.

```bash
# alvo de compilação, uma vez
rustup target add wasm32-unknown-unknown
cargo install wasm-pack

git clone https://github.com/<usuario>/lente-wasm.git
cd lente-wasm

# compila o módulo
cd nucleo && wasm-pack build --target web --release && cd ..

# sobe a aplicação
cd app && npm install && npm run dev
```

Abra `http://localhost:5173`. Nenhuma imagem é enviada para lugar nenhum.

Para a terceira coluna da medição:

```bash
cd medicao/servidor && npm install && npm run dev
```

O servidor escuta em `http://localhost:3002` (variável `PORTA`). Se mudar, aponte a aplicação para ele com `VITE_ENDERECO_SERVIDOR` em `app/.env` (veja `app/.env.example`). Sem o servidor no ar, a tela de medição roda só as duas colunas locais e avisa.

Meça sempre sobre a build de produção, nunca sobre o servidor de desenvolvimento:

```bash
cd app && npm run build && npm run preview
```

---

## Como comprovar os resultados

Roteiro para a defesa.

**Que o processamento é local**

1. Abra a aba Rede, carregue uma imagem e aplique os três filtros. **Nenhuma requisição sai**, além do carregamento inicial da página e do módulo.
2. Desligue a internet e repita. Tudo continua funcionando.
3. É a demonstração do argumento de privacidade: o arquivo não tem para onde ir.

**Que roda fora da thread principal**

4. Aplique o desfoque numa imagem de doze megapixels e, enquanto processa, role a página e interaja com os controles. A interface responde, e o botão Cancelar interrompe a operação na hora.
5. Para contraste, marque **Rodar na thread principal** e repita: a página congela. Medido com `requestAnimationFrame` no desfoque de 12 MP, a maior pausa entre quadros foi de 7 ms com o worker e de 1.694 ms sem ele.

**O resultado que interessa**

6. Rode a bateria na tela de medição, nos três tamanhos.
7. Mostre a primeira linha da tabela: **em tons de cinza, WebAssembly não compensa** (0,9× em 1 MP, e só 1,1× a 1,2× nas maiores). Explique por quê: a conta é tão simples que o JIT do JavaScript já gera código quase ótimo, e em imagem pequena a travessia vira uma fatia grande do total.
8. Mostre a última: na paleta dominante sobre doze megapixels o WebAssembly é 2,2× mais rápido. A expectativa era uma ordem de grandeza; a medição mostrou o dobro, e a seção [O que os números dizem](#o-que-os-números-dizem) explica por quê.
9. Mostre a coluna do servidor perdendo para o WebAssembly nas três, mesmo em `localhost`, que é o melhor caso possível para ele.
10. Mostre o tamanho do módulo transferido e diga quantas operações são necessárias para esse peso se pagar.

O passo 7 é o que mais pesa a favor do trabalho. Apresentar o caso em que a tecnologia escolhida perde demonstra que houve medição, e não adesão.

---

## Vantagens e custos

**O que se ganha**

- **Desempenho próximo do nativo** em trabalho de CPU, com ganho de ordem de grandeza nas operações pesadas.
- **Privacidade por arquitetura.** O arquivo não sai do dispositivo, e isso não depende de confiar em política de uso.
- **Custo marginal zero.** Mil usuários processando mil imagens não consomem nada de infraestrutura.
- **Funciona offline**, porque não há serviço a chamar.
- **Reaproveitamento de código.** Bibliotecas maduras em C, C++ e Rust passam a rodar no navegador.

**O que se paga**

- **O módulo precisa ser baixado.** Peso fixo que só se paga com uso repetido.
- **A fronteira custa.** Para trabalho leve, WebAssembly é mais lento, e o projeto mede isso.
- **Sem acesso ao DOM.** Tudo passa por JavaScript, então interface não acelera.
- **Depuração mais difícil.** O que se inspeciona no navegador é código compilado, e mesmo com mapas de origem a experiência é pior.
- **Mais uma cadeia de ferramentas.** Compilador de Rust, alvo de compilação e empacotador entram no projeto e precisam ser mantidos.
- **Memória é sua responsabilidade.** Crescer a memória invalida visões; imagem grande demais derruba a operação se não houver tratamento.

---

## Escopo

**Dentro**

- Abertura de imagem local, sem envio
- Três operações, cada uma em TypeScript e em Rust, com o mesmo algoritmo
- Processamento em Web Worker, com cancelamento
- Ponte sem cópia desnecessária de pixels
- Tela de medição com repetição, descarte de aquecimento e mediana
- Terceira coluna comparando com o caminho via servidor
- Registro do tamanho do módulo

**Fora**

- Histórico de edições e desfazer
- Exportação em formatos além de PNG
- Instruções vetoriais de processamento paralelo, que exigiriam detecção de suporte
- Execução em várias threads, que exigiria cabeçalhos específicos de isolamento no servidor
- Edição não destrutiva com camadas

**Evoluções possíveis**

- Ativar instruções vetoriais e medir o ganho adicional sobre o módulo atual
- Habilitar execução em múltiplas threads, com os cabeçalhos de isolamento necessários, e medir a escala com o número de núcleos
- Transformar em PWA para uso offline instalável, aproveitando o que foi feito no sexto projeto da série

---

## Critérios de pronto

- [x] Nenhuma requisição de rede durante o processamento, verificável na aba Rede
- [ ] A aplicação funciona com a internet desligada (a página só carrega recursos da própria origem e as fontes vêm no pacote, mas o teste com a rede desligada ainda precisa ser feito à mão)
- [x] A interface continua responsiva durante uma operação pesada
- [x] As duas implementações de cada operação produzem resultado visualmente idêntico (na verdade byte a byte: `app/src/operacoes/equivalencia.test.ts`)
- [x] Os pixels atravessam a fronteira uma vez por imagem, não por operação
- [x] A bateria roda nos três tamanhos e devolve mediana de cinco execuções
- [x] A tabela de resultados está preenchida com medições próprias, com máquina e navegador registrados
- [x] O caso em que WebAssembly perde está documentado e explicado
- [x] O tamanho do módulo transferido está registrado
- [x] Imagem grande demais falha com mensagem clara, sem travar a aba
- [x] `cargo clippy` e o lint do TypeScript sem pendência
- [x] Navegação por teclado completa, foco sempre visível
- [x] Um commit por tarefa, no padrão definido, com `perf` sempre acompanhado de número

---

## Licença e créditos

Código sob licença MIT.

Nenhum dado de usuário é coletado, transmitido ou armazenado: as imagens são processadas inteiramente no dispositivo. Tipografia Inter Tight, sob SIL Open Font License. Projeto acadêmico.
