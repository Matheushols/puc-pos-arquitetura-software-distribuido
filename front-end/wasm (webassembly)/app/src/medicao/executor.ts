/*
 * The measurement battery: every operation, at every size, on every path,
 * repeated, with the warm-up run discarded and the median reported.
 *
 * - The first run pays for JavaScript JIT warm-up and for WebAssembly tier-up
 *   (V8 first runs baseline code, then optimised code), so it is dropped.
 * - Median, not mean: one garbage collection in the middle of a run would
 *   drag the mean.
 * - The clock lives inside the worker and wraps processing only.
 */
import type { Remote } from 'comlink';
import { aguardarOuCancelar } from '../worker/conexao';
import type { Processador } from '../worker/processador';
import type { Amostra, Caminho, CasoMedicao, ResultadoMedicao, TamanhoTeste } from './tipos';

export const TAMANHOS_DE_TESTE: readonly TamanhoTeste[] = [
  { rotulo: '1 MP', largura: 1152, altura: 864 },
  { rotulo: '6 MP', largura: 3000, altura: 2000 },
  { rotulo: '12 MP', largura: 4000, altura: 3000 },
];

export const CASOS_DE_TESTE: readonly CasoMedicao[] = [
  { operacao: 'cinza', rotulo: 'Tons de cinza', parametros: { raio: 8, cores: 8 } },
  { operacao: 'desfoque', rotulo: 'Desfoque, raio 8', parametros: { raio: 8, cores: 8 } },
  { operacao: 'paleta', rotulo: 'Paleta, 8 cores', parametros: { raio: 8, cores: 8 } },
];

/** One warm-up run, discarded, plus five measured ones. */
export const EXECUCOES_DESCARTADAS = 1;
export const EXECUCOES_MEDIDAS = 5;

export function calcularMediana(valores: readonly number[]): number {
  if (valores.length === 0) return Number.NaN;
  const ordenados = [...valores].sort((a, b) => a - b);
  const meio = Math.floor(ordenados.length / 2);
  return ordenados.length % 2 === 1 ? ordenados[meio]! : (ordenados[meio - 1]! + ordenados[meio]!) / 2;
}

export function descartarAquecimento<T>(amostras: readonly T[]): T[] {
  return amostras.slice(EXECUCOES_DESCARTADAS);
}

export function resumirAmostras(caso: CasoMedicao, tamanho: TamanhoTeste, caminho: Caminho, amostras: readonly Amostra[]): ResultadoMedicao {
  const validas = descartarAquecimento(amostras);
  return {
    operacao: caso.operacao,
    tamanho: tamanho.rotulo,
    caminho,
    medianaMs: calcularMediana(validas.map((amostra) => amostra.totalMs)),
    calculoMs: calcularMediana(validas.map((amostra) => amostra.calculoMs)),
    travessiaMs: calcularMediana(validas.map((amostra) => amostra.travessiaMs)),
    amostrasMs: validas.map((amostra) => amostra.totalMs),
  };
}

export interface Progresso {
  concluidas: number;
  total: number;
  descricao: string;
}

interface OpcoesBateria {
  processador: Remote<Processador>;
  caminhos: readonly Caminho[];
  aoProgredir: (progresso: Progresso) => void;
  aoMedir: (resultado: ResultadoMedicao) => void;
  sinal: AbortSignal;
}

/** Runs the whole battery; each combination is reported as soon as it is measured. */
export async function executarBateria({ processador, caminhos, aoProgredir, aoMedir, sinal }: OpcoesBateria): Promise<void> {
  const total = TAMANHOS_DE_TESTE.length * CASOS_DE_TESTE.length * caminhos.length;
  let concluidas = 0;

  for (const tamanho of TAMANHOS_DE_TESTE) {
    sinal.throwIfAborted();
    aoProgredir({ concluidas, total, descricao: `Gerando imagem de ${tamanho.rotulo}` });
    await aguardarOuCancelar(processador.prepararImagemTeste(tamanho.largura, tamanho.altura), sinal);

    for (const caso of CASOS_DE_TESTE) {
      for (const caminho of caminhos) {
        aoProgredir({ concluidas, total, descricao: `${caso.rotulo} · ${tamanho.rotulo} · ${caminho}` });
        const amostras: Amostra[] = [];
        for (let execucao = 0; execucao < EXECUCOES_DESCARTADAS + EXECUCOES_MEDIDAS; execucao++) {
          amostras.push(await aguardarOuCancelar(processador.amostrar(caso.operacao, caminho, caso.parametros), sinal));
        }
        aoMedir(resumirAmostras(caso, tamanho, caminho, amostras));
        concluidas++;
      }
    }
  }
  aoProgredir({ concluidas, total, descricao: 'Bateria concluída' });
}
