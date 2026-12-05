import { TOKEN_KEY } from '../auth/authContext';

// One place for the API address. Override at build time with VITE_API_URL if needed.
const API_URL: string = import.meta.env.VITE_API_URL ?? 'http://localhost:8081/api/v1';

// An error the screens can show to the user as-is.
export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

// Every call to our API goes through this function: base URL, token, JSON and readable errors.
// Usage: const vehicles = await api<Vehicle[]>('/vehicles');
export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = sessionStorage.getItem(TOKEN_KEY);
  const headers = new Headers(options.headers);
  headers.set('Accept', 'application/json');
  if (options.body) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_URL}${path}`, { ...options, headers });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Is the API running?');
  }

  // Token missing, expired or rejected: log out and go to the login page.
  if (response.status === 401 && token) {
    sessionStorage.removeItem(TOKEN_KEY);
    window.location.assign('/login');
    throw new ApiError(401, 'Your session has expired. Please log in again.');
  }

  if (!response.ok) {
    throw new ApiError(response.status, await readErrorMessage(response));
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

// Our API's error body has a "message" field (shared error format).
async function readErrorMessage(response: Response): Promise<string> {
  try {
    const body: { message?: string } = await response.json();
    return body.message ?? `Request failed (${response.status})`;
  } catch {
    return `Request failed (${response.status})`;
  }
}
