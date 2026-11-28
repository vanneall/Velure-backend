import type { ActorInput } from "./types";

const birthPlaces = [
  ["Россия", "Москва"], ["Россия", "Санкт-Петербург"],
  ["Великобритания", "Лондон"], ["Испания", "Мадрид"],
  ["Франция", "Париж"], ["Польша", "Варшава"],
] as const;

const biographies = [
  "Актёр театра и кино, известный вниманием к психологическим деталям роли. Начинал карьеру на независимой сцене и позднее получил признание благодаря драматическим работам.",
  "Актриса кино и телевидения. Работает в авторских и жанровых проектах, неоднократно участвовала в международных фестивальных программах.",
  "Актёр с театральным образованием, снимающийся в драмах, триллерах и приключенческих фильмах. Также занимается озвучиванием и продюсированием короткого метра.",
];

export function emptyActorInput(): ActorInput {
  return {
    fullName: "", birthDate: "", birthCountry: "", birthCity: "", biography: "",
    avatarUrl: "", startedYear: null, endedYear: null, videoIds: [],
  };
}

export function generateActorInput(videoIds: string[]): ActorInput {
  const [birthCountry, birthCity] = pick(birthPlaces);
  const birthYear = random(1950, 2002);
  return {
    fullName: "",
    birthCountry,
    birthCity,
    birthDate: `${birthYear}-${String(random(1, 12)).padStart(2, "0")}-${String(random(1, 28)).padStart(2, "0")}`,
    biography: pick(biographies),
    avatarUrl: `https://i.pravatar.cc/600?img=${random(1, 70)}`,
    startedYear: random(1990, 2020),
    endedYear: random(2020, 2026),
    videoIds,
  };
}

function pick<T>(items: readonly T[]): T { return items[Math.floor(Math.random() * items.length)]; }
function random(min: number, max: number): number { return Math.floor(Math.random() * (max - min + 1)) + min; }
