import estilos from './SetaRolagem.module.css';

interface PropriedadesSeta {
  direcao: 1 | -1;
  rotulo: string;
  desabilitada: boolean;
  aoClicar: () => void;
}

export function SetaRolagem({ direcao, rotulo, desabilitada, aoClicar }: PropriedadesSeta) {
  return (
    <button
      type="button"
      className={`${estilos.seta} ${direcao === 1 ? estilos.direita : estilos.esquerda}`}
      aria-label={rotulo}
      disabled={desabilitada}
      onClick={aoClicar}
    >
      <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
        <path
          d={direcao === 1 ? 'M9 5l7 7-7 7' : 'M15 5l-7 7 7 7'}
          fill="none"
          stroke="currentColor"
          strokeWidth="2.2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    </button>
  );
}
