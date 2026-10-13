import { useEffect, useState } from "react";
import { AuthPage } from "./components/AuthPage";
import { ActorsPage } from "./components/ActorsPage";
import { Header, type AppPage } from "./components/Header";
import { GenresPage } from "./components/GenresPage";
import { ProfilePage } from "./components/ProfilePage";
import { UploadPage } from "./components/UploadPage";
import { VideoListPage } from "./components/VideoListPage";
import { WatchPage } from "./components/WatchPage";
import {
  clearAuthSession,
  getAuthSession,
  onAuthSessionChanged,
  saveAuthSession,
} from "./lib/auth";
import { getProfile } from "./lib/api";
import type { AuthSession } from "./lib/types";

type RoutePage = AppPage | "login" | "register";

interface Route {
  page: RoutePage;
  videoId: string;
}

function routeFromHash(): Route {
  const [path, search = ""] = window.location.hash.slice(1).split("?");
  const parameters = new URLSearchParams(search);
  const requestedPage = path.replace(/^\//, "") as RoutePage;
  const knownPages: RoutePage[] = ["login", "register", "videos", "watch-later", "watch-history", "upload", "genres", "actors", "watch", "profile"];

  return {
    page: knownPages.includes(requestedPage) ? requestedPage : "videos",
    videoId: parameters.get("id") ?? "",
  };
}

export default function App() {
  const initialRoute = routeFromHash();
  const [route, setRoute] = useState(initialRoute);
  const [session, setSession] = useState<AuthSession | null>(() => getAuthSession());

  useEffect(() => {
    function handleHashChange() {
      setRoute(routeFromHash());
    }

    window.addEventListener("hashchange", handleHashChange);
    return () => window.removeEventListener("hashchange", handleHashChange);
  }, []);

  useEffect(() => onAuthSessionChanged(() => setSession(getAuthSession())), []);

  useEffect(() => {
    if (!session) return;

    let cancelled = false;
    void getProfile().then((profile) => {
      const currentSession = getAuthSession();
      if (!cancelled && currentSession) {
        saveAuthSession({ ...currentSession, profile });
      }
    }).catch(() => {
      // Authentication errors are handled by the shared API refresh flow.
    });

    return () => {
      cancelled = true;
    };
  }, [session?.accessToken]);

  useEffect(() => {
    const isAuthPage = route.page === "login" || route.page === "register";
    if (!session && !isAuthPage) {
      navigate("login");
    } else if (session && isAuthPage) {
      navigate("videos");
    }
  }, [route.page, session]);

  function navigate(page: RoutePage) {
    window.location.hash = `/${page}`;
    setRoute({ page, videoId: "" });
  }

  function watchVideo(videoId: string) {
    window.location.hash = `/watch?id=${encodeURIComponent(videoId)}`;
    setRoute({ page: "watch", videoId });
  }

  function authenticated(nextSession: AuthSession) {
    setSession(nextSession);
    navigate("videos");
  }

  function loggedOut() {
    clearAuthSession();
    setSession(null);
    navigate("login");
  }

  function profileUpdated(profile: AuthSession["profile"]) {
    const currentSession = getAuthSession();
    if (!currentSession) return;
    saveAuthSession({ ...currentSession, profile });
  }

  if (!session) {
    const mode = route.page === "register" ? "register" : "login";
    return (
      <AuthPage
        key={mode}
        mode={mode}
        onAuthenticated={authenticated}
        onNavigate={navigate}
      />
    );
  }

  const activePage: AppPage = route.page === "login" || route.page === "register"
    ? "videos"
    : route.page;

  return (
    <div className="app-frame">
      <Header
        activePage={activePage}
        profile={session.profile}
        onNavigate={navigate}
      />
      {activePage === "videos" && <VideoListPage onWatchVideo={watchVideo} />}
      {activePage === "watch-later" && (
        <VideoListPage onWatchVideo={watchVideo} watchLaterOnly />
      )}
      {activePage === "watch-history" && (
        <VideoListPage onWatchVideo={watchVideo} watchHistoryOnly />
      )}
      {activePage === "upload" && <UploadPage onWatchVideo={watchVideo} />}
      {activePage === "genres" && <GenresPage />}
      {activePage === "actors" && <ActorsPage />}
      {activePage === "watch" && (
        <WatchPage
          key={route.videoId}
          initialVideoId={route.videoId}
          currentUserId={session.profile.id}
          onDeleted={() => navigate("videos")}
        />
      )}
      {activePage === "profile" && (
        <ProfilePage
          session={session}
          onProfileUpdated={profileUpdated}
          onLoggedOut={loggedOut}
        />
      )}
      <footer className="app-footer">
        <span>VELURE / LOCAL MEDIA OPERATIONS</span>
        <span>API v1 · S3 multipart</span>
      </footer>
    </div>
  );
}
