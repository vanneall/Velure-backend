import { useEffect, useState } from "react";
import { AuthPage } from "./components/AuthPage";
import { ActorsPage } from "./components/ActorsPage";
import { Header, type AppPage } from "./components/Header";
import { GenresPage } from "./components/GenresPage";
import { HomePage } from "./components/HomePage";
import { ManagePage } from "./components/ManagePage";
import { ManagementNav } from "./components/ManagementNav";
import { ProfilePage } from "./components/ProfilePage";
import { SearchPage } from "./components/SearchPage";
import { SettingsPage } from "./components/SettingsPage";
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
import { defaultPreferences, loadPreferences, savePreferences, type Preferences } from "./lib/preferences";

type RoutePage = AppPage | "login" | "register" | "watch";

interface Route {
  page: RoutePage;
  videoId: string;
  query: string;
  genre: string;
}

function routeFromHash(): Route {
  const [path, search = ""] = window.location.hash.slice(1).split("?");
  const parameters = new URLSearchParams(search);
  const requestedPage = path.replace(/^\//, "");
  const normalizedPage = (requestedPage === "videos" || requestedPage === "watch" ? "home" : requestedPage) as RoutePage;
  const knownPages: RoutePage[] = ["login", "register", "home", "search", "watch-later", "watch-history", "upload", "genres", "actors", "profile", "manage", "manage-videos", "manage-genres", "manage-actors", "settings"];

  return {
    page: knownPages.includes(normalizedPage) ? normalizedPage : "home",
    videoId: parameters.get("id") ?? "",
    query: parameters.get("query") ?? "",
    genre: parameters.get("genre") ?? "",
  };
}

export default function App() {
  const initialRoute = routeFromHash();
  const [route, setRoute] = useState(initialRoute);
  const [session, setSession] = useState<AuthSession | null>(() => getAuthSession());
  const [preferences, setPreferences] = useState<Preferences>(loadPreferences);
  const [searchActorId, setSearchActorId] = useState<string | null>(null);

  function changePreferences(patch: Partial<Preferences>) {
    setPreferences((current) => ({ ...current, ...patch }));
  }

  useEffect(() => {
    savePreferences(preferences);
    document.documentElement.dataset.density = preferences.density;
    document.documentElement.dataset.cardSize = preferences.cardSize;
    document.documentElement.dataset.rounded = String(preferences.rounded);
    document.documentElement.dataset.motion = preferences.animations ? "on" : "off";
  }, [preferences]);

  useEffect(() => {
    const media = window.matchMedia("(prefers-color-scheme: dark)");
    const applyTheme = () => {
      const resolvedTheme = preferences.theme === "system" ? (media.matches ? "dark" : "light") : preferences.theme;
      document.documentElement.dataset.theme = resolvedTheme;
      document.documentElement.dataset.themeMode = preferences.theme;
    };

    applyTheme();
    if (preferences.theme === "system") media.addEventListener("change", applyTheme);
    return () => media.removeEventListener("change", applyTheme);
  }, [preferences.theme]);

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
      navigate("home");
    }
  }, [route.page, session]);

  function navigate(page: RoutePage) {
    window.location.hash = `/${page}`;
    setRoute({ page, videoId: "", query: "", genre: "" });
  }

  function watchVideo(videoId: string) {
    const nextRoute = { ...route, page: visiblePage(route.page), videoId };
    window.location.hash = routeHash(nextRoute);
    setRoute(nextRoute);
  }

  function closeVideo() {
    const nextRoute = { ...route, page: visiblePage(route.page), videoId: "" };
    window.location.hash = routeHash(nextRoute);
    setRoute(nextRoute);
  }

  function openCatalog(query = "", genre = "") {
    const parameters = new URLSearchParams();
    if (query) parameters.set("query", query);
    if (genre) parameters.set("genre", genre);
    const suffix = parameters.size > 0 ? `?${parameters.toString()}` : "";
    window.location.hash = `/home${suffix}`;
    setRoute({ page: "home", videoId: "", query, genre });
  }

  function openSearch(query: string) {
    setSearchActorId(null);
    const nextRoute = { page: "search" as const, videoId: "", query: query.trim(), genre: "" };
    window.location.hash = routeHash(nextRoute);
    setRoute(nextRoute);
  }

  function openSearchActor(actorId: string, query: string) {
    setSearchActorId(actorId);
    const nextRoute = { page: "search" as const, videoId: "", query, genre: "" };
    window.location.hash = routeHash(nextRoute);
    setRoute(nextRoute);
  }

  function authenticated(nextSession: AuthSession) {
    setSession(nextSession);
    navigate("home");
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
        themeMode={preferences.theme}
        onThemeModeChange={(theme) => changePreferences({ theme })}
        onAuthenticated={authenticated}
        onNavigate={navigate}
      />
    );
  }

  const activePage = visiblePage(route.page);

  return (
    <div className="app-frame">
      <Header
        activePage={activePage}
        profile={session.profile}
        onNavigate={navigate}
        searchQuery={activePage === "search" ? route.query : ""}
        onSearch={openSearch}
        onWatchVideo={watchVideo}
        onOpenActor={openSearchActor}
      />
      {(activePage.startsWith("manage") || activePage === "upload") && <ManagementNav activePage={activePage} onNavigate={navigate} />}
      <div className="persistent-home-route" hidden={activePage !== "home"}>
        <HomePage
          isActive={activePage === "home"}
          query={route.query}
          selectedGenre={route.genre}
          onWatchVideo={watchVideo}
          onOpenCatalog={(genre) => openCatalog("", genre)}
          preferences={preferences}
        />
      </div>
      {activePage === "search" && (
        <SearchPage
          query={route.query}
          initialActorId={searchActorId}
          onSearch={openSearch}
          onWatchVideo={watchVideo}
          onOpenGenre={(genre) => openCatalog("", genre)}
        />
      )}
      {activePage === "watch-later" && (
        <VideoListPage onWatchVideo={watchVideo} watchLaterOnly />
      )}
      {activePage === "watch-history" && (
        <VideoListPage onWatchVideo={watchVideo} watchHistoryOnly />
      )}
      {activePage === "manage" && <ManagePage onNavigate={navigate} />}
      {activePage === "manage-videos" && <VideoListPage onWatchVideo={watchVideo} managementMode confirmDelete={preferences.confirmDelete} />}
      {activePage === "manage-genres" && <GenresPage managementMode onWatchVideo={watchVideo} onOpenCatalog={(genre) => openCatalog("", genre)} confirmDelete={preferences.confirmDelete} onBrowse={() => navigate("genres")} />}
      {activePage === "manage-actors" && <ActorsPage managementMode confirmDelete={preferences.confirmDelete} onWatchVideo={watchVideo} onBrowse={() => navigate("actors")} />}
      {activePage === "settings" && <SettingsPage value={preferences} onChange={changePreferences} onReset={() => setPreferences({ ...defaultPreferences })} />}
      {activePage === "upload" && <UploadPage onWatchVideo={watchVideo} />}
      {activePage === "genres" && (
        <GenresPage
          onWatchVideo={watchVideo}
          onOpenCatalog={(genre) => openCatalog("", genre)}
          onManage={() => navigate("manage-genres")}
          onBrowse={() => navigate("genres")}
        />
      )}
      {activePage === "actors" && <ActorsPage onWatchVideo={watchVideo} onManage={() => navigate("manage-actors")} />}
      {route.videoId && (
        <WatchPage
          key={route.videoId}
          initialVideoId={route.videoId}
          currentUserId={session.profile.id}
          onClose={closeVideo}
          onDeleted={() => navigate(activePage === "manage-videos" ? "manage-videos" : "home")}
          managementMode={activePage === "manage-videos"}
          seekSeconds={preferences.seekSeconds}
          confirmDelete={preferences.confirmDelete}
        />
      )}
      {activePage === "profile" && (
        <ProfilePage
          session={session}
          onProfileUpdated={profileUpdated}
          onLoggedOut={loggedOut}
          onNavigate={navigate}
          onWatchVideo={watchVideo}
        />
      )}
      <footer className="app-footer">
        <span>Velure</span>
        <span>Ваша медиатека, ваши истории</span>
      </footer>
    </div>
  );
}

function routeHash(route: Route): string {
  const parameters = new URLSearchParams();
  if (route.query) parameters.set("query", route.query);
  if (route.genre) parameters.set("genre", route.genre);
  if (route.videoId) parameters.set("id", route.videoId);
  const suffix = parameters.size > 0 ? `?${parameters.toString()}` : "";
  return `/${route.page}${suffix}`;
}

function visiblePage(page: RoutePage): AppPage {
  if (page === "login" || page === "register" || page === "watch") return "home";
  return page;
}
