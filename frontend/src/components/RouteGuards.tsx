import type { ReactElement } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../features/auth/authState';

export function RequireAuth({ children }: { children: ReactElement }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <div className="app-loading">Loading…</div>;
  if (!user) return <Navigate to="/auth/login" state={{ from: location }} replace />;
  return children;
}

export function RequireStaff({ children }: { children: ReactElement }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <div className="app-loading">Loading…</div>;
  if (!user) return <Navigate to="/auth/login" state={{ from: location }} replace />;
  if (user.role === 'CITIZEN') return <Navigate to="/" replace />;
  return children;
}

/** Used on /auth/* pages so an already-authenticated user is bounced straight to
 *  their home area instead of seeing the login form again. */
export function RedirectIfAuthenticated({ children }: { children: ReactElement }) {
  const { user, loading } = useAuth();
  if (loading) return <div className="app-loading">Loading…</div>;
  if (user) return <Navigate to={user.role === 'CITIZEN' ? '/' : '/staff'} replace />;
  return children;
}
