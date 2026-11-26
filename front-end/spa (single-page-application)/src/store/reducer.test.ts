import { describe, expect, it } from 'vitest';
import { alternarRegiao, definirFuso, definirLimiar, definirUnidade, restaurarPreferencias } from './acoes';
import { PREFERENCIAS_PADRAO, reducerPreferencias } from './reducer';
import { sanearPreferencias } from './persistencia';

describe('reducerPreferencias', () => {
  it('sets the alert threshold, clamped to the magnitude scale', () => {
    expect(reducerPreferencias(PREFERENCIAS_PADRAO, definirLimiar(5.2)).limiarAlerta).toBe(5.2);
    expect(reducerPreferencias(PREFERENCIAS_PADRAO, definirLimiar(42)).limiarAlerta).toBe(10);
    expect(reducerPreferencias(PREFERENCIAS_PADRAO, definirLimiar(-3)).limiarAlerta).toBe(0);
  });

  it('changes time zone and depth unit', () => {
    const estado = reducerPreferencias(
      reducerPreferencias(PREFERENCIAS_PADRAO, definirFuso('utc')),
      definirUnidade('mi'),
    );
    expect(estado).toMatchObject({ fuso: 'utc', unidade: 'mi' });
  });

  it('toggles a monitored region on and off', () => {
    const ligado = reducerPreferencias(PREFERENCIAS_PADRAO, alternarRegiao('japao'));
    expect(ligado.regioesMonitoradas).toContain('japao');
    const desligado = reducerPreferencias(ligado, alternarRegiao('japao'));
    expect(desligado.regioesMonitoradas).not.toContain('japao');
  });

  it('ignores unknown regions and returns the same state', () => {
    expect(reducerPreferencias(PREFERENCIAS_PADRAO, alternarRegiao('atlantida'))).toBe(PREFERENCIAS_PADRAO);
  });

  it('never mutates the previous state', () => {
    const anterior = structuredClone(PREFERENCIAS_PADRAO);
    reducerPreferencias(PREFERENCIAS_PADRAO, alternarRegiao('japao'));
    expect(PREFERENCIAS_PADRAO).toEqual(anterior);
  });

  it('restores defaults', () => {
    const alterado = reducerPreferencias(PREFERENCIAS_PADRAO, definirFuso('utc'));
    expect(reducerPreferencias(alterado, restaurarPreferencias())).toEqual(PREFERENCIAS_PADRAO);
  });
});

describe('sanearPreferencias', () => {
  it('falls back to defaults for anything that is not an object', () => {
    expect(sanearPreferencias(null)).toEqual(PREFERENCIAS_PADRAO);
    expect(sanearPreferencias('texto')).toEqual(PREFERENCIAS_PADRAO);
  });

  it('keeps valid fields and replaces invalid ones one by one', () => {
    const resultado = sanearPreferencias({
      limiarAlerta: 'alto',
      fuso: 'utc',
      unidade: 'polegadas',
      regioesMonitoradas: ['japao', 'atlantida', 7],
    });
    expect(resultado).toEqual({
      limiarAlerta: PREFERENCIAS_PADRAO.limiarAlerta,
      fuso: 'utc',
      unidade: PREFERENCIAS_PADRAO.unidade,
      regioesMonitoradas: ['japao'],
    });
  });
});
