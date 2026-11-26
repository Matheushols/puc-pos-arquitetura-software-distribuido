import { useMemo } from 'react';
import type { Sismo } from '../api/tipos';
import { usePreferencias } from '../store/PreferenciasContext';
import type { Preferencias } from '../store/reducer';
import { estaEmAlgumaRegiao } from '../utils/geo';

export function ultrapassaLimiar(sismo: Sismo, preferencias: Preferencias): boolean {
  return (
    sismo.magnitude !== null &&
    sismo.magnitude >= preferencias.limiarAlerta &&
    estaEmAlgumaRegiao(preferencias.regioesMonitoradas, sismo.longitude, sismo.latitude)
  );
}

/** Ids of events that cross the user's own threshold inside a monitored region. */
export function useAlertasUsuario(sismos: readonly Sismo[]): ReadonlySet<string> {
  const preferencias = usePreferencias();

  return useMemo(
    () => new Set(sismos.filter((sismo) => ultrapassaLimiar(sismo, preferencias)).map((s) => s.id)),
    [sismos, preferencias],
  );
}
