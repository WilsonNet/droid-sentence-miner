# Droid Sentence Miner — website

Marketing site and documentation for [Droid Sentence Miner](https://github.com/WilsonNet/droid-sentence-miner).

- **Live:** <https://wilsonnet.github.io/droid-sentence-miner/>
- **Docs:** <https://wilsonnet.github.io/droid-sentence-miner/docs/>

## Stack

- [Astro 7](https://astro.build/) — static output.
- [Starlight](https://starlight.astro.build/) — documentation theme and search.
- [Tailwind CSS v4](https://tailwindcss.com/) — landing page, via `@tailwindcss/vite` (no config file).
- [Biome 2](https://biomejs.dev/) — formatter and linter, all rules and nursery enabled.
- TypeScript — Astro `strictest` preset plus `noUncheckedIndexedAccess`,
  `exactOptionalPropertyTypes`, `noPropertyAccessFromIndexSignature`, `noUncheckedSideEffectImports`
  and `verbatimModuleSyntax`.

Biome runs with `--error-on-warnings`. Exceptions are deliberate and live in `biome.json`: Astro
template false positives (`noUnusedVariables`, `noUnusedImports`, `noUnresolvedImports`), the
`package.json` sorter (a Biome 2.6 write hang), the reduced-motion `!important` block, design-number
data in the landing page, and a Baseline target of _newly available_ rather than _widely available_.

## Develop

```bash
pnpm install
pnpm dev
```

Open <http://localhost:4321/droid-sentence-miner/>. The docs are under `/docs/`.

## Verify

```bash
pnpm check       # astro check + biome check --error-on-warnings
pnpm check:fix   # apply safe Biome fixes
pnpm build       # static output in dist/
```

`package.json` asks for Node ≥ 24 and pnpm ≥ 12 (CI uses Node 24, pnpm 12.15.0; Astro 7 itself needs
≥ 22.23). On the Mac put `/opt/homebrew/opt/node@26/bin` first on `PATH`; an asdf `pnpm` shim may
still run an older Node ("Please upgrade Node.js"), so use `npx -y pnpm@12.15.0 build` or run
`node node_modules/astro/bin/astro.mjs check|build|dev` directly. If the
build fails with "Cannot find native binding" (`@bruits/satteri-darwin-arm64`), run
`pnpm install --force --frozen-lockfile`. Check pages with `astro dev` (URLs need the trailing
slash) and headless Chrome; its window is at least 500 px wide.

```bash
```

`pnpm check` must pass before pushing. The GitHub workflow runs the same command and deploys
`site/dist` to GitHub Pages on every push that touches `site/`.

## Layout

```
src/pages/index.astro              landing page
src/pages/<feature>.astro          feature pages (public-library, ebook-reader, manga-reader, video-player, games-and-video)
src/layouts/FeatureLayout.astro    feature page shell: breadcrumbs, hero, FAQ (FAQPage JSON-LD), related pages
src/pages/news/                    news: the list and one page per post
src/content/news/*.md              the posts, one per release worth telling
src/components/NewsFeature.astro   a post as a section (landing page, news list, post page)
src/lib/features.ts                the feature pages list (header, footer, landing grid, related cards)
src/lib/library.ts                 public library numbers, read from app/src/main/assets/library/*.json
src/layouts/BaseLayout.astro       head, SEO, analytics-free scripts
src/components/                    header, footer, phone mockup, icons
src/content/docs/docs/             Starlight docs (all pages under /docs/)
src/styles/landing.css             Tailwind theme + landing animations
src/styles/starlight.css           docs theme
src/assets/screenshots/            optimized at build
public/media/                      demo MP4s and posters
public/og.png                      Open Graph image
```

## Deployment

`.github/workflows/site.yml` builds and deploys on pushes to `main`. The repository's Pages
source must be **GitHub Actions**. Astro is configured with:

```ts
site: "https://wilsonnet.github.io";
base: "/droid-sentence-miner";
```

All internal links go through `src/lib/url.ts` (`withBase`) or Starlight's link handling. If the
repository or custom domain changes, update `site`, `base`, `public/robots.txt`, the manifest and
the workflow together.

## Content rules

- Big features get their own page (SEO: one topic, one title and description, FAQ JSON-LD). Add the
  page to `src/lib/features.ts` and it shows up in the header, footer, landing grid and the other
  pages' related cards.
- News: one Markdown file per post in `src/content/news/` (fields in `src/content.config.ts`). The newest
  post is also the landing page's pill and feature section, so a release needs no landing edit. `draft: true`
  shows a post in `pnpm dev` only; publishing means removing it and setting `date` and `version`. Say what
  the user can do now, from `CHANGELOG.md`; fixes and small changes stay in the changelog. Biome skips this
  folder: its Markdown formatter breaks the front matter.
- Library numbers are never typed by hand: `src/lib/library.ts` imports the app's catalogs.

- The landing page must stay truthful to `README.md`; numbers come from measured runs.
- Screenshots and demo videos are shared with the README. Refresh them with the
  `dsm-promo-media` skill, then update both copies.
- Keep the docs in `src/content/docs/docs/`; the site is English and uses relative links inside
  the docs collection so the GitHub Pages base path keeps working.
