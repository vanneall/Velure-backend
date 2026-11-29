import { useState } from "react";
import { Images } from "lucide-react";

export function FilmCover({ url, className = "" }: { url?: string | null; className?: string }) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  return url && failedUrl !== url
    ? <img className={className} src={url} alt="" loading="lazy" onError={() => setFailedUrl(url)} />
    : <span className={`film-cover-fallback ${className}`} aria-hidden="true"><Images size={28} /></span>;
}
