import { useEffect, useMemo, useRef } from "react";
import type { Actor, ActorFilm, ActorListItem } from "../lib/types";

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
  const filmsRef = useRef<HTMLDivElement>(null);
  const genres = useMemo(() => rankGenres(actor?.films ?? []), [actor?.films]);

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

  function scrollFilms(direction: -1 | 1) {
    const list = filmsRef.current;
    if (!list) return;
    const firstCard = list.querySelector<HTMLElement>(".actor-film-tile");
    list.scrollBy({ left: direction * ((firstCard?.offsetWidth ?? 290) + 14), behavior: "smooth" });
  }

  function watchVideo(videoId: string) {
    onClose();
    onWatchVideo(videoId);
  }

  const name = actor?.full_name ?? preview.full_name;
  const avatarUrl = actor?.avatar_url ?? preview.avatar_url;

  return (
    <div className="actor-profile-overlay" role="presentation" onClick={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <section className="actor-profile-dialog" ref={dialogRef} role="dialog" aria-modal="true" aria-label={`Актёр ${name}`}>
        <button className="actor-profile-close" ref={closeRef} type="button" onClick={onClose} aria-label="Закрыть карточку актёра">
          <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M5 5l14 14M19 5L5 19" stroke="currentColor" strokeWidth="2" strokeLinecap="round" /></svg>
        </button>
        <div className="actor-profile-hero">
          <div className="actor-profile-photo">{avatarUrl ? <img src={avatarUrl} alt="" /> : <span>{initials(name)}</span>}</div>
          <div className="actor-profile-summary">
            <span className="eyebrow">Актёр</span>
            <h2>{name}</h2>
            <div className="actor-profile-facts">
              <span>{actor?.country ?? preview.country}</span>
              <span>{formatBirthDate(actor?.birth_date ?? preview.birth_date, actor?.birth_year ?? preview.birth_year)}</span>
            </div>
            <h3>Об актёре</h3>
            <p>{actor?.biography || preview.biography || "Биография пока не добавлена."}</p>
            {loading && <p className="actor-profile-status" role="status">Загружаем фильмографию…</p>}
            {error && <div className="actor-profile-error" role="alert"><span>{error}</span><button className="button button-ghost" type="button" onClick={onRetry}>Повторить</button></div>}
          </div>
        </div>

        {actor && <div className="actor-profile-content">
          <section className="actor-profile-genres">
            <div className="actor-profile-section-heading"><h3>Жанры</h3><span>По числу фильмов актёра</span></div>
            {genres.length > 0 ? <div className="actor-genre-row">{genres.map(({ name: genre, count }) => (
              <span className="actor-genre-tag" key={genre}>{genre}<small>{count}</small></span>
            ))}</div> : <p className="actor-profile-muted">Жанры пока не указаны.</p>}
          </section>

          <section className="actor-profile-filmography">
            <div className="actor-profile-section-heading">
              <div><h3>Фильмография</h3><span>{formatFilmCount(actor.films.length)}</span></div>
              {actor.films.length > 1 && <div className="actor-film-arrows"><button type="button" onClick={() => scrollFilms(-1)} aria-label="Прокрутить фильмы влево">←</button><button type="button" onClick={() => scrollFilms(1)} aria-label="Прокрутить фильмы вправо">→</button></div>}
            </div>
            {actor.films.length > 0 ? <div className="actor-film-row" ref={filmsRef}>{actor.films.map((film) => (
              <button className="actor-film-tile" type="button" key={film.id} onClick={() => watchVideo(film.id)} aria-label={`Открыть фильм «${film.title}»`}>
                <span className="actor-film-art">{film.preview_url ? <img src={film.preview_url} alt="" loading="lazy" /> : <span className="actor-film-placeholder">▶</span>}</span>
                <span className="actor-film-copy"><strong>{film.title}</strong><small>{film.release_year}{film.genres?.length ? ` · ${film.genres.slice(0, 2).join(" · ")}` : ""}</small></span>
              </button>
            ))}</div> : <p className="actor-profile-muted">Фильмов с участием актёра пока нет.</p>}
          </section>
        </div>}
      </section>
    </div>
  );
}

function rankGenres(films: ActorFilm[]): { name: string; count: number }[] {
  const counts = new Map<string, number>();
  films.forEach((film) => {
    new Set(film.genres ?? []).forEach((genre) => {
      const name = genre.trim();
      if (name) counts.set(name, (counts.get(name) ?? 0) + 1);
    });
  });
  return [...counts].map(([name, count]) => ({ name, count }))
    .sort((left, right) => right.count - left.count || left.name.localeCompare(right.name, "ru"));
}

function formatBirthDate(date: string | null | undefined, year: number): string {
  if (!date) return `Год рождения: ${year}`;
  const [birthYear, month, day] = date.split("-");
  return `Дата рождения: ${day}.${month}.${birthYear}`;
}

function formatFilmCount(count: number): string {
  const lastTwo = count % 100;
  const last = count % 10;
  const word = lastTwo >= 11 && lastTwo <= 19 ? "фильмов" : last === 1 ? "фильм" : last >= 2 && last <= 4 ? "фильма" : "фильмов";
  return `${count} ${word}`;
}

function initials(name: string): string { return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "А"; }
