# i² Prototype: Static Hosted Build

This document describes how the `i2-ide-prototype` application is built and verified for static hosting at [https://isquared.dev/prototype/](https://isquared.dev/prototype/).

---

## 1. Overview

The `i2-ide-prototype` application is developed locally as a standalone Vite application at the root (`/`). The public prototype is a **static file build** with no backend and no portfolio access gate. Upload `dist-hosted/web` so it is served at:

`https://isquared.dev/prototype/`

The build must:

1. Serve all HTML, scripts, CSS, fonts, and images from the base path `/prototype/`.
2. Avoid hardcoded localhost or loopback endpoints.
3. Exclude source maps, secret keys, development-only artifacts, or local database files.
4. Support page refreshes and direct navigation through client-side state handling.
5. Stay static. Sign-in is a local demo account in the browser. Nothing in this build calls a portfolio server or an access-code API.

---

## 2. Build Commands

From `apps/i2-ide-prototype`:

```bash
# Launch build: static files for https://isquared.dev/prototype/
node scripts/build-hosted.mjs --base /prototype/

# Same output, via the package script (default base is /prototype/)
pnpm build:hosted

# Hosted build with a tar archive for upload
pnpm build:hosted:archive

# Custom output directory
node scripts/build-hosted.mjs --base /prototype/ --out dist-hosted --archive
```

### Build Artifacts Produced

```text
dist-hosted/
├── web/                      <-- Static files to upload under /prototype/
│   ├── index.html            <-- Module script pointing to /prototype/assets/...
│   ├── assets/               <-- Minified JS, CSS, and hashed image assets
│   ├── robots.txt            <-- Disallow: /
│   └── (public assets)       <-- Static media loaded via assetUrl()
├── manifest.json             <-- Build metadata: git commit, dirty status, file count, sha256
├── provenance.json           <-- Source branch/commit and Pet preview provenance
├── SHA256SUMS                <-- Hashes of web/ and the metadata files (matches their final bytes)
├── isquared-web.tgz          <-- Optional tarball (produced with --archive)
└── isquared-web.tgz.sha256   <-- Archive hash, kept outside manifest.json so SHA256SUMS stays valid
```

---

## 3. Asset Path Resolution (`assetUrl`)

In development, assets in `public/assets/` can be accessed via `/assets/...`. Under `/prototype/`, requests to `/assets/...` hit the site root and fail.

All static asset references in source code use the `assetUrl()` helper located at `src/app/assetUrl.ts`:

```typescript
import { assetUrl } from "./assetUrl";

const heroImage = assetUrl("/assets/infie-form-mist.png");
```

- When running in dev mode (`vite dev`), `import.meta.env.BASE_URL` is `/`, resolving to `/assets/infie-form-mist.png`.
- When built with `--base /prototype/`, `import.meta.env.BASE_URL` is `/prototype/`, resolving to `/prototype/assets/infie-form-mist.png`.

The automated test `scripts/__tests__/source-asset-urls.test.mjs` scans all source files (`.tsx`, `.ts`, `.css`) and fails if any literal `"/assets/"` string is used without `assetUrl()`.

---

## 4. Automated Verification (`verifyHostedOutput`)

The build script automatically invokes `scripts/lib/verify-hosted-output.mjs` immediately after Vite finishes building. The verification asserts:

1. `index.html` exists and references scripts and stylesheets strictly under the chosen base (`/prototype/` for the launch build).
2. No source maps are bundled (`//# sourceMappingURL=` is forbidden).
3. No localhost or loopback URLs (`localhost`, `127.0.0.1`, `[::1]`) are bundled.
4. No sensitive secrets or tokens (e.g. `ISQUARED_BETA_CODE_PEPPER`, `scrypt$`) appear in client bundles.
5. No forbidden file extensions (`.map`, `.sqlite`, `.db`, `.env`, `.ts`) are placed in the output directory.

If any check fails, the build exits with code 1 and aborts archive generation.

---

## 5. Testing the Hosted Build

To run the automated tests for the hosted build tooling:

```bash
cd apps/i2-ide-prototype
pnpm test
```

This runs:

- `scripts/__tests__/hosted-build.test.mjs`: Tests base path normalization, including `/prototype/`, and `verifyHostedOutput` validations.
- `scripts/__tests__/source-asset-urls.test.mjs`: Scans the entire source tree to ensure no un-prefixed asset paths exist.

To check the launch bundle locally, build with `--base /prototype/`, serve `dist-hosted/web` under that prefix, and confirm scripts and styles load from `/prototype/assets/` with no requests to `/api` or `/iSquared/api`.

---

## 6. Hosted Prototype Capabilities and Limitations

Because this prototype is static files in a web browser:

1. **Static demonstration mode:**
   - The application runs entirely in the browser. There is no prototype backend.
   - Onboarding (Meet Infie), interactive Infie animations, the workspace, and project overview run locally.
   - Sign-in creates a demo account in that browser's `localStorage`. The password is not stored. Nothing is sent to a server for sign-in.
   - The Android simulator opens a labeled simulated preview. It does not call `/api/simulator`.

2. **Desktop and local file access:**
   - Actual local filesystem changes, native compilers, or local Docker/CLI tools need the desktop runtime of Mr. DJ's Dev Suite.
   - Pricing on screen is illustrative. The $0, $100, and $500 tiers are shown so the product shape is visible. Nothing is for sale in this prototype, and the prototype does not charge a card.

3. **Feedback:**
   - Session completion rating and feedback can be posted to the i² feedback inbox.
   - The main menu also links to [https://isquared.dev/feedback/](https://isquared.dev/feedback/).
