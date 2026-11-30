import { useCallback, useEffect, useState } from 'react';

export type Tema = 'midnight' | 'claro';

// Keep in sync with the inline script in index.html, which applies the theme
// before the first paint so the page never flashes the wrong colours.
export const CHAVE_TEMA = 'bazar-tema';

const CORES_BARRA: Record<Tema, string> = {
  midnight: '#0E1117',
  claro: '#F4F6F9',
};

function lerTemaAplicado(): Tema {
  return document.documentElement.dataset.tema === 'claro' ? 'claro' : 'midnight';
}

function aplicarTema(tema: Tema) {
  document.documentElement.dataset.tema = tema;
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', CORES_BARRA[tema]);
}

export function useTema(): { tema: Tema; alternar: () => void } {
  const [tema, setTema] = useState<Tema>(lerTemaAplicado);

  useEffect(() => aplicarTema(tema), [tema]);

  const alternar = useCallback(() => {
    setTema((atual) => {
      const proximo = atual === 'midnight' ? 'claro' : 'midnight';
      // Only an explicit choice is stored; until then the system preference wins.
      localStorage.setItem(CHAVE_TEMA, proximo);
      return proximo;
    });
  }, []);

  return { tema, alternar };
}
