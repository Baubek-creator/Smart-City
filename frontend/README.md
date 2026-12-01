# Smart Shymkent — Frontend

React 18 + TypeScript + Vite SPA, PWA-enabled. Implements the full auth flow (roadmap
Phase 3) plus a page each for all 10 mini-projects (see `/CONTINUATION.md` at the repo
root for the full mapping). `npm run build` (`tsc -b && vite build`) and `npm run lint`
(oxlint) both pass clean as of this pass.

## Run locally

```bash
npm install
npm run dev        # http://localhost:5173, proxies /api to VITE_DEV_API_PROXY_TARGET
```

Copy `env.example.txt` to `.env` first if you need to point at a non-default backend URL.

## Build

```bash
npm run build       # tsc -b && vite build -> dist/
npm run lint         # oxlint
npm run format:check # prettier --check
```

## What's implemented

- `CitizenLayout` / `StaffLayout` with role-based routing and route guards
  (`src/components/RouteGuards.tsx`).
- i18n: kk/ru/en, complete for every screen listed below (`src/i18n/`).
- Axios API client with in-memory access token + httpOnly-cookie refresh + silent
  401-retry (`src/api/client.ts`, `src/api/tokenStore.ts`).
- Full auth UI: login (incl. MFA), register, forgot/reset password, MFA setup.
- One page per mini-project, each wired to its real backend endpoints (see
  `src/routes/AppRoutes.tsx` for the full route list):
  `features/complaints/` (submit, track, my complaints, staff queue),
  `features/map/` (GIS map, shared by citizen and staff views),
  `features/ai-assistant/` (chatbot),
  `features/dashboard/` (analytics + AI forecast),
  `features/tasks/` (поручения queue, assign/status/comments),
  `features/appointments/` (booking + staff slot management),
  `features/fleet/` (GPS monitoring map),
  `features/opendata/` (open data catalog).
- A shared, dependency-free SVG map component (`components/SimpleMap.tsx`) used by both
  the GIS map and the fleet map — no Leaflet/Mapbox, works offline.

## Not implemented yet

`features/admin/` (Phase 13, full user/role administration UI) — the one remaining
"Coming soon" placeholder in `AppRoutes.tsx`. See CONTINUATION.md for why.
