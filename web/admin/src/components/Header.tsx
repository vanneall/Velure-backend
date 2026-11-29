import { memo, useCallback, useEffect, useRef, useState, type CSSProperties, type FormEvent, type MouseEvent } from "react";
import { Heart, List, Search, UserRound, X } from "lucide-react";
import { searchCatalog } from "../lib/api";
import type { SearchItem, UserProfile } from "../lib/types";
import { FilmCover } from "./FilmCover";

export type AppPage = "home" | "search" | "watch-later" | "watch-history" | "upload" | "genres" | "actors" | "profile" | "manage" | "manage-videos" | "manage-genres" | "manage-actors" | "settings";

interface HeaderProps {
  activePage: AppPage;
  profile: UserProfile;
  searchQuery: string;
  onNavigate: (page: AppPage) => void;
  onSearch: (query: string) => void;
  onWatchVideo: (videoId: string) => void;
  onOpenActor: (actorId: string, query: string) => void;
}

const sections: { page: AppPage; label: string }[] = [
  { page: "home", label: "Главная" },
  { page: "actors", label: "Актёры" },
  { page: "watch-later", label: "Смотреть позже" },
  { page: "profile", label: "Профиль" },
];

const settingsSections: { page: AppPage; label: string }[] = [
  { page: "settings", label: "Настройки" },
  { page: "upload", label: "Добавить фильм" },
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

export function Header({ activePage, profile, searchQuery, onNavigate, onSearch, onWatchVideo, onOpenActor }: HeaderProps) {
  const [menuPhase, setMenuPhase] = useState<"closed" | "open" | "closing">("closed");
  const [menuGeometry, setMenuGeometry] = useState<PanelGeometry | null>(null);
  const [searchPhase, setSearchPhase] = useState<"closed" | "open" | "closing">("closed");
  const [searchGeometry, setSearchGeometry] = useState<PanelGeometry | null>(null);
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<SearchItem[]>([]);
  const [searchLoading, setSearchLoading] = useState(false);
  const [searchError, setSearchError] = useState(false);
  const [failedAvatarUrl, setFailedAvatarUrl] = useState<string | null>(null);
  const headerRef = useRef<HTMLElement>(null);
  const navBarRef = useRef<HTMLDivElement>(null);
  const menuTriggerRef = useRef<HTMLButtonElement>(null);
  const searchTriggerRef = useRef<HTMLButtonElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const queryRef = useRef(query);
  queryRef.current = query;
  const previousSearchPhase = useRef(searchPhase);
  const restoreSearchTriggerFocus = useRef(true);
  const previousMenuPhase = useRef(menuPhase);
  const displayName = profile.firstName || profile.email.split("@")[0];

  useEffect(() => {
    const normalized = query.trim();
    setSearchError(false);
    if (searchPhase !== "open" || !normalized) {
      setResults([]);
      setSearchLoading(false);
      return;
    }
    let cancelled = false;
    setSearchLoading(true);
    const timer = window.setTimeout(() => {
      void searchCatalog(normalized).then((items) => {
        if (!cancelled) setResults((current) => reconcileResults(current, items));
      }).catch(() => {
        if (!cancelled) setSearchError(true);
      }).finally(() => {
        if (!cancelled) setSearchLoading(false);
      });
    }, 350);
    return () => { cancelled = true; window.clearTimeout(timer); };
  }, [query, searchPhase]);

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
    if (searchPhase === "closed" && previousSearchPhase.current !== "closed") {
      if (restoreSearchTriggerFocus.current) searchTriggerRef.current?.focus();
      restoreSearchTriggerFocus.current = true;
    }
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
    if (searchPhase !== "closed") restoreSearchTriggerFocus.current = false;
    setMenuPhase((phase) => phase === "open" ? "closing" : phase);
    setSearchPhase((phase) => phase === "open" ? "closing" : phase);
    onNavigate(page);
  }

  function submitSearch(event: FormEvent) {
    event.preventDefault();
    restoreSearchTriggerFocus.current = false;
    setSearchPhase("closing");
    onSearch(query.trim());
  }

  const openResult = useCallback((item: SearchItem) => {
    restoreSearchTriggerFocus.current = false;
    setSearchPhase("closing");
    if (item.type === "film") onWatchVideo(item.id);
    else onOpenActor(item.id, queryRef.current.trim());
  }, [onWatchVideo, onOpenActor]);

  const showAll = useCallback(() => {
    restoreSearchTriggerFocus.current = false;
    setSearchPhase("closing");
    onSearch(queryRef.current.trim());
  }, [onSearch]);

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
              <div className="velure-sections-group">
                <h2>Страницы</h2>
                {sections.map(({ page, label }) => (
                  <a key={page} href={`#/${page}`} className={activePage === page ? "active" : ""}
                    aria-current={activePage === page ? "page" : undefined} onClick={(event) => navigateTo(event, page)}>
                    {label}
                  </a>
                ))}
              </div>
              <div className="velure-sections-group">
                <h2>Настройки</h2>
                {settingsSections.map(({ page, label }) => (
                  <a key={page} href={`#/${page}`} className={activePage === page ? "active" : ""}
                    aria-current={activePage === page ? "page" : undefined} onClick={(event) => navigateTo(event, page)}>
                    {label}
                  </a>
                ))}
              </div>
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
                autoFocus
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Найти фильм или актёра"
                aria-label="Поисковый запрос"
                maxLength={255}
              />
              <button className="velure-search-submit" type="submit" aria-label="Найти"><Search aria-hidden="true" size={20} /></button>
              <button className="velure-search-close" type="button" onClick={() => setSearchPhase("closing")} aria-label="Закрыть поиск"><X aria-hidden="true" size={20} /></button>
            </form>
            <div className="velure-search-dialog-body">
              {!query.trim() && <><h2>Что найти?</h2><p>Ищите фильмы и актёров в медиатеке.</p></>}
              {searchLoading && results.length === 0 && <p role="status">Ищем…</p>}
              {searchError && <p role="alert">Не удалось выполнить поиск. Попробуйте ещё раз.</p>}
              {!searchLoading && !searchError && query.trim() && results.length === 0 && <p>Ничего не нашли.</p>}
              {query.trim() && <SearchResultGroups results={results} onOpen={openResult} onShowAll={showAll} />}
            </div>
          </section>
        </div>
      )}
    </header>
  );
}

