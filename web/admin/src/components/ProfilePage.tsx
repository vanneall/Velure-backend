import { useEffect, useLayoutEffect, useRef, useState, type DragEvent, type FormEvent } from "react";
import { Upload, X } from "lucide-react";
import { logout, setProfileImageUrl, updateProfile, uploadProfileImage } from "../lib/api";
import type { AuthSession, ProfileImageKind, UserProfile } from "../lib/types";
import type { AppPage } from "./Header";
import { ProfileActivityPanel } from "./ProfileActivityPanel";

interface ProfilePageProps {
  session: AuthSession;
  onProfileUpdated: (profile: UserProfile) => void;
  onLoggedOut: () => void;
  onNavigate: (page: AppPage) => void;
  onWatchVideo: (videoId: string) => void;
}

type ImageInputMode = "url" | "upload";

export function ProfilePage({ session, onProfileUpdated, onLoggedOut, onNavigate, onWatchVideo }: ProfilePageProps) {
  const [firstName, setFirstName] = useState(session.profile.firstName ?? "");
  const [lastName, setLastName] = useState(session.profile.lastName ?? "");
  const [email, setEmail] = useState(session.profile.email);
  const [avatarUrl, setAvatarUrl] = useState(session.profile.avatarUrl ?? "");
  const [wallpaperUrl, setWallpaperUrl] = useState(session.profile.wallpaperUrl ?? "");
  const [avatarFile, setAvatarFile] = useState<File | null>(null);
  const [wallpaperFile, setWallpaperFile] = useState<File | null>(null);
  const [avatarMode, setAvatarMode] = useState<ImageInputMode>("url");
  const [wallpaperMode, setWallpaperMode] = useState<ImageInputMode>("url");
  const [avatarUrlChanged, setAvatarUrlChanged] = useState(false);
  const [wallpaperUrlChanged, setWallpaperUrlChanged] = useState(false);
  const [saving, setSaving] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [editorOpen, setEditorOpen] = useState(false);
  const [editorClosing, setEditorClosing] = useState(false);
  const editorDialogRef = useRef<HTMLElement>(null);
  const previousDialogHeight = useRef<number | null>(null);
  const previousImageFieldHeight = useRef<{ kind: ProfileImageKind; height: number } | null>(null);
  const avatarFilePreview = useObjectUrl(avatarFile);
  const wallpaperFilePreview = useObjectUrl(wallpaperFile);

  useEffect(() => {
    setFirstName(session.profile.firstName ?? "");
    setLastName(session.profile.lastName ?? "");
    setEmail(session.profile.email);
    setAvatarUrl(session.profile.avatarUrl ?? "");
    setWallpaperUrl(session.profile.wallpaperUrl ?? "");
    setAvatarFile(null);
    setWallpaperFile(null);
    setAvatarUrlChanged(false);
    setWallpaperUrlChanged(false);
  }, [session.profile]);

  useEffect(() => {
    if (!editorOpen) return;
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === "Escape") closeEditor();
    }
    window.addEventListener("keydown", closeOnEscape);
    return () => window.removeEventListener("keydown", closeOnEscape);
  }, [editorOpen, saving, loggingOut]);

  useLayoutEffect(() => {
    const element = editorDialogRef.current;
    const previousHeight = previousDialogHeight.current;
    const previousField = previousImageFieldHeight.current;
    if (!editorOpen) return;
    previousDialogHeight.current = null;
    previousImageFieldHeight.current = null;
    if (element && previousHeight !== null) animateHeight(element, previousHeight);
    if (previousField) {
      const imageField = element?.querySelector<HTMLElement>(`.profile-image-field-${previousField.kind}`);
      if (imageField) animateHeight(imageField, previousField.height);
    }
  }, [avatarMode, wallpaperMode, editorOpen]);

  const displayName = [firstName, lastName].filter(Boolean).join(" ") || "Пользователь";

  function openProfileEditor() { setEditorClosing(false); setEditorOpen(true); }

  function closeEditor() {
    if (saving || loggingOut || editorClosing) return;
    setEditorClosing(true);
    window.setTimeout(() => {
      setEditorOpen(false);
      setEditorClosing(false);
    }, 260);
  }

  function openWallpaperEditor() {
    setWallpaperMode("upload");
    openProfileEditor();
  }

  function changeImageMode(kind: ProfileImageKind, mode: ImageInputMode) {
    if (mode === (kind === "avatar" ? avatarMode : wallpaperMode)) return;
    previousDialogHeight.current = editorDialogRef.current?.getBoundingClientRect().height ?? null;
    const imageField = editorDialogRef.current?.querySelector<HTMLElement>(`.profile-image-field-${kind}`);
    previousImageFieldHeight.current = imageField
      ? { kind, height: imageField.getBoundingClientRect().height }
      : null;
    if (kind === "avatar") setAvatarMode(mode);
    else setWallpaperMode(mode);
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError("");
    setSuccess("");
    let latestProfile: UserProfile | null = null;

    try {
      latestProfile = await updateProfile({ firstName, lastName, email });

      if (avatarMode === "upload" && avatarFile) {
        latestProfile = await uploadProfileImage("avatar", avatarFile);
      } else if (avatarMode === "url" && avatarUrlChanged) {
        latestProfile = await setProfileImageUrl("avatar", avatarUrl.trim() || null);
      }

      if (wallpaperMode === "upload" && wallpaperFile) {
        latestProfile = await uploadProfileImage("wallpaper", wallpaperFile);
      } else if (wallpaperMode === "url" && wallpaperUrlChanged) {
        latestProfile = await setProfileImageUrl("wallpaper", wallpaperUrl.trim() || null);
      }

      onProfileUpdated(latestProfile);
      setSuccess("Профиль сохранён");
      setEditorClosing(true);
      window.setTimeout(() => { setEditorOpen(false); setEditorClosing(false); }, 260);
    } catch (saveError) {
      if (latestProfile) onProfileUpdated(latestProfile);
      setError(saveError instanceof Error ? saveError.message : "Не удалось сохранить профиль");
    } finally {
      setSaving(false);
    }
  }

  async function handleLogout() {
    setLoggingOut(true);
    setError("");
    try {
      await logout();
    } catch {
      // The local session must still be cleared when the server is unavailable.
    } finally {
      onLoggedOut();
    }
  }

  return (
    <main className="page-shell profile-page">
      <ProfileActivityPanel
        userKey={session.profile.id ?? session.profile.email}
        profile={session.profile}
        onNavigate={onNavigate}
        onWatchVideo={onWatchVideo}
        onEditProfile={openProfileEditor}
        onChangeWallpaper={openWallpaperEditor}
      />

      {editorOpen && <div className={`profile-editor-overlay ${editorClosing ? "closing" : ""}`} role="presentation" onClick={(event) => { if (event.target === event.currentTarget) closeEditor(); }}>
        <section ref={editorDialogRef} className="profile-editor-dialog" role="dialog" aria-modal="true" aria-labelledby="profile-editor-title">
          <header className="profile-editor-heading">
            <div>
              <span className="eyebrow">Аккаунт</span>
              <h2 id="profile-editor-title">Редактировать профиль</h2>
            </div>
            <button className="profile-editor-close" type="button" onClick={closeEditor} disabled={saving || loggingOut} aria-label="Закрыть окно">
              <X aria-hidden="true" size={21} />
            </button>
          </header>

          <div className="profile-editor-content">
            <div className="profile-avatar-large" aria-label={`Аватар пользователя ${displayName}`}>
              {avatarFilePreview || avatarUrl ? <img src={avatarFilePreview ?? avatarUrl} alt="" /> : <span aria-hidden="true">{initials(displayName)}</span>}
            </div>

            <form className="profile-form" onSubmit={save}>

          <div className="form-row">
            <label>
              <span>Имя</span>
              <input value={firstName} onChange={(event) => setFirstName(event.target.value)} maxLength={255} required />
            </label>
            <label>
              <span>Фамилия</span>
              <input value={lastName} onChange={(event) => setLastName(event.target.value)} maxLength={255} required />
            </label>
          </div>

          <label>
            <span>Email</span>
            <input type="email" value={email} onChange={(event) => setEmail(event.target.value)} maxLength={320} required />
          </label>

          <div className="profile-image-editors">
            <ProfileImageField
              kind="avatar"
              title="Фото профиля"
              mode={avatarMode}
              onModeChange={(mode) => changeImageMode("avatar", mode)}
              url={avatarUrl}
              onUrlChange={(value) => { setAvatarUrl(value); setAvatarUrlChanged(true); }}
              file={avatarFile}
              onFileChange={setAvatarFile}
              previewUrl={avatarFilePreview ?? avatarUrl}
            />
            <ProfileImageField
              kind="wallpaper"
              title="Обои профиля"
              mode={wallpaperMode}
              onModeChange={(mode) => changeImageMode("wallpaper", mode)}
              url={wallpaperUrl}
              onUrlChange={(value) => { setWallpaperUrl(value); setWallpaperUrlChanged(true); }}
              file={wallpaperFile}
              onFileChange={setWallpaperFile}
              previewUrl={wallpaperFilePreview ?? wallpaperUrl}
            />
          </div>

          {error && <div className="alert error" role="alert">{error}</div>}
          {success && <div className="alert success" role="status">{success}</div>}

          <div className="profile-form-actions">
            <button className="button button-ghost" type="button" onClick={closeEditor} disabled={saving || loggingOut}>Отмена</button>
            <button className="button button-primary" type="submit" disabled={saving || loggingOut}>
              {saving ? "Сохраняем…" : "Сохранить профиль"}
            </button>
            <button className="button button-danger" type="button" onClick={() => void handleLogout()} disabled={saving || loggingOut}>
              {loggingOut ? "Выходим…" : "Выйти из аккаунта"}
            </button>
          </div>
            </form>
          </div>
        </section>
      </div>}
    </main>
  );
}

