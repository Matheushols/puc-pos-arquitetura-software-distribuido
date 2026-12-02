import styles from './MensagemErro.module.css';

interface Propriedades {
  mensagem: string;
  aoFechar: () => void;
}

export function MensagemErro({ mensagem, aoFechar }: Propriedades) {
  return (
    <div className={styles.erro} role="alert">
      <p className={styles.texto}>{mensagem}</p>
      <button type="button" className={styles.fechar} onClick={aoFechar} aria-label="Fechar aviso">
        ×
      </button>
    </div>
  );
}
