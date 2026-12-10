import { Route, Routes } from 'react-router';
import RequireAuth from './auth/RequireAuth';
import RequireRole from './auth/RequireRole';
import AppLayout from './layout/AppLayout';
import InvitationsPage from './pages/InvitationsPage';
import LicencePage from './pages/LicencePage';
import LoginPage from './pages/LoginPage';
import NotFoundPage from './pages/NotFoundPage';
import PlaceholderPage from './pages/PlaceholderPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      {/* Everything below needs a logged-in user */}
      <Route element={<RequireAuth />}>
        <Route element={<AppLayout />}>
          <Route index element={<PlaceholderPage title="Dashboard" owner="Member 4" />} />
          <Route path="vehicles" element={<RequireRole path="/vehicles"><PlaceholderPage title="Vehicles" owner="Member 2" /></RequireRole>} />
          <Route path="orders" element={<RequireRole path="/orders"><PlaceholderPage title="Transport orders" owner="Member 3" /></RequireRole>} />
          <Route path="my-orders" element={<RequireRole path="/my-orders"><PlaceholderPage title="My orders" owner="Member 3" /></RequireRole>} />
          <Route path="users" element={<RequireRole path="/users"><PlaceholderPage title="Users" owner="Member 1" /></RequireRole>} />
          <Route path="licence" element={<RequireRole path="/licence"><LicencePage /></RequireRole>} />
          <Route path="invitations" element={<RequireRole path="/invitations"><InvitationsPage /></RequireRole>} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  );
}
