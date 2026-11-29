import { useEffect, useRef, useState, type ReactNode } from "react";
import { ChevronRight, CircleUserRound, Clock3, Inbox, Pencil, Star } from "lucide-react";
import {
  getUserRatingStatistics,
  getUserRatings,
  getWatchHistoryVideos,
  getWatchLaterVideos,
} from "../lib/api";
import type { UserProfile, UserRatingItem, UserRatingStatistics, VideoListItem } from "../lib/types";
import type { AppPage } from "./Header";
import { MovieTile } from "./HomePage";

interface ProfileActivity {
  recentlyViewed: VideoListItem[];
  watchLater: VideoListItem[];
  ratings: UserRatingItem[];
  statistics: UserRatingStatistics;
}

export function ProfileActivityPanel({
  userKey,
  profile,
  onNavigate,
  onWatchVideo,
  onEditProfile,
  onChangeWallpaper,
}: {
  userKey: string;
  profile: UserProfile;
  onNavigate: (page: AppPage) => void;
  onWatchVideo: (videoId: string) => void;
  onEditProfile: () => void;
  onChangeWallpaper: () => void;
}) {
  const [historyOffset, setHistoryOffset] = useState(0);
  const [historyHasMore, setHistoryHasMore] = useState(false);
  const [loadingMoreHistory, setLoadingMoreHistory] = useState(false);
  const loadingHistoryRef = useRef(false);
  const [activity, setActivity] = useState<ProfileActivity | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    setHistoryOffset(0);
    setHistoryHasMore(false);
    setLoading(true);
    setError("");
    void Promise.all([
      getWatchHistoryVideos(0, HISTORY_PAGE_SIZE),
      getWatchLaterVideos(0, 100),
      getUserRatingStatistics(),
      getUserRatings(0, 10),
    ]).then(([history, watchLater, statistics, ratings]) => {
      if (!active) return;
      setActivity({ recentlyViewed: history.items, watchLater: watchLater.items, statistics, ratings: ratings.items });
      setHistoryOffset(history.items.length);
      setHistoryHasMore(history.items.length === HISTORY_PAGE_SIZE);
    }).catch((loadError: unknown) => {
      if (active) setError(loadError instanceof Error ? loadError.message : "Не удалось загрузить активность профиля");
    }).finally(() => {
      if (active) setLoading(false);
    });

    return () => { active = false; };
  }, [userKey]);

  async function loadMoreHistory() {
    if (loadingHistoryRef.current || !historyHasMore) return;
    const nextOffset = historyOffset;
    loadingHistoryRef.current = true;
    setLoadingMoreHistory(true);
    try {
      const response = await getWatchHistoryVideos(nextOffset, HISTORY_PAGE_SIZE);
      setActivity((current) => current ? {
        ...current,
        recentlyViewed: [...current.recentlyViewed, ...response.items.filter(
          (video) => !current.recentlyViewed.some((loadedVideo) => loadedVideo.id === video.id),
        )],
      } : current);
      setHistoryOffset(nextOffset + response.items.length);
      setHistoryHasMore(response.items.length === HISTORY_PAGE_SIZE);
    } catch (loadError) {
      setError(loadError instanceof Error ? loadError.message : "Не удалось загрузить историю просмотров");
    } finally {
      loadingHistoryRef.current = false;
      setLoadingMoreHistory(false);
    }
  }

  const displayName = [profile.firstName, profile.lastName].filter(Boolean).join(" ") || "Пользователь";

  return (
    <section className="profile-activity" aria-busy={loading}>
      <div className="profile-cover" aria-label="Обои профиля">
        {profile.wallpaperUrl && <img src={profile.wallpaperUrl} alt="" />}
        <button className="profile-cover-edit" type="button" onClick={onChangeWallpaper}>Изменить фон</button>
        <div className="profile-cover-user">
          <div className="profile-overview-avatar">
            {profile.avatarUrl ? <img src={profile.avatarUrl} alt="" /> : <UserCircleIcon />}
          </div>
          <h1>{displayName}</h1>
        </div>
      </div>
      <section className="profile-overview" aria-label="Сводка профиля">
        <div className="profile-overview-counts">
          <SummaryCount
            count={activity?.statistics.completed_videos_count}
            label={{ one: "просмотренный фильм", few: "просмотренных фильма", many: "просмотренных фильмов" }}
          />
          <SummaryCount
            count={activity?.statistics.ratings_count}
            label={{ one: "оценка", few: "оценки", many: "оценок" }}
          />
          <SummaryCount
            count={activity?.watchLater.length}
            displayCount={activity?.watchLater.length === 100 ? "100+" : undefined}
            label={{ one: "фильм в списке", few: "фильма в списке", many: "фильмов в списке" }}
          />
        </div>
        <button className="profile-overview-edit" type="button" onClick={onEditProfile} aria-label="Редактировать профиль" title="Редактировать профиль">
          <EditProfileIcon />
        </button>
      </section>
      {error && <div className="alert error">{error}</div>}
      {loading && <div className="profile-activity-loading">Загружаем вашу активность…</div>}
      {activity && !loading && (
        <div className="profile-dashboard">
          <div className="profile-dashboard-column profile-dashboard-statistics">
            <section className="profile-dashboard-section">
              <SectionHeading title="Статистика" />
              <section className="profile-statistics" aria-label="Статистика просмотров и оценок">
                <article className="profile-stat-card profile-stat-average">
                  <span>Средняя оценка</span>
                  <strong>{formatAverageRating(activity.statistics.average_rating)}<small> / 10</small></strong>
                  <small>{activity.statistics.ratings_count} {pluralize(activity.statistics.ratings_count, "оценка", "оценки", "оценок")}</small>
                </article>
                <article className="profile-stat-card">
                  <span>Просмотрено полностью</span>
                  <strong>{activity.statistics.completed_videos_count}</strong>
                  <small>{pluralize(activity.statistics.completed_videos_count, "фильм", "фильма", "фильмов")}</small>
                </article>
                <article className="profile-stat-card">
                  <span>Время просмотра</span>
                  <strong><WatchTime seconds={activity.statistics.watched_seconds} /></strong>
                  <small>по сохранённому прогрессу</small>
                </article>
              </section>
            </section>
            <section className="profile-dashboard-section profile-rating-chart-section">
              <SectionHeading title="Динамика оценок" />
              <RatingChart ratings={activity.ratings} />
            </section>
          </div>
          <div className="profile-dashboard-column profile-dashboard-activity">
            <ProfileMovieShelf
              title="Недавно просмотренные"
              items={activity.recentlyViewed}
              onWatchVideo={onWatchVideo}
              emptyText="Запустите фильм, и он появится здесь"
              icon={<Clock3 />}
              onLoadMore={historyHasMore ? loadMoreHistory : undefined}
              loadingMore={loadingMoreHistory}
            />
            <ProfileMovieShelf
              title="Смотреть позже"
              items={activity.watchLater.slice(0, 6)}
              onWatchVideo={onWatchVideo}
              emptyText="Добавляйте фильмы, чтобы вернуться к ним позже"
              icon={<Inbox />}
              onShowAll={() => onNavigate("watch-later")}
            />
            <RatingCarousel ratings={activity.ratings} onWatchVideo={onWatchVideo} />
          </div>
        </div>
      )}
    </section>
  );
}

