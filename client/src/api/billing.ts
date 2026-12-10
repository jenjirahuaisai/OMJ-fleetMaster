import { api } from './client';

// Types match the API's records (billing/dto). Dates arrive as ISO strings.
export interface Licence {
  levelCode: string;
  levelName: string;
  monthlyPrice: number;
  maxVehicles: number;
  maxDrivers: number;
  maxActiveOrders: number;
  startDate: string;
  endDate: string | null;
  trial: boolean;
  discountPercentage: number | null;
  discountValidTo: string | null;
}

export interface LicenceLevel {
  code: string;
  name: string;
  monthlyPrice: number;
  maxVehicles: number;
  maxDrivers: number;
  maxActiveOrders: number;
}

export interface Invitation {
  id: number;
  invitingCompanyName: string;
  invitedEmail: string;
  invitedCompanyName: string | null;
  sentAt: string;
  acceptedAt: string | null;
  validUntil: string;
  status: 'SENT' | 'ACCEPTED' | 'ACTIVATED' | 'EXPIRED' | 'CANCELLED';
}

export const getLicence = () => api<Licence>('/licence');
export const getLevels = () => api<LicenceLevel[]>('/licence/levels');
export const changeLevel = (levelCode: string) =>
  api<Licence>('/licence', { method: 'PUT', body: JSON.stringify({ levelCode }) });

export const getSentInvitations = () => api<Invitation[]>('/invitations/sent');
export const getReceivedInvitations = () => api<Invitation[]>('/invitations/received');
export const sendInvitation = (email: string) =>
  api<Invitation>('/invitations', { method: 'POST', body: JSON.stringify({ email }) });
export const acceptInvitation = (id: number) =>
  api<Invitation>(`/invitations/${id}/accept`, { method: 'POST' });

// "2027-03-10" -> "10 Mar 2027"
export function formatDate(iso: string | null): string {
  if (!iso) return '-';
  return new Date(iso).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
}

export function formatPrice(amount: number): string {
  return new Intl.NumberFormat('nl-NL', { style: 'currency', currency: 'EUR' }).format(amount);
}
