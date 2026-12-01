import { Fragment, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import {
  Database,
  MessageSquareWarning,
  Gauge,
  Map as MapIcon,
  Truck,
  Download,
  Copy,
  Check,
} from 'lucide-react';
import * as opendataApi from './opendataApi';
import type { DatasetSummary } from './opendataApi';
import SimpleMap, { type SimpleMapPolygon } from '../../components/SimpleMap';

interface OpenDataFeature {
  properties: Record<string, unknown>;
  geometry: { type: string; coordinates: unknown };
}

interface OpenDataFeatureCollection {
  type: 'FeatureCollection';
  features: OpenDataFeature[];
}

function isFeatureCollection(v: unknown): v is OpenDataFeatureCollection {
  return typeof v === 'object' && v !== null && (v as Record<string, unknown>).type === 'FeatureCollection';
}

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const CATEGORY_ICON: Record<string, typeof Database> = {
  complaints: MessageSquareWarning,
  performance: Gauge,
  geography: MapIcon,
  transport: Truck,
};

const FREQUENCY_BADGE: Record<string, string> = {
  REALTIME: 'badge-green',
  DAILY: 'badge-blue',
  WEEKLY: 'badge-orange',
  MONTHLY: 'badge-gray',
};

/** "avgResolutionHours" -> "Avg resolution hours"; "districtId" -> "District". */
function humanizeKey(key: string): string {
  const spaced = key
    .replace(/([a-z0-9])([A-Z])/g, '$1 $2')
    .replace(/[_-]+/g, ' ')
    .replace(/\bid\b/gi, '')
    .replace(/\s+/g, ' ')
    .trim()
    .toLowerCase();
  return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}

function isPlainObject(v: unknown): v is Record<string, unknown> {
  return typeof v === 'object' && v !== null && !Array.isArray(v);
}

function copyToClipboard(text: string, onDone: () => void) {
  if (!navigator.clipboard) return;
  navigator.clipboard
    .writeText(text)
    .then(onDone)
    .catch(() => {
      /* clipboard blocked — silently ignore */
    });
}

/** One table cell, formatted by value type: numbers right-aligned, booleans as
 *  badges, UUIDs shortened, nested objects as compact code, empty as a dash. */
function Cell({ value }: { value: unknown }) {
  if (value === null || value === undefined || value === '') {
    return <span className="cell-muted">—</span>;
  }
  if (typeof value === 'number' && Number.isFinite(value)) {
    const rounded = Math.round(value * 100) / 100;
    return (
      <span className="cell-num">{rounded.toLocaleString(undefined, { maximumFractionDigits: 2 })}</span>
    );
  }
  if (typeof value === 'boolean') {
    return <span className={`badge ${value ? 'badge-green' : 'badge-gray'}`}>{String(value)}</span>;
  }
  if (typeof value === 'string') {
    if (UUID_RE.test(value)) {
      return (
        <code className="cell-code" title={value}>
          {value.slice(0, 8)}…
        </code>
      );
    }
    return <span title={value.length > 48 ? value : undefined}>{value}</span>;
  }
  return <code className="cell-code">{JSON.stringify(value)}</code>;
}

function JsonBlock({ value }: { value: unknown }) {
  const { t } = useTranslation();
  const [copied, setCopied] = useState(false);
  const text = useMemo(() => JSON.stringify(value, null, 2), [value]);

  return (
    <div className="json-block">
      <button
        type="button"
        className="btn-ghost btn-sm json-block-copy"
        onClick={() =>
          copyToClipboard(text, () => {
            setCopied(true);
            setTimeout(() => setCopied(false), 1500);
          })
        }
      >
        {copied ? <Check size={13} /> : <Copy size={13} />}
        {copied ? t('opendata.copied') : t('opendata.copy')}
      </button>
      <pre>{text}</pre>
    </div>
  );
}

/**
 * Mini-project #9 (Open Data Portal). Dataset content shapes vary by slug (see the
 * backend's {@code GetDatasetContentUseCase} switch): arrays of flat rows, a GeoJSON
 * FeatureCollection, or (defensively) any other JSON. Each is rendered in its own
 * polished view rather than dropping raw JSON on the page.
 */
export default function OpenDataPage() {
  const { t } = useTranslation();
  const [datasets, setDatasets] = useState<DatasetSummary[]>([]);
  const [selected, setSelected] = useState<DatasetSummary | null>(null);
  const [content, setContent] = useState<unknown>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    opendataApi
      .getDatasets()
      .then(setDatasets)
      .catch(() => setDatasets([]));
  }, []);

  async function open(ds: DatasetSummary) {
    setSelected(ds);
    setLoading(true);
    setContent(null);
    try {
      const data = await opendataApi.getDataset(ds.slug);
      setContent(data);
    } finally {
      setLoading(false);
    }
  }

  function download() {
    if (!selected || content === null) return;
    const blob = new Blob([JSON.stringify(content, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${selected.slug}.json`;
    a.click();
    URL.revokeObjectURL(url);
  }

  const rows = Array.isArray(content) ? (content as unknown[]) : null;
  const objectRows = rows?.filter(isPlainObject) as Record<string, unknown>[] | undefined;
  const columns = useMemo(() => {
    if (!objectRows || objectRows.length === 0) return [];
    const set = new Set<string>();
    for (const row of objectRows) Object.keys(row).forEach((k) => set.add(k));
    return [...set];
  }, [objectRows]);

  const polygons: SimpleMapPolygon[] = useMemo(() => {
    if (!isFeatureCollection(content)) return [];
    return content.features
      .filter((f) => f.geometry.type === 'MultiPolygon' || f.geometry.type === 'Polygon')
      .map((f, idx) => {
        const raw = f.geometry.coordinates as number[][][][] | number[][][];
        const polyList = f.geometry.type === 'MultiPolygon' ? (raw as number[][][][]) : [raw as number[][][]];
        const rings: [number, number][][] = [];
        polyList.forEach((poly) =>
          poly.forEach((ring) => rings.push(ring.map(([lng, lat]) => [lat, lng] as [number, number]))),
        );
        return { id: String(idx), rings, label: String(f.properties.name ?? '') };
      });
  }, [content]);

  function renderContent() {
    if (loading) {
      return (
        <div className="skeleton-table" aria-hidden="true">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="skeleton-row" />
          ))}
        </div>
      );
    }

    if (isFeatureCollection(content)) {
      const props = content.features.map((f) => f.properties);
      const featureCols = [...new Set(props.flatMap((p) => Object.keys(p)))];
      return (
        <>
          <SimpleMap points={[]} polygons={polygons} />
          {props.length > 0 && (
            <div className="table-wrap section">
              <table className="data-table">
                <thead>
                  <tr>
                    {featureCols.map((k) => (
                      <th key={k}>{humanizeKey(k)}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {props.map((p, idx) => (
                    <tr key={idx}>
                      {featureCols.map((k) => (
                        <td key={k}>
                          <Cell value={p[k]} />
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      );
    }

    if (rows && objectRows && objectRows.length > 0) {
      return (
        <>
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  {columns.map((k) => (
                    <th key={k}>{humanizeKey(k)}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {objectRows.map((row, idx) => (
                  <tr key={idx}>
                    {columns.map((k) => (
                      <td key={k}>
                        <Cell value={row[k]} />
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="table-caption">{t('opendata.rows', { count: objectRows.length })}</p>
        </>
      );
    }

    if (rows && rows.length > 0) {
      // Array of primitives — single column.
      return (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('opendata.value')}</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((v, idx) => (
                <tr key={idx}>
                  <td>
                    <Cell value={v} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
    }

    if (rows) {
      return (
        <div className="empty-state">
          <Database size={28} strokeWidth={1.5} className="empty-icon" />
          {t('opendata.noRows')}
        </div>
      );
    }

    if (isPlainObject(content)) {
      return (
        <dl className="detail-list">
          {Object.entries(content).map(([k, v]) => (
            <Fragment key={k}>
              <dt>{humanizeKey(k)}</dt>
              <dd>{isPlainObject(v) || Array.isArray(v) ? <JsonBlock value={v} /> : <Cell value={v} />}</dd>
            </Fragment>
          ))}
        </dl>
      );
    }

    return <JsonBlock value={content} />;
  }

  const rowCount = objectRows?.length ?? rows?.length ?? null;
  const featureCount = isFeatureCollection(content) ? content.features.length : null;

  return (
    <div className="opendata-page">
      <div className="page-header">
        <h1>{t('opendata.title')}</h1>
        <p>{t('opendata.subtitle')}</p>
      </div>

      <div className="dataset-grid section">
        {datasets.map((ds) => {
          const Icon = CATEGORY_ICON[ds.category ?? ''] ?? Database;
          const isActive = selected?.id === ds.id;
          return (
            <button
              key={ds.id}
              type="button"
              className={`dataset-card ${isActive ? 'is-active' : ''}`}
              onClick={() => open(ds)}
              aria-pressed={isActive}
            >
              <div className="dataset-card-top">
                <span className="dataset-card-icon">
                  <Icon size={18} strokeWidth={1.75} />
                </span>
                <span className={`badge ${FREQUENCY_BADGE[ds.updateFrequency] ?? 'badge-gray'}`}>
                  {t(`opendata.frequency.${ds.updateFrequency}`, ds.updateFrequency)}
                </span>
              </div>
              <h3>{t(`opendata.datasets.${ds.slug}.title`, ds.title ?? '')}</h3>
              <p>{t(`opendata.datasets.${ds.slug}.description`, ds.description ?? '')}</p>
              {ds.category && (
                <span className="dataset-card-cat">
                  {t(`opendata.categories.${ds.category}`, ds.category)}
                </span>
              )}
            </button>
          );
        })}
      </div>

      {!selected ? (
        <div className="card empty-state">
          <Database size={32} strokeWidth={1.5} className="empty-icon" />
          {t('opendata.pickPrompt')}
        </div>
      ) : (
        <div className="card data-panel">
          <div className="data-panel-head">
            <div>
              <h2 className="data-panel-title">
                {t(`opendata.datasets.${selected.slug}.title`, selected.title ?? '')}
              </h2>
              {selected.description && (
                <p className="data-panel-desc">
                  {t(`opendata.datasets.${selected.slug}.description`, selected.description ?? '')}
                </p>
              )}
              <div className="data-panel-meta">
                {selected.category && (
                  <span className="meta-chip">
                    {t(`opendata.categories.${selected.category}`, selected.category)}
                  </span>
                )}
                <span className="meta-chip">
                  {t(`opendata.frequency.${selected.updateFrequency}`, selected.updateFrequency)}
                </span>
                {featureCount !== null && (
                  <span className="meta-chip">{t('opendata.featureCount', { count: featureCount })}</span>
                )}
                {featureCount === null && rowCount !== null && (
                  <span className="meta-chip">{t('opendata.rows', { count: rowCount })}</span>
                )}
              </div>
            </div>
            <button
              type="button"
              className="btn-secondary btn-sm data-panel-download"
              onClick={download}
              disabled={loading || content === null}
            >
              <Download size={14} />
              {t('opendata.download')}
            </button>
          </div>
          {renderContent()}
        </div>
      )}
    </div>
  );
}
