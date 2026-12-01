import { Fragment, useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import * as tasksApi from './tasksApi';
import type { TaskSummary, TaskDetail, StaffDirectoryEntry } from './tasksApi';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { Department } from '../referencedata/referenceDataApi';
import { useAuth } from '../auth/authState';
import { taskStatusBadge, taskStatusLabel, TASK_STATUS_OPTIONS } from '../../shared/statusLabels';
import { errorMessage } from '../../api/errors';
import Spinner from '../../components/Spinner';
import { ClipboardX } from 'lucide-react';

const CITYWIDE_ROLES = new Set(['CITY_EXECUTIVE', 'SYSTEM_ADMINISTRATOR']);
const CAN_CREATE_ROLES = new Set(['DEPARTMENT_HEAD', 'CITY_EXECUTIVE', 'SYSTEM_ADMINISTRATOR']);
const CAN_ASSIGN_ROLES = new Set(['DEPARTMENT_HEAD', 'SYSTEM_ADMINISTRATOR']);
const CAN_UPDATE_STATUS_ROLES = new Set(['DEPARTMENT_STAFF', 'DEPARTMENT_HEAD']);

/** Mini-project #4 ("поручения" -- task/directive control system), staff-only. The
 *  role gates below (CAN_CREATE_ROLES etc.) mirror the @PreAuthorize rules on
 *  TaskController exactly -- they only control what's *rendered*; the server enforces
 *  the real permission check independently, same pattern as RouteGuards. */
export default function TaskQueuePage() {
  const { t, i18n } = useTranslation();
  const { user } = useAuth();
  const role = user?.role ?? '';
  const isCitywide = CITYWIDE_ROLES.has(role);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<TaskSummary[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [detail, setDetail] = useState<TaskDetail | null>(null);
  const [staff, setStaff] = useState<StaffDirectoryEntry[]>([]);
  const [assigneeId, setAssigneeId] = useState('');
  const [newStatus, setNewStatus] = useState('');
  const [reason, setReason] = useState('');
  const [commentBody, setCommentBody] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [showCreate, setShowCreate] = useState(false);
  const [createTitle, setCreateTitle] = useState('');
  const [createDescription, setCreateDescription] = useState('');
  const [createDepartmentId, setCreateDepartmentId] = useState('');

  useEffect(() => {
    referenceDataApi
      .getDepartments()
      .then(setDepartments)
      .catch(() => setDepartments([]));
  }, []);

  function load() {
    setLoading(true);
    tasksApi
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
    setExpandedId(id);
    setDetail(null);
    const d = await tasksApi.getById(id);
    setDetail(d);
    setNewStatus(d.allowedStatuses[0] ?? '');
    setReason('');
    setCommentBody('');
    setAssigneeId('');
    if (CAN_ASSIGN_ROLES.has(role)) {
      tasksApi
        .listStaff(d.departmentId)
        .then((rows) =>
          setStaff(rows.filter((s) => s.role === 'DEPARTMENT_STAFF' && s.userId !== user?.userId)),
        )
        .catch(() => setStaff([]));
    }
  }

  async function refreshDetail() {
    if (!detail) return;
    const refreshed = await tasksApi.getById(detail.id);
    setDetail(refreshed);
    setNewStatus(refreshed.allowedStatuses[0] ?? '');
  }

  async function submitAssign() {
    if (!detail || !assigneeId) return;
    setBusy(true);
    setError(null);
    try {
      await tasksApi.assign(detail.id, assigneeId);
      await refreshDetail();
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  async function submitStatus() {
    if (!detail || !newStatus) return;
    setBusy(true);
    setError(null);
    try {
      await tasksApi.updateStatus(detail.id, newStatus as TaskDetail['status'], reason || undefined);
      await refreshDetail();
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  async function submitComment() {
    if (!detail || !commentBody.trim()) return;
    setBusy(true);
    setError(null);
    try {
      await tasksApi.addComment(detail.id, commentBody.trim(), true);
      setCommentBody('');
      await refreshDetail();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  async function submitCreate(e: FormEvent) {
    e.preventDefault();
    const target = isCitywide ? createDepartmentId : user?.departmentId;
    if (!createTitle.trim() || !target) return;
    setBusy(true);
    setError(null);
    try {
      await tasksApi.createManual(createTitle.trim(), createDescription.trim(), target);
      setCreateTitle('');
      setCreateDescription('');
      setCreateDepartmentId('');
      setShowCreate(false);
      load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="task-queue-page">
      <div
        className="page-header"
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'flex-end',
          flexWrap: 'wrap',
          gap: '0.5rem',
        }}
      >
        <div>
          <h1>{t('placeholders.taskQueue')}</h1>
        </div>
        {CAN_CREATE_ROLES.has(role) && (
          <button type="button" onClick={() => setShowCreate((v) => !v)}>
            {t('tasks.createCta')}
          </button>
        )}
      </div>

      {showCreate && (
        <form className="card section form-card" onSubmit={submitCreate}>
          <label htmlFor="ct">{t('complaints.fields.title')}</label>
          <input id="ct" value={createTitle} onChange={(e) => setCreateTitle(e.target.value)} />
          <label htmlFor="cd">{t('complaints.fields.description')}</label>
          <textarea
            id="cd"
            rows={3}
            value={createDescription}
            onChange={(e) => setCreateDescription(e.target.value)}
          />
          <label htmlFor="cdept">{t('dashboard.department')}</label>
          <select
            id="cdept"
            disabled={!isCitywide}
            value={isCitywide ? createDepartmentId : (user?.departmentId ?? '')}
            onChange={(e) => setCreateDepartmentId(e.target.value)}
          >
            <option value="">{t('tasks.chooseDepartment')}</option>
            {departments
              .filter((d) => isCitywide || d.id === user?.departmentId)
              .map((d) => (
                <option key={d.id} value={d.id}>
                  {referenceDataApi.placeLabel(d, i18n.language)}
                </option>
              ))}
          </select>
          <div className="form-actions">
            <button type="submit" disabled={busy}>
              {t('tasks.createSubmit')}
            </button>
          </div>
        </form>
      )}

      <div className="toolbar">
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
        >
          <option value="">{t('map.allStatuses')}</option>
          {TASK_STATUS_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {taskStatusLabel(s, i18n.language)}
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
      {loading ? (
        <p className="hint">{t('common.loading')}</p>
      ) : items.length === 0 ? (
        <div className="empty-state">
          <ClipboardX size={32} strokeWidth={1.5} className="empty-icon" />
          {t('tasks.empty')}
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('complaints.fields.title')}</th>
                <th>{t('complaints.mine.status')}</th>
                <th>{t('tasks.slaDueAt')}</th>
              </tr>
            </thead>
            <tbody>
              {items.map((task) => (
                <Fragment key={task.id}>
                  <tr className="is-clickable" onClick={() => toggleExpand(task.id)}>
                    <td>{task.title}</td>
                    <td>
                      <span className={`badge ${taskStatusBadge(task.status)}`}>
                        {taskStatusLabel(task.status, i18n.language)}
                      </span>
                    </td>
                    <td>{task.slaDueAt ? new Date(task.slaDueAt).toLocaleDateString(i18n.language) : '—'}</td>
                  </tr>
                  {expandedId === task.id && (
                    <tr>
                      <td colSpan={3}>
                        {!detail ? (
                          <Spinner label={t('common.loading')} />
                        ) : (
                          <div>
                            {detail.description && <p>{detail.description}</p>}

                            {CAN_ASSIGN_ROLES.has(role) && (
                              <div className="card" style={{ marginBottom: '0.6rem' }}>
                                <strong>{t('tasks.assignTitle')}</strong>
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
                                    value={assigneeId}
                                    onChange={(e) => setAssigneeId(e.target.value)}
                                    style={{ margin: 0, maxWidth: 240 }}
                                  >
                                    <option value="">{t('tasks.chooseAssignee')}</option>
                                    {staff.map((s) => (
                                      <option key={s.userId} value={s.userId}>
                                        {s.fullName}
                                      </option>
                                    ))}
                                  </select>
                                  <button type="button" onClick={submitAssign} disabled={busy || !assigneeId}>
                                    {t('tasks.assignCta')}
                                  </button>
                                </div>
                                {staff.length === 0 && <p className="hint">{t('tasks.noStaff')}</p>}
                              </div>
                            )}

                            {CAN_UPDATE_STATUS_ROLES.has(role) &&
                              detail.allowedStatuses.length > 0 &&
                              (role === 'DEPARTMENT_HEAD' || detail.assigneeId === user?.userId) && (
                                <div className="card" style={{ marginBottom: '0.6rem' }}>
                                  <strong>{t('tasks.updateStatusTitle')}</strong>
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
                                          {taskStatusLabel(s, i18n.language)}
                                        </option>
                                      ))}
                                    </select>
                                    <input
                                      value={reason}
                                      onChange={(e) => setReason(e.target.value)}
                                      placeholder={t('tasks.reasonPlaceholder')}
                                      style={{ margin: 0, maxWidth: 260 }}
                                    />
                                    <button type="button" onClick={submitStatus} disabled={busy}>
                                      {t('tasks.updateStatusCta')}
                                    </button>
                                  </div>
                                </div>
                              )}

                            {detail.history.length > 0 && (
                              <ul className="timeline">
                                {detail.history.map((h, idx) => (
                                  <li key={idx}>
                                    {taskStatusLabel(h.toStatus, i18n.language)}
                                    {h.reason ? ` — ${h.reason}` : ''}
                                    <span className="timeline-time">
                                      {new Date(h.changedAt).toLocaleString(i18n.language)}
                                    </span>
                                  </li>
                                ))}
                              </ul>
                            )}

                            <div className="section" style={{ marginTop: '0.75rem' }}>
                              <strong>{t('tasks.commentsTitle')}</strong>
                              <div className="comment-list">
                                {detail.comments.length === 0 && (
                                  <p className="hint">{t('tasks.noComments')}</p>
                                )}
                                {detail.comments.map((c) => (
                                  <div className="comment-item" key={c.id}>
                                    <div className="comment-item-meta">
                                      {new Date(c.createdAt).toLocaleString(i18n.language)}
                                    </div>
                                    {c.body}
                                  </div>
                                ))}
                              </div>
                              <div style={{ display: 'flex', gap: '0.5rem' }}>
                                <input
                                  value={commentBody}
                                  onChange={(e) => setCommentBody(e.target.value)}
                                  placeholder={t('tasks.commentPlaceholder')}
                                  style={{ margin: 0 }}
                                />
                                <button type="button" onClick={submitComment} disabled={busy}>
                                  {t('tasks.commentCta')}
                                </button>
                              </div>
                            </div>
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
