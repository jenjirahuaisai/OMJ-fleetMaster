import { NavLink, Outlet } from 'react-router';
import { useAuth } from '../auth/useAuth';
import { menuItems } from '../navigation';

// The frame around every page: top bar, menu for the logged-in user's role, and <Outlet/>
// where React Router puts the page that matches the URL.
export default function AppLayout() {
  const { user, logout } = useAuth();
  const items = user ? menuItems.filter((item) => item.roles.includes(user.role)) : [];

  return (
    <div className="layout">
      <header className="topbar">
        <span className="brand">FleetMaster</span>
        <div className="user-info">
          <span>{user?.sub} ({user?.role})</span>
          <button type="button" onClick={logout}>Log out</button>
        </div>
      </header>

      <nav className="sidebar">
        {items.map((item) => (
          <NavLink key={item.path} to={item.path} end={item.path === '/'}>
            {item.label}
          </NavLink>
        ))}
      </nav>

      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
