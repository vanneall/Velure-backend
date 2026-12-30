import {
  clearAuthSession,
  getAuthSession,
  saveAuthSession,
} from "./auth";
import type {
  AuthSession,
  ProfileImageKind,
  SearchItem,
  Actor,
  ActorInput,
  ActorListItem,
  ActorVideoListResponse,
  Genre,
  GenreListResponse,
  TokenResponse,
  UploadCallbacks,
  UploadResult,
  UserProfile,
  UserProfileReviewsResponse,
  UserRatingStatistics,
  UserRatingsResponse,
  VideoListResponse,
  VideoMetadata,
  VideoMetadataInput,
  TeaserListItem,
  VideoReview,
  VideoReviewListResponse,
} from "./types";

interface ActorListResponse { items: ActorListItem[] }

interface CreateUploadResponse {
  video_id: string;
  status: "UPLOADING";
  part_size_bytes: number;
}

interface UploadPartUrlResponse {
  upload_url: string;
  expires_at: string;
}

export interface PlaybackUrlResponse {
  playback_type: "HLS" | "MP4";
  playback_url: string | null;
  playlist: string | null;
  expires_at: string;
}

interface ApiErrorResponse {
  description?: string;
}

interface UploadedPart {
  part_number: number;
  etag: string;
}

export interface RegisterInput {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  passwordConfirmation: string;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "";
const MAX_PARALLEL_UPLOADS = 3;
let refreshPromise: Promise<AuthSession> | null = null;

export function login(email: string, password: string): Promise<TokenResponse> {
  return apiRequest<TokenResponse>(
    "/v1/api/auth/login",
    {
      method: "POST",
      body: JSON.stringify({ email, password }),
    },
    false,
  );
}

export function register(input: RegisterInput): Promise<TokenResponse> {
  return apiRequest<TokenResponse>(
    "/v1/api/auth/register",
    {
      method: "POST",
      body: JSON.stringify({
        first_name: input.firstName,
        last_name: input.lastName,
        email: input.email,
        password: input.password,
        password_confirmation: input.passwordConfirmation,
      }),
    },
    false,
  );
}

export async function logout(): Promise<void> {
  try {
    await apiRequest<void>("/v1/api/auth/logout", { method: "POST" });
  } finally {
    clearAuthSession();
  }
}

interface UserProfileResponse {
  id: string;
  first_name: string;
  last_name: string;
  email: string;
  avatar_url: string | null;
  wallpaper_url: string | null;
  created_at: string;
  updated_at: string;
}

export async function getProfile(): Promise<UserProfile> {
  return mapUserProfile(await apiRequest<UserProfileResponse>("/api/v1/profile"));
}

export async function updateProfile(profile: {
  firstName: string;
  lastName: string;
  email: string;
}): Promise<UserProfile> {
  const response = await apiRequest<UserProfileResponse>("/api/v1/profile", {
    method: "PUT",
    body: JSON.stringify({
      first_name: profile.firstName,
      last_name: profile.lastName,
      email: profile.email,
    }),
  });
  return mapUserProfile(response);
}

export async function setProfileImageUrl(kind: ProfileImageKind, url: string | null): Promise<UserProfile> {
  const response = url
    ? await apiRequest<UserProfileResponse>(`/api/v1/profile/${kind}/url`, {
        method: "PUT",
        body: JSON.stringify({ url }),
      })
    : await apiRequest<UserProfileResponse>(`/api/v1/profile/${kind}`, { method: "DELETE" });
  return mapUserProfile(response);
}

export async function uploadProfileImage(kind: ProfileImageKind, file: File): Promise<UserProfile> {
  const formData = new FormData();
  formData.append("file", file);
  const response = await apiRequest<UserProfileResponse>(`/api/v1/profile/${kind}`, {
    method: "PUT",
    body: formData,
  });
  return mapUserProfile(response);
}

export function getUserProfileReviews(limit = 5, offset = 0): Promise<UserProfileReviewsResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  return apiRequest<UserProfileReviewsResponse>(`/api/v1/profile/reviews?${parameters.toString()}`);
}

export function getUserRatingStatistics(): Promise<UserRatingStatistics> {
  return apiRequest<UserRatingStatistics>("/api/v1/profile/rating-statistics");
}

