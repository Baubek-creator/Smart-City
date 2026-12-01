import { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as L from 'leaflet';

export interface SimpleMapPoint {
  id: string;
  lat: number;
  lng: number;
  label: string;
  dotClass?: string;
}

export interface SimpleMapPolygon {
  id: string;
  rings: [number, number][][];
  label?: string;
}

interface Props {
  points: SimpleMapPoint[];
  polygons?: SimpleMapPolygon[];
  height?: number;
  onViewport?: (bounds: string) => void;
  onPointClick?: (id: string) => void;
  onPick?: (lat: number, lng: number) => void;
  selectedId?: string | null;
}

type Basemap = 'streets' | 'satellite';
type TileStatus = 'loading' | 'ready' | 'error';

const COLORS: Record<string, string> = {
  'dot-blue': '#1f5f8b',
  'dot-gray': '#75828e',
  'dot-orange': '#e08a2f',
  'dot-green': '#2f9e44',
  'dot-red': '#d1453b',
  'dot-purple': '#7d51c4',
};

// Raster basemaps are requested by the visitor's browser. No API key is needed
// for the demonstration, but production deployments must follow the providers'
// usage policies or switch to their own/commercial tile service.
const OSM = {
  url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  maxZoom: 19,
};
const CARTO = {
  url: 'https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png',
  attribution:
    '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>',
  maxZoom: 20,
};
const SATELLITE = {
  url: 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
  attribution: 'Tiles &copy; Esri, Maxar, Earthstar Geographics and the GIS User Community',
  maxZoom: 19,
};

const CENTER: [number, number] = [42.3167, 69.5967];
const ZOOM = 12;

/** Leaflet renders a string as HTML, and labels contain text typed by anyone. A node is always text. */
function plainText(label: string): HTMLElement {
  const node = document.createElement('span');
  node.textContent = label;
  return node;
}

function mapLabels(language: string) {
  const lang = language.split('-')[0];
  if (lang === 'kk') {
    return {
      title: 'Карта түрі',
      streets: 'Көшелер',
      satellite: 'Спутник',
      error: 'Карта қабаттары жүктелмеді. Интернет байланысын тексеріңіз немесе басқа карта түрін таңдаңыз.',
    };
  }
  if (lang === 'en') {
    return {
      title: 'Map style',
      streets: 'Streets',
      satellite: 'Satellite',
      error: 'Map tiles could not be loaded. Check your internet connection or try another map style.',
    };
  }
  return {
    title: 'Вид карты',
    streets: 'Улицы',
    satellite: 'Спутник',
    error: 'Не удалось загрузить подложку карты. Проверь интернет или переключи вид карты.',
  };
}

/** Shared GIS / fleet map with street and satellite basemaps and an automatic
 * alternative street-tile provider when the primary source is unavailable.
 * Complaint markers and district overlays remain visible independently of tiles.
 */
export default function SimpleMap({
  points,
  polygons = [],
  height = 480,
  onPointClick,
  onPick,
  onViewport,
  selectedId = null,
}: Props) {
  const { i18n } = useTranslation();
  const labels = mapLabels(i18n.language);
  const [basemap, setBasemap] = useState<Basemap>('streets');
  const [streetFallback, setStreetFallback] = useState(false);
  const [tileStatus, setTileStatus] = useState<TileStatus>('loading');

  const containerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const tileRef = useRef<L.TileLayer | null>(null);
  const dataRef = useRef<L.LayerGroup | null>(null);
  const fittedKeyRef = useRef('');
  const onClickRef = useRef(onPointClick);
  onClickRef.current = onPointClick;
  const onPickRef = useRef(onPick);
  onPickRef.current = onPick;

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;
    const map = L.map(containerRef.current, {
      center: CENTER,
      zoom: ZOOM,
      minZoom: 3,
      maxZoom: 19,
      scrollWheelZoom: true,
    });
    mapRef.current = map;
    map.on('click', (event) => onPickRef.current?.(event.latlng.lat, event.latlng.lng));
    dataRef.current = L.layerGroup().addTo(map);
    L.control.scale({ imperial: false }).addTo(map);

    const resize = new ResizeObserver(() => map.invalidateSize({ pan: false }));
    resize.observe(containerRef.current);
    // The map sometimes mounts before the layout has its final width.
    map.invalidateSize({ pan: false });
    return () => {
      resize.disconnect();
      map.remove();
      mapRef.current = null;
      tileRef.current = null;
      dataRef.current = null;
      fittedKeyRef.current = '';
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !onViewport) return;
    const publish = () => onViewport(map.getBounds().toBBoxString());
    publish();
    map.on('moveend', publish);
    return () => {
      map.off('moveend', publish);
    };
  }, [onViewport]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    const source = basemap === 'satellite' ? SATELLITE : streetFallback ? CARTO : OSM;
    setTileStatus('loading');
    tileRef.current?.remove();
    let errors = 0;
    const layer = L.tileLayer(source.url, {
      attribution: source.attribution,
      maxZoom: source.maxZoom,
      subdomains: source === CARTO ? 'abcd' : '',
      crossOrigin: false,
    });
    layer.on('tileload', () => {
      errors = 0;
      setTileStatus('ready');
    });
    layer.on('tileerror', () => {
      errors += 1;
      if (errors < 3) return;
      if (basemap === 'streets' && !streetFallback) {
        setStreetFallback(true); // automatic switch from OSM to CARTO
      } else {
        setTileStatus('error');
      }
    });
    layer.addTo(map);
    tileRef.current = layer;
    return () => {
      layer.off();
      layer.remove();
      if (tileRef.current === layer) tileRef.current = null;
    };
  }, [basemap, streetFallback]);

  useEffect(() => {
    const map = mapRef.current;
    const group = dataRef.current;
    if (!map || !group) return;
    group.clearLayers();
    const bounds = L.latLngBounds([]);

    polygons.forEach((poly) => {
      poly.rings.forEach((ring) => {
        const valid = ring.filter(([lat, lng]) => Number.isFinite(lat) && Number.isFinite(lng));
        if (valid.length < 3) return;
        const selected = poly.id === selectedId;
        const shape = L.polygon(valid, {
          color: selected ? '#f18d32' : '#2777ab',
          weight: selected ? 4 : 2,
          opacity: 0.85,
          fillColor: selected ? '#f1a43a' : '#4ca1c5',
          fillOpacity: selected ? 0.23 : 0.13,
        });
        if (poly.label) shape.bindTooltip(plainText(poly.label), { sticky: true });
        shape.on('click', () => onClickRef.current?.(poly.id));
        shape.addTo(group);
        if (selected) shape.bringToFront();
        bounds.extend(shape.getBounds());
      });
    });

    points.forEach((pt) => {
      if (!Number.isFinite(pt.lat) || !Number.isFinite(pt.lng)) return;
      const selected = pt.id === selectedId;
      const marker = L.circleMarker([pt.lat, pt.lng], {
        radius: selected ? 10 : 7,
        color: selected ? '#17212b' : '#ffffff',
        weight: selected ? 3 : 2,
        fillColor: COLORS[pt.dotClass ?? 'dot-blue'] ?? COLORS['dot-blue'],
        fillOpacity: 1,
      });
      marker.bindTooltip(plainText(pt.label), { direction: 'top', offset: [0, -4] });
      marker.on('click', () => onClickRef.current?.(pt.id));
      marker.addTo(group);
      bounds.extend([pt.lat, pt.lng]);
      if (selected) marker.bringToFront();
    });

    if (onViewport) return;
    const key = JSON.stringify([points.map((p) => p.id).sort(), polygons.map((p) => p.id).sort()]);
    if (bounds.isValid() && fittedKeyRef.current !== key) {
      map.fitBounds(bounds.pad(0.08), { animate: false, maxZoom: 15 });
      fittedKeyRef.current = key;
    } else if (!bounds.isValid()) {
      map.setView(CENTER, ZOOM, { animate: false });
      fittedKeyRef.current = '';
    }
  }, [points, polygons, selectedId, onViewport]);

  useEffect(() => {
    mapRef.current?.invalidateSize({ pan: false });
  }, [height]);

  function selectBasemap(next: Basemap) {
    if (next === basemap && (next !== 'streets' || !streetFallback)) return;
    setStreetFallback(false);
    setBasemap(next);
  }

  return (
    <div className="map-widget">
      <div className="map-provider-switch" role="group" aria-label={labels.title}>
        <button
          type="button"
          aria-pressed={basemap === 'streets'}
          className={basemap === 'streets' ? 'active' : ''}
          onClick={() => selectBasemap('streets')}
        >
          {labels.streets}
        </button>
        <button
          type="button"
          aria-pressed={basemap === 'satellite'}
          className={basemap === 'satellite' ? 'active' : ''}
          onClick={() => selectBasemap('satellite')}
        >
          {labels.satellite}
        </button>
      </div>
      <div
        ref={containerRef}
        className="simple-map"
        style={{ height, width: '100%' }}
        role="region"
        aria-label={labels.title}
      />
      {tileStatus === 'error' && (
        <p className="map-tile-warning" role="status">
          {labels.error}
        </p>
      )}
    </div>
  );
}
