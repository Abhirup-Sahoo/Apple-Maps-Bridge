export type AppleMapsLinkType =
  | "PLACE"
  | "SEARCH"
  | "DIRECTIONS"
  | "FRAME"
  | "COORDINATES"
  | "SHORT_LINK"
  | "UNKNOWN";

export type ResolutionStatus =
  | "PARSED"
  | "SHORT_LINK_PENDING"
  | "INVALID"
  | "UNSUPPORTED";

export type AppleMapsErrorCode =
  | "EMPTY_INPUT"
  | "INVALID_URL_FORMAT"
  | "INSECURE_SCHEME"
  | "UNSUPPORTED_DOMAIN"
  | "INVALID_COORDINATES";

export interface GeoCoordinates {
  latitude: number;
  longitude: number;
}

export interface AppleMapsParseResult {
  provider: "apple_maps";
  type: AppleMapsLinkType;
  originalUrl: string;
  coordinates?: GeoCoordinates;
  name?: string;
  address?: string;
  source?: string;
  destination?: string;
  placeId?: string;
  zoom?: number;
  mapType?: string;
  transportMode?: string;
  resolutionStatus: ResolutionStatus;
  errorCode?: AppleMapsErrorCode;
  errorMessage?: string;
  warnings: string[];
  isUsable: boolean;
  displayTitle: string;
}

