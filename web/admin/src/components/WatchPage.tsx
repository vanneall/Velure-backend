import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import Hls from "hls.js";
import {
  addToWatchLater,
  deleteVideoReview,
  deleteVideo,
  getPlaybackUrl,
  getVideo,
  getVideoReviews,
  removeFromWatchLater,
  saveVideoReview,
  updateWatchProgress,
  updateVideoMetadata,
  type PlaybackUrlResponse,
} from "../lib/api";
import type { VideoMetadata, VideoMetadataInput, VideoReview } from "../lib/types";
import { metadataFromVideo } from "../lib/videoMetadata";
import { VideoMetadataForm } from "./VideoMetadataForm";

interface WatchPageProps {
  initialVideoId: string;
  currentUserId?: string;
  onDeleted: () => void;
}

const REVIEW_PAGE_SIZE = 5;

export function WatchPage({ initialVideoId, currentUserId, onDeleted }: WatchPageProps) {
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [playback, setPlayback] = useState<PlaybackUrlResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [idCopied, setIdCopied] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [updatingWatchLater, setUpdatingWatchLater] = useState(false);
  const [metadataDraft, setMetadataDraft] = useState<VideoMetadataInput | null>(null);
  const [savingMetadata, setSavingMetadata] = useState(false);
  const [reviews, setReviews] = useState<VideoReview[]>([]);
  const [reviewPage, setReviewPage] = useState(0);
  const [hasNextReviewPage, setHasNextReviewPage] = useState(false);
  const [reviewsLoading, setReviewsLoading] = useState(false);
  const [reviewRevision, setReviewRevision] = useState(0);
  const [reviewRating, setReviewRating] = useState(0);
  const [reviewComment, setReviewComment] = useState("");
  const [savingReview, setSavingReview] = useState(false);
  const [deletingReview, setDeletingReview] = useState(false);
  const [reviewError, setReviewError] = useState("");
  const [reviewNotice, setReviewNotice] = useState("");
  const videoRef = useRef<HTMLVideoElement>(null);
  const lastSavedPositionRef = useRef(0);
  const restoredPositionRef = useRef(false);

  useEffect(() => {
    void loadVideo(initialVideoId);
  }, [initialVideoId]);

  useEffect(() => {
    if (!video?.id) return;

    let active = true;
    setReviewsLoading(true);
    setReviewError("");

    void getVideoReviews(video.id, reviewPage, REVIEW_PAGE_SIZE)
      .then(async (response) => {
        if (!active) return;
        setReviews(response.items);

        if (response.items.length < REVIEW_PAGE_SIZE) {
          setHasNextReviewPage(false);
          return;
        }

        const nextPage = await getVideoReviews(video.id, reviewPage + 1, REVIEW_PAGE_SIZE);
        if (active) setHasNextReviewPage(nextPage.items.length > 0);
      })
      .catch((loadError: unknown) => {
        if (active) {
          setReviewError(loadError instanceof Error ? loadError.message : "Не удалось загрузить отзывы");
        }
      })
      .finally(() => {
        if (active) setReviewsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [video?.id, reviewPage, reviewRevision]);

  useEffect(() => () => {
    const player = videoRef.current;
    if (video && player && player.currentTime > 0) {
      void updateWatchProgress(video.id, player.currentTime, true);
    }
  }, [video?.id]);

  useEffect(() => {
    if (video?.status !== "PROCESSING") return;

    const poll = window.setInterval(async () => {
      try {
        const refreshed = await getVideo(video.id);
        setVideo(refreshed);
        setMetadataDraft(metadataFromVideo(refreshed));
        if (refreshed.status === "READY") {
          setPlayback(await getPlaybackUrl(refreshed.id));
        }
      } catch (pollError) {
        setError(pollError instanceof Error ? pollError.message : "Не удалось обновить статус");
      }
    }, 3000);

    return () => window.clearInterval(poll);
  }, [video?.id, video?.status]);

  useEffect(() => {
    const player = videoRef.current;
    if (!player || !playback) return;

    let hls: Hls | null = null;
    let manifestUrl: string | null = null;
    let fallbackActivated = false;
    let disposed = false;
    let readinessTimer: number | null = null;

    const clearReadinessTimer = () => {
      if (readinessTimer !== null) {
        window.clearTimeout(readinessTimer);
        readinessTimer = null;
      }
    };
    const markReady = () => {
      clearReadinessTimer();
    };
    const armReadinessTimer = () => {
      clearReadinessTimer();
      readinessTimer = window.setTimeout(() => {
        activateFallback("HLS-поток не начал воспроизводиться вовремя.");
      }, 12_000);
    };
    const activateFallback = (reason: string) => {
      if (disposed || fallbackActivated) return;
      if (!playback.playback_url) {
        setError(`${reason} MP4 fallback недоступен.`);
        return;
      }

      fallbackActivated = true;
      clearReadinessTimer();
      hls?.destroy();
      hls = null;
      if (manifestUrl) {
        URL.revokeObjectURL(manifestUrl);
        manifestUrl = null;
      }
      player.src = playback.playback_url;
      player.load();
      readinessTimer = window.setTimeout(() => {
        if (!disposed && player.readyState < HTMLMediaElement.HAVE_METADATA) {
          setError(`${reason} Не удалось загрузить и исходный MP4-файл.`);
        }
      }, 12_000);
    };
    const handleMediaError = () => {
      const reason = player.error?.message || "Браузер не смог декодировать HLS-поток.";
      activateFallback(reason);
    };

    player.addEventListener("loadedmetadata", markReady);
    player.addEventListener("canplay", markReady);
    player.addEventListener("error", handleMediaError);
    armReadinessTimer();

    if (playback.playback_type === "HLS" && playback.playlist) {
      manifestUrl = URL.createObjectURL(
        new Blob([playback.playlist], { type: "application/vnd.apple.mpegurl" }),
      );
      if (player.canPlayType("application/vnd.apple.mpegurl")) {
        player.src = manifestUrl;
      } else if (Hls.isSupported()) {
        const startPosition = resumePosition(video) ?? -1;
        hls = new Hls({
          manifestLoadingTimeOut: 10_000,
          fragLoadingTimeOut: 15_000,
          startPosition: startPosition > 0 ? startPosition : -1,
        });
        hls.loadSource(manifestUrl);
        hls.attachMedia(player);
        hls.on(Hls.Events.ERROR, (_event, data) => {
          if (data.fatal) {
            activateFallback(`Ошибка HLS: ${data.details}.`);
          }
        });
      } else {
        activateFallback("Этот браузер не поддерживает HLS.");
      }
    } else if (playback.playback_url) {
      player.src = playback.playback_url;
    } else {
      setError("Backend не вернул источник видео.");
    }

    return () => {
      disposed = true;
      clearReadinessTimer();
      player.removeEventListener("loadedmetadata", markReady);
      player.removeEventListener("canplay", markReady);
      player.removeEventListener("error", handleMediaError);
      player.pause();
      player.removeAttribute("src");
      player.load();
      hls?.destroy();
      if (manifestUrl) URL.revokeObjectURL(manifestUrl);
    };
  }, [playback]);

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      const target = event.target as HTMLElement | null;
      if (
        target?.matches("input, textarea, button, [contenteditable='true']") ||
        !videoRef.current
      ) {
        return;
      }

      if (event.key === "ArrowLeft") {
        event.preventDefault();
        seekBy(-10);
      } else if (event.key === "ArrowRight") {
        event.preventDefault();
        seekBy(10);
      } else if (event.code === "Space") {
        event.preventDefault();
        void togglePlayback();
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, []);

  async function togglePlayback() {
    const player = videoRef.current;
    if (!player) {
      return;
    }

    if (player.paused || player.ended) {
      restoreSavedPosition(player, true);
      await player.play();
      restoreSavedPosition(player, true);
    } else {
      player.pause();
    }
  }

  function seekBy(seconds: number) {
    const player = videoRef.current;
    if (!player) {
      return;
    }

    const videoDuration = Number.isFinite(player.duration) ? player.duration : 0;
    const nextTime = Math.min(videoDuration, Math.max(0, player.currentTime + seconds));
    player.currentTime = nextTime;
    setCurrentTime(nextTime);
  }

  function seekTo(event: ChangeEvent<HTMLInputElement>) {
    const player = videoRef.current;
    if (!player) {
      return;
    }

    const nextTime = Number(event.target.value);
    player.currentTime = nextTime;
    setCurrentTime(nextTime);
  }

  function handleLoadedMetadata(player: HTMLVideoElement) {
    if (Number.isFinite(player.duration)) setDuration(player.duration);
    restoreSavedPosition(player);
  }

  function restoreSavedPosition(player: HTMLVideoElement, force = false) {
    if ((restoredPositionRef.current && !force) || !video) return;

    const savedPosition = resumePosition(video, player.duration);
    if (!savedPosition) {
      restoredPositionRef.current = true;
      return;
    }

    const seekableEnd = player.seekable.length > 0
      ? player.seekable.end(player.seekable.length - 1)
      : 0;
    const timelineEnd = Number.isFinite(player.duration) && player.duration > 0
      ? player.duration
      : seekableEnd;
    if (timelineEnd <= 0) return;

    const targetPosition = Math.min(savedPosition, Math.max(0, timelineEnd - 0.1));
    if (targetPosition <= 0) return;

    try {
      player.currentTime = targetPosition;
      setCurrentTime(targetPosition);
      lastSavedPositionRef.current = targetPosition;
      restoredPositionRef.current = true;
    } catch {
      // HLS may expose metadata before its seekable timeline; canplay retries this.
    }
  }

  function handleTimeUpdate(player: HTMLVideoElement) {
    setCurrentTime(player.currentTime);
    if (
      player.currentTime > 0
      && Math.abs(player.currentTime - lastSavedPositionRef.current) >= 5
    ) {
      void saveWatchPosition(player.currentTime);
    }
  }

  async function saveWatchPosition(position: number, force = false) {
    if (!video || position <= 0) return;
    const seconds = Math.floor(position);
    if (seconds <= 0) return;
    if (!force && Math.abs(seconds - lastSavedPositionRef.current) < 5) return;

    lastSavedPositionRef.current = seconds;
    try {
      const progress = await updateWatchProgress(video.id, seconds);
      setVideo((currentVideo) => currentVideo ? {
        ...currentVideo,
        watch_progress_seconds: progress.position_seconds,
        watch_completed: progress.completed,
        watch_updated_at: progress.updated_at,
      } : currentVideo);
    } catch {
      // Playback must not stop when a background progress update temporarily fails.
    }
  }

  async function copyVideoId() {
    if (!initialVideoId) {
      return;
    }

    try {
      await navigator.clipboard.writeText(initialVideoId);
      setIdCopied(true);
      window.setTimeout(() => setIdCopied(false), 1800);
    } catch {
      setError("Не удалось скопировать ID видео.");
    }
  }

  async function loadVideo(videoId: string) {
    const normalizedVideoId = videoId.trim();
    if (!normalizedVideoId) {
      setError("Выберите видео в каталоге.");
      return;
    }

    if (!isUuid(normalizedVideoId)) {
      setError("В ссылке указан некорректный ID видео.");
      return;
    }

    setLoading(true);
    setError("");
    setVideo(null);
    setPlayback(null);
    setCurrentTime(0);
    setDuration(0);
    setIsPlaying(false);
    lastSavedPositionRef.current = 0;
    restoredPositionRef.current = false;

    try {
      const metadata = await getVideo(normalizedVideoId);
      setVideo(metadata);
      setMetadataDraft(metadataFromVideo(metadata));
      setReviewRating(metadata.user_rating ?? 0);
      setReviewComment(metadata.user_review_comment ?? "");
      setReviewPage(0);
      setReviewNotice("");
      setReviewError("");

      if (metadata.status === "READY") {
        const playback = await getPlaybackUrl(metadata.id);
        setPlayback(playback);
      }
    } catch (loadError) {
      setError(
        loadError instanceof Error
          ? loadError.message
          : "Не удалось получить видео",
      );
    } finally {
      setLoading(false);
    }
  }

  async function removeVideo() {
    if (!video) return;

    const confirmed = window.confirm(
      `Удалить видео «${video.original_name}»?\n\nID: ${video.id}\n\nЭто действие нельзя отменить.`,
    );
    if (!confirmed) return;

    setDeleting(true);
    setError("");
    try {
      videoRef.current?.pause();
      await deleteVideo(video.id);
      onDeleted();
    } catch (deleteError) {
      setError(deleteError instanceof Error ? deleteError.message : "Не удалось удалить видео");
      setDeleting(false);
    }
  }

  async function toggleWatchLater() {
    if (!video) return;

    setUpdatingWatchLater(true);
    setError("");
    try {
      if (video.watch_later) {
        await removeFromWatchLater(video.id);
      } else {
        await addToWatchLater(video.id);
      }
      setVideo((currentVideo) => currentVideo
        ? { ...currentVideo, watch_later: !currentVideo.watch_later }
        : currentVideo
      );
    } catch (updateError) {
      setError(
        updateError instanceof Error
          ? updateError.message
          : "Не удалось обновить список «Смотреть позже»",
      );
    } finally {
      setUpdatingWatchLater(false);
    }
  }

  async function saveMetadata() {
    if (!video || !metadataDraft) return;
    if (!metadataDraft.title.trim()) {
      setError("Укажите название видео.");
      return;
    }

    setSavingMetadata(true);
    setError("");
    try {
      const updatedVideo = await updateVideoMetadata(video.id, metadataDraft);
      setVideo(updatedVideo);
      setMetadataDraft(metadataFromVideo(updatedVideo));
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Не удалось сохранить метаданные");
    } finally {
      setSavingMetadata(false);
    }
  }

  async function submitReview(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!video) return;
    if (reviewRating < 1 || reviewRating > 5) {
      setReviewError("Выберите оценку от 1 до 5.");
      return;
    }

    setSavingReview(true);
    setReviewError("");
    setReviewNotice("");
    try {
      const savedReview = await saveVideoReview(video.id, reviewRating, reviewComment);
      setReviewRating(savedReview.rating);
      setReviewComment(savedReview.comment ?? "");
      const refreshedVideo = await getVideo(video.id);
      setVideo(refreshedVideo);
      setReviewPage(0);
      setReviewRevision((revision) => revision + 1);
      setReviewNotice(video.user_rating === null ? "Отзыв опубликован." : "Отзыв обновлён.");
    } catch (saveError) {
      setReviewError(saveError instanceof Error ? saveError.message : "Не удалось сохранить отзыв");
    } finally {
      setSavingReview(false);
    }
  }

  async function removeOwnReview() {
    if (!video?.user_rating) return;
    if (!window.confirm("Удалить вашу оценку и комментарий к этому видео?")) return;

    setDeletingReview(true);
    setReviewError("");
    setReviewNotice("");
    try {
      await deleteVideoReview(video.id);
      const refreshedVideo = await getVideo(video.id);
      setVideo(refreshedVideo);
      setReviewRating(0);
      setReviewComment("");
      setReviewPage(0);
      setReviewRevision((revision) => revision + 1);
      setReviewNotice("Отзыв удалён.");
    } catch (deleteError) {
      setReviewError(deleteError instanceof Error ? deleteError.message : "Не удалось удалить отзыв");
    } finally {
      setDeletingReview(false);
    }
  }

  return (
    <main className="page-shell">
      <section className="page-heading watch-heading">
        <div>
          <span className="eyebrow">Playback inspection</span>
          <h1>{video?.original_name ?? "Просмотр видео"}</h1>
          {initialVideoId && (
            <button
              type="button"
              className={`watch-video-id ${idCopied ? "copied" : ""}`}
              onClick={() => void copyVideoId()}
              title="Скопировать ID видео"
            >
              <span>ID видео</span>
              <code>{initialVideoId}</code>
              <strong aria-live="polite">{idCopied ? "Скопировано" : "Копировать"}</strong>
            </button>
          )}
          {video && (
            <div className="watch-rating-summary" aria-label={ratingSummaryLabel(video)}>
              <span aria-hidden="true">★</span>
              <strong>{video.average_rating?.toFixed(1) ?? "—"}</strong>
              <small>{formatReviewCount(video.ratings_count)}</small>
            </div>
          )}
        </div>
        <div className="watch-heading-actions">
          {loading && <span className="watch-loading">Загружаем видео…</span>}
          {video && (
            <>
              <button
                type="button"
                className={`button watch-later-button ${video.watch_later ? "active" : ""}`}
                onClick={() => void toggleWatchLater()}
                disabled={updatingWatchLater || deleting}
              >
                {updatingWatchLater
                  ? "Сохраняем…"
                  : video.watch_later ? "✓ В списке" : "+ Смотреть позже"}
              </button>
              <button
                type="button"
                className="button watch-delete-button"
                onClick={() => void removeVideo()}
                disabled={deleting || video.status === "PROCESSING"}
                title={video.status === "PROCESSING" ? "Дождитесь завершения HLS-обработки" : undefined}
              >
                {deleting ? "Удаляем…" : "Удалить видео"}
              </button>
            </>
          )}
        </div>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className={`player-shell ${playback ? "loaded" : ""}`}>
        {playback ? (
          <video
            ref={videoRef}
            preload="metadata"
            onClick={() => void togglePlayback()}
            onLoadedMetadata={(event) => handleLoadedMetadata(event.currentTarget)}
            onLoadedData={(event) => restoreSavedPosition(event.currentTarget)}
            onCanPlay={(event) => restoreSavedPosition(event.currentTarget)}
            onDurationChange={(event) => {
              if (Number.isFinite(event.currentTarget.duration)) {
                setDuration(event.currentTarget.duration);
              }
              restoreSavedPosition(event.currentTarget);
            }}
            onTimeUpdate={(event) => handleTimeUpdate(event.currentTarget)}
            onPlay={() => setIsPlaying(true)}
            onPause={(event) => {
              setIsPlaying(false);
              void saveWatchPosition(event.currentTarget.currentTime, true);
            }}
            onEnded={(event) => {
              setIsPlaying(false);
              void saveWatchPosition(event.currentTarget.duration, true);
            }}
          />
        ) : (
          <div className="player-empty">
            <span className="play-symbol" aria-hidden="true">▶</span>
            <strong>{video ? statusMessage(video.status) : "Видео появится здесь"}</strong>
            <p>
              {video
                ? "Метаданные доступны, но ссылка на воспроизведение ещё не выдана."
                : loading
                  ? "Получаем метаданные и временную ссылку из MinIO."
                  : "Выберите готовое видео в каталоге."}
            </p>
          </div>
        )}
      </section>

      {playback && (
        <section className="seek-controls" aria-label="Перемотка видео">
          <button
            type="button"
            className="seek-button"
            onClick={() => seekBy(-10)}
            aria-label="Перемотать на 10 секунд назад"
            title="Назад на 10 секунд (←)"
          >
            <span aria-hidden="true">↶</span>
            10 сек
          </button>
          <button
            type="button"
            className="seek-button play-pause-button"
            onClick={() => void togglePlayback()}
            aria-label={isPlaying ? "Поставить видео на паузу" : "Воспроизвести видео"}
            title={isPlaying ? "Пауза (пробел)" : "Воспроизвести (пробел)"}
          >
            <span aria-hidden="true">{isPlaying ? "❚❚" : "▶"}</span>
            {isPlaying ? "Пауза" : "Смотреть"}
          </button>
          <button
            type="button"
            className="seek-button"
            onClick={() => seekBy(10)}
            aria-label="Перемотать на 10 секунд вперёд"
            title="Вперёд на 10 секунд (→)"
          >
            10 сек
            <span aria-hidden="true">↷</span>
          </button>
          <label className="seek-timeline">
            <span className="sr-only">Позиция воспроизведения</span>
            <input
              type="range"
              min="0"
              max={duration || 0}
              step="0.1"
              value={Math.min(currentTime, duration || 0)}
              onChange={seekTo}
              disabled={!duration}
            />
          </label>
          <output className="seek-time" aria-live="off">
            {formatTime(currentTime)} <span>/</span> {formatTime(duration)}
          </output>
        </section>
      )}

      {video && (
        <section className="reviews-section">
          <div className="review-editor">
            <span className="panel-label">Ваша оценка</span>
            <h2>{video.user_rating === null ? "Оценить фильм" : "Изменить отзыв"}</h2>
            <form onSubmit={(event) => void submitReview(event)}>
              <div className="review-stars" role="radiogroup" aria-label="Оценка от 1 до 5">
                {[1, 2, 3, 4, 5].map((rating) => (
                  <button
                    key={rating}
                    type="button"
                    role="radio"
                    aria-checked={reviewRating === rating}
                    aria-label={`${rating} из 5`}
                    className={rating <= reviewRating ? "active" : ""}
                    onClick={() => setReviewRating(rating)}
                    disabled={savingReview || deletingReview}
                  >
                    ★
                  </button>
                ))}
                <output>{reviewRating > 0 ? `${reviewRating}/5` : "Не выбрано"}</output>
              </div>
              <label className="review-comment-field">
                <span>Комментарий · необязательно</span>
                <textarea
                  value={reviewComment}
                  onChange={(event) => setReviewComment(event.target.value)}
                  maxLength={255}
                  rows={4}
                  placeholder="Что вам понравилось или не понравилось?"
                  disabled={savingReview || deletingReview}
                />
                <small>{reviewComment.length}/255</small>
              </label>
              {reviewError && <div className="alert error review-alert">{reviewError}</div>}
              {reviewNotice && <p className="review-notice">{reviewNotice}</p>}
              <div className="review-form-actions">
                <button
                  type="submit"
                  className="button button-primary"
                  disabled={savingReview || deletingReview || reviewRating === 0}
                >
                  {savingReview ? "Сохраняем…" : video.user_rating === null ? "Опубликовать" : "Сохранить изменения"}
                </button>
                {video.user_rating !== null && (
                  <button
                    type="button"
                    className="button button-danger"
                    onClick={() => void removeOwnReview()}
                    disabled={savingReview || deletingReview}
                  >
                    {deletingReview ? "Удаляем…" : "Удалить отзыв"}
                  </button>
                )}
              </div>
            </form>
          </div>

          <div className="reviews-list-panel">
            <header>
              <div>
                <span className="panel-label">Отзывы зрителей</span>
                <h2>{formatReviewCount(video.ratings_count)}</h2>
              </div>
              {video.average_rating !== null && (
                <strong><span aria-hidden="true">★</span> {video.average_rating.toFixed(1)}</strong>
              )}
            </header>

            {reviewsLoading ? (
              <p className="reviews-placeholder">Загружаем отзывы…</p>
            ) : reviews.length === 0 ? (
              <p className="reviews-placeholder">Отзывов пока нет. Вы можете стать первым.</p>
            ) : (
              <div className="reviews-list">
                {reviews.map((review) => (
                  <article className="review-item" key={review.id}>
                    <div className="review-item-heading">
                      <div>
                        <strong>{review.user_id === currentUserId ? "Ваш отзыв" : `Пользователь ${review.user_id.slice(0, 8)}`}</strong>
                        <time dateTime={review.updated_at}>{formatReviewDate(review.updated_at)}</time>
                      </div>
                      <span aria-label={`Оценка ${review.rating} из 5`}>★ {review.rating}.0</span>
                    </div>
                    <p>{review.comment ?? "Пользователь оставил оценку без комментария."}</p>
                  </article>
                ))}
              </div>
            )}

            <nav className="review-pagination" aria-label="Пагинация отзывов">
              <button
                type="button"
                onClick={() => setReviewPage((page) => page - 1)}
                disabled={reviewPage === 0 || reviewsLoading}
              >
                ← Назад
              </button>
              <span>{reviewPage + 1}</span>
              <button
                type="button"
                onClick={() => setReviewPage((page) => page + 1)}
                disabled={!hasNextReviewPage || reviewsLoading}
              >
                Вперёд →
              </button>
            </nav>
          </div>
        </section>
      )}

      {video && metadataDraft && (
        <section className="watch-metadata-editor">
          <VideoMetadataForm
            value={metadataDraft}
            onChange={setMetadataDraft}
            disabled={savingMetadata || deleting}
          />
          <div className="metadata-editor-actions">
            <span>{video.release_year} · рейтинг {video.age_rating}</span>
            <button
              type="button"
              className="button button-primary"
              onClick={() => void saveMetadata()}
              disabled={savingMetadata || deleting}
            >
              {savingMetadata ? "Сохраняем…" : "Сохранить метаданные"}
            </button>
          </div>
        </section>
      )}

      <section className="metadata-strip">
        <div>
          <span>Файл</span>
          <strong>{video?.original_name ?? "—"}</strong>
        </div>
        <div>
          <span>Статус</span>
          <strong className={video?.status === "READY" ? "success-text" : ""}>
            {video?.status ?? "—"}
          </strong>
        </div>
        <div>
          <span>Размер</span>
          <strong>{video ? formatBytes(video.size_bytes) : "—"}</strong>
        </div>
        <div>
          <span>Загружено</span>
          <strong>{video ? formatDate(video.created_at) : "—"}</strong>
        </div>
      </section>

      {video && (video.actors?.length ?? 0) > 0 && (
        <section className="watch-cast">
          <div><span className="panel-label">В ролях</span><h2>Актёрский состав</h2></div>
          <div className="watch-cast-list">
            {(video.actors ?? []).map((actor) => (
              <a href="#/actors" key={actor.id}>
                <span>{actor.avatar_url ? <img src={actor.avatar_url} alt="" /> : actor.full_name[0]}</span>
                <strong>{actor.full_name}</strong>
              </a>
            ))}
          </div>
        </section>
      )}
    </main>
  );
}

function resumePosition(
  video: VideoMetadata | null,
  playerDuration?: number,
): number | null {
  const savedPosition = video?.watch_progress_seconds;
  if (!video || !savedPosition) return null;

  const duration = video.duration_seconds
    ?? (Number.isFinite(playerDuration) ? playerDuration : null);
  if (
    video.watch_completed
    && duration
    && savedPosition >= Math.ceil(duration * 0.98)
  ) {
    return null;
  }
  return savedPosition;
}

function isUuid(value: string): boolean {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
    value,
  );
}

function statusMessage(status: VideoMetadata["status"]): string {
  if (status === "UPLOADING") {
    return "Видео ещё загружается";
  }

  if (status === "PROCESSING") {
    return "Готовим HLS-поток…";
  }

  return "Видео недоступно";
}

function formatBytes(bytes: number): string {
  return new Intl.NumberFormat("ru-RU", {
    style: "unit",
    unit: bytes >= 1024 * 1024 * 1024 ? "gigabyte" : "megabyte",
    maximumFractionDigits: 2,
  }).format(
    bytes >= 1024 * 1024 * 1024
      ? bytes / 1024 / 1024 / 1024
      : bytes / 1024 / 1024,
  );
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat("ru-RU", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(value));
}

function formatTime(value: number): string {
  if (!Number.isFinite(value) || value < 0) {
    return "00:00";
  }

  const totalSeconds = Math.floor(value);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;

  if (hours > 0) {
    return [hours, minutes, seconds]
      .map((part, index) => index === 0 ? String(part) : String(part).padStart(2, "0"))
      .join(":");
  }

  return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

function ratingSummaryLabel(video: VideoMetadata): string {
  if (video.average_rating === null) return "У видео пока нет оценок";
  return `Средняя оценка ${video.average_rating.toFixed(1)} из 5, ${formatReviewCount(video.ratings_count)}`;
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

function formatReviewDate(value: string): string {
  return new Intl.DateTimeFormat("ru-RU", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(value));
}
