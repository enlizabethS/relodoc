"use client";
import { useI18n } from "@/lib/i18n/provider";
import {
  createContext,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { authRequest, sessionRequest } from "@/lib/api/http-client";
import { ApiError } from "@/lib/api/api-error";
import type {
  CurrentUserResponse,
  LoginRequest,
  RegisterRequest,
  SessionResponse,
  UserRole,
} from "@/types/auth";
export interface AuthValue {
  user: CurrentUserResponse | null;
  status: "loading" | "authenticated" | "anonymous" | "error";
  error: string | null;
  demo: (role: UserRole) => Promise<void>;
  login: (body: LoginRequest) => Promise<void>;
  register: (body: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshSession: () => Promise<CurrentUserResponse | null>;
}
export const AuthContext = createContext<AuthValue | null>(null);
export function AuthProvider({ children }: { children: ReactNode }) {
  const query = useQueryClient();
  const [state, setState] = useState<
    Pick<AuthValue, "user" | "status" | "error">
  >({ user: null, status: "loading", error: null });
  const channel = useRef<BroadcastChannel | null>(null);
  const epoch = useRef(0);
  const refreshSession = useCallback(async () => {
    const current = epoch.current;
    try {
      const { user } = await sessionRequest<SessionResponse>();
      if (current !== epoch.current) return null;
      setState({ user, status: "authenticated", error: null });
      return user;
    } catch (error) {
      if (current !== epoch.current) return null;
      if (error instanceof ApiError && error.status === 401) {
        setState({ user: null, status: "anonymous", error: null });
        return null;
      }
      setState({
        user: null,
        status: "error",
        error: "Session could not be loaded.",
      });
      return null;
    }
  }, []);
  useEffect(() => {
    let mounted = true;
    queueMicrotask(() => {
      if (mounted) void refreshSession();
    });
    const expired = () => {
      epoch.current++;
      setState({ user: null, status: "anonymous", error: null });
      query.clear();
    };
    window.addEventListener("relodoc:unauthorized", expired);
    if (typeof BroadcastChannel !== "undefined") {
      const bus = new BroadcastChannel("relodoc-session");
      channel.current = bus;
      bus.onmessage = (event) => {
        if (event.data === "signed-out") expired();
        else if (event.data === "session-changed") {
          epoch.current++;
          query.clear();
          void refreshSession();
        }
      };
    }
    return () => {
      mounted = false;
      window.removeEventListener("relodoc:unauthorized", expired);
      channel.current?.close();
      channel.current = null;
    };
  }, [refreshSession, query]);
  const login = useCallback(
    async (body: LoginRequest) => {
      epoch.current++;
      const { user } = await authRequest<SessionResponse>("login", {
        json: body,
      });
      query.clear();
      setState({ user, status: "authenticated", error: null });
      channel.current?.postMessage("session-changed");
    },
    [query],
  );
  const register = useCallback(
    async (body: RegisterRequest) => {
      epoch.current++;
      const { user } = await authRequest<SessionResponse>("register", {
        json: body,
      });
      query.clear();
      setState({ user, status: "authenticated", error: null });
      channel.current?.postMessage("session-changed");
    },
    [query],
  );
  const logout = useCallback(async () => {
    epoch.current++;
    await authRequest<void>("logout");
    query.clear();
    setState({ user: null, status: "anonymous", error: null });
    channel.current?.postMessage("signed-out");
  }, [query]);
  const demo = useCallback(
    async (role: UserRole) => {
      epoch.current++;
      const { user } = await authRequest<SessionResponse>("demo", {
        json: { role },
      });
      query.clear();
      setState({ user, status: "authenticated", error: null });
      channel.current?.postMessage("session-changed");
    },
    [query],
  );
  const value = useMemo<AuthValue>(
    () => ({ ...state, login, register, logout, refreshSession, demo }),
    [state, login, register, logout, refreshSession, demo],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
export function RequireAuth({
  children,
  role,
}: {
  children: ReactNode;
  role?: UserRole;
}) {
  return (
    <AuthContext.Consumer>
      {(auth) => (
        <Guard auth={auth} role={role}>
          {children}
        </Guard>
      )}
    </AuthContext.Consumer>
  );
}
function Guard({
  auth,
  role,
  children,
}: {
  auth: AuthValue | null;
  role: UserRole | undefined;
  children: ReactNode;
}) {
  const { t } = useI18n();
  const router = useRouter();
  useEffect(() => {
    if (auth?.status === "anonymous") {
      const url = new URL("/login", location.origin);
      url.searchParams.set("next", location.pathname + location.search);
      router.replace(url.pathname + url.search);
    } else if (
      auth?.status === "authenticated" &&
      role === "ADMIN" &&
      auth.user?.role !== "ADMIN"
    ) {
      router.replace("/dashboard");
    }
  }, [auth?.status, auth?.user?.role, role, router]);
  if (!auth || auth.status === "loading" || auth.status === "anonymous")
    return <p role="status">{t("Checking your session…")}</p>;
  if (auth.status === "error")
    return (
      <p role="alert">{t(auth.error ?? "Session could not be loaded.")}</p>
    );
  if (role === "ADMIN" && auth.user?.role !== "ADMIN")
    return <p role="alert">{t("You do not have access to this page.")}</p>;
  return children;
}
