import { useCallback, useEffect, useState } from 'react';

// Chromium-only event, missing from the DOM typings.
interface EventoConviteInstalacao extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

const CHAVE_CONVITE_VISTO = 'bazar-convite-instalacao-visto';

function jaViuConvite(): boolean {
  try {
    return localStorage.getItem(CHAVE_CONVITE_VISTO) === '1';
  } catch {
    return false;
  }
}

function registrarConviteVisto() {
  try {
    localStorage.setItem(CHAVE_CONVITE_VISTO, '1');
  } catch {
    // Without storage the invite may show again next visit; nothing breaks.
  }
}

function estaRodandoInstalado(): boolean {
  return window.matchMedia('(display-mode: standalone)').matches;
}

export interface Instalacao {
  deveConvidar: boolean;
  instalar: () => Promise<void>;
  dispensar: () => void;
}

/*
 * The browser fires beforeinstallprompt when the store is installable. The
 * event is held back so the invite appears inside the page, once: it is
 * marked as seen the moment it shows, so it never nags on later visits.
 */
export function useInstalacao(): Instalacao {
  const [evento, setEvento] = useState<EventoConviteInstalacao | null>(null);
  const [foiDispensado, setFoiDispensado] = useState(jaViuConvite);

  useEffect(() => {
    const guardarConvite = (novoEvento: Event) => {
      novoEvento.preventDefault();
      setEvento(novoEvento as EventoConviteInstalacao);
    };
    const esquecerConvite = () => setEvento(null);

    window.addEventListener('beforeinstallprompt', guardarConvite);
    window.addEventListener('appinstalled', esquecerConvite);
    return () => {
      window.removeEventListener('beforeinstallprompt', guardarConvite);
      window.removeEventListener('appinstalled', esquecerConvite);
    };
  }, []);

  const deveConvidar = evento !== null && !foiDispensado && !estaRodandoInstalado();

  useEffect(() => {
    if (deveConvidar) registrarConviteVisto();
  }, [deveConvidar]);

  const instalar = useCallback(async () => {
    if (!evento) return;
    await evento.prompt();
    await evento.userChoice;
    // The event can be used only once, whatever the answer.
    setEvento(null);
  }, [evento]);

  const dispensar = useCallback(() => setFoiDispensado(true), []);

  return { deveConvidar, instalar, dispensar };
}
