import { useEffect, useRef, useState, type FormEvent } from "react";
import { ChevronRight, Search } from "lucide-react";
import { getActor, getActors, getGenres, getVideos } from "../lib/api";
import type { Actor, ActorListItem, Genre, VideoListItem } from "../lib/types";
import { ActorDetailsModal } from "./ActorDetailsModal";
import { MovieTile } from "./HomePage";

const PAGE_SIZE = 12;

interface SearchPageProps {
  query: string;
  onSearch: (query: string) => void;
  onWatchVideo: (videoId: string) => void;
  onOpenGenre: (genre: string) => void;
}

export function SearchPage({ query, onSearch, onWatchVideo, onOpenGenre }: SearchPageProps) {
  const [draft, setDraft] = useState(query);
  const [videos, setVideos] = useState<VideoListItem[]>([]);
  const [actors, setActors] = useState<ActorListItem[]>([]);
  const [genres, setGenres] = useState<Genre[]>([]);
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

  useEffect(() => setDraft(query), [query]);

  useEffect(() => {
    if (draft.trim() === query.trim()) return;
    const timer = window.setTimeout(() => onSearch(draft.trim()), 350);
    return () => window.clearTimeout(timer);
  }, [draft, query, onSearch]);

  useEffect(() => {
    const version = ++requestVersion.current;
    const normalizedQuery = query.trim();
    setVideos([]);
    setActors([]);
    setGenres([]);
    setVideosPage(0);
    setActorsPage(0);
    setHasMoreVideos(false);
    setHasMoreActors(false);
    setVideoError("");
    setActorError("");
    setGenreError("");
    setMoreVideosLoading(false);
    setMoreActorsLoading(false);

    if (!normalizedQuery) {
      setLoading(false);
      return;
    }

    setLoading(true);
    void Promise.allSettled([
      getVideos(0, PAGE_SIZE, normalizedQuery),
      getActors(0, PAGE_SIZE, normalizedQuery),
      getGenres(),
    ]).then(([videoResult, actorResult, genreResult]) => {
      if (version !== requestVersion.current) return;
      if (videoResult.status === "fulfilled") {
        setVideos(videoResult.value.items);
        setHasMoreVideos(videoResult.value.items.length === PAGE_SIZE);
      } else setVideoError(errorMessage(videoResult.reason, "Не удалось найти фильмы"));
      if (actorResult.status === "fulfilled") {
        setActors(actorResult.value.items);
        setHasMoreActors(actorResult.value.items.length === PAGE_SIZE);
      } else setActorError(errorMessage(actorResult.reason, "Не удалось найти актёров"));
      if (genreResult.status === "fulfilled") {
        const search = normalizedQuery.toLocaleLowerCase("ru");
        setGenres(genreResult.value.items.filter((genre) => genre.name.toLocaleLowerCase("ru").includes(search)));
      } else setGenreError(errorMessage(genreResult.reason, "Не удалось найти жанры"));
    }).finally(() => {
      if (version === requestVersion.current) setLoading(false);
    });
  }, [query]);

  async function loadMoreVideos() {
    if (loading || moreVideosLoading || !hasMoreVideos) return;
    const version = requestVersion.current;
    const nextPage = videosPage + 1;
    setMoreVideosLoading(true);
    setVideoError("");
    try {
      const response = await getVideos(nextPage, PAGE_SIZE, query.trim());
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
    onSearch(draft.trim());
  }

  return (
    <main className="search-page page-shell">
      <header className="search-page-heading">
        <span className="eyebrow">Медиатека Velure</span>
        <h1>Поиск</h1>
        <p>Найдите фильм, актёра или жанр в одном месте.</p>
        <form role="search" onSubmit={submit}>
          <Search aria-hidden="true" size={19} />
          <input type="search" value={draft} onChange={(event) => setDraft(event.target.value)} placeholder="Название фильма, имя актёра или жанр" aria-label="Поиск по медиатеке" autoComplete="off" maxLength={255} />
          <button className="button button-primary" type="submit">Найти</button>
        </form>
      </header>

      {!query.trim() ? (
        <div className="search-page-empty"><span aria-hidden="true"><Search size={38} /></span><h2>Что будем искать?</h2><p>Введите название фильма, имя актёра или жанр.</p></div>
      ) : (
        <div className="search-results" aria-busy={loading}>
          <p className="search-results-query">Результаты по запросу <strong>«{query.trim()}»</strong></p>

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

          {loading && <p className="search-loading" role="status">Ищем в медиатеке…</p>}
          {!loading && videos.length === 0 && actors.length === 0 && genres.length === 0 && !videoError && !actorError && !genreError && (
            <div className="search-page-empty"><span aria-hidden="true"><Search size={38} /></span><h2>Ничего не нашли</h2><p>Попробуйте другой запрос или проверьте написание.</p></div>
          )}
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
