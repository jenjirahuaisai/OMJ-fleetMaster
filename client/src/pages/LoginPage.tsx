import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router';
import { api, ApiError } from '../api/client';
import { createTestToken } from '../auth/jwt';
import { useAuth } from '../auth/useAuth';
import { ROLES } from '../navigation';
import type { Role } from '../navigation';

export default function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  // Already logged in? Go straight to the dashboard.
  if (user) {
    return <Navigate to="/" replace />;
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault(); // stop the browser from reloading the page
    setError(null);
    setBusy(true);
    try {
      const result = await api<{ token: string }>('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email, password }),
      });
      login(result.token);
      navigate('/');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Please try again.');
    } finally {
      setBusy(false);
    }
  }

  // TEMPORARY until Member 1's login endpoint exists.
  function testLogin(role: Role) {
    login(createTestToken(role));
    navigate('/');
  }

  return (
    <div className="login-page">
      <form className="login-card" onSubmit={handleSubmit}>
        <h1>FleetMaster</h1>

        <label>
          Email
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>

        <label>
          Password
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </label>

        {error && <p className="error">{error}</p>}

        <button type="submit" disabled={busy}>
          {busy ? 'Logging in…' : 'Log in'}
        </button>

        <div className="test-login">
          <p>Test login (temporary, until the login endpoint exists):</p>
          {ROLES.map((role) => (
            <button key={role} type="button" onClick={() => testLogin(role)}>
              {role}
            </button>
          ))}
        </div>
      </form>
    </div>
  );
}
