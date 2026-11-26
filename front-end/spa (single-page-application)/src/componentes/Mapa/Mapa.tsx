import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import {
  Map as MapaLibre,
  NavigationControl,
  setWorkerUrl,
  type GeoJSONSource,
  type MapLayerMouseEvent,
} from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import urlTrabalhadorMapa from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import type { Sismo } from '../../api/tipos';
import { CAMADA_SELECIONADO, CAMADA_SISMOS, FONTE_SISMOS, camadaSelecionado, camadaSismos } from './camadas';
import { paraColecaoMapa } from './geojson';
import estilos from './Mapa.module.css';

// MapLibre locates its worker relative to its own bundle, which breaks once
// Vite pre-bundles it. Handing over the URL explicitly works in dev and build.
setWorkerUrl(urlTrabalhadorMapa);

const ESTILO_MAPA = 'https://tiles.openfreemap.org/styles/dark';
const ENQUADRAMENTO_INICIAL = { center: [-30, 15] as [number, number], zoom: 1.3 };

interface Props {
  sismos: readonly Sismo[];
  idSelecionado: string | undefined;
}

function aplicarDados(mapa: MapaLibre, sismos: readonly Sismo[]) {
  const fonte = mapa.getSource<GeoJSONSource>(FONTE_SISMOS);
  fonte?.setData(paraColecaoMapa(sismos));
}

function aplicarSelecao(mapa: MapaLibre, idSelecionado: string | undefined) {
  if (mapa.getLayer(CAMADA_SELECIONADO)) mapa.removeLayer(CAMADA_SELECIONADO);
  if (idSelecionado) mapa.addLayer(camadaSelecionado(idSelecionado));
}

function suportaWebGl(): boolean {
  const canvas = document.createElement('canvas');
  return canvas.getContext('webgl2') !== null || canvas.getContext('webgl') !== null;
}

/**
 * The map is created once and lives inside the persistent layout: opening an
 * event never remounts it. The viewport is local state owned by MapLibre itself,
 * and data changes go through setData on a single source instead of rebuilding markers.
 */
export default function Mapa({ sismos, idSelecionado }: Props) {
  const contenedor = useRef<HTMLDivElement>(null);
  const mapa = useRef<MapaLibre | null>(null);
  const [pronto, definirPronto] = useState(false);
  const [semWebGl] = useState(() => !suportaWebGl());
  const navegar = useNavigate();
  const { search } = useLocation();

  // Latest values for map event handlers, which are registered only once.
  const navegacao = useRef({ navegar, search });
  navegacao.current = { navegar, search };

  useEffect(() => {
    if (semWebGl || !contenedor.current) return;

    const instancia = new MapaLibre({
      container: contenedor.current,
      style: ESTILO_MAPA,
      ...ENQUADRAMENTO_INICIAL,
      attributionControl: { compact: false },
      dragRotate: false,
    });
    instancia.addControl(new NavigationControl({ showCompass: false }), 'top-right');
    instancia.touchZoomRotate.disableRotation();

    instancia.on('load', () => {
      instancia.addSource(FONTE_SISMOS, { type: 'geojson', data: paraColecaoMapa([]) });
      instancia.addLayer(camadaSismos);
      definirPronto(true);
    });

    instancia.on('click', CAMADA_SISMOS, (evento: MapLayerMouseEvent) => {
      const id = evento.features?.[0]?.properties?.id;
      if (typeof id !== 'string') return;
      const { navegar: ir, search: busca } = navegacao.current;
      ir({ pathname: `/evento/${id}`, search: busca });
    });
    instancia.on('mouseenter', CAMADA_SISMOS, () => (instancia.getCanvas().style.cursor = 'pointer'));
    instancia.on('mouseleave', CAMADA_SISMOS, () => (instancia.getCanvas().style.cursor = ''));

    mapa.current = instancia;
    return () => {
      instancia.remove();
      mapa.current = null;
      definirPronto(false);
    };
  }, [semWebGl]);

  useEffect(() => {
    if (pronto && mapa.current) aplicarDados(mapa.current, sismos);
  }, [pronto, sismos]);

  useEffect(() => {
    if (pronto && mapa.current) aplicarSelecao(mapa.current, idSelecionado);
  }, [pronto, idSelecionado]);

  if (semWebGl) {
    return (
      <div className={estilos.alternativa}>
        Este navegador não oferece WebGL, necessário para o mapa. A tabela de eventos contém toda a
        informação que o mapa mostraria.
      </div>
    );
  }

  return (
    <div
      ref={contenedor}
      className={estilos.mapa}
      role="region"
      aria-label="Mapa de eventos. Toda a informação do mapa também está na tabela de eventos."
    />
  );
}
