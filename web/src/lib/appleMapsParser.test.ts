import { describe, expect, it } from "vitest";
import {
  buildGeoUri,
  buildGoogleMapsUrl,
  buildOpenStreetMapUrl,
  extractFirstAppleMapsUrl,
  parseAppleMapsUrl
} from "./appleMapsParser";

describe("AppleMapsUrlParser (Web)", () => {
  it("parses valid place URL with coordinates, name, address, and place-id", () => {
    const url =
      "https://maps.apple.com/place?name=Apple%20Park&address=One%20Apple%20Park%20Way%2C%20Cupertino%2C%20CA&coordinate=37.334900,-122.009020&place-id=I1234567890";
    const result = parseAppleMapsUrl(url);

    expect(result.isUsable).toBe(true);
    expect(result.type).toBe("PLACE");
    expect(result.resolutionStatus).toBe("PARSED");
    expect(result.name).toBe("Apple Park");
    expect(result.address).toBe("One Apple Park Way, Cupertino, CA");
    expect(result.placeId).toBe("I1234567890");
    expect(result.coordinates?.latitude).toBeCloseTo(37.3349, 4);
    expect(result.coordinates?.longitude).toBeCloseTo(-122.00902, 4);
  });

  it("parses coordinate-only URL without fabricating name or address", () => {
    const result = parseAppleMapsUrl("https://maps.apple.com/?ll=35.6762,139.6503");

    expect(result.type).toBe("COORDINATES");
    expect(result.name).toBeUndefined();
    expect(result.address).toBeUndefined();
    expect(result.coordinates?.latitude).toBeCloseTo(35.6762, 4);
  });

  it("parses directions URL with source, destination, and transport mode", () => {
    const result = parseAppleMapsUrl(
      "https://maps.apple.com/directions?source=San%20Francisco&destination=Golden%20Gate%20Bridge&mode=walking"
    );
    expect(result.type).toBe("DIRECTIONS");
    expect(result.source).toBe("San Francisco");
    expect(result.destination).toBe("Golden Gate Bridge");
    expect(result.transportMode).toBe("Walking");
  });

  it("detects maps.apple short links", () => {
    const result = parseAppleMapsUrl("https://maps.apple/p/AbCdEf12345");
    expect(result.type).toBe("SHORT_LINK");
    expect(result.resolutionStatus).toBe("SHORT_LINK_PENDING");
    expect(result.isUsable).toBe(true);
  });

  it("rejects out-of-range coordinates", () => {
    const result = parseAppleMapsUrl("https://maps.apple.com/?ll=95.5,-122.0&q=Invalid");
    expect(result.isUsable).toBe(false);
    expect(result.errorCode).toBe("INVALID_COORDINATES");
  });

  it("handles malformed percent encoding gracefully", () => {
    const result = parseAppleMapsUrl(
      "https://maps.apple.com/?q=100%25+Pure+%ZZ+Coffee&ll=37.7749,-122.4194"
    );
    expect(result.isUsable).toBe(true);
    expect(result.name).toContain("100%");
  });

  it("rejects spoofed domains, non-HTTPS, XSS schemes, and embedded credentials", () => {
    expect(
      parseAppleMapsUrl("https://maps.apple.com.evil.example/?ll=1,1").errorCode
    ).toBe("UNSUPPORTED_DOMAIN");
    expect(parseAppleMapsUrl("http://maps.apple.com/?ll=1,1").errorCode).toBe(
      "INSECURE_SCHEME"
    );
    expect(parseAppleMapsUrl("javascript:alert(1)").errorCode).toBe("INSECURE_SCHEME");
    expect(
      parseAppleMapsUrl("https://attacker@maps.apple.com/?ll=1,1").errorCode
    ).toBe("INVALID_URL_FORMAT");
  });

  it("extracts Apple Maps URL from shared chat text", () => {
    const extracted = extractFirstAppleMapsUrl(
      "Meet us here tonight: https://maps.apple.com/?ll=40.7128,-74.0060&q=Balthazar. See you!"
    );
    expect(extracted).toBe("https://maps.apple.com/?ll=40.7128,-74.0060&q=Balthazar");
  });

  it("builds compliant geo, Google Maps, and OpenStreetMap handoff URIs", () => {
    const parsed = parseAppleMapsUrl("https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park");
    expect(buildGeoUri(parsed)).toMatch(/^geo:37\.334900,-122\.009000/);
    expect(buildGoogleMapsUrl(parsed)).toMatch(
      /^https:\/\/www\.google\.com\/maps\/search\/\?api=1&query=/
    );
    expect(buildOpenStreetMapUrl(parsed)).toMatch(
      /^https:\/\/www\.openstreetmap\.org\/\?mlat=37\.334900&mlon=-122\.009000/
    );
  });
});