function SummaryCount({
  label,
  count,
  displayCount,
}: {
  label: PluralForms;
  count?: number;
  displayCount?: string;
}) {
  const countText = count === undefined ? "—" : displayCount ?? String(count);
  const labelText = (count === undefined ? label.many : pluralForm(count, label)).replace(/^./u, (character) => character.toLocaleUpperCase("ru"));
  return <div className="profile-summary-count"><strong>{countText}</strong><small>{labelText}</small></div>;
}

function UserCircleIcon() {
  return <CircleUserRound aria-hidden="true" />;
}

function EditProfileIcon() {
  return <Pencil aria-hidden="true" />;
}

function ProfileMovieShelf({
  title,
  items,
  onWatchVideo,
  emptyText,
  icon,
  onShowAll,
  onLoadMore,
  loadingMore = false,
}: {
  title: string;
  items: VideoListItem[];
  onWatchVideo: (videoId: string) => void;
  emptyText: string;
  icon: ReactNode;
  onShowAll?: () => void;
  onLoadMore?: () => void;
  loadingMore?: boolean;
}) {
  const scrollerRef = useRef<HTMLDivElement>(null);
  const loadMoreTriggerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const scroller = scrollerRef.current;
    const trigger = loadMoreTriggerRef.current;
    if (!scroller || !trigger || !onLoadMore || loadingMore) return;

    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) onLoadMore();
    }, { root: scroller, rootMargin: "0px 240px 0px 0px" });
    observer.observe(trigger);
    return () => observer.disconnect();
  }, [items.length, loadingMore, onLoadMore]);

  return (
    <section className="profile-dashboard-section">
      <SectionHeading
        title={title}
        action={onShowAll ? "Показать всё" : undefined}
        onAction={onShowAll}
      />
      {items.length === 0
        ? <EmptyState icon={icon} text={emptyText} />
        : <div className="movie-row profile-movie-row" ref={scrollerRef}>
            {items.map((video) => <MovieTile key={video.id} video={video} onOpen={() => onWatchVideo(video.id)} />)}
            {onLoadMore && <div ref={loadMoreTriggerRef} className="profile-history-load-trigger" aria-live="polite">{loadingMore ? "Загружаем…" : ""}</div>}
          </div>}
    </section>
  );
}

