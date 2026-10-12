import { useEffect, useRef, useState } from "react";
import { deleteVideo, getGenres, getVideos } from "../lib/api";
import type { Genre, VideoListItem } from "../lib/types";

interface VideoListPageProps {
  onWatchVideo: (videoId: string) => void;
}

const PAGE_SIZE = 9;

export function VideoListPage({ onWatchVideo }: VideoListPageProps) {
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<VideoListItem[]>([]);
  const [hasNextPage, setHasNextPage] = useState(false);
  const [query, setQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [selectedGenre, setSelectedGenre] = useState("");
  const [genres, setGenres] = useState<Genre[]>([]);
  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [refreshRevision, setRefreshRevision] = useState(0);
  const [error, setError] = useState("");
  const pageCache = useRef(new Map<string, VideoListItem[]>());

  useEffect(() => {
    getGenres()
      .then((response) => setGenres(response.items))
      .catch(() => setGenres([]));
  }, []);

  useEffect(() => {
    const timeout = window.setTimeout(
      () => setDebouncedQuery(query.trim().toLowerCase()),
      300,
    );
    return () => window.clearTimeout(timeout);
  }, [query]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    async function loadPage(pageNumber: number): Promise<VideoListItem[]> {
      const cacheKey = `${debouncedQuery}:${selectedGenre}:${pageNumber}`;
      const cachedPage = pageCache.current.get(cacheKey);
      if (cachedPage) return cachedPage;

      const response = await getVideos(pageNumber, PAGE_SIZE, debouncedQuery, selectedGenre);
      pageCache.current.set(cacheKey, response.items);
      return response.items;
    }

    loadPage(page)
      .then(async (pageItems) => {
        if (!active) return;
        setItems(pageItems);

        if (pageItems.length < PAGE_SIZE) {
          setHasNextPage(false);
          return;
        }

        const nextPageItems = await loadPage(page + 1);
        if (active) setHasNextPage(nextPageItems.length > 0);
      })
      .catch((loadError: unknown) => {
        if (!active) return;
        setError(loadError instanceof Error ? loadError.message : "Не удалось загрузить видео");
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [page, debouncedQuery, selectedGenre, refreshRevision]);

  async function removeVideo(video: VideoListItem) {
    const confirmed = window.confirm(
      `Удалить видео «${video.name}»?\n\nID: ${video.id}\n\nЭто действие нельзя отменить.`,
    );
    if (!confirmed) return;

    setDeletingId(video.id);
    setError("");
    try {
      await deleteVideo(video.id);
      pageCache.current.clear();
      setItems((currentItems) => currentItems.filter((item) => item.id !== video.id));
      if (items.length === 1 && page > 0) {
        setPage((currentPage) => currentPage - 1);
      } else {
        setRefreshRevision((revision) => revision + 1);
      }
    } catch (deleteError) {
      setError(deleteError instanceof Error ? deleteError.message : "Не удалось удалить видео");
    } finally {
      setDeletingId(null);
    }
  }

  return (
    <main className="page-shell catalog-page">
      <section className="page-heading catalog-heading">
        <div>
          <span className="eyebrow">Media library</span>
          <h1>Видео</h1>
        </div>
        <div className="catalog-tools">
          <label>
            <span>Поиск по названию</span>
            <input
              id="video-search"
              type="search"
              value={query}
              onChange={(event) => {
                setQuery(event.target.value);
                setPage(0);
              }}
              placeholder="Название видео"
            />
          </label>
          <label>
            <span>Жанр</span>
            <select
              value={selectedGenre}
              onChange={(event) => {
                setSelectedGenre(event.target.value);
                setPage(0);
              }}
            >
              <option value="">Все жанры</option>
              {genres.map((genre) => (
                <option value={genre.name} key={genre.id}>{genre.name}</option>
              ))}
            </select>
          </label>
        </div>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className="catalog-summary">
        <span>Страница {page + 1}</span>
        <strong>{loading ? "Ищем…" : `${items.length} видео`}</strong>
      </section>

      {!loading && items.length === 0 ? (
        <section className="catalog-empty">
          <span aria-hidden="true">□</span>
          <h2>{query ? "Ничего не найдено" : "Видеотека пока пуста"}</h2>
          <p>{query ? "Измените запрос или перейдите на другую страницу." : "Загрузите первое видео в разделе загрузки."}</p>
        </section>
      ) : (
        <section className="video-grid" aria-busy={loading}>
          {loading
            ? Array.from({ length: 6 }, (_, index) => <div className="video-card skeleton" key={index} />)
            : items.map((video, index) => (
              <article className="video-card" key={video.id}>
                <button className="video-card-preview" type="button" onClick={() => onWatchVideo(video.id)}>
                  {video.preview_url && (
                    <img src={video.preview_url} alt="" loading="lazy" />
                  )}
                  <span className="video-card-index">{String(page * PAGE_SIZE + index + 1).padStart(2, "0")}</span>
                  <span className="video-card-play" aria-hidden="true">▶</span>
                  <span className="video-card-duration">{formatDuration(video.duration_seconds)}</span>
                </button>
                <div className="video-card-body">
                  <h2 title={video.name}>{video.name}</h2>
                  <p className="video-card-description">{video.description || "Описание не добавлено"}</p>
                  <div className="video-card-labels">
                    {video.genres.map((genre) => <span key={genre}>{genre}</span>)}
                  </div>
                  <dl>
                    <div><dt>Размер</dt><dd>{formatBytes(video.size_bytes)}</dd></div>
                    <div><dt>Duration</dt><dd>{formatDuration(video.duration_seconds)}</dd></div>
                    <div><dt>Год</dt><dd>{video.release_year}</dd></div>
                    <div><dt>Возрастной рейтинг</dt><dd>{video.age_rating}</dd></div>
                  </dl>
                  <code title={video.id}>{video.id}</code>
                  <div className="card-actions">
                    <button className="card-open" type="button" onClick={() => onWatchVideo(video.id)}>
                      Открыть <span aria-hidden="true">↗</span>
                    </button>
                    <button
                      className="card-delete"
                      type="button"
                      onClick={() => void removeVideo(video)}
                      disabled={deletingId !== null}
                    >
                      {deletingId === video.id ? "Удаляем…" : "Удалить"}
                    </button>
                  </div>
                </div>
              </article>
            ))}
        </section>
      )}

      <nav className="pagination" aria-label="Пагинация видео">
        <button type="button" onClick={() => setPage((value) => value - 1)} disabled={page === 0 || loading}>
          ← Назад
        </button>
        <span>{String(page + 1).padStart(2, "0")}</span>
        <button type="button" onClick={() => setPage((value) => value + 1)} disabled={!hasNextPage || loading}>
          Вперёд →
        </button>
      </nav>
    </main>
  );
}

function formatDuration(duration: number | null): string {
  if (duration === null) return "—";
  const hours = Math.floor(duration / 3600);
  const minutes = Math.floor((duration % 3600) / 60);
  const seconds = duration % 60;
  return hours > 0
    ? `${hours}:${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`
    : `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

function formatBytes(bytes: number): string {
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`;
}
