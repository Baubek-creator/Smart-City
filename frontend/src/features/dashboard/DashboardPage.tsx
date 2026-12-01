import { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { MessageSquare, AlertCircle, CheckCircle2, ClipboardList, ClipboardCheck } from 'lucide-react';
import * as dashboardApi from './dashboardApi';
import * as aiApi from '../ai-assistant/aiApi';
import * as referenceDataApi from '../referencedata/referenceDataApi';
import { complaintStatusLabel } from '../../shared/statusLabels';
import type { ComplaintStatus } from '../../api/types';
import Spinner from '../../components/Spinner';

/** Mini-project #3 (Dashboard) + #10 (AI Forecast) side by side -- see
 *  ai.application.ForecastComplaintVolumeUseCase's javadoc for why the two are composed
 *  in one screen rather than split across two nav items. No charting library is used;
 *  every chart here is a plain CSS width-percentage bar (see .bar-list in global.css),
 *  the same dependency-free approach used for the map (SimpleMap) elsewhere. */
export default function DashboardPage() {
  const { t, i18n } = useTranslation();
  const [summary, setSummary] = useState<dashboardApi.DashboardSummary | null>(null);
  const [forecast, setForecast] = useState<aiApi.ForecastResult | null>(null);
  const [categoryNames, setCategoryNames] = useState<Record<string, string>>({});
  const [districtNames, setDistrictNames] = useState<Record<string, string>>({});
  const [departmentNames, setDepartmentNames] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      dashboardApi.getSummary(),
      aiApi.forecast(6).catch(() => null),
      referenceDataApi.getCategories(),
      referenceDataApi.getDistricts(),
      referenceDataApi.getDepartments(),
    ])
      .then(([s, f, cats, dists, deps]) => {
        setSummary(s);
        setForecast(f);
        setCategoryNames(
          Object.fromEntries(cats.map((c) => [c.id, referenceDataApi.categoryLabel(c.code, i18n.language)])),
        );
        setDistrictNames(
          Object.fromEntries(dists.map((d) => [d.id, referenceDataApi.placeLabel(d, i18n.language)])),
        );
        setDepartmentNames(
          Object.fromEntries(deps.map((d) => [d.id, referenceDataApi.placeLabel(d, i18n.language)])),
        );
      })
      .finally(() => setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const monthlyTotals = useMemo(() => {
    if (!summary) return [] as [string, number][];
    const totals = new Map<string, number>();
    summary.complaintsByMonth.forEach((row) => {
      totals.set(row.yearMonth, (totals.get(row.yearMonth) ?? 0) + row.count);
    });
    return Array.from(totals.entries())
      .sort(([a], [b]) => a.localeCompare(b))
      .slice(-6);
  }, [summary]);

  if (loading) return <Spinner label={t('common.loading')} />;
  if (!summary)
    return (
      <div className="empty-state">
        <AlertCircle size={32} strokeWidth={1.5} className="empty-icon" />
        {t('dashboard.loadFailed')}
      </div>
    );

  const maxByStatus = Math.max(1, ...summary.complaintsByStatus.map((r) => r.count));
  const maxByCategory = Math.max(1, ...summary.complaintsByCategory.map((r) => r.count));
  const maxByDistrict = Math.max(1, ...summary.complaintsByDistrict.map((r) => r.count));
  const maxMonthly = Math.max(
    1,
    ...monthlyTotals.map(([, v]) => v),
    ...(forecast?.points.map((p) => p.predictedCount) ?? [0]),
  );

  return (
    <div className="dashboard-page">
      <div className="page-header">
        <h1>{t('placeholders.dashboard')}</h1>
      </div>

      <div className="stat-grid section" data-testid="quality">
        {(
          [
            ['fix.rejected', String(summary.rejectedComplaints)],
            ['fix.overdue', String(summary.overdueTasks)],
            ['fix.onTime', summary.onTimePercent == null ? '—' : `${Math.round(summary.onTimePercent)}%`],
            [
              'fix.rating',
              summary.averageRating == null
                ? '—'
                : `${summary.averageRating.toFixed(1)} / 5 (${summary.ratedComplaints})`,
            ],
          ] as const
        ).map(([key, value]) => (
          <div className="stat-card" key={key}>
            <div className="stat-value">{value}</div>
            <div className="stat-label">{t(key)}</div>
          </div>
        ))}
      </div>

      <div className="stat-grid section">
        <div className="stat-card">
          <span className="stat-card-icon">
            <MessageSquare size={18} />
          </span>
          <div className="stat-value">{summary.totalComplaints}</div>
          <div className="stat-label">{t('dashboard.totalComplaints')}</div>
        </div>
        <div className="stat-card tone-open">
          <span className="stat-card-icon">
            <AlertCircle size={18} />
          </span>
          <div className="stat-value">{summary.openComplaints}</div>
          <div className="stat-label">{t('dashboard.openComplaints')}</div>
        </div>
        <div className="stat-card tone-done">
          <span className="stat-card-icon">
            <CheckCircle2 size={18} />
          </span>
          <div className="stat-value">{summary.resolvedComplaints}</div>
          <div className="stat-label">{t('dashboard.resolvedComplaints')}</div>
        </div>
        <div className="stat-card">
          <span className="stat-card-icon">
            <ClipboardList size={18} />
          </span>
          <div className="stat-value">{summary.totalTasks}</div>
          <div className="stat-label">{t('dashboard.totalTasks')}</div>
        </div>
        <div className="stat-card tone-open">
          <span className="stat-card-icon">
            <ClipboardCheck size={18} />
          </span>
          <div className="stat-value">{summary.openTasks}</div>
          <div className="stat-label">{t('dashboard.openTasks')}</div>
        </div>
      </div>

      <div className="two-col">
        <div>
          <div className="card section">
            <h3>{t('dashboard.byStatus')}</h3>
            <div className="bar-list">
              {summary.complaintsByStatus.map((r) => (
                <div className="bar-row" key={r.status}>
                  <span className="bar-row-label">
                    {complaintStatusLabel(r.status as ComplaintStatus, i18n.language)}
                  </span>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${(r.count / maxByStatus) * 100}%` }} />
                  </div>
                  <span className="bar-row-value">{r.count}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="card section">
            <h3>{t('dashboard.byCategory')}</h3>
            <div className="bar-list">
              {summary.complaintsByCategory.map((r) => (
                <div className="bar-row" key={r.categoryId}>
                  <span className="bar-row-label">{categoryNames[r.categoryId] ?? r.categoryId}</span>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${(r.count / maxByCategory) * 100}%` }} />
                  </div>
                  <span className="bar-row-value">{r.count}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="card section">
            <h3>{t('dashboard.byDistrict')}</h3>
            <div className="bar-list">
              {summary.complaintsByDistrict.map((r) => (
                <div className="bar-row" key={r.districtId}>
                  <span className="bar-row-label">{districtNames[r.districtId] ?? r.districtId}</span>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${(r.count / maxByDistrict) * 100}%` }} />
                  </div>
                  <span className="bar-row-value">{r.count}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="card section">
            <h3>{t('dashboard.resolutionByDepartment')}</h3>
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('dashboard.department')}</th>
                    <th>{t('dashboard.avgResolutionHours')}</th>
                    <th>{t('dashboard.resolvedCount')}</th>
                  </tr>
                </thead>
                <tbody>
                  {summary.resolutionByDepartment.map((r) => (
                    <tr key={r.departmentId}>
                      <td>{departmentNames[r.departmentId] ?? r.departmentId}</td>
                      <td>{r.avgResolutionHours.toFixed(1)}</td>
                      <td>{r.resolvedCount}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div>
          <div className="card section">
            <h3>{t('dashboard.trendTitle')}</h3>
            <div className="bar-list">
              {monthlyTotals.map(([month, count]) => (
                <div className="bar-row" key={month}>
                  <span className="bar-row-label">{month}</span>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${(count / maxMonthly) * 100}%` }} />
                  </div>
                  <span className="bar-row-value">{count}</span>
                </div>
              ))}
            </div>
          </div>

          {forecast && (
            <div className="card section">
              <h3>{t('dashboard.forecastTitle')}</h3>
              <p className="hint">
                {t('dashboard.forecastQuality')}: {forecast.dataQuality}
              </p>
              <div className="bar-list">
                {forecast.points.map((p) => (
                  <div className="bar-row" key={p.yearMonth}>
                    <span className="bar-row-label">{p.yearMonth}</span>
                    <div className="bar-track">
                      <div
                        className="bar-fill forecast"
                        style={{ width: `${(p.predictedCount / maxMonthly) * 100}%` }}
                      />
                    </div>
                    <span className="bar-row-value">{p.predictedCount}</span>
                  </div>
                ))}
              </div>
              {forecast.points[0] && (
                <p className="hint" style={{ marginTop: '0.5rem' }}>
                  {forecast.points[0].method}
                </p>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
