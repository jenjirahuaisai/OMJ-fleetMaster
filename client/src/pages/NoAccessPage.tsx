import { Link } from 'react-router';

export default function NoAccessPage() {
  return (
    <section>
      <h1>No access</h1>
      <p>Your role does not have access to this page.</p>
      <Link to="/">Back to the dashboard</Link>
    </section>
  );
}
