import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';

const HOUSE_ADMIN_ID = '00000000-0000-0000-0000-00000000f001';
const CUSTOMER_STORAGE_KEY = 'paylink.simple.customerId';
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

interface PresetBiller {
  code: string;
  name: string;
  category: 'ELECTRICITY' | 'WATER' | 'MOBILE_TOPUP';
  serviceName: string;
  fieldName: string;
  fieldLabel: string;
  placeholder: string;
}

const PRESETS: PresetBiller[] = [
  {
    code: 'ELECTROCO',
    name: 'ElectroCo',
    category: 'ELECTRICITY',
    serviceName: 'Electricity Bill',
    fieldName: 'meter_number',
    fieldLabel: 'Meter Number',
    placeholder: 'e.g. 12345',
  },
  {
    code: 'AQUACO',
    name: 'AquaCo',
    category: 'WATER',
    serviceName: 'Water Bill',
    fieldName: 'account_number',
    fieldLabel: 'Account Number',
    placeholder: 'e.g. 100200',
  },
  {
    code: 'TOPUPNET',
    name: 'TopUpNet',
    category: 'MOBILE_TOPUP',
    serviceName: 'Mobile Top-Up',
    fieldName: 'phone_number',
    fieldLabel: 'Mobile Number',
    placeholder: 'e.g. 01012345678',
  },
];

interface InputField {
  fieldName: string;
  required?: boolean;
}

interface BillerService {
  serviceId: string;
  name: string;
  category: string;
  inputFields: InputField[];
}

interface BillerItem {
  billerId: string;
  name: string;
  code: string;
  services: BillerService[];
}

interface WalletSummary {
  availableBalance: number;
  heldBalance: number;
  currency: string;
}

interface PaymentRow {
  id: string;
  label: string;
  amount: number | null;
  status: string;
  time: string;
}

interface ApiResult {
  ok: boolean;
  status: number;
  data: unknown;
}

function isObj(v: unknown): v is Record<string, unknown> {
  return typeof v === 'object' && v !== null && !Array.isArray(v);
}

function strOf(obj: Record<string, unknown>, keys: string[]): string | null {
  for (const k of keys) {
    const val = obj[k];
    if (typeof val === 'string' && val.trim().length > 0) return val;
  }
  return null;
}

function numOf(obj: Record<string, unknown>, keys: string[]): number | null {
  for (const k of keys) {
    const val = obj[k];
    if (typeof val === 'number' && Number.isFinite(val)) return val;
    if (typeof val === 'string' && val.trim().length > 0) {
      const n = Number(val);
      if (Number.isFinite(n)) return n;
    }
  }
  return null;
}

function listOf(data: unknown): unknown[] {
  if (Array.isArray(data)) return data;
  if (isObj(data)) {
    if (Array.isArray(data.items)) return data.items;
    if (Array.isArray(data.content)) return data.content;
    if (Array.isArray(data.data)) return data.data;
  }
  return [];
}

function readMessage(data: unknown, fallback: string): string {
  if (isObj(data)) {
    return strOf(data, ['message', 'detail', 'error', 'title']) ?? fallback;
  }
  if (typeof data === 'string' && data.trim().length > 0) {
    return data.slice(0, 180);
  }
  return fallback;
}

