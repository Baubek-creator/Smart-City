import { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useLocation } from 'react-router-dom';
import * as mapApi from './mapApi';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { Category } from '../referencedata/referenceDataApi';
import SimpleMap, { type SimpleMapPoint, type SimpleMapPolygon } from '../../components/SimpleMap';
import {
  complaintStatusBadge,
  complaintStatusLabel,
  COMPLAINT_STATUS_OPTIONS,
} from '../../shared/statusLabels';
import type { ComplaintStatus } from '../../api/types';

/** Mini-project #5 (GIS Map). Reused verbatim under both the public route (/map) and the
 *  staff route (/staff/map) -- there is genuinely only one GIS read surface
 *  (GetPublicMapDataUseCase), so a separate "internal map" component would just
 *  duplicate this one for no behavioral difference. */
export default function MapPage() {
  const { t, i18n } = useTranslation();
  const isStaffMap = useLocation().pathname.startsWith('/staff/');
  const [bounds, setBounds] = useState<string>();
  const [categories, setCategories] = useState<Category[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [data, setData] = useState<mapApi.GeoJsonFeatureCollection | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    referenceDataApi
      .getCategories()
      .then(setCategories)
      .catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    if (isStaffMap && !bounds) return;
    let current = true;
    setLoading(true);
    mapApi
      .getMapData(
        {
          bounds: isStaffMap ? bounds : undefined,
          status: statusFilter || undefined,
          categoryId: categoryFilter || undefined,
        },
        isStaffMap,
      )
      .then((value) => {
        if (current) setData(value);
      })
      .catch(() => {
        if (current) setData(null);
      })
      .finally(() => {
        if (current) setLoading(false);
      });
    return () => {
      current = false;
    };
  }, [statusFilter, categoryFilter, isStaffMap, bounds]);

  const { points, polygons } = useMemo(() => {
    const pts: SimpleMapPoint[] = [];
    const polys: SimpleMapPolygon[] = [];
    (data?.features ?? []).forEach((f) => {
      if (
        f.properties.layer === 'districts' &&
        (f.geometry.type === 'MultiPolygon' || f.geometry.type === 'Polygon')
      ) {
        const rings: [number, number][][] = [];
        const raw = f.geometry.coordinates as number[][][][] | number[][][];
        const polyList = f.geometry.type === 'MultiPolygon' ? (raw as number[][][][]) : [raw as number[][][]];
        polyList.forEach((poly) => {
          poly.forEach((ring) => {
            rings.push(ring.map(([lng, lat]) => [lat, lng] as [number, number]));
          });
        });
        polys.push({
          id: String(f.properties.id ?? f.properties.code),
          rings,
          label: String(f.properties.name ?? ''),
        });
      } else if (f.properties.layer === 'complaints' && f.geometry.type === 'Point') {
        const [lng, lat] = f.geometry.coordinates as [number, number];
        const status = f.properties.status as ComplaintStatus;
        pts.push({
          id: String(f.properties.id),
          lat,
          lng,
          label: `${f.properties.referenceNumber}: ${f.properties.title}`,
          dotClass: complaintStatusBadge(status).replace('badge-', 'dot-'),
        });
      }
    });
    return { points: pts, polygons: polys };
  }, [data]);

  const selected = useMemo(() => {
    if (!selectedId || !data) return null;
    return data.features.find((f) => String(f.properties.id) === selectedId) ?? null;
  }, [selectedId, data]);

  return (
    <div className="map-page">
      <div className="page-header">
        <h1>{t('placeholders.publicMap')}</h1>
        <p>{t('map.subtitle')}</p>
      </div>

      {!isStaffMap && (
        <p className="hint">
          {i18n.language === 'kk'
            ? 'Құпиялылық үшін карта тек аудандар бойынша жинақталған деректерді көрсетеді.'
            : i18n.language === 'en'
              ? 'To protect privacy, only district-level aggregated data is shown.'
              : 'Для защиты персональных данных на публичной карте показана только статистика по районам.'}
        </p>
      )}
      {isStaffMap && (
        <div className="toolbar">
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">{t('map.allStatuses')}</option>
            {COMPLAINT_STATUS_OPTIONS.map((s) => (
              <option key={s} value={s}>
                {complaintStatusLabel(s, i18n.language)}
              </option>
            ))}
          </select>
          <select value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)}>
            <option value="">{t('map.allCategories')}</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {referenceDataApi.categoryLabel(c.code, i18n.language)}
              </option>
            ))}
          </select>
          {loading && <span className="hint">{t('common.loading')}</span>}
        </div>
      )}
      <div className="map-shell">
        <SimpleMap
          onViewport={isStaffMap ? setBounds : undefined}
          points={points}
          polygons={polygons}
          onPointClick={setSelectedId}
          selectedId={selectedId}
        />
        <div className="card map-legend">
          <strong>{t('map.legendTitle')}</strong>
          {isStaffMap &&
            COMPLAINT_STATUS_OPTIONS.map((s) => (
              <div className="legend-item" key={s}>
                <span className={`legend-dot ${complaintStatusBadge(s).replace('badge-', 'dot-')}`} />
                {complaintStatusLabel(s, i18n.language)}
              </div>
            ))}
          {selected && (
            <div className="section" style={{ marginTop: '1rem' }}>
              <strong>{String(selected.properties.title ?? selected.properties.name ?? '')}</strong>
              {selected.properties.complaintCount != null && (
                <p className="hint">
                  {i18n.language === 'kk'
                    ? 'Шағымдар (дөңгелектелген)'
                    : i18n.language === 'en'
                      ? 'Complaints (rounded)'
                      : 'Обращения (округлено)'}
                  : {String(selected.properties.complaintCount)}
                </p>
              )}
              {Boolean(selected.properties.referenceNumber) && (
                <p className="hint">{String(selected.properties.referenceNumber)}</p>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
