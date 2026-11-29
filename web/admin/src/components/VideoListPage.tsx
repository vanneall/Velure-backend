import { useEffect, useRef, useState } from "react";
import { ChevronLeft, ChevronRight, ExternalLink, Play, Star, Video } from "lucide-react";
import {
  addToWatchLater,
  clearWatchHistory,
  clearWatchLater,
  deleteVideo,
  getGenres,
  getVideos,
  getWatchHistoryVideos,
  getWatchLaterVideos,
  removeFromWatchHistory,
  removeFromWatchLater,
} from "../lib/api";
import type { Genre, VideoListItem } from "../lib/types";

interface VideoListPageProps {
  onWatchVideo: (videoId: string) => void;
  watchLaterOnly?: boolean;
  watchHistoryOnly?: boolean;
  managementMode?: boolean;
  confirmDelete?: boolean;
  initialQuery?: string;
  initialGenre?: string;
}

const PAGE_SIZE = 9;

export function VideoListPage({
  onWatchVideo,
  watchLaterOnly = false,
  watchHistoryOnly = false,
  managementMode = false,
  confirmDelete = true,
  initialQuery = "",
  initialGenre = "",
}: VideoListPageProps) {
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<VideoListItem[]>([]);
  const [hasNextPage, setHasNextPage] = useState(false);
  const [query, setQuery] = useState(initialQuery);
  const [debouncedQuery, setDebouncedQuery] = useState(initialQuery.trim().toLowerCase());
  const [selectedGenre, setSelectedGenre] = useState(initialGenre);
  const [genres, setGenres] = useState<Genre[]>([]);
  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [updatingWatchLaterId, setUpdatingWatchLaterId] = useState<string | null>(null);
  const [clearing, setClearing] = useState(false);
  const [refreshRevision, setRefreshRevision] = useState(0);
  const [error, setError] = useState("");
  const pageCache = useRef(new Map<string, VideoListItem[]>());

  useEffect(() => {
    setQuery(initialQuery);
    setDebouncedQuery(initialQuery.trim().toLowerCase());
    setSelectedGenre(initialGenre);
    setPage(0);
  }, [initialGenre, initialQuery]);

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

      const response = watchLaterOnly
        ? await getWatchLaterVideos(pageNumber, PAGE_SIZE, debouncedQuery, selectedGenre)
        : watchHistoryOnly
          ? await getWatchHistoryVideos(pageNumber * PAGE_SIZE, PAGE_SIZE, debouncedQuery, selectedGenre)
          : await getVideos(pageNumber, PAGE_SIZE, debouncedQuery, selectedGenre);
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
  }, [page, debouncedQuery, selectedGenre, refreshRevision, watchLaterOnly, watchHistoryOnly]);

  async function toggleWatchLater(video: VideoListItem) {
    setUpdatingWatchLaterId(video.id);
    setError("");
    try {
      if (video.watch_later) {
        await removeFromWatchLater(video.id);
      } else {
        await addToWatchLater(video.id);
      }

      pageCache.current.clear();
      if (watchLaterOnly && video.watch_later) {
        setItems((currentItems) => currentItems.filter((item) => item.id !== video.id));
        if (items.length === 1 && page > 0) {
          setPage((currentPage) => currentPage - 1);
        } else {
          setRefreshRevision((revision) => revision + 1);
        }
      } else {
        setItems((currentItems) => currentItems.map((item) =>
          item.id === video.id ? { ...item, watch_later: !item.watch_later } : item
        ));
      }
    } catch (updateError) {
      setError(
        updateError instanceof Error
          ? updateError.message
          : "Не удалось обновить список «Смотреть позже»",
      );
    } finally {
      setUpdatingWatchLaterId(null);
    }
  }

  async function removeVideo(video: VideoListItem) {
    const confirmed = !confirmDelete || window.confirm(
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

  async function removeHistory(video: VideoListItem) {
    setDeletingId(video.id);
    setError("");
    try {
      await removeFromWatchHistory(video.id);
      pageCache.current.clear();
      setItems((currentItems) => currentItems.filter((item) => item.id !== video.id));
      if (items.length === 1 && page > 0) {
        setPage((currentPage) => currentPage - 1);
      } else {
        setRefreshRevision((revision) => revision + 1);
      }
    } catch (removeError) {
      setError(removeError instanceof Error ? removeError.message : "Не удалось удалить запись истории");
    } finally {
      setDeletingId(null);
    }
  }

  async function clearPersonalList() {
    const listName = watchLaterOnly ? "список «Смотреть позже»" : "историю просмотров";
    const confirmed = window.confirm(
      `Очистить ${listName}?\n\nСами видео останутся в видеотеке.`,
    );
    if (!confirmed) return;

    setClearing(true);
    setError("");
    try {
      if (watchLaterOnly) {
        await clearWatchLater();
      } else {
        await clearWatchHistory();
      }
      pageCache.current.clear();
      setPage(0);
      setItems([]);
      setHasNextPage(false);
    } catch (clearError) {
      setError(clearError instanceof Error ? clearError.message : `Не удалось очистить ${listName}`);
    } finally {
      setClearing(false);
    }
  }

  return (
    <main className="page-shell catalog-page">
      <section className="page-heading catalog-heading">
        <div>
          <span className="eyebrow">{managementMode ? "Управление медиатекой" : "Личная коллекция"}</span>
          <h1>
            {watchLaterOnly ? "Смотреть позже" : watchHistoryOnly ? "История" : "Все фильмы"}
          </h1>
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
          {(watchLaterOnly || watchHistoryOnly) && (
            <button
              type="button"
              className="catalog-clear-button"
              onClick={() => void clearPersonalList()}
              disabled={clearing || loading}
            >
              {clearing
                ? "Очищаем…"
                : watchLaterOnly ? "Очистить список" : "Очистить историю"}
            </button>
          )}
        </div>
      </section>

      {!managementMode && (watchLaterOnly || watchHistoryOnly) && (
        <nav className="collection-tabs" aria-label="Моя коллекция">
          <a href="#/watch-later" className={watchLaterOnly ? "active" : ""}>Смотреть позже</a>
          <a href="#/watch-history" className={watchHistoryOnly ? "active" : ""}>История просмотров</a>
        </nav>
      )}

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className="catalog-summary">
        <span>Страница {page + 1}</span>
        <strong>{loading ? "Ищем…" : `${items.length} видео`}</strong>
      </section>

      {!loading && items.length === 0 ? (
        <section className="catalog-empty">
          <Video aria-hidden="true" size={20} />
          <h2>
            {query
              ? "Ничего не найдено"
              : watchLaterOnly
                ? "Список пока пуст"
                : watchHistoryOnly ? "История пока пуста" : "Видеотека пока пуста"}
          </h2>
          <p>
            {query
              ? "Измените запрос или перейдите на другую страницу."
              : watchLaterOnly
                ? "Добавляйте фильмы из видеотеки, чтобы вернуться к ним позже."
                : watchHistoryOnly
                  ? "Начните смотреть фильм — его позиция появится здесь автоматически."
                : "Загрузите первое видео в разделе загрузки."}
          </p>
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
                  <span className="video-card-play" aria-hidden="true"><Play size={16} fill="currentColor" /></span>
                  <span className="video-card-duration">{formatDuration(video.duration_seconds)}</span>
                </button>
                <div className="video-card-body">
                  <h2 title={video.name}>{video.name}</h2>
                  <p className="video-card-description">{video.description || "Описание не добавлено"}</p>
                  <div className="video-card-rating" aria-label={ratingLabel(video)}>
                    <Star aria-hidden="true" size={14} fill="currentColor" />
                    <strong>{video.average_rating?.toFixed(1) ?? "—"}</strong>
                    <small>{formatReviewCount(video.ratings_count ?? 0)}</small>
                  </div>
                  <div className="video-card-labels">
                    {video.genres.map((genre) => <span key={genre}>{genre}</span>)}
                  </div>
                  {video.watch_progress_seconds !== null && (
                    <div className={`video-watch-progress ${video.watch_completed ? "completed" : ""}`}>
                      <span>
                        {watchProgressLabel(video)}
                      </span>
                      <div aria-hidden="true">
                        <i style={{ width: `${watchProgressPercent(video)}%` }} />
                      </div>
                    </div>
                  )}
                  {managementMode && <dl>
                    <div><dt>Размер</dt><dd>{formatBytes(video.size_bytes)}</dd></div>
                    <div><dt>Длительность</dt><dd>{formatDuration(video.duration_seconds)}</dd></div>
                    <div><dt>Год</dt><dd>{video.release_year}</dd></div>
                    <div><dt>Возрастной рейтинг</dt><dd>{video.age_rating}</dd></div>
                  </dl>}
                  {managementMode && <code title={video.id}>{video.id}</code>}
                  <div className="card-actions">
                    <button className="card-open" type="button" onClick={() => onWatchVideo(video.id)}>
                      Открыть <ExternalLink aria-hidden="true" size={14} />
                    </button>
                    <div className="card-secondary-actions">
                      <button
                        className={`card-watch-later ${video.watch_later ? "active" : ""}`}
                        type="button"
                        onClick={() => void toggleWatchLater(video)}
                        disabled={updatingWatchLaterId !== null}
                      >
                        {updatingWatchLaterId === video.id
                          ? "Сохраняем…"
                          : video.watch_later ? "Убрать из списка" : "+ Смотреть позже"}
                      </button>
                      {!watchLaterOnly && (
                        watchHistoryOnly ? (
                          <button
                            className="card-delete"
                            type="button"
                            onClick={() => void removeHistory(video)}
                            disabled={deletingId !== null}
                          >
                            {deletingId === video.id ? "Удаляем…" : "Убрать из истории"}
                          </button>
                        ) : managementMode ? (
                        <button
                          className="card-delete"
                          type="button"
                          onClick={() => void removeVideo(video)}
                          disabled={deletingId !== null}
                        >
                          {deletingId === video.id ? "Удаляем…" : "Удалить"}
                        </button>
                        ) : null
                      )}
                    </div>
                  </div>
                </div>
              </article>
            ))}
        </section>
      )}

      <nav className="pagination" aria-label="Пагинация видео">
        <button type="button" onClick={() => setPage((value) => value - 1)} disabled={page === 0 || loading}>
          <ChevronLeft aria-hidden="true" size={16} /> Назад
        </button>
        <span>{String(page + 1).padStart(2, "0")}</span>
        <button type="button" onClick={() => setPage((value) => value + 1)} disabled={!hasNextPage || loading}>
          Вперёд <ChevronRight aria-hidden="true" size={16} />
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

