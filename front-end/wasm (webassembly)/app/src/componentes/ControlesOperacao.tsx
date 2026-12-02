import { RAIO_MAXIMO } from '../operacoes/desfocar';
import { CORES_MAXIMAS } from '../operacoes/extrairPaleta';
import type { Motor, Operacao, Parametros } from '../tipos';
import { CampoNumero } from './CampoNumero';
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
  naThreadPrincipal: boolean;
  aoMudarThreadPrincipal: (ativo: boolean) => void;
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
  naThreadPrincipal,
  aoMudarThreadPrincipal,
  podeAplicar,
  processando,
  aoAplicar,
  aoCancelar,
}: Propriedades) {
  return (
    <div className={styles.controles}>
      <h2 className={styles.titulo}>Parâmetros</h2>

      {operacao === 'desfoque' && (
        <CampoNumero
          rotulo="Raio"
          valor={parametros.raio}
          minimo={1}
          maximo={RAIO_MAXIMO}
          aoMudar={(raio) => aoMudarParametros({ ...parametros, raio })}
        />
      )}

      {operacao === 'paleta' && (
        <CampoNumero
          rotulo="Cores"
          valor={parametros.cores}
          minimo={2}
          maximo={CORES_MAXIMAS}
          aoMudar={(cores) => aoMudarParametros({ ...parametros, cores })}
        />
      )}

      <fieldset className={styles.grupo} disabled={naThreadPrincipal}>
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

      <label className={styles.opcao}>
        <input
          type="checkbox"
          checked={naThreadPrincipal}
          disabled={processando}
          onChange={(evento) => aoMudarThreadPrincipal(evento.target.checked)}
        />
        Rodar na thread principal
      </label>
      {naThreadPrincipal && (
        <p className={styles.nota}>
          Demonstração: roda o TypeScript sem o worker. Durante o cálculo a página congela e nem o cancelar responde.
        </p>
      )}

      {/* One element whose role flips, so keyboard focus survives the switch
          between Aplicar and Cancelar instead of falling back to the page. */}
      <button
        type="button"
        className={processando ? styles.cancelar : styles.aplicar}
        onClick={processando ? aoCancelar : aoAplicar}
        disabled={processando ? naThreadPrincipal : !podeAplicar}
      >
        {processando ? 'Cancelar' : 'Aplicar'}
      </button>
    </div>
  );
}
