export const ARQUITETURA_ATUAL = "ssg";

export const DIMENSOES = {
  largura: 1000,
  altura: 520,
  margem: { topo: 90, direita: 60, base: 40, esquerda: 190 },
};

export const COLUNAS_ONDE = [
  { chave: "servidor", rotulo: "servidor", posicao: 0.28 },
  { chave: "cliente", rotulo: "cliente", posicao: 0.75 },
];

export const LINHAS_QUANDO = [
  { chave: "build", rotulo: "build", posicao: 0.12 },
  { chave: "requisicao", rotulo: "requisição", posicao: 0.5 },
  { chave: "navegacao", rotulo: "navegação", posicao: 0.88 },
];

// The visitor only exists from the request onwards; this line separates SSG from the rest.
export const POSICAO_CHEGADA_DO_VISITANTE = 0.31;

// Two architectures can share a cell (MPA and SSR both render on the server at request
// time), so each point carries a signed offset, in steps, away from the cell center.
const PASSO_DE_DESLOCAMENTO = 0.11;

export const POSICOES_POR_ARQUITETURA = {
  mpa: [{ onde: "servidor", quando: "requisicao", deslocamento: -1 }],
  spa: [{ onde: "cliente", quando: "navegacao", deslocamento: 1 }],
  ssr: [
    // The link to the second SSR point leaves downwards to the right, so this label sits above.
    { onde: "servidor", quando: "requisicao", deslocamento: 1, rotuloAcima: true },
    { onde: "cliente", quando: "navegacao", deslocamento: -1 },
  ],
  ssg: [{ onde: "servidor", quando: "build", deslocamento: 0 }],
};

function encontrarPosicao(eixo, chave) {
  return eixo.find((item) => item.chave === chave).posicao;
}

function larguraDoPlano() {
  return DIMENSOES.largura - DIMENSOES.margem.esquerda - DIMENSOES.margem.direita;
}

function alturaDoPlano() {
  return DIMENSOES.altura - DIMENSOES.margem.topo - DIMENSOES.margem.base;
}

export function calcularX(fracao) {
  return DIMENSOES.margem.esquerda + fracao * larguraDoPlano();
}

export function calcularY(fracao) {
  return DIMENSOES.margem.topo + fracao * alturaDoPlano();
}

export function calcularPonto({ onde, quando, deslocamento, rotuloAcima = false }) {
  const fracaoOnde = encontrarPosicao(COLUNAS_ONDE, onde) + deslocamento * PASSO_DE_DESLOCAMENTO;
  const fracaoQuando = encontrarPosicao(LINHAS_QUANDO, quando);

  return { x: calcularX(fracaoOnde), y: calcularY(fracaoQuando), rotuloAcima };
}