function watchProgressPercent(video: VideoListItem): number {
  if (!video.duration_seconds || video.watch_progress_seconds === null) return 0;
  return Math.min(100, (video.watch_progress_seconds / video.duration_seconds) * 100);
}

function watchProgressLabel(video: VideoListItem): string {
  const position = video.watch_progress_seconds;
  if (position === null) return "";
  const finishedAtEnd = video.watch_completed
    && video.duration_seconds !== null
    && position >= Math.ceil(video.duration_seconds * 0.98);
  if (finishedAtEnd) return "Просмотрено";
  if (video.watch_completed) {
    return `Повторный просмотр · продолжить с ${formatDuration(position)}`;
  }
  return `Продолжить с ${formatDuration(position)}`;
}

function ratingLabel(video: VideoListItem): string {
  const count = video.ratings_count ?? 0;
  if (!count || video.average_rating == null) return "У видео пока нет оценок";
  return `Средняя оценка ${video.average_rating.toFixed(1)} из 10, ${formatReviewCount(count)}`;
}

function formatReviewCount(count: number): string {
  const lastTwoDigits = count % 100;
  const lastDigit = count % 10;
  const word = lastTwoDigits >= 11 && lastTwoDigits <= 19
    ? "отзывов"
    : lastDigit === 1
      ? "отзыв"
      : lastDigit >= 2 && lastDigit <= 4 ? "отзыва" : "отзывов";
  return `${count} ${word}`;
}
