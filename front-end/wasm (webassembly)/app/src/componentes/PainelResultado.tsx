import { formatarDimensoes, formatarMegapixels, formatarMilissegundos, formatarRazao } from '../medicao/formato';
import type { TemposPorMotor } from '../tipos';
import styles from './PainelResultado.module.css';

interface Propriedades {
  largura: number;
  altura: number;
  tempos: TemposPorMotor;
}

/**
 * Permanent bottom bar. In a tool whose subject is performance the number
 * must always be visible, not hidden behind a click.
 */
export function PainelResultado({ largura, altura, tempos }: Propriedades) {
  const megapixels = (largura * altura) / 1_000_000;
  const { typescript, webassembly } = tempos;
  return (
    <p className={styles.painel} aria-live="polite">
      <span>{formatarMegapixels(megapixels)}</span>
      <span className={styles.suave}>{formatarDimensoes(largura, altura)}</span>
      {typescript !== undefined && <span>TypeScript {formatarMilissegundos(typescript)}</span>}
      {webassembly !== undefined && <span>WebAssembly {formatarMilissegundos(webassembly)}</span>}
      {typescript !== undefined && webassembly !== undefined && (
        <span title="Tempo do TypeScript dividido pelo do WebAssembly">{formatarRazao(typescript / webassembly)}</span>
      )}
    </p>
  );
}
