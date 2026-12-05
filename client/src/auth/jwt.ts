import type { Role } from '../navigation';

// What the frontend reads from the token. Claim names must match what Member 1's API puts in the JWT.
export interface TokenClaims {
  sub: string;       // the user's email
  role: Role;
  companyId: number;
  exp: number;       // expiry time, in seconds since 1970
}

// Reads the payload (middle part) of a JWT. It does NOT check the signature:
// only the API can do that, so the API stays responsible for security.
export function decodeToken(token: string): TokenClaims | null {
  try {
    const payload = token.split('.')[1];
    const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
    return JSON.parse(json) as TokenClaims;
  } catch {
    return null;
  }
}

export function isExpired(claims: TokenClaims): boolean {
  return claims.exp * 1000 < Date.now();
}

// TEMPORARY until Member 1's POST /auth/login exists: an unsigned test token for one role.
// The real API will reject it, so it only works for clicking through the shell.
export function createTestToken(role: Role): string {
  const encode = (value: object) =>
    btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  const header = encode({ alg: 'none', typ: 'JWT' });
  const payload = encode({
    sub: `${role.toLowerCase()}@test.local`,
    role,
    companyId: 1,
    exp: Math.floor(Date.now() / 1000) + 8 * 60 * 60, // valid for 8 hours
  });
  return `${header}.${payload}.`;
}
