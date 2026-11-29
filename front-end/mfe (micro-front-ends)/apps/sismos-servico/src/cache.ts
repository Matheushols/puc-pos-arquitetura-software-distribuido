interface Entrada<T> {
  valor: T;
  expiraEm: number;
}

export function criarCache<T>(duracaoMs: number) {
  const entradas = new Map<string, Entrada<T>>();

  return {
    ler(chave: string): T | undefined {
      const entrada = entradas.get(chave);
      if (!entrada || entrada.expiraEm < Date.now()) return undefined;
      return entrada.valor;
    },
    guardar(chave: string, valor: T): void {
      entradas.set(chave, { valor, expiraEm: Date.now() + duracaoMs });
    },
  };
}
