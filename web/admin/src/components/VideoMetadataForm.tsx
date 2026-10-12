import { useEffect, useState } from "react";
import { getGenres } from "../lib/api";
import type { Genre, VideoMetadataInput } from "../lib/types";
import { generateVideoMetadata } from "../lib/videoMetadata";

interface VideoMetadataFormProps {
  value: VideoMetadataInput;
  onChange: (value: VideoMetadataInput) => void;
  disabled?: boolean;
}

export function VideoMetadataForm({ value, onChange, disabled = false }: VideoMetadataFormProps) {
  const [availableGenres, setAvailableGenres] = useState<Genre[]>([]);
  const [genresLoading, setGenresLoading] = useState(true);

  useEffect(() => {
    let active = true;
    getGenres()
      .then((response) => {
        if (active) setAvailableGenres(response.items);
      })
      .catch(() => {
        if (active) setAvailableGenres([]);
      })
      .finally(() => {
        if (active) setGenresLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  function change(patch: Partial<VideoMetadataInput>) {
    onChange({ ...value, ...patch });
  }

  function toggleGenre(name: string) {
    const selected = value.genres.includes(name);
    change({
      genres: selected
        ? value.genres.filter((genre) => genre !== name)
        : [...value.genres, name],
    });
  }

  return (
    <div className="video-metadata-form">
      <div className="metadata-form-heading">
        <div>
          <span className="panel-label">Карточка видео</span>
          <h2>Метаданные</h2>
        </div>
        <button
          type="button"
          className="button button-ghost metadata-generate"
          onClick={() => onChange(generateVideoMetadata(availableGenres.map((genre) => genre.name)))}
          disabled={disabled}
        >
          Сгенерировать данные
        </button>
      </div>

      <div className="metadata-form-grid">
        <label className="metadata-title-field">
          <span>Название</span>
          <input
            value={value.title}
            onChange={(event) => change({ title: event.target.value })}
            maxLength={255}
            disabled={disabled}
          />
        </label>
        <label>
          <span>Год выпуска</span>
          <input
            type="number"
            min="1888"
            max="2100"
            value={value.releaseYear}
            onChange={(event) => change({ releaseYear: Number(event.target.value) })}
            disabled={disabled}
          />
        </label>
        <label>
          <span>Возрастной рейтинг</span>
          <input
            type="number"
            min="0"
            value={value.ageRating}
            onChange={(event) => change({ ageRating: Math.max(0, Number(event.target.value)) })}
            disabled={disabled}
          />
        </label>
        <label className="metadata-description-field">
          <span>Описание</span>
          <textarea
            value={value.description}
            onChange={(event) => change({ description: event.target.value })}
            maxLength={5000}
            rows={4}
            disabled={disabled}
          />
        </label>
        <fieldset className="metadata-genres-field" disabled={disabled || genresLoading}>
          <legend>Жанры</legend>
          {availableGenres.length > 0 ? (
            <div className="genre-picker">
              {availableGenres.map((genre) => (
                <label key={genre.id} className={value.genres.includes(genre.name) ? "selected" : ""}>
                  <input
                    type="checkbox"
                    checked={value.genres.includes(genre.name)}
                    onChange={() => toggleGenre(genre.name)}
                  />
                  <span>{genre.name}</span>
                </label>
              ))}
            </div>
          ) : (
            <p className="genre-picker-empty">
              {genresLoading ? "Загружаем жанры…" : "Сначала добавьте жанры в разделе «Жанры»."}
            </p>
          )}
        </fieldset>
        <label>
          <span>Теги через запятую</span>
          <input
            value={value.tags.join(", ")}
            onChange={(event) => change({ tags: splitLabels(event.target.value) })}
            disabled={disabled}
          />
        </label>
      </div>
    </div>
  );
}

function splitLabels(value: string): string[] {
  return value.split(",").map((item) => item.trimStart());
}
