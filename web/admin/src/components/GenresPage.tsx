import { useEffect, useMemo, useState } from "react";
import { createGenre, deleteGenre, getGenres, getVideos, updateGenre } from "../lib/api";
import type { Genre, VideoListItem } from "../lib/types";
import { GenreEditorModal } from "./GenreEditorModal";
import { ShelfSkeleton, VideoShelf, type Shelf } from "./HomePage";

interface GenresPageProps {
  onWatchVideo: (videoId: string) => void;
  onOpenCatalog: (genre?: string) => void;
  managementMode?: boolean;
  confirmDelete?: boolean;
  onManage?: () => void;
  onBrowse?: () => void;
}

const GENRE_SHELF_SIZE = 24;

export function GenresPage({ onWatchVideo, onOpenCatalog, managementMode = false, confirmDelete = true, onManage, onBrowse }: GenresPageProps) {
  const [genres, setGenres] = useState<Genre[]>([]);
  const [genreVideos, setGenreVideos] = useState<Record<string, VideoListItem[]>>({});
  const [search, setSearch] = useState("");
  const [editor, setEditor] = useState<Genre | "new" | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    void loadGenres();
  }, []);

  async function loadGenres() {
    setLoading(true);
    setError("");
    try {
      const response = await getGenres();
      const sortedGenres = sortGenres(response.items);
      setGenres(sortedGenres);

      const shelves = await Promise.all(sortedGenres.map(async (genre) => {
        const videos = await getVideos(0, GENRE_SHELF_SIZE, "", genre.name);
        return [genre.id, videos.items] as const;
      }));
      setGenreVideos(Object.fromEntries(shelves));
    } catch (loadError) {
      setError(errorMessage(loadError, "Не удалось загрузить жанры"));
    } finally {
      setLoading(false);
    }
  }

  async function saveGenre(name: string, videoIds: string[]) {
    if (editor === "new") await createGenre(name, videoIds);
    else if (editor) await updateGenre(editor.id, name, videoIds);
    setEditor(null);
    await loadGenres();
  }

  async function removeGenre(genre: Genre) {
    if (confirmDelete && !window.confirm(`Удалить жанр «${genre.name}»?\n\nОн будет также снят со всех видео.`)) return;

    setSaving(true);
    setError("");
    try {
      await deleteGenre(genre.id);
      setGenres((current) => current.filter((item) => item.id !== genre.id));
      setGenreVideos((current) => {
        const next = { ...current };
        delete next[genre.id];
        return next;
      });
      if (editor !== "new" && editor?.id === genre.id) setEditor(null);
    } catch (deleteError) {
      setError(errorMessage(deleteError, "Не удалось удалить жанр"));
    } finally {
      setSaving(false);
    }
  }

  const visibleGenres = useMemo(() => {
    const normalizedSearch = search.trim().toLocaleLowerCase("ru");
    if (!normalizedSearch) return genres;
    return genres.filter((genre) => genre.name.toLocaleLowerCase("ru").includes(normalizedSearch));
  }, [genres, search]);

  const shelves = useMemo<Shelf[]>(() => visibleGenres.map((genre) => ({
    id: `genre-${genre.id}`,
    title: genre.name,
    subtitle: `${formatMovieCount(genre.video_ids?.length ?? genreVideos[genre.id]?.length ?? 0)} в подборке`,
    genre: genre.name,
    items: genreVideos[genre.id] ?? [],
  })), [genreVideos, visibleGenres]);

  if (!managementMode) {
    return (
      <main className="genres-library-page">
        <section className="genres-library-heading">
          <div>
            <span className="eyebrow">Каталог по жанрам</span>
            <h1>Жанры</h1>
          </div>
          <div className="genres-library-tools">
            <label className="genres-search">
              <span aria-hidden="true">⌕</span>
              <input
                type="search"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Найти жанр"
                aria-label="Поиск жанра по названию"
              />
            </label>
            <button className="button genres-settings-button" type="button" onClick={onManage}>
              Настроить жанры
            </button>
          </div>
        </section>

        {error && <div className="alert error home-error">{error}</div>}

        <div className="home-shelves genre-shelves" aria-busy={loading}>
          {loading ? (
            Array.from({ length: 3 }, (_, index) => <ShelfSkeleton key={index} />)
          ) : shelves.length > 0 ? (
            shelves.map((shelf) => (
              <VideoShelf
                key={shelf.id}
                shelf={shelf}
                onWatchVideo={onWatchVideo}
                onOpenCatalog={onOpenCatalog}
              />
            ))
          ) : (
            <GenreEmptyState
              searched={genres.length > 0}
              query={search}
              onAction={genres.length === 0 ? () => setEditor("new") : undefined}
            />
          )}
        </div>
        {editor === "new" && <GenreEditorModal
          genre={null}
          genres={genres}
          initialVideos={[]}
          onClose={() => setEditor(null)}
          onSave={saveGenre}
        />}
      </main>
    );
  }

  return (
    <main className="page-shell genres-page">
      <section className="page-heading compact-heading">
        <div>
          <span className="eyebrow">Управление медиатекой</span>
          <h1>Жанры</h1>
        </div>
        <div className="genre-settings-intro">
          <p>Создавайте подборки и выбирайте фильмы для каждого жанра.</p>
          <button className="button button-ghost" type="button" onClick={onBrowse}>
            ← Вернуться к фильмам
          </button>
        </div>
      </section>

      <section className="genres-manager">
        <div className="genres-manager-toolbar">
          <label className="genres-search">
            <span aria-hidden="true">⌕</span>
            <input type="search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Поиск жанров" aria-label="Поиск жанров" />
          </label>
          <button className="button button-primary" type="button" onClick={() => setEditor("new")}>+ Создать жанр</button>
        </div>

        {error && <div className="alert error wide-alert">{error}</div>}

        <div className="genres-list-heading">
          <span>Список жанров</span>
          <strong>{visibleGenres.length}</strong>
        </div>

        {loading ? (
          <p className="genres-empty">Загружаем жанры…</p>
        ) : visibleGenres.length === 0 ? (
          <GenreEmptyState searched={genres.length > 0} query={search} onAction={genres.length === 0 ? () => setEditor("new") : undefined} />
        ) : (
          <div className="genres-list">
            {visibleGenres.map((genre) => (
              <article className="genre-row" key={genre.id}>
                <div className="genre-row-info"><strong>{genre.name}</strong><small>{formatMovieCount(genre.video_ids?.length ?? genreVideos[genre.id]?.length ?? 0)}</small></div>
                <div className="genre-row-actions">
                  <button className="button button-ghost" type="button" onClick={() => {
                    if (!genre.video_ids) return setError("Перезапустите бэкенд, чтобы редактировать фильмы жанра.");
                    setError("");
                    setEditor(genre);
                  }} disabled={saving}>Редактировать</button>
                  <button className="button genre-delete-button" type="button" onClick={() => void removeGenre(genre)} disabled={saving}>Удалить</button>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
      {editor && <GenreEditorModal
        key={editor === "new" ? "new" : editor.id}
        genre={editor === "new" ? null : editor}
        genres={genres}
        initialVideos={editor === "new" ? [] : genreVideos[editor.id] ?? []}
        onClose={() => setEditor(null)}
        onSave={saveGenre}
      />}
    </main>
  );
}

function GenreEmptyState({ searched, query = "", onAction }: { searched: boolean; query?: string; onAction?: () => void }) {
  return (
    <div className="genres-library-empty genre-empty-state">
      <span className="genre-empty-art" aria-hidden="true">
        <svg viewBox="0 0 96 96" fill="none">
          <rect x="20" y="22" width="56" height="52" rx="11" stroke="currentColor" strokeWidth="3" />
          <path d="M33 23v50M63 23v50M21 37h11m-11 22h11m32-22h11m-11 22h11" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
          <path d="m42 41 16 7-16 7V41Z" fill="currentColor" />
        </svg>
      </span>
      <h2>{searched ? "Жанр не найден" : "Жанров пока нет"}</h2>
      <p>{searched ? `По запросу «${query.trim()}» ничего не нашлось. Попробуйте другое название.` : "Создайте первый жанр и соберите в нём фильмы — здесь появится новая подборка."}</p>
      {onAction && <button className="button button-primary" type="button" onClick={onAction}>{searched ? "Создать жанр" : "Создать первый жанр"}</button>}
    </div>
  );
}

function sortGenres(genres: Genre[]): Genre[] {
  return [...genres].sort((left, right) => left.name.localeCompare(right.name, "ru"));
}

function formatMovieCount(count: number): string {
  const lastTwoDigits = count % 100;
  const lastDigit = count % 10;
  const word = lastTwoDigits >= 11 && lastTwoDigits <= 19
    ? "фильмов"
    : lastDigit === 1
      ? "фильм"
      : lastDigit >= 2 && lastDigit <= 4 ? "фильма" : "фильмов";
  return `${count} ${word}`;
}

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}
