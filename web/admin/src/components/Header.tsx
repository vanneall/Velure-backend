import { useEffect, useState, type FormEvent, type MouseEvent } from "react";
import type { UserProfile } from "../lib/types";

export type AppPage = "home" | "search" | "watch-later" | "watch-history" | "upload" | "genres" | "actors" | "profile" | "manage" | "manage-videos" | "manage-genres" | "manage-actors" | "settings";

interface HeaderProps {
  activePage: AppPage;
  profile: UserProfile;
  searchQuery: string;
  onNavigate: (page: AppPage) => void;
  onSearch: (query: string) => void;
}

export function Header({ activePage, profile, searchQuery, onNavigate, onSearch }: HeaderProps) {
  const displayName = profile.firstName || profile.email.split("@")[0];
  const [query, setQuery] = useState("");

  useEffect(() => {
    setQuery(activePage === "search" ? searchQuery : "");
  }, [activePage, searchQuery]);

  function search(event: FormEvent) {
    event.preventDefault();
    onSearch(query.trim());
  }

  return (
    <header className="app-header">
      <a className="header-profile" href="#/profile" onClick={(event) => navigate(event, "profile", onNavigate)}>
        <span className="profile-avatar" aria-hidden="true">
          {profile.avatarUrl
            ? <img src={profile.avatarUrl} alt="" />
            : displayName[0]?.toUpperCase() ?? "V"}
        </span>
        <span>
          <strong>{displayName}</strong>
          <small>Профиль</small>
        </span>
      </a>

      <a
        className="brand"
        href="#/home"
        onClick={(event) => navigate(event, "home", onNavigate)}
        aria-label="Velure"
      >
        <span className="brand-mark" aria-hidden="true">V</span>
        <strong>Velure</strong>
      </a>

      <nav className="main-nav" aria-label="Основная навигация">
        <NavLink page="home" label="Главная" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="genres" label="Жанры" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="actors" label="Актёры" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="search" label="Поиск" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="watch-later" label="Моё" activePage={activePage} onNavigate={onNavigate} />
      </nav>

      <div className="header-actions">
        <form className="header-search" role="search" onSubmit={search}>
          <span aria-hidden="true">⌕</span>
          <input type="search" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Фильм, актёр или жанр" aria-label="Поиск фильмов, актёров и жанров" maxLength={255} />
        </form>
        <a className={`header-manage-link ${activePage.startsWith("manage") || activePage === "upload" ? "active" : ""}`} href="#/manage" onClick={(event) => navigate(event, "manage", onNavigate)}>Управление</a>
        <a className="header-settings-link" href="#/settings" onClick={(event) => navigate(event, "settings", onNavigate)} aria-label="Настройки" title="Настройки">⚙</a>
      </div>
    </header>
  );
}

interface NavLinkProps {
  page: AppPage;
  label: string;
  activePage: AppPage;
  onNavigate: (page: AppPage) => void;
}

function NavLink({ page, label, activePage, onNavigate }: NavLinkProps) {
  return (
    <a
      className={activePage === page || (page === "watch-later" && activePage === "watch-history") ? "active" : ""}
      href={`#/${page}`}
      onClick={(event) => navigate(event, page, onNavigate)}
    >
      {label}
    </a>
  );
}

function navigate(event: MouseEvent<HTMLAnchorElement>, page: AppPage, onNavigate: (page: AppPage) => void) {
  event.preventDefault();
  onNavigate(page);
}
