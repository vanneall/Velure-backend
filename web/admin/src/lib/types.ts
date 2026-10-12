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
  content_type: string;
  size_bytes: number;
  duration_seconds: number | null;
  status: VideoStatus;
  watch_later: boolean;
  watch_progress_seconds: number | null;
  watch_completed: boolean;
  watch_updated_at: string | null;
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
  duration_seconds: number | null;
  preview_url: string | null;
  size_bytes: number;
  watch_later: boolean;
  watch_progress_seconds: number | null;
  watch_completed: boolean;
  watch_updated_at: string | null;
}

export interface VideoListResponse {
  items: VideoListItem[];
}

export interface Genre {
  id: string;
  name: string;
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
