import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  LayoutDashboard,
  MessageSquareWarning,
  ClipboardList,
  CalendarCheck,
  Map as MapIcon,
  Truck,
  ShieldCheck,
  LogOut,
} from 'lucide-react';
import { useAuth } from '../features/auth/authState';
import LanguageSwitcher from '../components/LanguageSwitcher';

const navItems: Array<{ to: string; labelKey: string; icon: typeof LayoutDashboard }> = [
  { to: '/staff', labelKey: 'nav.dashboard', icon: LayoutDashboard },
  { to: '/staff/complaints', labelKey: 'nav.complaints', icon: MessageSquareWarning },
  { to: '/staff/tasks', labelKey: 'nav.tasks', icon: ClipboardList },
  { to: '/staff/appointments', labelKey: 'schedule.title', icon: CalendarCheck },
  { to: '/staff/map', labelKey: 'nav.map', icon: MapIcon },
  { to: '/staff/fleet', labelKey: 'nav.fleet', icon: Truck },
  { to: '/staff/admin', labelKey: 'nav.admin', icon: ShieldCheck },
  { to: '/staff/profile', labelKey: 'nav.profile', icon: ShieldCheck },
  { to: '/staff/team', labelKey: 'personnel.title', icon: ClipboardList },
];

function initials(name?: string | null, email?: string | null): string {
  if (name && name.trim()) {
    const parts = name.trim().split(/\s+/);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || name[0]!.toUpperCase();
  }
  return (email?.[0] ?? '?').toUpperCase();
}

export default function StaffLayout() {
  const { t } = useTranslation();
  const location = useLocation();
  const { user, logout } = useAuth();
  // These roles exist in the access model, but their screens are not part of this version.
  const withoutWorkspace = user?.role === 'GIS_ANALYST' || user?.role === 'KNOWLEDGE_CURATOR';

  return (
    <div className="app-shell staff-shell">
      <aside className="app-sidebar">
        <div className="brand">
          <span className="brand-mark">SA</span>
          {t('app.name')}
        </div>
        <nav>
          {navItems.map((item) => {
            if (withoutWorkspace && item.to !== '/staff/profile') return null;
            if (
              item.to === '/staff/team' &&
              user?.role !== 'SYSTEM_ADMINISTRATOR' &&
              user?.role !== 'DEPARTMENT_HEAD'
            )
              return null;
            if (item.to === '/staff/admin' && user?.role !== 'SYSTEM_ADMINISTRATOR') return null;
            const Icon = item.icon;
            return (
              <NavLink key={item.to} to={item.to} end={item.to === '/staff'}>
                <Icon size={17} />
                {t(item.labelKey)}
              </NavLink>
            );
          })}
        </nav>
      </aside>
      <div className="app-main">
        <header className="app-header">
          <div className="header-user">
            <span className="header-user-avatar">{initials(user?.fullName, user?.email)}</span>
            <span className="header-user-name">{user?.fullName ?? user?.email}</span>
          </div>
          <span className="role-badge">{user && t(`fix.roles.${user.role}`)}</span>
          <LanguageSwitcher />
          <button type="button" className="btn-secondary btn-sm" onClick={() => logout()}>
            <LogOut size={14} />
            {t('nav.logout')}
          </button>
        </header>
        <main className="app-content">
          {withoutWorkspace && location.pathname !== '/staff/profile' ? (
            <p className="card section">{t('fix.noWorkspace')}</p>
          ) : (
            <Outlet />
          )}
        </main>
      </div>
    </div>
  );
}
