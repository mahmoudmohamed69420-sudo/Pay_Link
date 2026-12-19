import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import type { SessionAccount } from '../api/types';

const ACCOUNTS_KEY = 'paylink.dev.accounts.v1';
const ACTIVE_KEY = 'paylink.dev.activeUserId.v1';

export const HOUSE_ADMIN: SessionAccount = {
  userId: '00000000-0000-0000-0000-00000000f001',
  role: 'ADMIN',
  label: 'PayLink House Admin',
  phoneNumber: 'PAYLINK-HOUSE',
};

interface AccountContextValue {
  accounts: SessionAccount[];
  activeAccount: SessionAccount;
  setActiveUserId: (userId: string) => void;
  addAccount: (account: SessionAccount, makeActive?: boolean) => void;
  removeAccount: (userId: string) => void;
}

const AccountContext = createContext<AccountContextValue | null>(null);

function loadAccounts(): SessionAccount[] {
  try {
    const raw = localStorage.getItem(ACCOUNTS_KEY);
    if (!raw) return [HOUSE_ADMIN];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [HOUSE_ADMIN];
    const map = new Map<string, SessionAccount>();
    map.set(HOUSE_ADMIN.userId, HOUSE_ADMIN);
    for (const item of parsed) {
      if (item && typeof item.userId === 'string' && typeof item.role === 'string') {
        map.set(item.userId, {
          userId: item.userId,
          role: item.role,
          label: typeof item.label === 'string' ? item.label : item.role,
          phoneNumber: typeof item.phoneNumber === 'string' ? item.phoneNumber : undefined,
        });
      }
    }
    return Array.from(map.values());
  } catch {
    return [HOUSE_ADMIN];
  }
}

function loadActiveUserId(accounts: SessionAccount[]): string {
  try {
    const saved = localStorage.getItem(ACTIVE_KEY);
    if (saved && accounts.some((a) => a.userId === saved)) {
      return saved;
    }
  } catch {
    // ignore storage errors
  }
  return HOUSE_ADMIN.userId;
}

export function AccountProvider({ children }: { children: ReactNode }) {
  const [accounts, setAccounts] = useState<SessionAccount[]>(() => loadAccounts());
  const [activeUserId, setActiveUserIdState] = useState<string>(() =>
    loadActiveUserId(loadAccounts()),
  );

  useEffect(() => {
    try {
      localStorage.setItem(ACCOUNTS_KEY, JSON.stringify(accounts));
    } catch {
      // ignore storage errors
    }
  }, [accounts]);

  useEffect(() => {
    try {
      localStorage.setItem(ACTIVE_KEY, activeUserId);
    } catch {
      // ignore storage errors
    }
  }, [activeUserId]);

  const activeAccount = useMemo(
    () => accounts.find((a) => a.userId === activeUserId) ?? HOUSE_ADMIN,
    [accounts, activeUserId],
  );

  const value = useMemo<AccountContextValue>(
    () => ({
      accounts,
      activeAccount,
      setActiveUserId: (userId: string) => {
        if (accounts.some((a) => a.userId === userId)) {
          setActiveUserIdState(userId);
        }
      },
      addAccount: (account: SessionAccount, makeActive = true) => {
        setAccounts((prev) => {
          const next = prev.filter((a) => a.userId !== account.userId);
          return [...next, account];
        });
        if (makeActive) {
          setActiveUserIdState(account.userId);
        }
      },
      removeAccount: (userId: string) => {
        if (userId === HOUSE_ADMIN.userId) return;
        setAccounts((prev) => prev.filter((a) => a.userId !== userId));
        setActiveUserIdState((curr) => (curr === userId ? HOUSE_ADMIN.userId : curr));
      },
    }),
    [accounts, activeAccount],
  );

  return <AccountContext.Provider value={value}>{children}</AccountContext.Provider>;
}

export function useAccount(): AccountContextValue {
  const ctx = useContext(AccountContext);
  if (!ctx) throw new Error('useAccount must be used inside AccountProvider');
  return ctx;
}
