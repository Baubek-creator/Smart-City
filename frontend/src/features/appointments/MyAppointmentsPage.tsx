import { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import * as appointmentsApi from './appointmentsApi';
import type { AppointmentResponse } from './appointmentsApi';
import Spinner from '../../components/Spinner';
import { appointmentStatusBadge, appointmentStatusLabel } from '../../shared/statusLabels';

export default function MyAppointmentsPage() {
  const { t, i18n } = useTranslation();
  const [items, setItems] = useState<AppointmentResponse[]>([]);
  const [services, setServices] = useState<referenceDataApi.MunicipalServiceOption[]>([]);
  const [page, setPage] = useState(0);
  const [pages, setPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [confirming, setConfirming] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(
    () =>
      appointmentsApi
        .mine(page, 10)
        .then((res) => {
          setItems(res.items);
          setPages(res.totalPages);
        })
        .catch((err) => setError(errorMessage(err, t('fix.loadFailed'))))
        .finally(() => setLoading(false)),
    [page, t],
  );
  useEffect(() => {
    void load();
  }, [load]);
  useEffect(() => {
    referenceDataApi
      .getServices()
      .then(setServices)
      .catch(() => setServices([]));
  }, []);

  async function cancel(id: string) {
    setBusy(true);
    setError(null);
    try {
      await appointmentsApi.cancel(id);
      setConfirming(null);
      await load();
    } catch (err) {
      setError(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  function serviceName(id: string) {
    const service = services.find((s) => s.id === id);
    return service ? referenceDataApi.placeLabel(service, i18n.language) : '';
  }

  return (
    <div className="my-appointments-page">
      <div className="page-header">
        <h1>{t('fix.myAppointments')}</h1>
      </div>
      {error && <p role="alert">{error}</p>}
      {loading ? (
        <Spinner label={t('common.loading')} />
      ) : items.length === 0 ? (
        <div className="empty-state">
          {t('fix.noAppointments')}
          <Link to="/appointments/book">{t('nav.bookAppointment')}</Link>
        </div>
      ) : (
        items.map((a) => (
          <article className="card section" key={a.id} data-testid="appointment">
            <strong>
              {new Date(a.startsAt).toLocaleString(i18n.language, {
                timeZone: 'Asia/Almaty',
                dateStyle: 'long',
                timeStyle: 'short',
              })}
            </strong>{' '}
            <span className={`badge ${appointmentStatusBadge(a.status)}`}>
              {appointmentStatusLabel(a.status, i18n.language)}
            </span>
            <p>{serviceName(a.serviceId)}</p>
            <p className="hint">{a.referenceCode}</p>
            {a.qrCodePngBase64 && (
              <img
                src={`data:image/png;base64,${a.qrCodePngBase64}`}
                alt={`QR ${a.referenceCode}`}
                width={160}
                height={160}
              />
            )}
            {a.status === 'BOOKED' && new Date(a.startsAt) > new Date() && (
              <div className="form-actions" style={{ justifyContent: 'flex-start' }}>
                {confirming === a.id ? (
                  <>
                    <button type="button" disabled={busy} onClick={() => cancel(a.id)}>
                      {t('fix.confirmCancel')}
                    </button>
                    <button type="button" className="btn-secondary" onClick={() => setConfirming(null)}>
                      {t('fix.keep')}
                    </button>
                  </>
                ) : (
                  <button type="button" className="btn-secondary" onClick={() => setConfirming(a.id)}>
                    {t('fix.cancelAppointment')}
                  </button>
                )}
              </div>
            )}
          </article>
        ))
      )}
      {pages > 1 && (
        <nav className="form-actions" style={{ justifyContent: 'center' }}>
          <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>
            ←
          </button>
          {page + 1} / {pages}
          <button type="button" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>
            →
          </button>
        </nav>
      )}
    </div>
  );
}
