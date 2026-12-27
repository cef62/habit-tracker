# 0006 · A static Astro website in `site/`

- Status: accepted
- Date: 2026-12-27

## Context

The owner asked for a static website that presents the app, following those of hop and velo. GitHub Pages is set to
publish from a GitHub Action.

## Options considered

- Plain HTML files: no tools, but the header, the light and dark pictures and the asset names would be kept by hand.
- Astro, as in hop and velo: the same structure and workflow in all three projects, at the cost of npm packages.

## Decision

Astro, with everything in `site/` including its `package.json`, so the Android build does not know about it. Pictures
come from the app's own code with made-up data (`SiteScreens`), never from a phone. There is no download button and no
changelog page: the app has no releases.

## Consequences

- The app's quality gate does not build the site. The Pages workflow builds it on each PR that touches it.
- A change to the look of the app needs the pictures drawn again by hand (`site/README.md`).
- Dependabot also watches the npm packages.
