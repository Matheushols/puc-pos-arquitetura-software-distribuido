# Acervo

**[Read this in English](#english)** · **[Ler em português](#português)**

Aplicação web que percorre o acervo do Art Institute of Chicago, construída em PHP com renderização no servidor.

O objetivo do projeto não é a galeria em si: é demonstrar, em código executável, a **arquitetura Multi Page Application (MPA)** — aquela em que o servidor devolve uma página HTML inteira a cada requisição, o roteamento acontece no servidor e a navegação recarrega o documento por completo.

---

## English

**Acervo** is a gallery for the Art Institute of Chicago collection, built as a Multi Page Application in plain PHP. The server resolves every route, fetches the data and returns a complete HTML page. No JavaScript is sent to the browser.

**Tech stack:** PHP 8.2+ without a framework, cURL, Composer (PSR-4), PHPUnit 11.

### Highlights

- **Front controller, router and templates written from scratch,** which keeps the request cycle visible.
- **File cache with expiration and atomic writes,** so concurrent requests never read a partial response.
- **Clear error handling:** 404 for unknown routes and artworks, 502 when the external API is unavailable.
- **Security basics:** escaped output, validated input and an explicit timeout on external calls.
- **Tests without network access,** covering routing, cache, API parameters, controllers and error pages.

### How to run

```bash
composer install          # optional: only registers the autoloader
php -S localhost:8000 -t public
```

Open `http://localhost:8000`. There is no database, `.env` file or API key to set up. Run the tests with `composer install && composer test`.

The full documentation below is in Portuguese.

---

## Português

Daqui em diante, o conteúdo está em português.

## Sumário

- [Contexto e recorte](#contexto-e-recorte)
- [A arquitetura em uma frase](#a-arquitetura-em-uma-frase)
- [Ciclo de uma requisição](#ciclo-de-uma-requisição)
- [Fonte de dados](#fonte-de-dados)
- [Stack](#stack)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Rotas](#rotas)
- [Contratos da API](#contratos-da-api)
- [Decisões de implementação](#decisões-de-implementação)
- [Direção visual](#direção-visual)
- [Acessibilidade e SEO](#acessibilidade-e-seo)
- [Como executar](#como-executar)
- [Testes](#testes)
- [Como comprovar que é um MPA](#como-comprovar-que-é-um-mpa)
- [Vantagens e custos desta arquitetura](#vantagens-e-custos-desta-arquitetura)
- [Escopo](#escopo)
- [Critérios de pronto](#critérios-de-pronto)
- [Licença e créditos](#licença-e-créditos)

---

## Contexto e recorte

Multi Page Application é a arquitetura mais antiga da web dinâmica e segue sendo a mais adequada para aplicações orientadas a conteúdo público. Até o início dos anos 2010, toda aplicação web dinâmica era server-side rendered — PHP, ASP.NET MVC, Java Server Pages. A ascensão das SPAs deslocou a renderização para o navegador e trouxe fluidez, mas cobrou um preço em indexação por buscadores, em tempo até a interatividade e em carga sobre a máquina do usuário.

Este projeto volta ao modelo server-side de propósito, com PHP moderno, para tornar visíveis as três características que definem a arquitetura:

1. **O roteamento vive no servidor.** Não existe router de JavaScript. A URL é resolvida em PHP antes de qualquer HTML existir.
2. **Cada resposta é um documento completo.** O HTML sai do servidor pronto, com título, metadados e conteúdo já preenchidos.
3. **A navegação é uma nova requisição.** Links são `<a href>` e filtros são `<form method="GET">`. Nada é interceptado.

O recorte é deliberadamente pequeno: quatro rotas, uma fonte de dados, nenhum banco. A complexidade está na organização das camadas, não na quantidade de funcionalidades.

### Requisitos que o projeto atende

| Requisito | Como é atendido |
|---|---|
| Consumir uma API externa | Art Institute of Chicago, via HTTP no servidor |
| API sem autenticação | A API é pública: sem cadastro, sem chave, sem token |
| Demonstrar bem a arquitetura MPA | Front controller, roteamento no servidor, templates, zero JavaScript no cliente |
| Projeto não muito complexo | Sem banco de dados, sem framework, sem build step |
| Visual profissional | Design system próprio em CSS, descrito na seção de direção visual |

---

## A arquitetura em uma frase

> O navegador pede uma URL, o PHP decide o que ela significa, busca os dados na API, monta o HTML inteiro e devolve a página pronta.

```
┌──────────┐   GET /obras?q=monet&pagina=2   ┌─────────────────────────────┐
│ Navegador│ ───────────────────────────────▶ │ public/index.php            │
│          │                                  │ (front controller)          │
│          │                                  │          │                  │
│          │                                  │          ▼                  │
│          │                                  │      Router                 │
│          │                                  │          │                  │
│          │                                  │          ▼                  │
│          │                                  │   GalleryController         │
│          │                                  │          │                  │
│          │                                  │          ▼                  │
│          │                                  │   ArtworkRepository ──┐     │
│          │                                  │          │            │     │
│          │                                  │          ▼            ▼     │
│          │                                  │      Cache        ArticClient│───▶ api.artic.edu
│          │                                  │          │                  │
│          │                                  │          ▼                  │
│          │       HTML completo              │      View (templates)       │
│          │ ◀─────────────────────────────── │                             │
└──────────┘                                  └─────────────────────────────┘
```

Repare no que **não** está no diagrama: bundle de JavaScript, hidratação, estado de cliente, chamada XHR a partir do navegador. A ausência disso é o ponto.

---

## Ciclo de uma requisição

Tomando `GET /obras?q=monet&departamento=Painting%20and%20Sculpture%20of%20Europe&pagina=2`:

1. **Servidor web** — Apache (via `.htaccess`) ou o servidor embutido do PHP reescreve qualquer caminho para `public/index.php`. Esse é o único ponto de entrada da aplicação.
2. **Front controller** — carrega a configuração, registra o autoload e instancia o roteador.
3. **Router** — compara o caminho com o mapa de rotas e extrai parâmetros dinâmicos (`/obras/{id}`). Sem correspondência, responde 404.
4. **Controller** — valida e normaliza a entrada: termo recortado em 80 caracteres, página convertida para inteiro dentro de um intervalo, departamento conferido contra uma lista fechada.
5. **Repository** — traduz os parâmetros da aplicação para os parâmetros da API e normaliza a resposta em objetos de domínio (`Artwork`), de modo que a view nunca toca no JSON cru.
6. **Cache** — antes de qualquer chamada de rede, procura a resposta em disco. Em acerto, a requisição não sai da máquina.
7. **Client HTTP** — cURL com timeout, cabeçalhos corretos e tratamento de erro explícito.
8. **View** — o template produz a página inteira, com `htmlspecialchars` em toda interpolação.
9. **Resposta** — status, cabeçalhos e corpo. Acabou. O servidor não guarda nada sobre este usuário.

Cada passo acima é um arquivo próprio. A separação é o que torna o projeto legível para avaliação.

---

## Fonte de dados

**Art Institute of Chicago API** — `https://api.artic.edu/api/v1`

Escolhida por três motivos: é pública de verdade (não exige cadastro, chave nem cabeçalho de autorização), expõe paginação e busca de servidor prontas para uma listagem, e serve imagens em alta resolução por um servidor IIIF, o que permite um resultado visual que não parece exercício.

- Metadados sob **CC0**; o campo `description` sob **CC BY 4.0**.
- A documentação pede que o cliente se identifique no cabeçalho `AIC-User-Agent`.
- O acervo tem mais de 130 mil objetos, boa parte sem reprodução liberada. A listagem filtra por `exists: image_id` para só trazer obras com imagem.

> Atenção a uma armadilha comum: a REST Countries API, muito usada em projetos didáticos, **descontinuou as versões v1 a v4 e a v5 exige chave**. Não serve mais para o requisito de API sem autenticação.

---

## Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Linguagem | PHP 8.2+ | Tipos nomeados, `readonly`, enums e match tornam o domínio enxuto |
| Framework | nenhum | Um framework esconderia justamente o roteamento e o ciclo de requisição que o projeto quer mostrar |
| Template | PHP puro com `include` | Sem build, sem compilação de template, sem dependência |
| HTTP | extensão cURL | Já vem com o PHP; evita trazer Guzzle para três chamadas |
| Autoload | Composer (PSR-4) | Única dependência de desenvolvimento; dá para rodar sem ela com um autoloader de dez linhas |
| Cache | arquivos em `storage/cache` | Demonstra a camada sem exigir Redis ou banco |
| JavaScript no cliente | **nenhum** | É a prova da arquitetura |

Requisitos de ambiente: PHP 8.2 ou superior com as extensões `curl`, `json` e `mbstring` habilitadas. Nada além disso.

---

## Estrutura de pastas

```
front-end/mpa (multi-page-application)/
├── public/                     # única pasta exposta pelo servidor web
│   ├── index.php               # front controller
│   ├── .htaccess               # reescrita de URL (Apache)
│   └── assets/
│       ├── css/style.css
│       └── img/favicon.svg
├── src/
│   ├── Core/
│   │   ├── Router.php          # mapa de rotas e casamento de padrões
│   │   ├── Request.php         # leitura segura de $_GET e do caminho
│   │   ├── Response.php        # status, cabeçalhos, corpo
│   │   ├── View.php            # renderiza template + layout
│   │   └── FileCache.php       # cache com expiração por tempo
│   ├── Http/
│   │   ├── ArticClient.php     # cURL, timeout, cabeçalhos, erros
│   │   └── ApiException.php
│   ├── Repository/
│   │   └── ArtworkRepository.php
│   ├── helpers.php             # atalho e() para escape de saída
│   ├── Model/
│   │   ├── Artwork.php         # objeto de domínio
│   │   └── SearchResult.php    # obras + total + página + total de páginas
│   └── Controller/
│       ├── GalleryController.php
│       └── ErrorController.php
├── views/
│   ├── layout.php              # <html>, <head>, cabeçalho, rodapé
│   ├── partials/
│   │   ├── search-form.php
│   │   ├── artwork-grid.php
│   │   └── pagination.php
│   └── pages/
│       ├── home.php
│       ├── artworks.php
│       ├── artwork.php
│       ├── about.php
│       ├── 404.php
│       └── error.php
├── storage/cache/              # ignorado pelo Git, mantido com .gitkeep
├── config.php
├── composer.json
└── README.md
```

Regra que organiza tudo: **só `public/` é alcançável pelo navegador.** O resto do código fica fora da raiz do servidor. É a prática mínima de segurança para aplicações PHP e vale explicitar na defesa do projeto.

---

## Rotas

| Método | Caminho | Parâmetros de consulta | Página |
|---|---|---|---|
| GET | `/` | — | Obra em destaque do dia e entradas recentes |
| GET | `/obras` | `q`, `departamento`, `pagina` | Listagem com busca, filtro e paginação |
| GET | `/obras/{id}` | — | Ficha completa da obra |
| GET | `/sobre` | — | A arquitetura explicada, dentro da própria aplicação |
| — | qualquer outro | — | 404 |

A rota `/sobre` não é enfeite: ela coloca a justificativa arquitetural dentro do produto, o que ajuda na apresentação e mostra que a decisão foi consciente.

Os parâmetros são todos de consulta (`?q=`), nunca de corpo. Busca e filtro são operações idempotentes de leitura, então `GET` é o verbo correto — e o efeito colateral desejável é que **todo estado da interface fica na URL**: a listagem filtrada é compartilhável, indexável e funciona no botão voltar do navegador sem nenhuma linha de código.

---

## Contratos da API

### Listagem e busca

```
GET /artworks/search
```

| Parâmetro | Valor |
|---|---|
| `q` | termo digitado pelo usuário (omitir quando vazio) |
| `page` | número da página, base 1 |
| `limit` | 12 |
| `fields` | `id,title,artist_title,date_display,image_id,thumbnail` |
| `query[bool][must][0][exists][field]` | `image_id` |
| `query[bool][must][1][term][department_title.keyword]` | nome do departamento, quando houver filtro |

Resposta:

```json
{
  "pagination": { "total": 2338, "limit": 12, "current_page": 1, "total_pages": 195 },
  "data": [
    {
      "id": 16568,
      "title": "Water Lilies",
      "artist_title": "Claude Monet",
      "date_display": "1906",
      "image_id": "3c27b499-af56-f0d5-93b5-a7f2f1ad5813",
      "thumbnail": { "width": 4000, "height": 4063, "alt_text": "...", "lqip": "data:image/gif;base64,..." }
    }
  ]
}
```

Os colchetes do parâmetro `query[...]` precisam chegar literais ao servidor. Montar a query string com `http_build_query()` funciona, mas confira o resultado: codificar as chaves inteiras quebra o filtro. O caminho seguro é codificar apenas os valores.

```php
$params = [
    'q'      => $termo,
    'page'   => $pagina,
    'limit'  => self::POR_PAGINA,
    'fields' => self::CAMPOS_LISTA,
    'query[bool][must][0][exists][field]' => 'image_id',
];

if ($departamento !== null) {
    $params['query[bool][must][1][term][department_title.keyword]'] = $departamento;
}

$queryString = implode('&', array_map(
    static fn (string $chave, string $valor): string => $chave . '=' . rawurlencode($valor),
    array_keys($params),
    array_values($params),
));
```

### Detalhe

```
GET /artworks/{id}?fields=id,title,artist_title,artist_display,date_display,place_of_origin,
                          medium_display,dimensions,credit_line,department_title,
                          classification_title,style_title,is_public_domain,
                          image_id,thumbnail,term_titles,description
```

Retorna `{ "data": { ... } }`. O campo `description` vem em HTML e precisa ser limpo com `strip_tags()` antes de exibir.

### Imagens

```
https://www.artic.edu/iiif/2/{image_id}/full/{largura},/0/default.jpg
```

O IIIF entrega a largura pedida. Use 400 px na grade, 1200 px na ficha e no destaque. Pedir o tamanho certo em vez de redimensionar no CSS é o ganho de performance mais barato do projeto.

O campo `thumbnail.lqip` traz uma miniatura embutida em base64: aplicada como `background-image` do contêiner da imagem, ela preenche o espaço enquanto a foto carrega, sem uma linha de JavaScript.

> **Limitação conhecida (novembro de 2026).** O servidor IIIF em `www.artic.edu` está atrás de uma verificação anti-bot do Cloudflare. Abrir a URL da imagem direto no navegador funciona após a verificação, mas um `<img>` embutido em outro site recebe 403 e não carrega. A API JSON (`api.artic.edu`) não é afetada. Enquanto isso durar, a interface cai no placeholder LQIP: o CSS usa `img::after`, que só é renderizado em imagens que falharam, para cobrir o texto alternativo com a miniatura embutida. O `alt` continua disponível para leitores de tela.

### Departamentos

Lista fechada para o filtro, definida em `config.php` e validada no controller (nunca repasse para a API o que veio do usuário sem conferir):

```
Prints and Drawings · Photography and Media · Arts of Asia · Textiles ·
Applied Arts of Europe · Architecture and Design · Arts of the Americas ·
Painting and Sculpture of Europe · Arts of Greece, Rome, and Byzantium ·
Contemporary Art · Arts of Africa · Modern Art
```

---

## Decisões de implementação

### Front controller e reescrita

```apache
# public/.htaccess
RewriteEngine On
RewriteCond %{REQUEST_FILENAME} !-f
RewriteCond %{REQUEST_FILENAME} !-d
RewriteRule ^ index.php [QSA,L]
```

Arquivos existentes (CSS, imagens) são servidos direto; todo o resto cai no `index.php`. Com o servidor embutido do PHP, `php -S localhost:8000 -t public` já tem esse comportamento para arquivos existentes, bastando o roteamento interno cuidar do resto.

### Roteamento

Um mapa de padrão para handler, com um único parâmetro dinâmico numérico:

```php
$router->get('/',             [GalleryController::class, 'home']);
$router->get('/obras',        [GalleryController::class, 'index']);
$router->get('/obras/{id}',   [GalleryController::class, 'show']);
$router->get('/sobre',        [GalleryController::class, 'about']);
```

O casamento pode ser feito com `preg_match` sobre o padrão convertido (`{id}` vira `(?P<id>\d+)`). Dez linhas resolvem e deixam o mecanismo visível, que é o objetivo.

### Cache

Chave: hash da URL completa da API. Valor: o JSON. Expiração: 10 minutos, configurável.

Sem cache, abrir cinco páginas da listagem significaria cinco chamadas externas idênticas a cada visita. O cache também é a resposta honesta a uma das desvantagens do MPA: como quem renderiza é o servidor, é ele que paga a conta de cada navegação.

Grave o arquivo com escrita atômica (`tempnam` + `rename`) para não servir um JSON pela metade sob concorrência.

### Tratamento de erro

Três situações distintas, três respostas distintas:

| Situação | Status | Página |
|---|---|---|
| Rota inexistente ou id não numérico | 404 | `404.php` |
| API respondeu 404 para a obra | 404 | `404.php` |
| API fora do ar, timeout ou status inesperado | 502 | `error.php` |

A página de erro diz o que aconteceu e o que fazer, na voz da interface: *"O acervo não respondeu. Verifique sua conexão e tente de novo em alguns instantes."* Nada de pedido de desculpas nem de stack trace em produção.

Defina um timeout explícito no cURL (8 segundos é razoável). Sem ele, uma API lenta trava a sua página.

### Segurança

- **Escape na saída.** Toda interpolação em template passa por `htmlspecialchars($v, ENT_QUOTES, 'UTF-8')`. Vale a pena definir um atalho `e()` e usá-lo sem exceção.
- **Validação de entrada.** Página convertida com `filter_var` e limitada ao intervalo; departamento conferido contra a lista fechada; termo recortado em comprimento.
- **`description` sanitizado** com `strip_tags()` antes de exibir — é o único campo da API que chega como HTML.
- **Nada de segredo no repositório.** Aqui não há chave de API, o que elimina a classe inteira de problema. `config.php` guarda apenas porta, TTL e limites.

### Paginação

A API informa `total` e `total_pages`, mas o acervo tem mais de 130 mil objetos: oferecer 11 mil páginas não ajuda ninguém. Limite a navegação a 40 páginas e exiba uma janela de cinco números em torno da atual, com Anterior e Próxima. Os links precisam carregar os filtros vigentes.

---

## Direção visual

O resultado precisa parecer um produto, não um exercício. A direção abaixo evita tanto o visual de framework de componentes quanto o clichê "museu" de fundo creme com serifada e acento terracota.

**Referência.** O modernismo de Chicago — o New Bauhaus e o Institute of Design, parte da própria história da cidade do museu. Grade firme, cantos vivos, cor usada como sinalização e não como decoração.

**Paleta.**

| Token | Valor | Uso |
|---|---|---|
| `--papel` | `#ECEDE8` | fundo, um cinza-esverdeado frio |
| `--tinta` | `#1B2B34` | texto e faixas sólidas |
| `--tinta-suave` | `#5D6B72` | metadados e texto secundário |
| `--linha` | `#CDD0C8` | bordas de um pixel |
| `--cobalto` | `#1F4FD8` | links, botões e foco de teclado |
| `--sinal` | `#C8372A` | item ativo do menu e filtro aplicado |

**Tipografia.** Uma família só, **Archivo**, explorada no eixo de largura: títulos em `font-stretch: 112–125%` com peso 800, texto corrido na largura normal com peso 400. Duas vozes distintas sem trazer uma segunda fonte. Medida de linha abaixo de 70 caracteres.

**Layout.**

- *Home* — herói com uma obra única dentro de um passe-partout assimétrico (margem inferior maior que as laterais, como uma moldura de museu). É o único gesto ornamental da interface; o resto se mantém quieto.
- *Grade* — colunas CSS em vez de cards. Cada obra mantém a proporção real da imagem, legenda logo abaixo, sem caixa, sem borda arredondada, sem sombra. O efeito é o de uma folha de contatos, e é a escolha certa porque o conteúdo são imagens de proporções muito diferentes.
- *Ficha* — duas colunas assimétricas: imagem grande à esquerda, metadados em lista de definição à direita, fixa na rolagem em telas largas.
- *Busca* — faixa sólida em `--tinta` atravessando a largura da página, com o formulário em negativo.

**Quebras.** Grade de quatro colunas acima de 900 px, duas abaixo de 560 px; ficha e herói empilham em coluna única.

---

## Acessibilidade e SEO

Estes dois itens andam juntos num MPA, porque ambos dependem de o HTML já conter o conteúdo.

- `<title>` e `<meta name="description">` gerados por página, no servidor, a partir dos dados reais da obra ou da busca.
- Open Graph preenchido com o título e a imagem da obra, para que o link compartilhado mostre a peça.
- Marcação semântica: um `<h1>` por página, `<main>`, `<nav aria-label>`, `<article>`, listas de verdade para listas.
- `alt` das imagens vindo de `thumbnail.alt_text`, que a API já fornece descrito.
- `width`/`height` ou `aspect-ratio` em toda imagem, para não haver deslocamento de layout.
- `loading="lazy"` na grade, `fetchpriority="high"` na imagem do herói.
- Link "pular para o conteúdo" como primeiro elemento focável.
- Foco de teclado visível em cobalto, com `:focus-visible`.
- Contraste conferido: `--tinta` sobre `--papel` passa com folga em AAA.
- `prefers-reduced-motion` respeitado.

Nenhum desses itens exige JavaScript, e é esse o argumento: o MPA entrega SEO e acessibilidade como consequência da arquitetura, não como esforço adicional.

---

## Como executar

```bash
git clone https://github.com/Matheushols/puc-pos-arquitetura-software-distribuido.git
cd "puc-pos-arquitetura-software-distribuido/front-end/mpa (multi-page-application)"

composer install          # opcional: só registra o autoload PSR-4
php -S localhost:8000 -t public
```

Abra `http://localhost:8000`. É só isso: sem banco para migrar, sem `.env` para preencher, sem chave para pedir. A única exigência é acesso à internet para alcançar a API.

No Windows, o PHP baixado de windows.php.net não traz certificados raiz para o cURL e toda chamada HTTPS falha (a aplicação responde 502). Baixe o [cacert.pem](https://curl.se/ca/cacert.pem) e aponte `curl.cainfo` para ele no `php.ini`. Pacotes como XAMPP e Laragon já vêm configurados.

Com Apache, aponte o DocumentRoot para `public/` e garanta `AllowOverride All` para que o `.htaccess` valha.

---

## Testes

Testes unitários com PHPUnit 11, sem acesso à rede:

```bash
composer install
composer test
```

| Suíte | O que garante |
|---|---|
| `tests/Core` | Casamento de rotas e parâmetro `{id}`, leitura segura da query, cache com expiração e escrita atômica, layout, parciais e escape |
| `tests/Http` | Colchetes literais nas chaves e valores codificados; falha de conexão vira `ApiException` |
| `tests/Model` | Normalização do JSON, URL IIIF, proporção da imagem, limpeza do `description`, janela de paginação |
| `tests/Repository` | Contrato de parâmetros enviado à API, teto de 40 páginas, JSON inválido |
| `tests/Controller` | Título e metadados por página, filtros na URL da paginação, departamento fora da lista, página inválida, 404, 502 e ausência de `<script>` |

O repositório e os controllers são testados com respostas fixas gravadas no cache sob a URL exata que a aplicação deve pedir, e o cliente aponta para uma porta local fechada. Se o código montar uma URL diferente do contrato, o teste tenta a rede e falha.

O `phpunit.xml` trata warnings, notices e deprecations como falha, o que cobre o critério de pronto sobre avisos do PHP.

---

## Como comprovar que é um MPA

Roteiro curto para a apresentação, e o motivo de o projeto existir:

1. **Veja o código-fonte** (`Ctrl+U`) em qualquer página de obra. Título, nome do artista, técnica e dimensões estão no HTML que veio do servidor. Numa SPA, esse mesmo código-fonte traria uma `<div id="root">` vazia.
2. **Desative o JavaScript** nas configurações do navegador e navegue. Busca, filtro, paginação e ficha continuam funcionando — porque nada ali depende de script.
3. **Abra a aba Rede** e clique em um link. Aparece uma requisição do tipo `document`, com o HTML inteiro na resposta. Numa SPA apareceria uma chamada `fetch` devolvendo JSON.
4. **Olhe o terminal** onde o PHP está rodando: cada clique gera uma linha de log no servidor. A navegação passa por ele, sempre.
5. **Copie a URL de uma busca filtrada** e abra em outra janela. O estado volta igual, porque ele mora na URL.

---

## Vantagens e custos desta arquitetura

Apresentar os dois lados é parte do trabalho de arquitetura. Nenhuma abordagem é superior em abstrato; o que existe é adequação ao problema.

**O que se ganha**

- **Indexação.** O buscador recebe HTML semântico com o conteúdo dentro. É a vantagem histórica do SSR sobre a SPA, e aqui ela é verificável no código-fonte.
- **Tempo até a interatividade.** Não há bundle para baixar, interpretar e hidratar antes de a página servir para alguma coisa. O primeiro byte útil é também o conteúdo final.
- **Simplicidade operacional.** Sem build, sem passo de deploy de front separado, sem versionamento de bundle. Um servidor PHP e pronto.
- **Resiliência.** Funciona sem JavaScript, em conexões ruins e em navegadores antigos.

**O que se paga**

- **Recarga completa.** Cada navegação descarta a página atual e monta outra. A fluidez de uma SPA não está aqui, e em uma aplicação com muita interação por tela isso pesaria.
- **Carga no servidor.** Quem renderiza é a máquina do servidor, não a do usuário. Com tráfego alto, isso vira custo de infraestrutura — e por isso o cache não é opcional.
- **Reaproveitamento de interface.** Parciais em PHP resolvem o básico, mas não chegam perto da componentização de um framework moderno, com estado encapsulado e ciclo de vida.
- **Latência acumulada.** Cada página espera a API. A arquitetura é tão rápida quanto o serviço do qual depende, o que torna o timeout e o cache decisões de arquitetura, não detalhes.

A conclusão prática: para um catálogo público, de leitura predominante e que precisa ser encontrado por buscadores, o MPA é a escolha certa. Para um painel administrativo com formulários encadeados e atualização constante de estado, não seria.

---

## Escopo

**Dentro**

- Quatro rotas, renderizadas no servidor
- Busca textual, filtro por departamento e paginação, todos via `GET`
- Ficha de obra com metadados completos e imagem em alta resolução
- Cache em arquivo com expiração
- Páginas de 404 e de erro de API
- CSS próprio, responsivo e acessível

**Fora**

- Autenticação, cadastro e qualquer área logada
- Banco de dados
- Favoritos ou qualquer estado por usuário
- Qualquer JavaScript no cliente
- Testes automatizados de interface

**Evoluções possíveis**, se houver tempo e vontade de comparar arquiteturas:

- Medir Lighthouse nesta versão e em uma reimplementação SPA do mesmo escopo, e discutir a diferença em LCP e TTI
- `Cache-Control` e `ETag` nas respostas HTML, para somar cache de navegador ao cache de servidor
- `sitemap.xml` gerado dinamicamente, que só faz sentido porque as páginas são indexáveis

---

## Critérios de pronto

- [ ] Todas as quatro rotas respondem com HTML completo e status correto
- [ ] Nenhum arquivo `.js` é carregado em qualquer página
- [ ] A aplicação funciona com o JavaScript desativado no navegador
- [ ] Busca, filtro e página sobrevivem a um recarregamento e são compartilháveis por URL
- [ ] Toda saída em template passa por escape
- [ ] 404 e erro de API têm páginas próprias, testadas (derrube a rede para ver a segunda)
- [ ] Nenhum aviso ou notice do PHP com `display_errors` ligado
- [ ] Layout íntegro em 360 px, 768 px e 1440 px
- [ ] Navegação completa por teclado, com foco sempre visível
- [ ] Lighthouse acima de 95 em Performance, Acessibilidade e SEO
- [ ] `storage/cache` versionado vazio, com `.gitkeep`, e ignorado no `.gitignore`
- [ ] README na raiz explicando arquitetura e execução

---

## Licença e créditos

Código sob licença MIT.

Dados e imagens pertencem ao **Art Institute of Chicago** e são acessados por sua API pública. Os metadados estão sob CC0; o campo `description`, sob CC BY 4.0. Este é um projeto acadêmico, sem qualquer vínculo com a instituição.

Documentação da API: <https://api.artic.edu/docs/>
