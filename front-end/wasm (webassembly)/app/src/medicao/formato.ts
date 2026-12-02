const NUMERO_UMA_CASA = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const NUMERO_DUAS_CASAS = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const NUMERO_INTEIRO = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 0 });

export function formatarMegapixels(megapixels: number): string {
  return `${NUMERO_UMA_CASA.format(megapixels)} MP`;
}

export function formatarDimensoes(largura: number, altura: number): string {
  return `${NUMERO_INTEIRO.format(largura)} × ${NUMERO_INTEIRO.format(altura)}`;
}

/** Precision shrinks as the value grows: 0,42 ms, 12,5 ms, 2.840 ms. */
export function formatarMilissegundos(milissegundos: number): string {
  if (milissegundos < 10) return `${NUMERO_DUAS_CASAS.format(milissegundos)} ms`;
  if (milissegundos < 100) return `${NUMERO_UMA_CASA.format(milissegundos)} ms`;
  return `${NUMERO_INTEIRO.format(milissegundos)} ms`;
}

/** How many times faster the second is than the first: 13,3×. */
export function formatarRazao(razao: number): string {
  return `${NUMERO_UMA_CASA.format(razao)}×`;
}
