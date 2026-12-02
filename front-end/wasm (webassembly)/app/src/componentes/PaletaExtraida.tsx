import { formatarHexadecimal } from '../operacoes/montarPaleta';
import type { CorDominante } from '../tipos';
import styles from './PaletaExtraida.module.css';

const PERCENTUAL = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 1 });

interface Propriedades {
  cores: CorDominante[];
}

/** Dominant colours, most common first, with their share of the image. */
export function PaletaExtraida({ cores }: Propriedades) {
  return (
    <section className={styles.paleta} aria-labelledby="titulo-paleta">
      <h2 id="titulo-paleta" className={styles.titulo}>
        Cores dominantes
      </h2>
      <ol className={styles.lista}>
        {cores.map((cor, posicao) => {
          const hexadecimal = formatarHexadecimal(cor);
          return (
            <li key={posicao} className={styles.cor}>
              <span className={styles.amostra} style={{ background: hexadecimal }} aria-hidden="true" />
              <span className={styles.codigo}>{hexadecimal}</span>
              <span className={styles.proporcao}>{formatarProporcao(cor.proporcao)}</span>
            </li>
          );
        })}
      </ol>
    </section>
  );
}

/** A group with a handful of pixels would read as 0 %, which looks like an error. */
function formatarProporcao(proporcao: number): string {
  return proporcao < 0.001 ? `< ${PERCENTUAL.format(0.001)}` : PERCENTUAL.format(proporcao);
}
