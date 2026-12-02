import type { Motor } from '../tipos';
import styles from './ControlesOperacao.module.css';

const MOTORES: readonly { id: Motor; nome: string }[] = [
  { id: 'typescript', nome: 'TypeScript' },
  { id: 'webassembly', nome: 'WebAssembly' },
];

interface Propriedades {
  motor: Motor;
  aoMudarMotor: (motor: Motor) => void;
  podeAplicar: boolean;
  aoAplicar: () => void;
}

export function ControlesOperacao({ motor, aoMudarMotor, podeAplicar, aoAplicar }: Propriedades) {
  return (
    <div className={styles.controles}>
      <h2 className={styles.titulo}>Parâmetros</h2>

      <fieldset className={styles.grupo}>
        <legend className={styles.rotulo}>Motor</legend>
        {MOTORES.map((opcao) => (
          <label key={opcao.id} className={styles.opcao}>
            <input
              type="radio"
              name="motor"
              value={opcao.id}
              checked={opcao.id === motor}
              onChange={() => aoMudarMotor(opcao.id)}
            />
            {opcao.nome}
          </label>
        ))}
      </fieldset>

      <button type="button" className={styles.aplicar} onClick={aoAplicar} disabled={!podeAplicar}>
        Aplicar
      </button>
    </div>
  );
}
