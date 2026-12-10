// One place that decides which menu items each role sees.
// Teammates: add your page here + a <Route> in App.tsx.
export type Role = 'COMPANY_ADMIN' | 'PLANNER' | 'DRIVER' | 'WAREHOUSE';

export const ROLES: Role[] = ['COMPANY_ADMIN', 'PLANNER', 'DRIVER', 'WAREHOUSE'];

export interface MenuItem {
    path: string;
    label: string;
    roles: Role[];
}

export const menuItems: MenuItem[] = [
    { path: '/',          label: 'Dashboard',          roles: ['COMPANY_ADMIN', 'PLANNER', 'DRIVER', 'WAREHOUSE'] },
    { path: '/vehicles',  label: 'Vehicles',           roles: ['PLANNER', 'WAREHOUSE'] },
    { path: '/orders',    label: 'Transport orders',   roles: ['PLANNER', 'WAREHOUSE'] },
    { path: '/my-orders', label: 'My orders',          roles: ['DRIVER'] },
    { path: '/users',     label: 'Users',              roles: ['COMPANY_ADMIN'] },
    { path: '/licence',   label: 'Licence & invoices', roles: ['COMPANY_ADMIN'] },
    { path: '/invitations', label: 'Invitations',      roles: ['COMPANY_ADMIN'] },
];