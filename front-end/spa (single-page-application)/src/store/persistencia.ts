import { regiaoPorId } from '../utils/geo';
import { PREFERENCIAS_PADRAO, type Preferencias } from './reducer';

const CHAVE = 'epicentro:preferencias:v1';

function ehObjeto(valor: unknown): valor is Record<string, unknown> {
  return typeof valor === 'object' && valor !== null;
}

/**
 * localStorage is untrusted input: it may be stale, edited by hand or
 * written by an older version. Every field is validated on its own.
 */
export function sanearPreferencias(bruto: unknown): Preferencias {
  if (!ehObjeto(bruto)) return PREFERENCIAS_PADRAO;
  const padrao = PREFERENCIAS_PADRAO;

  return {
    limiarAlerta:
      typeof bruto.limiarAlerta === 'number' && Number.isFinite(bruto.limiarAlerta)
        ? bruto.limiarAlerta
        : padrao.limiarAlerta,
    fuso: bruto.fuso === 'utc' || bruto.fuso === 'local' ? bruto.fuso : padrao.fuso,
    unidade: bruto.unidade === 'mi' || bruto.unidade === 'km' ? bruto.unidade : padrao.unidade,
    regioesMonitoradas: Array.isArray(bruto.regioesMonitoradas)
      ? bruto.regioesMonitoradas.filter(
          (id): id is string => typeof id === 'string' && regiaoPorId(id) !== undefined,
        )
      : padrao.regioesMonitoradas,
  };
}

export function carregarPreferencias(): Preferencias {
  try {
    const texto = window.localStorage.getItem(CHAVE);
    return texto === null ? PREFERENCIAS_PADRAO : sanearPreferencias(JSON.parse(texto));
  } catch {
    return PREFERENCIAS_PADRAO;
  }
}

export function salvarPreferencias(preferencias: Preferencias): void {
  try {
    window.localStorage.setItem(CHAVE, JSON.stringify(preferencias));
  } catch {
    // Storage may be full or blocked (private mode); preferences stay in memory.
  }
}
