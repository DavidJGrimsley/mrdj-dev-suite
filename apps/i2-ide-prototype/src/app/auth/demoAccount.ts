// Local demo accounts for the static prototype. The password is never written to storage.

export const DEMO_ACCOUNTS_KEY = "i2.demo.accounts.v1";

export interface DemoAccountRecord {
  signedIn: true;
}

export function normalizeDemoEmail(email: string): string {
  return email.trim().toLowerCase();
}

/** Says which field is empty. A non-empty email and password is always accepted. */
export function demoSignInError(email: string, password: string): string | null {
  const missingEmail = normalizeDemoEmail(email) === "";
  const missingPassword = password.trim() === "";
  if (missingEmail && missingPassword) return "Enter an email and a password.";
  if (missingEmail) return "Enter an email.";
  if (missingPassword) return "Enter a password.";
  return null;
}

export function readDemoAccounts(storage: Pick<Storage, "getItem">): Record<string, DemoAccountRecord> {
  try {
    const raw = storage.getItem(DEMO_ACCOUNTS_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw) as unknown;
    if (!parsed || typeof parsed !== "object") return {};
    return parsed as Record<string, DemoAccountRecord>;
  } catch {
    return {};
  }
}

export function hasDemoAccount(email: string, storage: Pick<Storage, "getItem">): boolean {
  const key = normalizeDemoEmail(email);
  if (!key) return false;
  return readDemoAccounts(storage)[key]?.signedIn === true;
}

/** Records the email only. Callers must not pass the password into storage. */
export function rememberDemoAccount(email: string, storage: Pick<Storage, "getItem" | "setItem">): void {
  const key = normalizeDemoEmail(email);
  if (!key) return;
  const all = readDemoAccounts(storage);
  all[key] = { signedIn: true };
  storage.setItem(DEMO_ACCOUNTS_KEY, JSON.stringify(all));
}
