import type { ReactNode } from 'react';
import { menuItems } from '../navigation';
import NoAccessPage from '../pages/NoAccessPage';
import { useAuth } from './useAuth';

interface Props {
  path: string;      // the menu path, e.g. '/users': the same role rules as the menu
  children: ReactNode;
}

// Shows a clean "no access" page when a user types a URL their role may not see.
// This is NOT the security: the API must still answer 403 for the wrong role.
export default function RequireRole({ path, children }: Props) {
  const { user } = useAuth();
  const item = menuItems.find((menuItem) => menuItem.path === path);
  const allowed = user !== null && item !== undefined && item.roles.includes(user.role);
  return allowed ? <>{children}</> : <NoAccessPage />;
}
