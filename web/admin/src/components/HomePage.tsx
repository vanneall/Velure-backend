import { useEffect, useMemo, useRef, useState } from "react";
import { Play, Star } from "lucide-react";
import { getContinueWatchingVideos, getNewestVideos, getRecentTeasers, getVideo, getVideos } from "../lib/api";
import type { TeaserListItem, VideoListItem } from "../lib/types";
import type { Preferences } from "../lib/preferences";
import { FilmCover } from "./FilmCover";
import { TeaserPlayer } from "./TeaserPlayer";

interface HomePageProps {
  isActive?: boolean;
  query?: string;
  selectedGenre?: string;
  onWatchVideo: (videoId: string) => void;
  onOpenCatalog: (genre?: string) => void;
  preferences: Preferences;
}

export interface Shelf {
  id: string;
  title: string;
  items: VideoListItem[];
}

const HOME_PAGE_SIZE = 20;

export function HomePage({ isActive = true, query = "", selectedGenre = "", onWatchVideo, preferences }: HomePageProps) {
  const [continueWatching, setContinueWatching] = useState<VideoListItem[]>([]);
  const [newest, setNewest] = useState<VideoListItem[]>([]);
  const [catalog, setCatalog] = useState<VideoListItem[]>([]);
  const [teasers, setTeasers] = useState<TeaserListItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [loadingMore, setLoadingMore] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const loadMoreRef = useRef<HTMLDivElement>(null);
  const nextOffsetRef = useRef(HOME_PAGE_SIZE);
  const requestKeyRef = useRef(0);
  const loadingMoreRef = useRef(false);


  useEffect(() => {
    if (!isActive) return;
    let active = true;
    requestKeyRef.current += 1;
    nextOffsetRef.current = HOME_PAGE_SIZE;
    loadingMoreRef.current = false;
    setLoadingMore(false);
    setHasMore(false);
    setLoading(true);
    setError("");

    Promise.all([
      query || selectedGenre ? Promise.resolve({ items: [] }) : getContinueWatchingVideos(20, 0),
      query || selectedGenre ? Promise.resolve({ items: [] }) : getNewestVideos(10, 0),
      getVideos(query || selectedGenre ? 100 : HOME_PAGE_SIZE, 0, query, selectedGenre),
      query || selectedGenre ? Promise.resolve({ items: [] as TeaserListItem[] }) : getRecentTeasers(100).catch(() => ({ items: [] as TeaserListItem[] })),
    ]).then(([continueResponse, newestResponse, catalogResponse, teaserResponse]) => {
      if (!active) return;
      setContinueWatching(continueResponse.items);
      setNewest(newestResponse.items);
      setCatalog(catalogResponse.items);
      const playableTeasers = teaserResponse.items.filter((teaser) => teaser.source_type === "S3" && Boolean(teaser.teaser_video_id)).slice(0, 10);
      setTeasers(playableTeasers);
      void Promise.all(playableTeasers.map(async (teaser) => {
        try {
          const film = await getVideo(teaser.film_id);
          return { ...teaser, description: film.description };
        } catch {
          return teaser;
        }
      })).then((withDescriptions) => { if (active) setTeasers(withDescriptions); });
      setHasMore(!query && !selectedGenre && catalogResponse.items.length === HOME_PAGE_SIZE);
    }).catch((loadError: unknown) => {
      if (!active) return;
      setError(loadError instanceof Error ? loadError.message : "Не удалось загрузить главную страницу");
    }).finally(() => {
      if (active) setLoading(false);
    });

    return () => { active = false; };
  }, [isActive, query, selectedGenre]);

  useEffect(() => {
    const target = loadMoreRef.current;
    if (!target || loading || loadingMore || !hasMore || error || query || selectedGenre) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting || loadingMoreRef.current) return;
      loadingMoreRef.current = true;
      observer.disconnect();
      setLoadingMore(true);
      const requestKey = requestKeyRef.current;
      getVideos(HOME_PAGE_SIZE, nextOffsetRef.current)
        .then((response) => {
          if (requestKey !== requestKeyRef.current) return;
          nextOffsetRef.current += HOME_PAGE_SIZE;
          setCatalog((current) => {
            const existingIds = new Set(current.map((video) => video.id));
            return [...current, ...response.items.filter((video) => !existingIds.has(video.id))];
          });
          setHasMore(response.items.length === HOME_PAGE_SIZE);
        })
        .catch((cause: unknown) => {
          if (requestKey === requestKeyRef.current) setError(cause instanceof Error ? cause.message : "Не удалось загрузить фильмы");
        })
        .finally(() => {
          if (requestKey === requestKeyRef.current) {
            loadingMoreRef.current = false;
            setLoadingMore(false);
          }
        });
    }, { rootMargin: "320px 0px" });
    observer.observe(target);
    return () => observer.disconnect();
  }, [catalog.length, error, hasMore, loading, loadingMore, query, selectedGenre]);

  const shelves = useMemo<Shelf[]>(() => {
    if (query || selectedGenre) {
      const title = query
        ? `Результаты поиска: «${query}»`
        : selectedGenre;
      return [{
        id: "filtered",
        title,
        items: catalog,
      }];
    }

    return [
      ...(preferences.showNewest ? [{ id: "new", title: "Новинки", items: newest }] : []),
      ...(preferences.showContinue ? [{ id: "continue", title: "Продолжить просмотр", items: continueWatching }] : []),
      { id: "all", title: "Все фильмы", items: catalog },
    ];
  }, [catalog, continueWatching, newest, query, selectedGenre, preferences.showContinue, preferences.showNewest]);

  return (
    <main className={`home-page ${isActive && !query && !selectedGenre && teasers.length > 0 ? "has-teaser" : ""}`}>
      {error && <div className="alert error home-error">{error}</div>}
      {isActive && !query && !selectedGenre && teasers.length > 0 && <TeaserPlayer teasers={teasers} onWatchVideo={onWatchVideo} />}

      <div className="home-shelves" aria-busy={loading}>
        {loading
          ? Array.from({ length: 3 }, (_, index) => <ShelfSkeleton key={index} />)
          : shelves.map((shelf) => (
            <VideoShelf
              key={shelf.id}
              shelf={shelf}
              onWatchVideo={onWatchVideo}
            />
          ))}
        {!loading && !query && !selectedGenre && hasMore && (
          <div ref={loadMoreRef} className="home-load-more" aria-live="polite">
            {loadingMore ? "Загружаем фильмы…" : ""}
          </div>
        )}
        {!loading && shelves.length === 0 && !error && (
          <div className="home-custom-empty">Все разделы главной скрыты. Их можно включить в настройках.</div>
        )}
      </div>
    </main>
  );
}

