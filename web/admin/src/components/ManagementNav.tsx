import type { AppPage } from "./Header";

const links: { page: AppPage; label: string }[] = [
  { page: "manage", label: "Обзор" },
  { page: "manage-videos", label: "Фильмы" },
  { page: "upload", label: "Добавить фильм" },
  { page: "manage-genres", label: "Жанры" },
  { page: "manage-actors", label: "Актёры" },
];

export function ManagementNav({ activePage, onNavigate }: { activePage: AppPage; onNavigate: (page: AppPage) => void }) {
  return (
    <nav className="management-nav" aria-label="Управление медиатекой">
      {links.map(({ page, label }) => (
        <a key={page} href={`#/${page}`} className={activePage === page ? "active" : ""} onClick={(event) => { event.preventDefault(); onNavigate(page); }}>{label}</a>
      ))}
    </nav>
  );
}
