import { useEffect, useRef, useState } from "react";
import Hls from "hls.js";
import { getPlaybackUrl } from "../lib/api";
import type { TeaserListItem } from "../lib/types";

export function TeaserPlayer({ teasers, onWatchVideo }: { teasers: TeaserListItem[]; onWatchVideo: (filmId: string) => void }) {
  const [cursor, setCursor] = useState(0);
  const [progress, setProgress] = useState(0);
  const videoRef = useRef<HTMLVideoElement>(null);
  const paginationRef = useRef<HTMLDivElement>(null);
  const activeProgressRef = useRef<HTMLDivElement>(null);
  const activeIndex = cursor % teasers.length;
  const teaser = teasers[activeIndex];

  useEffect(() => {
    const pagination = paginationRef.current;
    const active = activeProgressRef.current;
    if (pagination && active) pagination.scrollTo({ left: active.offsetLeft - 16, behavior: "smooth" });
  }, [activeIndex]);

  useEffect(() => {
    if (!teaser) return;
    let active = true;
    let hls: Hls | null = null;
    let manifestUrl: string | null = null;
    setProgress(0);
    const next = () => { if (active) setCursor((current) => current + 1); };

    if (teaser.source_type === "S3" && teaser.teaser_video_id && videoRef.current) {
      const player = videoRef.current;
      void getPlaybackUrl(teaser.teaser_video_id).then((playback) => {
        if (!active) return;
        if (playback.playback_type === "HLS" && playback.playlist && Hls.isSupported()) {
          manifestUrl = URL.createObjectURL(new Blob([playback.playlist], { type: "application/vnd.apple.mpegurl" }));
          hls = new Hls();
          hls.loadSource(manifestUrl);
          hls.attachMedia(player);
          hls.on(Hls.Events.MANIFEST_PARSED, () => { void player.play().catch(() => {}); });
          hls.on(Hls.Events.ERROR, (_event, data) => { if (data.fatal) next(); });
        } else if (playback.playback_url) {
          player.src = playback.playback_url;
          void player.play().catch(() => {});
        } else {
          next();
        }
      }).catch(next);
    } else {
      next();
    }

    return () => {
      active = false;
      hls?.destroy();
      if (manifestUrl) URL.revokeObjectURL(manifestUrl);
      const player = videoRef.current;
      if (player) { player.pause(); player.removeAttribute("src"); player.load(); }
    };
  }, [cursor, teaser?.source_type, teaser?.teaser_video_id]);

  if (!teaser) return null;
  return (
    <section className="home-teaser" aria-label="Тизеры фильмов">
      <video
          className="home-teaser-media"
          ref={videoRef}
          muted
          playsInline
          autoPlay
          onEnded={() => setCursor((current) => current + 1)}
          onTimeUpdate={(event) => {
            const player = event.currentTarget;
            setProgress(player.duration > 0 ? Math.min(100, player.currentTime / player.duration * 100) : 0);
          }}
        />
      <div className="home-teaser-copy">
        <div className="home-teaser-text">
          <h2 className="home-teaser-title">{teaser.title}</h2>
          {teaser.description && <p className="home-teaser-description">{teaser.description}</p>}
        </div>
        <button className="home-teaser-watch" type="button" onClick={() => onWatchVideo(teaser.film_id)}>Смотреть</button>
      </div>
      <div ref={paginationRef} className="home-teaser-pagination" aria-label="Выбор тизера">
        {teasers.map((item, index) => index === activeIndex ? (
          <div key={item.film_id} ref={activeProgressRef} className="home-teaser-progress" role="progressbar"
            aria-label={`Тизер ${index + 1} из ${teasers.length}: ${item.title}`}
            aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(progress)}>
            <span style={{ width: `${progress}%` }} />
          </div>
        ) : (
          <button key={item.film_id} type="button" className="home-teaser-dot"
            aria-label={`Показать тизер «${item.title}»`}
            onClick={() => setCursor(index)} />
        ))}
      </div>
    </section>
  );
}
