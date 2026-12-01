import { Fragment, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as complaintsApi from './complaintsApi';
import type { ComplaintSummary, ComplaintDetail } from './complaintsApi';
import { complaintStatusBadge, complaintStatusLabel } from '../../shared/statusLabels';
import Spinner from '../../components/Spinner';
import { Inbox } from 'lucide-react';

export default function MyComplaintsPage() {
  const { t, i18n } = useTranslation();
  const [items, setItems] = useState<ComplaintSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [detail, setDetail] = useState<ComplaintDetail | null>(null);
  const [downloadError, setDownloadError] = useState(false);
  const [ratingValue, setRatingValue] = useState(5);
  const [ratingComment, setRatingComment] = useState('');
  const [ratingSubmitting, setRatingSubmitting] = useState(false);

  function load() {
    setLoading(true);
    complaintsApi
      .mine(0, 50)
      .then((res) => setItems(res.items))
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  async function toggleExpand(id: string) {
    if (expandedId === id) {
      setExpandedId(null);
      setDetail(null);
      return;
    }
    setDownloadError(false);
    setExpandedId(id);
    setDetail(null);
    const d = await complaintsApi.getById(id);
    setDetail(d);
    setRatingValue(5);
    setRatingComment('');
  }

  async function submitRating() {
    if (!detail) return;
    setRatingSubmitting(true);
    try {
      await complaintsApi.rate(detail.id, ratingValue, ratingComment || undefined);
      const refreshed = await complaintsApi.getById(detail.id);
      setDetail(refreshed);
      load();
    } finally {
      setRatingSubmitting(false);
    }
  }

  return (
    <div className="my-complaints-page">
      <div className="page-header">
        <h1>{t('placeholders.myComplaints')}</h1>
      </div>
      {loading ? (
        <p className="hint">{t('common.loading')}</p>
      ) : items.length === 0 ? (
        <div className="empty-state">
          <Inbox size={32} strokeWidth={1.5} className="empty-icon" />
          {t('complaints.mine.empty')}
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
                            {detail.attachments.map((file) => (
                              <button
                                key={file.id}
                                onClick={() => {
                                  setDownloadError(false);
                                  complaintsApi
                                    .downloadAttachment(file.id, file.fileName)
                                    .catch(() => setDownloadError(true));
                                }}
                              >
                                {file.fileName}
                              </button>
                            ))}
                            {downloadError && <p role="alert">{t('common.downloadError')}</p>}
                            {detail.history.length > 0 && (
                              <ul className="timeline">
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
                            {(detail.status === 'RESOLVED' || detail.status === 'CLOSED') &&
                              !detail.rating && (
                                <div className="card" style={{ marginTop: '0.75rem' }}>
                                  <strong>{t('complaints.mine.rateTitle')}</strong>
                                  <div
                                    style={{
                                      display: 'flex',
                                      gap: '0.5rem',
                                      alignItems: 'center',
                                      margin: '0.5rem 0',
                                    }}
                                  >
                                    <select
                                      value={ratingValue}
                                      onChange={(e) => setRatingValue(Number(e.target.value))}
                                      style={{ width: 80, margin: 0 }}
                                    >
                                      {[5, 4, 3, 2, 1].map((v) => (
                                        <option key={v} value={v}>
                                          {v}
                                        </option>
                                      ))}
                                    </select>
                                    <input
                                      value={ratingComment}
                                      onChange={(e) => setRatingComment(e.target.value)}
                                      placeholder={t('complaints.mine.ratingComment')}
                                      style={{ margin: 0, maxWidth: 280 }}
                                    />
                                    <button type="button" onClick={submitRating} disabled={ratingSubmitting}>
                                      {t('complaints.mine.submitRating')}
                                    </button>
                                  </div>
                                </div>
                              )}
                            {detail.rating && (
                              <p className="hint">
                                {t('complaints.mine.yourRating')}: {detail.rating}/5
                              </p>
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
    </div>
  );
}
