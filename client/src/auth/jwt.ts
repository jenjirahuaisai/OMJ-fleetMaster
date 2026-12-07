import type { Role } from '../navigation';

// What the rest of the app uses (unchanged shape, so other components keep working).
export interface TokenClaims {
  sub: string;       // the user's email
  role: Role;
  companyId: number;
  exp: number;       // expiry time, in seconds since 1970
}

// What the API's JwtService actually puts in the token.
interface RawClaims {
  sub: string;
  roles?: Role[];
  company_id?: number;
  exp: number;
}

// Reads the payload (middle part) of a JWT. It does NOT check the signature:
// only the API can do that, so the API stays responsible for security.
export function decodeToken(token: string): TokenClaims | null {
  try {
    const payload = token.split('.')[1];
    const raw = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/'))) as RawClaims;
    if (!raw.roles?.length || raw.company_id == null) {
      return null;
    }
    return { sub: raw.sub, role: raw.roles[0], companyId: raw.company_id, exp: raw.exp };
  } catch {
    return null;
  }
}

export function isExpired(claims: TokenClaims): boolean {
  return claims.exp * 1000 < Date.now();
}