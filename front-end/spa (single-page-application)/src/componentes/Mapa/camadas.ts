import type { CircleLayerSpecification, ExpressionSpecification } from 'maplibre-gl';

export const FONTE_SISMOS = 'sismos';
export const CAMADA_SISMOS = 'sismos-circulos';
export const CAMADA_SELECIONADO = 'sismos-selecionado';

const COR_SUPERFICIE = '#0F1A21';
const COR_ACENTO = '#4BA3C7';

/** Same thresholds and colors as utils/magnitude.ts, written as a style expression. */
const COR_POR_MAGNITUDE: ExpressionSpecification = [
  'step',
  ['get', 'magnitude'],
  '#6E8A99',
  2.5,
  '#E0B84C',
  4,
  '#E07A3C',
  6,
  '#D1453B',
];

/** Radius grows with magnitude so color is never the only cue. */
const RAIO_POR_MAGNITUDE: ExpressionSpecification = [
  'interpolate',
  ['linear'],
  ['get', 'magnitude'],
  0,
  3,
  4,
  8,
  7,
  18,
];

export const camadaSismos: CircleLayerSpecification = {
  id: CAMADA_SISMOS,
  type: 'circle',
  source: FONTE_SISMOS,
  // Larger events are drawn last, on top of the small ones.
  layout: { 'circle-sort-key': ['get', 'magnitude'] },
  paint: {
    'circle-color': COR_POR_MAGNITUDE,
    'circle-radius': RAIO_POR_MAGNITUDE,
    'circle-opacity': 0.85,
    'circle-stroke-color': COR_SUPERFICIE,
    'circle-stroke-width': 1,
  },
};

export function camadaSelecionado(idSelecionado: string): CircleLayerSpecification {
  return {
    id: CAMADA_SELECIONADO,
    type: 'circle',
    source: FONTE_SISMOS,
    filter: ['==', ['get', 'id'], idSelecionado],
    paint: {
      'circle-color': 'rgba(0, 0, 0, 0)',
      'circle-radius': ['+', RAIO_POR_MAGNITUDE, 5],
      'circle-stroke-color': COR_ACENTO,
      'circle-stroke-width': 2,
    },
  };
}
