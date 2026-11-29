import { useState, type FormEvent } from "react";
import { SunMoon } from "lucide-react";
import { createAuthSession, saveAuthSession } from "../lib/auth";
import { login, register } from "../lib/api";
import type { AuthSession } from "../lib/types";

interface AuthPageProps {
  mode: "login" | "register";
  themeMode: "system" | "light" | "dark";
  onThemeModeChange: (mode: "system" | "light" | "dark") => void;
  onAuthenticated: (session: AuthSession) => void;
  onNavigate: (mode: "login" | "register") => void;
}

export function AuthPage({ mode, themeMode, onThemeModeChange, onAuthenticated, onNavigate }: AuthPageProps) {
  const [firstName, setFirstName] = useState("");
  const [lastName, setLastName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [passwordConfirmation, setPasswordConfirmation] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError("");

    if (mode === "register" && password !== passwordConfirmation) {
      setError("Пароли не совпадают.");
      return;
    }

    setLoading(true);
    try {
      const tokens = mode === "login"
        ? await login(email.trim(), password)
        : await register({
          firstName: firstName.trim(),
          lastName: lastName.trim(),
          email: email.trim(),
          password,
          passwordConfirmation,
        });
      const session = createAuthSession(tokens, {
        email: email.trim(),
        ...(mode === "register"
          ? { firstName: firstName.trim(), lastName: lastName.trim() }
          : {}),
      });
      saveAuthSession(session);
      onAuthenticated(session);
    } catch (submitError) {
      setError(
        submitError instanceof Error
          ? submitError.message
          : "Не удалось выполнить запрос",
      );
    } finally {
      setLoading(false);
    }
  }

  const isRegister = mode === "register";

  return (
    <main className="auth-page">
      <label className="theme-picker auth-theme-picker" title="Тема оформления">
        <SunMoon aria-hidden="true" size={18} />
        <select
          value={themeMode}
          onChange={(event) => onThemeModeChange(event.target.value as "system" | "light" | "dark")}
          aria-label="Тема оформления"
        >
          <option value="system">Системная</option>
          <option value="light">Светлая</option>
          <option value="dark">Тёмная</option>
        </select>
      </label>
      <section className="auth-visual">
        <a className="brand auth-brand" href="#/login" aria-label="Velure">
          <span className="brand-mark" aria-hidden="true">V</span>
          <span>
            <strong>Velure</strong>
            <small>Ваша медиатека</small>
          </span>
        </a>
        <div className="auth-statement">
          <span className="eyebrow">Фильмы всегда рядом</span>
          <h1>Ваши истории начинаются здесь.</h1>
          <p>Открывайте новое, продолжайте просмотр и собирайте свою коллекцию.</p>
        </div>
        <div className="auth-signal" aria-hidden="true">
          <span>01</span><span>02</span><span>03</span>
        </div>
      </section>

      <section className="auth-form-panel">
        <div className="auth-form-wrap">
          <span className="panel-label">{isRegister ? "Новый аккаунт" : "Авторизация"}</span>
          <h2>{isRegister ? "Регистрация" : "С возвращением"}</h2>
          <p>
            {isRegister
              ? "Создайте учётную запись, чтобы сохранять фильмы и историю просмотра."
              : "Войдите, чтобы продолжить работу с медиатекой."}
          </p>

          <form className="auth-form" onSubmit={submit}>
            {isRegister && (
              <div className="form-row">
                <label>
                  <span>Имя</span>
                  <input
                    value={firstName}
                    onChange={(event) => setFirstName(event.target.value)}
                    autoComplete="given-name"
                    required
                  />
                </label>
                <label>
                  <span>Фамилия</span>
                  <input
                    value={lastName}
                    onChange={(event) => setLastName(event.target.value)}
                    autoComplete="family-name"
                    required
                  />
                </label>
              </div>
            )}

            <label>
              <span>Email</span>
              <input
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                autoComplete="email"
                placeholder="admin@velure.local"
                required
              />
            </label>
            <label>
              <span>Пароль</span>
              <input
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                autoComplete={isRegister ? "new-password" : "current-password"}
                minLength={isRegister ? 8 : 1}
                required
              />
            </label>
            {isRegister && (
              <label>
                <span>Повторите пароль</span>
                <input
                  type="password"
                  value={passwordConfirmation}
                  onChange={(event) => setPasswordConfirmation(event.target.value)}
                  autoComplete="new-password"
                  required
                />
              </label>
            )}

            {error && <div className="alert error">{error}</div>}

            <button className="button button-primary auth-submit" disabled={loading}>
              {loading
                ? "Подождите…"
                : isRegister ? "Создать аккаунт" : "Войти"}
            </button>
          </form>

          <button
            className="auth-switch"
            type="button"
            onClick={() => onNavigate(isRegister ? "login" : "register")}
          >
            {isRegister
              ? "Уже зарегистрированы? Войти"
              : "Нет аккаунта? Зарегистрироваться"}
          </button>
        </div>
      </section>
    </main>
  );
}
