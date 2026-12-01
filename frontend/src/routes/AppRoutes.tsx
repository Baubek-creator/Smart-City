import { lazy, Suspense } from 'react';
import { useTranslation } from 'react-i18next';
import Spinner from '../components/Spinner';
import { Routes, Route } from 'react-router-dom';
import CitizenLayout from '../layouts/CitizenLayout';
import StaffLayout from '../layouts/StaffLayout';
import { RequireAuth, RequireStaff, RedirectIfAuthenticated } from '../components/RouteGuards';
import ComingSoon from '../components/ComingSoon';

import HomePage from '../features/profile/HomePage';

const ProfilePage = lazy(() => import('../features/profile/ProfilePage'));
const LoginPage = lazy(() => import('../features/auth/LoginPage'));
const RegisterPage = lazy(() => import('../features/auth/RegisterPage'));
const VerifyEmailPage = lazy(() => import('../features/auth/VerifyEmailPage'));
const ForgotPasswordPage = lazy(() => import('../features/auth/ForgotPasswordPage'));
const ResetPasswordPage = lazy(() => import('../features/auth/ResetPasswordPage'));
const MfaSetupPage = lazy(() => import('../features/auth/MfaSetupPage'));
const SubmitComplaintPage = lazy(() => import('../features/complaints/SubmitComplaintPage'));
const TrackComplaintPage = lazy(() => import('../features/complaints/TrackComplaintPage'));
const MyComplaintsPage = lazy(() => import('../features/complaints/MyComplaintsPage'));
const ComplaintQueuePage = lazy(() => import('../features/complaints/ComplaintQueuePage'));
const MapPage = lazy(() => import('../features/map/MapPage'));
const AssistantPage = lazy(() => import('../features/ai-assistant/AssistantPage'));
const OpenDataPage = lazy(() => import('../features/opendata/OpenDataPage'));
const DashboardPage = lazy(() => import('../features/dashboard/DashboardPage'));
const TaskQueuePage = lazy(() => import('../features/tasks/TaskQueuePage'));
const BookAppointmentPage = lazy(() => import('../features/appointments/BookAppointmentPage'));
const StaffAppointmentsPage = lazy(() => import('../features/appointments/StaffAppointmentsPage'));
const MyAppointmentsPage = lazy(() => import('../features/appointments/MyAppointmentsPage'));
const FleetMapPage = lazy(() => import('../features/fleet/FleetMapPage'));
const AdminPage = lazy(() => import('../features/admin/AdminPage'));
const DepartmentStaffPage = lazy(() => import('../features/admin/DepartmentStaffPage'));

export default function AppRoutes() {
  const { t } = useTranslation();
  return (
    <Suspense fallback={<Spinner label={t('common.loading')} />}>
      <Routes>
        <Route element={<CitizenLayout />}>
          <Route path="/" element={<HomePage />} />

          <Route
            path="/auth/login"
            element={
              <RedirectIfAuthenticated>
                <LoginPage />
              </RedirectIfAuthenticated>
            }
          />
          <Route
            path="/auth/register"
            element={
              <RedirectIfAuthenticated>
                <RegisterPage />
              </RedirectIfAuthenticated>
            }
          />
          <Route
            path="/auth/forgot-password"
            element={
              <RedirectIfAuthenticated>
                <ForgotPasswordPage />
              </RedirectIfAuthenticated>
            }
          />
          <Route
            path="/auth/reset-password"
            element={
              <RedirectIfAuthenticated>
                <ResetPasswordPage />
              </RedirectIfAuthenticated>
            }
          />
          <Route path="/auth/mfa-setup" element={<MfaSetupPage />} />
          <Route path="/auth/verify-email" element={<VerifyEmailPage />} />

          <Route
            path="/profile"
            element={
              <RequireAuth>
                <ProfilePage />
              </RequireAuth>
            }
          />

          {/* Mini-project #1: Complaint Management */}
          <Route path="/complaints/submit" element={<SubmitComplaintPage />} />
          <Route path="/complaints/track" element={<TrackComplaintPage />} />
          <Route
            path="/complaints/mine"
            element={
              <RequireAuth>
                <MyComplaintsPage />
              </RequireAuth>
            }
          />
          {/* Mini-project #5: GIS Map */}
          <Route path="/map" element={<MapPage />} />
          {/* Mini-project #2: AI Assistant */}
          <Route path="/assistant" element={<AssistantPage />} />
          {/* Mini-project #6: Service Booking */}
          <Route
            path="/appointments/book"
            element={
              <RequireAuth>
                <BookAppointmentPage />
              </RequireAuth>
            }
          />
          <Route
            path="/appointments/mine"
            element={
              <RequireAuth>
                <MyAppointmentsPage />
              </RequireAuth>
            }
          />
          {/* Mini-project #9: Open Data Portal */}
          <Route path="/opendata" element={<OpenDataPage />} />
        </Route>

        <Route
          element={
            <RequireStaff>
              <StaffLayout />
            </RequireStaff>
          }
        >
          {/* Mini-project #3 (Dashboard) + #10 (AI Forecast) */}
          <Route path="/staff" element={<DashboardPage />} />
          {/* Mini-project #1, staff side */}
          <Route path="/staff/complaints" element={<ComplaintQueuePage />} />
          {/* Mini-project #4: поручения / task control */}
          <Route path="/staff/tasks" element={<TaskQueuePage />} />
          {/* Mini-project #6, staff side */}
          <Route path="/staff/appointments" element={<StaffAppointmentsPage />} />
          {/* Mini-project #5, staff view of the same map */}
          <Route path="/staff/map" element={<MapPage />} />
          {/* Mini-project #8: GPS Fleet Monitoring */}
          <Route path="/staff/fleet" element={<FleetMapPage />} />

          <Route path="/staff/admin" element={<AdminPage />} />
          <Route path="/staff/profile" element={<ProfilePage />} />
          <Route path="/staff/team" element={<DepartmentStaffPage />} />
        </Route>

        <Route path="*" element={<ComingSoon titleKey="placeholders.notFound" />} />
      </Routes>
    </Suspense>
  );
}
