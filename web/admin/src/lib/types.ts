export type VideoStatus = "UPLOADING" | "PROCESSING" | "READY" | "FAILED";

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
  release_year: number;
  preview_url: string | null;
  genres: string[];
}

export interface ActorListItem {
  id: string;
  full_name: string;
  birth_year: number;
  birth_date?: string | null;
  country: string;
  biography: string;
  avatar_url: string | null;
  films_count: number;
}

export interface Actor extends Omit<ActorListItem, "films_count"> {
  films: ActorFilm[];
  created_at: string;
  updated_at: string;
}

export interface ActorInput {
  fullName: string;
  birthYear: number;
  birthDate: string;
  country: string;
  biography: string;
  avatarUrl: string;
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
}
