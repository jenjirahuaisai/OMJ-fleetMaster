import { Navigate, Outlet } from 'react-router';
import { useAuth } from './useAuth';

// Wraps all pages that need a logged-in user. Not logged in? Go to the login page.
export default function RequireAuth() {
  const { user } = useAuth();
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}
