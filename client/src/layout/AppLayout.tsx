import { NavLink, Outlet } from 'react-router';
import { menuItems, ROLES } from '../navigation';
import type { Role } from '../navigation';

interface Props {
    role: Role;
    onRoleChange: (role: Role) => void;
}

// The frame around every page: top bar, menu for the current role, and <Outlet/>
// where React Router puts the page that matches the URL.
export default function AppLayout({ role, onRoleChange }: Props) {
    const items = menuItems.filter((item) => item.roles.includes(role));

    return (
        <div className="layout">
            <header className="topbar">
                <span className="brand">FleetMaster</span>
                {/* TEMPORARY: role switcher until login with JWT works (part 2) */}
                <select value={role} onChange={(e) => onRoleChange(e.target.value as Role)}>
                    {ROLES.map((r) => (
                        <option key={r} value={r}>{r}</option>
                    ))}
                </select>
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