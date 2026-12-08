# Apple Maps Bridge — Web Deployment Guide

## Overview
The web application lives in `web/` and is built with **Vite + React + TypeScript**. It runs completely client-side with zero backend dependencies, zero scraping, and strict HTTPS-only Apple Maps URL parsing.

---

## Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `VITE_APPLE_MAPS_TOKEN` | No | `AWAITING_APPLE_DEVELOPER_TOKEN` | Optional Apple MapKit JS JWT for read-only interactive map previews. When unset or set to `AWAITING_APPLE_DEVELOPER_TOKEN`, the app cleanly shows an *Awaiting Credentials* status and routes users to Google Maps, OpenStreetMap, `geo:`, or Apple Maps Web. |

Never commit `.env` or `.env.local` files containing real tokens. Use `web/.env.example` as a template.

---

## Local Build & Verification

```bash
cd web
npm ci
npm run lint
npm test
npm run build
```

Production build output is written to `web/dist/`.

---

## Deploying to Vercel

### Option 1: Vercel Dashboard (Recommended)
1. Import `https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge` in Vercel.
2. Set **Root Directory** to `web`.
3. Vercel automatically detects `web/vercel.json`:
   - **Build Command:** `npm run build`
   - **Output Directory:** `dist`
   - **Framework Preset:** `Vite`
4. (Optional) Add `VITE_APPLE_MAPS_TOKEN` in **Project Settings -> Environment Variables**.
5. Click **Deploy**.

### Option 2: Vercel CLI
```bash
cd web
npx vercel --prod
```

Security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`) and SPA rewrites are preconfigured in `web/vercel.json`.
