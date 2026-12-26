# 0002. Kotlin with Jetpack Compose, Glance and Room, Android only

- Status: accepted
- Date: 2026-12-26
- Step: 1

## Context

The app targets Android only and is installed by hand on a few phones. The home screen widget is a core feature. The
owner knows TypeScript and React, and already maintains Tillroll in Kotlin.

## Options considered

1. Kotlin with Jetpack Compose, Glance for the widget and Room for storage.
2. Expo in TypeScript with `expo-widgets`, which supports a subset of components in Android widgets.
3. Kotlin with Compose Multiplatform, as in Tillroll, so iOS can follow.

## Decision

Option 1, approved by the owner on 2026-12-26. One Gradle module, `:app`. No multiplatform layer and no database
encryption. Versions start from Tillroll's `gradle/libs.versions.toml`.

## Consequences

The widget and the app share one process, one database and one colour rule. Adding iOS later means moving the domain
code to a multiplatform module, or a rewrite of the UI.
