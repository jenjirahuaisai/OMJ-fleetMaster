import { useState } from 'react';
import { Route, Routes } from 'react-router';
import AppLayout from './layout/AppLayout';
import PlaceholderPage from './pages/PlaceholderPage';
import NotFoundPage from './pages/NotFoundPage';
import type { Role } from './navigation';

export default function App() {
  // TEMPORARY: replaced by the role from the JWT in part 2
  const [role, setRole] = useState<Role>('PLANNER');

  return (
      <Routes>
        <Route element={<AppLayout role={role} onRoleChange={setRole} />}>
          <Route index element={<PlaceholderPage title="Dashboard" owner="Member 4" />} />
          <Route path="vehicles" element={<PlaceholderPage title="Vehicles" owner="Member 2" />} />
          <Route path="orders" element={<PlaceholderPage title="Transport orders" owner="Member 3" />} />
          <Route path="my-orders" element={<PlaceholderPage title="My orders" owner="Member 3" />} />
          <Route path="users" element={<PlaceholderPage title="Users" owner="Member 1" />} />
          <Route path="licence" element={<PlaceholderPage title="Licence & invoices" owner="Member 4" />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
  );
}