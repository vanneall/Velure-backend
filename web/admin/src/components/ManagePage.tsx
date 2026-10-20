import type { AppPage } from "./Header";

interface ManagePageProps {
  onNavigate: (page: AppPage) => void;
}

const sections: { page: AppPage; icon: string; title: string; description: string; action: string }[] = [
  { page: "upload", icon: "↑", title: "Загрузить фильм", description: "Добавьте файл и заполните карточку фильма.", action: "К загрузке" },
  { page: "manage-videos", icon: "▣", title: "Видеотека", description: "Найдите фильм, измените данные или удалите его.", action: "Управлять видео" },
  { page: "manage-genres", icon: "◇", title: "Жанры", description: "Добавляйте, переименовывайте и удаляйте жанры.", action: "Управлять жанрами" },
  { page: "manage-actors", icon: "◉", title: "Актёры", description: "Создавайте карточки и связывайте актёров с фильмами.", action: "Управлять актёрами" },
];

export function ManagePage({ onNavigate }: ManagePageProps) {
  return (
    <main className="page-shell manage-page">
      <header className="ui-page-heading">
        <span className="eyebrow">Рабочее пространство</span>
        <h1>Управление</h1>
        <p>Все инструменты для наполнения медиатеки в одном месте.</p>
      </header>
      <div className="manage-grid">
        {sections.map((section) => (
          <button className="manage-tile" type="button" key={section.page} onClick={() => onNavigate(section.page)}>
            <span className="manage-tile-icon" aria-hidden="true">{section.icon}</span>
            <span className="manage-tile-copy"><strong>{section.title}</strong><small>{section.description}</small></span>
            <span className="manage-tile-link">{section.action} <span aria-hidden="true">→</span></span>
          </button>
        ))}
      </div>
    </main>
  );
}
