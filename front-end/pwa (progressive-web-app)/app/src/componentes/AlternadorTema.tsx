import { useTema } from '../hooks/useTema';
import estilos from './AlternadorTema.module.css';

function IconeLua() {
  return (
    <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
      <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" />
    </svg>
  );
}

function IconeSol() {
  return (
    <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
      <circle cx="12" cy="12" r="4" fill="none" stroke="currentColor" strokeWidth="1.8" />
      <path
        d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
      />
    </svg>
  );
}

export function AlternadorTema() {
  const { tema, alternar } = useTema();
  const ehMidnight = tema === 'midnight';

  return (
    <button
      type="button"
      className={estilos.botao}
      onClick={alternar}
      aria-label={ehMidnight ? 'Usar tema claro' : 'Usar tema midnight'}
      title={ehMidnight ? 'Usar tema claro' : 'Usar tema midnight'}
    >
      {ehMidnight ? <IconeSol /> : <IconeLua />}
    </button>
  );
}
