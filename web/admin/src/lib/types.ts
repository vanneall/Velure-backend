export type VideoStatus = "UPLOADING" | "PROCESSING" | "READY" | "FAILED";
export type ProfileImageKind = "avatar" | "wallpaper";

export interface SearchItem {
  id: string;
  type: "film" | "actor";
  text: string;
  preview_url: string | null;
  film_cover_url?: string | null;
  avatar_url: string | null;
}

export interface VideoMetadata {
  id: string;
  original_name: string;
  title: string;
  description: string;
  release_year: number;
  age_rating: number;
  genres: string[];
  tags: string[];
  actors?: VideoActor[];
  content_type: string;
  size_bytes: number;
  duration_seconds: number | null;
  film_cover_url?: string | null;
  teaser_video_id?: string | null;
  teaser_youtube_url?: string | null;
  purpose?: "FILM" | "TEASER";
  status: VideoStatus;
  watch_later: boolean;
  watch_progress_seconds: number | null;
  watch_completed: boolean;
  watch_updated_at: string | null;
  average_rating: number | null;
  ratings_count: number;
  user_rating: number | null;
  user_review_comment: string | null;
  created_at: string;
  updated_at: string;
}

export interface VideoListItem {
  id: string;
  name: string;
  description: string;
  release_year: number;
  age_rating: number;
  genres: string[];
  tags: string[];
  actors?: VideoActor[];
  duration_seconds: number | null;
  preview_url: string | null;
  film_cover_url?: string | null;
  size_bytes: number;
  watch_later: boolean;
  watch_progress_seconds: number | null;
  watch_completed: boolean;
  watch_updated_at: string | null;
  average_rating?: number | null;
  ratings_count?: number;
  user_rating?: number | null;
  user_review_comment?: string | null;
  created_at?: string;
}

export interface VideoActor {
  id: string;
  full_name: string;
  avatar_url: string | null;
}

export interface ActorFilm {
  id: string;
  title: string;
  rating: number | null;
  release_year: number;
  preview_url: string | null;
  film_cover_url?: string | null;
}

export interface ActorVideoListResponse {
  items: ActorFilm[];
}

export interface ActorListItem {
  id: string;
  name: string;
  avatar_url: string | null;
}

export interface ActorBirthInfo {
  date: string | null;
  year: number | null;
  age: number | null;
  country: string | null;
  city: string | null;
}

export interface ActorFilmography {
  films_count: number;
  started_year: number | null;
  ended_year: number | null;
}

export interface Actor extends ActorListItem {
  full_name: string;
  birth_info: ActorBirthInfo;
  biography: string;
  filmography: ActorFilmography;
  created_at: string;
  updated_at: string;
}

export interface ActorInput {
  fullName: string;
  birthDate: string;
  birthCountry: string;
  birthCity: string;
  biography: string;
  avatarUrl: string;
  startedYear: number | null;
  endedYear: number | null;
  videoIds: string[];
}

export interface VideoListResponse {
  items: VideoListItem[];
}

export interface VideoReview {
  id: string;
  video_id: string;
  user_id: string;
  author_name?: string | null;
  rating: number;
  comment: string | null;
  created_at: string;
  updated_at: string;
}

export interface VideoReviewListResponse {
  items: VideoReview[];
}

export interface UserProfileReview {
  review_id: string;
  video_id: string;
  title: string;
  preview_url: string | null;
  film_cover_url?: string | null;
  release_year: number;
  user_rating: number;
  comment: string | null;
}

export interface UserProfileReviewsResponse {
  items: UserProfileReview[];
}

export interface UserRatingDistributionItem {
  rating: number;
  count: number;
}

export interface UserRatingStatistics {
  average_rating: number;
  ratings_count: number;
  completed_videos_count: number;
  watched_seconds: number;
  distribution: UserRatingDistributionItem[];
}

export interface UserRatingItem {
  review_id: string;
  user_rating: number;
  rated_at: string;
  comment: string | null;
  video: {
    id: string;
    title: string;
    preview_url: string | null;
    film_cover_url?: string | null;
    release_year: number;
  };
}

export interface UserRatingsResponse {
  items: UserRatingItem[];
}

export interface Genre {
  id: string;
  name: string;
  video_ids?: string[];
}

export interface GenreListResponse {
  items: Genre[];
}

export interface TokenResponse {
  access_token: string;
  refresh_token: string;
}

export interface UserProfile {
  id?: string;
  email: string;
  firstName?: string;
  lastName?: string;
  avatarUrl?: string | null;
  wallpaperUrl?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface AuthSession {
  accessToken: string;
  refreshToken: string;
  profile: UserProfile;
}

export interface UploadResult {
  video: VideoMetadata;
}

export interface UploadCallbacks {
  onProgress: (progress: number) => void;
  onStage: (stage: string) => void;
}

export interface VideoMetadataInput {
  title: string;
  description: string;
  releaseYear: number;
  ageRating: number;
  genres: string[];
  tags: string[];
  filmCoverUrl?: string;
  teaserVideoId?: string;
  teaserYoutubeUrl?: string;
}

export interface TeaserListItem {
  film_id: string;
  title: string;
  description?: string;
  source_type: "S3" | "YOUTUBE";
  teaser_video_id?: string | null;
  youtube_video_id?: string | null;
}
