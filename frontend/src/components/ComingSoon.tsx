import { useTranslation } from 'react-i18next';
import { Construction } from 'lucide-react';

/** Validates the routing/layout switch early (roadmap Phase 1 UI task) — every
 *  feature area not yet built server-side gets one of these instead of a 404, so the
 *  nav/sidebar can be wired up completely from day one. */
export default function ComingSoon({ titleKey }: { titleKey: string }) {
  const { t } = useTranslation();
  return (
    <div className="coming-soon">
      <Construction size={40} strokeWidth={1.5} className="empty-icon" />
      <h1>{t(titleKey)}</h1>
      <p>{t('common.comingSoon')}</p>
    </div>
  );
}
