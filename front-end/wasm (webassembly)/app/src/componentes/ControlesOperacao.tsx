import { RAIO_MAXIMO } from '../operacoes/desfocar';
import { CORES_MAXIMAS } from '../operacoes/extrairPaleta';
import type { Motor, Operacao, Parametros } from '../tipos';
import styles from './ControlesOperacao.module.css';

const MOTORES: readonly { id: Motor; nome: string }[] = [
  { id: 'typescript', nome: 'TypeScript' },
  { id: 'webassembly', nome: 'WebAssembly' },
];

interface Propriedades {
  operacao: Operacao;
  parametros: Parametros;
  aoMudarParametros: (parametros: Parametros) => void;
  motor: Motor;
  aoMudarMotor: (motor: Motor) => void;
  podeAplicar: boolean;
  processando: boolean;
  aoAplicar: () => void;
  aoCancelar: () => void;
}

export function ControlesOperacao({
  operacao,
  parametros,
  aoMudarParametros,
  motor,
  aoMudarMotor,
  podeAplicar,
  processando,
  aoAplicar,
  aoCancelar,
}: Propriedades) {
  return (
    <div className={styles.controles}>
      <h2 className={styles.titulo}>Parâmetros</h2>

      {operacao === 'desfoque' && (
        <label className={styles.campo}>
          <span className={styles.rotulo}>Raio</span>
          <input
            type="number"
            min={1}
            max={RAIO_MAXIMO}
            value={parametros.raio}
            onChange={(evento) =>
              aoMudarParametros({ ...parametros, raio: limitar(evento.target.valueAsNumber, 1, RAIO_MAXIMO) })
            }
          />
        </label>
      )}

      {operacao === 'paleta' && (
        <label className={styles.campo}>
          <span className={styles.rotulo}>Cores</span>
          <input
            type="number"
            min={2}
            max={CORES_MAXIMAS}
            value={parametros.cores}
            onChange={(evento) =>
              aoMudarParametros({ ...parametros, cores: limitar(evento.target.valueAsNumber, 2, CORES_MAXIMAS) })
            }
          />
        </label>
      )}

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

      {processando ? (
        <button type="button" className={styles.cancelar} onClick={aoCancelar}>
          Cancelar
        </button>
      ) : (
        <button type="button" className={styles.aplicar} onClick={aoAplicar} disabled={!podeAplicar}>
          Aplicar
        </button>
      )}
    </div>
  );
}

function limitar(valor: number, minimo: number, maximo: number): number {
  if (Number.isNaN(valor)) return minimo;
  return Math.min(Math.max(Math.round(valor), minimo), maximo);
}
