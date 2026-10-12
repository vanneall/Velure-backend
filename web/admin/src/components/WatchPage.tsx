import { useState, type FormEvent } from "react";
import { getPlaybackUrl, getVideo } from "../lib/api";
import type { VideoMetadata } from "../lib/types";

interface WatchPageProps {
  token: string;
  initialVideoId: string;
}

export function WatchPage({ token, initialVideoId }: WatchPageProps) {
  const [videoId, setVideoId] = useState(initialVideoId);
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [playbackUrl, setPlaybackUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  async function loadVideo(event: FormEvent) {
    event.preventDefault();

    if (!token.trim()) {
      setError("Добавьте access token в правом верхнем углу.");
      return;
    }

    if (!isUuid(videoId.trim())) {
      setError("Введите корректный UUID видео.");
      return;
    }

    setLoading(true);
    setError("");
    setVideo(null);
    setPlaybackUrl("");

    try {
      const metadata = await getVideo(videoId.trim(), token);
      setVideo(metadata);

      if (metadata.status === "READY") {
        const playback = await getPlaybackUrl(metadata.id, token);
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

  return (
    <main className="page-shell">
      <section className="page-heading watch-heading">
        <div>
          <span className="eyebrow">Playback inspection</span>
          <h1>Просмотр по ID</h1>
        </div>
        <form className="video-search" onSubmit={loadVideo}>
          <label htmlFor="video-id">Video ID</label>
          <div>
            <input
              id="video-id"
              value={videoId}
              onChange={(event) => setVideoId(event.target.value)}
              placeholder="2d418f1d-5d37-4140-afe8-f810c1c80b82"
              spellCheck={false}
              autoComplete="off"
            />
            <button className="button button-primary" disabled={loading}>
              {loading ? "Ищем…" : "Открыть"}
            </button>
          </div>
        </form>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className={`player-shell ${playbackUrl ? "loaded" : ""}`}>
        {playbackUrl ? (
          <video key={playbackUrl} controls preload="metadata">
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
                : "Введите ID готового видео, чтобы получить временную ссылку из MinIO."}
            </p>
          </div>
        )}
      </section>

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
