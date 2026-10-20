import { useEffect, useMemo, useState, type FormEvent } from "react";
import { getVideo, getVideos } from "../lib/api";
import type { Genre, VideoListItem } from "../lib/types";

interface GenreEditorModalProps {
  genre: Genre | null;
  genres: Genre[];
  initialVideos: VideoListItem[];
  onClose: () => void;
  onSave: (name: string, videoIds: string[]) => Promise<void>;
}

interface MovieChoice {
  id: string;
  name: string;
  releaseYear: number;
  previewUrl: string | null;
}

const MOVIE_RESULT_LIMIT = 10;

export function GenreEditorModal({ genre, genres, initialVideos, onClose, onSave }: GenreEditorModalProps) {
  const [name, setName] = useState(genre?.name ?? "");
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set(genre?.video_ids ?? []));
  const [knownVideos, setKnownVideos] = useState<Record<string, MovieChoice>>(() =>
    Object.fromEntries(initialVideos.map((video) => [video.id, toChoice(video)])),
  );
  const [query, setQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [results, setResults] = useState<VideoListItem[]>([]);
  const [loadingVideos, setLoadingVideos] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => { document.body.style.overflow = previousOverflow; };
  }, []);

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape" && !saving) onClose();
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [onClose, saving]);

  useEffect(() => {
    const missingIds = (genre?.video_ids ?? []).filter((id) => !knownVideos[id]);
    if (missingIds.length === 0) return;
    let active = true;
    void Promise.allSettled(missingIds.map((id) => getVideo(id))).then((responses) => {
      if (!active) return;
      setKnownVideos((current) => {
        const next = { ...current };
        responses.forEach((response) => {
          if (response.status === "fulfilled") {
            const video = response.value;
            next[video.id] = { id: video.id, name: video.title, releaseYear: video.release_year, previewUrl: null };
          }
        });
        return next;
      });
    });
    return () => { active = false; };
  }, [genre?.id]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(query.trim());
    }, 280);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    let active = true;
    setLoadingVideos(true);
    void getVideos(0, MOVIE_RESULT_LIMIT, debouncedQuery)
      .then((response) => {
        if (!active) return;
        setResults(response.items);
        setKnownVideos((current) => ({
          ...current,
          ...Object.fromEntries(response.items.map((video) => [video.id, toChoice(video)])),
        }));
      })
      .catch((cause: unknown) => {
        if (active) setError(cause instanceof Error ? cause.message : "Не удалось найти фильмы");
      })
      .finally(() => { if (active) setLoadingVideos(false); });
    return () => { active = false; };
  }, [debouncedQuery]);

  const selected = useMemo(() => [...selectedIds].map((id) => knownVideos[id] ?? { id, name: `Фильм ${id.slice(0, 8)}`, releaseYear: 0, previewUrl: null }), [selectedIds, knownVideos]);

  function toggleVideo(id: string) {
    setSelectedIds((current) => {
      const next = new Set(current);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    const normalizedName = name.trim();
    if (!normalizedName) return setError("Укажите название жанра.");
    if (genres.some((item) => item.id !== genre?.id && item.name.toLocaleLowerCase("ru") === normalizedName.toLocaleLowerCase("ru"))) {
      return setError("Жанр с таким названием уже существует.");
    }
    setSaving(true);
    setError("");
    try {
      await onSave(normalizedName, [...selectedIds]);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Не удалось сохранить жанр");
      setSaving(false);
    }
  }

  return (
    <div className="genre-editor-overlay" role="presentation" onClick={(event) => { if (event.target === event.currentTarget && !saving) onClose(); }}>
      <section className="genre-editor-dialog" role="dialog" aria-modal="true" aria-label={genre ? `Редактирование жанра ${genre.name}` : "Создание жанра"}>
        <header className="genre-editor-heading">
          <div>
            <span className="eyebrow">Управление медиатекой</span>
            <h2>{genre ? "Редактировать жанр" : "Новый жанр"}</h2>
            <p>Назовите жанр и выберите фильмы, которые в него входят.</p>
          </div>
          <button className="genre-editor-close" type="button" onClick={onClose} disabled={saving} aria-label="Закрыть окно жанра">
            <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M5 5l14 14M19 5L5 19" stroke="currentColor" strokeWidth="2" strokeLinecap="round" /></svg>
          </button>
        </header>

        <form onSubmit={(event) => void submit(event)}>
          <div className="genre-editor-content">
            <label className="genre-editor-name">
              <span>Название жанра</span>
              <input autoFocus value={name} onChange={(event) => setName(event.target.value)} maxLength={100} placeholder="Например, Драма" disabled={saving} />
            </label>

            <div className="genre-editor-selection">
              <div className="genre-editor-section-title"><h3>Фильмы в жанре</h3><span>{selectedIds.size} выбрано</span></div>
              {selected.length > 0 ? (
                <div className="genre-selected-films">
                  {selected.map((video) => (
                    <button type="button" key={video.id} onClick={() => toggleVideo(video.id)} disabled={saving} title="Убрать из жанра">
                      {video.name}<span aria-hidden="true">×</span>
                    </button>
                  ))}
                </div>
              ) : <p className="genre-selection-empty">Пока ничего не выбрано. Найдите фильмы ниже и отметьте нужные.</p>}
            </div>

            <label className="genre-editor-search">
              <span>Найти фильм</span>
              <input type="search" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Поиск по названию" disabled={saving} />
            </label>

            <div className="genre-movie-list" aria-busy={loadingVideos}>
              {results.map((video) => (
                <label className="genre-movie-option" key={video.id}>
                  <span className="genre-movie-preview">{video.preview_url ? <img src={video.preview_url} alt="" loading="lazy" /> : <span aria-hidden="true">▶</span>}</span>
                  <span className="genre-movie-copy"><strong>{video.name}</strong><small>{video.release_year || "Год не указан"}</small></span>
                  <input type="checkbox" checked={selectedIds.has(video.id)} onChange={() => toggleVideo(video.id)} disabled={saving} aria-label={`Добавить «${video.name}» в жанр`} />
                </label>
              ))}
              {loadingVideos && <p className="genre-movie-message">Ищем фильмы…</p>}
              {!loadingVideos && results.length === 0 && <p className="genre-movie-message">{query ? "Фильмы по этому запросу не найдены." : "В медиатеке пока нет фильмов."}</p>}
            </div>
          </div>
          <footer className="genre-editor-footer">
            {error ? <p className="genre-editor-error" role="alert">{error}</p> : <span>Можно выбрать несколько фильмов</span>}
            <div><button className="button button-ghost" type="button" onClick={onClose} disabled={saving}>Отмена</button><button className="button button-primary" type="submit" disabled={saving || !name.trim()}>{saving ? "Сохраняем…" : genre ? "Сохранить изменения" : "Создать жанр"}</button></div>
          </footer>
        </form>
      </section>
    </div>
  );
}

function toChoice(video: VideoListItem): MovieChoice {
  return { id: video.id, name: video.name, releaseYear: video.release_year, previewUrl: video.preview_url };
}
