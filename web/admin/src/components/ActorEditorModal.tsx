import { useEffect, useState, type FormEvent } from "react";
import { getVideos } from "../lib/api";
import { emptyActorInput, generateActorInput } from "../lib/actorData";
import type { Actor, ActorFilm, ActorInput, VideoListItem } from "../lib/types";

interface ActorEditorModalProps {
  actor: (Actor & { films: ActorFilm[] }) | null;
  onClose: () => void;
  onSave: (draft: ActorInput) => Promise<void>;
}

const MOVIE_RESULT_LIMIT = 10;

export function ActorEditorModal({ actor, onClose, onSave }: ActorEditorModalProps) {
  const [draft, setDraft] = useState<ActorInput>(() => actor ? {
    fullName: actor.full_name,
    birthDate: actor.birth_info.date ?? "",
    birthCountry: actor.birth_info.country ?? "",
    birthCity: actor.birth_info.city ?? "",
    biography: actor.biography,
    avatarUrl: actor.avatar_url ?? "",
    startedYear: actor.filmography.started_year,
    endedYear: actor.filmography.ended_year,
    videoIds: actor.films.map((film) => film.id),
  } : emptyActorInput());
  const [knownFilms, setKnownFilms] = useState<Record<string, string>>(() =>
    Object.fromEntries((actor?.films ?? []).map((film) => [film.id, film.title])),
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
    const timer = window.setTimeout(() => setDebouncedQuery(query.trim()), 280);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    let active = true;
    setLoadingVideos(true);
    void getVideos(0, MOVIE_RESULT_LIMIT, debouncedQuery)
      .then((response) => {
        if (!active) return;
        setResults(response.items);
        setKnownFilms((current) => ({
          ...current,
          ...Object.fromEntries(response.items.map((video) => [video.id, video.name])),
        }));
      })
      .catch((cause: unknown) => { if (active) setError(message(cause, "Не удалось найти фильмы")); })
      .finally(() => { if (active) setLoadingVideos(false); });
    return () => { active = false; };
  }, [debouncedQuery]);

  function change(patch: Partial<ActorInput>) {
    setDraft((current) => ({ ...current, ...patch }));
  }

  function toggleVideo(id: string) {
    setDraft((current) => ({
      ...current,
      videoIds: current.videoIds.includes(id)
        ? current.videoIds.filter((videoId) => videoId !== id)
        : [...current.videoIds, id],
    }));
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!draft.fullName.trim()) return setError("Укажите полное имя.");
    if (!draft.birthDate) return setError("Укажите дату рождения: текущее API требует её при сохранении.");
    if (draft.birthCity.trim() && !draft.birthCountry.trim()) return setError("Укажите страну рождения, чтобы сохранить город.");
    if (draft.startedYear && draft.endedYear && draft.startedYear > draft.endedYear) return setError("Год окончания не может быть раньше года начала.");
    setSaving(true);
    setError("");
    try {
      await onSave(draft);
    } catch (cause) {
      setError(message(cause, "Не удалось сохранить актёра"));
      setSaving(false);
    }
  }

  return (
    <div className="genre-editor-overlay" role="presentation" onClick={(event) => { if (event.target === event.currentTarget && !saving) onClose(); }}>
      <section className="genre-editor-dialog actor-editor-dialog" role="dialog" aria-modal="true" aria-label={actor ? `Редактирование актёра ${actor.full_name}` : "Создание актёра"}>
        <header className="genre-editor-heading">
          <div><span className="eyebrow">Управление медиатекой</span><h2>{actor ? "Редактировать актёра" : "Новый актёр"}</h2><p>Заполните карточку и выберите фильмы с участием актёра.</p></div>
          <button className="genre-editor-close" type="button" onClick={onClose} disabled={saving} aria-label="Закрыть окно актёра"><svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M5 5l14 14M19 5L5 19" stroke="currentColor" strokeWidth="2" strokeLinecap="round" /></svg></button>
        </header>
        <form onSubmit={(event) => void submit(event)}>
          <div className="genre-editor-content actor-editor-content">
            <div className="actor-editor-profile">
              <div className="actor-avatar-preview">{draft.avatarUrl ? <img src={draft.avatarUrl} alt="Предпросмотр аватарки" /> : <span>{initials(draft.fullName)}</span>}</div>
              <div className="actor-fields-grid">
                <label><span>Полное имя</span><input autoFocus value={draft.fullName} onChange={(event) => change({ fullName: event.target.value })} maxLength={255} required disabled={saving} /></label>
                <label><span>Дата рождения</span><input type="date" min="1800-01-01" max={new Date().toISOString().slice(0, 10)} value={draft.birthDate} onChange={(event) => change({ birthDate: event.target.value })} required disabled={saving} /></label>
                <label><span>Страна рождения</span><input value={draft.birthCountry} onChange={(event) => change({ birthCountry: event.target.value, ...(event.target.value.trim() ? {} : { birthCity: "" }) })} maxLength={100} disabled={saving} /></label>
                <label><span>Город рождения</span><input value={draft.birthCity} onChange={(event) => change({ birthCity: event.target.value })} maxLength={100} disabled={saving || !draft.birthCountry.trim()} /></label>
                <label><span>URL аватарки</span><input type="url" value={draft.avatarUrl} onChange={(event) => change({ avatarUrl: event.target.value })} maxLength={2048} placeholder="https://…" disabled={saving} /></label>
                <label><span>Начал сниматься, год</span><input type="number" min="1800" max="2100" value={draft.startedYear ?? ""} onChange={(event) => change({ startedYear: event.target.value ? Number(event.target.value) : null })} disabled={saving} /></label>
                <label><span>Закончил сниматься, год</span><input type="number" min="1800" max="2100" value={draft.endedYear ?? ""} onChange={(event) => change({ endedYear: event.target.value ? Number(event.target.value) : null })} disabled={saving} /></label>
              </div>
            </div>
            <label className="actor-biography"><span>Биография</span><textarea value={draft.biography} onChange={(event) => change({ biography: event.target.value })} maxLength={5000} rows={5} disabled={saving} /><small>{draft.biography.length}/5000</small></label>
            <div className="actor-editor-film-section">
              <div className="genre-editor-section-title"><h3>Фильмография</h3><span>{draft.videoIds.length} выбрано</span></div>
              {draft.videoIds.length > 0 ? <div className="genre-selected-films">{draft.videoIds.map((id) => (
                <button type="button" key={id} onClick={() => toggleVideo(id)} disabled={saving} title="Убрать из фильмографии">{knownFilms[id] ?? `Фильм ${id.slice(0, 8)}`}<span aria-hidden="true">×</span></button>
              ))}</div> : <p className="genre-selection-empty">Пока нет фильмов. Найдите их ниже и отметьте нужные.</p>}
            </div>
            <label className="genre-editor-search"><span>Найти фильм</span><input type="search" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Поиск по названию" disabled={saving} /></label>
            <div className="genre-movie-list" aria-busy={loadingVideos}>
              {results.map((video) => (
                <label className="genre-movie-option" key={video.id}>
                  <span className="genre-movie-preview">{video.preview_url ? <img src={video.preview_url} alt="" loading="lazy" /> : <span aria-hidden="true">▶</span>}</span>
                  <span className="genre-movie-copy"><strong>{video.name}</strong><small>{video.release_year || "Год не указан"}</small></span>
                  <input type="checkbox" checked={draft.videoIds.includes(video.id)} onChange={() => toggleVideo(video.id)} disabled={saving} aria-label={`Добавить «${video.name}» в фильмографию`} />
                </label>
              ))}
              {loadingVideos && <p className="genre-movie-message">Ищем фильмы…</p>}
              {!loadingVideos && results.length === 0 && <p className="genre-movie-message">{query ? "Фильмы по этому запросу не найдены." : "В медиатеке пока нет фильмов."}</p>}
            </div>
          </div>
          <footer className="genre-editor-footer">
            {error ? <p className="genre-editor-error" role="alert">{error}</p> : <div className="actor-editor-generator"><button className="button button-ghost" type="button" onClick={() => setDraft((current) => ({ ...current, ...generateActorInput(current.videoIds), fullName: current.fullName }))} disabled={saving}>Сгенерировать данные</button><small>Будут заполнены примерные значения — проверьте их перед сохранением.</small></div>}
            <div><button className="button button-ghost" type="button" onClick={onClose} disabled={saving}>Отмена</button><button className="button button-primary" type="submit" disabled={saving || !draft.fullName.trim()}>{saving ? "Сохраняем…" : actor ? "Сохранить изменения" : "Создать актёра"}</button></div>
          </footer>
        </form>
      </section>
    </div>
  );
}

function initials(name: string): string { return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "A"; }
function message(error: unknown, fallback: string): string { return error instanceof Error ? error.message : fallback; }
