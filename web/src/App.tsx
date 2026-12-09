import { FormEvent, useEffect, useState } from "react";
import {
  AppleMapsParseResult,
  buildGeoUri,
  buildGoogleMapsUrl,
  buildOpenStreetMapUrl,
  extractFirstAppleMapsUrl,
  formatDecimalCoords,
  formatDmsCoords,
  parseAppleMapsUrl
} from "./lib/appleMapsParser";

type ThemePref = "system" | "light" | "dark";

interface StoredLink {
  originalUrl: string;
  title: string;
  subtitle: string;
  saved: boolean;
  updatedAt: number;
}

const STORAGE_LINKS_KEY = "amb_links_v1";
const STORAGE_THEME_KEY = "amb_theme_v1";

const SAMPLE_LINKS = [
  {
    label: "Apple Park (Place)",
    url: "https://maps.apple.com/place?name=Apple%20Park&address=One%20Apple%20Park%20Way%2C%20Cupertino%2C%20CA&coordinate=37.334900,-122.009020"
  },
  {
    label: "Tokyo (Coordinates)",
    url: "https://maps.apple.com/?ll=35.6762,139.6503"
  },
  {
    label: "Golden Gate (Directions)",
    url: "https://maps.apple.com/directions?source=San%20Francisco&destination=Golden%20Gate%20Bridge&mode=walking"
  }
];

