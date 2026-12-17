import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { api, getRefreshToken, onSessionExpired, setSession } from "./api";
import type { AuthResponse, User } from "./types";

type AuthContextValue = {
  user: User | null;
  ready: boolean;
  login: (tenant: string, email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
};
const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);
  useEffect(() => {
    let active = true;
    onSessionExpired(() => {
      setSession(null);
      setUser(null);
    });
    if (getRefreshToken())
      api
        .me()
        .then((profile) => {
          if (active) setUser(profile);
        })
        .catch(() => {
          if (active) {
            setSession(null);
            setUser(null);
          }
        })
        .finally(() => {
          if (active) setReady(true);
        });
    else setReady(true);
    return () => {
      active = false;
      onSessionExpired(() => undefined);
    };
  }, []);

  async function login(tenant: string, email: string, password: string) {
    const auth: AuthResponse = await api.login(tenant, email, password);
    setSession(auth);
    setUser(auth.user);
  }
  async function logout() {
    try {
      await api.logout();
    } finally {
      setSession(null);
      setUser(null);
    }
  }
  const value = useMemo(() => ({ user, ready, login, logout }), [user, ready]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}