export function getUserRatings(limit = 10, offset = 0): Promise<UserRatingsResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  return apiRequest<UserRatingsResponse>(`/api/v1/profile/ratings?${parameters.toString()}`);
}

function mapUserProfile(profile: UserProfileResponse): UserProfile {
  return {
    id: profile.id,
    firstName: profile.first_name,
    lastName: profile.last_name,
    email: profile.email,
    avatarUrl: profile.avatar_url,
    wallpaperUrl: profile.wallpaper_url,
    createdAt: profile.created_at,
    updatedAt: profile.updated_at,
  };
}

export async function uploadVideo(
  file: File,
  metadata: VideoMetadataInput,
  callbacks: UploadCallbacks,
  purpose: "FILM" | "TEASER" = "FILM",
): Promise<UploadResult> {
  callbacks.onStage("Создаём multipart-загрузку");

  const upload = await apiRequest<CreateUploadResponse>(
    "/api/v1/videos/uploads",
    {
      method: "POST",
      body: JSON.stringify({
        original_name: file.name,
        content_type: file.type,
        size_bytes: file.size,
        title: metadata.title,
        description: metadata.description,
        release_year: metadata.releaseYear,
        age_rating: metadata.ageRating,
        genres: metadata.genres.filter(Boolean),
        tags: metadata.tags.filter(Boolean),
        film_cover_url: metadata.filmCoverUrl?.trim() || null,
        teaser_video_id: metadata.teaserVideoId?.trim() || null,
        teaser_youtube_url: metadata.teaserYoutubeUrl?.trim() || null,
        purpose,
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

  callbacks.onStage("Определяем метаданные видео");

  const video = await apiRequest<VideoMetadata>(
    `/api/v1/videos/${upload.video_id}/uploads/complete`,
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
  callbacks.onStage("Видео отправлено на HLS-обработку");
  return { video };
}

export function getVideos(
  limit: number,
  offset: number,
  query = "",
  genre = "",
  genres: string[] = [],
  ratings: number[] = [],
  minRating?: number,
  yearFrom?: number,
  yearTo?: number,
): Promise<VideoListResponse> {
  const parameters = new URLSearchParams({
    limit: String(limit),
    offset: String(offset),
  });
  if (query) parameters.set("query", query.toLowerCase());
  if (genre) parameters.set("genre", genre.toLowerCase());
  genres.forEach((name) => parameters.append("genres", name));
  ratings.forEach((rating) => parameters.append("ratings", String(rating)));
  if (minRating !== undefined) parameters.set("min_rating", String(minRating));
  if (yearFrom !== undefined) parameters.set("year_from", String(yearFrom));
  if (yearTo !== undefined) parameters.set("year_to", String(yearTo));

  return apiRequest<VideoListResponse>(
    `/api/v1/videos?${parameters.toString()}`,
  );
}

export function getNewestVideos(limit = 20, offset = 0): Promise<VideoListResponse> {
  const parameters = new URLSearchParams({
    limit: String(limit),
    offset: String(offset),
  });
  return apiRequest<VideoListResponse>(
    `/api/v1/videos/new?${parameters.toString()}`,
  );
}

export function getRecentTeasers(limit = 10, offset = 0): Promise<{ items: TeaserListItem[] }> {
  return apiRequest<{ items: TeaserListItem[] }>(`/api/v1/videos/teasers?limit=${limit}&offset=${offset}`);
}

export function getWatchLaterVideos(
  page: number,
  size: number,
  query = "",
  genre = "",
): Promise<VideoListResponse> {
  const parameters = videoListParameters(page, size, query, genre);
  return apiRequest<VideoListResponse>(
    `/api/v1/watch-later?${parameters.toString()}`,
  );
}

export function addToWatchLater(videoId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/watch-later/${videoId}`, { method: "PUT" });
}

export function removeFromWatchLater(videoId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/watch-later/${videoId}`, { method: "DELETE" });
}

export function clearWatchLater(): Promise<void> {
  return apiRequest<void>("/api/v1/watch-later", { method: "DELETE" });
}

export function getWatchHistoryVideos(
  offset: number,
  limit: number,
  query = "",
  genre = "",
): Promise<VideoListResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  if (query) parameters.set("query", query.toLowerCase());
  if (genre) parameters.set("genre", genre.toLowerCase());
  return apiRequest<VideoListResponse>(
    `/api/v1/watch-history?${parameters.toString()}`,
  );
}

export function getContinueWatchingVideos(offset = 0, limit = 20): Promise<VideoListResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  return apiRequest<VideoListResponse>(`/api/v1/watch-history/continue?${parameters.toString()}`);
}

interface WatchProgressResponse {
  video_id: string;
  position_seconds: number;
  completed: boolean;
  updated_at: string;
}

export function updateWatchProgress(
  videoId: string,
  positionSeconds: number,
  keepalive = false,
): Promise<WatchProgressResponse> {
  return apiRequest<WatchProgressResponse>(`/api/v1/watch-history/${videoId}`, {
    method: "PUT",
    keepalive,
    body: JSON.stringify({ position_seconds: Math.max(0, Math.floor(positionSeconds)) }),
  });
}

export function removeFromWatchHistory(videoId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/watch-history/${videoId}`, { method: "DELETE" });
}

export function clearWatchHistory(): Promise<void> {
  return apiRequest<void>("/api/v1/watch-history", { method: "DELETE" });
}

function videoListParameters(
  page: number,
  size: number,
  query: string,
  genre: string,
): URLSearchParams {
  const parameters = new URLSearchParams({ page: String(page), size: String(size) });
  if (query) parameters.set("query", query.toLowerCase());
  if (genre) parameters.set("genre", genre.toLowerCase());
  return parameters;
}

export function getGenres(): Promise<GenreListResponse> {
  return apiRequest<GenreListResponse>("/api/v1/genres", {}, false);
}

export function createGenre(name: string, videoIds: string[] = []): Promise<Genre> {
  return apiRequest<Genre>("/api/v1/genres", {
    method: "POST",
    body: JSON.stringify({ name, video_ids: videoIds }),
  });
}

export function updateGenre(id: string, name: string, videoIds?: string[]): Promise<Genre> {
  return apiRequest<Genre>(`/api/v1/genres/${id}`, {
    method: "PUT",
    body: JSON.stringify({ name, ...(videoIds ? { video_ids: videoIds } : {}) }),
  });
}

export function deleteGenre(id: string): Promise<void> {
  return apiRequest<void>(`/api/v1/genres/${id}`, { method: "DELETE" });
}

export function getVideo(videoId: string): Promise<VideoMetadata> {
  return apiRequest<VideoMetadata>(`/api/v1/videos/${videoId}`);
}

export function getActors(limit: number, offset: number, query = "", bornAfter = "", bornBefore = ""): Promise<ActorListResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  if (query.trim()) parameters.set("query", query.trim());
  if (bornAfter) parameters.set("born_after", bornAfter);
  if (bornBefore) parameters.set("born_before", bornBefore);
  return apiRequest<ActorListResponse>(`/api/v1/actors?${parameters.toString()}`);
}

export function getActor(actorId: string): Promise<Actor> {
  return apiRequest<Actor>(`/api/v1/actors/${actorId}`);
}

export function searchCatalog(query: string): Promise<SearchItem[]> {
  return apiRequest<SearchItem[]>(`/api/v1/search?${new URLSearchParams({ query }).toString()}`);
}

export function getActorVideos(
  actorId: string,
  limit = 20,
  offset = 0,
  query = "",
): Promise<ActorVideoListResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset), query });
  return apiRequest<ActorVideoListResponse>(`/api/v1/actors/${actorId}/videos?${parameters.toString()}`);
}

export function createActor(input: ActorInput): Promise<Actor> {
  return apiRequest<Actor>("/api/v1/actors", {
    method: "POST",
    body: JSON.stringify(actorRequest(input)),
  });
}

export function updateActor(actorId: string, input: ActorInput): Promise<Actor> {
  return apiRequest<Actor>(`/api/v1/actors/${actorId}`, {
    method: "PUT",
    body: JSON.stringify(actorRequest(input)),
  });
}

export function deleteActor(actorId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/actors/${actorId}`, { method: "DELETE" });
}

export function deleteActors(actorIds: string[]): Promise<void> {
  const parameters = new URLSearchParams();
  [...new Set(actorIds)].forEach((id) => parameters.append("ids", id));
  return apiRequest<void>(`/api/v1/actors?${parameters.toString()}`, { method: "DELETE" });
}

function actorRequest(input: ActorInput) {
  return {
    full_name: input.fullName,
    birth_info: {
      date: input.birthDate,
      country: input.birthCountry.trim() || null,
      city: input.birthCity.trim() || null,
    },
    filmography: {
      video_ids: input.videoIds,
      started_year: input.startedYear,
      ended_year: input.endedYear,
    },
    biography: input.biography,
    avatar_url: input.avatarUrl.trim() || null,
  };
}

export function getVideoReviews(
  videoId: string,
  limit: number,
  offset: number,
): Promise<VideoReviewListResponse> {
  const parameters = new URLSearchParams({ limit: String(limit), offset: String(offset) });
  return apiRequest<VideoReviewListResponse>(
    `/api/v1/videos/${videoId}/reviews?${parameters.toString()}`,
  );
}

export function saveVideoReview(
  videoId: string,
  rating: number,
  comment: string,
): Promise<VideoReview> {
  return apiRequest<VideoReview>(`/api/v1/videos/${videoId}/reviews`, {
    method: "PUT",
    body: JSON.stringify({
      rating,
      comment: comment.trim() || null,
    }),
  });
}

export function deleteVideoReview(videoId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/videos/${videoId}/reviews`, {
    method: "DELETE",
  });
}

export function getPlaybackUrl(videoId: string): Promise<PlaybackUrlResponse> {
  return apiRequest<PlaybackUrlResponse>(`/api/v1/videos/${videoId}/playback`);
}

export function deleteVideo(videoId: string): Promise<void> {
  return apiRequest<void>(`/api/v1/videos/${videoId}`, { method: "DELETE" });
}

export function updateVideoMetadata(
  videoId: string,
  metadata: VideoMetadataInput,
): Promise<VideoMetadata> {
  return apiRequest<VideoMetadata>(`/api/v1/videos/${videoId}/metadata`, {
    method: "PUT",
    body: JSON.stringify({
      title: metadata.title,
      description: metadata.description,
      release_year: metadata.releaseYear,
      age_rating: metadata.ageRating,
      genres: metadata.genres.filter(Boolean),
      tags: metadata.tags.filter(Boolean),
      film_cover_url: metadata.filmCoverUrl?.trim() || null,
      teaser_video_id: metadata.teaserVideoId?.trim() || null,
      teaser_youtube_url: metadata.teaserYoutubeUrl?.trim() || null,
    }),
  });
}

async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
  authenticated = true,
  retryAfterRefresh = true,
): Promise<T> {
  const response = await executeRequest(path, init, authenticated);

  if (response.status === 401 && authenticated && retryAfterRefresh) {
    await refreshAuthSession();
    return apiRequest<T>(path, init, authenticated, false);
  }

  if (!response.ok) {
    throw await responseError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return response.json() as Promise<T>;
}

function executeRequest(
  path: string,
  init: RequestInit,
  authenticated: boolean,
): Promise<Response> {
  const session = getAuthSession();
  if (authenticated && !session) {
    return Promise.reject(new Error("Требуется войти в аккаунт"));
  }

  return fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      ...(init.body instanceof FormData ? {} : { "Content-Type": "application/json" }),
      ...(authenticated && session
        ? { "X-User-Authorization": `Bearer ${session.accessToken}` }
        : {}),
      ...init.headers,
    },
  });
}

function refreshAuthSession(): Promise<AuthSession> {
  if (refreshPromise) {
    return refreshPromise;
  }

  const session = getAuthSession();
  if (!session) {
    return Promise.reject(new Error("Сессия завершена"));
  }

  refreshPromise = fetch(`${API_BASE_URL}/v1/api/auth/refresh`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ refresh_token: session.refreshToken }),
  })
    .then(async (response) => {
      if (!response.ok) {
        throw await responseError(response);
      }

      const tokens = await response.json() as TokenResponse;
      const refreshedSession: AuthSession = {
        accessToken: tokens.access_token,
        refreshToken: tokens.refresh_token,
        profile: session.profile,
      };
      saveAuthSession(refreshedSession);
      return refreshedSession;
    })
    .catch((error: unknown) => {
      clearAuthSession();
      throw error;
    })
    .finally(() => {
      refreshPromise = null;
    });

  return refreshPromise;
}

async function responseError(response: Response): Promise<Error> {
  const error = await response
    .json()
    .catch(() => ({ description: `HTTP ${response.status}` })) as ApiErrorResponse;
  return new Error(error.description ?? `HTTP ${response.status}`);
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
