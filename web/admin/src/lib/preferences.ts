export type ThemeMode = "system" | "light" | "dark";
export type CardSize = "comfortable" | "large";
export type Density = "comfortable" | "compact";

export interface Preferences {
  theme: ThemeMode;
  cardSize: CardSize;
  density: Density;
  rounded: boolean;
  animations: boolean;
  showContinue: boolean;
  showNewest: boolean;
  showGenres: boolean;
  seekSeconds: 5 | 10 | 30;
  confirmDelete: boolean;
}

const KEY = "velure-preferences";
const LEGACY_THEME_KEY = "velure-theme";

export const defaultPreferences: Preferences = {
  theme: "system",
  cardSize: "comfortable",
  density: "comfortable",
  rounded: true,
  animations: true,
  showContinue: true,
  showNewest: true,
  showGenres: true,
  seekSeconds: 10,
  confirmDelete: true,
};

export function loadPreferences(): Preferences {
  try {
    const raw = localStorage.getItem(KEY);
    const value = raw ? JSON.parse(raw) as Partial<Preferences> : {};
    const legacyTheme = localStorage.getItem(LEGACY_THEME_KEY);
    const theme = value.theme ?? legacyTheme;
    return {
      theme: theme === "dark" || theme === "light" ? theme : "system",
      cardSize: value.cardSize === "large" ? "large" : "comfortable",
      density: value.density === "compact" ? "compact" : "comfortable",
      rounded: value.rounded !== false,
      animations: value.animations !== false,
      showContinue: value.showContinue !== false,
      showNewest: value.showNewest !== false,
      showGenres: value.showGenres !== false,
      seekSeconds: value.seekSeconds === 5 || value.seekSeconds === 30 ? value.seekSeconds : 10,
      confirmDelete: value.confirmDelete !== false,
    };
  } catch {
    return { ...defaultPreferences };
  }
}

export function savePreferences(preferences: Preferences): void {
  localStorage.setItem(KEY, JSON.stringify(preferences));
}
