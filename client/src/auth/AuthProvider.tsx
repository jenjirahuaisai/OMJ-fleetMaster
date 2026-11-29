import { useState } from 'react';
import type { ReactNode } from 'react';
import { AuthContext, TOKEN_KEY } from './authContext';
import { decodeToken, isExpired } from './jwt';

function readStoredToken(): string | null {
  const token = sessionStorage.getItem(TOKEN_KEY);
  const claims = token ? decodeToken(token) : null;
  return claims && !isExpired(claims) ? token : null;
}

// Keeps the logged-in user for the whole app. Every component can read it with useAuth().
export default function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(readStoredToken);
  const user = token ? decodeToken(token) : null;

  function login(newToken: string) {
    sessionStorage.setItem(TOKEN_KEY, newToken);
    setToken(newToken);
  }

  function logout() {
    sessionStorage.removeItem(TOKEN_KEY);
    setToken(null);
  }

  return (
    <AuthContext.Provider value={{ token, user, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}
