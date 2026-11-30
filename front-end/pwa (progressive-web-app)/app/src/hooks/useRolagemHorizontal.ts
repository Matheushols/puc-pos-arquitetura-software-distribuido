import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';

export interface RolagemHorizontal<T extends HTMLElement> {
  trilho: RefObject<T | null>;
  podeVoltar: boolean;
  podeAvancar: boolean;
  indiceVisivel: number;
  rolar: (direcao: 1 | -1) => void;
  irPara: (indice: number) => void;
}

// A pixel of slack: fractional widths can leave scrollLeft one short of the end.
const FOLGA = 1;

function comportamentoDeRolagem(): ScrollBehavior {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth';
}

/*
 * Arrows and dots on top of native horizontal scrolling with scroll-snap.
 * Touch, trackpad and keyboard keep working as the browser defines them; the
 * buttons only call scrollBy. State comes from the scroll position, so it
 * stays right whatever moved the track.
 */
export function useRolagemHorizontal<T extends HTMLElement>(): RolagemHorizontal<T> {
  const trilho = useRef<T>(null);
  const [posicao, setPosicao] = useState({ podeVoltar: false, podeAvancar: false, indiceVisivel: 0 });

  const medir = useCallback(() => {
    const elemento = trilho.current;
    if (!elemento) return;
    const { scrollLeft, scrollWidth, clientWidth } = elemento;
    setPosicao({
      podeVoltar: scrollLeft > FOLGA,
      podeAvancar: scrollLeft + clientWidth < scrollWidth - FOLGA,
      indiceVisivel: clientWidth > 0 ? Math.round(scrollLeft / clientWidth) : 0,
    });
  }, []);

  useEffect(() => {
    const elemento = trilho.current;
    if (!elemento) return;
    // Size changes and content changes (skeletons swapped for products) both
    // move where the track can scroll to.
    const observadorTamanho = new ResizeObserver(medir);
    const observadorConteudo = new MutationObserver(medir);
    observadorTamanho.observe(elemento);
    observadorConteudo.observe(elemento, { childList: true });
    elemento.addEventListener('scroll', medir, { passive: true });
    return () => {
      observadorTamanho.disconnect();
      observadorConteudo.disconnect();
      elemento.removeEventListener('scroll', medir);
    };
  }, [medir]);

  const rolar = useCallback((direcao: 1 | -1) => {
    const elemento = trilho.current;
    if (!elemento) return;
    elemento.scrollBy({ left: direcao * elemento.clientWidth * 0.9, behavior: comportamentoDeRolagem() });
  }, []);

  const irPara = useCallback((indice: number) => {
    const elemento = trilho.current;
    if (!elemento) return;
    elemento.scrollTo({ left: indice * elemento.clientWidth, behavior: comportamentoDeRolagem() });
  }, []);

  return { trilho, ...posicao, rolar, irPara };
}
