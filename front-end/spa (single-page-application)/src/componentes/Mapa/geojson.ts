import type { FeatureCollection, Point } from 'geojson';
import type { Sismo } from '../../api/tipos';

export interface PropriedadesMarcador {
  id: string;
  magnitude: number;
}

/** Back from the domain object to the minimal GeoJSON the map layer needs. */
export function paraColecaoMapa(sismos: readonly Sismo[]): FeatureCollection<Point, PropriedadesMarcador> {
  return {
    type: 'FeatureCollection',
    features: sismos.map((sismo) => ({
      type: 'Feature',
      // GeoJSON order is [longitude, latitude]; reversing it puts markers in the ocean.
      geometry: { type: 'Point', coordinates: [sismo.longitude, sismo.latitude] },
      properties: { id: sismo.id, magnitude: sismo.magnitude ?? 0 },
    })),
  };
}
