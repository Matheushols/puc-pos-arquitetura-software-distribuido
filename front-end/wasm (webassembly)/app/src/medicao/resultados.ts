import type { Operacao } from '../tipos';
import { CASOS_DE_TESTE, TAMANHOS_DE_TESTE } from './executor';
import { formatarMilissegundos, formatarRazao } from './formato';
import type { TamanhoModulo } from './modulo';
import type { Caminho, ResultadoMedicao } from './tipos';

export type TabelaResultados = ReadonlyMap<string, ResultadoMedicao>;

export function chaveResultado(operacao: Operacao, tamanho: string, caminho: Caminho): string {
  return `${operacao}|${tamanho}|${caminho}`;
}

export function registrarResultado(tabela: TabelaResultados, resultado: ResultadoMedicao): TabelaResultados {
  const nova = new Map(tabela);
  nova.set(chaveResultado(resultado.operacao, resultado.tamanho, resultado.caminho), resultado);
  return nova;
}

export function buscarResultado(
  tabela: TabelaResultados,
  operacao: Operacao,
  tamanho: string,
  caminho: Caminho,
): ResultadoMedicao | undefined {
  return tabela.get(chaveResultado(operacao, tamanho, caminho));
}

/** How many times faster WebAssembly is than TypeScript; below 1 it lost. */
export function calcularGanho(tabela: TabelaResultados, operacao: Operacao, tamanho: string): number | null {
  const typescript = buscarResultado(tabela, operacao, tamanho, 'typescript');
  const webassembly = buscarResultado(tabela, operacao, tamanho, 'webassembly');
  if (!typescript || !webassembly) return null;
  return typescript.medianaMs / webassembly.medianaMs;
}

export const ROTULOS_CAMINHO: Record<Caminho, string> = {
  typescript: 'TypeScript',
  webassembly: 'WebAssembly',
  servidor: 'Servidor',
};

/**
 * WebAssembly and the server show their split, computation + crossing,
 * since where the time goes is the point of the comparison.
 */
export function descreverResultado(resultado: ResultadoMedicao | undefined): string {
  if (!resultado) return '—';
  const total = formatarMilissegundos(resultado.medianaMs);
  if (resultado.caminho === 'typescript') return total;
  return `${total} (${formatarMilissegundos(resultado.calculoMs)} + ${formatarMilissegundos(resultado.travessiaMs)})`;
}

/** The module's weight as one Markdown line, next to the table. */
export function formatarModuloMarkdown({ brutoBytes, gzipBytes }: TamanhoModulo): string {
  const kilobytes = (bytes: number) => `${(bytes / 1024).toFixed(1).replace('.', ',')} KB`;
  return `Módulo .wasm: ${kilobytes(brutoBytes)} sem compressão, ${kilobytes(gzipBytes)} com gzip.`;
}

/** The table as Markdown, ready to paste into the README. */
export function formatarTabelaMarkdown(tabela: TabelaResultados, caminhos: readonly Caminho[]): string {
  const cabecalho = ['Operação', 'Tamanho', ...caminhos.map((caminho) => ROTULOS_CAMINHO[caminho]), 'Ganho'];
  const linhas = [cabecalho, cabecalho.map(() => '---')];
  for (const caso of CASOS_DE_TESTE) {
    for (const tamanho of TAMANHOS_DE_TESTE) {
      const ganho = calcularGanho(tabela, caso.operacao, tamanho.rotulo);
      linhas.push([
        caso.rotulo,
        tamanho.rotulo,
        ...caminhos.map((caminho) => descreverResultado(buscarResultado(tabela, caso.operacao, tamanho.rotulo, caminho))),
        ganho === null ? '—' : formatarRazao(ganho),
      ]);
    }
  }
  return linhas.map((linha) => `| ${linha.join(' | ')} |`).join('\n');
}