const ALLOWED_HOSTS = new Set(["maps.apple.com", "maps.apple"]);
const SHORT_LINK_HOSTS = new Set(["maps.apple"]);
const URL_REGEX = /https:\/\/maps\.apple(?:\.com)?(?:\/[^\s<>"{}|\\^`[\]]*)?/i;

export function extractFirstAppleMapsUrl(sharedText?: string | null): string | null {
  if (!sharedText || !sharedText.trim()) return null;
  const trimmed = sharedText.trim();
  if (trimmed.toLowerCase().startsWith("https://") && !trimmed.includes(" ")) {
    return trimTrailingPunctuation(trimmed);
  }
  const match = trimmed.match(URL_REGEX);
  return match ? trimTrailingPunctuation(match[0]) : null;
}

function trimTrailingPunctuation(raw: string): string {
  let result = raw;
  const trailingChars = new Set([".", ",", ")", "]", ";", "!", "?"]);
  while (result.length > 0 && trailingChars.has(result[result.length - 1])) {
    if (result[result.length - 1] === ")") {
      const opens = (result.match(/\(/g) ?? []).length;
      const closes = (result.match(/\)/g) ?? []).length;
      if (opens >= closes) break;
    }
    result = result.slice(0, -1);
  }
  return result;
}

export function safeUrlDecode(value: string): string {
  if (!value) return "";
  const plusAsSpace = value.replace(/\+/g, " ");
  try {
    return decodeURIComponent(plusAsSpace);
  } catch {
    const sanitized = plusAsSpace.replace(/%(?![0-9A-Fa-f]{2})/g, "%25");
    try {
      return decodeURIComponent(sanitized);
    } catch {
      return plusAsSpace;
    }
  }
}

export function parseQueryParameters(rawQuery: string): Record<string, string> {
  const cleaned = rawQuery.startsWith("?") ? rawQuery.slice(1) : rawQuery;
  if (!cleaned) return {};
  const result: Record<string, string> = {};
  for (const pair of cleaned.split("&")) {
    if (!pair) continue;
    const idx = pair.indexOf("=");
    const rawKey = idx >= 0 ? pair.slice(0, idx) : pair;
    const rawVal = idx >= 0 ? pair.slice(idx + 1) : "";
    const key = safeUrlDecode(rawKey).trim().toLowerCase();
    const val = safeUrlDecode(rawVal).trim();
    if (key && !(key in result)) {
      result[key] = val;
    }
  }
  return result;
}

export function parseCoordinates(raw?: string | null): GeoCoordinates | null {
  if (!raw || !raw.trim()) return null;
  const parts = raw.split(",");
  if (parts.length !== 2) return null;
  const lat = Number(parts[0].trim());
  const lon = Number(parts[1].trim());
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return null;
  if (lat < -90 || lat > 90 || lon < -180 || lon > 180) return null;
  return { latitude: lat, longitude: lon };
}

export function formatDecimalCoords(coords: GeoCoordinates): string {
  return `${coords.latitude.toFixed(6)}, ${coords.longitude.toFixed(6)}`;
}

export function formatDmsCoords(coords: GeoCoordinates): string {
  const toDms = (value: number, posHem: string, negHem: string) => {
    const hem = value >= 0 ? posHem : negHem;
    const abs = Math.abs(value);
    const deg = Math.floor(abs);
    const minFloat = (abs - deg) * 60;
    const min = Math.floor(minFloat);
    const sec = ((minFloat - min) * 60).toFixed(1).padStart(4, "0");
    return `${deg}°${String(min).padStart(2, "0")}'${sec}"${hem}`;
  };
  return `${toDms(coords.latitude, "N", "S")} ${toDms(coords.longitude, "E", "W")}`;
}

export function parseAppleMapsUrl(rawInput?: string | null): AppleMapsParseResult {
  const original = (rawInput ?? "").trim();
  if (!original) {
    return invalidResult(
      original,
      "INVALID",
      "EMPTY_INPUT",
      "Enter or paste an Apple Maps link to inspect."
    );
  }

  if (original.length > 4096) {
    return invalidResult(
      original.slice(0, 256),
      "INVALID",
      "INVALID_URL_FORMAT",
      "URL exceeds the maximum supported length."
    );
  }

  for (let i = 0; i < original.length; i++) {
    const code = original.charCodeAt(i);
    if (code < 0x20 || code === 0x7f) {
      return invalidResult(
        original,
        "INVALID",
        "INVALID_URL_FORMAT",
        "URL contains invalid control characters."
      );
    }
  }

  let parsedUrl: URL;
  try {
    parsedUrl = new URL(original);
  } catch {
    return invalidResult(
      original,
      "INVALID",
      "INVALID_URL_FORMAT",
      "This does not appear to be a valid web URL."
    );
  }

  const scheme = parsedUrl.protocol.replace(":", "").toLowerCase();
  if (scheme !== "https") {
    return invalidResult(
      original,
      "INVALID",
      "INSECURE_SCHEME",
      scheme === "http"
        ? "Only HTTPS Apple Maps links are supported for security."
        : `Unsupported URL scheme (${scheme || "missing"}). Use an https:// Apple Maps link.`
    );
  }

  if (parsedUrl.username || parsedUrl.password) {
    return invalidResult(
      original,
      "INVALID",
      "INVALID_URL_FORMAT",
      "URLs containing embedded user credentials are not allowed."
    );
  }

  if (parsedUrl.port && parsedUrl.port !== "443") {
    return invalidResult(
      original,
      "UNSUPPORTED",
      "UNSUPPORTED_DOMAIN",
      "Custom ports are not supported for Apple Maps links."
    );
  }

  const host = parsedUrl.hostname.toLowerCase();
  if (!ALLOWED_HOSTS.has(host)) {
    return invalidResult(
      original,
      "UNSUPPORTED",
      "UNSUPPORTED_DOMAIN",
      `Unsupported domain (${host || "unknown"}). Supported domains: maps.apple.com and maps.apple.`
    );
  }

  const normalizedPath = (parsedUrl.pathname.replace(/\/+$/, "") || "/").toLowerCase();
  const queryParams = parseQueryParameters(parsedUrl.search);
  const warnings: string[] = [];

  if (SHORT_LINK_HOSTS.has(host) || normalizedPath.startsWith("/p/")) {
    return {
      provider: "apple_maps",
      type: "SHORT_LINK",
      originalUrl: original,
      resolutionStatus: "SHORT_LINK_PENDING",
      warnings: [
        "Shortened Apple Maps link detected. Browsers cannot follow cross-origin redirects for maps.apple directly; use Open Original Link or the Android app to resolve."
      ],
      isUsable: true,
      displayTitle: "Apple Maps Short Link"
    };
  }

  const coordCandidates = [
    queryParams["coordinate"],
    queryParams["ll"],
    queryParams["center"],
    queryParams["sll"]
  ].filter((v): v is string => Boolean(v));

  let parsedCoordinates: GeoCoordinates | undefined;
  let hadInvalidCoordinates = false;

  for (const candidate of coordCandidates) {
    const coords = parseCoordinates(candidate);
    if (coords) {
      parsedCoordinates = coords;
      break;
    } else {
      hadInvalidCoordinates = true;
    }
  }

  if (hadInvalidCoordinates && !parsedCoordinates) {
    return invalidResult(
      original,
      "INVALID",
      "INVALID_COORDINATES",
      "Geographic coordinates in this URL are invalid or out of range (latitude -90..90, longitude -180..180)."
    );
  }

  const name = firstNonBlank(queryParams["name"], queryParams["q"], queryParams["query"]);
  const address = firstNonBlank(queryParams["address"], queryParams["near"]);
  const source = firstNonBlank(queryParams["source"], queryParams["saddr"]);
  const destination = firstNonBlank(queryParams["destination"], queryParams["daddr"]);
  const placeId = firstNonBlank(
    queryParams["place-id"],
    queryParams["auid"],
    queryParams["lsp"]
  );

  const rawZoom = queryParams["z"] ? Number(queryParams["z"]) : undefined;
  const zoom =
    rawZoom !== undefined && Number.isFinite(rawZoom) && rawZoom >= 0 && rawZoom <= 24
      ? rawZoom
      : undefined;

  const mapType = normalizeMapType(queryParams["t"]);
  const transportMode = normalizeTransportMode(
    firstNonBlank(queryParams["mode"], queryParams["dirflg"])
  );

  let linkType: AppleMapsLinkType = "UNKNOWN";
  if (normalizedPath === "/directions" || Boolean(source) || Boolean(destination)) {
    linkType = "DIRECTIONS";
  } else if (normalizedPath === "/place") {
    linkType = "PLACE";
  } else if (normalizedPath === "/search") {
    linkType = "SEARCH";
  } else if (normalizedPath === "/frame") {
    linkType = "FRAME";
  } else if (Boolean(placeId) || (Boolean(name) && Boolean(parsedCoordinates))) {
    linkType = "PLACE";
  } else if (Boolean(name) && Boolean(address)) {
    linkType = "PLACE";
  } else if (Boolean(parsedCoordinates) && !name && !address) {
    linkType = "COORDINATES";
  } else if (Boolean(name)) {
    linkType = "SEARCH";
  } else if (Boolean(address)) {
    linkType = "PLACE";
  }

  if (!parsedCoordinates) {
    warnings.push(
      "No explicit coordinates were included in this link. Navigation handoff will use the destination query or address."
    );
  }
  if (linkType === "UNKNOWN" && Object.keys(queryParams).length === 0) {
    warnings.push("This link points to Apple Maps without specific location parameters.");
  }

  const displayTitle =
    name ||
    destination ||
    address ||
    (parsedCoordinates ? formatDecimalCoords(parsedCoordinates) : "Apple Maps Destination");

  return {
    provider: "apple_maps",
    type: linkType,
    originalUrl: original,
    coordinates: parsedCoordinates,
    name,
    address,
    source,
    destination,
    placeId,
    zoom,
    mapType,
    transportMode,
    resolutionStatus: "PARSED",
    warnings,
    isUsable: true,
    displayTitle
  };
}

export function buildGeoUri(result: AppleMapsParseResult): string | null {
  const label = result.name || result.destination || result.address;
  if (result.coordinates) {
    const latLon = `${result.coordinates.latitude.toFixed(6)},${result.coordinates.longitude.toFixed(6)}`;
    return label
      ? `geo:${latLon}?q=${encodeURIComponent(`${latLon}(${label})`)}`
      : `geo:${latLon}?q=${latLon}`;
  }
  return label ? `geo:0,0?q=${encodeURIComponent(label)}` : null;
}

export function buildGoogleMapsUrl(result: AppleMapsParseResult): string | null {
  const label = result.name || result.destination || result.address;
  if (result.coordinates) {
    const latLon = `${result.coordinates.latitude.toFixed(6)},${result.coordinates.longitude.toFixed(6)}`;
    return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(latLon)}`;
  }
  return label
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(label)}`
    : null;
}

export function buildOpenStreetMapUrl(result: AppleMapsParseResult): string | null {
  const label = result.name || result.destination || result.address;
  if (result.coordinates) {
    const lat = result.coordinates.latitude.toFixed(6);
    const lon = result.coordinates.longitude.toFixed(6);
    const zoom = Math.min(19, Math.max(3, Math.round(result.zoom ?? 16)));
    return `https://www.openstreetmap.org/?mlat=${lat}&mlon=${lon}#map=${zoom}/${lat}/${lon}`;
  }
  return label
    ? `https://www.openstreetmap.org/search?query=${encodeURIComponent(label)}`
    : null;
}

function firstNonBlank(...values: Array<string | undefined>): string | undefined {
  return values.find((v) => v !== undefined && v.trim().length > 0);
}

function normalizeMapType(raw?: string): string | undefined {
  switch (raw?.toLowerCase()) {
    case "m":
      return "Standard";
    case "k":
      return "Satellite";
    case "h":
      return "Hybrid";
    case "r":
      return "Transit";
    default:
      return undefined;
  }
}

function normalizeTransportMode(raw?: string): string | undefined {
  switch (raw?.toLowerCase()) {
    case "d":
    case "driving":
      return "Driving";
    case "w":
    case "walking":
      return "Walking";
    case "r":
    case "transit":
      return "Transit";
    case "c":
    case "cycling":
      return "Cycling";
    default:
      return undefined;
  }
}

function invalidResult(
  originalUrl: string,
  status: ResolutionStatus,
  errorCode: AppleMapsErrorCode,
  errorMessage: string
): AppleMapsParseResult {
  return {
    provider: "apple_maps",
    type: "UNKNOWN",
    originalUrl,
    resolutionStatus: status,
    errorCode,
    errorMessage,
    warnings: [],
    isUsable: false,
    displayTitle: "Invalid Link"
  };
}
