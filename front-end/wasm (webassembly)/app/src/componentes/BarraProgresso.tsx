import styles from './BarraProgresso.module.css';

interface Propriedades {
  ativa: boolean;
}

/**
 * Indeterminate bar on the top edge of the image: the visible proof that the
 * page did not freeze while the worker computes. Under reduced motion it is
 * replaced by a status line.
 */
export function BarraProgresso({ ativa }: Propriedades) {
  return (
    <div className={styles.progresso} role="status" aria-live="polite">
      {ativa && (
        <>
          <span className={styles.barra} aria-hidden="true" />
          <span className={styles.texto}>Processando…</span>
        </>
      )}
    </div>
  );
}
