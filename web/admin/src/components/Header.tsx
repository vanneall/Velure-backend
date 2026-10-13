import type { UserProfile } from "../lib/types";

export type AppPage = "videos" | "watch-later" | "watch-history" | "upload" | "genres" | "actors" | "watch" | "profile";

interface HeaderProps {
  activePage: AppPage;
  profile: UserProfile;
  onNavigate: (page: AppPage) => void;
}

export function Header({ activePage, profile, onNavigate }: HeaderProps) {
  const displayName = profile.firstName || profile.email.split("@")[0];

  return (
    <header className="app-header">
      <a
        className="brand"
        href="#/videos"
        onClick={() => onNavigate("videos")}
        aria-label="Velure Console"
      >
        <span className="brand-mark" aria-hidden="true">V</span>
        <span>
          <strong>Velure</strong>
          <small>Media console</small>
        </span>
      </a>

      <nav className="main-nav" aria-label="Основная навигация">
        <NavLink page="videos" label="Видеотека" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="watch-later" label="Смотреть позже" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="watch-history" label="История" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="upload" label="Загрузка" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="genres" label="Жанры" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="actors" label="Актёры" activePage={activePage} onNavigate={onNavigate} />
        <NavLink page="watch" label="Просмотр" activePage={activePage} onNavigate={onNavigate} />
      </nav>

      <a className="profile-link" href="#/profile" onClick={() => onNavigate("profile")}>
        <span>
          <strong>{displayName}</strong>
          <small>{profile.email}</small>
        </span>
        <span className="profile-avatar" aria-hidden="true">
          {profile.avatarUrl
            ? <img src={profile.avatarUrl} alt="" />
            : displayName[0]?.toUpperCase() ?? "V"}
        </span>
      </a>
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
      className={activePage === page ? "active" : ""}
      href={`#/${page}`}
      onClick={() => onNavigate(page)}
    >
      {label}
    </a>
  );
}
