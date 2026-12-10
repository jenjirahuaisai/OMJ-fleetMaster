import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { ApiError } from '../api/client';
import {
  acceptInvitation, formatDate, getReceivedInvitations, getSentInvitations, sendInvitation,
} from '../api/billing';
import type { Invitation } from '../api/billing';

// Company admin: invite a new organisation, see sent invitations, accept a received one.
// Both companies get a discount once the invited company starts a paid licence.
export default function InvitationsPage() {
  const [sent, setSent] = useState<Invitation[]>([]);
  const [received, setReceived] = useState<Invitation[]>([]);
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  // Reload both lists (after sending or accepting)
  async function load() {
    try {
      const [sentList, receivedList] = await Promise.all([getSentInvitations(), getReceivedInvitations()]);
      setSent(sentList);
      setReceived(receivedList);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load the invitations.');
    }
  }

  useEffect(() => {
    // First load: setState only in the promise callbacks, never directly in the effect body
    let active = true;
    Promise.all([getSentInvitations(), getReceivedInvitations()])
      .then(([sentList, receivedList]) => {
        if (!active) return;
        setSent(sentList);
        setReceived(receivedList);
      })
      .catch((err) => {
        if (active) setError(err instanceof ApiError ? err.message : 'Could not load the invitations.');
      });
    return () => {
      active = false;
    };
  }, []);

  async function handleInvite(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const invitation = await sendInvitation(email);
      setMessage(`Invitation sent to ${invitation.invitedEmail}, valid until ${formatDate(invitation.validUntil)}.`);
      setEmail('');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not send the invitation.');
    } finally {
      setBusy(false);
    }
  }

  async function handleAccept(invitation: Invitation) {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      await acceptInvitation(invitation.id);
      setMessage(`Invitation from ${invitation.invitingCompanyName} accepted. `
        + 'Start a paid licence and both companies get the discount.');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not accept the invitation.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="page">
      <h1>Invitations</h1>
      <p className="hint">
        Invite another organisation. When it starts a paid licence, both companies get a 10% discount for 3 months.
      </p>

      {error && <p className="error">{error}</p>}
      {message && <p className="success">{message}</p>}

      <form className="inline-form" onSubmit={handleInvite}>
        <input type="email" placeholder="email of the organisation" value={email}
               onChange={(e) => setEmail(e.target.value)} required />
        <button type="submit" disabled={busy}>Send invitation</button>
      </form>

      {received.length > 0 && (
        <>
          <h2>Invitations for you</h2>
          <table className="table">
            <thead><tr><th>From</th><th>Valid until</th><th>Status</th><th></th></tr></thead>
            <tbody>
              {received.map((inv) => (
                <tr key={inv.id}>
                  <td>{inv.invitingCompanyName}</td>
                  <td>{formatDate(inv.validUntil)}</td>
                  <td><span className={`status status-${inv.status.toLowerCase()}`}>{inv.status}</span></td>
                  <td>
                    {inv.status === 'SENT' && (
                      <button type="button" disabled={busy} onClick={() => void handleAccept(inv)}>Accept</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      <h2>Sent invitations</h2>
      {sent.length === 0 ? (
        <p className="hint">You have not invited anyone yet.</p>
      ) : (
        <table className="table">
          <thead><tr><th>Email</th><th>Company</th><th>Sent</th><th>Valid until</th><th>Status</th></tr></thead>
          <tbody>
            {sent.map((inv) => (
              <tr key={inv.id}>
                <td>{inv.invitedEmail}</td>
                <td>{inv.invitedCompanyName ?? '-'}</td>
                <td>{formatDate(inv.sentAt)}</td>
                <td>{formatDate(inv.validUntil)}</td>
                <td><span className={`status status-${inv.status.toLowerCase()}`}>{inv.status}</span></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
