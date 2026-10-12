import { useEffect, useState } from "react";
import { Header } from "./components/Header";
import { UploadPage } from "./components/UploadPage";
import { WatchPage } from "./components/WatchPage";

type Page = "upload" | "watch";

function routeFromHash(): { page: Page; videoId: string } {
  const [path, search = ""] = window.location.hash.slice(1).split("?");
  const parameters = new URLSearchParams(search);

  return {
    page: path === "/watch" ? "watch" : "upload",
    videoId: parameters.get("id") ?? "",
  };
}

export default function App() {
  const initialRoute = routeFromHash();
  const [page, setPage] = useState<Page>(initialRoute.page);
  const [videoId, setVideoId] = useState(initialRoute.videoId);
  const [token, setToken] = useState(() => sessionStorage.getItem("velure-token") ?? "");

  useEffect(() => {
    function handleHashChange() {
      const route = routeFromHash();
      setPage(route.page);
      setVideoId(route.videoId);
    }

    window.addEventListener("hashchange", handleHashChange);
    return () => window.removeEventListener("hashchange", handleHashChange);
  }, []);

  function updateToken(nextToken: string) {
    setToken(nextToken);
    sessionStorage.setItem("velure-token", nextToken);
  }

  function navigate(nextPage: Page) {
    window.location.hash = `/${nextPage}`;
    setPage(nextPage);
  }

  function watchVideo(nextVideoId: string) {
    setVideoId(nextVideoId);
    window.location.hash = `/watch?id=${encodeURIComponent(nextVideoId)}`;
    setPage("watch");
  }

  return (
    <div className="app-frame">
      <Header
        activePage={page}
        token={token}
        onNavigate={navigate}
        onTokenChange={updateToken}
      />
      {page === "upload" ? (
        <UploadPage token={token} onWatchVideo={watchVideo} />
      ) : (
        <WatchPage
          key={videoId}
          token={token}
          initialVideoId={videoId}
        />
      )}
      <footer className="app-footer">
        <span>VELURE / LOCAL MEDIA OPERATIONS</span>
        <span>API v1 · S3 multipart</span>
      </footer>
    </div>
  );
}
