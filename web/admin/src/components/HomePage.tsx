import { useEffect, useMemo, useState } from "react";
import { ChevronRight, Play, Star } from "lucide-react";
import { getGenres, getNewestVideos, getVideos, getWatchHistoryVideos } from "../lib/api";
import type { Genre, VideoListItem } from "../lib/types";
import type { Preferences } from "../lib/preferences";

interface HomePageProps {
  query?: string;
  selectedGenre?: string;
  onWatchVideo: (videoId: string) => void;
  onOpenCatalog: (genre?: string) => void;
  preferences: Preferences;
}

export interface Shelf {
  id: string;
  title: string;
  subtitle: string;
  items: VideoListItem[];
  genre?: string;
}

const HOME_PAGE_SIZE = 100;

export function HomePage({ query = "", selectedGenre = "", onWatchVideo, onOpenCatalog, preferences }: HomePageProps) {
  const [history, setHistory] = useState<VideoListItem[]>([]);
  const [newest, setNewest] = useState<VideoListItem[]>([]);
  const [catalog, setCatalog] = useState<VideoListItem[]>([]);
  const [genres, setGenres] = useState<Genre[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    Promise.all([
      query || selectedGenre ? Promise.resolve({ items: [] }) : getWatchHistoryVideos(0, 24),
      query || selectedGenre ? Promise.resolve({ items: [] }) : getNewestVideos(0, 24),
      getVideos(0, HOME_PAGE_SIZE, query, selectedGenre),
      getGenres(),
    ]).then(([historyResponse, newestResponse, catalogResponse, genreResponse]) => {
      if (!active) return;
      setHistory(historyResponse.items);
      setNewest(newestResponse.items);
      setCatalog(catalogResponse.items);
      setGenres(genreResponse.items);
    }).catch((loadError: unknown) => {
      if (!active) return;
      setError(loadError instanceof Error ? loadError.message : "Не удалось загрузить главную страницу");
    }).finally(() => {
      if (active) setLoading(false);
    });

    return () => { active = false; };
  }, [query, selectedGenre]);

  const shelves = useMemo<Shelf[]>(() => {
    if (query || selectedGenre) {
      const title = query
        ? `Результаты поиска: «${query}»`
        : selectedGenre;
      return [{
        id: "filtered",
        title,
        subtitle: selectedGenre ? `Фильмы в жанре «${selectedGenre}»` : "Фильмы, найденные по названию",
        genre: selectedGenre || undefined,
        items: catalog,
      }];
    }

    const started = history.filter((video) =>
      !video.watch_completed && (video.watch_progress_seconds ?? 0) > 0
    );
    const genreShelves = genres
      .map((genre) => ({
        id: `genre-${genre.id}`,
        title: genre.name,
        subtitle: `Фильмы в жанре «${genre.name}»`,
        genre: genre.name,
        items: catalog.filter((video) =>
          video.genres.some((name) => name.toLocaleLowerCase("ru") === genre.name.toLocaleLowerCase("ru"))
        ),
      }))
      .filter((shelf) => shelf.items.length > 0);

    return [
      ...(preferences.showContinue && started.length > 0
        ? [{ id: "continue", title: "Продолжить просмотр", subtitle: "С того места, где вы остановились", items: started }]
        : []),
      ...(preferences.showNewest ? [{ id: "new", title: "Новинки", subtitle: "Недавно добавили в Velure", items: newest }] : []),
      ...(preferences.showGenres ? genreShelves : []),
    ];
  }, [catalog, genres, history, newest, query, selectedGenre, preferences.showContinue, preferences.showNewest, preferences.showGenres]);

  return (
    <main className="home-page">
      {error && <div className="alert error home-error">{error}</div>}

      <div className="home-shelves" aria-busy={loading}>
        {loading
          ? Array.from({ length: 4 }, (_, index) => <ShelfSkeleton key={index} />)
          : shelves.map((shelf) => (
            <VideoShelf
              key={shelf.id}
              shelf={shelf}
              onWatchVideo={onWatchVideo}
              onOpenCatalog={onOpenCatalog}
            />
          ))}
        {!loading && shelves.length === 0 && !error && (
          <div className="home-custom-empty">Все разделы главной скрыты. Их можно включить в настройках.</div>
        )}
      </div>
    </main>
  );
}

export function VideoShelf({ shelf, onWatchVideo, onOpenCatalog }: {
  shelf: Shelf;
  onWatchVideo: (videoId: string) => void;
  onOpenCatalog: (genre?: string) => void;
}) {
  return (
    <section className="movie-shelf">
      <header>
        <div>
          <h2>{shelf.title}</h2>
          <p>{shelf.subtitle}</p>
        </div>
        {(shelf.genre || shelf.id === "new") && (
          <button type="button" onClick={() => onOpenCatalog(shelf.genre)}>Смотреть все <ChevronRight aria-hidden="true" size={16} /></button>
        )}
      </header>

      {shelf.items.length === 0 ? (
        <div className="shelf-empty">
          {shelf.id === "continue"
            ? "Начните смотреть фильм — он появится здесь"
            : "В этой подборке пока нет фильмов"}
        </div>
      ) : (
        <div className="movie-row">
          {shelf.items.map((video) => (
            <MovieTile key={video.id} video={video} onOpen={() => onWatchVideo(video.id)} />
          ))}
        </div>
      )}
    </section>
  );
}

export function MovieTile({ video, onOpen, label }: { video: VideoListItem; onOpen: () => void; label?: string }) {
  const progress = progressPercent(video);
  return (
    <button className="movie-tile" type="button" onClick={onOpen} aria-label={`Смотреть «${video.name}»`}>
      <span className="movie-art">
        {video.preview_url
          ? <img src={video.preview_url} alt="" loading="lazy" />
          : <span className="movie-placeholder">V</span>}
        <span className="movie-shade" />
        {label && <span className="movie-kind">{label}</span>}
        {video.average_rating != null && <strong className="movie-rating"><Star aria-hidden="true" size={12} fill="currentColor" /> {video.average_rating.toFixed(1)}</strong>}
        <span className="movie-play" aria-hidden="true"><Play size={16} fill="currentColor" /></span>
        <span className="movie-copy">
          <strong>{video.name}</strong>
          <small>{video.release_year} · {video.genres.slice(0, 2).join(" · ") || formatDuration(video.duration_seconds)}</small>
        </span>
        {progress > 0 && <span className="movie-progress"><i style={{ width: `${progress}%` }} /></span>}
      </span>
    </button>
  );
}

export function ShelfSkeleton() {
  return (
    <section className="movie-shelf shelf-skeleton">
      <header><div><h2>Загружаем подборку</h2><p>Собираем фильмы для вас</p></div></header>
      <div className="movie-row">{Array.from({ length: 5 }, (_, index) => <span className="movie-tile" key={index} />)}</div>
    </section>
  );
}

function progressPercent(video: VideoListItem): number {
  if (!video.duration_seconds || video.watch_progress_seconds == null) return 0;
  return Math.min(100, Math.max(0, video.watch_progress_seconds / video.duration_seconds * 100));
}

function formatDuration(duration: number | null): string {
  if (duration == null) return "Фильм";
  const hours = Math.floor(duration / 3600);
  const minutes = Math.floor(duration % 3600 / 60);
  return hours > 0 ? `${hours} ч ${minutes} мин` : `${minutes} мин`;
}
