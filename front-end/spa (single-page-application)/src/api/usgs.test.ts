import { describe, expect, it } from 'vitest';
import type { ColecaoUsgs, FeatureUsgs } from './tipos';
import { idEventoValido, normalizarColecao, normalizarFeature, urlDetalhePadrao, urlFeedResumo } from './usgs';

function featureFicticia(sobrescrever: Partial<FeatureUsgs['properties']> = {}): FeatureUsgs {
  return {
    type: 'Feature',
    id: 'ci41263456',
    properties: {
      mag: 1.01,
      place: '3 km WNW of Irwindale, CA',
      time: 1764120000000,
      updated: 1764120300000,
      url: 'https://earthquake.usgs.gov/earthquakes/eventpage/ci41263456',
      detail: 'https://earthquake.usgs.gov/earthquakes/feed/v1.0/detail/ci41263456.geojson',
      felt: null,
      cdi: null,
      mmi: null,
      alert: null,
      status: 'automatic',
      tsunami: 0,
      sig: 16,
      magType: 'ml',
      title: 'M 1.0 - 3 km WNW of Irwindale, CA',
      ...sobrescrever,
    },
    geometry: { type: 'Point', coordinates: [-117.96583, 34.11417, 9.56] },
  };
}

describe('normalizarFeature', () => {
  it('reads coordinates as [longitude, latitude, depth]', () => {
    const sismo = normalizarFeature(featureFicticia());
    expect(sismo.longitude).toBe(-117.96583);
    expect(sismo.latitude).toBe(34.11417);
    expect(sismo.profundidadeKm).toBe(9.56);
  });

  it('keeps null magnitude and null alert as null', () => {
    const sismo = normalizarFeature(featureFicticia({ mag: null }));
    expect(sismo.magnitude).toBeNull();
    expect(sismo.alerta).toBeNull();
  });

  it('turns status and tsunami flags into booleans', () => {
    expect(normalizarFeature(featureFicticia()).revisado).toBe(false);
    const revisado = normalizarFeature(featureFicticia({ status: 'reviewed', tsunami: 1 }));
    expect(revisado.revisado).toBe(true);
    expect(revisado.tsunami).toBe(true);
  });

  it('provides a readable place when the feed omits it', () => {
    expect(normalizarFeature(featureFicticia({ place: null })).local).toBe('Local não informado');
  });
});

describe('normalizarColecao', () => {
  it('carries the generation instant used to skip unchanged polls', () => {
    const colecao: ColecaoUsgs = {
      type: 'FeatureCollection',
      metadata: { generated: 1764123932000, count: 1, status: 200 },
      features: [featureFicticia()],
    };
    expect(normalizarColecao(colecao)).toMatchObject({ geradoEm: 1764123932000, sismos: [{ id: 'ci41263456' }] });
  });
});

describe('URLs', () => {
  it('maps each time window to the "all" summary feed', () => {
    expect(urlFeedResumo('hora')).toMatch(/summary\/all_hour\.geojson$/);
    expect(urlFeedResumo('dia')).toMatch(/summary\/all_day\.geojson$/);
    expect(urlFeedResumo('semana')).toMatch(/summary\/all_week\.geojson$/);
  });

  it('builds the fallback detail URL from the event id', () => {
    expect(urlDetalhePadrao('us7000abcd')).toMatch(/detail\/us7000abcd\.geojson$/);
  });

  it('only accepts alphanumeric event ids', () => {
    expect(idEventoValido('us7000abcd')).toBe(true);
    expect(idEventoValido('../segredo')).toBe(false);
    expect(idEventoValido('')).toBe(false);
  });
});