function formatEgp(value: number): string {
  return value.toLocaleString('en-EG', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

function randomEgyptPhone(): string {
  const suffix = Math.floor(10000000 + Math.random() * 89999999);
  return `010${suffix}`;
}

function badgeClass(status: string): string {
  const s = status.toUpperCase();
  if (s === 'COMPLETED' || s === 'CONFIRMED' || s === 'PAID') return 'pill pill-ok';
  if (s.includes('FAIL') || s.includes('REFUND') || s.includes('REJECT')) return 'pill pill-err';
  return 'pill pill-warn';
}

function formatStatus(status: string): string {
  return status
    .toLowerCase()
    .split('_')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

function parseBillers(raw: unknown): BillerItem[] {
  return listOf(raw)
    .filter(isObj)
    .map((b) => {
      const billerId = strOf(b, ['billerId', 'id']) ?? '';
      const name = strOf(b, ['name']) ?? 'Biller';
      const code = (strOf(b, ['code']) ?? name).toUpperCase();
      const services = listOf(b.services)
        .filter(isObj)
        .map((s) => ({
          serviceId: strOf(s, ['serviceId', 'id']) ?? '',
          name: strOf(s, ['name']) ?? name,
          category: strOf(s, ['category']) ?? 'ELECTRICITY',
          inputFields: listOf(s.inputFields)
            .filter(isObj)
            .map((f) => ({
              fieldName: strOf(f, ['fieldName']) ?? 'account_number',
              required: Boolean(f.required),
            })),
        }))
        .filter((s) => s.serviceId.length > 0);
      return { billerId, name, code, services };
    })
    .filter((b) => b.billerId.length > 0);
}

async function api(
  path: string,
  opts: {
    method?: string;
    userId?: string;
    role?: string;
    idempotencyKey?: string;
    body?: unknown;
  } = {},
): Promise<ApiResult> {
  const headers: Record<string, string> = {};
  if (opts.userId) headers['X-User-Id'] = opts.userId;
  if (opts.role) headers['X-User-Role'] = opts.role;
  if (opts.idempotencyKey) headers['Idempotency-Key'] = opts.idempotencyKey;
  if (opts.body !== undefined) headers['Content-Type'] = 'application/json';

  const res = await fetch(path, {
    method: opts.method ?? 'GET',
    headers,
    body: opts.body === undefined ? undefined : JSON.stringify(opts.body),
  });
  const text = await res.text();
  let data: unknown = null;
  if (text.length > 0) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }
  return { ok: res.ok, status: res.status, data };
}

export default function App() {
  const [apiUp, setApiUp] = useState(false);
  const [customerId, setCustomerId] = useState<string>(() => {
    const saved = localStorage.getItem(CUSTOMER_STORAGE_KEY) ?? '';
    return UUID_RE.test(saved) ? saved : '';
  });
  const [wallet, setWallet] = useState<WalletSummary>({
    availableBalance: 0,
    heldBalance: 0,
    currency: 'EGP',
  });
  const [billers, setBillers] = useState<BillerItem[]>([]);
  const [payments, setPayments] = useState<PaymentRow[]>([]);
  const [selectedCode, setSelectedCode] = useState(PRESETS[0].code);
  const [amount, setAmount] = useState('100.00');
  const [accountNumber, setAccountNumber] = useState('12345');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  const options = useMemo(() => {
    const items = PRESETS.map((p) => ({
      code: p.code,
      label: `${p.name} — ${p.serviceName}`,
      fieldLabel: p.fieldLabel,
      placeholder: p.placeholder,
    }));
    for (const b of billers) {
      if (!items.some((i) => i.code === b.code)) {
        const svc = b.services[0];
        items.push({
          code: b.code,
          label: svc ? `${b.name} — ${svc.name}` : b.name,
          fieldLabel: svc?.inputFields[0]?.fieldName.replaceAll('_', ' ') ?? 'Account Number',
          placeholder: 'Enter reference',
        });
      }
    }
    return items;
  }, [billers]);

  const activeOption = options.find((o) => o.code === selectedCode) ?? options[0];

  const loadAccountState = useCallback(async (uid: string) => {
    if (!UUID_RE.test(uid)) return;
    const [wRes, pRes, bRes] = await Promise.all([
      api('/api/v1/wallets/me', { userId: uid, role: 'CUSTOMER' }),
      api('/api/v1/payments', { userId: uid, role: 'CUSTOMER' }),
      api('/api/v1/billers', { userId: uid, role: 'CUSTOMER' }),
    ]);

    if (wRes.ok && isObj(wRes.data)) {
      setWallet({
        availableBalance: numOf(wRes.data, ['availableBalance', 'balance']) ?? 0,
        heldBalance: numOf(wRes.data, ['heldBalance']) ?? 0,
        currency: strOf(wRes.data, ['currency']) ?? 'EGP',
      });
    }

    if (bRes.ok) {
      setBillers(parseBillers(bRes.data));
    }

    if (pRes.ok) {
      const rows = listOf(pRes.data)
        .filter(isObj)
        .map((p, idx) => {
          const ts = strOf(p, ['createdAt', 'updatedAt']);
          return {
            id: strOf(p, ['paymentId', 'id', 'reference']) ?? String(idx),
            label:
              strOf(p, ['serviceName', 'billerName', 'billerCode', 'reference']) ??
              'Bill payment',
            amount: numOf(p, ['totalAmount', 'amount']),
            status: strOf(p, ['state', 'status']) ?? 'UNKNOWN',
            time: ts ? new Date(ts).toLocaleTimeString() : '',
          };
        });
      setPayments(rows);
    }
  }, []);

  const ensureCustomer = useCallback(async (): Promise<string> => {
    if (customerId && UUID_RE.test(customerId)) {
      const check = await api(`/api/v1/customers/${customerId}`, {
        userId: customerId,
        role: 'CUSTOMER',
      });
      if (check.ok) return customerId;
    }

    const res = await api('/api/v1/customers', {
      method: 'POST',
      body: {
        phoneNumber: randomEgyptPhone(),
        email: `user-${Date.now()}@paylink.local`,
        password: 'Password123!',
      },
    });
    if (!res.ok || !isObj(res.data)) {
      throw new Error(readMessage(res.data, 'Could not initialize wallet account.'));
    }
    const newId = strOf(res.data, ['userId', 'id']);
    if (!newId) throw new Error('Account response did not include a user ID.');
    localStorage.setItem(CUSTOMER_STORAGE_KEY, newId);
    setCustomerId(newId);
    return newId;
  }, [customerId]);

  const ensureService = useCallback(
    async (uid: string, code: string): Promise<BillerService> => {
      const listRes = await api('/api/v1/billers', { userId: uid, role: 'CUSTOMER' });
      const current = listRes.ok ? parseBillers(listRes.data) : billers;
      setBillers(current);

      let biller = current.find((b) => b.code === code);
      const preset = PRESETS.find((p) => p.code === code);

      if (!biller && preset) {
        const createB = await api('/api/v1/admin/billers', {
          method: 'POST',
          userId: HOUSE_ADMIN_ID,
          role: 'ADMIN',
          body: {
            name: preset.name,
            code: preset.code,
            integrationType: 'REST_JSON',
            active: true,
          },
        });
        if (!createB.ok || !isObj(createB.data)) {
          throw new Error(readMessage(createB.data, `Could not set up ${preset.name}.`));
        }
        const billerId = strOf(createB.data, ['billerId', 'id']);
        if (!billerId) throw new Error(`Missing biller ID for ${preset.name}.`);
        biller = { billerId, name: preset.name, code: preset.code, services: [] };
      }

      if (!biller) throw new Error('Selected biller is not available.');
      if (biller.services.length > 0) return biller.services[0];

      const svcRes = await api(`/api/v1/admin/billers/${biller.billerId}/services`, {
        method: 'POST',
        userId: HOUSE_ADMIN_ID,
        role: 'ADMIN',
        body: {
          name: preset?.serviceName ?? `${biller.name} Payment`,
          category: preset?.category ?? 'ELECTRICITY',
          minAmount: 1,
          maxAmount: 10000,
          active: true,
          inputFields: [
            {
              fieldName: preset?.fieldName ?? 'account_number',
              dataType: 'STRING',
              required: true,
            },
          ],
        },
      });
      if (!svcRes.ok || !isObj(svcRes.data)) {
        throw new Error(readMessage(svcRes.data, `Could not configure ${biller.name} service.`));
      }
      const serviceId = strOf(svcRes.data, ['serviceId', 'id']);
      if (!serviceId) throw new Error(`Missing service ID for ${biller.name}.`);
      return {
        serviceId,
        name: strOf(svcRes.data, ['name']) ?? biller.name,
        category: strOf(svcRes.data, ['category']) ?? 'ELECTRICITY',
        inputFields: [
          { fieldName: preset?.fieldName ?? 'account_number', required: true },
        ],
      };
    },
    [billers],
  );

  useEffect(() => {
    let active = true;
    const poll = async () => {
      try {
        const res = await api('/api/v1/health');
        if (active) {
          setApiUp(res.ok && isObj(res.data) && res.data.status === 'UP');
        }
      } catch {
        if (active) setApiUp(false);
      }
    };
    void poll();
    const timer = window.setInterval(() => void poll(), 5000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    void (async () => {
      try {
        const uid = await ensureCustomer();
        if (!cancelled) await loadAccountState(uid);
      } catch {
        // user can trigger retry via button if backend is still starting
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [ensureCustomer, loadAccountState]);

  async function handleAddCash() {
    const parsed = Number(amount);
    if (!Number.isFinite(parsed) || parsed <= 0) {
      setNotice({ kind: 'err', text: 'Enter a cash amount greater than 0.' });
      return;
    }
    setBusy(true);
    setNotice(null);
    try {
      const uid = await ensureCustomer();
      const rounded = Number(parsed.toFixed(2));
      const res = await api('/api/v1/wallets/me/topups', {
        method: 'POST',
        userId: uid,
        role: 'CUSTOMER',
        body: { method: 'SIMULATED_CARD', amount: rounded },
      });
      if (!res.ok) {
        throw new Error(readMessage(res.data, 'Top-up failed.'));
      }
      await loadAccountState(uid);
      setNotice({ kind: 'ok', text: `Added ${formatEgp(rounded)} EGP to your wallet.` });
    } catch (err) {
      setNotice({
        kind: 'err',
        text: err instanceof Error ? err.message : 'Top-up failed.',
      });
    } finally {
      setBusy(false);
    }
  }

  async function handlePay(e: FormEvent) {
    e.preventDefault();
    const parsed = Number(amount);
    if (!Number.isFinite(parsed) || parsed <= 0) {
      setNotice({ kind: 'err', text: 'Enter a valid payment amount in EGP.' });
      return;
    }
    if (!accountNumber.trim()) {
      setNotice({ kind: 'err', text: `Enter your ${activeOption.fieldLabel}.` });
      return;
    }

    setBusy(true);
    setNotice(null);
    try {
      const uid = await ensureCustomer();
      const service = await ensureService(uid, selectedCode);

      const inputFields: Record<string, string> = {};
      if (service.inputFields.length === 0) {
        inputFields.account_number = accountNumber.trim();
      } else {
        service.inputFields.forEach((f, idx) => {
          if (f.fieldName.toLowerCase().includes('amount')) {
            inputFields[f.fieldName] = parsed.toFixed(2);
          } else if (idx === 0 || Object.keys(inputFields).length === 0) {
            inputFields[f.fieldName] = accountNumber.trim();
          }
        });
      }

      const inqRes = await api('/api/v1/inquiries', {
        method: 'POST',
        userId: uid,
        role: 'CUSTOMER',
        body: { serviceId: service.serviceId, inputFields },
      });
      if (!inqRes.ok || !isObj(inqRes.data)) {
        throw new Error(readMessage(inqRes.data, 'Could not fetch bill details.'));
      }
      const inquiryId = strOf(inqRes.data, ['inquiryId', 'id']);
      if (!inquiryId) {
        throw new Error('Bill inquiry did not return an inquiry ID.');
      }

      const payRes = await api('/api/v1/payments', {
        method: 'POST',
        userId: uid,
        role: 'CUSTOMER',
        idempotencyKey: crypto.randomUUID(),
        body: {
          serviceId: service.serviceId,
          inquiryId,
          inputFields,
          onBehalfOfCustomerId: null,
        },
      });
      await loadAccountState(uid);

      if (!payRes.ok) {
        throw new Error(readMessage(payRes.data, 'Payment could not be completed.'));
      }

      const status = isObj(payRes.data)
        ? strOf(payRes.data, ['state', 'status']) ?? 'SUBMITTED'
        : 'SUBMITTED';
      const charged = isObj(payRes.data) ? numOf(payRes.data, ['totalAmount', 'amount']) : null;
      const isFail = status.toUpperCase().includes('FAIL') || status.toUpperCase().includes('REFUND');

      setNotice({
        kind: isFail ? 'err' : 'ok',
        text: isFail
          ? `Payment status: ${formatStatus(status)}. Wallet balance refreshed.`
          : `Payment ${formatStatus(status)}${charged !== null ? ` — ${formatEgp(charged)} EGP` : ''}.`,
      });
    } catch (err) {
      setNotice({
        kind: 'err',
        text: err instanceof Error ? err.message : 'Payment failed.',
      });
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="wrap">
      <header className="topbar">
        <div className="brand">PayLink</div>
        <span className="status-dot">
          <span className={`dot ${apiUp ? 'dot-up' : 'dot-down'}`} />
          {apiUp ? 'Online' : 'Offline'}
        </span>
      </header>

      <section className="card balance-card">
        <div>
          <div className="balance-label">Wallet Balance</div>
          <div className="balance-value">
            {formatEgp(wallet.availableBalance)} {wallet.currency}
          </div>
          {wallet.heldBalance > 0 && (
            <div className="held-note">Held: {formatEgp(wallet.heldBalance)} {wallet.currency}</div>
          )}
        </div>
        <button
          type="button"
          className="btn btn-secondary"
          disabled={busy}
          onClick={() => void handleAddCash()}
        >
          + Add Cash
        </button>
      </section>

      <section className="card">
        <h2>Pay a Bill</h2>
        {notice && (
          <div className={`notice ${notice.kind === 'ok' ? 'notice-ok' : 'notice-err'}`}>
            {notice.text}
          </div>
        )}

        <form onSubmit={(e) => void handlePay(e)}>
          <div className="field">
            <label htmlFor="biller">Choose Biller</label>
            <select
              id="biller"
              value={selectedCode}
              onChange={(e) => setSelectedCode(e.target.value)}
            >
              {options.map((o) => (
                <option key={o.code} value={o.code}>
                  {o.label}
                </option>
              ))}
            </select>
          </div>

          <div className="field">
            <label htmlFor="amount">Amount (EGP)</label>
            <input
              id="amount"
              type="number"
              step="0.01"
              min="0.01"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder="100.00"
              required
            />
          </div>

          <div className="field">
            <label htmlFor="account">{activeOption.fieldLabel}</label>
            <input
              id="account"
              value={accountNumber}
              onChange={(e) => setAccountNumber(e.target.value)}
              placeholder={activeOption.placeholder}
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'Processing…' : `Pay ${activeOption.label.split(' — ')[0]}`}
          </button>
        </form>

        <p className="footnote">
          Click <strong>+ Add Cash</strong> to load the entered amount into your wallet first.
          On the backend, bill payments take their final charge from the biller&apos;s inquiry
          response (passing the amount field whenever a service accepts one).
        </p>
      </section>

      <section className="card">
        <h2>Recent Payments</h2>
        {payments.length === 0 ? (
          <p className="empty">No payments yet.</p>
        ) : (
          <div className="list">
            {payments.map((p) => (
              <div className="list-row" key={p.id}>
                <div>
                  <div className="row-title">{p.label}</div>
                  {p.time && <div className="row-sub">{p.time}</div>}
                </div>
                <div className="row-right">
                  <div className="row-amount">
                    {p.amount !== null ? `${formatEgp(p.amount)} EGP` : '—'}
                  </div>
                  <span className={badgeClass(p.status)}>{formatStatus(p.status)}</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </main>
  );
}
