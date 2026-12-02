import { OPERACOES } from '../operacoes/catalogo';
import type { Operacao } from '../tipos';
import styles from './ListaOperacoes.module.css';

interface Propriedades {
  selecionada: Operacao;
  aoSelecionar: (operacao: Operacao) => void;
}

export function ListaOperacoes({ selecionada, aoSelecionar }: Propriedades) {
  return (
    <fieldset className={styles.lista}>
      <legend className={styles.titulo}>Operações</legend>
      {OPERACOES.map((operacao) => (
        <label key={operacao.id} className={styles.item}>
          <input
            type="radio"
            name="operacao"
            value={operacao.id}
            checked={operacao.id === selecionada}
            onChange={() => aoSelecionar(operacao.id)}
          />
          {operacao.nome}
        </label>
      ))}
    </fieldset>
  );
}
