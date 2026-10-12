import { useState } from "react";
import { logout } from "../lib/api";
import type { AuthSession } from "../lib/types";

interface ProfilePageProps {
  session: AuthSession;
  onLoggedOut: () => void;
}

export function ProfilePage({ session, onLoggedOut }: ProfilePageProps) {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const displayName = [session.profile.firstName, session.profile.lastName]
    .filter(Boolean)
    .join(" ") || "Администратор";

  async function handleLogout() {
    setLoading(true);
    setError("");
    try {
      await logout();
      onLoggedOut();
    } catch (logoutError) {
      onLoggedOut();
      setError(logoutError instanceof Error ? logoutError.message : "Не удалось завершить сессию");
    }
  }

  return (
    <main className="page-shell profile-page">
      <section className="page-heading profile-heading">
        <div>
          <span className="eyebrow">Account</span>
          <h1>Профиль</h1>
        </div>
        <p>Управление текущей сессией административной панели.</p>
      </section>

      <section className="profile-card">
        <div className="profile-monogram" aria-hidden="true">{initials(displayName)}</div>
        <div className="profile-identity">
          <span className="panel-label">Активный пользователь</span>
          <h2>{displayName}</h2>
          <p>{session.profile.email}</p>
        </div>
        <div className="profile-session">
          <span className="status-pill ready">Сессия активна</span>
          <p>Access token обновляется автоматически при истечении срока действия.</p>
        </div>
        <div className="profile-action">
          {error && <div className="alert error">{error}</div>}
          <button className="button button-danger" type="button" onClick={handleLogout} disabled={loading}>
            {loading ? "Выходим…" : "Выйти из аккаунта"}
          </button>
        </div>
      </section>
    </main>
  );
}

function initials(name: string): string {
  return name.split(" ").map((part) => part[0]).join("").slice(0, 2).toUpperCase();
}
