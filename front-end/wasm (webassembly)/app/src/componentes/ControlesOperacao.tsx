import styles from './ControlesOperacao.module.css';

interface Propriedades {
  podeAplicar: boolean;
  aoAplicar: () => void;
}

export function ControlesOperacao({ podeAplicar, aoAplicar }: Propriedades) {
  return (
    <div className={styles.controles}>
      <h2 className={styles.titulo}>Parâmetros</h2>
      <button type="button" className={styles.aplicar} onClick={aoAplicar} disabled={!podeAplicar}>
        Aplicar
      </button>
    </div>
  );
}
