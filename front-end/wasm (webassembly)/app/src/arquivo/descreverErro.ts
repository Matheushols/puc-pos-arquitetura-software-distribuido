import { ErroImagem } from './lerImagem';

const MENSAGEM_PADRAO = 'Algo deu errado ao processar a imagem. Tente de novo ou use uma imagem menor.';

/**
 * Turns any failure into a sentence for the user. Errors raised on purpose,
 * here or in the Rust module, already carry one; a WebAssembly trap or an
 * allocation failure in the browser does not.
 */
export function descreverErro(falha: unknown): string {
  if (falha instanceof ErroImagem) return falha.message;
  if (falha instanceof RangeError) return 'Memória insuficiente para esta imagem. Use uma imagem menor.';
  if (!(falha instanceof Error)) return MENSAGEM_PADRAO;
  // A trap surfaces as a RuntimeError with a meaningless message ("unreachable").
  if (falha.name === 'RuntimeError') return 'O módulo WebAssembly falhou durante o processamento. A imagem foi recarregada.';
  if (/mem[oó]ria/i.test(falha.message)) return falha.message;
  return MENSAGEM_PADRAO;
}
