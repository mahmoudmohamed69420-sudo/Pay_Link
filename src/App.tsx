import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { ApiError } from './api/client';
import {
  blockAccount,
  getCustomer,
  getHealth,
  listLimits,
  registerAgent,
  registerCustomer,
  unblockAccount,
  updateLimit,
} from './api/endpoints';
import type {
  AccountSnapshot,
  LimitResponse,
  UserResponse,
  UserRole,
  VerificationLevel,
} from './api/types';
import { HOUSE_ADMIN, useAccount } from './auth/AccountContext';

type TabKey = 'accounts' | 'limits' | 'support' | 'wallet' | 'payments' | 'ops';

const EGYPT_PHONE_RE = /^(\+20|0)?1[0125]\d{8}$/;

function formatError(err: unknown): string {
  if (err instanceof ApiError) {
    return `[${err.status} ${err.code}] ${err.message}`;
  }
  return err instanceof Error ? err.message : 'Unexpected error';
}

function formatMoney(value: number): string {
  return Number(value).toLocaleString('en-EG', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

function shortId(id: string): string {
  return `${id.slice(0, 8)}…${id.slice(-4)}`;
}

export default function App() {
  const { accounts, activeAccount, setActiveUserId, addAccount, removeAccount } = useAccount();
  const [tab, setTab] = useState<TabKey>('accounts');
  const [health, setHealth] = useState<'loading' | 'UP' | 'DOWN'>('loading');

  // Registration form
  const [regPhone, setRegPhone] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regPassword, setRegPassword] = useState('');
  const [regLabel, setRegLabel] = useState('');
  const [regType, setRegType] = useState<'CUSTOMER' | 'AGENT'>('CUSTOMER');
  const [regMsg, setRegMsg] = useState<string | null>(null);
  const [regErr, setRegErr] = useState<string | null>(null);
  const [regBusy, setRegBusy] = useState(false);

  // Import existing UUID form
  const [impId, setImpId] = useState('');
  const [impRole, setImpRole] = useState<UserRole>('SUPPORT');
  const [impLabel, setImpLabel] = useState('');

  // Admin limits state
  const [limits, setLimits] = useState<LimitResponse[]>([]);
  const [limitsErr, setLimitsErr] = useState<string | null>(null);
  const [limitsMsg, setLimitsMsg] = useState<string | null>(null);
  const [editLevel, setEditLevel] = useState<VerificationLevel>('VERIFIED');
  const [editSingle, setEditSingle] = useState('10000');
  const [editDaily, setEditDaily] = useState('30000');
  const [editReason, setEditReason] = useState('');
  const [limitsBusy, setLimitsBusy] = useState(false);

  // Support state
  const [targetId, setTargetId] = useState('');
  const [supportReason, setSupportReason] = useState('');
  const [supportUntil, setSupportUntil] = useState('');
  const [supportErr, setSupportErr] = useState<string | null>(null);
  const [supportMsg, setSupportMsg] = useState<string | null>(null);
  const [lookedUp, setLookedUp] = useState<UserResponse | null>(null);
  const [lastSnapshot, setLastSnapshot] = useState<AccountSnapshot | null>(null);
  const [supportBusy, setSupportBusy] = useState(false);

  const refreshHealth = useCallback(async () => {
    setHealth('loading');
    try {
      const res = await getHealth();
      setHealth(res.status === 'UP' ? 'UP' : 'DOWN');
    } catch {
      setHealth('DOWN');
    }
  }, []);

  const loadLimits = useCallback(async () => {
    if (activeAccount.role !== 'ADMIN') {
      setLimits([]);
      setLimitsErr('Switch to an ADMIN account to view or edit tier limits.');
      return;
    }
    setLimitsErr(null);
    setLimitsBusy(true);
    try {
      const rows = await listLimits(activeAccount);
      setLimits(rows);
      const selected = rows.find((r) => r.verificationLevel === editLevel) ?? rows[0];
      if (selected) {
        setEditLevel(selected.verificationLevel);
        setEditSingle(String(selected.singlePaymentLimit));
        setEditDaily(String(selected.dailyPaymentLimit));
      }
    } catch (err) {
      setLimitsErr(formatError(err));
    } finally {
      setLimitsBusy(false);
    }
  }, [activeAccount, editLevel]);

  useEffect(() => {
    void refreshHealth();
  }, [refreshHealth]);

  useEffect(() => {
    if (tab === 'limits') {
      void loadLimits();
    }
  }, [tab, activeAccount.userId, loadLimits]);

  async function handleRegister(e: FormEvent) {
    e.preventDefault();
    setRegErr(null);
    setRegMsg(null);
    if (!EGYPT_PHONE_RE.test(regPhone.trim())) {
      setRegErr('Enter a valid Egyptian mobile number (e.g., 01012345678 or +201012345678).');
      return;
    }
    if (regPassword.length < 8) {
      setRegErr('Password must be at least 8 characters.');
      return;
    }
    if (regType === 'AGENT' && activeAccount.role !== 'ADMIN') {
      setRegErr('Switch to an ADMIN account to create an agent.');
      return;
    }
    setRegBusy(true);
    try {
      const payload = { phoneNumber: regPhone, email: regEmail, password: regPassword };
      const created =
        regType === 'AGENT'
          ? await registerAgent(activeAccount, payload)
          : await registerCustomer(payload);
      const label = regLabel.trim() || `${created.role} ${created.phoneNumber}`;
      addAccount(
        {
          userId: created.userId,
          role: created.role,
          label,
          phoneNumber: created.phoneNumber,
        },
        regType === 'CUSTOMER',
      );
      setRegMsg(`Created ${created.role} (${created.userId}). Saved to the account switcher.`);
      setRegPhone('');
      setRegEmail('');
      setRegPassword('');
      setRegLabel('');
    } catch (err) {
      setRegErr(formatError(err));
    } finally {
      setRegBusy(false);
    }
  }

  function handleImportAccount(e: FormEvent) {
    e.preventDefault();
    const id = impId.trim();
    if (!id) return;
    addAccount({
      userId: id,
      role: impRole,
      label: impLabel.trim() || `${impRole} ${shortId(id)}`,
    });
    setImpId('');
    setImpLabel('');
  }

  async function handleUpdateLimit(e: FormEvent) {
    e.preventDefault();
    setLimitsErr(null);
    setLimitsMsg(null);
    const singlePaymentLimit = Number(editSingle);
    const dailyPaymentLimit = Number(editDaily);
    if (!Number.isFinite(singlePaymentLimit) || singlePaymentLimit <= 0) {
      setLimitsErr('Single payment limit must be greater than 0.');
      return;
    }
    if (!Number.isFinite(dailyPaymentLimit) || dailyPaymentLimit <= 0) {
      setLimitsErr('Daily payment limit must be greater than 0.');
      return;
    }
    if (!editReason.trim()) {
      setLimitsErr('A reason is required and audited.');
      return;
    }
    setLimitsBusy(true);
    try {
      const updated = await updateLimit(activeAccount, editLevel, {
        singlePaymentLimit,
        dailyPaymentLimit,
        reason: editReason.trim(),
      });
      setLimits((prev) =>
        prev.map((row) => (row.verificationLevel === updated.verificationLevel ? updated : row)),
      );
      setEditReason('');
      setLimitsMsg(`Updated ${updated.verificationLevel} limits.`);
    } catch (err) {
      setLimitsErr(formatError(err));
    } finally {
      setLimitsBusy(false);
    }
  }

  async function handleLookup() {
    setSupportErr(null);
    setSupportMsg(null);
    if (!targetId.trim()) {
      setSupportErr('Enter a user UUID.');
      return;
    }
    setSupportBusy(true);
    try {
      const user = await getCustomer(activeAccount, targetId);
      setLookedUp(user);
    } catch (err) {
      setLookedUp(null);
      setSupportErr(formatError(err));
    } finally {
      setSupportBusy(false);
    }
  }

  async function handleBlockAction(action: 'block' | 'unblock') {
    setSupportErr(null);
    setSupportMsg(null);
    if (!targetId.trim()) {
      setSupportErr('Enter a user UUID.');
      return;
    }
    if (!supportReason.trim()) {
      setSupportErr('A documented reason is required.');
      return;
    }
    setSupportBusy(true);
    try {
      const snapshot =
        action === 'block'
          ? await blockAccount(activeAccount, targetId, supportReason, supportUntil)
          : await unblockAccount(activeAccount, targetId, supportReason);
      setLastSnapshot(snapshot);
      setSupportMsg(
        `Account ${shortId(snapshot.userId)} is now ${snapshot.accountStatus}.`,
      );
    } catch (err) {
      setSupportErr(formatError(err));
    } finally {
      setSupportBusy(false);
    }
  }

  return (
    <>
      <header className="topbar">
        <div className="brand">
          <h1>PayLink</h1>
          <span
            className={`badge ${
              health === 'UP' ? 'badge-ok' : health === 'DOWN' ? 'badge-err' : 'badge-warn'
            }`}
          >
            API: {health === 'loading' ? 'checking' : health}
          </span>
          <button className="btn" type="button" onClick={() => void refreshHealth()}>
            Refresh
          </button>
        </div>

        <div className="switcher">
          <span className="muted" style={{ margin: 0 }}>
            Acting as:
          </span>
          <select
            value={activeAccount.userId}
            onChange={(e) => setActiveUserId(e.target.value)}
            aria-label="Active dev account"
          >
            {accounts.map((acc) => (
              <option key={acc.userId} value={acc.userId}>
                {acc.label} ({acc.role}) — {shortId(acc.userId)}
              </option>
            ))}
          </select>
        </div>
      </header>

      <nav className="tabs" aria-label="Main sections">
        {(
          [
            ['accounts', 'Accounts'],
            ['limits', 'Limits (Admin)'],
            ['support', 'Support'],
            ['wallet', 'Wallet (Slice 2)'],
            ['payments', 'Bills & Pay (Slice 3)'],
            ['ops', 'Pricing & Recon (Slice 4)'],
          ] as Array<[TabKey, string]>
        ).map(([key, label]) => (
          <button
            key={key}
            type="button"
            className={`tab ${tab === key ? 'active' : ''}`}
            onClick={() => setTab(key)}
          >
            {label}
          </button>
        ))}
      </nav>

      <main className="container">
        {tab === 'accounts' && (
          <div className="grid">
            <section className="card">
              <h2>Register Customer / Agent</h2>
              <p className="muted">
                Dev switcher sends <code>X-User-Id</code> and <code>X-User-Role</code>. Creating an
                agent requires the active account to be <strong>ADMIN</strong>.
              </p>
              {regMsg && <div className="alert alert-ok">{regMsg}</div>}
              {regErr && <div className="alert alert-err">{regErr}</div>}

              <form onSubmit={(e) => void handleRegister(e)}>
                <label>
                  Account type
                  <select
                    value={regType}
                    onChange={(e) => setRegType(e.target.value as 'CUSTOMER' | 'AGENT')}
                  >
                    <option value="CUSTOMER">Customer (public)</option>
                    <option value="AGENT">Agent (ADMIN only)</option>
                  </select>
                </label>
                <label>
                  Display label (local only)
                  <input
                    value={regLabel}
                    onChange={(e) => setRegLabel(e.target.value)}
                    placeholder="e.g., Ahmed Test"
                  />
                </label>
                <label>
                  Egyptian mobile
                  <input
                    value={regPhone}
                    onChange={(e) => setRegPhone(e.target.value)}
                    placeholder="01012345678"
                    required
                  />
                </label>
                <label>
                  Email (optional)
                  <input
                    type="email"
                    value={regEmail}
                    onChange={(e) => setRegEmail(e.target.value)}
                    placeholder="user@example.com"
                  />
                </label>
                <label>
                  Password (min 8 chars)
                  <input
                    type="password"
                    value={regPassword}
                    onChange={(e) => setRegPassword(e.target.value)}
                    required
                  />
                </label>
                <button className="btn btn-primary" type="submit" disabled={regBusy}>
                  {regBusy ? 'Creating…' : `Create ${regType}`}
                </button>
              </form>
            </section>

            <section className="card">
              <h2>Saved Dev Accounts</h2>
              <p className="muted">Stored locally in this browser for switching roles quickly.</p>
              <table className="table">
                <thead>
                  <tr>
                    <th>Label</th>
                    <th>Role</th>
                    <th>UUID</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {accounts.map((acc) => (
                    <tr key={acc.userId}>
                      <td>{acc.label}</td>
                      <td>
                        <span className="badge badge-ok">{acc.role}</span>
                      </td>
                      <td className="mono" title={acc.userId}>
                        {shortId(acc.userId)}
                      </td>
                      <td>
                        <div className="row">
                          <button
                            type="button"
                            className="btn"
                            onClick={() => setActiveUserId(acc.userId)}
                            disabled={acc.userId === activeAccount.userId}
                          >
                            {acc.userId === activeAccount.userId ? 'Active' : 'Use'}
                          </button>
                          {acc.userId !== HOUSE_ADMIN.userId && (
                            <button
                              type="button"
                              className="btn btn-danger"
                              onClick={() => removeAccount(acc.userId)}
                            >
                              Remove
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              <h3>Import Existing User UUID</h3>
              <form onSubmit={handleImportAccount}>
                <label>
                  User UUID
                  <input
                    value={impId}
                    onChange={(e) => setImpId(e.target.value)}
                    placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
                    required
                  />
                </label>
                <div className="row">
                  <label style={{ flex: 1 }}>
                    Role header
                    <select value={impRole} onChange={(e) => setImpRole(e.target.value as UserRole)}>
                      <option value="CUSTOMER">CUSTOMER</option>
                      <option value="AGENT">AGENT</option>
                      <option value="SUPPORT">SUPPORT</option>
                      <option value="ADMIN">ADMIN</option>
                    </select>
                  </label>
                  <label style={{ flex: 1 }}>
                    Label
                    <input
                      value={impLabel}
                      onChange={(e) => setImpLabel(e.target.value)}
                      placeholder="Support User"
                    />
                  </label>
                </div>
                <button className="btn" type="submit">
                  Add to switcher
                </button>
              </form>
            </section>
          </div>
        )}

        {tab === 'limits' && (
          <div className="grid">
            <section className="card">
              <div className="row" style={{ justifyContent: 'space-between' }}>
                <h2>Tier Payment Limits</h2>
                <button className="btn" type="button" onClick={() => void loadLimits()}>
                  Reload
                </button>
              </div>
              <p className="muted">Admin read/write limits from <code>limit_config</code>.</p>
              {limitsErr && <div className="alert alert-err">{limitsErr}</div>}
              {limitsMsg && <div className="alert alert-ok">{limitsMsg}</div>}
              <table className="table">
                <thead>
                  <tr>
                    <th>Tier</th>
                    <th>Single Limit (EGP)</th>
                    <th>Daily Limit (EGP)</th>
                  </tr>
                </thead>
                <tbody>
                  {limits.map((row) => (
                    <tr key={row.verificationLevel}>
                      <td>
                        <strong>{row.verificationLevel}</strong>
                      </td>
                      <td>{formatMoney(row.singlePaymentLimit)}</td>
                      <td>{formatMoney(row.dailyPaymentLimit)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>

            <section className="card">
              <h2>Update Limits</h2>
              <form onSubmit={(e) => void handleUpdateLimit(e)}>
                <label>
                  Verification level
                  <select
                    value={editLevel}
                    onChange={(e) => {
                      const lvl = e.target.value as VerificationLevel;
                      setEditLevel(lvl);
                      const row = limits.find((r) => r.verificationLevel === lvl);
                      if (row) {
                        setEditSingle(String(row.singlePaymentLimit));
                        setEditDaily(String(row.dailyPaymentLimit));
                      }
                    }}
                  >
                    <option value="BASIC">BASIC</option>
                    <option value="VERIFIED">VERIFIED</option>
                  </select>
                </label>
                <label>
                  Single payment limit (EGP)
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    value={editSingle}
                    onChange={(e) => setEditSingle(e.target.value)}
                    required
                  />
                </label>
                <label>
                  Daily payment limit (EGP)
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    value={editDaily}
                    onChange={(e) => setEditDaily(e.target.value)}
                    required
                  />
                </label>
                <label>
                  Audit reason (required)
                  <input
                    value={editReason}
                    onChange={(e) => setEditReason(e.target.value)}
                    placeholder="e.g., Q1 policy update"
                    required
                  />
                </label>
                <button
                  className="btn btn-primary"
                  type="submit"
                  disabled={limitsBusy || activeAccount.role !== 'ADMIN'}
                >
                  Save {editLevel} Limits
                </button>
              </form>
            </section>
          </div>
        )}

        {tab === 'support' && (
          <div className="grid">
            <section className="card">
              <h2>Account Lookup & Block Controls</h2>
              <p className="muted">
                Requires <strong>SUPPORT</strong> or <strong>ADMIN</strong>.
              </p>
              {supportErr && <div className="alert alert-err">{supportErr}</div>}
              {supportMsg && <div className="alert alert-ok">{supportMsg}</div>}

              <label>
                Target user UUID
                <div className="row">
                  <input
                    style={{ flex: 1 }}
                    value={targetId}
                    onChange={(e) => setTargetId(e.target.value)}
                    placeholder="Paste customer or agent UUID"
                  />
                  <button
                    className="btn"
                    type="button"
                    onClick={() => void handleLookup()}
                    disabled={supportBusy}
                  >
                    Lookup
                  </button>
                </div>
              </label>

              <label>
                Quick pick saved account
                <select
                  value=""
                  onChange={(e) => {
                    if (e.target.value) setTargetId(e.target.value);
                  }}
                >
                  <option value="">Choose a saved account…</option>
                  {accounts.map((acc) => (
                    <option key={acc.userId} value={acc.userId}>
                      {acc.label} ({acc.role})
                    </option>
                  ))}
                </select>
              </label>

              <label>
                Reason (required for block/unblock)
                <input
                  value={supportReason}
                  onChange={(e) => setSupportReason(e.target.value)}
                  placeholder="e.g., chargeback dispute"
                />
              </label>
              <label>
                Block until (optional ISO-8601 UTC)
                <input
                  value={supportUntil}
                  onChange={(e) => setSupportUntil(e.target.value)}
                  placeholder="2026-12-31T23:59:59Z"
                />
              </label>

              <div className="row">
                <button
                  className="btn btn-danger"
                  type="button"
                  disabled={supportBusy}
                  onClick={() => void handleBlockAction('block')}
                >
                  Block Account
                </button>
                <button
                  className="btn btn-primary"
                  type="button"
                  disabled={supportBusy}
                  onClick={() => void handleBlockAction('unblock')}
                >
                  Unblock Account
                </button>
              </div>
            </section>

            <section className="card">
              <h2>Response Details</h2>
              {lookedUp && (
                <>
                  <h3>Customer Record</h3>
                  <pre className="json-box">{JSON.stringify(lookedUp, null, 2)}</pre>
                </>
              )}
              {lastSnapshot && (
                <>
                  <h3>Latest Account Snapshot</h3>
                  <pre className="json-box">{JSON.stringify(lastSnapshot, null, 2)}</pre>
                </>
              )}
              {!lookedUp && !lastSnapshot && (
                <p className="muted">Run a lookup, block, or unblock to inspect the returned payload.</p>
              )}
            </section>
          </div>
        )}

        {(tab === 'wallet' || tab === 'payments' || tab === 'ops') && (
          <section className="card">
            <h2>
              {tab === 'wallet'
                ? 'Wallet & Ledger (Slice 2)'
                : tab === 'payments'
                  ? 'Catalog, Inquiry & Payments (Slice 3)'
                  : 'Pricing Rules & Reconciliation (Slice 4)'}
            </h2>
            <p className="muted">
              Ready to wire as soon as we read the exact response DTOs and mock biller{' '}
              <code>inputFields</code> from your backend.
            </p>
          </section>
        )}
      </main>
    </>
  );
}
