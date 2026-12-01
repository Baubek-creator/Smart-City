import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/authState';
import * as complaintsApi from './complaintsApi';
import type { SubmitComplaintResult } from './complaintsApi';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { Category, District } from '../referencedata/referenceDataApi';
import SimpleMap from '../../components/SimpleMap';
import { urgencyBadge, urgencyLabel } from '../../shared/statusLabels';

/**
 * Mini-project #1 (core) + #7 (AI auto-analysis). Location capture is deliberately
 * simple -- a browser geolocation button plus manual lat/lng fields -- rather than a
 * click-to-drop-pin map control, since SimpleMap (see components/SimpleMap.tsx) has no
 * inverse-projection support and adding one just for this form was judged not worth a
 * new interaction pattern for a thesis-scope build.
 */
export default function SubmitComplaintPage() {
  const { t, i18n } = useTranslation();
  const { loading: checkingSession } = useAuth();
  const location = useLocation();
  const assistantDraft = (location.state as { assistantDraft?: unknown } | null)?.assistantDraft;
  const draft = typeof assistantDraft === 'string' ? assistantDraft.slice(0, 3000) : '';
  const [categories, setCategories] = useState<Category[]>([]);
  const [districts, setDistricts] = useState<District[]>([]);
  const [categoryCode, setCategoryCode] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState(draft);
  const [districtId, setDistrictId] = useState('');
  const [addressText, setAddressText] = useState('');
  const [lat, setLat] = useState('');
  const [lng, setLng] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [locating, setLocating] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [attachmentError, setAttachmentError] = useState<string | null>(null);
  const [result, setResult] = useState<SubmitComplaintResult | null>(null);

  useEffect(() => {
    referenceDataApi
      .getCategories()
      .then(setCategories)
      .catch(() => setCategories([]));
    referenceDataApi
      .getDistricts()
      .then(setDistricts)
      .catch(() => setDistricts([]));
  }, []);

  function useMyLocation() {
    if (!navigator.geolocation) return;
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLat(pos.coords.latitude.toFixed(6));
        setLng(pos.coords.longitude.toFixed(6));
        setLocating(false);
      },
      () => setLocating(false),
      { timeout: 8000 },
    );
  }

  const latitude = Number(lat.replace(',', '.'));
  const longitude = Number(lng.replace(',', '.'));
  const hasPoint =
    lat.trim() !== '' && lng.trim() !== '' && Number.isFinite(latitude) && Number.isFinite(longitude);
  const points = useMemo(
    () => (hasPoint ? [{ id: 'picked', lat: latitude, lng: longitude, label: '', dotClass: 'dot-red' }] : []),
    [hasPoint, latitude, longitude],
  );

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (checkingSession) return;
    setError(null);
    setAttachmentError(null);
    if (!title.trim() || !description.trim()) {
      setError(t('complaints.submit.errors.required'));
      return;
    }
    if ((lat.trim() || lng.trim()) && !hasPoint) {
      setError(t('fix.badCoordinates'));
      return;
    }
    setSubmitting(true);
    try {
      const res = await complaintsApi.submit({
        categoryCode: categoryCode || undefined,
        title: title.trim(),
        description: description.trim(),
        latitude: hasPoint ? latitude : undefined,
        longitude: hasPoint ? longitude : undefined,
        addressText: addressText.trim() || undefined,
        districtId: districtId || undefined,
      });
      setResult(res);
      if (file) {
        try {
          await complaintsApi.uploadAttachment(res.complaintId, file, res.anonymousTrackingToken);
        } catch {
          setAttachmentError(t('complaints.submit.errors.attachmentFailed'));
        }
      }
    } catch (err) {
      const message = (err as { response?: { data?: { message?: string } } })?.response?.data?.message;
      setError(message ?? t('complaints.submit.errors.failed'));
    } finally {
      setSubmitting(false);
    }
  }

  function reset() {
    setResult(null);
    setTitle('');
    setDescription('');
    setCategoryCode('');
    setDistrictId('');
    setAddressText('');
    setLat('');
    setLng('');
    setFile(null);
    setError(null);
    setAttachmentError(null);
  }

  if (result) {
    return (
      <div className="submit-complaint-page">
        <div className="page-header">
          <h1>{t('complaints.submit.successTitle')}</h1>
        </div>
        <div className="card section">
          <p className="hint">{t('complaints.submit.referenceLabel')}</p>
          <p className="stat-value">{result.referenceNumber}</p>
          {result.anonymousTrackingToken && (
            <div className="notice notice-info">
              <strong>{t('complaints.submit.tokenLabel')}:</strong> {result.anonymousTrackingToken}
              <br />
              {t('complaints.submit.tokenHint')}
            </div>
          )}
          {result.aiSuggestion && (
            <div className="notice notice-success">
              <p style={{ margin: '0 0 0.35rem' }}>
                <strong>{t('complaints.submit.aiSuggestionLabel')}:</strong>{' '}
                {referenceDataApi.categoryLabel(result.aiSuggestion.categoryCode, i18n.language)}{' '}
                <span className={`badge ${urgencyBadge(result.aiSuggestion.urgency)}`}>
                  {urgencyLabel(result.aiSuggestion.urgency, i18n.language)}
                </span>
              </p>
              <p style={{ margin: 0, fontSize: '0.85rem' }}>{result.aiSuggestion.rationale}</p>
            </div>
          )}
          {attachmentError && file && (
            <div className="notice notice-error">
              {attachmentError}
              <button
                disabled={submitting}
                onClick={async () => {
                  setSubmitting(true);
                  try {
                    await complaintsApi.uploadAttachment(
                      result.complaintId,
                      file,
                      result.anonymousTrackingToken,
                    );
                    setAttachmentError(null);
                  } catch {
                    setAttachmentError(t('complaints.submit.errors.attachmentFailed'));
                  } finally {
                    setSubmitting(false);
                  }
                }}
              >
                {t('common.retry')}
              </button>
            </div>
          )}
          <div className="form-actions" style={{ justifyContent: 'flex-start' }}>
            <Link to="/complaints/track">
              <button type="button">{t('complaints.submit.trackCta')}</button>
            </Link>
            <button type="button" onClick={reset}>
              {t('complaints.submit.another')}
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="submit-complaint-page">
      <div className="page-header">
        <h1>{t('placeholders.submitComplaint')}</h1>
        <p>{t('complaints.submit.subtitle')}</p>
      </div>
      <div className="card form-card">
        <form onSubmit={handleSubmit}>
          <label htmlFor="title">{t('complaints.fields.title')}</label>
          <input id="title" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} />

          <label htmlFor="description">{t('complaints.fields.description')}</label>
          <textarea
            id="description"
            rows={5}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />

          <label htmlFor="category">{t('complaints.fields.category')}</label>
          <select id="category" value={categoryCode} onChange={(e) => setCategoryCode(e.target.value)}>
            <option value="">{t('complaints.fields.categoryAuto')}</option>
            {categories.map((c) => (
              <option key={c.id} value={c.code}>
                {referenceDataApi.categoryLabel(c.code, i18n.language)}
              </option>
            ))}
          </select>

          <label htmlFor="district">{t('complaints.fields.district')}</label>
          <select id="district" value={districtId} onChange={(e) => setDistrictId(e.target.value)}>
            <option value="">{t('complaints.fields.districtNone')}</option>
            {districts.map((d) => (
              <option key={d.id} value={d.id}>
                {referenceDataApi.placeLabel(d, i18n.language)}
              </option>
            ))}
          </select>

          <label htmlFor="address">{t('complaints.fields.address')}</label>
          <input id="address" value={addressText} onChange={(e) => setAddressText(e.target.value)} />

          <label>{t('complaints.fields.location')}</label>
          <p className="hint">{t('fix.pickHint')}</p>
          <SimpleMap
            points={points}
            height={280}
            onPick={(a, b) => {
              setLat(a.toFixed(6));
              setLng(b.toFixed(6));
            }}
          />
          <div style={{ display: 'flex', gap: '0.5rem', maxWidth: 360, marginBottom: '0.5rem' }}>
            <input
              placeholder={t('complaints.fields.latitude')}
              value={lat}
              onChange={(e) => setLat(e.target.value)}
            />
            <input
              placeholder={t('complaints.fields.longitude')}
              value={lng}
              onChange={(e) => setLng(e.target.value)}
            />
          </div>
          <div
            className="form-actions"
            style={{ justifyContent: 'flex-start', marginTop: 0, marginBottom: '0.75rem' }}
          >
            <button type="button" onClick={useMyLocation} disabled={locating}>
              {locating ? t('common.loading') : t('complaints.fields.useMyLocation')}
            </button>
          </div>

          <label htmlFor="attachment">{t('complaints.fields.attachment')}</label>
          <input
            id="attachment"
            type="file"
            accept="image/*"
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
          />

          {error && <div role="alert">{error}</div>}

          <div className="form-actions">
            <button type="submit" disabled={submitting || checkingSession}>
              {submitting ? t('common.loading') : t('complaints.submit.submitCta')}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
