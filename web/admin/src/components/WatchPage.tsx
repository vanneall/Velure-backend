import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { ChevronDown, CirclePlay, ClockArrowDown, ClockArrowUp, Pause, Play, Star, X } from "lucide-react";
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
  uploadVideo,
  type PlaybackUrlResponse,
} from "../lib/api";
import type { VideoMetadata, VideoMetadataInput, VideoReview } from "../lib/types";
import { emptyVideoMetadata, metadataFromVideo } from "../lib/videoMetadata";
import { VideoMetadataForm } from "./VideoMetadataForm";

interface WatchPageProps {
  initialVideoId: string;
  currentUserId?: string;
  onClose: () => void;
  onDeleted: () => void;
  managementMode?: boolean;
  seekSeconds?: 5 | 10 | 30;
  confirmDelete?: boolean;
}

const REVIEW_PREVIEW_SIZE = 10;
const REVIEW_BATCH_SIZE = 100;

export function WatchPage({ initialVideoId, currentUserId, onClose, onDeleted, managementMode = false, seekSeconds = 10, confirmDelete = true }: WatchPageProps) {
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [playback, setPlayback] = useState<PlaybackUrlResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [showPlayerTitle, setShowPlayerTitle] = useState(true);
  const [editingMetadata, setEditingMetadata] = useState(false);
  const [idCopied, setIdCopied] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [updatingWatchLater, setUpdatingWatchLater] = useState(false);
  const [metadataDraft, setMetadataDraft] = useState<VideoMetadataInput | null>(null);
  const [savingMetadata, setSavingMetadata] = useState(false);
  const [teaserFile, setTeaserFile] = useState<File | null>(null);
  const [teaserProgress, setTeaserProgress] = useState(0);
  const [teaserDragging, setTeaserDragging] = useState(false);
  const [teaserStage, setTeaserStage] = useState("");
  const teaserFileInput = useRef<HTMLInputElement>(null);
  const [reviews, setReviews] = useState<VideoReview[]>([]);
  const [hasMoreReviews, setHasMoreReviews] = useState(false);
  const [showAllReviews, setShowAllReviews] = useState(false);
  const [showReviewForm, setShowReviewForm] = useState(false);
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
  const titleTimerRef = useRef<number | null>(null);

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previousOverflow;
      if (titleTimerRef.current !== null) window.clearTimeout(titleTimerRef.current);
    };
  }, []);

  useEffect(() => {
    void loadVideo(initialVideoId);
  }, [initialVideoId]);

  useEffect(() => {
    if (!video?.id) return;

    let active = true;
    setReviewsLoading(true);
    setReviewError("");

    const request = showAllReviews
      ? loadAllReviews(video.id)
      : getVideoReviews(video.id, 0, REVIEW_PREVIEW_SIZE + 1).then((response) => response.items);

    void request
      .then((items) => {
        if (!active) return;
        setHasMoreReviews(!showAllReviews && items.length > REVIEW_PREVIEW_SIZE);
        setReviews(showAllReviews ? items : items.slice(0, REVIEW_PREVIEW_SIZE));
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
  }, [video?.id, reviewRevision, showAllReviews]);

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
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
        return;
      }

      const target = event.target as HTMLElement | null;
      if (
        target?.matches("input, textarea, button, [contenteditable='true']") ||
        !videoRef.current
      ) {
        return;
      }

      if (event.key === "ArrowLeft") {
        event.preventDefault();
        seekBy(-seekSeconds);
      } else if (event.key === "ArrowRight") {
        event.preventDefault();
        seekBy(seekSeconds);
      } else if (event.code === "Space") {
        event.preventDefault();
        void togglePlayback();
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onClose, seekSeconds]);

  function handlePlaybackStarted() {
    setIsPlaying(true);
    setShowPlayerTitle(true);
    if (titleTimerRef.current !== null) window.clearTimeout(titleTimerRef.current);
    titleTimerRef.current = window.setTimeout(() => {
      setShowPlayerTitle(false);
      titleTimerRef.current = null;
    }, 1800);
  }

  function handlePlaybackPaused(position: number) {
    setIsPlaying(false);
    setShowPlayerTitle(true);
    if (titleTimerRef.current !== null) {
      window.clearTimeout(titleTimerRef.current);
      titleTimerRef.current = null;
    }
    void saveWatchPosition(position, true);
  }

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
      setTeaserFile(null);
      setTeaserProgress(0);
      setTeaserStage("");
      setReviewRating(metadata.user_rating ?? 0);
      setReviewComment(metadata.user_review_comment ?? "");
      setShowAllReviews(false);
      setShowReviewForm(false);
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

    const confirmed = !confirmDelete || window.confirm(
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
      let nextMetadata = metadataDraft;
      if (teaserFile) {
        const teaser = await uploadVideo(
          teaserFile,
          { ...emptyVideoMetadata(`${metadataDraft.title} — тизер`), title: `${metadataDraft.title} — тизер` },
          { onProgress: setTeaserProgress, onStage: setTeaserStage },
          "TEASER",
        );
        nextMetadata = { ...metadataDraft, teaserVideoId: teaser.video.id, teaserYoutubeUrl: "" };
        setMetadataDraft(nextMetadata);
        setTeaserStage("Тизер загружен. Привязываем к фильму…");
        setTeaserFile(null);
      }
      const updatedVideo = await updateVideoMetadata(video.id, nextMetadata);
      setVideo(updatedVideo);
      setMetadataDraft(metadataFromVideo(updatedVideo));
      setTeaserStage("");
      setEditingMetadata(false);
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
      setReviewError("Выберите оценку от 1 до 10.");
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
      setShowAllReviews(false);
      setShowReviewForm(false);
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
      setShowAllReviews(false);
      setShowReviewForm(false);
      setReviewRevision((revision) => revision + 1);
      setReviewNotice("Отзыв удалён.");
    } catch (deleteError) {
      setReviewError(deleteError instanceof Error ? deleteError.message : "Не удалось удалить отзыв");
    } finally {
      setDeletingReview(false);
    }
  }

  return (
    <main
      className="watch-overlay"
      role="dialog"
      aria-modal="true"
      aria-label={video?.title ?? "Просмотр фильма"}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <article className="watch-modal">
        <button className="watch-close" type="button" onClick={onClose} aria-label="Закрыть страницу фильма" title="Закрыть (Esc)">
          <X aria-hidden="true" size={22} />
        </button>

        {error && <div className="alert error watch-overlay-error">{error}</div>}

      <section className={`player-shell ${playback ? "loaded" : ""}`}>
        {playback ? (
          <>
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
              onPlay={handlePlaybackStarted}
              onPause={(event) => handlePlaybackPaused(event.currentTarget.currentTime)}
              onEnded={(event) => handlePlaybackPaused(event.currentTarget.duration)}
            />
            <div className={`player-title ${showPlayerTitle ? "visible" : ""}`} aria-hidden={!showPlayerTitle}>
              <span>{isPlaying ? "Сейчас играет" : "Пауза"}</span>
              <h1>{video?.title ?? "Фильм"}</h1>
            </div>
          </>
        ) : (
          <div className="player-empty">
            <CirclePlay className="play-symbol" aria-hidden="true" size={48} />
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
        {loading && <span className="player-loading">Загружаем видео…</span>}
      </section>

      {playback && (
        <section className="seek-controls" aria-label="Перемотка видео">
          <button
            type="button"
            className="seek-button"
            onClick={() => seekBy(-seekSeconds)}
            aria-label={`Перемотать на ${seekSeconds} секунд назад`}
            title={`Назад на ${seekSeconds} секунд (←)`}
          >
            <ClockArrowDown aria-hidden="true" size={18} />
            {seekSeconds} сек
          </button>
          <button
            type="button"
            className="seek-button play-pause-button"
            onClick={() => void togglePlayback()}
            aria-label={isPlaying ? "Поставить видео на паузу" : "Воспроизвести видео"}
            title={isPlaying ? "Пауза (пробел)" : "Воспроизвести (пробел)"}
          >
            {isPlaying ? <Pause aria-hidden="true" size={16} /> : <Play aria-hidden="true" size={16} fill="currentColor" />}
            {isPlaying ? "Пауза" : "Смотреть"}
          </button>
          <button
            type="button"
            className="seek-button"
            onClick={() => seekBy(seekSeconds)}
            aria-label={`Перемотать на ${seekSeconds} секунд вперёд`}
            title={`Вперёд на ${seekSeconds} секунд (→)`}
          >
            {seekSeconds} сек
            <ClockArrowUp aria-hidden="true" size={18} />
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
        <section className="movie-details">
          <div className="movie-details-main">
            <div className="movie-details-heading">
              <span className="panel-label">О фильме</span>
              <button className="button movie-edit-button" type="button" onClick={() => setEditingMetadata((value) => !value)}>
                {editingMetadata ? "Закрыть редактор" : "Редактировать"}
              </button>
            </div>

            <div className="movie-facts">
              <span>{video.release_year}</span>
              <span>{video.age_rating}+</span>
              <span>{formatTime(video.duration_seconds ?? duration)}</span>
              {video.average_rating !== null && <span className="movie-fact-rating"><Star aria-hidden="true" size={14} fill="currentColor" /> {video.average_rating.toFixed(1)}</span>}
              {video.genres.map((genre) => <span key={genre}>{genre}</span>)}
            </div>

            <p className="movie-description">{video.description || "Описание фильма пока не добавлено."}</p>

            {(video.actors?.length ?? 0) > 0 && (
              <div className="movie-cast">
                <h3>В ролях</h3>
                <div className="movie-cast-list">
                  {(video.actors ?? []).map((actor) => (
                    <a className="movie-cast-card" href="#/actors" key={actor.id}>
                      <span className="movie-cast-photo">
                        {actor.avatar_url ? <img src={actor.avatar_url} alt={actor.full_name} /> : actor.full_name[0]}
                      </span>
                      <strong>{actor.full_name}</strong>
                    </a>
                  ))}
                </div>
              </div>
            )}
          </div>

          <aside className="movie-details-actions">
            <div className="watch-rating-summary" aria-label={ratingSummaryLabel(video)}>
              <Star aria-hidden="true" size={16} fill="currentColor" />
              <strong>{video.average_rating?.toFixed(1) ?? "—"}</strong>
              <small>{formatReviewCount(video.ratings_count)}</small>
            </div>
            <button
              type="button"
              className={`button watch-later-button ${video.watch_later ? "active" : ""}`}
              onClick={() => void toggleWatchLater()}
              disabled={updatingWatchLater || deleting}
            >
              {updatingWatchLater ? "Сохраняем…" : video.watch_later ? "✓ В списке" : "+ Смотреть позже"}
            </button>
            {managementMode && <button
              type="button"
              className="button watch-delete-button"
              onClick={() => void removeVideo()}
              disabled={deleting || video.status === "PROCESSING"}
              title={video.status === "PROCESSING" ? "Дождитесь завершения HLS-обработки" : undefined}
            >
              {deleting ? "Удаляем…" : "Удалить видео"}
            </button>}
          </aside>
        </section>
      )}

      {video && metadataDraft && editingMetadata && (
        <section className="watch-metadata-editor">
          <VideoMetadataForm
            value={metadataDraft}
            onChange={setMetadataDraft}
            disabled={savingMetadata || deleting}
          />
          <div className={`watch-teaser-upload ${teaserDragging ? "dragging" : ""}`}
            onDragEnter={(event) => { event.preventDefault(); setTeaserDragging(true); }}
            onDragOver={(event) => event.preventDefault()}
            onDragLeave={() => setTeaserDragging(false)}
            onDrop={(event) => {
              event.preventDefault();
              setTeaserDragging(false);
              if (savingMetadata || deleting) return;
              const selected = event.dataTransfer.files[0];
              if (selected?.type === "video/mp4") { setTeaserFile(selected); setTeaserProgress(0); setError(""); }
              else setError("Тизер должен быть файлом MP4.");
            }}>
            <strong>Заменить тизер</strong>
            <span>{teaserFile ? teaserFile.name : "Перетащите MP4 или выберите файл"}</span>
            <input ref={teaserFileInput} type="file" accept="video/mp4,.mp4" hidden
              onChange={(event) => {
                const selected = event.target.files?.[0];
                if (selected?.type === "video/mp4") { setTeaserFile(selected); setTeaserProgress(0); setError(""); }
                else if (selected) setError("Тизер должен быть файлом MP4.");
              }} />
            <div className="watch-teaser-actions">
              <button type="button" className="button button-secondary" onClick={() => teaserFileInput.current?.click()} disabled={savingMetadata || deleting}>Выбрать тизер</button>
              {teaserFile && <button type="button" className="button button-ghost" onClick={() => { setTeaserFile(null); if (teaserFileInput.current) teaserFileInput.current.value = ""; }} disabled={savingMetadata || deleting}>Убрать файл</button>}
            </div>
            {teaserStage && <div className="progress-block" aria-live="polite">
              <div className="progress-meta"><span>{teaserStage}</span><strong>{Math.round(teaserProgress)}%</strong></div>
              <div className="progress-track" role="progressbar" aria-label="Загрузка тизера" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(teaserProgress)}><span style={{ width: `${teaserProgress}%` }} /></div>
            </div>}
          </div>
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

      {video && (
        <section className="reviews-section">
          <header className="reviews-overview-header">
            <div>
              <h2>Отзывы зрителей</h2>
              <p className="reviews-count">{formatReviewCount(video.ratings_count)}</p>
              {reviewNotice && <p className="review-notice">{reviewNotice}</p>}
            </div>
            <div className="reviews-overview-actions">
              {video.average_rating !== null && (
                <strong><Star aria-hidden="true" size={14} fill="currentColor" /> {video.average_rating.toFixed(1)}</strong>
              )}
              <button
                type="button"
                className="button button-primary"
                onClick={() => setShowReviewForm((value) => !value)}
              >
                {showReviewForm
                  ? "Закрыть форму"
                  : video.user_rating === null ? "Оставить отзыв" : "Изменить свой отзыв"}
              </button>
            </div>
          </header>

          {showReviewForm && (
            <div className="review-editor">
              <form onSubmit={(event) => void submitReview(event)}>
                <div className="review-stars" role="radiogroup" aria-label="Оценка от 1 до 10">
                  {Array.from({ length: 10 }, (_, index) => index + 1).map((rating) => (
                    <button
                      key={rating}
                      type="button"
                      role="radio"
                      aria-checked={reviewRating === rating}
                      aria-label={`${rating} из 10`}
                      className={rating <= reviewRating ? "active" : ""}
                      onClick={() => setReviewRating(rating)}
                      disabled={savingReview || deletingReview}
                    >
                      <Star size={22} fill={rating <= reviewRating ? "currentColor" : "none"} />
                    </button>
                  ))}
                  <output>{reviewRating > 0 ? `${reviewRating}/10` : "Не выбрано"}</output>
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
          )}

          <div className="reviews-list-panel">

            {reviewsLoading ? (
              <p className="reviews-placeholder">Загружаем отзывы…</p>
            ) : reviewError && !showReviewForm ? (
              <div className="alert error review-alert">{reviewError}</div>
            ) : reviews.length === 0 ? (
              <p className="reviews-placeholder">Отзывов пока нет. Вы можете стать первым.</p>
            ) : (
              <div className="reviews-list">
                {reviews.map((review) => (
                  <article className="review-item" key={review.id}>
                    <div className="review-item-author">
                      <span className="review-author-avatar" aria-hidden="true">{review.user_id === currentUserId ? "В" : (review.author_name?.trim()[0] ?? "З")}</span>
                      <strong>{review.user_id === currentUserId ? "Ваш отзыв" : review.author_name?.trim() || "Зритель"}</strong>
                    </div>
                    <div className="review-item-rating" aria-label={`Оценка ${review.rating} из 10`}>
                      <span aria-hidden="true">{Array.from({ length: 10 }, (_, index) => <Star key={index} size={13} fill={index < review.rating ? "currentColor" : "none"} />)}</span>
                      <strong>{review.rating} из 10</strong>
                    </div>
                    <p>{review.comment ?? "Оценка без комментария."}</p>
                    <time dateTime={review.updated_at}>{formatReviewDate(review.updated_at)}</time>
                  </article>
                ))}
              </div>
            )}

            {(hasMoreReviews || showAllReviews) && (
              <div className="reviews-more">
                <button
                  type="button"
                  className="button"
                  onClick={() => setShowAllReviews((value) => !value)}
                  disabled={reviewsLoading}
                >
                  {showAllReviews ? "Свернуть отзывы" : "Посмотреть все отзывы"}
                </button>
              </div>
            )}
          </div>
        </section>
      )}

      {managementMode && <details className="technical-details">
        <summary>
          <span>Техническая информация</span>
          <small>ID, файл, статус и параметры загрузки</small>
          <ChevronDown className="technical-details-chevron" aria-hidden="true" size={18} />
        </summary>
        <section className="metadata-strip">
          <button
            type="button"
            className={`technical-id ${idCopied ? "copied" : ""}`}
            onClick={() => void copyVideoId()}
            title="Скопировать ID видео"
          >
            <span>ID видео</span>
            <strong>{initialVideoId}</strong>
            <small aria-live="polite">{idCopied ? "Скопировано" : "Нажмите, чтобы скопировать"}</small>
          </button>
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
      </details>}
      </article>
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

async function loadAllReviews(videoId: string): Promise<VideoReview[]> {
  const reviews: VideoReview[] = [];
  let page = 0;

  while (true) {
    const response = await getVideoReviews(videoId, page, REVIEW_BATCH_SIZE);
    reviews.push(...response.items);
    if (response.items.length < REVIEW_BATCH_SIZE) return reviews;
    page += 1;
  }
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
  return `Средняя оценка ${video.average_rating.toFixed(1)} из 10, ${formatReviewCount(video.ratings_count)}`;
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
    month: "2-digit",
    year: "numeric",
  }).format(new Date(value));
}
