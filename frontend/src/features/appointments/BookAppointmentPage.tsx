import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { MunicipalServiceOption } from '../referencedata/referenceDataApi';
import * as appointmentsApi from './appointmentsApi';
import type { SlotSummary, AppointmentResponse } from './appointmentsApi';
import Spinner from '../../components/Spinner';

export default function BookAppointmentPage() {
  const { t, i18n } = useTranslation();
  const [services, setServices] = useState<MunicipalServiceOption[]>([]);
  const [serviceId, setServiceId] = useState('');
  const [slots, setSlots] = useState<SlotSummary[]>([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [booking, setBooking] = useState(false);
  const [result, setResult] = useState<AppointmentResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    referenceDataApi
      .getServices()
      .then(setServices)
      .catch(() => setServices([]));
  }, []);

  useEffect(() => {
    if (!serviceId) {
      setSlots([]);
      return;
    }
    setLoadingSlots(true);
    const from = new Date();
    const to = new Date();
    to.setDate(to.getDate() + 14);
    appointmentsApi
      .getSlots(serviceId, from.toISOString(), to.toISOString())
      .then((res) => setSlots(res.filter((s) => s.bookedCount < s.capacity)))
      .catch(() => setSlots([]))
      .finally(() => setLoadingSlots(false));
  }, [serviceId]);

  async function book(slotId: string) {
    setBooking(true);
    setError(null);
    try {
      const res = await appointmentsApi.book(slotId);
      setResult(res);
    } catch (err) {
      const message = (err as { response?: { data?: { message?: string } } })?.response?.data?.message;
      setError(message ?? t('appointments.book.failed'));
    } finally {
      setBooking(false);
    }
  }

  if (result) {
    return (
      <div className="book-appointment-page">
        <div className="page-header">
          <h1>{t('appointments.book.confirmedTitle')}</h1>
        </div>
        <div className="card section">
          <p className="hint">{t('appointments.book.referenceLabel')}</p>
          <p className="stat-value">{result.referenceCode}</p>
          {result.qrCodePngBase64 && (
            <div className="qr-code-box">
              <img src={`data:image/png;base64,${result.qrCodePngBase64}`} alt="QR" />
            </div>
          )}
          <p className="hint" style={{ marginTop: '0.75rem' }}>
            {t('appointments.book.qrHint')}
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="book-appointment-page">
      <div className="page-header">
        <h1>{t('placeholders.bookAppointment')}</h1>
        <p>{t('appointments.book.subtitle')}</p>
      </div>
      <div className="card form-card">
        <label htmlFor="service">{t('appointments.book.serviceLabel')}</label>
        <select id="service" value={serviceId} onChange={(e) => setServiceId(e.target.value)}>
          <option value="">{t('appointments.book.chooseService')}</option>
          {services.map((s) => (
            <option key={s.id} value={s.id}>
              {referenceDataApi.placeLabel(s, i18n.language)} ({s.durationMinutes}{' '}
              {t('appointments.book.minutes')})
            </option>
          ))}
        </select>
        {error && <div role="alert">{error}</div>}
      </div>

      {serviceId && (
        <div className="section">
          <h2>{t('appointments.book.availableSlots')}</h2>
          {loadingSlots ? (
            <Spinner label={t('common.loading')} />
          ) : slots.length === 0 ? (
            <div className="empty-state">{t('appointments.book.noSlots')}</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('appointments.book.dateTime')}</th>
                    <th>{t('appointments.book.availability')}</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {slots.map((s) => (
                    <tr key={s.id}>
                      <td>{new Date(s.startsAt).toLocaleString(i18n.language)}</td>
                      <td>
                        {s.capacity - s.bookedCount} / {s.capacity}
                      </td>
                      <td>
                        <button type="button" onClick={() => book(s.id)} disabled={booking}>
                          {t('appointments.book.bookCta')}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
