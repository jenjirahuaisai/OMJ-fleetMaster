import { useEffect, useState } from 'react';
import { ApiError } from '../api/client';
import { changeLevel, formatDate, formatPrice, getLevels, getLicence } from '../api/billing';
import type { Licence, LicenceLevel } from '../api/billing';

// Company admin: current licence (level, limits, trial, discount) and changing the level.
export default function LicencePage() {
  const [licence, setLicence] = useState<Licence | null>(null);
  const [levels, setLevels] = useState<LicenceLevel[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busyCode, setBusyCode] = useState<string | null>(null);

  useEffect(() => {
    // setState only in the promise callbacks, never directly in the effect body
    let active = true;
    Promise.all([
      getLicence().catch((err) => {
        if (err instanceof ApiError && err.status === 404) return null; // no active licence
        throw err;
      }),
      getLevels(),
    ])
      .then(([current, list]) => {
        if (!active) return;
        setLicence(current);
        setLevels(list);
      })
      .catch((err) => {
        if (active) setError(err instanceof ApiError ? err.message : 'Could not load the licence.');
      });
    return () => {
      active = false; // page closed before the answer arrived
    };
  }, []);

  async function choose(level: LicenceLevel) {
    if (!window.confirm(`Change to ${level.name} for ${formatPrice(level.monthlyPrice)} per month?`)) return;
    setBusyCode(level.code);
    setMessage(null);
    setError(null);
    try {
      const updated = await changeLevel(level.code);
      setLicence(updated);
      setMessage(`Your licence is now ${updated.levelName}.`);
    } catch (err) {
      // e.g. 409 "Your company has 7 vehicles; the Basic licence allows at most 5..."
      setError(err instanceof ApiError ? err.message : 'Could not change the licence.');
    } finally {
      setBusyCode(null);
    }
  }

  return (
    <section className="page">
      <h1>Licence</h1>

      {error && <p className="error">{error}</p>}
      {message && <p className="success">{message}</p>}

      {licence ? (
        <div className="card">
          <h2>
            {licence.levelName}
            {licence.trial && <span className="badge">Trial</span>}
            {licence.discountPercentage && <span className="badge badge-green">{licence.discountPercentage}% discount</span>}
          </h2>
          <dl className="facts">
            <dt>Price</dt><dd>{formatPrice(licence.monthlyPrice)} / month{licence.trial && ' (free during the trial)'}</dd>
            <dt>Vehicles</dt><dd>max {licence.maxVehicles}</dd>
            <dt>Drivers</dt><dd>max {licence.maxDrivers}</dd>
            <dt>Active orders</dt><dd>max {licence.maxActiveOrders}</dd>
            <dt>Started</dt><dd>{formatDate(licence.startDate)}</dd>
            {licence.trial && <><dt>Trial ends</dt><dd>{formatDate(licence.endDate)}</dd></>}
            {licence.discountPercentage && <><dt>Discount until</dt><dd>{formatDate(licence.discountValidTo)}</dd></>}
          </dl>
        </div>
      ) : (
        !error && <p className="error">Your company has no active licence. Choose a level below to continue.</p>
      )}

      <h2>Change level</h2>
      <table className="table">
        <thead>
          <tr><th>Level</th><th>Price / month</th><th>Vehicles</th><th>Drivers</th><th>Active orders</th><th></th></tr>
        </thead>
        <tbody>
          {levels.map((level) => {
            const current = licence !== null && !licence.trial && licence.levelCode === level.code;
            return (
              <tr key={level.code}>
                <td>{level.name}</td>
                <td>{formatPrice(level.monthlyPrice)}</td>
                <td>{level.maxVehicles}</td>
                <td>{level.maxDrivers}</td>
                <td>{level.maxActiveOrders}</td>
                <td>
                  {current ? (
                    <span className="badge">Current</span>
                  ) : (
                    <button type="button" disabled={busyCode !== null} onClick={() => void choose(level)}>
                      {busyCode === level.code ? 'Changing…' : licence?.trial ? 'Start paid licence' : 'Choose'}
                    </button>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}
