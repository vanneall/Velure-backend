import { useEffect, useRef, useState, type CSSProperties, type FormEvent, type MouseEvent } from "react";
import { Heart, List, Search, UserRound, X } from "lucide-react";
import type { UserProfile } from "../lib/types";

export type AppPage = "home" | "search" | "watch-later" | "watch-history" | "upload" | "genres" | "actors" | "profile" | "manage" | "manage-videos" | "manage-genres" | "manage-actors" | "settings";

interface HeaderProps {
  activePage: AppPage;
  profile: UserProfile;
  searchQuery: string;
  onNavigate: (page: AppPage) => void;
  onSearch: (query: string) => void;
}

const sections: { page: AppPage; label: string }[] = [
  { page: "home", label: "Главная" },
  { page: "actors", label: "Актёры" },
  { page: "watch-later", label: "Смотреть позже" },
  { page: "profile", label: "Профиль" },
  { page: "settings", label: "Настройки" },
];

interface PanelGeometry {
  left: number;
  top: number;
  width: number;
  originX: number;
  originY: number;
  originWidth: number;
  originHeight: number;
}

export function Header({ activePage, profile, searchQuery, onNavigate, onSearch }: HeaderProps) {
  const [menuPhase, setMenuPhase] = useState<"closed" | "open" | "closing">("closed");
  const [menuGeometry, setMenuGeometry] = useState<PanelGeometry | null>(null);
  const [searchPhase, setSearchPhase] = useState<"closed" | "open" | "closing">("closed");
  const [searchGeometry, setSearchGeometry] = useState<PanelGeometry | null>(null);
  const [query, setQuery] = useState("");
  const [failedAvatarUrl, setFailedAvatarUrl] = useState<string | null>(null);
  const headerRef = useRef<HTMLElement>(null);
  const navBarRef = useRef<HTMLDivElement>(null);
  const menuTriggerRef = useRef<HTMLButtonElement>(null);
  const searchTriggerRef = useRef<HTMLButtonElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const previousSearchPhase = useRef(searchPhase);
  const previousMenuPhase = useRef(menuPhase);
  const displayName = profile.firstName || profile.email.split("@")[0];

  useEffect(() => {
    setQuery(activePage === "search" ? searchQuery : "");
    setMenuPhase((phase) => phase === "open" ? "closing" : phase);
    setSearchPhase((phase) => phase === "open" ? "closing" : phase);
  }, [activePage, searchQuery]);

  useEffect(() => {
    if (menuPhase !== "open" && searchPhase !== "open") return;
    function handlePointerDown(event: PointerEvent) {
      if (!headerRef.current?.contains(event.target as Node)) {
        setMenuPhase((phase) => phase === "open" ? "closing" : phase);
        setSearchPhase((phase) => phase === "open" ? "closing" : phase);
      }
    }
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setMenuPhase((phase) => phase === "open" ? "closing" : phase);
        setSearchPhase((phase) => phase === "open" ? "closing" : phase);
      }
    }
    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [menuPhase, searchPhase]);

  useEffect(() => {
    if (menuPhase !== "closing") return;
    const timeout = window.setTimeout(() => setMenuPhase("closed"), 560);
    return () => window.clearTimeout(timeout);
  }, [menuPhase]);

  useEffect(() => {
    if (searchPhase !== "closing") return;
    const timeout = window.setTimeout(() => setSearchPhase("closed"), 560);
    return () => window.clearTimeout(timeout);
  }, [searchPhase]);

  useEffect(() => {
    if (searchPhase === "closed") return;
    window.addEventListener("resize", measureSearch);
    return () => window.removeEventListener("resize", measureSearch);
  }, [searchPhase]);

  useEffect(() => {
    if (menuPhase === "closed") return;
    window.addEventListener("resize", measureMenu);
    return () => window.removeEventListener("resize", measureMenu);
  }, [menuPhase]);

  useEffect(() => {
    if (searchPhase !== "closed" || menuPhase !== "closed") {
      const previousOverflow = document.body.style.overflow;
      document.body.style.overflow = "hidden";
      return () => { document.body.style.overflow = previousOverflow; };
    }
  }, [searchPhase, menuPhase]);

  useEffect(() => {
    if (searchPhase === "closed" && previousSearchPhase.current !== "closed") searchTriggerRef.current?.focus();
    previousSearchPhase.current = searchPhase;
  }, [searchPhase]);

  useEffect(() => {
    if (menuPhase === "closed" && previousMenuPhase.current !== "closed") menuTriggerRef.current?.focus();
    previousMenuPhase.current = menuPhase;
  }, [menuPhase]);

  function togglePanel(panel: "menu" | "search") {
    if (panel === "menu") {
      if (menuPhase !== "open") measureMenu();
      setMenuPhase((phase) => phase === "open" ? "closing" : "open");
      setSearchPhase((phase) => phase === "open" ? "closing" : phase);
      return;
    }
    setMenuPhase((phase) => phase === "open" ? "closing" : phase);
    if (searchPhase !== "open") measureSearch();
    setSearchPhase((phase) => phase === "open" ? "closing" : "open");
    if (searchPhase !== "open") {
      window.requestAnimationFrame(() => searchInputRef.current?.focus());
    }
  }

  function measureSearch() {
    const geometry = measurePanel();
    if (geometry) setSearchGeometry(geometry);
  }

  function measureMenu() {
    const geometry = measurePanel();
    if (geometry) setMenuGeometry(geometry);
  }

  function measurePanel(): PanelGeometry | null {
    const navBar = navBarRef.current;
    if (!navBar) return null;
    const bounds = navBar.getBoundingClientRect();
    const centerX = bounds.left + bounds.width / 2;
    const centerY = bounds.top + bounds.height / 2;
    const width = Math.min(window.innerWidth - 32, Math.max(760, bounds.width + 128));
    const left = Math.max(16, Math.min(centerX - width / 2, window.innerWidth - width - 16));
    const top = Math.max(8, centerY - 32);
    return {
      left,
      top,
      width,
      originX: centerX - left - 1,
      originY: centerY - top - 1,
      originWidth: 2,
      originHeight: 2,
    };
  }

  function navigateTo(event: MouseEvent<HTMLAnchorElement>, page: AppPage) {
    event.preventDefault();
    setMenuPhase((phase) => phase === "open" ? "closing" : phase);
    setSearchPhase((phase) => phase === "open" ? "closing" : phase);
    onNavigate(page);
  }

  function submitSearch(event: FormEvent) {
    event.preventDefault();
    setSearchPhase("closing");
    onSearch(query.trim());
  }

  return (
    <header ref={headerRef} className={`app-header velure-header ${searchPhase !== "closed" || menuPhase !== "closed" ? "panel-is-open" : ""}`}>
      <div ref={navBarRef} className="velure-nav-bar">
        <a className="velure-nav-brand" href="#/home" onClick={(event) => navigateTo(event, "home")} aria-label="Velure — главная">
          Velure
        </a>

        <div className="velure-nav-action-wrap">
          <button
            ref={menuTriggerRef}
            className={`velure-nav-icon ${menuPhase === "open" ? "active" : ""}`}
            type="button"
            onClick={() => togglePanel("menu")}
            aria-label="Разделы"
            aria-expanded={menuPhase === "open"}
            aria-controls="velure-sections-dialog"
          >
            {menuPhase === "open" ? <X aria-hidden="true" /> : <List aria-hidden="true" />}
          </button>
        </div>

        <a
          className={`velure-nav-icon velure-favorites ${activePage === "watch-later" ? "active" : ""}`}
          href="#/watch-later"
          onClick={(event) => navigateTo(event, "watch-later")}
          aria-label="Смотреть позже"
          title="Смотреть позже"
        >
          <Heart aria-hidden="true" />
        </a>

        <div className="velure-nav-action-wrap velure-search-wrap">
          <button
            ref={searchTriggerRef}
            className={`velure-search-trigger ${searchPhase === "open" ? "active" : ""}`}
            type="button"
            onClick={() => togglePanel("search")}
            aria-label="Открыть поиск"
            aria-expanded={searchPhase === "open"}
            aria-controls="velure-search-dialog"
          >
            <Search aria-hidden="true" />
          </button>
        </div>
      </div>

      <a
        className={`velure-profile-button ${activePage === "profile" ? "active" : ""}`}
        href="#/profile"
        onClick={(event) => navigateTo(event, "profile")}
        aria-label={`Профиль — ${displayName}`}
        title="Профиль"
      >
        {profile.avatarUrl && failedAvatarUrl !== profile.avatarUrl
          ? <img src={profile.avatarUrl} alt="" onError={() => setFailedAvatarUrl(profile.avatarUrl ?? null)} />
          : <UserRound aria-hidden="true" />}
      </a>
      {menuPhase !== "closed" && menuGeometry && (
        <div
          className={`velure-sections-overlay ${menuPhase === "closing" ? "is-closing" : ""}`}
          role="presentation"
          onPointerDown={(event) => {
            if (event.target === event.currentTarget) setMenuPhase("closing");
          }}
          onAnimationEnd={(event) => {
            if (event.target === event.currentTarget && menuPhase === "closing") setMenuPhase("closed");
          }}
        >
          <section
            id="velure-sections-dialog"
            className="velure-sections-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Разделы сайта"
            style={{
              left: menuGeometry.left,
              top: menuGeometry.top,
              width: menuGeometry.width,
              "--search-origin-x": `${menuGeometry.originX}px`,
              "--search-origin-y": `${menuGeometry.originY}px`,
              "--search-origin-width": `${menuGeometry.originWidth}px`,
              "--search-origin-height": `${menuGeometry.originHeight}px`,
            } as CSSProperties}
          >
            <div className="velure-sections-dialog-head">
              <List aria-hidden="true" size={25} />
              <strong>Разделы</strong>
              <button type="button" onClick={() => setMenuPhase("closing")} aria-label="Закрыть разделы"><X aria-hidden="true" size={20} /></button>
            </div>
            <nav className="velure-sections-dialog-body" aria-label="Разделы сайта">
              {sections.map(({ page, label }) => (
                <a
                  key={page}
                  href={`#/${page}`}
                  className={activePage === page ? "active" : ""}
                  aria-current={activePage === page ? "page" : undefined}
                  onClick={(event) => navigateTo(event, page)}
                >
                  {label}
                </a>
              ))}
            </nav>
          </section>
        </div>
      )}
      {searchPhase !== "closed" && searchGeometry && (
        <div
          className={`velure-search-overlay ${searchPhase === "closing" ? "is-closing" : ""}`}
          role="presentation"
          onPointerDown={(event) => {
            if (event.target === event.currentTarget) setSearchPhase("closing");
          }}
          onAnimationEnd={(event) => {
            if (event.target === event.currentTarget && searchPhase === "closing") setSearchPhase("closed");
          }}
        >
          <section
            id="velure-search-dialog"
            className="velure-search-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Поиск по медиатеке"
            style={{
              left: searchGeometry.left,
              top: searchGeometry.top,
              width: searchGeometry.width,
              "--search-origin-x": `${searchGeometry.originX}px`,
              "--search-origin-y": `${searchGeometry.originY}px`,
              "--search-origin-width": `${searchGeometry.originWidth}px`,
              "--search-origin-height": `${searchGeometry.originHeight}px`,
            } as CSSProperties}
          >
            <form className="velure-search-dialog-form" role="search" onSubmit={submitSearch}>
              <Search aria-hidden="true" size={25} />
              <input
                ref={searchInputRef}
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Найти фильм, актёра или жанр"
                aria-label="Поисковый запрос"
                maxLength={255}
              />
              <button className="velure-search-submit" type="submit" aria-label="Найти"><Search aria-hidden="true" size={20} /></button>
              <button className="velure-search-close" type="button" onClick={() => setSearchPhase("closing")} aria-label="Закрыть поиск"><X aria-hidden="true" size={20} /></button>
            </form>
            <div className="velure-search-dialog-body">
              <h2>{query.trim() ? "Поиск" : "Что найти?"}</h2>
              <p>{query.trim() ? `Нажмите Enter, чтобы найти «${query.trim()}»` : "Ищите фильмы, актёров и жанры в вашей медиатеке."}</p>
            </div>
          </section>
        </div>
      )}
    </header>
  );
}
