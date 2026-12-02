import { formatarDimensoes, formatarMegapixels, formatarMilissegundos } from '../medicao/formato';
import styles from './PainelResultado.module.css';

interface Propriedades {
  largura: number;
  altura: number;
  tempoMs: number | null;
}

/**
 * Permanent bottom bar. In a tool whose subject is performance the number
 * must always be visible, not hidden behind a click.
 */
export function PainelResultado({ largura, altura, tempoMs }: Propriedades) {
  const megapixels = (largura * altura) / 1_000_000;
  return (
    <p className={styles.painel} aria-live="polite">
      <span>{formatarMegapixels(megapixels)}</span>
      <span className={styles.suave}>{formatarDimensoes(largura, altura)}</span>
      {tempoMs !== null && <span>TypeScript {formatarMilissegundos(tempoMs)}</span>}
    </p>
  );
}
