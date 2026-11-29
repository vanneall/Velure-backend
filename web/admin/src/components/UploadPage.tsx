import {
  useEffect,
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
} from "react";
import { getVideo, updateVideoMetadata, uploadVideo } from "../lib/api";
import type { VideoMetadata, VideoMetadataInput } from "../lib/types";
import { emptyVideoMetadata } from "../lib/videoMetadata";
import { VideoMetadataForm } from "./VideoMetadataForm";
import { Info } from "lucide-react";

interface UploadPageProps {
  onWatchVideo: (videoId: string) => void;
}

type UploadState = "idle" | "uploading" | "complete" | "error";

export function UploadPage({ onWatchVideo }: UploadPageProps) {
  const fileInput = useRef<HTMLInputElement>(null);
  const teaserFileInput = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [teaserFile, setTeaserFile] = useState<File | null>(null);
  const [isDragging, setDragging] = useState(false);
  const [teaserDragging, setTeaserDragging] = useState(false);
  const [uploadState, setUploadState] = useState<UploadState>("idle");
  const [progress, setProgress] = useState(0);
  const [teaserProgress, setTeaserProgress] = useState(0);
  const [teaserVideoId, setTeaserVideoId] = useState<string | null>(null);
  const [teaserStatus, setTeaserStatus] = useState<VideoMetadata["status"] | null>(null);
  const [stage, setStage] = useState("Ожидает загрузки");
  const [error, setError] = useState("");
  const [video, setVideo] = useState<VideoMetadata | null>(null);
  const [metadata, setMetadata] = useState<VideoMetadataInput>(() => emptyVideoMetadata());
  const metadataRef = useRef(metadata);
  const metadataVersionRef = useRef(0);
  const [metadataSaving, setMetadataSaving] = useState(false);
  const [metadataSaved, setMetadataSaved] = useState(true);

  useEffect(() => { metadataRef.current = metadata; }, [metadata]);

  function editMetadata(next: VideoMetadataInput | ((current: VideoMetadataInput) => VideoMetadataInput)) {
    const updated = typeof next === "function" ? next(metadataRef.current) : next;
    metadataRef.current = updated;
    metadataVersionRef.current += 1;
    setMetadata(updated);
    setMetadataSaved(false);
  }

  useEffect(() => {
    if (!video?.id || video.status === "READY" || video.status === "FAILED") return;
    let active = true;
    const interval = window.setInterval(() => {
      void getVideo(video.id).then((updated) => {
        if (!active) return;
        setVideo(updated);
        if (updated.status === "READY") setStage("Фильм готов к просмотру");
        if (updated.status === "FAILED") setStage("Не удалось обработать фильм");
      }).catch(() => {});
    }, 3000);
    return () => { active = false; window.clearInterval(interval); };
  }, [video?.id, video?.status]);

  useEffect(() => {
    if (!teaserVideoId || teaserStatus === "READY" || teaserStatus === "FAILED") return;
    let active = true;
    const interval = window.setInterval(() => {
      void getVideo(teaserVideoId).then((updated) => {
        if (active) setTeaserStatus(updated.status);
      }).catch(() => {});
    }, 3000);
    return () => { active = false; window.clearInterval(interval); };
  }, [teaserVideoId, teaserStatus]);

  function chooseFile(selectedFile?: File) {
    if (!selectedFile || uploadState === "uploading" || uploadState === "complete") {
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

  function chooseTeaserFile(selectedFile?: File) {
    if (!selectedFile) return;
    if (selectedFile.type !== "video/mp4") {
      setError("Тизер должен быть файлом MP4.");
      return;
    }
    setError("");
    setTeaserFile(selectedFile);
    setMetadata((current) => ({ ...current, teaserYoutubeUrl: "", teaserVideoId: "" }));
  }

  function handleTeaserDrop(event: DragEvent<HTMLDivElement>) {
    event.preventDefault();
    setTeaserDragging(false);
    if (uploadState === "uploading" || uploadState === "complete") return;
    chooseTeaserFile(event.dataTransfer.files[0]);
  }

  async function startUpload() {
    if (!file) {
      return;
    }
    if (!metadata.title.trim()) {
      setError("Укажите название видео.");
      return;
    }
    if (teaserFile && teaserFile.type !== "video/mp4") {
      setError("Тизер должен быть файлом MP4.");
      return;
    }

    setUploadState("uploading");
    setError("");
    setProgress(0);
    setTeaserProgress(0);

    try {
      let teaserVideoId = metadata.teaserVideoId;
      if (teaserFile) {
        setStage("Загружаем тизер");
        setTeaserStatus("UPLOADING");
        const teaser = await uploadVideo(
          teaserFile,
          { ...emptyVideoMetadata(`${metadata.title} — тизер`), title: `${metadata.title} — тизер` },
          { onProgress: setTeaserProgress, onStage: (message) => setStage(`Тизер: ${message}`) },
          "TEASER",
        );
        teaserVideoId = teaser.video.id;
        setTeaserVideoId(teaser.video.id);
        setTeaserStatus(teaser.video.status);
      }
      const result = await uploadVideo(file, { ...metadataRef.current, teaserVideoId, teaserYoutubeUrl: "" }, {
        onProgress: setProgress,
        onStage: setStage,
      });
      setVideo(result.video);
      setUploadState("complete");
      const latestMetadata = { ...metadataRef.current, teaserVideoId, teaserYoutubeUrl: "" };
      const savedVersion = metadataVersionRef.current;
      setMetadataSaving(true);
      try {
        const updated = await updateVideoMetadata(result.video.id, latestMetadata);
        setVideo(updated);
        setMetadataSaved(metadataVersionRef.current === savedVersion);
      } catch (saveError) {
        setError(saveError instanceof Error ? `Видео загружено, но метаданные не сохранены: ${saveError.message}` : "Видео загружено, но метаданные не сохранены.");
      } finally {
        setMetadataSaving(false);
      }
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

  async function saveMetadata() {
    if (!video || metadataSaving) return;
    setMetadataSaving(true);
    setError("");
    const latestMetadata = { ...metadataRef.current, teaserVideoId: teaserVideoId ?? metadataRef.current.teaserVideoId, teaserYoutubeUrl: "" };
    const savedVersion = metadataVersionRef.current;
    try {
      const updated = await updateVideoMetadata(video.id, latestMetadata);
      setVideo(updated);
      setMetadataSaved(metadataVersionRef.current === savedVersion);
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Не удалось сохранить метаданные.");
    } finally {
      setMetadataSaving(false);
    }
  }

  function resetUpload() {
    setFile(null);
    setTeaserFile(null);
    setTeaserVideoId(null);
    setTeaserStatus(null);
    setTeaserProgress(0);
    setVideo(null);
    setError("");
    setProgress(0);
    setStage("Ожидает загрузки");
    setUploadState("idle");
    const emptyMetadata = emptyVideoMetadata();
    metadataRef.current = emptyMetadata;
    metadataVersionRef.current = 0;
    setMetadata(emptyMetadata);
    setMetadataSaved(true);
    if (fileInput.current) {
      fileInput.current.value = "";
    }
    if (teaserFileInput.current) teaserFileInput.current.value = "";
  }

  async function copyVideoId() {
    if (video) {
      await navigator.clipboard.writeText(video.id);
    }
  }

  return (
    <main className="page-shell upload-page">
      <header className="upload-page-heading">
        <h1>Добавить фильм</h1>
        <details className="upload-hint">
          <summary><Info aria-hidden="true" size={18} /> Как добавить фильм</summary>
          <p>Выберите MP4, заполните данные фильма, при желании добавьте тизер и начните загрузку. Прогресс останется на этой странице.</p>
        </details>
      </header>

      <VideoMetadataForm
        value={metadata}
        onChange={editMetadata}
        showMediaFields={false}
      />

      <section className="upload-media-section" aria-labelledby="upload-preview-heading">
        <div className="upload-section-heading">
          <span className="panel-label">02 / Обложка фильма</span>
          <h2 id="upload-preview-heading">Превью</h2>
        </div>
        <label className="upload-media-url">
          <span>Ссылка на фото (HTTPS)</span>
          <input type="url" value={metadata.filmCoverUrl ?? ""}
            onChange={(event) => editMetadata((current) => ({ ...current, filmCoverUrl: event.target.value }))}
            placeholder="https://example.com/cover.jpg"
          />
        </label>
        <p className="upload-media-note">Загрузка фото с компьютера появится после подключения хранилища обложек.</p>
      </section>

      <section className="upload-media-section" aria-labelledby="upload-teaser-heading">
        <div className="upload-section-heading">
          <span className="panel-label">03 / Короткое видео</span>
          <h2 id="upload-teaser-heading">Тизер</h2>
        </div>
        <div className={`teaser-file-field ${teaserDragging ? "dragging" : ""}`}
        onDragEnter={(event) => { event.preventDefault(); setTeaserDragging(true); }}
        onDragOver={(event) => event.preventDefault()}
        onDragLeave={() => setTeaserDragging(false)}
        onDrop={handleTeaserDrop}>
        <strong>Тизер MP4</strong>
        <span>{teaserFile ? teaserFile.name : "Перетащите MP4 сюда или выберите файл"}</span>
        <input ref={teaserFileInput} type="file" accept="video/mp4,.mp4" hidden
          onChange={(event) => chooseTeaserFile(event.target.files?.[0])} />
        <button type="button" className="button button-secondary" onClick={() => teaserFileInput.current?.click()}
          disabled={uploadState === "uploading" || uploadState === "complete"}>Выбрать тизер</button>
        </div>
        {teaserFile && <button type="button" className="button button-ghost upload-clear-file"
          onClick={() => { setTeaserFile(null); if (teaserFileInput.current) teaserFileInput.current.value = ""; }}
          disabled={uploadState === "uploading" || uploadState === "complete"}>Убрать файл тизера</button>}
      </section>

      <section className="upload-video-section" aria-labelledby="upload-video-heading">
        <div className="upload-section-heading">
          <span className="panel-label">04 / Основной файл</span>
          <h2 id="upload-video-heading">Видео</h2>
        </div>
        <div className="upload-layout">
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
          <div className="panel-index">04</div>
          <div>
            <span className="panel-label">Статус</span>
            <h2>{stage}</h2>
          </div>

          <div className="upload-progress-list" aria-live="polite">
            {teaserFile && <UploadProgress label="Тизер: загрузка" progress={teaserProgress} />}
            {teaserFile && teaserStatus && <ProcessingProgress label="Тизер: обработка" status={teaserStatus} />}
            <UploadProgress label="Фильм: загрузка" progress={progress} />
            {video && <ProcessingProgress label="Фильм: обработка" status={video.status} />}
          </div>

          {error && <div className="alert error">{error}</div>}

          {video && (
            <div className="result-card">
              <span className={`status-pill ${video.status === "READY" ? "ready" : "processing"}`}>
                {video.status === "READY" ? "Готов к просмотру" : video.status === "FAILED" ? "Ошибка обработки" : "Обрабатывается"}
              </span>
              <p>{video.status === "READY" ? "Фильм можно открыть." : video.status === "FAILED" ? "Проверьте исходный файл и повторите загрузку." : "Фильм сохранён. Обработка продолжается в фоне."}</p>
              <button className="video-id" type="button" onClick={copyVideoId}>
                <code>{video.id}</code>
                <span>Копировать</span>
              </button>
            </div>
          )}

          <div className="panel-actions">
            {video && <button className="button button-secondary" type="button" onClick={saveMetadata}
              disabled={metadataSaving || metadataSaved}>
              {metadataSaving ? "Сохраняем данные…" : metadataSaved ? "Данные сохранены" : "Сохранить изменения"}
            </button>}
            {uploadState === "complete" && video ? (
              <>
                <button
                  className="button button-primary"
                  type="button"
                  onClick={() => onWatchVideo(video.id)}
                  disabled={video.status !== "READY"}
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
        </div>
      </section>
    </main>
  );
}

function UploadProgress({ label, progress }: { label: string; progress: number }) {
  return (
    <div className="progress-block">
      <div className="progress-meta"><span>{label}</span><strong>{Math.round(progress)}%</strong></div>
      <div className="progress-track" role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(progress)}>
        <span style={{ width: `${progress}%` }} />
      </div>
    </div>
  );
}

function ProcessingProgress({ label, status }: { label: string; status: VideoMetadata["status"] }) {
  const description = status === "READY" ? "Готово" : status === "FAILED" ? "Ошибка" : status === "PROCESSING" ? "Обрабатывается" : "Ожидает";
  return (
    <div className="progress-block">
      <div className="progress-meta"><span>{label}</span><strong>{description}</strong></div>
      <div className={`progress-track processing-track ${status === "PROCESSING" ? "active" : ""}`} role="status" aria-label={`${label}: ${description}`}>
        <span style={{ width: status === "READY" ? "100%" : status === "PROCESSING" ? "35%" : "0%" }} />
      </div>
    </div>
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
