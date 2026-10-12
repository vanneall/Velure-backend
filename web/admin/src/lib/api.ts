import type {
  UploadCallbacks,
  UploadResult,
  VideoMetadata,
} from "./types";

interface CreateUploadResponse {
  video_id: string;
  status: "UPLOADING";
  part_size_bytes: number;
}

interface UploadPartUrlResponse {
  upload_url: string;
  expires_at: string;
}

interface PlaybackUrlResponse {
  playback_url: string;
  expires_at: string;
}

interface ApiErrorResponse {
  description?: string;
}

interface UploadedPart {
  part_number: number;
  etag: string;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "";
const MAX_PARALLEL_UPLOADS = 3;

export async function uploadVideo(
  file: File,
  token: string,
  callbacks: UploadCallbacks,
): Promise<UploadResult> {
  callbacks.onStage("Создаём multipart-загрузку");

  const upload = await apiRequest<CreateUploadResponse>(
    "/api/v1/videos/uploads",
    token,
    {
      method: "POST",
      body: JSON.stringify({
        original_name: file.name,
        content_type: file.type,
        size_bytes: file.size,
      }),
    },
  );

  const partCount = Math.ceil(file.size / upload.part_size_bytes);
  const uploadedBytes = new Map<number, number>();
  let nextPartNumber = 1;
  const completedParts: UploadedPart[] = [];

  callbacks.onStage(
    `Загружаем ${partCount} ${pluralizeParts(partCount)} напрямую в MinIO`,
  );

  async function worker(): Promise<void> {
    while (nextPartNumber <= partCount) {
      const partNumber = nextPartNumber++;
      const start = (partNumber - 1) * upload.part_size_bytes;
      const end = Math.min(start + upload.part_size_bytes, file.size);
      const part = file.slice(start, end);
      const presigned = await apiRequest<UploadPartUrlResponse>(
        `/api/v1/videos/${upload.video_id}/uploads/parts/${partNumber}`,
        token,
        { method: "POST" },
      );
      const etag = await uploadPart(presigned.upload_url, part, (loaded) => {
        uploadedBytes.set(partNumber, loaded);
        const totalUploaded = [...uploadedBytes.values()].reduce(
          (total, current) => total + current,
          0,
        );
        callbacks.onProgress(Math.min(100, (totalUploaded / file.size) * 100));
      });

      completedParts.push({ part_number: partNumber, etag });
    }
  }

  await Promise.all(
    Array.from(
      { length: Math.min(MAX_PARALLEL_UPLOADS, partCount) },
      () => worker(),
    ),
  );

  callbacks.onStage("Собираем загруженные части");

  const video = await apiRequest<VideoMetadata>(
    `/api/v1/videos/${upload.video_id}/uploads/complete`,
    token,
    {
      method: "POST",
      body: JSON.stringify({
        parts: completedParts.sort(
          (left, right) => left.part_number - right.part_number,
        ),
      }),
    },
  );

  callbacks.onProgress(100);
  callbacks.onStage("Видео готово к просмотру");
  return { video };
}

export function getVideo(
  videoId: string,
  token: string,
): Promise<VideoMetadata> {
  return apiRequest<VideoMetadata>(`/api/v1/videos/${videoId}`, token);
}

export function getPlaybackUrl(
  videoId: string,
  token: string,
): Promise<PlaybackUrlResponse> {
  return apiRequest<PlaybackUrlResponse>(
    `/api/v1/videos/${videoId}/playback`,
    token,
  );
}

async function apiRequest<T>(
  path: string,
  token: string,
  init: RequestInit = {},
): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...(token.trim()
        ? { "X-User-Authorization": normalizeBearerToken(token) }
        : {}),
      ...init.headers,
    },
  });

  if (!response.ok) {
    const error = await response
      .json()
      .catch(() => ({ description: `HTTP ${response.status}` })) as ApiErrorResponse;
    throw new Error(error.description ?? `HTTP ${response.status}`);
  }

  return response.json() as Promise<T>;
}

function uploadPart(
  url: string,
  part: Blob,
  onProgress: (loaded: number) => void,
): Promise<string> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("PUT", url);
    request.upload.addEventListener("progress", (event) => {
      if (event.lengthComputable) {
        onProgress(event.loaded);
      }
    });
    request.addEventListener("load", () => {
      if (request.status < 200 || request.status >= 300) {
        reject(new Error(`MinIO вернул HTTP ${request.status}`));
        return;
      }

      const etag = request.getResponseHeader("ETag");
      if (!etag) {
        reject(new Error("MinIO не вернул ETag загруженной части"));
        return;
      }

      onProgress(part.size);
      resolve(etag);
    });
    request.addEventListener("error", () => {
      reject(new Error("Не удалось загрузить часть видео в MinIO"));
    });
    request.send(part);
  });
}

function normalizeBearerToken(token: string): string {
  const trimmedToken = token.trim();
  return trimmedToken.startsWith("Bearer ")
    ? trimmedToken
    : `Bearer ${trimmedToken}`;
}

function pluralizeParts(count: number): string {
  const lastTwoDigits = count % 100;
  const lastDigit = count % 10;

  if (lastTwoDigits >= 11 && lastTwoDigits <= 19) {
    return "частей";
  }

  if (lastDigit === 1) {
    return "часть";
  }

  if (lastDigit >= 2 && lastDigit <= 4) {
    return "части";
  }

  return "частей";
}
