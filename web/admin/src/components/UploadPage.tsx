import {
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
} from "react";
import { uploadVideo } from "../lib/api";
import type { VideoMetadata, VideoMetadataInput } from "../lib/types";
import { emptyVideoMetadata } from "../lib/videoMetadata";
import { VideoMetadataForm } from "./VideoMetadataForm";

interface UploadPageProps {
  onWatchVideo: (videoId: string) => void;
}

type UploadState = "idle" | "uploading" | "complete" | "error";

export function UploadPage({ onWatchVideo }: UploadPageProps) {
  const fileInput = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [isDragging, setDragging] = useState(false);
  const [uploadState, setUploadState] = useState<UploadState>("idle");
  const [progress, setProgress] = useState(0);
  const [stage, setStage] = useState("Ожидает загрузки");
  const [error, setError] = useState("");
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [metadata, setMetadata] = useState<VideoMetadataInput>(() => emptyVideoMetadata());

  function chooseFile(selectedFile?: File) {
    if (!selectedFile) {
      return;
    }

    setError("");
    setVideo(null);
    setProgress(0);

    if (selectedFile.type !== "video/mp4") {
      setFile(null);
      setUploadState("error");
      setError("Сейчас поддерживается только видео в формате MP4.");
      return;
    }

    setFile(selectedFile);
    setMetadata((current) => ({
      ...current,
      title: selectedFile.name.replace(/\.[^.]+$/, ""),
    }));
    setUploadState("idle");
    setStage("Файл готов к отправке");
  }

  function handleFileInput(event: ChangeEvent<HTMLInputElement>) {
    chooseFile(event.target.files?.[0]);
  }

  function handleDrop(event: DragEvent<HTMLDivElement>) {
    event.preventDefault();
    setDragging(false);
    chooseFile(event.dataTransfer.files[0]);
  }

  async function startUpload() {
    if (!file) {
      return;
    }
    if (!metadata.title.trim()) {
      setError("Укажите название видео.");
      return;
    }

    setUploadState("uploading");
    setError("");
    setProgress(0);

    try {
      const result = await uploadVideo(file, metadata, {
        onProgress: setProgress,
        onStage: setStage,
      });
      setVideo(result.video);
      setUploadState("complete");
    } catch (uploadError) {
      setUploadState("error");
      setStage("Загрузка остановлена");
      setError(
        uploadError instanceof Error
          ? uploadError.message
          : "Неизвестная ошибка загрузки",
      );
    }
  }

  function resetUpload() {
    setFile(null);
    setVideo(null);
    setError("");
    setProgress(0);
    setStage("Ожидает загрузки");
    setUploadState("idle");
    setMetadata(emptyVideoMetadata());
    if (fileInput.current) {
      fileInput.current.value = "";
    }
  }

  async function copyVideoId() {
    if (video) {
      await navigator.clipboard.writeText(video.id);
    }
  }

  return (
    <main className="page-shell">
      <section className="page-heading">
        <div>
          <span className="eyebrow">Media ingestion</span>
          <h1>Новое видео</h1>
        </div>
        <p>
          Файл отправляется частями напрямую в объектное хранилище. Можно
          покинуть зону выбора — загрузка продолжится в этой вкладке.
        </p>
      </section>

      <VideoMetadataForm
        value={metadata}
        onChange={setMetadata}
        disabled={uploadState === "uploading" || uploadState === "complete"}
      />

      <section className="upload-layout">
        <div
          className={`drop-zone ${isDragging ? "dragging" : ""} ${file ? "has-file" : ""}`}
          onDragEnter={(event) => {
            event.preventDefault();
            setDragging(true);
          }}
          onDragOver={(event) => event.preventDefault()}
          onDragLeave={() => setDragging(false)}
          onDrop={handleDrop}
        >
          <div className="drop-orbit" aria-hidden="true">
            <span>MP4</span>
          </div>

          {file ? (
            <div className="selected-file">
              <span className="file-kicker">Выбранный файл</span>
              <strong title={file.name}>{file.name}</strong>
              <span>{formatBytes(file.size)} · {file.type}</span>
            </div>
          ) : (
            <div className="drop-copy">
              <strong>Перетащите видео сюда</strong>
              <span>или выберите MP4 на компьютере</span>
            </div>
          )}

          <input
            ref={fileInput}
            type="file"
            accept="video/mp4,.mp4"
            onChange={handleFileInput}
            hidden
          />

          <button
            className="button button-secondary"
            type="button"
            onClick={() => fileInput.current?.click()}
            disabled={uploadState === "uploading"}
          >
            Открыть Finder / Explorer
          </button>
        </div>

        <aside className="upload-panel">
          <div className="panel-index">01</div>
          <div>
            <span className="panel-label">Статус</span>
            <h2>{stage}</h2>
          </div>

          <div className="progress-block" aria-live="polite">
            <div className="progress-meta">
              <span>Передано</span>
              <strong>{Math.round(progress)}%</strong>
            </div>
            <div className="progress-track">
              <span style={{ width: `${progress}%` }} />
            </div>
          </div>

          {error && <div className="alert error">{error}</div>}

          {video && (
            <div className="result-card">
              <span className={`status-pill ${video.status === "READY" ? "ready" : "processing"}`}>
                {video.status}
              </span>
              <p>Видео сохранено. HLS-обработка продолжится в фоне.</p>
              <button className="video-id" type="button" onClick={copyVideoId}>
                <code>{video.id}</code>
                <span>Копировать</span>
              </button>
            </div>
          )}

          <div className="panel-actions">
            {uploadState === "complete" && video ? (
              <>
                <button
                  className="button button-primary"
                  type="button"
                  onClick={() => onWatchVideo(video.id)}
                >
                  Открыть видео
                </button>
                <button
                  className="button button-ghost"
                  type="button"
                  onClick={resetUpload}
                >
                  Загрузить ещё
                </button>
              </>
            ) : (
              <button
                className="button button-primary"
                type="button"
                onClick={startUpload}
                disabled={!file || uploadState === "uploading"}
              >
                {uploadState === "uploading" ? "Загружаем…" : "Начать загрузку"}
              </button>
            )}
          </div>
        </aside>
      </section>
    </main>
  );
}

function formatBytes(bytes: number): string {
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }

  if (bytes < 1024 * 1024 * 1024) {
    return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  }

  return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`;
}
