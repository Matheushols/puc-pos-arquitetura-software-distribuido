import { erro } from './erros.ts';

const JANELA_MS = 60_000;

/** Fixed window per key, in memory: with more than one gateway, the counter would move to Redis. */
export class JanelaFixa {
  private contagens = new Map<string, number>();
  private inicio = 0;
  private maximo: number;
  private agora: () => number;

  constructor(maximo: number, agora: () => number = Date.now) {
    this.maximo = maximo;
    this.agora = agora;
  }

  /** @returns seconds to wait, or 0 when the operation may go on */
  contar(chave: string) {
    const agora = this.agora();
    if (agora - this.inicio >= JANELA_MS) {
      this.contagens.clear();
      this.inicio = agora;
    }
    const total = (this.contagens.get(chave) ?? 0) + 1;
    this.contagens.set(chave, total);
    return total > this.maximo ? Math.ceil((this.inicio + JANELA_MS - agora) / 1000) : 0;
  }
}

/**
 * Section 11.4: operations per minute by user, or by address for visitors. The address is the one of the
 * connection: x-forwarded-for is written by the client and would let a robot be a new person on every call.
 */
export function limitarTaxa(maximo: number, { atrasDeProxy = false } = {}) {
  const janela = new JanelaFixa(maximo);

  function chave(contexto: any) {
    const usuario = contexto.jwt?.payload?.sub;
    if (usuario) {
      return `usuario:${usuario}`;
    }
    const encaminhado = atrasDeProxy && contexto.req?.headers?.['x-forwarded-for'];
    return `ip:${encaminhado ? encaminhado.split(',').at(-1).trim() : contexto.req?.socket?.remoteAddress}`;
  }

  function conferir(contexto: any) {
    const espera = janela.contar(chave(contexto));
    return espera > 0 && erro('RATE_LIMITED', `Muitas operações. Tente de novo em ${espera} s`,
      { status: 429, cabecalhos: { 'retry-after': String(espera) } });
  }

  return {
    /** HTTP is counted before parsing, so invalid operations and cached answers count too. */
    onParams({ context }: any) {
      const recusa = conferir(context);
      if (recusa) {
        throw recusa;
      }
    },
    onSubscribe({ args, setResultAndStopExecution }: any) {
      const recusa = args.contextValue.socket && conferir(args.contextValue);
      if (recusa) {
        setResultAndStopExecution({ errors: [recusa] });
      }
    },
  };
}
