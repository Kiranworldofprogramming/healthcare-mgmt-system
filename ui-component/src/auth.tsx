import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { api, setSignedOutHandler, setToken } from "./api";
import type { User } from "./types";

// Kept for this browser tab only, so a refresh stays signed in and closing the tab signs out.
const KEY = "hospital-user";
const ONE_DAY = 24 * 60 * 60 * 1000;

function remembered(): User | null {
  try {
    const user: User | null = JSON.parse(sessionStorage.getItem(KEY) ?? "null");
    return user && user.expiresAt > Date.now() ? user : null;
  } catch {
    return null;
  }
}

function remember(user: User | null) {
  setToken(user?.token ?? null);
  try {
    if (user) sessionStorage.setItem(KEY, JSON.stringify(user));
    else sessionStorage.removeItem(KEY);
  } catch {
    // Storage is unavailable, so a refresh will ask for the password again.
  }
}

/** Reads the expiry from the token. */
function expiryOf(token: string) {
  try {
    const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return Number(JSON.parse(atob(payload)).exp) * 1000 || Date.now() + ONE_DAY;
  } catch {
    return Date.now() + ONE_DAY;
  }
}

/** The account works, but there is nothing for it to open. */
class NoAccessError extends Error {}

/** Adds the doctor or patient record that belongs to a login. The two share an email. */
async function withProfile(session: {
  username: string;
  email: string;
  token: string;
  expiresAt: number;
  role: string | undefined;
}): Promise<User> {
  const { username, email, token, expiresAt, role } = session;
  const base = { username, email, token, expiresAt };
  if (role === "ROLE_ADMIN") return { ...base, role, profile: null };
  if (role === "ROLE_DOCTOR") {
    const profile = await api.doctorByEmail(email);
    if (profile && profile.status !== "DISABLED") return { ...base, role, profile };
  }
  if (role === "ROLE_PATIENT") {
    const profile = await api.patientByEmail(email);
    if (profile) return { ...base, role, profile };
  }
  throw new NoAccessError(`No active record was found for ${email}. Ask the front desk for help.`);
}

interface Auth {
  user: User | null;
  /** False until a remembered login has been checked. */
  ready: boolean;
  error: string | null;
  signIn: (username: string, password: string) => Promise<void>;
  setUser: (user: User | null) => void;
  retry: () => void;
}

const AuthContext = createContext<Auth | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState(remembered);
  const [ready, setReady] = useState(user === null);
  const [error, setError] = useState<string | null>(null);

  const setUser = useCallback((next: User | null) => {
    remember(next);
    setUserState(next);
  }, []);

  const signIn = useCallback(
    async (username: string, password: string) => {
      const account = await api.signIn(username, password);
      setToken(account.token);
      try {
        setUser(
          await withProfile({
            ...account,
            role: account.roles[0],
            expiresAt: expiryOf(account.token),
          }),
        );
      } catch (e) {
        setToken(null);
        throw e;
      }
    },
    [setUser],
  );

  const check = useCallback(async () => {
    const saved = remembered();
    if (!saved) return;
    setError(null);
    setToken(saved.token);
    try {
      setUser(await withProfile(saved));
      setReady(true);
    } catch (e) {
      if (e instanceof NoAccessError) {
        setUser(null);
        setReady(true);
      } else {
        setError(e instanceof Error ? e.message : "Something went wrong.");
      }
    }
  }, [setUser]);

  useEffect(() => {
    setSignedOutHandler(() => {
      setUser(null);
      setReady(true);
    });
    void check();
  }, [check, setUser]);

  // Sign out when the token expires, even if the page has been left open.
  const expiresAt = user?.expiresAt;
  useEffect(() => {
    if (!expiresAt) return;
    const timer = window.setTimeout(
      () => setUser(null),
      Math.min(Math.max(expiresAt - Date.now(), 0), 2 ** 31 - 1),
    );
    return () => window.clearTimeout(timer);
  }, [expiresAt, setUser]);

  return (
    <AuthContext value={{ user, ready, error, signIn, setUser, retry: check }}>
      {children}
    </AuthContext>
  );
}

export function useAuth() {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error("useAuth must be used inside AuthProvider");
  return auth;
}

/** For pages that only render when someone is signed in. */
export function useUser(): User {
  const { user } = useAuth();
  if (!user) throw new Error("No one is signed in");
  return user;
}
