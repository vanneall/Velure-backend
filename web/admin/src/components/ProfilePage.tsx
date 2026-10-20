import { useEffect, useState, type FormEvent } from "react";
import { logout, updateProfile } from "../lib/api";
import type { AuthSession, UserProfile } from "../lib/types";
import type { AppPage } from "./Header";

interface ProfilePageProps {
  session: AuthSession;
  onProfileUpdated: (profile: UserProfile) => void;
  onLoggedOut: () => void;
  onNavigate: (page: AppPage) => void;
}

export function ProfilePage({ session, onProfileUpdated, onLoggedOut, onNavigate }: ProfilePageProps) {
  const [firstName, setFirstName] = useState(session.profile.firstName ?? "");
  const [lastName, setLastName] = useState(session.profile.lastName ?? "");
  const [email, setEmail] = useState(session.profile.email);
  const [avatarUrl, setAvatarUrl] = useState(session.profile.avatarUrl ?? "");
  const [saving, setSaving] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    setFirstName(session.profile.firstName ?? "");
    setLastName(session.profile.lastName ?? "");
    setEmail(session.profile.email);
    setAvatarUrl(session.profile.avatarUrl ?? "");
  }, [session.profile]);

  const displayName = [firstName, lastName].filter(Boolean).join(" ") || "Пользователь";

  async function save(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError("");
    setSuccess("");

    try {
      const profile = await updateProfile({
        firstName,
        lastName,
        email,
        avatarUrl: avatarUrl.trim() || null,
      });
      onProfileUpdated(profile);
      setSuccess("Профиль сохранён.");
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Не удалось сохранить профиль");
    } finally {
      setSaving(false);
    }
  }

  async function handleLogout() {
    setLoggingOut(true);
    setError("");
    try {
      await logout();
    } catch {
      // The local session must still be cleared when the server is unavailable.
    } finally {
      onLoggedOut();
    }
  }

  return (
    <main className="page-shell profile-page">
      <section className="page-heading profile-heading">
        <div>
          <span className="eyebrow">Ваше пространство</span>
          <h1>Профиль</h1>
        </div>
        <p>Ваши данные, сохранённые фильмы и настройки просмотра.</p>
      </section>

      <nav className="profile-shortcuts" aria-label="Разделы профиля">
        <button type="button" onClick={() => onNavigate("watch-later")}><span>◌</span><strong>Смотреть позже</strong><small>Список сохранённых фильмов</small></button>
        <button type="button" onClick={() => onNavigate("watch-history")}><span>◷</span><strong>История</strong><small>Продолжить с нужного места</small></button>
        <button type="button" onClick={() => onNavigate("settings")}><span>◐</span><strong>Настройки</strong><small>Оформление и плеер</small></button>
      </nav>

      <section className="profile-card profile-editor-card">
        <div className="profile-avatar-large" aria-label={`Аватар пользователя ${displayName}`}>
          {avatarUrl ? (
            <img src={avatarUrl} alt="" />
          ) : (
            <span aria-hidden="true">{initials(displayName)}</span>
          )}
        </div>

        <form className="profile-form" onSubmit={save}>
          <div className="profile-identity">
            <span className="panel-label">Данные пользователя</span>
            <h2>{displayName}</h2>
            <p>{session.profile.email}</p>
          </div>

          <div className="form-row">
            <label>
              <span>Имя</span>
              <input
                value={firstName}
                onChange={(event) => setFirstName(event.target.value)}
                maxLength={255}
                required
              />
            </label>
            <label>
              <span>Фамилия</span>
              <input
                value={lastName}
                onChange={(event) => setLastName(event.target.value)}
                maxLength={255}
                required
              />
            </label>
          </div>

          <label>
            <span>Email</span>
            <input
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              maxLength={320}
              required
            />
          </label>

          <label>
            <span>Ссылка на фото профиля</span>
            <input
              type="url"
              value={avatarUrl}
              onChange={(event) => setAvatarUrl(event.target.value)}
              maxLength={2048}
              placeholder="https://example.com/avatar.jpg"
            />
          </label>

          {error && <div className="alert error">{error}</div>}
          {success && <div className="alert success">{success}</div>}

          <div className="profile-form-actions">
            <button className="button button-primary" type="submit" disabled={saving || loggingOut}>
              {saving ? "Сохраняем…" : "Сохранить профиль"}
            </button>
            <button
              className="button button-danger"
              type="button"
              onClick={() => void handleLogout()}
              disabled={saving || loggingOut}
            >
              {loggingOut ? "Выходим…" : "Выйти из аккаунта"}
            </button>
          </div>
        </form>
      </section>
    </main>
  );
}

function initials(name: string): string {
  return name.split(" ").map((part) => part[0]).join("").slice(0, 2).toUpperCase();
}
