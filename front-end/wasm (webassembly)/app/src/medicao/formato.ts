const NUMERO_UMA_CASA = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const NUMERO_INTEIRO = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 0 });

export function formatarMegapixels(megapixels: number): string {
  return `${NUMERO_UMA_CASA.format(megapixels)} MP`;
}

export function formatarDimensoes(largura: number, altura: number): string {
  return `${NUMERO_INTEIRO.format(largura)} × ${NUMERO_INTEIRO.format(altura)}`;
}
