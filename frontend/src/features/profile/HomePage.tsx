import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  MessageSquareWarning,
  Search,
  Map as MapIcon,
  Bot,
  Database,
  ListChecks,
  CalendarPlus,
  ArrowRight,
} from 'lucide-react';
import { useAuth } from '../auth/authState';

/** Landing page for citizens: a short hero, then one card per citizen-facing
 *  mini-project so every module built for the defense is one click away. Staff-only
 *  modules (dashboard, task queue, fleet) live under /staff instead — see AppRoutes. */
export default function HomePage() {
  const { t } = useTranslation();
  const { user } = useAuth();

  const actions = [
    { to: '/complaints/submit', icon: MessageSquareWarning, key: 'submitComplaint' },
    { to: '/complaints/track', icon: Search, key: 'trackComplaint' },
    { to: '/map', icon: MapIcon, key: 'map' },
    { to: '/assistant', icon: Bot, key: 'assistant' },
    { to: '/opendata', icon: Database, key: 'openData' },
    ...(user
      ? [
          { to: '/complaints/mine', icon: ListChecks, key: 'myComplaints' },
          { to: '/appointments/book', icon: CalendarPlus, key: 'bookAppointment' },
        ]
      : []),
  ] as const;

  return (
    <div className="home-page">
      <section className="hero">
        <div className="hero-inner">
          <span className="hero-eyebrow">{t('home.heroEyebrow')}</span>
          <h1>{t('home.title')}</h1>
          <p className="hero-subtitle">
            {user ? t('home.welcomeBack', { name: user.fullName ?? user.email }) : t('home.welcomeAnonymous')}
          </p>
          <p className="hero-tagline">{t('home.subtitle')}</p>
          {!user && (
            <div className="hero-actions">
              <Link to="/auth/register" className="primary">
                {t('nav.register')}
              </Link>
              <Link to="/auth/login" className="secondary">
                {t('nav.login')}
              </Link>
            </div>
          )}
        </div>
      </section>

      <section className="section">
        <div className="section-heading">
          <h2>{t('home.actionsTitle')}</h2>
        </div>
        <div className="action-grid">
          {actions.map(({ to, icon: Icon, key }) => (
            <Link key={to} to={to} className="action-card">
              <span className="action-icon">
                <Icon size={20} strokeWidth={1.75} />
              </span>
              <span className="action-title">{t(`home.actions.${key}.title`)}</span>
              <span className="action-desc">{t(`home.actions.${key}.desc`)}</span>
              <ArrowRight className="action-arrow" size={16} aria-hidden="true" />
            </Link>
          ))}
        </div>
      </section>
    </div>
  );
}
