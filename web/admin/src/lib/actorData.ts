import type { ActorInput } from "./types";

const people = [
  ["Александр Ветров", "Россия"], ["Мария Орлова", "Россия"],
  ["Элиас Морган", "Великобритания"], ["София Ривера", "Испания"],
  ["Леон Моро", "Франция"], ["Анна Новак", "Польша"],
] as const;

const biographies = [
  "Актёр театра и кино, известный вниманием к психологическим деталям роли. Начинал карьеру на независимой сцене и позднее получил признание благодаря драматическим работам.",
  "Актриса кино и телевидения. Работает в авторских и жанровых проектах, неоднократно участвовала в международных фестивальных программах.",
  "Актёр с театральным образованием, снимающийся в драмах, триллерах и приключенческих фильмах. Также занимается озвучиванием и продюсированием короткого метра.",
];

export function emptyActorInput(): ActorInput {
  return { fullName: "", birthYear: 1985, birthDate: "", country: "", biography: "", avatarUrl: "", videoIds: [] };
}

export function generateActorInput(videoIds: string[]): ActorInput {
  const [fullName, country] = pick(people);
  const birthYear = random(1950, 2002);
  return {
    fullName,
    country,
    birthYear,
    birthDate: `${birthYear}-${String(random(1, 12)).padStart(2, "0")}-${String(random(1, 28)).padStart(2, "0")}`,
    biography: pick(biographies),
    avatarUrl: `https://i.pravatar.cc/600?img=${random(1, 70)}`,
    videoIds: [...videoIds].sort(() => Math.random() - 0.5).slice(0, Math.min(videoIds.length, random(1, 3))),
  };
}

function pick<T>(items: readonly T[]): T { return items[Math.floor(Math.random() * items.length)]; }
function random(min: number, max: number): number { return Math.floor(Math.random() * (max - min + 1)) + min; }