function RatingCarousel({ ratings, onWatchVideo }: { ratings: UserRatingItem[]; onWatchVideo: (videoId: string) => void }) {
  return (
    <section className="profile-dashboard-section">
      <SectionHeading title="Последние оценки" action="Отзывы о фильмах" />
      {ratings.length === 0 ? <EmptyState icon={<Star />} text="Ваша история оценок появится здесь" /> : (
        <div className="profile-rating-carousel">
          {ratings.map((rating) => (
            <article className="profile-rating-card" key={rating.review_id}>
              <button type="button" className="profile-rating-card-poster" onClick={() => onWatchVideo(rating.video.id)} aria-label={'Открыть фильм «' + rating.video.title + '»'}>
                {rating.video.preview_url ? <img src={rating.video.preview_url} alt="" loading="lazy" /> : <span aria-hidden="true">V</span>}
              </button>
              <div className="profile-rating-card-info">
                <div className="profile-rating-card-topline"><strong>{rating.user_rating}/10</strong><time>{formatShortDate(rating.rated_at)}</time></div>
                <button type="button" className="profile-rating-card-title" onClick={() => onWatchVideo(rating.video.id)}>{rating.video.title}</button>
                <span className="profile-rating-stars" aria-hidden="true">{Array.from({ length: 5 }, (_, index) => <Star key={index} size={13} fill={index < rating.user_rating ? "currentColor" : "none"} />)}</span>
                {rating.comment && <p>{rating.comment}</p>}
              </div>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}

function EmptyState({ icon, text }: { icon: ReactNode; text: string }) {
  return (
    <div className="profile-empty-state">
      <div className="profile-empty-illustration" aria-hidden="true">{icon}</div>
      <small>{text}</small>
    </div>
  );
}

function SectionHeading({ title, action, onAction }: { title: string; action?: string; onAction?: () => void }) {
  return (
    <div className="profile-dashboard-section-heading">
      <h3>{title}</h3>
      {action && (onAction ? <button type="button" onClick={onAction}>{action}<ChevronRight aria-hidden="true" size={16} /></button> : <span>{action}</span>)}
    </div>
  );
}

function RatingChart({ ratings }: { ratings: UserRatingItem[] }) {
  if (ratings.length === 0) return <EmptyState icon={<Star />} text="Поставьте оценку фильму — здесь появится график" />;

  const chronological = [...ratings].reverse();
  const width = 640;
  const height = 210;
  const left = 42;
  const right = width - 18;
  const top = 22;
  const bottom = height - 36;
  const points = chronological.map((rating, index) => ({
    x: chronological.length === 1 ? (left + right) / 2 : left + index * (right - left) / (chronological.length - 1),
    y: bottom - ((rating.user_rating - 1) / 9) * (bottom - top),
    rating,
  }));

  return (
    <div className="profile-rating-chart-wrap">
      <svg className="profile-rating-chart" viewBox={'0 0 ' + width + ' ' + height} role="img" aria-label="График последних оценок фильмов от 1 до 10">
        {[1, 2, 3, 4, 5, 6, 7, 8, 9, 10].map((rating) => {
          const y = bottom - ((rating - 1) / 9) * (bottom - top);
          return <g key={rating}><line x1={left} y1={y} x2={right} y2={y} className="rating-chart-gridline" /><text x={left - 14} y={y + 4} className="rating-chart-axis-label">{rating}</text></g>;
        })}
        {points.length > 1 && <polyline points={points.map(({ x, y }) => x + "," + y).join(" ")} className="rating-chart-line" />}
        {points.map(({ x, y, rating }, index) => (
          <g key={rating.review_id}>
            <circle cx={x} cy={y} r="5" className="rating-chart-point" />
            {(index === 0 || index === points.length - 1 || points.length <= 5) && <text x={x} y={height - 10} textAnchor="middle" className="rating-chart-date">{formatShortDate(rating.rated_at)}</text>}
          </g>
        ))}
      </svg>
    </div>
  );
}

function formatShortDate(value: string): string {
  return new Intl.DateTimeFormat("ru", { day: "numeric", month: "short" }).format(new Date(value));
}

function WatchTime({ seconds }: { seconds: number }) {
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  if (hours === 0) return <>{minutes} <small className="profile-watch-time-unit">мин</small></>;
  if (minutes === 0) return <>{hours} ч</>;
  return <>{hours} ч {minutes} <small className="profile-watch-time-unit">мин</small></>;
}

function formatAverageRating(rating: number): string {
  return rating.toFixed(1).replace(/\.0$/, "");
}

interface PluralForms {
  one: string;
  few: string;
  many: string;
}

const russianPluralRules = new Intl.PluralRules("ru");

function pluralForm(count: number, forms: PluralForms): string {
  return forms[russianPluralRules.select(count) as keyof PluralForms] ?? forms.many;
}

function pluralize(count: number, one: string, few: string, many: string): string {
  return pluralForm(count, { one, few, many });
}

const HISTORY_PAGE_SIZE = 6;
