import { useEffect, useRef, useState, type ChangeEvent } from "react";
import { deleteVideo, getPlaybackUrl, getVideo, updateVideoMetadata } from "../lib/api";
import type { VideoMetadata, VideoMetadataInput } from "../lib/types";
import { metadataFromVideo } from "../lib/videoMetadata";
import { VideoMetadataForm } from "./VideoMetadataForm";

interface WatchPageProps {
  initialVideoId: string;
  onDeleted: () => void;
}

export function WatchPage({ initialVideoId, onDeleted }: WatchPageProps) {
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [playbackUrl, setPlaybackUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [idCopied, setIdCopied] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [metadataDraft, setMetadataDraft] = useState<VideoMetadataInput | null>(null);
  const [savingMetadata, setSavingMetadata] = useState(false);
  const videoRef = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    void loadVideo(initialVideoId);
  }, [initialVideoId]);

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
      await player.play();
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
    setPlaybackUrl("");
    setCurrentTime(0);
    setDuration(0);
    setIsPlaying(false);

    try {
      const metadata = await getVideo(normalizedVideoId);
      setVideo(metadata);
      setMetadataDraft(metadataFromVideo(metadata));

      if (metadata.status === "READY") {
        const playback = await getPlaybackUrl(metadata.id);
        setPlaybackUrl(playback.playback_url);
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
        </div>
        <div className="watch-heading-actions">
          {loading && <span className="watch-loading">Загружаем видео…</span>}
          {video && (
            <button
              type="button"
              className="button watch-delete-button"
              onClick={() => void removeVideo()}
              disabled={deleting}
            >
              {deleting ? "Удаляем…" : "Удалить видео"}
            </button>
          )}
        </div>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className={`player-shell ${playbackUrl ? "loaded" : ""}`}>
        {playbackUrl ? (
          <video
            key={playbackUrl}
            ref={videoRef}
            preload="metadata"
            onClick={() => void togglePlayback()}
            onLoadedMetadata={(event) => setDuration(event.currentTarget.duration)}
            onDurationChange={(event) => setDuration(event.currentTarget.duration)}
            onTimeUpdate={(event) => setCurrentTime(event.currentTarget.currentTime)}
            onPlay={() => setIsPlaying(true)}
            onPause={() => setIsPlaying(false)}
            onEnded={() => setIsPlaying(false)}
          >
            <source src={playbackUrl} type={video?.content_type ?? "video/mp4"} />
            Ваш браузер не поддерживает воспроизведение видео.
          </video>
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

      {playbackUrl && (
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
    </main>
  );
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
