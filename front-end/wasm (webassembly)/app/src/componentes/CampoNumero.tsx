import { useState } from 'react';
import styles from './CampoNumero.module.css';

interface Propriedades {
  rotulo: string;
  valor: number;
  minimo: number;
  maximo: number;
  aoMudar: (valor: number) => void;
}

/**
 * Integer field that lets the user type freely and only commits, clamped,
 * on blur or Enter. Clamping on every keystroke would turn an emptied field
 * into the minimum and make "12" impossible to type over "8".
 */
export function CampoNumero({ rotulo, valor, minimo, maximo, aoMudar }: Propriedades) {
  const [rascunho, setRascunho] = useState<string | null>(null);

  function confirmar() {
    if (rascunho === null) return;
    const numero = Number.parseInt(rascunho, 10);
    setRascunho(null);
    if (Number.isNaN(numero)) return;
    const limitado = Math.min(Math.max(numero, minimo), maximo);
    if (limitado !== valor) aoMudar(limitado);
  }

  return (
    <label className={styles.campo}>
      <span>{rotulo}</span>
      <input
        type="number"
        inputMode="numeric"
        min={minimo}
        max={maximo}
        step={1}
        value={rascunho ?? valor}
        onChange={(evento) => setRascunho(evento.target.value)}
        onBlur={confirmar}
        onKeyDown={(evento) => {
          if (evento.key === 'Enter') confirmar();
        }}
      />
      <span className="somente-leitor-tela">
        de {minimo} a {maximo}
      </span>
    </label>
  );
}