const SearchResultGroups = memo(function SearchResultGroups({ results, onOpen, onShowAll }: {
  results: SearchItem[];
  onOpen: (item: SearchItem) => void;
  onShowAll: () => void;
}) {
  const films = results.filter((item) => item.type === "film");
  const actors = results.filter((item) => item.type === "actor");
  return <>
    {films.length > 0 && <section className="velure-search-group"><h2>Фильмы</h2>{films.slice(0, 5).map((item) => <button key={item.id} type="button" onClick={() => onOpen(item)}><FilmCover url={item.film_cover_url} /><span>{item.text}</span></button>)}{films.length > 5 && <button className="velure-search-all" type="button" onClick={onShowAll}>Показать все</button>}</section>}
    {actors.length > 0 && <section className="velure-search-group"><h2>Актёры</h2>{actors.slice(0, 5).map((item) => <button key={item.id} type="button" onClick={() => onOpen(item)}>{item.avatar_url && <img src={item.avatar_url} alt="" />}<span>{item.text}</span></button>)}{actors.length > 5 && <button className="velure-search-all" type="button" onClick={onShowAll}>Показать все</button>}</section>}
  </>;
});

function reconcileResults(current: SearchItem[], incoming: SearchItem[]): SearchItem[] {
  const previous = new Map(current.map((item) => [`${item.type}:${item.id}`, item]));
  const mapped = incoming.map((item) => {
    const existing = previous.get(`${item.type}:${item.id}`);
    if (!existing || existing.text !== item.text) return item;
    return {
      ...item,
      preview_url: existing.preview_url ?? item.preview_url,
      film_cover_url: existing.film_cover_url ?? item.film_cover_url,
      avatar_url: existing.avatar_url ?? item.avatar_url,
    };
  });
  const incomingByKey = new Map(mapped.map((item) => [`${item.type}:${item.id}`, item]));
  const next = [
    ...current.filter((item) => incomingByKey.has(`${item.type}:${item.id}`)).map((item) => incomingByKey.get(`${item.type}:${item.id}`)!),
    ...mapped.filter((item) => !previous.has(`${item.type}:${item.id}`)),
  ];
  if (next.length === current.length && next.every((item, index) =>
    item.id === current[index].id &&
    item.type === current[index].type &&
    item.text === current[index].text &&
    item.preview_url === current[index].preview_url &&
    item.film_cover_url === current[index].film_cover_url &&
    item.avatar_url === current[index].avatar_url
  )) return current;
  return next;
}
