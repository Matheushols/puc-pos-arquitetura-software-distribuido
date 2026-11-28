export const ARQUITETURA_ATUAL = "ssg";

const FAIXAS_ONDE = [
  { chave: "servidor", rotulo: "servidor" },
  { chave: "cliente", rotulo: "cliente" },
];

const FAIXAS_QUANDO = [
  { chave: "build", rotulo: "build" },
  { chave: "requisicao", rotulo: "requisição" },
  { chave: "navegacao", rotulo: "navegação" },
];

// On wide screens "onde" runs across and "quando" runs down. On narrow screens the axes
// swap, so the three moments of time spread over the height instead of being squeezed.
export const ORIENTACOES = {
  paisagem: {
    dimensoes: { largura: 1000, altura: 520, margem: { topo: 90, direita: 60, base: 40, esquerda: 190 } },
    horizontal: { nome: "onde", faixas: FAIXAS_ONDE, posicoes: { servidor: 0.28, cliente: 0.75 } },
    vertical: { nome: "quando", faixas: FAIXAS_QUANDO, posicoes: { build: 0.12, requisicao: 0.5, navegacao: 0.88 } },
    chegadaDoVisitante: 0.31,
  },
  retrato: {
    dimensoes: { largura: 480, altura: 560, margem: { topo: 80, direita: 30, base: 30, esquerda: 100 } },
    horizontal: { nome: "quando", faixas: FAIXAS_QUANDO, posicoes: { build: 0.15, requisicao: 0.5, navegacao: 0.85 } },
    vertical: { nome: "onde", faixas: FAIXAS_ONDE, posicoes: { servidor: 0.25, cliente: 0.75 } },
    chegadaDoVisitante: 0.4,
  },
};

// Two architectures can share a cell (MPA and SSR both render on the server at request
// time), so each point carries a signed offset, in steps, along the "onde" axis.
const PASSO_DE_DESLOCAMENTO = 0.11;

export const POSICOES_POR_ARQUITETURA = {
  mpa: [{ onde: "servidor", quando: "requisicao", deslocamento: -1 }],
  spa: [{ onde: "cliente", quando: "navegacao", deslocamento: 1 }],
  ssr: [
    // In landscape the link to the second SSR point leaves through the label's spot, so it sits above.
    { onde: "servidor", quando: "requisicao", deslocamento: 1, rotuloAcimaEm: "paisagem" },
    { onde: "cliente", quando: "navegacao", deslocamento: -1 },
  ],
  ssg: [{ onde: "servidor", quando: "build", deslocamento: 0 }],
};

export function calcularX(orientacao, fracao) {
  const { largura, margem } = ORIENTACOES[orientacao].dimensoes;
  return margem.esquerda + fracao * (largura - margem.esquerda - margem.direita);
}

export function calcularY(orientacao, fracao) {
  const { altura, margem } = ORIENTACOES[orientacao].dimensoes;
  return margem.topo + fracao * (altura - margem.topo - margem.base);
}

function calcularFracoes(orientacao, { onde, quando, deslocamento }) {
  const { horizontal, vertical } = ORIENTACOES[orientacao];
  const eixoOnde = horizontal.nome === "onde" ? horizontal : vertical;
  const eixoQuando = horizontal.nome === "quando" ? horizontal : vertical;

  return {
    fracaoOnde: eixoOnde.posicoes[onde] + deslocamento * PASSO_DE_DESLOCAMENTO,
    fracaoQuando: eixoQuando.posicoes[quando],
    ondeEstaNaHorizontal: eixoOnde === horizontal,
  };
}

export function calcularPonto(orientacao, posicao) {
  const { fracaoOnde, fracaoQuando, ondeEstaNaHorizontal } = calcularFracoes(orientacao, posicao);
  const [fracaoX, fracaoY] = ondeEstaNaHorizontal ? [fracaoOnde, fracaoQuando] : [fracaoQuando, fracaoOnde];

  return {
    x: calcularX(orientacao, fracaoX),
    y: calcularY(orientacao, fracaoY),
    rotuloAcima: posicao.rotuloAcimaEm === orientacao,
  };
}
