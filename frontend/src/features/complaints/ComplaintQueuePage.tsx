import { Fragment, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as complaintsApi from './complaintsApi';
import type { ComplaintSummary, ComplaintDetail } from './complaintsApi';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { Department } from '../referencedata/referenceDataApi';
import { useAuth } from '../auth/authState';
import {
  complaintStatusBadge,
  complaintStatusLabel,
  COMPLAINT_STATUS_OPTIONS,
} from '../../shared/statusLabels';
import Spinner from '../../components/Spinner';
import { Inbox } from 'lucide-react';

const CITYWIDE_ROLES = new Set(['CITY_EXECUTIVE', 'SYSTEM_ADMINISTRATOR']);

/** Mini-project #1, staff side. Department-scoped roles are pinned server-side
 *  regardless of what filter they send (see ComplaintController.queue) -- the
 *  department filter is only rendered here for the two city-wide roles, matching that
 *  same scoping rule on the client so the UI never implies a filter that has no effect. */
export default function ComplaintQueuePage() {
  const { t, i18n } = useTranslation();
  const { user } = useAuth();
  const isCitywide = user ? CITYWIDE_ROLES.has(user.role) : false;
  const [departments, setDepartments] = useState<Department[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<ComplaintSummary[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [detail, setDetail] = useState<ComplaintDetail | null>(null);
  const [newStatus, setNewStatus] = useState('');
  const [note, setNote] = useState('');
  const [updating, setUpdating] = useState(false);

  useEffect(() => {
    if (isCitywide)
      referenceDataApi
        .getDepartments()
        .then(setDepartments)
        .catch(() => setDepartments([]));
  }, [isCitywide]);

  function load() {
    setLoading(true);
    complaintsApi
      .queue({
        status: statusFilter || undefined,
        departmentId: isCitywide ? departmentFilter || undefined : undefined,
        page,
        size: 20,
      })
      .then((res) => {
        setItems(res.items);
        setTotalPages(res.totalPages);
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, [statusFilter, departmentFilter, page, isCitywide]);

  async function toggleExpand(id: string) {
    if (expandedId === id) {
      setExpandedId(null);
      setDetail(null);
      return;
    }
    setExpandedId(id);
    setDetail(null);
    const d = await complaintsApi.getById(id);
    setDetail(d);
    setNewStatus(d.status);
    setNote('');
  }

  async function submitStatus() {
    if (!detail || !newStatus) return;
    setUpdating(true);
    try {
      await complaintsApi.updateStatus(detail.id, newStatus as ComplaintDetail['status'], note || undefined);
      const refreshed = await complaintsApi.getById(detail.id);
      setDetail(refreshed);
      load();
    } finally {
      setUpdating(false);
    }
  }

  return (
    <div className="complaint-queue-page">
      <div className="page-header">
        <h1>{t('placeholders.complaintQueue')}</h1>
      </div>

      <div className="toolbar">
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
        >
          <option value="">{t('map.allStatuses')}</option>
          {COMPLAINT_STATUS_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {complaintStatusLabel(s, i18n.language)}
            </option>
          ))}
        </select>
        {isCitywide && (
          <select
            value={departmentFilter}
            onChange={(e) => {
              setDepartmentFilter(e.target.value);
              setPage(0);
            }}
          >
            <option value="">{t('dashboard.allDepartments')}</option>
            {departments.map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </select>
        )}
      </div>

      {loading ? (
        <p className="hint">{t('common.loading')}</p>
      ) : items.length === 0 ? (
        <div className="empty-state">
          <Inbox size={32} strokeWidth={1.5} className="empty-icon" />
          {t('complaints.queue.empty')}
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('complaints.fields.title')}</th>
                <th>{t('complaints.mine.reference')}</th>
                <th>{t('complaints.mine.status')}</th>
                <th>{t('complaints.mine.createdAt')}</th>
              </tr>
            </thead>
            <tbody>
              {items.map((c) => (
                <Fragment key={c.id}>
                  <tr className="is-clickable" onClick={() => toggleExpand(c.id)}>
                    <td>{c.title}</td>
                    <td>{c.referenceNumber}</td>
                    <td>
                      <span className={`badge ${complaintStatusBadge(c.status)}`}>
                        {complaintStatusLabel(c.status, i18n.language)}
                      </span>
                    </td>
                    <td>{new Date(c.createdAt).toLocaleDateString(i18n.language)}</td>
                  </tr>
                  {expandedId === c.id && (
                    <tr>
                      <td colSpan={4}>
                        {!detail ? (
                          <Spinner label={t('common.loading')} />
                        ) : (
                          <div>
                            <p>{detail.description}</p>
                            {detail.addressText && <p className="hint">{detail.addressText}</p>}
                            <div className="card" style={{ marginTop: '0.5rem' }}>
                              <strong>{t('complaints.queue.updateStatus')}</strong>
                              <div
                                style={{
                                  display: 'flex',
                                  gap: '0.5rem',
                                  alignItems: 'center',
                                  margin: '0.5rem 0',
                                  flexWrap: 'wrap',
                                }}
                              >
                                <select
                                  value={newStatus}
                                  onChange={(e) => setNewStatus(e.target.value)}
                                  style={{ margin: 0, maxWidth: 200 }}
                                >
                                  {COMPLAINT_STATUS_OPTIONS.map((s) => (
                                    <option key={s} value={s}>
                                      {complaintStatusLabel(s, i18n.language)}
                                    </option>
                                  ))}
                                </select>
                                <input
                                  value={note}
                                  onChange={(e) => setNote(e.target.value)}
                                  placeholder={t('complaints.queue.notePlaceholder')}
                                  style={{ margin: 0, maxWidth: 280 }}
                                />
                                <button type="button" onClick={submitStatus} disabled={updating}>
                                  {t('complaints.queue.updateCta')}
                                </button>
                              </div>
                            </div>
                            {detail.history.length > 0 && (
                              <ul className="timeline" style={{ marginTop: '0.75rem' }}>
                                {detail.history.map((h, idx) => (
                                  <li key={idx}>
                                    {complaintStatusLabel(h.toStatus, i18n.language)}
                                    {h.note ? ` — ${h.note}` : ''}
                                    <span className="timeline-time">
                                      {new Date(h.changedAt).toLocaleString(i18n.language)}
                                    </span>
                                  </li>
                                ))}
                              </ul>
                            )}
                          </div>
                        )}
                      </td>
                    </tr>
                  )}
                </Fragment>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {totalPages > 1 && (
        <div className="form-actions" style={{ justifyContent: 'center', marginTop: '1rem' }}>
          <button type="button" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
            ←
          </button>
          <span className="hint">
            {page + 1} / {totalPages}
          </span>
          <button type="button" disabled={page >= totalPages - 1} onClick={() => setPage((p) => p + 1)}>
            →
          </button>
        </div>
      )}
    </div>
  );
}
