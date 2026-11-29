import type { VideoMetadata, VideoMetadataInput } from "./types";

const concepts = [
  {
    adjectives: ["Северный", "Последний", "Тихий", "Дальний"],
    subjects: ["горизонт", "маршрут", "маяк", "ледник"],
    tags: ["экспедиция", "природа", "открытия"],
    description: "Документальная история о людях, которые отправляются в труднодоступные места и заново открывают знакомый мир.",
  },
  {
    adjectives: ["Ночной", "Неоновый", "Параллельный", "Бесконечный"],
    subjects: ["город", "сигнал", "контур", "переход"],
    tags: ["будущее", "технологии", "тайна"],
    description: "Атмосферная история о неожиданном сигнале, который меняет жизнь большого города и его жителей.",
  },
  {
    adjectives: ["Тёплый", "Случайный", "Солнечный", "Незабытый"],
    subjects: ["август", "разговор", "двор", "билет"],
    tags: ["отношения", "лето", "выбор"],
    description: "Камерная история о встрече, после которой героям приходится пересмотреть прошлое и сделать важный выбор.",
  },
  {
    adjectives: ["Большой", "Весёлый", "Секретный", "Невероятный"],
    subjects: ["план", "выходной", "сосед", "чемодан"],
    tags: ["дружба", "приключение", "семья"],
    description: "Лёгкое приключение о компании друзей, чей простой план превращается в череду забавных неожиданностей.",
  },
];

export function emptyVideoMetadata(title = ""): VideoMetadataInput {
  return {
    title,
    description: "",
    releaseYear: new Date().getFullYear(),
    ageRating: 0,
    genres: [],
    tags: [],
    filmCoverUrl: "",
    teaserVideoId: "",
    teaserYoutubeUrl: "",
  };
}

export function generateVideoMetadata(availableGenres: string[] = []): VideoMetadataInput {
  const concept = pick(concepts);
  return {
    title: `${pick(concept.adjectives)} ${pick(concept.subjects)}`,
    description: concept.description,
    releaseYear: randomInteger(1990, new Date().getFullYear()),
    ageRating: pick([0, 6, 12, 16, 18]),
    genres: pickGenres(availableGenres),
    tags: [...concept.tags, pick(["премьера", "авторское кино", "фестиваль", "новинка"])],
    filmCoverUrl: "",
    teaserVideoId: "",
    teaserYoutubeUrl: "",
  };
}

function pickGenres(genres: string[]): string[] {
  const shuffled = [...new Set(genres)].sort(() => Math.random() - 0.5);
  return shuffled.slice(0, Math.min(shuffled.length, randomInteger(1, 2)));
}

export function metadataFromVideo(video: VideoMetadata): VideoMetadataInput {
  return {
    title: video.title,
    description: video.description,
    releaseYear: video.release_year,
    ageRating: video.age_rating,
    genres: video.genres,
    tags: video.tags,
    filmCoverUrl: video.film_cover_url ?? "",
    teaserVideoId: video.teaser_video_id ?? "",
    teaserYoutubeUrl: video.teaser_youtube_url ?? "",
  };
}

function pick<T>(values: T[]): T {
  return values[Math.floor(Math.random() * values.length)];
}

function randomInteger(minimum: number, maximum: number): number {
  return Math.floor(Math.random() * (maximum - minimum + 1)) + minimum;
}
