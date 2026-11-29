import { useEffect, useState, type FormEvent } from 'react';
import type { Account } from '../api';
import { PageHeading } from '../ui';

export function AccountPage({
  account,
  onSave,
}: {
  account: Account;
  onSave: (email: string, fullName: string) => Promise<Account>;
}) {
  const [email, setEmail] = useState(account.email);
  const [fullName, setFullName] = useState(account.fullName);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    setEmail(account.email);
    setFullName(account.fullName);
  }, [account]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError('');
    setSaved(false);
    try {
      const updated = await onSave(email.trim(), fullName.trim());
      setEmail(updated.email);
      setFullName(updated.fullName);
      setSaved(true);
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Your profile could not be saved.',
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="page-shell">
      <PageHeading
        eyebrow="Your account"
        title="A little about you."
        description="Update the details used for your account and back-in-stock alerts."
      />
      <div className="account-layout">
        <form className="surface-card form-stack" onSubmit={submit}>
          <div className="surface-card__heading">
            <span className="section-kicker">Profile</span>
            <h2>Personal details</h2>
          </div>
          <label className="field">
            <span>Full name</span>
            <input
              autoComplete="name"
              maxLength={120}
              required
              value={fullName}
              onChange={(event) => setFullName(event.target.value)}
            />
          </label>
          <label className="field">
            <span>Email address</span>
            <input
              autoComplete="email"
              type="email"
              maxLength={320}
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </label>
          {error && (
            <div className="notice notice--error" role="alert">
              {error}
            </div>
          )}
          {saved && (
            <div className="notice notice--success" role="status">
              Your profile has been saved.
            </div>
          )}
          <div className="form-actions">
            <button
              className="button button--primary"
              type="submit"
              disabled={busy}
            >
              {busy ? 'Saving…' : 'Save changes'}
            </button>
          </div>
        </form>
        <aside className="account-aside">
          <div className="account-avatar" aria-hidden="true">
            {account.fullName.trim().slice(0, 1).toUpperCase()}
          </div>
          <h2>{account.fullName}</h2>
          <p>{account.email}</p>
          <div className="account-roles">
            {account.roles.map((role) => (
              <span className="role-chip" key={role}>
                {role.toLowerCase()}
              </span>
            ))}
          </div>
          <p className="account-aside__note">
            Order updates and availability alerts use this email address.
          </p>
        </aside>
      </div>
    </main>
  );
}
