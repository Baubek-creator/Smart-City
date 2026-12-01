import { useEffect, useState } from 'react';
import { useAuth } from '../auth/authState';
import { apiClient } from '../../api/client';
import { useTranslation } from 'react-i18next';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import type { MunicipalServiceOption } from '../referencedata/referenceDataApi';
import * as appointmentsApi from './appointmentsApi';
import type { SlotSummary, AppointmentResponse } from './appointmentsApi';
import { errorMessage } from '../../api/errors';
import { appointmentStatusBadge, appointmentStatusLabel } from '../../shared/statusLabels';

export default function StaffAppointmentsPage() {
  const { t, i18n } = useTranslation();
  const [services, setServices] = useState<MunicipalServiceOption[]>([]);
  const [serviceId, setServiceId] = useState('');
  const { user } = useAuth();
  const [day, setDay] = useState(() => new Date(Date.now() + 29 * 3600000).toISOString().slice(0, 10));
  const [capacity, setCapacity] = useState(4);
  const [generating, setGenerating] = useState(false);
  const [generateMessage, setGenerateMessage] = useState<string | null>(null);
  const [slots, setSlots] = useState<SlotSummary[]>([]);
  const [selectedSlotId, setSelectedSlotId] = useState<string | null>(null);
  const [code, setCode] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);
  const [bookings, setBookings] = useState<AppointmentResponse[]>([]);

  useEffect(() => {
    referenceDataApi
      .getServices()
      .then((rows) =>
        setServices(
          rows.filter((s) => user?.role === 'SYSTEM_ADMINISTRATOR' || s.departmentId === user?.departmentId),
        ),
      )
      .catch(() => setServices([]));
  }, [user?.role, user?.departmentId]);

  function loadSlots(id: string) {
    if (!id) return;
    if (!day) return;
    apiClient
      .get<SlotSummary[]>('/appointments/staff/slots', {
        params: {
          serviceId: id,
          from: new Date(day + 'T00:00:00+05:00').toISOString(),
          to: new Date(day + 'T23:59:59+05:00').toISOString(),
        },
      })
      .then((r) => setSlots(r.data))
      .catch(() => setSlots([]));
  }

  useEffect(() => {
    loadSlots(serviceId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [serviceId, day]);

  async function generate() {
    if (!serviceId) return;
    setGenerating(true);
    setGenerateMessage(null);
    try {
      // Fixed working-hours window (09:00-17:00, next `days` days starting tomorrow)
      // rather than a full calendar picker -- enough to demonstrate slot generation
      // end to end without building a second date-range UI for a thesis-scope pass.
      const start = new Date(day + 'T09:00:00+05:00');
      const end = new Date(day + 'T17:00:00+05:00');
      const res = await appointmentsApi.generateSlots(
        serviceId,
        undefined,
        start.toISOString(),
        end.toISOString(),
        capacity,
      );
      setGenerateMessage(t('appointments.staff.generated', { count: res.created }));
      loadSlots(serviceId);
    } catch (err) {
      const message = (err as { response?: { data?: { message?: string } } })?.response?.data?.message;
      setGenerateMessage(message ?? t('appointments.staff.generateFailed'));
    } finally {
      setGenerating(false);
    }
  }

  async function viewBookings(slotId: string) {
    setSelectedSlotId(slotId);
    const res = await appointmentsApi.forSlot(slotId);
    setBookings(res);
  }

  async function act(work: () => Promise<unknown>) {
    setActionError(null);
    try {
      await work();
      if (selectedSlotId) await viewBookings(selectedSlotId);
    } catch (err) {
      setActionError(errorMessage(err, t('fix.saveFailed')));
    }
  }

  /** The QR holds the appointment code, and a scanner types it like a keyboard. */
  async function findByCode() {
    setActionError(null);
    try {
      const found = await appointmentsApi.byReference(code.trim());
      setServiceId(found.serviceId);
      setSelectedSlotId(found.timeSlotId);
      setBookings([found]);
    } catch (err) {
      setActionError(errorMessage(err, t('fix.loadFailed')));
    }
  }

  async function checkIn(id: string) {
    await act(() => appointmentsApi.checkIn(id));
  }
  async function complete(id: string) {
    await act(() => appointmentsApi.complete(id));
  }
  async function noShow(id: string) {
    await act(() => appointmentsApi.noShow(id));
  }

  return (
    <div className="staff-appointments-page">
      <div className="page-header">
        <h1>{t('schedule.title')}</h1>
      </div>

      {actionError && <p role="alert">{actionError}</p>}
      <form
        className="card section form-card"
        onSubmit={(event) => {
          event.preventDefault();
          void findByCode();
        }}
      >
        <label htmlFor="appointment-code">{t('fix.codeLabel')}</label>
        <input
          id="appointment-code"
          value={code}
          onChange={(event) => setCode(event.target.value)}
          placeholder="APT-2026-000001"
        />
        <div className="form-actions">
          <button type="submit" disabled={!code.trim()}>
            {t('fix.find')}
          </button>
        </div>
      </form>

      <div className="card section form-card">
        <p>{t(services.length ? 'schedule.help' : 'schedule.empty')}</p>
        <label htmlFor="service">{t('appointments.book.serviceLabel')}</label>
        <select
          id="service"
          value={serviceId}
          onChange={(e) => {
            setServiceId(e.target.value);
            setSelectedSlotId(null);
            setBookings([]);
          }}
        >
          <option value="">{t('appointments.book.chooseService')}</option>
          {services.map((s) => (
            <option key={s.id} value={s.id}>
              {referenceDataApi.placeLabel(s, i18n.language)}
            </option>
          ))}
        </select>

        {serviceId && (
          <>
            <label htmlFor="days">{t('schedule.date')}</label>
            <input
              id="days"
              type="date"
              value={day}
              onChange={(e) => setDay(e.target.value)}
              style={{ maxWidth: 120 }}
            />
            <label htmlFor="capacity">{t('appointments.staff.capacityPerSlot')}</label>
            <input
              id="capacity"
              type="number"
              min={1}
              max={50}
              value={capacity}
              onChange={(e) => setCapacity(Number(e.target.value))}
              style={{ maxWidth: 120 }}
            />
            <div className="form-actions" style={{ justifyContent: 'flex-start' }}>
              <button
                type="button"
                onClick={generate}
                disabled={
                  generating ||
                  !day ||
                  capacity < 1 ||
                  capacity > 50 ||
                  new Date(day + 'T09:00:00+05:00') <= new Date()
                }
              >
                {generating ? t('common.loading') : t('appointments.staff.generateCta')}
              </button>
            </div>
            {generateMessage && <p className="hint">{generateMessage}</p>}
          </>
        )}
      </div>

      {serviceId && (
        <div className="two-col">
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('appointments.book.dateTime')}</th>
                  <th>{t('schedule.occupancy')}</th>
                </tr>
              </thead>
              <tbody>
                {slots.map((s) => (
                  <tr key={s.id} className="is-clickable" onClick={() => viewBookings(s.id)}>
                    <td>{new Date(s.startsAt).toLocaleString(i18n.language, { timeZone: 'Asia/Almaty' })}</td>
                    <td>
                      {s.bookedCount} / {s.capacity}
                    </td>
                  </tr>
                ))}
                {slots.length === 0 && (
                  <tr>
                    <td colSpan={2}>
                      <div className="empty-state">{t('appointments.book.noSlots')}</div>
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <div className="card">
            <strong>{t('appointments.staff.bookingsTitle')}</strong>
            {!selectedSlotId ? (
              <p className="hint">{t('appointments.staff.selectSlotHint')}</p>
            ) : bookings.length === 0 ? (
              <p className="hint">{t('appointments.staff.noBookings')}</p>
            ) : (
              <ul style={{ listStyle: 'none', padding: 0, margin: '0.5rem 0 0' }}>
                {bookings.map((b) => (
                  <li key={b.id} className="comment-item">
                    <div className="comment-item-meta">{b.referenceCode}</div>
                    <span className={`badge ${appointmentStatusBadge(b.status)}`}>
                      {appointmentStatusLabel(b.status, i18n.language)}
                    </span>
                    {b.status === 'BOOKED' && (
                      <div
                        className="form-actions"
                        style={{ justifyContent: 'flex-start', marginTop: '0.4rem' }}
                      >
                        <button type="button" onClick={() => checkIn(b.id)}>
                          {t('appointments.staff.checkIn')}
                        </button>
                        <button type="button" onClick={() => noShow(b.id)}>
                          {t('appointments.staff.noShow')}
                        </button>
                      </div>
                    )}
                    {b.status === 'CHECKED_IN' && (
                      <div
                        className="form-actions"
                        style={{ justifyContent: 'flex-start', marginTop: '0.4rem' }}
                      >
                        <button type="button" onClick={() => complete(b.id)}>
                          {t('appointments.staff.complete')}
                        </button>
                      </div>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
