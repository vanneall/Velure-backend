import { useEffect, useRef, useState } from "react";
import { Play, Star, X } from "lucide-react";
import { getActorVideos } from "../lib/api";
import type { Actor, ActorFilm, ActorListItem } from "../lib/types";

const FILM_PAGE_SIZE = 12;

interface ActorDetailsModalProps {
  preview: ActorListItem;
  actor: Actor | null;
  loading: boolean;
  error: string;
  onClose: () => void;
  onRetry: () => void;
  onWatchVideo: (videoId: string) => void;
}

export function ActorDetailsModal({ preview, actor, loading, error, onClose, onRetry, onWatchVideo }: ActorDetailsModalProps) {
  const dialogRef = useRef<HTMLElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);
  const requestId = useRef(0);
  const [filmReload, setFilmReload] = useState(0);
  const [films, setFilms] = useState<ActorFilm[]>([]);
  const [filmQuery, setFilmQuery] = useState("");
  const [activeFilmQuery, setActiveFilmQuery] = useState("");
  const [filmOffset, setFilmOffset] = useState(0);
  const [hasMoreFilms, setHasMoreFilms] = useState(false);
  const [filmsLoading, setFilmsLoading] = useState(false);
  const [filmsError, setFilmsError] = useState("");

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    const previousFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    document.body.style.overflow = "hidden";
    closeRef.current?.focus();
    return () => {
      document.body.style.overflow = previousOverflow;
      previousFocus?.focus();
    };
  }, []);

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") onClose();
      if (event.key !== "Tab") return;
      const controls = dialogRef.current?.querySelectorAll<HTMLElement>("button:not(:disabled), a[href], input:not(:disabled)");
      if (!controls?.length) return;
      const first = controls[0];
      const last = controls[controls.length - 1];
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [onClose]);

  useEffect(() => {
    const timer = window.setTimeout(() => setActiveFilmQuery(filmQuery.trim()), 250);
    return () => window.clearTimeout(timer);
  }, [filmQuery]);

  useEffect(() => {
    if (!actor) return;
    const currentRequest = ++requestId.current;
    setFilms([]);
    setFilmOffset(0);
    setHasMoreFilms(false);
    setFilmsError("");
    setFilmsLoading(true);
    void getActorVideos(actor.id, FILM_PAGE_SIZE, 0, activeFilmQuery)
      .then(({ items }) => {
        if (currentRequest !== requestId.current) return;
        setFilms(items);
        setFilmOffset(items.length);
        setHasMoreFilms(items.length === FILM_PAGE_SIZE);
      })
      .catch((cause: unknown) => {
        if (currentRequest === requestId.current) setFilmsError(message(cause, "Не удалось загрузить фильмографию"));
      })
      .finally(() => {
        if (currentRequest === requestId.current) setFilmsLoading(false);
      });
    return () => { requestId.current += 1; };
  }, [actor?.id, activeFilmQuery, filmReload]);

  async function loadMoreFilms() {
    if (!actor || filmsLoading || !hasMoreFilms) return;
    const currentRequest = requestId.current;
    setFilmsLoading(true);
    setFilmsError("");
    try {
      const { items } = await getActorVideos(actor.id, FILM_PAGE_SIZE, filmOffset, activeFilmQuery);
      if (currentRequest !== requestId.current) return;
      setFilms((current) => [...current, ...items]);
      setFilmOffset((current) => current + items.length);
      setHasMoreFilms(items.length === FILM_PAGE_SIZE);
    } catch (cause) {
      if (currentRequest === requestId.current) setFilmsError(message(cause, "Не удалось загрузить фильмы"));
    } finally {
      if (currentRequest === requestId.current) setFilmsLoading(false);
    }
  }

  function watchVideo(videoId: string) {
    onClose();
    onWatchVideo(videoId);
  }

  const name = actor?.full_name ?? preview.name;
  const avatarUrl = actor?.avatar_url ?? preview.avatar_url;
  const birthInfo = actor?.birth_info;
  const filmography = actor?.filmography;
  const birthPlace = [birthInfo?.city, birthInfo?.country].filter(Boolean).join(", ");

  return (
    <div className="actor-profile-overlay" role="presentation" onClick={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <section className="actor-profile-dialog" ref={dialogRef} role="dialog" aria-modal="true" aria-label={`Актёр ${name}`}>
        <button className="actor-profile-close" ref={closeRef} type="button" onClick={onClose} aria-label="Закрыть карточку актёра">
          <X aria-hidden="true" size={21} />
        </button>
        <div className="actor-profile-hero">
          <div className="actor-profile-photo">{avatarUrl ? <img src={avatarUrl} alt="" /> : <span>{initials(name)}</span>}</div>
          <div className="actor-profile-summary">
            <span className="eyebrow">Актёр</span>
            <h2>{name}</h2>
            <div className="actor-profile-facts">
              {birthInfo?.date && <span>{formatBirthDate(birthInfo.date)}</span>}
              {birthInfo?.age != null && <span>{formatAge(birthInfo.age)}</span>}
              {birthPlace && <span>{birthPlace}</span>}
              {!birthInfo?.date && birthInfo?.year != null && <span>Год рождения: {birthInfo.year}</span>}
            </div>
            <h3>Об актёре</h3>
            <p>{actor?.biography || "Биография пока не добавлена."}</p>
            {loading && <p className="actor-profile-status" role="status">Загружаем информацию об актёре…</p>}
            {error && <div className="actor-profile-error" role="alert"><span>{error}</span><button className="button button-ghost" type="button" onClick={onRetry}>Повторить</button></div>}
          </div>
        </div>

        {actor && <div className="actor-profile-content">
          <section className="actor-profile-filmography">
            <div className="actor-profile-section-heading">
              <div>
                <h3>Фильмография</h3>
                <span>{formatFilmCount(filmography?.films_count ?? 0)}{filmography?.started_year != null ? ` · с ${filmography.started_year}` : ""}{filmography?.ended_year != null ? ` по ${filmography.ended_year}` : ""}</span>
              </div>
            </div>
            <label className="actor-film-search"><span className="visually-hidden">Поиск по фильмам актёра</span><input type="search" value={filmQuery} onChange={(event) => setFilmQuery(event.target.value)} placeholder="Найти фильм в фильмографии" /></label>
            {films.length > 0 ? <div className="actor-film-row">{films.map((film) => (
              <button className="actor-film-tile" type="button" key={film.id} onClick={() => watchVideo(film.id)} aria-label={`Открыть фильм «${film.title}»`}>
                <span className="actor-film-art">{film.preview_url ? <img src={film.preview_url} alt="" loading="lazy" /> : <span className="actor-film-placeholder"><Play aria-hidden="true" size={20} /></span>}</span>
                <span className="actor-film-copy"><strong>{film.title}</strong><small>{film.release_year}{film.rating != null ? <> · <Star aria-hidden="true" size={12} fill="currentColor" /> {film.rating.toFixed(1)}</> : " · Без оценок"}</small></span>
              </button>
            ))}</div> : <p className="actor-profile-muted">{filmsLoading ? "Загружаем фильмы…" : activeFilmQuery ? "Фильмы по этому запросу не найдены." : "Фильмов с участием актёра пока нет."}</p>}
            {filmsError && <div className="actor-profile-error" role="alert"><span>{filmsError}</span><button className="button button-ghost" type="button" onClick={() => setFilmReload((current) => current + 1)}>Повторить</button></div>}
            {hasMoreFilms && <button className="button button-ghost actor-films-more" type="button" onClick={() => void loadMoreFilms()} disabled={filmsLoading}>{filmsLoading ? "Загружаем…" : "Показать ещё фильмы"}</button>}
          </section>
        </div>}
      </section>
    </div>
  );
}

function formatBirthDate(date: string): string {
  const [year, month, day] = date.split("-");
  return `Дата рождения: ${day}.${month}.${year}`;
}

function formatFilmCount(count: number): string {
  const lastTwo = count % 100;
  const last = count % 10;
  const word = lastTwo >= 11 && lastTwo <= 19 ? "фильмов" : last === 1 ? "фильм" : last >= 2 && last <= 4 ? "фильма" : "фильмов";
  return `${count} ${word}`;
}

function formatAge(age: number): string {
  const lastTwo = age % 100;
  const last = age % 10;
  const word = lastTwo >= 11 && lastTwo <= 19 ? "лет" : last === 1 ? "год" : last >= 2 && last <= 4 ? "года" : "лет";
  return `${age} ${word}`;
}

function initials(name: string): string { return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "А"; }
function message(error: unknown, fallback: string): string { return error instanceof Error ? error.message : fallback; }
