import { useEffect, useMemo, useRef, useState } from "react";
import { getVideos } from "../lib/api";
import type { VideoListItem } from "../lib/types";

interface VideoListPageProps {
  onWatchVideo: (videoId: string) => void;
}

const PAGE_SIZE = 9;

export function VideoListPage({ onWatchVideo }: VideoListPageProps) {
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<VideoListItem[]>([]);
  const [hasNextPage, setHasNextPage] = useState(false);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const pageCache = useRef(new Map<number, VideoListItem[]>());

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    async function loadPage(pageNumber: number): Promise<VideoListItem[]> {
      const cachedPage = pageCache.current.get(pageNumber);
      if (cachedPage) return cachedPage;

      const response = await getVideos(pageNumber, PAGE_SIZE);
      pageCache.current.set(pageNumber, response.items);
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
  }, [page]);

  const visibleItems = useMemo(() => {
    const normalizedQuery = query.trim().toLowerCase();
    if (!normalizedQuery) return items;
    return items.filter((item) =>
      item.name.toLowerCase().includes(normalizedQuery) ||
      item.id.toLowerCase().includes(normalizedQuery),
    );
  }, [items, query]);

  return (
    <main className="page-shell catalog-page">
      <section className="page-heading catalog-heading">
        <div>
          <span className="eyebrow">Media library</span>
          <h1>Видео</h1>
        </div>
        <div className="catalog-tools">
          <label htmlFor="video-search">Поиск на странице</label>
          <input
            id="video-search"
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Название или ID"
          />
        </div>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className="catalog-summary">
        <span>Страница {page + 1}</span>
        <strong>{loading ? "Загружаем…" : `${visibleItems.length} видео`}</strong>
      </section>

      {!loading && visibleItems.length === 0 ? (
        <section className="catalog-empty">
          <span aria-hidden="true">□</span>
          <h2>{query ? "Ничего не найдено" : "Видеотека пока пуста"}</h2>
          <p>{query ? "Измените запрос или перейдите на другую страницу." : "Загрузите первое видео в разделе загрузки."}</p>
        </section>
      ) : (
        <section className="video-grid" aria-busy={loading}>
          {loading
            ? Array.from({ length: 6 }, (_, index) => <div className="video-card skeleton" key={index} />)
            : visibleItems.map((video, index) => (
              <article className="video-card" key={video.id}>
                <button className="video-card-preview" type="button" onClick={() => onWatchVideo(video.id)}>
                  <span className="video-card-index">{String(page * PAGE_SIZE + index + 1).padStart(2, "0")}</span>
                  <span className="video-card-play" aria-hidden="true">▶</span>
                  <span className="video-card-duration">{formatDuration(video.duration_seconds)}</span>
                </button>
                <div className="video-card-body">
                  <h2 title={video.name}>{video.name}</h2>
                  <dl>
                    <div><dt>Размер</dt><dd>{formatBytes(video.size_bytes)}</dd></div>
                    <div><dt>Duration</dt><dd>{formatDuration(video.duration_seconds)}</dd></div>
                  </dl>
                  <code title={video.id}>{video.id}</code>
                  <button className="card-open" type="button" onClick={() => onWatchVideo(video.id)}>
                    Открыть видео <span aria-hidden="true">↗</span>
                  </button>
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
