import type { AuthSession, TokenResponse, UserProfile } from "./types";

const SESSION_KEY = "velure-auth-session";
const AUTH_CHANGED_EVENT = "velure-auth-changed";

export function getAuthSession(): AuthSession | null {
  const rawSession = localStorage.getItem(SESSION_KEY);
  if (!rawSession) {
    return null;
  }

  try {
    const session = JSON.parse(rawSession) as Partial<AuthSession>;
    if (
      typeof session.accessToken !== "string" ||
      typeof session.refreshToken !== "string" ||
      !session.profile ||
      typeof session.profile.email !== "string"
    ) {
      clearAuthSession();
      return null;
    }

    return session as AuthSession;
  } catch {
    clearAuthSession();
    return null;
  }
}

export function createAuthSession(
  tokens: TokenResponse,
  profile: UserProfile,
): AuthSession {
  return {
    accessToken: tokens.access_token,
    refreshToken: tokens.refresh_token,
    profile,
  };
}

export function saveAuthSession(session: AuthSession): void {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  window.dispatchEvent(new Event(AUTH_CHANGED_EVENT));
}

export function clearAuthSession(): void {
  localStorage.removeItem(SESSION_KEY);
  window.dispatchEvent(new Event(AUTH_CHANGED_EVENT));
}

export function onAuthSessionChanged(listener: () => void): () => void {
  window.addEventListener(AUTH_CHANGED_EVENT, listener);
  window.addEventListener("storage", listener);

  return () => {
    window.removeEventListener(AUTH_CHANGED_EVENT, listener);
    window.removeEventListener("storage", listener);
  };
}
