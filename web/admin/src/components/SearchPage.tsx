import { useEffect, useRef, useState, type FormEvent } from "react";
import { ChevronDown, ChevronRight, Search } from "lucide-react";
import { getActor, getActors, getGenres, getVideos } from "../lib/api";
import type { Actor, ActorListItem, Genre, VideoListItem } from "../lib/types";
import { ActorDetailsModal } from "./ActorDetailsModal";
import { MovieTile } from "./HomePage";

const PAGE_SIZE = 12;

interface SearchPageProps {
  query: string;
  initialActorId?: string | null;
  onSearch: (query: string) => void;
  onWatchVideo: (videoId: string) => void;
  onOpenGenre: (genre: string) => void;
}

export function SearchPage({ query, initialActorId, onSearch, onWatchVideo, onOpenGenre }: SearchPageProps) {
  const [draft, setDraft] = useState(query);
  const [videos, setVideos] = useState<VideoListItem[]>([]);
  const [actors, setActors] = useState<ActorListItem[]>([]);
  const [availableGenres, setAvailableGenres] = useState<Genre[]>([]);
  const [selectedGenres, setSelectedGenres] = useState<string[]>([]);
  const [pendingGenres, setPendingGenres] = useState<string[]>([]);
  const [selectedRatings, setSelectedRatings] = useState<number[]>([]);
  const [pendingRatings, setPendingRatings] = useState<number[]>([]);
  const [ratingFilterOpen, setRatingFilterOpen] = useState(false);
  const [genreFilterOpen, setGenreFilterOpen] = useState(false);
  const [genreFilterQuery, setGenreFilterQuery] = useState("");
  const [loading, setLoading] = useState(false);
  const [moreVideosLoading, setMoreVideosLoading] = useState(false);
  const [moreActorsLoading, setMoreActorsLoading] = useState(false);
  const [videosPage, setVideosPage] = useState(0);
  const [actorsPage, setActorsPage] = useState(0);
  const [hasMoreVideos, setHasMoreVideos] = useState(false);
  const [hasMoreActors, setHasMoreActors] = useState(false);
  const [videoError, setVideoError] = useState("");
  const [actorError, setActorError] = useState("");
  const [genreError, setGenreError] = useState("");
  const [selectedActor, setSelectedActor] = useState<Actor | null>(null);
  const [actorPreview, setActorPreview] = useState<ActorListItem | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState("");
  const requestVersion = useRef(0);
  const detailsVersion = useRef(0);
  const genreFilterRef = useRef<HTMLDivElement>(null);
  const ratingFilterRef = useRef<HTMLDivElement>(null);
  const genreSearchRef = useRef<HTMLInputElement>(null);
  const genresRequest = useRef<ReturnType<typeof getGenres> | null>(null);
  const requestedQuery = useRef<string | null>(null);
  const genres = query.trim()
    ? availableGenres.filter((genre) => genre.name.toLocaleLowerCase("ru").includes(query.trim().toLocaleLowerCase("ru")))
    : [];

  useEffect(() => {
    if (query.trim() !== requestedQuery.current) setDraft(query);
  }, [query]);

  useEffect(() => {
    if (!initialActorId) return;
    let cancelled = false;
    setDetailsLoading(true);
    void getActor(initialActorId).then((actor) => {
      if (cancelled) return;
      setSelectedActor(actor);
      setActorPreview({ id: actor.id, name: actor.name, avatar_url: actor.avatar_url });
    }).catch((error) => {
      if (!cancelled) setDetailsError(errorMessage(error, "Не удалось открыть актёра"));
    }).finally(() => { if (!cancelled) setDetailsLoading(false); });
    return () => { cancelled = true; };
  }, [initialActorId]);

  useEffect(() => {
    if (draft.trim() === query.trim()) return;
    const timer = window.setTimeout(() => {
      requestedQuery.current = draft.trim();
      onSearch(draft.trim());
    }, 350);
    return () => window.clearTimeout(timer);
  }, [draft, query, onSearch]);

  useEffect(() => {
    let cancelled = false;
    genresRequest.current ??= getGenres();
    void genresRequest.current.then((response) => {
      if (!cancelled) setAvailableGenres(response.items);
    }).catch(() => {
      genresRequest.current = null;
      if (!cancelled) setGenreError("Не удалось загрузить жанры");
    });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    if (!genreFilterOpen) return;
    genreSearchRef.current?.focus();
    function closeOnOutside(event: PointerEvent) {
      if (!genreFilterRef.current?.contains(event.target as Node)) setGenreFilterOpen(false);
    }
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === "Escape") setGenreFilterOpen(false);
    }
    document.addEventListener("pointerdown", closeOnOutside);
    document.addEventListener("keydown", closeOnEscape);
    return () => {
      document.removeEventListener("pointerdown", closeOnOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [genreFilterOpen]);

  useEffect(() => {
    if (!ratingFilterOpen) return;
    function closeOnOutside(event: PointerEvent) {
      if (!ratingFilterRef.current?.contains(event.target as Node)) setRatingFilterOpen(false);
    }
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === "Escape") setRatingFilterOpen(false);
    }
    document.addEventListener("pointerdown", closeOnOutside);
    document.addEventListener("keydown", closeOnEscape);
    return () => {
      document.removeEventListener("pointerdown", closeOnOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [ratingFilterOpen]);

  useEffect(() => {
    const version = ++requestVersion.current;
    const normalizedQuery = query.trim();
    setVideosPage(0);
    setActorsPage(0);
    setHasMoreVideos(false);
    setHasMoreActors(false);
    setVideoError("");
    setActorError("");
    setMoreVideosLoading(false);
    setMoreActorsLoading(false);

    if (!normalizedQuery && selectedGenres.length === 0 && selectedRatings.length === 0) {
      setVideos([]);
      setActors([]);
      setLoading(false);
      return;
    }

    setLoading(true);
    void Promise.allSettled([
      getVideos(0, PAGE_SIZE, normalizedQuery, "", selectedGenres, selectedRatings),
      normalizedQuery ? getActors(0, PAGE_SIZE, normalizedQuery) : Promise.resolve({ items: [] as ActorListItem[] }),
    ]).then(([videoResult, actorResult]) => {
      if (version !== requestVersion.current) return;
      if (videoResult.status === "fulfilled") {
        setVideos(videoResult.value.items);
        setHasMoreVideos(videoResult.value.items.length === PAGE_SIZE);
      } else {
        setVideos([]);
        setVideoError(errorMessage(videoResult.reason, "Не удалось найти фильмы"));
      }
      if (actorResult.status === "fulfilled") {
        setActors(actorResult.value.items);
        setHasMoreActors(actorResult.value.items.length === PAGE_SIZE);
      } else {
        setActors([]);
        setActorError(errorMessage(actorResult.reason, "Не удалось найти актёров"));
      }
    }).finally(() => {
      if (version === requestVersion.current) setLoading(false);
    });
  }, [query, selectedGenres, selectedRatings]);

  async function loadMoreVideos() {
    if (loading || moreVideosLoading || !hasMoreVideos) return;
    const version = requestVersion.current;
    const nextPage = videosPage + 1;
    setMoreVideosLoading(true);
    setVideoError("");
    try {
      const response = await getVideos(nextPage, PAGE_SIZE, query.trim(), "", selectedGenres, selectedRatings);
      if (version !== requestVersion.current) return;
      setVideos((current) => [...current, ...response.items.filter((item) => !current.some((existing) => existing.id === item.id))]);
      setVideosPage(nextPage);
      setHasMoreVideos(response.items.length === PAGE_SIZE);
    } catch (error) {
      if (version === requestVersion.current) setVideoError(errorMessage(error, "Не удалось загрузить ещё фильмы"));
    } finally {
      if (version === requestVersion.current) setMoreVideosLoading(false);
    }
  }

  async function loadMoreActors() {
    if (loading || moreActorsLoading || !hasMoreActors) return;
    const version = requestVersion.current;
    const nextPage = actorsPage + 1;
    setMoreActorsLoading(true);
    setActorError("");
    try {
      const response = await getActors(nextPage, PAGE_SIZE, query.trim());
      if (version !== requestVersion.current) return;
      setActors((current) => [...current, ...response.items.filter((item) => !current.some((existing) => existing.id === item.id))]);
      setActorsPage(nextPage);
      setHasMoreActors(response.items.length === PAGE_SIZE);
    } catch (error) {
      if (version === requestVersion.current) setActorError(errorMessage(error, "Не удалось загрузить ещё актёров"));
    } finally {
      if (version === requestVersion.current) setMoreActorsLoading(false);
    }
  }

  async function openActor(actor: ActorListItem) {
    const version = ++detailsVersion.current;
    setActorPreview(actor);
    setSelectedActor(null);
    setDetailsError("");
    setDetailsLoading(true);
    try {
      const details = await getActor(actor.id);
      if (version === detailsVersion.current) setSelectedActor(details);
    } catch (error) {
      if (version === detailsVersion.current) setDetailsError(errorMessage(error, "Не удалось открыть актёра"));
    } finally {
      if (version === detailsVersion.current) setDetailsLoading(false);
    }
  }

  function closeActor() {
    detailsVersion.current += 1;
    setActorPreview(null);
    setSelectedActor(null);
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    requestedQuery.current = draft.trim();
    onSearch(draft.trim());
  }

  function toggleGenre(name: string) {
    setPendingGenres((current) => current.includes(name)
      ? current.filter((selected) => selected !== name)
      : [...current, name]);
  }

  function toggleGenreFilter() {
    if (!genreFilterOpen) {
      setPendingGenres(selectedGenres);
      setGenreFilterQuery("");
      setRatingFilterOpen(false);
    }
    setGenreFilterOpen((open) => !open);
  }

  function applyGenreFilter() {
    if (pendingGenres.length !== selectedGenres.length || pendingGenres.some((name) => !selectedGenres.includes(name))) {
      setSelectedGenres(pendingGenres);
    }
    setGenreFilterOpen(false);
  }

  function toggleRatingFilter() {
    if (!ratingFilterOpen) {
      setPendingRatings(selectedRatings);
      setGenreFilterOpen(false);
    }
    setRatingFilterOpen((open) => !open);
  }

  function toggleRating(rating: number) {
    setPendingRatings((current) => current.includes(rating)
      ? current.filter((selected) => selected !== rating)
      : [...current, rating]);
  }

  function applyRatingFilter() {
    if (pendingRatings.length !== selectedRatings.length || pendingRatings.some((rating) => !selectedRatings.includes(rating))) {
      setSelectedRatings(pendingRatings);
    }
    setRatingFilterOpen(false);
  }

  const visibleGenreOptions = availableGenres.filter((genre) =>
    genre.name.toLocaleLowerCase("ru").includes(genreFilterQuery.trim().toLocaleLowerCase("ru")));

  const hasItems = videos.length > 0 || actors.length > 0 || genres.length > 0;
  const hasErrors = Boolean(videoError || actorError || genreError);
  const hasSearch = Boolean(query.trim() || selectedGenres.length || selectedRatings.length);
  const isEmpty = !hasSearch || (!hasItems && !hasErrors);

  return (
    <main className="search-page page-shell">
      <header className="search-page-heading">
        <h1>Поиск</h1>
        <form role="search" onSubmit={submit}>
          <Search aria-hidden="true" size={19} />
          <input type="search" value={draft} onChange={(event) => setDraft(event.target.value)} placeholder="Название фильма, имя актёра или жанр" aria-label="Поиск по медиатеке" autoComplete="off" maxLength={255} autoFocus />
          <button className="button button-primary" type="submit" aria-label="Найти"><Search aria-hidden="true" size={20} /></button>
        </form>
        <div className="search-filters">
        <div className="search-genre-filter" ref={genreFilterRef}>
          <button className="search-genre-trigger" type="button" aria-expanded={genreFilterOpen} aria-controls="search-genre-options" onClick={toggleGenreFilter}>
            {selectedGenres.length ? `Жанры: ${selectedGenres.length}` : "Жанры"}<ChevronDown aria-hidden="true" size={17} />
          </button>
          <div className={`search-genre-options ${genreFilterOpen ? "is-open" : ""}`} id="search-genre-options" aria-hidden={!genreFilterOpen}>
            <input ref={genreSearchRef} type="search" value={genreFilterQuery} onChange={(event) => setGenreFilterQuery(event.target.value)} placeholder="Найти жанр" aria-label="Поиск жанра в фильтре" tabIndex={genreFilterOpen ? 0 : -1} />
            <div className="search-genre-options-list">
              {visibleGenreOptions.map((genre) => <label key={genre.id}><input type="checkbox" checked={pendingGenres.includes(genre.name)} onChange={() => toggleGenre(genre.name)} /><span>{genre.name}</span></label>)}
              {visibleGenreOptions.length === 0 && <p>Жанры не найдены</p>}
            </div>
            <div className="search-genre-actions">
              <button className="search-genre-clear" type="button" onClick={() => setPendingGenres([])}>Сбросить фильтры</button>
              <button className="search-genre-apply" type="button" onClick={applyGenreFilter}>Применить</button>
            </div>
          </div>
        </div>
        <div className="search-genre-filter" ref={ratingFilterRef}>
          <button className="search-genre-trigger" type="button" aria-expanded={ratingFilterOpen} aria-controls="search-rating-options" onClick={toggleRatingFilter}>
            {selectedRatings.length ? `Рейтинг: ${selectedRatings.map((rating) => `${rating}/10`).join(", ")}` : "Рейтинг"}<ChevronDown aria-hidden="true" size={17} />
          </button>
          <div className={`search-genre-options search-rating-options ${ratingFilterOpen ? "is-open" : ""}`} id="search-rating-options" aria-hidden={!ratingFilterOpen}>
            <div className="search-genre-options-list">
              {Array.from({ length: 10 }, (_, index) => 10 - index).map((rating) => <label key={rating}><input type="checkbox" checked={pendingRatings.includes(rating)} onChange={() => toggleRating(rating)} /><span>{rating}/10</span></label>)}
            </div>
            <div className="search-genre-actions">
              <button className="search-genre-clear" type="button" onClick={() => setPendingRatings([])}>Сбросить фильтры</button>
              <button className="search-genre-apply" type="button" onClick={applyRatingFilter}>Применить</button>
            </div>
          </div>
        </div>
        </div>
      </header>

      {isEmpty && <div className="search-page-empty" role={loading ? "status" : undefined}><span aria-hidden="true"><Search size={38} /></span><h2>{loading ? "Ищем в медиатеке…" : hasSearch ? "Ничего не нашли" : "Что будем искать?"}</h2><p>{loading ? "Подождите немного." : hasSearch ? "Попробуйте другой запрос или измените фильтр." : "Введите название фильма, имя актёра или выберите жанр."}</p></div>}
      {hasSearch && !isEmpty && (
        <div className="search-results" aria-busy={loading}>
          {(hasItems || hasErrors) && <p className="search-results-query">{query.trim() ? <>Результаты по запросу <strong>«{query.trim()}»</strong></> : "Фильмы по выбранным фильтрам"}</p>}

          {(videos.length > 0 || videoError) && <section className="search-result-section" aria-labelledby="search-videos-title">
            <div className="search-section-heading"><div><h2 id="search-videos-title">Фильмы</h2><span>Видео в медиатеке</span></div><small>{videos.length} найдено</small></div>
            {videoError && <p className="alert error" role="alert">{videoError}</p>}
            {videos.length > 0 && <div className="search-video-grid">{videos.map((video) => <MovieTile key={video.id} video={video} label="Фильм" onOpen={() => onWatchVideo(video.id)} />)}</div>}
            {hasMoreVideos && <button className="button button-ghost search-more" type="button" onClick={() => void loadMoreVideos()} disabled={moreVideosLoading}>{moreVideosLoading ? "Загружаем…" : "Показать ещё фильмы"}</button>}
          </section>}

          {(actors.length > 0 || actorError) && <section className="search-result-section" aria-labelledby="search-actors-title">
            <div className="search-section-heading"><div><h2 id="search-actors-title">Актёры</h2><span>Люди на экране</span></div><small>{actors.length} найдено</small></div>
            {actorError && <p className="alert error" role="alert">{actorError}</p>}
            {actors.length > 0 && <div className="search-actor-grid">{actors.map((actor) => (
              <button className="actor-feature-card" key={actor.id} type="button" onClick={() => void openActor(actor)} aria-label={`Открыть карточку актёра ${actor.name}`}>
                {actor.avatar_url ? <img src={actor.avatar_url} alt="" loading="lazy" /> : <span className="actor-feature-placeholder">{initials(actor.name)}</span>}
                <span className="actor-feature-shade" aria-hidden="true" />
                <span className="search-actor-kind">Актёр</span>
                <span className="actor-feature-name">{actor.name}</span>
              </button>
            ))}</div>}
            {hasMoreActors && <button className="button button-ghost search-more" type="button" onClick={() => void loadMoreActors()} disabled={moreActorsLoading}>{moreActorsLoading ? "Загружаем…" : "Показать ещё актёров"}</button>}
          </section>}

          {(genres.length > 0 || genreError) && <section className="search-result-section" aria-labelledby="search-genres-title">
            <div className="search-section-heading"><div><h2 id="search-genres-title">Жанры</h2><span>Подборки фильмов</span></div><small>{genres.length} найдено</small></div>
            {genreError && <p className="alert error" role="alert">{genreError}</p>}
            {genres.length > 0 && <div className="search-genre-list">{genres.map((genre) => <button key={genre.id} type="button" onClick={() => onOpenGenre(genre.name)}>{genre.name}<ChevronRight aria-hidden="true" size={16} /></button>)}</div>}
          </section>}

        </div>
      )}

      {actorPreview && <ActorDetailsModal preview={actorPreview} actor={selectedActor} loading={detailsLoading} error={detailsError} onClose={closeActor} onRetry={() => void openActor(actorPreview)} onWatchVideo={onWatchVideo} />}
    </main>
  );
}

function initials(name: string): string {
  return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "А";
}

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}
