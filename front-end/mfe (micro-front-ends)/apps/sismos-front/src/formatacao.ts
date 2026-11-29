const formatoDaMagnitude = new Intl.NumberFormat("pt-BR", {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});

const formatoRelativo = new Intl.RelativeTimeFormat("pt-BR", { numeric: "auto", style: "short" });
const formatoDoHorario = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });
const formatoDeQuilometros = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 0 });

export function formatarMagnitude(magnitude: number | null): string {
  return magnitude === null ? "M –" : `M ${formatoDaMagnitude.format(magnitude)}`;
}

export function formatarHorario(iso: string): string {
  return formatoDoHorario.format(new Date(iso));
}

export function formatarQuilometros(quilometros: number): string {
  return `${formatoDeQuilometros.format(quilometros)} km`;
}

export function formatarTempoDecorrido(iso: string, agora = Date.now()): string {
  // Clamped at zero: a server clock slightly ahead of the browser would read as "in 1 min".
  const minutos = Math.min(0, Math.round((new Date(iso).getTime() - agora) / 60_000));
  if (Math.abs(minutos) < 60) return formatoRelativo.format(minutos, "minute");

  const horas = Math.round(minutos / 60);
  if (Math.abs(horas) < 24) return formatoRelativo.format(horas, "hour");

  return formatoRelativo.format(Math.round(horas / 24), "day");
}

/**
 * The USGS writes places as "12 km NW of Hualien City, Taiwan". The town is what
 * reads at a glance; the offset goes to a secondary line.
 */
export function separarLocal(local: string): { lugar: string; referencia: string | null } {
  const correspondencia = /^(.+?)\s+of\s+(.+)$/.exec(local);
  if (!correspondencia) return { lugar: local, referencia: null };
  return { lugar: correspondencia[2], referencia: correspondencia[1] };
}

const raioDaTerraKm = 6371;

function emRadianos(graus: number): number {
  return (graus * Math.PI) / 180;
}

/** Great-circle distance by the haversine formula. */
export function distanciaKm(
  origem: { latitude: number; longitude: number },
  destino: { latitude: number; longitude: number },
): number {
  const deltaLatitude = emRadianos(destino.latitude - origem.latitude);
  const deltaLongitude = emRadianos(destino.longitude - origem.longitude);
  const a =
    Math.sin(deltaLatitude / 2) ** 2 +
    Math.cos(emRadianos(origem.latitude)) *
      Math.cos(emRadianos(destino.latitude)) *
      Math.sin(deltaLongitude / 2) ** 2;
  return 2 * raioDaTerraKm * Math.asin(Math.sqrt(a));
}
