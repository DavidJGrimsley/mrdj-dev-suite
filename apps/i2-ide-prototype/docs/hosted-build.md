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

To check the launch bundle locally, build with `--base /prototype/`, serve `dist-hosted/web` under that prefix, and confirm scripts and styles load from `/prototype/assets/` with no requests to `/api` or `/iSquared/*`.

---

## 6. Hosted Prototype Capabilities and Limitations

Because this prototype is static files in a web browser:

1. **Static demonstration mode:**
   - The application runs entirely in the browser. There is no prototype backend.
   - Onboarding (Meet Infie), interactive Infie animations, the workspace, and project overview run locally.
   - Sign-in creates a demo account in that browser's `localStorage`. The password is not stored. Nothing is sent to a server for sign-in.
   - The Android simulator opens a labeled simulated preview. It does not call `/api/simulator`.
   - The Emulators web pane shows a labeled demo of Pet Show and Tell when the web export is not in the build. Retry stays on that demo and does not request a URL. See section 7.

2. **Desktop and local file access:**
   - Actual local filesystem changes, native compilers, or local Docker/CLI tools need the desktop runtime of Mr. DJ's Dev Suite.
   - Pricing on screen is illustrative. The $0, $100, and $500 tiers are shown so the product shape is visible. Nothing is for sale in this prototype, and the prototype does not charge a card.

3. **Feedback:**
   - Session completion rating and feedback can be posted to the i² feedback inbox.
   - The main menu also links to [https://isquared.dev/feedback/](https://isquared.dev/feedback/).

---

## 7. Pet Show and Tell web preview (handoff)

The Emulators web pane does not build Pet Show and Tell. It only displays a static Expo web export when that export is already on disk.

### Where `/iSquared/preview/...` comes from

This repository does not contain the Pet app and does not run `expo export`.

`scripts/lib/local-preview-servers.mjs` (`resolvePetPreviewDirs`) looks for prebuilt directories and, in `vite dev` only, serves them at:

- `/iSquared/preview/pet-show-and-tell/v1`
- `/iSquared/preview/pet-show-and-tell/v2`

Those mounts match the base path the historical exports were built for. The plugin does not create the files. It looks here, in order:

1. `ISQUARED_PET_V1_DIR` / `ISQUARED_PET_V2_DIR`, or `ISQUARED_PET_PREVIEW_DIR` for v1, or `--pet-v1` / `--pet-v2` on `build-hosted`
2. `{workspaceRoot}/generated/pet-add-comments-2026-11-16/pet/v1/web` and `.../v2/web`
3. v1 fallback: `{workspaceRoot}/../pet-show-and-tell/dist-web/web`

`workspaceRoot` is three directories above `apps/i2-ide-prototype`. On a normal checkout of this repo that is the parent of the repo, not `../generated` beside the repo.

The app that produces the export is the separate repository [pet-show-and-tell](https://github.com/DavidJGrimsley/pet-show-and-tell). `scripts/export-web.mjs` (`npm run export:web`) runs `expo export --platform web` with `PET_WEB_BASE_PATH` and writes `dist-web/web` plus `dist-web/manifest.json`. That output is not committed.

[DavidsPortfolio](https://github.com/DavidJGrimsley/DavidsPortfolio) does not generate the preview. `server.js` mounts `scripts/isquared-beta` at `/iSquared` when the beta pepper is set. `scripts/isquared-beta/routes.cjs` (`resolvePrototypeFile` / `sendPrototypeFile`) sends a file from `config.webDir` (`ISQUARED_BETA_WEB_DIR`, default `{portfolio}/iSquared-beta/web`). So `/iSquared/preview/pet-show-and-tell/v1/index.html` is a static file at `{webDir}/preview/pet-show-and-tell/v1/index.html` that was uploaded with the prototype. It is not a build step or a route that creates the export.

Those directories are not in this checkout, so this hosted build cannot reproduce the export. The web pane shows a labeled demo and does not call `/iSquared/*`.

### Files needed to turn the demo into the real preview

For each of v1 and v2, an Expo web export directory that contains at least:

- `index.html` whose `src` and `href` URLs sit under `/prototype/preview/pet-show-and-tell/v1/` or `.../v2/` (absolute paths; `verifyHostedOutput` rejects anything else)
- `metadata.json` (the probe the pane fetches before mounting the iframe)

Build them from pet-show-and-tell, one export per version, with the hosted base (the version is part of the path):

```bash
PET_WEB_BASE_PATH=/prototype/preview/pet-show-and-tell/v1/ npm run export:web
PET_WEB_BASE_PATH=/prototype/preview/pet-show-and-tell/v2/ npm run export:web
```

v1 and v2 are different source trees (the baseline app, then the comments version). Each command writes `dist-web/web`. Copy that directory, and keep the sibling `dist-web/manifest.json` beside it so provenance can be recorded.

Place the directories where this build already copies them:

```text
--pet-v1 <path-to-v1-web> --pet-v2 <path-to-v2-web>
```

or, without flags, at:

```text
{workspaceRoot}/generated/pet-add-comments-2026-11-16/pet/v1/web
{workspaceRoot}/generated/pet-add-comments-2026-11-16/pet/v2/web
```

Then run `node scripts/build-hosted.mjs --base /prototype/`. When both `index.html` and `metadata.json` exist, the script sets `VITE_PET_WEB_PREVIEW=1` before Vite runs and copies the trees to:

```text
dist-hosted/web/preview/pet-show-and-tell/v1/
dist-hosted/web/preview/pet-show-and-tell/v2/
```

The pane then loads `{base}preview/pet-show-and-tell/{v1|v2}/index.html` (for this launch build, `/prototype/preview/pet-show-and-tell/v1/index.html`). Exports built for `/iSquared/preview/...` will fail the hosted URL check and must be re-exported with the `/prototype/preview/...` base. An export built only for `/iSquared/` must not be dropped into this output.
