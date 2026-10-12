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

export interface UploadResult {
  video: VideoMetadata;
}

export interface UploadCallbacks {
  onProgress: (progress: number) => void;
  onStage: (stage: string) => void;
}
