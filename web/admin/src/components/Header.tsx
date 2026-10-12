import type { ChangeEvent } from "react";

interface HeaderProps {
  activePage: "upload" | "watch";
  token: string;
  onNavigate: (page: "upload" | "watch") => void;
  onTokenChange: (token: string) => void;
}

export function Header({
  activePage,
  token,
  onNavigate,
  onTokenChange,
}: HeaderProps) {
  function handleTokenChange(event: ChangeEvent<HTMLInputElement>) {
    onTokenChange(event.target.value);
  }

  return (
    <header className="app-header">
      <a
        className="brand"
        href="#/upload"
        onClick={() => onNavigate("upload")}
        aria-label="Velure Console"
      >
        <span className="brand-mark" aria-hidden="true">V</span>
        <span>
          <strong>Velure</strong>
          <small>Media console</small>
        </span>
      </a>

      <nav className="main-nav" aria-label="Основная навигация">
        <a
          className={activePage === "upload" ? "active" : ""}
          href="#/upload"
          onClick={() => onNavigate("upload")}
        >
          Загрузка
        </a>
        <a
          className={activePage === "watch" ? "active" : ""}
          href="#/watch"
          onClick={() => onNavigate("watch")}
        >
          Просмотр
        </a>
      </nav>

      <label className="token-field">
        <span className={token ? "token-dot connected" : "token-dot"} />
        <span className="sr-only">JWT access token</span>
        <input
          type="password"
          value={token}
          onChange={handleTokenChange}
          placeholder="Access token"
          autoComplete="off"
          spellCheck={false}
        />
      </label>
    </header>
  );
}
