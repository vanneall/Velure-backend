import { useEffect, useState, type FormEvent } from "react";
import { createActor, deleteActor, getActor, getActors, getVideos, updateActor } from "../lib/api";
import { emptyActorInput, generateActorInput } from "../lib/actorData";
import type { ActorInput, ActorListItem, VideoListItem } from "../lib/types";

const PAGE_SIZE = 12;

export function ActorsPage() {
  const [actors, setActors] = useState<ActorListItem[]>([]);
  const [videos, setVideos] = useState<VideoListItem[]>([]);
  const [draft, setDraft] = useState<ActorInput>(emptyActorInput());
  const [editingId, setEditingId] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [query, setQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    void getVideos(0, 100).then((response) => setVideos(response.items)).catch(() => setVideos([]));
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(query.trim()), 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");
    void getActors(page, PAGE_SIZE, debouncedQuery)
      .then(async (response) => {
        if (!active) return;
        setActors(response.items);
        if (response.items.length < PAGE_SIZE) return setHasNext(false);
        const next = await getActors(page + 1, PAGE_SIZE, debouncedQuery);
        if (active) setHasNext(next.items.length > 0);
      })
      .catch((cause: unknown) => active && setError(message(cause, "Не удалось загрузить актёров")))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [page, debouncedQuery, revision]);

  function change(patch: Partial<ActorInput>) { setDraft((current) => ({ ...current, ...patch })); }

  async function edit(actor: ActorListItem) {
    setSaving(true);
    setError("");
    try {
      const details = await getActor(actor.id);
      setEditingId(actor.id);
      setDraft({
        fullName: details.full_name, birthYear: details.birth_year, country: details.country,
        biography: details.biography, avatarUrl: details.avatar_url ?? "",
        videoIds: details.films.map((film) => film.id),
      });
      window.scrollTo({ top: 0, behavior: "smooth" });
    } catch (cause) { setError(message(cause, "Не удалось получить актёра")); }
    finally { setSaving(false); }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!draft.fullName.trim() || !draft.country.trim()) return setError("Укажите полное имя и страну.");
    setSaving(true);
    setError("");
    try {
      if (editingId) await updateActor(editingId, draft); else await createActor(draft);
      cancelEditing();
      setRevision((value) => value + 1);
    } catch (cause) { setError(message(cause, "Не удалось сохранить актёра")); }
    finally { setSaving(false); }
  }

  async function remove(actor: ActorListItem) {
    if (!window.confirm(`Удалить актёра «${actor.full_name}»?\n\nОн будет удалён из всех фильмов, сами фильмы останутся.`)) return;
    setSaving(true);
    setError("");
    try {
      await deleteActor(actor.id);
      if (editingId === actor.id) cancelEditing();
      setRevision((value) => value + 1);
    } catch (cause) { setError(message(cause, "Не удалось удалить актёра")); }
    finally { setSaving(false); }
  }

  function cancelEditing() { setEditingId(null); setDraft(emptyActorInput()); }

  function toggleVideo(videoId: string) {
    change({ videoIds: draft.videoIds.includes(videoId)
      ? draft.videoIds.filter((id) => id !== videoId)
      : [...draft.videoIds, videoId] });
  }

  return (
    <main className="page-shell actors-page">
      <section className="page-heading compact-heading actors-heading">
        <div><span className="eyebrow">Cast management</span><h1>Актёры</h1></div>
        <p>Создавайте карточки актёров и назначайте им фильмы. Удаление актёра не удаляет видео.</p>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className="actor-workspace">
        <form className="actor-form" onSubmit={(event) => void submit(event)}>
          <header>
            <div><span className="panel-label">{editingId ? "Редактирование" : "Новая карточка"}</span><h2>{editingId ? draft.fullName : "Добавить актёра"}</h2></div>
            <button type="button" className="button button-ghost" onClick={() => setDraft(generateActorInput(videos.map((video) => video.id)))} disabled={saving}>Сгенерировать данные</button>
          </header>

          <div className="actor-profile-fields">
            <div className="actor-avatar-preview">
              {draft.avatarUrl ? <img src={draft.avatarUrl} alt="Предпросмотр аватарки" /> : <span>{initials(draft.fullName)}</span>}
            </div>
            <div className="actor-fields-grid">
              <label><span>Полное имя</span><input value={draft.fullName} onChange={(e) => change({ fullName: e.target.value })} maxLength={255} required disabled={saving} /></label>
              <label><span>Год рождения</span><input type="number" min="1800" max={new Date().getFullYear()} value={draft.birthYear} onChange={(e) => change({ birthYear: Number(e.target.value) })} required disabled={saving} /></label>
              <label><span>Страна</span><input value={draft.country} onChange={(e) => change({ country: e.target.value })} maxLength={100} required disabled={saving} /></label>
              <label><span>URL аватарки</span><input type="url" value={draft.avatarUrl} onChange={(e) => change({ avatarUrl: e.target.value })} maxLength={2048} placeholder="https://…" disabled={saving} /></label>
            </div>
          </div>

          <label className="actor-biography"><span>Биография</span><textarea value={draft.biography} onChange={(e) => change({ biography: e.target.value })} maxLength={5000} rows={5} disabled={saving} /><small>{draft.biography.length}/5000</small></label>

          <fieldset className="actor-film-picker" disabled={saving}>
            <legend>Фильмография · выбрано {draft.videoIds.length}</legend>
            {videos.length === 0 ? <p>Сначала загрузите видео.</p> : (
              <div>{videos.map((video) => (
                <label className={draft.videoIds.includes(video.id) ? "selected" : ""} key={video.id}>
                  <input type="checkbox" checked={draft.videoIds.includes(video.id)} onChange={() => toggleVideo(video.id)} />
                  {video.preview_url ? <img src={video.preview_url} alt="" /> : <span className="actor-film-placeholder">▶</span>}
                  <strong>{video.name}</strong><small>{video.release_year}</small>
                </label>
              ))}</div>
            )}
          </fieldset>

          <div className="actor-form-actions">
            <button className="button button-primary" type="submit" disabled={saving}>{saving ? "Сохраняем…" : editingId ? "Сохранить изменения" : "Создать актёра"}</button>
            {editingId && <button className="button button-ghost" type="button" onClick={cancelEditing} disabled={saving}>Отмена</button>}
          </div>
        </form>

        <section className="actor-directory">
          <header><div><span className="panel-label">Справочник</span><h2>Все актёры</h2></div><input type="search" value={query} onChange={(e) => { setQuery(e.target.value); setPage(0); }} placeholder="Поиск по имени" /></header>
          {loading ? <p className="actors-empty">Загружаем актёров…</p> : actors.length === 0 ? <p className="actors-empty">Актёров пока нет.</p> : (
            <div className="actor-list">{actors.map((actor) => (
              <article className="actor-card" key={actor.id}>
                <div className="actor-card-avatar">{actor.avatar_url ? <img src={actor.avatar_url} alt="" /> : <span>{initials(actor.full_name)}</span>}</div>
                <div className="actor-card-info"><h3>{actor.full_name}</h3><p>{actor.country} · {actor.birth_year}</p><small>{actor.films_count} в фильмографии</small></div>
                <div className="actor-card-actions"><button type="button" onClick={() => void edit(actor)} disabled={saving}>Редактировать</button><button type="button" onClick={() => void remove(actor)} disabled={saving}>Удалить</button></div>
              </article>
            ))}</div>
          )}
          <nav className="pagination"><button type="button" onClick={() => setPage((v) => v - 1)} disabled={!page || loading}>← Назад</button><span>{page + 1}</span><button type="button" onClick={() => setPage((v) => v + 1)} disabled={!hasNext || loading}>Вперёд →</button></nav>
        </section>
      </section>
    </main>
  );
}

function initials(name: string): string { return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "A"; }
function message(error: unknown, fallback: string): string { return error instanceof Error ? error.message : fallback; }
