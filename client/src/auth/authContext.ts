import { createContext } from 'react';
import type { TokenClaims } from './jwt';

// sessionStorage: survives a page refresh, but is cleared when the browser tab closes.
export const TOKEN_KEY = 'fleetmaster.token';

export interface AuthState {
  token: string | null;
  user: TokenClaims | null;
  login: (token: string) => void;
  logout: () => void;
}

export const AuthContext = createContext<AuthState | null>(null);
