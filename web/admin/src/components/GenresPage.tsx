import { useEffect, useState, type FormEvent } from "react";
import { createGenre, deleteGenre, getGenres, updateGenre } from "../lib/api";
import type { Genre } from "../lib/types";

export function GenresPage() {
  const [genres, setGenres] = useState<Genre[]>([]);
  const [newName, setNewName] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingName, setEditingName] = useState("");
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
      setGenres(response.items);
    } catch (loadError) {
      setError(errorMessage(loadError, "Не удалось загрузить жанры"));
    } finally {
      setLoading(false);
    }
  }

  async function addGenre(event: FormEvent) {
    event.preventDefault();
    const name = newName.trim();
    if (!name) return;

    setSaving(true);
    setError("");
    try {
      const created = await createGenre(name);
      setGenres((current) => sortGenres([...current, created]));
      setNewName("");
    } catch (createError) {
      setError(errorMessage(createError, "Не удалось добавить жанр"));
    } finally {
      setSaving(false);
    }
  }

  function startEditing(genre: Genre) {
    setEditingId(genre.id);
    setEditingName(genre.name);
    setError("");
  }

  async function saveGenre(genre: Genre) {
    const name = editingName.trim();
    if (!name || name === genre.name) {
      setEditingId(null);
      return;
    }

    setSaving(true);
    setError("");
    try {
      const updated = await updateGenre(genre.id, name);
      setGenres((current) => sortGenres(current.map((item) => item.id === updated.id ? updated : item)));
      setEditingId(null);
    } catch (updateError) {
      setError(errorMessage(updateError, "Не удалось переименовать жанр"));
    } finally {
      setSaving(false);
    }
  }

  async function removeGenre(genre: Genre) {
    if (!window.confirm(`Удалить жанр «${genre.name}»?\n\nОн будет также снят со всех видео.`)) return;

    setSaving(true);
    setError("");
    try {
      await deleteGenre(genre.id);
      setGenres((current) => current.filter((item) => item.id !== genre.id));
      if (editingId === genre.id) setEditingId(null);
    } catch (deleteError) {
      setError(errorMessage(deleteError, "Не удалось удалить жанр"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <main className="page-shell genres-page">
      <section className="page-heading compact-heading">
        <div>
          <span className="eyebrow">Content taxonomy</span>
          <h1>Жанры</h1>
        </div>
        <p>Создавайте свой справочник. Жанры можно назначать видео при загрузке и редактировании.</p>
      </section>

      <section className="genres-manager">
        <form className="genre-create-form" onSubmit={(event) => void addGenre(event)}>
          <label>
            <span>Новый жанр</span>
            <input
              value={newName}
              onChange={(event) => setNewName(event.target.value)}
              placeholder="Например, Научное кино"
              maxLength={100}
              disabled={saving}
            />
          </label>
          <button className="button button-primary" type="submit" disabled={saving || !newName.trim()}>
            Добавить
          </button>
        </form>

        {error && <div className="alert error wide-alert">{error}</div>}

        <div className="genres-list-heading">
          <span>Список жанров</span>
          <strong>{genres.length}</strong>
        </div>

        {loading ? (
          <p className="genres-empty">Загружаем жанры…</p>
        ) : genres.length === 0 ? (
          <p className="genres-empty">Жанров пока нет. Добавьте первый жанр выше.</p>
        ) : (
          <div className="genres-list">
            {genres.map((genre) => (
              <article className="genre-row" key={genre.id}>
                {editingId === genre.id ? (
                  <input
                    autoFocus
                    value={editingName}
                    onChange={(event) => setEditingName(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter") void saveGenre(genre);
                      if (event.key === "Escape") setEditingId(null);
                    }}
                    maxLength={100}
                    disabled={saving}
                  />
                ) : (
                  <strong>{genre.name}</strong>
                )}
                <div className="genre-row-actions">
                  {editingId === genre.id ? (
                    <>
                      <button className="button button-primary" type="button" onClick={() => void saveGenre(genre)} disabled={saving || !editingName.trim()}>
                        Сохранить
                      </button>
                      <button className="button button-ghost" type="button" onClick={() => setEditingId(null)} disabled={saving}>
                        Отмена
                      </button>
                    </>
                  ) : (
                    <>
                      <button className="button button-ghost" type="button" onClick={() => startEditing(genre)} disabled={saving}>
                        Переименовать
                      </button>
                      <button className="button genre-delete-button" type="button" onClick={() => void removeGenre(genre)} disabled={saving}>
                        Удалить
                      </button>
                    </>
                  )}
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
    </main>
  );
}

function sortGenres(genres: Genre[]): Genre[] {
  return [...genres].sort((left, right) => left.name.localeCompare(right.name, "ru"));
}

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}
