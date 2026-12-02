import { describe, expect, it } from 'vitest';
import { descreverErro } from './descreverErro';
import { ErroImagem } from './lerImagem';

describe('descreverErro', () => {
  it('repassa a mensagem de um erro de imagem', () => {
    expect(descreverErro(new ErroImagem('Arquivo invalido.'))).toBe('Arquivo invalido.');
  });

  it('repassa a falta de memoria informada pelo modulo', () => {
    const falha = new Error('Memória insuficiente no módulo WebAssembly para esta imagem.');
    expect(descreverErro(falha)).toBe(falha.message);
  });

  it('traduz uma armadilha do webassembly', () => {
    const falha = new Error('unreachable');
    falha.name = 'RuntimeError';
    expect(descreverErro(falha)).toMatch(/falhou durante o processamento/);
  });

  it('traduz falha de alocacao do navegador', () => {
    expect(descreverErro(new RangeError('Array buffer allocation failed'))).toMatch(/Memória insuficiente/);
  });

  it('nao expoe mensagens internas desconhecidas', () => {
    expect(descreverErro(new Error('TypeError at line 42'))).toMatch(/Algo deu errado/);
  });
});
