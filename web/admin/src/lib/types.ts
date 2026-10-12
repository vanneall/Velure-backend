export type VideoStatus = "UPLOADING" | "READY" | "FAILED";

export interface VideoMetadata {
  id: string;
  original_name: string;
  content_type: string;
  size_bytes: number;
  status: VideoStatus;
  created_at: string;
  updated_at: string;
}

export interface VideoListItem {
  id: string;
  name: string;
  duration_seconds: number | null;
  preview_url: string | null;
  size_bytes: number;
}

export interface VideoListResponse {
  items: VideoListItem[];
}

export interface TokenResponse {
  access_token: string;
  refresh_token: string;
}

export interface UserProfile {
  email: string;
  firstName?: string;
  lastName?: string;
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
