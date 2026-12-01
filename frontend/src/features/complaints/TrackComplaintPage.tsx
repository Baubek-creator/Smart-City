import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import * as complaintsApi from './complaintsApi';
import type { ComplaintDetail } from './complaintsApi';
import { complaintStatusBadge, complaintStatusLabel } from '../../shared/statusLabels';

export default function TrackComplaintPage() {
  const { t, i18n } = useTranslation();
  const [downloadToken, setDownloadToken] = useState('');
  const [mode, setMode] = useState<'reference' | 'token'>('reference');
  const [value, setValue] = useState('');
  const [secretToken, setSecretToken] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [detail, setDetail] = useState<ComplaintDetail | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!value.trim() || (mode === 'reference' && !secretToken.trim())) return;
    setLoading(true);
    setError(null);
    setDetail(null);
    try {
      const result =
        mode === 'reference'
          ? await complaintsApi.trackByReference(value.trim(), secretToken.trim())
          : await complaintsApi.trackByAnonymousToken(value.trim());
      setDownloadToken(mode === 'reference' ? secretToken.trim() : value.trim());
      setDetail(result);
    } catch {
      setError(t('complaints.track.notFound'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="track-complaint-page">
      <div className="page-header">
        <h1>{t('placeholders.trackComplaint')}</h1>
        <p>{t('complaints.track.subtitle')}</p>
      </div>

      <div className="card form-card section">
        <form onSubmit={handleSubmit}>
          <div className="pill-group" style={{ marginBottom: '0.75rem' }}>
            <button
              type="button"
              className={`pill-button ${mode === 'reference' ? 'is-active' : ''}`}
              onClick={() => setMode('reference')}
            >
              {t('complaints.track.byReference')}
            </button>
            <button
              type="button"
              className={`pill-button ${mode === 'token' ? 'is-active' : ''}`}
              onClick={() => setMode('token')}
            >
              {t('complaints.track.byToken')}
            </button>
          </div>
          <label htmlFor="trackValue">
            {mode === 'reference' ? t('complaints.track.referenceLabel') : t('complaints.track.tokenLabel')}
          </label>
          <input id="trackValue" value={value} onChange={(e) => setValue(e.target.value)} />
          {mode === 'reference' && (
            <>
              <label htmlFor="trackingSecret">{t('complaints.track.tokenLabel')}</label>
              <input
                id="trackingSecret"
                value={secretToken}
                onChange={(e) => setSecretToken(e.target.value)}
                required
              />
            </>
          )}
          {error && <div role="alert">{error}</div>}
          <div className="form-actions">
            <button type="submit" disabled={loading}>
              {loading ? t('common.loading') : t('complaints.track.searchCta')}
            </button>
          </div>
        </form>
      </div>

      {detail && (
        <div className="card section">
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'flex-start',
              gap: '1rem',
              flexWrap: 'wrap',
            }}
          >
            <div>
              <h2 style={{ margin: '0 0 0.25rem' }}>{detail.title}</h2>
              <p className="hint" style={{ margin: 0 }}>
                {detail.referenceNumber}
              </p>
            </div>
            <span className={`badge ${complaintStatusBadge(detail.status)}`}>
              {complaintStatusLabel(detail.status, i18n.language)}
            </span>
          </div>
          <p>{detail.description}</p>
          <dl className="detail-list">
            {detail.addressText && (
              <>
                <dt>{t('complaints.fields.address')}</dt>
                <dd>{detail.addressText}</dd>
              </>
            )}
            <dt>{t('complaints.track.submittedAt')}</dt>
            <dd>{new Date(detail.createdAt).toLocaleString(i18n.language)}</dd>
            <dt>{t('complaints.track.updatedAt')}</dt>
            <dd>{new Date(detail.updatedAt).toLocaleString(i18n.language)}</dd>
            {detail.resolutionNote && (
              <>
                <dt>{t('complaints.track.resolutionNote')}</dt>
                <dd>{detail.resolutionNote}</dd>
              </>
            )}
          </dl>

          {detail.history.length > 0 && (
            <div className="section">
              <h3>{t('complaints.track.history')}</h3>
              <ul className="timeline">
                {detail.history.map((h, idx) => (
                  <li key={idx}>
                    {h.fromStatus ? `${complaintStatusLabel(h.fromStatus, i18n.language)} → ` : ''}
                    {complaintStatusLabel(h.toStatus, i18n.language)}
                    {h.note ? ` — ${h.note}` : ''}
                    <span className="timeline-time">
                      {new Date(h.changedAt).toLocaleString(i18n.language)}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {detail.attachments.length > 0 && (
            <div className="section">
              <h3>{t('complaints.track.attachments')}</h3>

              <ul>
                {detail.attachments.map((a) => (
                  <li key={a.id}>
                    <button
                      onClick={() =>
                        complaintsApi
                          .downloadAttachment(a.id, a.fileName, downloadToken)
                          .catch(() => setError(t('common.downloadError')))
                      }
                    >
                      {a.fileName}
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
