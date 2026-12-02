import { useCallback, useEffect, useRef } from 'react';
import { conectarProcessador, type Conexao } from '../worker/conexao';

/**
 * One worker per page, created on mount and terminated on unmount.
 * `reiniciar` replaces it with a fresh one: the only way to stop a
 * computation already running inside it.
 */
export function useProcessador() {
  const conexao = useRef<Conexao | null>(null);

  useEffect(() => {
    const atual = conectarProcessador();
    conexao.current = atual;
    return () => {
      atual.encerrar();
      if (conexao.current === atual) conexao.current = null;
    };
  }, []);

  const reiniciar = useCallback(() => {
    conexao.current?.encerrar();
    conexao.current = conectarProcessador();
  }, []);

  return { conexao, reiniciar };
}
