import { useEffect, useState } from "react";
import { getGenres } from "../lib/api";
import type { Genre, VideoMetadataInput } from "../lib/types";
import { generateVideoMetadata } from "../lib/videoMetadata";
import { CalendarDays, ChevronLeft, ChevronRight } from "lucide-react";

interface VideoMetadataFormProps {
  value: VideoMetadataInput;
  onChange: (value: VideoMetadataInput) => void;
  disabled?: boolean;
  showMediaFields?: boolean;
}

export function VideoMetadataForm({ value, onChange, disabled = false, showMediaFields = true }: VideoMetadataFormProps) {
  const [availableGenres, setAvailableGenres] = useState<Genre[]>([]);
  const [genresLoading, setGenresLoading] = useState(true);
  const [yearText, setYearText] = useState(String(value.releaseYear));
  const [ageRatingText, setAgeRatingText] = useState(String(value.ageRating));
  const [yearPickerOpen, setYearPickerOpen] = useState(false);
  const [yearRangeStart, setYearRangeStart] = useState(Math.floor(value.releaseYear / 12) * 12);

  useEffect(() => { setYearText(String(value.releaseYear)); }, [value.releaseYear]);
  useEffect(() => { setAgeRatingText(String(value.ageRating)); }, [value.ageRating]);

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
          <span className="panel-label">{showMediaFields ? "Карточка видео" : "01 / Данные фильма"}</span>
          <h2>Метаданные</h2>
        </div>
        <button
          type="button"
          className="button button-ghost metadata-generate"
          onClick={() => onChange({
            ...generateVideoMetadata(availableGenres.map((genre) => genre.name)),
            filmCoverUrl: value.filmCoverUrl,
            teaserVideoId: value.teaserVideoId,
            teaserYoutubeUrl: value.teaserYoutubeUrl,
          })}
          disabled={disabled}
        >
          Сгенерировать данные
        </button>
      </div>

      <div className="metadata-form-grid">
        {showMediaFields && <label className="metadata-title-field">
          <span>Вертикальная обложка (HTTPS URL)</span>
          <input
            type="url"
            value={value.filmCoverUrl ?? ""}
            onChange={(event) => change({ filmCoverUrl: event.target.value })}
            placeholder="https://example.com/cover.jpg"
            disabled={disabled}
          />
        </label>}
        <label className="metadata-title-field">
          <span>Название</span>
          <input
            value={value.title}
            onChange={(event) => change({ title: event.target.value })}
            maxLength={255}
            disabled={disabled}
          />
        </label>
        <div className="metadata-year-field">
          <label htmlFor="video-release-year">Год выпуска</label>
          <div className="metadata-year-input">
            <input id="video-release-year" type="text" inputMode="numeric" pattern="[0-9]{4}"
              value={yearText} maxLength={4} disabled={disabled}
              onChange={(event) => {
                const next = event.target.value;
                if (!/^\d{0,4}$/.test(next)) return;
                setYearText(next);
                const year = Number(next);
                if (next.length === 4 && year >= 1888 && year <= 2100) change({ releaseYear: year });
              }}
              onBlur={() => { if (Number(yearText) < 1888 || Number(yearText) > 2100) setYearText(String(value.releaseYear)); }}
            />
            <button type="button" aria-label="Выбрать год" aria-expanded={yearPickerOpen}
              onClick={() => { setYearRangeStart(Math.floor(value.releaseYear / 12) * 12); setYearPickerOpen((open) => !open); }} disabled={disabled}>
              <CalendarDays aria-hidden="true" size={18} />
            </button>
          </div>
          {yearPickerOpen && <div className="metadata-year-picker" role="group" aria-label="Выбор года выпуска">
            <div className="metadata-year-picker-heading">
              <button type="button" aria-label="Предыдущие годы" disabled={yearRangeStart <= 1888} onClick={() => setYearRangeStart((year) => year - 12)}><ChevronLeft size={16} /></button>
              <strong>{yearRangeStart}–{yearRangeStart + 11}</strong>
              <button type="button" aria-label="Следующие годы" disabled={yearRangeStart + 12 > 2100} onClick={() => setYearRangeStart((year) => year + 12)}><ChevronRight size={16} /></button>
            </div>
            <div className="metadata-year-options">
              {Array.from({ length: 12 }, (_, index) => yearRangeStart + index).map((year) => (
                <button key={year} type="button" className={year === value.releaseYear ? "selected" : ""}
                  disabled={year < 1888 || year > 2100} onClick={() => { change({ releaseYear: year }); setYearText(String(year)); setYearPickerOpen(false); }}>
                  {year}
                </button>
              ))}
            </div>
          </div>}
        </div>
        <label>
          <span>Возрастной рейтинг</span>
          <input
            type="text"
            inputMode="numeric"
            pattern="[0-9]*"
            value={ageRatingText}
            onChange={(event) => {
              const next = event.target.value;
              if (!/^\d*$/.test(next)) return;
              setAgeRatingText(next);
              if (next) change({ ageRating: Number(next) });
            }}
            onBlur={() => { if (!ageRatingText) { setAgeRatingText("0"); change({ ageRating: 0 }); } }}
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
