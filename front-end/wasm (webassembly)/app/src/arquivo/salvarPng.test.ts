import { describe, expect, it } from 'vitest';
import { nomearExportacao } from './salvarPng';

describe('nomearExportacao', () => {
  it('troca a extensao por png e marca a origem', () => {
    expect(nomearExportacao('ferias.praia.jpg')).toBe('ferias.praia-lente.png');
  });

  it('usa um nome padrao quando nao sobra nada', () => {
    expect(nomearExportacao('.jpg')).toBe('imagem-lente.png');
  });
});
