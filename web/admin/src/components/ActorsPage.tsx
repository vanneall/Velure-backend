import { useEffect, useRef, useState } from "react";
import { ArrowLeft, Plus } from "lucide-react";
import { createActor, deleteActor, deleteActors, getActor, getActorVideos, getActors, updateActor } from "../lib/api";
import type { Actor, ActorFilm, ActorInput, ActorListItem } from "../lib/types";
import { ActorDetailsModal } from "./ActorDetailsModal";
import { ActorEditorModal } from "./ActorEditorModal";

const PAGE_SIZE = 12;
const FILM_PAGE_SIZE = 100;
type EditableActor = Actor & { films: ActorFilm[] };

interface ActorsPageProps {
  managementMode?: boolean;
  confirmDelete?: boolean;
  onWatchVideo: (videoId: string) => void;
  onManage?: () => void;
  onBrowse?: () => void;
}

export function ActorsPage({ managementMode = false, confirmDelete = true, onWatchVideo, onManage, onBrowse }: ActorsPageProps) {
  const [actors, setActors] = useState<ActorListItem[]>([]);
  const [editor, setEditor] = useState<EditableActor | "new" | null>(null);
  const [query, setQuery] = useState("");
  const [listRequest, setListRequest] = useState({ query: "", bornAfter: "", bornBefore: "", offset: 0, refresh: 0 });
  const [hasMore, setHasMore] = useState(true);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [selectedActorIds, setSelectedActorIds] = useState<Set<string>>(new Set());
  const [error, setError] = useState("");
  const [selectedActor, setSelectedActor] = useState<Actor | null>(null);
  const [detailTarget, setDetailTarget] = useState<ActorListItem | null>(null);
  const [detailError, setDetailError] = useState("");
  const [detailsLoading, setDetailsLoading] = useState(false);
  const detailRequestId = useRef(0);
  const loadMoreRef = useRef<HTMLDivElement>(null);
  const requestingMoreRef = useRef(true);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      const normalizedQuery = query.trim();
      setListRequest((current) => current.query === normalizedQuery
        ? current
        : { ...current, query: normalizedQuery, offset: 0, refresh: current.refresh + 1 });
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    let active = true;
    requestingMoreRef.current = true;
    setLoading(true);
    setError("");
    if (listRequest.offset === 0) {
      setActors([]);
      setHasMore(true);
    }
    void getActors(PAGE_SIZE, listRequest.offset, listRequest.query, listRequest.bornAfter, listRequest.bornBefore)
      .then((response) => {
        if (!active) return;
        setActors((current) => {
          if (listRequest.offset === 0) return response.items;
          const existingIds = new Set(current.map((actor) => actor.id));
          return [...current, ...response.items.filter((item) => !existingIds.has(item.id))];
        });
        setHasMore(response.items.length === PAGE_SIZE);
      })
      .catch((cause: unknown) => active && setError(message(cause, "Не удалось загрузить актёров")))
      .finally(() => {
        if (!active) return;
        requestingMoreRef.current = false;
        setLoading(false);
      });
    return () => { active = false; };
  }, [listRequest]);

  useEffect(() => {
    const target = loadMoreRef.current;
    if (!target || loading || !hasMore || error || actors.length === 0) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting || requestingMoreRef.current) return;
      requestingMoreRef.current = true;
      observer.disconnect();
      setListRequest((current) => ({ ...current, offset: current.offset + PAGE_SIZE }));
    }, { rootMargin: "320px 0px" });
    observer.observe(target);
    return () => observer.disconnect();
  }, [actors.length, error, hasMore, loading, listRequest]);

  async function edit(actor: ActorListItem) {
    setSaving(true);
    setError("");
    try {
      const details = await getActor(actor.id);
      const films: ActorFilm[] = [];
      let offset = 0;
      let page: ActorFilm[];
      do {
        ({ items: page } = await getActorVideos(actor.id, FILM_PAGE_SIZE, offset));
        films.push(...page);
        offset += page.length;
      } while (page.length === FILM_PAGE_SIZE);
      setEditor({ ...details, films });
    } catch (cause) { setError(message(cause, "Не удалось получить актёра")); }
    finally { setSaving(false); }
  }

  async function saveActor(draft: ActorInput) {
    if (editor === "new") await createActor(draft);
    else if (editor) await updateActor(editor.id, draft);
    setEditor(null);
    setListRequest((current) => ({ ...current, offset: 0, refresh: current.refresh + 1 }));
  }

  async function remove(actor: ActorListItem) {
    if (confirmDelete && !window.confirm(`Удалить актёра «${actor.name}»?\n\nОн будет удалён из всех фильмов, сами фильмы останутся.`)) return;
    setSaving(true);
    setError("");
    try {
      await deleteActor(actor.id);
      setSelectedActorIds((current) => { const next = new Set(current); next.delete(actor.id); return next; });
      if (editor !== "new" && editor?.id === actor.id) setEditor(null);
      setListRequest((current) => ({ ...current, offset: 0, refresh: current.refresh + 1 }));
    } catch (cause) { setError(message(cause, "Не удалось удалить актёра")); }
    finally { setSaving(false); }
  }

  async function removeSelected() {
    const selectedIds = [...selectedActorIds];
    if (!selectedIds.length) return;
    if (confirmDelete && !window.confirm(`Удалить ${selectedIds.length} актёров?\n\nСвязи с фильмами будут удалены, сами фильмы останутся.`)) return;
    setSaving(true);
    setError("");
    try {
      await deleteActors(selectedIds);
      setSelectedActorIds(new Set());
      setListRequest((current) => ({ ...current, offset: 0, refresh: current.refresh + 1 }));
    } catch (cause) { setError(message(cause, "Не удалось удалить актёров")); }
    finally { setSaving(false); }
  }

  function toggleSelected(actorId: string) {
    setSelectedActorIds((current) => {
      const next = new Set(current);
      if (next.has(actorId)) next.delete(actorId); else next.add(actorId);
      return next;
    });
  }

  function toggleAllLoaded() {
    const allLoadedSelected = actors.every((actor) => selectedActorIds.has(actor.id));
    setSelectedActorIds((current) => {
      const next = new Set(current);
      actors.forEach((actor) => allLoadedSelected ? next.delete(actor.id) : next.add(actor.id));
      return next;
    });
  }

  async function showActor(actor: ActorListItem) {
    const requestId = ++detailRequestId.current;
    setDetailTarget(actor);
    setSelectedActor(null);
    setDetailsLoading(true);
    setDetailError("");
    try {
      const details = await getActor(actor.id);
      if (requestId === detailRequestId.current) setSelectedActor(details);
    } catch (cause) {
      if (requestId === detailRequestId.current) setDetailError(message(cause, "Не удалось открыть карточку актёра"));
    } finally {
      if (requestId === detailRequestId.current) setDetailsLoading(false);
    }
  }

  function closeActor() {
    detailRequestId.current += 1;
    setDetailTarget(null);
    setSelectedActor(null);
    setDetailError("");
    setDetailsLoading(false);
  }

  function changeBirthFilter(field: "bornAfter" | "bornBefore", value: string) {
    setListRequest((current) => ({ ...current, [field]: value, offset: 0, refresh: current.refresh + 1 }));
  }

  return (
    <main className="page-shell actors-page">
      <section className="page-heading compact-heading actors-heading">
        <div><span className="eyebrow">{managementMode ? "Управление медиатекой" : "Люди на экране"}</span><h1>Актёры</h1></div>
        <div className="page-heading-actions">
          <p>{managementMode ? "Создавайте карточки актёров и связывайте их с фильмами." : "Узнайте больше об актёрах и фильмах с их участием."}</p>
          <div className="actor-heading-buttons">
            {managementMode && selectedActorIds.size > 0 && <button className="button button-danger" type="button" onClick={() => void removeSelected()} disabled={saving}>Удалить выбранных ({selectedActorIds.size})</button>}
            {!managementMode && <button className="button button-primary" type="button" onClick={() => setEditor("new")}><Plus aria-hidden="true" size={16} /> Добавить актёра</button>}
            <button className="button button-ghost" type="button" onClick={managementMode ? onBrowse : onManage}>{managementMode ? <><ArrowLeft aria-hidden="true" size={16} /> К актёрам</> : "Настроить актёров"}</button>
          </div>
        </div>
      </section>

      {error && <div className="alert error wide-alert">{error}</div>}

      <section className={`actor-workspace ${managementMode ? "" : "browse-mode"}`}>
        <section className="actor-directory">
          <header><div className="actor-directory-heading"><span className="panel-label">Справочник</span><h2>Все актёры</h2></div><div className="actor-directory-tools"><input type="search" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Поиск по имени" aria-label="Поиск актёров по имени" />{managementMode && <button className="button button-primary" type="button" onClick={() => setEditor("new")}><Plus aria-hidden="true" size={16} /> Добавить актёра</button>}</div></header>
          {managementMode && actors.length > 0 && <div className="actor-selection-tools"><label><input type="checkbox" checked={actors.length > 0 && actors.every((actor) => selectedActorIds.has(actor.id))} onChange={toggleAllLoaded} /> Выбрать загруженных ({actors.length})</label>{selectedActorIds.size > 0 && <span>Выбрано: {selectedActorIds.size}</span>}</div>}
          <div className="actor-filters">
            <label><span>Родился не раньше</span><input type="date" min="1800-01-01" max={listRequest.bornBefore || undefined} value={listRequest.bornAfter} onChange={(event) => changeBirthFilter("bornAfter", event.target.value)} /></label>
            <label><span>Родился не позже</span><input type="date" min={listRequest.bornAfter || "1800-01-01"} max={new Date().toISOString().slice(0, 10)} value={listRequest.bornBefore} onChange={(event) => changeBirthFilter("bornBefore", event.target.value)} /></label>
            {(listRequest.bornAfter || listRequest.bornBefore) && <button type="button" className="button button-ghost" onClick={() => setListRequest((current) => ({ ...current, bornAfter: "", bornBefore: "", offset: 0, refresh: current.refresh + 1 }))}>Сбросить даты</button>}
            <small>Фильтр использует полную дату рождения актёра.</small>
          </div>
          {actors.length === 0 ? <p className="actors-empty">{loading ? "Загружаем актёров…" : error ? "Не удалось загрузить актёров." : query.trim() ? "Актёры не найдены." : "Актёров пока нет."}</p> : (
            <div className="actor-list">{actors.map((actor) => (
              managementMode ? (
                <article className={`actor-card ${selectedActorIds.has(actor.id) ? "selected" : ""}`} key={actor.id}>
                  <label className="actor-select-checkbox"><input type="checkbox" checked={selectedActorIds.has(actor.id)} onChange={() => toggleSelected(actor.id)} aria-label={`Выбрать ${actor.name}`} /></label>
                  <div className="actor-card-avatar">{actor.avatar_url ? <img src={actor.avatar_url} alt="" /> : <span>{initials(actor.name)}</span>}</div>
                  <div className="actor-card-info"><h3>{actor.name}</h3><p>Карточка актёра</p></div>
                  <div className="actor-card-actions"><button type="button" onClick={() => void edit(actor)} disabled={saving}>Редактировать</button><button type="button" onClick={() => void remove(actor)} disabled={saving}>Удалить</button></div>
                </article>
              ) : (
                <button className="actor-feature-card" key={actor.id} type="button" onClick={() => void showActor(actor)} aria-label={`Подробнее об актёре ${actor.name}`}>
                  {actor.avatar_url ? <img src={actor.avatar_url} alt="" loading="lazy" /> : <span className="actor-feature-placeholder">{initials(actor.name)}</span>}
                  <span className="actor-feature-shade" aria-hidden="true" />
                  <span className="actor-feature-name">{actor.name}</span>
                </button>
              )
            ))}</div>
          )}
          {hasMore && actors.length > 0 && <div className="actor-load-more" ref={loadMoreRef} aria-hidden="true" />}
          {loading && actors.length > 0 && <p className="actor-list-status" role="status">Загружаем ещё актёров…</p>}
          {error && <button className="button button-ghost actor-retry" type="button" onClick={() => setListRequest((current) => ({ ...current, refresh: current.refresh + 1 }))}>Повторить загрузку</button>}
        </section>
      </section>
      {detailTarget && <ActorDetailsModal preview={detailTarget} actor={selectedActor} loading={detailsLoading} error={detailError} onClose={closeActor} onRetry={() => void showActor(detailTarget)} onWatchVideo={onWatchVideo} />}
      {editor && <ActorEditorModal key={editor === "new" ? "new" : editor.id} actor={editor === "new" ? null : editor} onClose={() => setEditor(null)} onSave={saveActor} />}
    </main>
  );
}

function initials(name: string): string { return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase() || "A"; }
function message(error: unknown, fallback: string): string { return error instanceof Error ? error.message : fallback; }