export default function App() {
  const [input, setInput] = useState("");
  const [inputError, setInputError] = useState<string | null>(null);
  const [result, setResult] = useState<AppleMapsParseResult | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [theme, setTheme] = useState<ThemePref>(() => {
    const saved = localStorage.getItem(STORAGE_THEME_KEY);
    return saved === "light" || saved === "dark" ? saved : "system";
  });
  const [links, setLinks] = useState<StoredLink[]>(() => {
    try {
      const raw = localStorage.getItem(STORAGE_LINKS_KEY);
      return raw ? (JSON.parse(raw) as StoredLink[]) : [];
    } catch {
      return [];
    }
  });

  const mapKitToken = import.meta.env.VITE_APPLE_MAPS_TOKEN as string | undefined;
  const hasMapKitToken =
    Boolean(mapKitToken) && mapKitToken !== "AWAITING_APPLE_DEVELOPER_TOKEN";

  useEffect(() => {
    const root = document.documentElement;
    if (theme === "system") {
      root.removeAttribute("data-theme");
    } else {
      root.setAttribute("data-theme", theme);
    }
    localStorage.setItem(STORAGE_THEME_KEY, theme);
  }, [theme]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_LINKS_KEY, JSON.stringify(links.slice(0, 30)));
    } catch {
      // Ignore storage quota errors
    }
  }, [links]);

  useEffect(() => {
    if (!toast) return;
    const id = window.setTimeout(() => setToast(null), 2400);
    return () => window.clearTimeout(id);
  }, [toast]);

  function inspectUrl(raw: string) {
    const extracted = extractFirstAppleMapsUrl(raw) ?? raw.trim();
    const parsed = parseAppleMapsUrl(extracted);
    if (!parsed.isUsable) {
      setInputError(parsed.errorMessage ?? "Invalid Apple Maps URL.");
      return;
    }
    setInputError(null);
    setInput(parsed.originalUrl);
    setResult(parsed);

    setLinks((prev) => {
      const existing = prev.find((item) => item.originalUrl === parsed.originalUrl);
      const entry: StoredLink = {
        originalUrl: parsed.originalUrl,
        title: parsed.displayTitle,
        subtitle:
          parsed.address ??
          (parsed.coordinates ? formatDecimalCoords(parsed.coordinates) : parsed.originalUrl),
        saved: existing?.saved ?? false,
        updatedAt: Date.now()
      };
      return [entry, ...prev.filter((item) => item.originalUrl !== parsed.originalUrl)];
    });
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    inspectUrl(input);
  }

  async function handlePaste() {
    try {
      const text = await navigator.clipboard.readText();
      if (!text.trim()) {
        setToast("Clipboard is empty");
        return;
      }
      setInput(text);
      setInputError(null);
    } catch {
      setToast("Clipboard read permission denied");
    }
  }

  async function handleCopy(label: string, value: string) {
    try {
      await navigator.clipboard.writeText(value);
      setToast(`Copied ${label}`);
    } catch {
      setToast("Unable to copy to clipboard");
    }
  }

  async function handleShare(res: AppleMapsParseResult) {
    const text = [
      res.displayTitle,
      res.coordinates ? formatDecimalCoords(res.coordinates) : null,
      res.originalUrl
    ]
      .filter(Boolean)
      .join("\n");

    if (navigator.share) {
      try {
        await navigator.share({ title: res.displayTitle, text, url: res.originalUrl });
        return;
      } catch {
        // Fall through to clipboard if user cancels or share fails
      }
    }
    await handleCopy("share text", text);
  }

  function toggleSaved(url: string) {
    setLinks((prev) =>
      prev.map((item) =>
        item.originalUrl === url ? { ...item, saved: !item.saved, updatedAt: Date.now() } : item
      )
    );
  }

  const isResultSaved = result
    ? links.some((item) => item.originalUrl === result.originalUrl && item.saved)
    : false;
  const savedLinks = links.filter((item) => item.saved);
  const recentLinks = links.slice(0, 8);

  const googleMapsUrl = result ? buildGoogleMapsUrl(result) : null;
  const osmUrl = result ? buildOpenStreetMapUrl(result) : null;
  const geoUri = result ? buildGeoUri(result) : null;

  return (
    <main className="app-shell">
      <header className="header">
        <div className="brand">
          <div className="brand-icon" aria-hidden="true">
            A
          </div>
          <div>
            <h1>Apple Maps Bridge</h1>
            <p>Inspect &amp; hand off Apple Maps links safely</p>
          </div>
        </div>

        <div className="theme-switch" role="group" aria-label="Theme">
          {(["system", "light", "dark"] as ThemePref[]).map((mode) => (
            <button
              key={mode}
              type="button"
              aria-pressed={theme === mode}
              onClick={() => setTheme(mode)}
            >
              {mode[0].toUpperCase() + mode.slice(1)}
            </button>
          ))}
        </div>
      </header>

      <section className="card" aria-label="Link Inspector">
        <h2 className="card-title">Inspect Apple Maps Link</h2>
        <form className="url-form" onSubmit={handleSubmit}>
          <input
            className="url-input"
            type="url"
            inputMode="url"
            value={input}
            onChange={(e) => {
              setInput(e.target.value);
              setInputError(null);
            }}
            placeholder="https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park"
            aria-label="Apple Maps URL"
          />

          {inputError && (
            <div className="error-banner" role="alert">
              {inputError}
            </div>
          )}

          <div className="btn-row">
            <button type="submit" className="btn btn-primary">
              Inspect Link
            </button>
            <button type="button" className="btn" onClick={handlePaste}>
              Paste
            </button>
            {input && (
              <button
                type="button"
                className="btn"
                onClick={() => {
                  setInput("");
                  setInputError(null);
                }}
              >
                Clear
              </button>
            )}
          </div>
        </form>

        <div className="btn-row">
          {SAMPLE_LINKS.map((sample) => (
            <button
              key={sample.label}
              type="button"
              className="btn btn-sm"
              onClick={() => inspectUrl(sample.url)}
            >
              {sample.label}
            </button>
          ))}
        </div>
      </section>

      {result && (
        <section className="card" aria-label="Destination Preview">
          <div className="header">
            <div className="badges">
              <span className="badge badge-primary">{result.type}</span>
              <span className="badge">{result.resolutionStatus}</span>
              {result.transportMode && <span className="badge">{result.transportMode}</span>}
            </div>
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => toggleSaved(result.originalUrl)}
            >
              {isResultSaved ? "Saved" : "Save"}
            </button>
          </div>

          <div>
            <h2 className="dest-title">{result.displayTitle}</h2>
            {result.address && result.address !== result.displayTitle && (
              <p className="dest-sub">{result.address}</p>
            )}
          </div>

          {result.warnings.length > 0 && (
            <div className="warning-banner">{result.warnings[0]}</div>
          )}

          <div className="btn-row">
            {googleMapsUrl && (
              <a
                className="btn btn-primary"
                href={googleMapsUrl}
                target="_blank"
                rel="noopener noreferrer"
              >
                Open in Google Maps
              </a>
            )}
            {osmUrl && (
              <a className="btn" href={osmUrl} target="_blank" rel="noopener noreferrer">
                OpenStreetMap
              </a>
            )}
            {geoUri && (
              <a className="btn" href={geoUri}>
                Native Navigation (geo:)
              </a>
            )}
            <a
              className="btn"
              href={result.originalUrl}
              target="_blank"
              rel="noopener noreferrer"
            >
              Original Apple Maps
            </a>
          </div>

          <div className="btn-row">
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => handleCopy("Apple Maps link", result.originalUrl)}
            >
              Copy Original Link
            </button>
            {result.coordinates && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={() =>
                  handleCopy("coordinates", formatDecimalCoords(result.coordinates!))
                }
              >
                Copy Coordinates
              </button>
            )}
            <button type="button" className="btn btn-sm" onClick={() => handleShare(result)}>
              Share
            </button>
          </div>

          <div className="meta-grid">
            {result.coordinates && (
              <div className="meta-item">
                <div className="meta-label">Coordinates (WGS84)</div>
                <div className="meta-value">{formatDecimalCoords(result.coordinates)}</div>
                <div className="meta-label" style={{ marginTop: 6 }}>
                  {formatDmsCoords(result.coordinates)}
                </div>
              </div>
            )}
            {result.source && (
              <div className="meta-item">
                <div className="meta-label">Origin</div>
                <div className="meta-value">{result.source}</div>
              </div>
            )}
            {result.destination && (
              <div className="meta-item">
                <div className="meta-label">Destination</div>
                <div className="meta-value">{result.destination}</div>
              </div>
            )}
            {result.placeId && (
              <div className="meta-item">
                <div className="meta-label">Place ID</div>
                <div className="meta-value">{result.placeId}</div>
              </div>
            )}
            <div className="meta-item">
              <div className="meta-label">MapKit JS Preview</div>
              <div className="meta-value">
                {hasMapKitToken
                  ? "MapKit JS token configured."
                  : "Apple MapKit JS credentials are not configured in this build. External navigation handoff is active."}
              </div>
            </div>
          </div>
        </section>
      )}

      {savedLinks.length > 0 && (
        <section className="card" aria-label="Saved Locations">
          <h2 className="card-title">Saved Locations ({savedLinks.length})</h2>
          {savedLinks.map((item) => (
            <div key={item.originalUrl} className="list-item">
              <div className="list-item-main" onClick={() => inspectUrl(item.originalUrl)}>
                <div className="list-item-title">{item.title}</div>
                <div className="list-item-sub">{item.subtitle}</div>
              </div>
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => toggleSaved(item.originalUrl)}
              >
                Remove
              </button>
            </div>
          ))}
        </section>
      )}

      {recentLinks.length > 0 && (
        <section className="card" aria-label="Recent Links">
          <div className="header">
            <h2 className="card-title">Recent Links ({recentLinks.length})</h2>
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => setLinks((prev) => prev.filter((item) => item.saved))}
            >
              Clear Unsaved
            </button>
          </div>
          {recentLinks.map((item) => (
            <div key={item.originalUrl} className="list-item">
              <div className="list-item-main" onClick={() => inspectUrl(item.originalUrl)}>
                <div className="list-item-title">{item.title}</div>
                <div className="list-item-sub">{item.subtitle}</div>
              </div>
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => toggleSaved(item.originalUrl)}
              >
                {item.saved ? "Saved" : "Save"}
              </button>
            </div>
          ))}
        </section>
      )}

      {toast && (
        <div className="toast" role="status" aria-live="polite">
          {toast}
        </div>
      )}
    </main>
  );
}
