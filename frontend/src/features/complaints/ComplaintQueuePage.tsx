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
  urgencyBadge,
  urgencyLabel,
  COMPLAINT_STATUS_OPTIONS,
} from '../../shared/statusLabels';
import AttachmentPreview from './AttachmentPreview';
import SimpleMap from '../../components/SimpleMap';
import { errorMessage } from '../../api/errors';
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
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [target, setTarget] = useState('');
  const canReassign = user?.role === 'DEPARTMENT_HEAD' || user?.role === 'SYSTEM_ADMINISTRATOR';
  const canUpdate = canReassign || user?.role === 'DEPARTMENT_STAFF';
  const canDelete = user?.role === 'SYSTEM_ADMINISTRATOR';

  useEffect(() => {
    if (isCitywide || canReassign)
      referenceDataApi
        .getDepartments()
        .then(setDepartments)
        .catch(() => setDepartments([]));
  }, [isCitywide, canReassign]);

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
      .catch((err) => setError(errorMessage(err, t('fix.loadFailed'))))
      .finally(() => setLoading(false));
  }

  // Changing the language must not reload the list.
  // oxlint-disable-next-line react-hooks/exhaustive-deps
  useEffect(load, [statusFilter, departmentFilter, page, isCitywide]);

  async function toggleExpand(id: string) {
    if (expandedId === id) {
      setExpandedId(null);
      setDetail(null);
      return;
    }
    setNotice(null);
    setExpandedId(id);
    setDetail(null);
    setError(null);
    setTarget('');
    setNote('');
    try {
      const d = await complaintsApi.getById(id);
      setDetail(d);
      setNewStatus(d.allowedStatuses[0] ?? '');
    } catch (err) {
      setError(errorMessage(err, t('fix.loadFailed')));
      setExpandedId(null);
    }
  }

  async function submitStatus() {
    if (!detail || !newStatus) return;
    setUpdating(true);
    setError(null);
    try {
      await complaintsApi.updateStatus(detail.id, newStatus as ComplaintDetail['status'], note || undefined);
      const refreshed = await complaintsApi.getById(detail.id);
      setDetail(refreshed);
      setNewStatus(refreshed.allowedStatuses[0] ?? '');
      setNote('');
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setUpdating(false);
    }
  }

  async function submitDelete() {
    if (!detail) return;
    if (!window.confirm(t('fix.deleteConfirm', { ref: detail.referenceNumber }))) return;
    setUpdating(true);
    setError(null);
    try {
      await complaintsApi.remove(detail.id);
      setNotice(t('fix.deleteDone', { ref: detail.referenceNumber }));
      setExpandedId(null);
      setDetail(null);
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setUpdating(false);
    }
  }

  async function submitReassign() {
    if (!detail || !target) return;
    setUpdating(true);
    setError(null);
    try {
      await complaintsApi.reassign(detail.id, target, note || undefined);
      setExpandedId(null);
      setDetail(null);
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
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
                {referenceDataApi.placeLabel(d, i18n.language)}
              </option>
            ))}
          </select>
        )}
      </div>

      {error && <p role="alert">{error}</p>}
      {notice && (
        <p role="status" className="hint" data-testid="delete-notice">
          {notice}
        </p>
      )}
      {loading && items.length === 0 ? (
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
                    <td>
                      {new Date(c.createdAt).toLocaleDateString(i18n.language)}{' '}
                      {c.urgency && (c.urgency === 'HIGH' || c.urgency === 'CRITICAL') && (
                        <span className={`badge ${urgencyBadge(c.urgency)}`}>
                          {urgencyLabel(c.urgency, i18n.language)}
                        </span>
                      )}{' '}
                      {c.possibleDuplicate && <span className="badge badge-gray">{t('fix.duplicate')}</span>}
                    </td>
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
                            {detail.slaDueAt && (
                              <p className="hint">
                                {t('tasks.slaDueAt')}:{' '}
                                {new Date(detail.slaDueAt).toLocaleString(i18n.language)}
                              </p>
                            )}
                            {detail.duplicateOfReference && (
                              <p className="hint">
                                {t('fix.duplicate')}: {detail.duplicateOfReference}
                              </p>
                            )}
                            {detail.urgency && (
                              <p className="hint">
                                {t('complaints.submit.aiSuggestionLabel')}:{' '}
                                {urgencyLabel(detail.urgency, i18n.language)}. {detail.aiRationale}
                              </p>
                            )}
                            {detail.attachments.length > 0 && (
                              <div
                                data-testid="attachments"
                                style={{
                                  display: 'flex',
                                  gap: '0.75rem',
                                  flexWrap: 'wrap',
                                  margin: '0.5rem 0',
                                }}
                              >
                                {detail.attachments.map((file) => (
                                  <AttachmentPreview key={file.id} file={file} />
                                ))}
                              </div>
                            )}
                            {detail.latitude != null && detail.longitude != null && (
                              <SimpleMap
                                height={240}
                                points={[
                                  {
                                    id: detail.id,
                                    lat: detail.latitude,
                                    lng: detail.longitude,
                                    label: detail.referenceNumber,
                                    dotClass: 'dot-red',
                                  },
                                ]}
                              />
                            )}
                            {canUpdate && detail.allowedStatuses.length > 0 && (
                              <div className="card" data-testid="status-form" style={{ marginTop: '0.5rem' }}>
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
                                    {detail.allowedStatuses.map((s) => (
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
                            )}
                            {canReassign && !['RESOLVED', 'REJECTED', 'CLOSED'].includes(detail.status) && (
                              <div
                                className="card"
                                data-testid="reassign-form"
                                style={{ marginTop: '0.5rem' }}
                              >
                                <strong>{t('fix.reassign')}</strong>
                                <div
                                  style={{
                                    display: 'flex',
                                    gap: '0.5rem',
                                    margin: '0.5rem 0',
                                    flexWrap: 'wrap',
                                  }}
                                >
                                  <select
                                    value={target}
                                    onChange={(e) => setTarget(e.target.value)}
                                    style={{ margin: 0, maxWidth: 260 }}
                                  >
                                    <option value="">{t('tasks.chooseDepartment')}</option>
                                    {departments
                                      .filter((d) => d.id !== detail.departmentId)
                                      .map((d) => (
                                        <option key={d.id} value={d.id}>
                                          {referenceDataApi.placeLabel(d, i18n.language)}
                                        </option>
                                      ))}
                                  </select>
                                  <button
                                    type="button"
                                    onClick={submitReassign}
                                    disabled={updating || !target}
                                  >
                                    {t('fix.reassign')}
                                  </button>
                                </div>
                              </div>
                            )}
                            {canDelete && (
                              <div
                                className="card"
                                data-testid="delete-complaint"
                                style={{ marginTop: '0.5rem' }}
                              >
                                <strong>{t('fix.deleteTitle')}</strong>
                                {detail.deletableAfter && new Date(detail.deletableAfter) <= new Date() ? (
                                  <div style={{ marginTop: '0.5rem' }}>
                                    <button
                                      type="button"
                                      className="btn-danger"
                                      onClick={submitDelete}
                                      disabled={updating}
                                    >
                                      {t('fix.deleteCta')}
                                    </button>
                                  </div>
                                ) : (
                                  <p className="hint" style={{ margin: '0.5rem 0 0' }}>
                                    {detail.deletableAfter
                                      ? t('fix.deleteNotYet', {
                                          date: new Date(detail.deletableAfter).toLocaleDateString(
                                            i18n.language,
                                          ),
                                        })
                                      : t('fix.deleteOnlyFinished')}
                                  </p>
                                )}
                              </div>
                            )}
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
