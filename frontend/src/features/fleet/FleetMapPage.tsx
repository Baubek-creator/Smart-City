import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as fleetApi from './fleetApi';
import type { VehicleSnapshot } from './fleetApi';
import SimpleMap, { type SimpleMapPoint } from '../../components/SimpleMap';

const TYPE_DOT: Record<string, string> = {
  GARBAGE_TRUCK: 'dot-green',
  ROAD_MAINTENANCE: 'dot-orange',
  WATER_SERVICE: 'dot-blue',
  INSPECTION: 'dot-purple',
  OTHER: 'dot-gray',
};

/** Mini-project #8 (GPS Fleet Monitoring). Polls every 8s to match the backend demo
 *  simulator's tick rate (fleet.infrastructure.DemoTelemetrySimulator, dev profile
 *  only). A real deployment would push updates over a WebSocket/SSE channel instead of
 *  polling -- documented simplification, appropriate for a thesis-scope demo. */
export default function FleetMapPage() {
  const { t, i18n } = useTranslation();
  const [vehicles, setVehicles] = useState<VehicleSnapshot[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(null);

  const [stale, setStale] = useState(false);
  useEffect(() => {
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout>;
    async function load() {
      try {
        const data = await fleetApi.getVehicles();
        if (!cancelled) {
          setVehicles(data);
          setStale(false);
        }
      } catch {
        if (!cancelled) setStale(true);
      } finally {
        if (!cancelled) timer = setTimeout(load, 8000);
      }
    }
    void load();
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, []);

  const points: SimpleMapPoint[] = vehicles
    .filter((v) => v.latitude != null && v.longitude != null)
    .map((v) => ({
      id: v.id,
      lat: v.latitude as number,
      lng: v.longitude as number,
      label: `${v.plateNumber} (${v.status})`,
      dotClass: TYPE_DOT[v.vehicleType] ?? 'dot-gray',
    }));

  const selected = vehicles.find((v) => v.id === selectedId) ?? null;

  return (
    <div className="fleet-map-page">
      <div className="page-header">
        <h1>{t('fleet.title')}</h1>
        <p>{t('fleet.subtitle')}</p>
        {stale && <p role="status">{t('common.staleFleet')}</p>}
      </div>
      <div className="map-shell">
        <SimpleMap points={points} onPointClick={setSelectedId} selectedId={selectedId} />
        <div className="card map-legend">
          <strong>{t('fleet.legendTitle')}</strong>
          {Object.entries(TYPE_DOT).map(([type, dot]) => (
            <div className="legend-item" key={type}>
              <span className={`legend-dot ${dot}`} />
              {t(`fleet.types.${type}`)}
            </div>
          ))}
          {selected && (
            <div className="section" style={{ marginTop: '1rem' }}>
              <dl className="detail-list">
                <dt>{t('fleet.plate')}</dt>
                <dd>{selected.plateNumber}</dd>
                <dt>{t('fleet.status')}</dt>
                <dd>{selected.status}</dd>
                <dt>{t('fleet.speed')}</dt>
                <dd>{selected.speedKmh ?? '—'} km/h</dd>
                <dt>{t('fleet.updatedAt')}</dt>
                <dd>
                  {selected.lastRecordedAt
                    ? new Date(selected.lastRecordedAt).toLocaleTimeString(i18n.language)
                    : '—'}
                </dd>
              </dl>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
