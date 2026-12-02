import { useEffect, useRef } from 'react';
import { conectarProcessador, type Conexao } from '../worker/conexao';

/** One worker per editor, created on mount and terminated on unmount. */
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

  return conexao;
}