function animateHeight(element: HTMLElement, previousHeight: number) {
  const nextHeight = element.getBoundingClientRect().height;
  if (Math.abs(nextHeight - previousHeight) < 1) return;
  element.getAnimations().forEach((animation) => animation.cancel());
  const previousOverflow = element.style.overflow;
  element.style.overflow = "hidden";
  const resizeAnimation = element.animate(
    [{ height: `${previousHeight}px` }, { height: `${nextHeight}px` }],
    { duration: 280, easing: "cubic-bezier(.2,.8,.2,1)" },
  );
  resizeAnimation.onfinish = () => { element.style.overflow = previousOverflow; };
}

function ProfileImageField({
  kind,
  title,
  mode,
  onModeChange,
  url,
  onUrlChange,
  file,
  onFileChange,
  previewUrl,
}: {
  kind: ProfileImageKind;
  title: string;
  mode: ImageInputMode;
  onModeChange: (mode: ImageInputMode) => void;
  url: string;
  onUrlChange: (url: string) => void;
  file: File | null;
  onFileChange: (file: File | null) => void;
  previewUrl: string;
}) {
  const [dragging, setDragging] = useState(false);

  function acceptFile(fileToAccept?: File) {
    if (fileToAccept && ["image/jpeg", "image/png", "image/webp"].includes(fileToAccept.type)) {
      onFileChange(fileToAccept);
    }
  }

  function dropFile(event: DragEvent<HTMLLabelElement>) {
    event.preventDefault();
    setDragging(false);
    acceptFile(event.dataTransfer.files[0]);
  }

  return (
    <section className={`profile-image-field profile-image-field-${kind}`}>
      <div className="profile-image-field-heading">
        <strong>{title}</strong>
        {previewUrl && <img src={previewUrl} alt="" />}
      </div>
      <div className={`profile-image-mode ${mode === "upload" ? "upload-active" : "url-active"}`} role="group" aria-label={`Способ изменения: ${title}`}>
        <button type="button" className={mode === "url" ? "active" : ""} onClick={() => onModeChange("url")}>Указать URL</button>
        <button type="button" className={mode === "upload" ? "active" : ""} onClick={() => onModeChange("upload")}>Загрузить файл</button>
      </div>
      <div key={mode} className="profile-image-mode-content">
      {mode === "url" ? (
        <label className="profile-image-url-field">
          <span>Ссылка на изображение</span>
          <input type="url" value={url} onChange={(event) => onUrlChange(event.target.value)} maxLength={2048} placeholder="https://example.com/image.jpg" />
        </label>
      ) : (
        <label
          className={`profile-image-dropzone ${dragging ? "dragging" : ""}`}
          onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
          onDragLeave={() => setDragging(false)}
          onDrop={dropFile}
        >
          <input type="file" accept="image/jpeg,image/png,image/webp" onChange={(event) => acceptFile(event.target.files?.[0])} />
          <Upload aria-hidden="true" size={24} />
          <strong>{file?.name ?? "Перетащите изображение сюда"}</strong>
          <small>JPEG, PNG или WebP · до 10 МБ</small>
        </label>
      )}
      </div>
    </section>
  );
}

function useObjectUrl(file: File | null): string | null {
  const [objectUrl, setObjectUrl] = useState<string | null>(null);
  useEffect(() => {
    if (!file) {
      setObjectUrl(null);
      return;
    }
    const nextObjectUrl = URL.createObjectURL(file);
    setObjectUrl(nextObjectUrl);
    return () => URL.revokeObjectURL(nextObjectUrl);
  }, [file]);
  return objectUrl;
}

function initials(name: string): string {
  return name.split(" ").map((part) => part[0]).join("").slice(0, 2).toUpperCase();
}
