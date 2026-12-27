# Website

The static site at https://cef62.github.io/habit-tracker/, built with Astro like the ones of hop and velo.
`.github/workflows/pages.yml` publishes it after a merge to `main`.

```bash
cd site
pnpm install
pnpm dev
```

The pictures in `src/assets/screens/` are drawn by the app's own code with made-up counts. After a change to the look of
the app, draw them again from the root of the repository:

```bash
SITE_SCREENS=$PWD/site/src/assets/screens ./gradlew testDebugUnitTest --tests '*SiteScreens' --rerun
```

`src/assets/rubik.woff2` is the app's `rubik.ttf` cut down to Latin letters with the `subset-font` npm package.
