import { defaultPreferences, type Preferences } from "../lib/preferences";
import { Clapperboard, MonitorCog, Play } from "lucide-react";

interface SettingsPageProps {
  value: Preferences;
  onChange: (patch: Partial<Preferences>) => void;
  onReset: () => void;
}

export function SettingsPage({ value, onChange, onReset }: SettingsPageProps) {
  return (
    <main className="page-shell settings-page">
      <header className="ui-page-heading">
        <span className="eyebrow">Под себя</span>
        <h1>Настройки</h1>
        <p>Оформление и поведение плеера сохраняются в этом браузере.</p>
      </header>

      <div className="settings-grid">
        <section className="settings-panel">
          <div className="settings-panel-heading"><span aria-hidden="true"><MonitorCog /></span><div><h2>Внешний вид</h2><p>Настройте настроение и плотность интерфейса.</p></div></div>
          <label className="settings-field">
            <span><strong>Тема</strong><small>Системная переключается вместе с устройством.</small></span>
            <select value={value.theme} onChange={(event) => onChange({ theme: event.target.value as Preferences["theme"] })}>
              <option value="system">Системная</option>
              <option value="light">Светлая</option>
              <option value="dark">Тёмная</option>
            </select>
          </label>
          <label className="settings-field">
            <span><strong>Размер карточек</strong><small>Для полок на главной и в жанрах.</small></span>
            <select value={value.cardSize} onChange={(event) => onChange({ cardSize: event.target.value as Preferences["cardSize"] })}>
              <option value="comfortable">Обычный</option>
              <option value="large">Крупный</option>
            </select>
          </label>
          <label className="settings-field">
            <span><strong>Плотность</strong><small>Размер промежутков между элементами.</small></span>
            <select value={value.density} onChange={(event) => onChange({ density: event.target.value as Preferences["density"] })}>
              <option value="comfortable">Просторно</option>
              <option value="compact">Компактно</option>
            </select>
          </label>
          <Toggle label="Мягкие скругления" description="Карточки, панели и поля ввода." checked={value.rounded} onChange={(rounded) => onChange({ rounded })} />
          <Toggle label="Анимации" description="Переходы, появление и реакция на наведение." checked={value.animations} onChange={(animations) => onChange({ animations })} />
        </section>

        <section className="settings-panel">
          <div className="settings-panel-heading"><span aria-hidden="true"><Clapperboard /></span><div><h2>Главная страница</h2><p>Выберите полки, которые хотите видеть.</p></div></div>
          <Toggle label="Продолжить просмотр" description="Фильмы, которые вы начали смотреть." checked={value.showContinue} onChange={(showContinue) => onChange({ showContinue })} />
          <Toggle label="Новинки" description="Недавно добавленные фильмы." checked={value.showNewest} onChange={(showNewest) => onChange({ showNewest })} />
          <Toggle label="Жанры" description="Подборки фильмов по жанрам." checked={value.showGenres} onChange={(showGenres) => onChange({ showGenres })} />
        </section>

        <section className="settings-panel">
          <div className="settings-panel-heading"><span aria-hidden="true"><Play /></span><div><h2>Просмотр</h2><p>Управление фильмом и действиями в каталоге.</p></div></div>
          <label className="settings-field">
            <span><strong>Шаг перемотки</strong><small>Кнопки плеера и стрелки на клавиатуре.</small></span>
            <select value={value.seekSeconds} onChange={(event) => onChange({ seekSeconds: Number(event.target.value) as Preferences["seekSeconds"] })}>
              <option value={5}>5 секунд</option>
              <option value={10}>10 секунд</option>
              <option value={30}>30 секунд</option>
            </select>
          </label>
          <Toggle label="Подтверждать удаление" description="Для видео, актёров и жанров в управлении." checked={value.confirmDelete} onChange={(confirmDelete) => onChange({ confirmDelete })} />
        </section>
      </div>

      <div className="settings-footer">
        <p>Изменения применяются сразу.</p>
        <button type="button" className="button button-ghost" onClick={onReset} disabled={JSON.stringify(value) === JSON.stringify(defaultPreferences)}>Сбросить настройки</button>
      </div>
    </main>
  );
}

function Toggle({ label, description, checked, onChange }: { label: string; description: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return (
    <label className="settings-field settings-toggle">
      <span><strong>{label}</strong><small>{description}</small></span>
      <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} />
    </label>
  );
}