export function VideoShelf({ shelf, onWatchVideo }: {
  shelf: Shelf;
  onWatchVideo: (videoId: string) => void;
  onOpenCatalog?: (genre?: string) => void;
}) {
  return (
    <section className="movie-shelf">
      <header>
        <div>
          <h2>{shelf.title}</h2>
        </div>
      </header>

      {shelf.items.length === 0 ? (
        <div className="shelf-empty">
          {shelf.id === "continue"
            ? "Начните смотреть фильм — он появится здесь"
            : "В этой подборке пока нет фильмов"}
        </div>
      ) : (
        <div className={shelf.id === "all" ? "movie-row movie-grid" : "movie-row"}>
          {shelf.items.map((video) => (
            <MovieTile key={video.id} video={video} onOpen={() => onWatchVideo(video.id)} continueWatching={shelf.id === "continue"} />
          ))}
        </div>
      )}
    </section>
  );
}

export function MovieTile({ video, onOpen, label, continueWatching = false }: { video: VideoListItem; onOpen: () => void; label?: string; continueWatching?: boolean }) {
  const progress = continueWatching ? progressPercent(video) : 0;
  return (
    <button className={`movie-tile ${continueWatching ? "movie-tile-landscape" : "movie-tile-portrait"}`} type="button" onClick={onOpen} aria-label={`Смотреть «${video.name}»`}>
      <span className={`movie-art ${continueWatching ? "movie-art-landscape" : "movie-art-portrait"}`}>
        {continueWatching && video.preview_url
          ? <img src={video.preview_url} alt="" loading="lazy" />
          : <FilmCover url={continueWatching ? null : video.film_cover_url} />}
        <span className="movie-shade" />
        {continueWatching && label && <span className="movie-kind">{label}</span>}
        {continueWatching && video.average_rating != null && <strong className="movie-rating"><Star aria-hidden="true" size={12} fill="currentColor" /> {video.average_rating.toFixed(1)}</strong>}
        {continueWatching && <span className="movie-play" aria-hidden="true"><Play size={16} fill="currentColor" /></span>}
        <span className="movie-copy">
          <strong>{video.name}</strong>
          <small>{continueWatching ? `${video.release_year} · ${video.genres.slice(0, 2).join(" · ") || formatDuration(video.duration_seconds)}` : video.release_year}</small>
        </span>
        {progress > 0 && <span className="movie-progress"><i style={{ width: `${progress}%` }} /></span>}
      </span>
    </button>
  );
}

export function ShelfSkeleton() {
  return (
    <section className="movie-shelf shelf-skeleton">
      <header><div><h2>Загружаем подборку</h2></div></header>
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
