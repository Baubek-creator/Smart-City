import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { LogOut, Menu, X } from 'lucide-react';
import { useAuth } from '../features/auth/authState';
import LanguageSwitcher from '../components/LanguageSwitcher';
import ThemeToggle from '../components/ThemeToggle';

/**
 * Public + authenticated-citizen experience (roadmap Phase 1: "one React app, two
 * role-based layouts"). Also the layout auth pages render under, even for staff
 * accounts mid-login, per roadmap Phase 3 frontend task 1.
 *
 * The top nav collapses into a slide-down drawer below ~940px; the theme toggle
 * and language switcher stay visible at every width.
 */
export default function CitizenLayout() {
  const { t } = useTranslation();
  const { user, logout } = useAuth();
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);

  // Close the mobile drawer on navigation, and lock body scroll while it's open.
  useEffect(() => {
    setMenuOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    document.body.style.overflow = menuOpen ? 'hidden' : '';
    return () => {
      document.body.style.overflow = '';
    };
  }, [menuOpen]);

  const navLinkClass = ({ isActive }: { isActive: boolean }) => (isActive ? 'active' : undefined);

  const links = [
    { to: '/complaints/submit', label: t('nav.submitComplaint') },
    { to: '/complaints/track', label: t('nav.trackComplaint') },
    { to: '/map', label: t('nav.map') },
    { to: '/assistant', label: t('nav.assistant') },
    { to: '/opendata', label: t('nav.openData') },
    ...(user
      ? [
          { to: '/complaints/mine', label: t('nav.myComplaints') },
          { to: '/appointments/book', label: t('nav.bookAppointment') },
          { to: '/appointments/mine', label: t('fix.myAppointments') },
          { to: '/profile', label: t('nav.profile') },
        ]
      : []),
  ];

  return (
    <div className="app-shell citizen-shell">
      <header className="app-header">
        <NavLink to="/" end className="brand" onClick={() => setMenuOpen(false)}>
          <span className="brand-mark">SA</span>
          <span className="brand-text">{t('app.name')}</span>
        </NavLink>

        <nav className="citizen-nav" aria-label={t('nav.menu')}>
          {links.map((link) => (
            <NavLink key={link.to} to={link.to} className={navLinkClass}>
              {link.label}
            </NavLink>
          ))}
        </nav>

        <div className="header-actions">
          <ThemeToggle />
          <LanguageSwitcher />
          {user ? (
            <button type="button" className="btn-ghost btn-sm hide-mobile" onClick={() => logout()}>
              <LogOut size={14} />
              {t('nav.logout')}
            </button>
          ) : (
            <div className="header-auth hide-mobile">
              <NavLink to="/auth/login" className="btn-secondary btn-sm">
                {t('nav.login')}
              </NavLink>
              <NavLink to="/auth/register" className="btn btn-sm">
                {t('nav.register')}
              </NavLink>
            </div>
          )}
          <button
            type="button"
            className="nav-toggle"
            aria-expanded={menuOpen}
            aria-label={menuOpen ? t('nav.closeMenu') : t('nav.openMenu')}
            onClick={() => setMenuOpen((open) => !open)}
          >
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </header>

      {menuOpen && <div className="nav-backdrop" onClick={() => setMenuOpen(false)} />}

      <nav
        className={`citizen-drawer ${menuOpen ? 'is-open' : ''}`}
        aria-label={t('nav.menu')}
        aria-hidden={!menuOpen}
      >
        {links.map((link) => (
          <NavLink key={link.to} to={link.to} className={navLinkClass}>
            {link.label}
          </NavLink>
        ))}
        <div className="citizen-drawer-footer">
          {user ? (
            <button type="button" className="btn-secondary btn-block" onClick={() => logout()}>
              <LogOut size={15} />
              {t('nav.logout')}
            </button>
          ) : (
            <>
              <NavLink to="/auth/login" className="btn-secondary btn-block">
                {t('nav.login')}
              </NavLink>
              <NavLink to="/auth/register" className="btn btn-block">
                {t('nav.register')}
              </NavLink>
            </>
          )}
        </div>
      </nav>

      <main className="app-content">
        <Outlet />
      </main>
      <footer className="app-footer">
        <p>{t('app.footer')}</p>
      </footer>
    </div>
  );
}
