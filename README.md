# DesignReviewKit for Android

Capture, annotate, measure, inspect fonts, and export design feedback — from inside your Android app.

The Android port of the iOS DesignReviewKit: same product, same invariants, native Android internals.

<p align="center">
  <img src="Assets/home.png" width="156" alt="Demo app before entering review mode" />
  <img src="Assets/annotate.png" width="156" alt="Annotation canvas with a severity-colored rectangle, resize handles, and action bar" />
  <img src="Assets/comment.png" width="156" alt="Comment sheet with severity picker recoloring the pending rectangle live" />
  <img src="Assets/measure.png" width="156" alt="Measurement mode showing spacing between elements in dp" />
  <img src="Assets/typography.png" width="156" alt="Typography mode resolving a tapped text element to design-token names" />
  <img src="Assets/export.png" width="156" alt="Generated PDF report preview with share" />
</p>

## Overview

DesignReviewKit lets designers flag UI issues where they see them. A trigger in the
host app freezes the current screen into a capture; the designer draws rectangles
over problem areas, attaches severity-rated commentary to each, and repeats across
as many screens as the review needs. The session ends in a shareable PDF report —
one page per issue, with the annotated screenshot beside the comment.

The library owns the entire flow after the trigger. The host app contributes three
lines: create an inspector, inject it, and call `beginCapture(activity)` when the
designer asks for it.

## Features

- **Frozen-screenshot annotation** — drag to draw rectangles, move and resize them
  with 8 handles. Every annotation carries a comment by construction: the comment
  sheet appears the moment a rectangle is drawn, and cancelling it removes the
  rectangle.
- **Severity-driven visuals** — Low / Medium / High recolor the annotation live
  and drive the report's legend. Issue numbers are derived from creation order
  across the whole session, so deleting one renumbers the rest automatically.
- **Multi-screen sessions** — close the inspector, navigate the app, trigger it
  again; screens accumulate into one session with a thumbnail strip. Screens left
  without annotations evaporate, and a session whose screens are all empty ends
  itself.
- **Measurement mode** — drag to read distances in true screenshot dp, with
  endpoints snapping to real element edges (recorded from both the classic View
  hierarchy and the Compose semantics tree at capture time — hairline dividers
  included) and a red guide that lights up along the snapped edge. Long-press an
  element for a menu and read its spacing to every neighbor at once.
- **Typography mode** — tap any text element to read the font it actually
  rendered with: family, size in sp, and color (swatch + hex), one row per styled
  run. Classic `TextView`s (including per-span runs) and Compose `Text` are both
  covered. A copy affordance carries `Face · size · #hex — "text"` straight into
  an annotation comment. Hosts can map readings to their own design-token names
  (`headingM · brandBlue`) by supplying a `DesignTokenResolver` in the inspector's
  configuration. Compose text is read through the public semantics tree — no
  reflection, no internal APIs beyond the `RootForTest`-named (but public and
  stable-shipped) semantics entry point.
- **PDF reports** — landscape A4: a cover page with app, device, and severity
  metadata, then one page per issue with the full screenshot (siblings ghosted)
  beside the commentary; long comments paginate. Annotations render vectorially,
  crisp at any zoom. Preview in-app, share anywhere via the system share sheet.

## Getting Started

Create one `DesignInspector` at the composition root and inject it — there is no
shared instance; the host owns the lifecycle:

```kotlin
class MyApplication : Application() {
    lateinit var inspector: DesignInspector
        private set

    override fun onCreate() {
        super.onCreate()
        inspector = DesignInspector(
            DesignInspectorConfiguration(tokenResolver = MyDesignTokens),
        )
    }
}
```

Wire any trigger — shake, debug menu, toolbar button — to begin a capture:

```kotlin
inspector.beginCapture(activity)
```

Compose hosts can install the inspector for descendants and grab a ready-made
trigger anywhere below:

```kotlin
setContent {
    DesignInspectorHost(inspector) { AppContent() }
}

// In any toolbar/menu composable:
val triggerReview = rememberInspectorTrigger()
```

The optional `ShakeDetector` provides the classic reviewer gesture:

```kotlin
private val shakeDetector = ShakeDetector(this) { inspector.beginCapture(this) }
override fun onResume() { super.onResume(); shakeDetector.start() }
override fun onPause() { shakeDetector.stop(); super.onPause() }
```

Gate the trigger to internal builds; the library ships inert when
`DesignInspectorConfiguration(isEnabled = false)` is passed. View-only hosts can
also consume the module with `debugImplementation` — note the AAR brings Compose
in transitively (roughly 1.5–3 MB post-R8 for a host with no other Compose usage).

## Using it in your own project

The kit is a plain Gradle library module — no artifact repository needed.

**1. Copy the module in.** Clone this repo and copy the `designreviewkit/`
folder into the root of your project.

**2. Register it** in your `settings.gradle.kts`:

```kotlin
include(":designreviewkit")
```

**3. Depend on it** from your app module:

```kotlin
dependencies {
    implementation(project(":designreviewkit"))
    // …or keep it out of release builds entirely:
    // debugImplementation(project(":designreviewkit"))
}
```

**4. Create and inject one inspector** at your composition root (see
[Getting Started](#getting-started) above), and wire any trigger to
`inspector.beginCapture(activity)`. That's the whole integration.

**Requirements:** minSdk 26, compileSdk 36, Kotlin 2.x with the Compose
compiler plugin available on the classpath (the module applies
`org.jetbrains.kotlin.plugin.compose`; a version catalog entry for it in the
host project is enough). Host UI can be Compose, classic Views, or a mix —
inspection covers both.

**Shipping guidance:** gate your trigger to internal builds, or pass
`DesignInspectorConfiguration(isEnabled = false)` in release so the kit ships
inert. If your release build must carry zero extra bytes, use
`debugImplementation` and guard call sites.

## Repository Layout

| Path | Contents |
|---|---|
| `designreviewkit/` | The library module — add this to your project |
| `demo/` | Demo app: showcase profile card, settings screen, classic-View screen, shake + toolbar + broadcast triggers |
| `designreviewkit/src/test/` | JVM unit tests for the session model, geometry, spacing calculator, state derivation, and view-model flows |

## Behavior notes & platform differences vs iOS

- **dp is the Android analog of iOS points**: measurements read in dp, text sizes
  in sp. Annotation geometry is stored normalized (0…1), so it is unit-agnostic.
- **Rotation suspends the overlay**: the session survives; re-trigger to continue.
- **Classic `Typeface` face names**: Android exposes no public face name on a
  `Typeface`, so View-tier readings degrade to a family-class guess
  (`sans-serif`, `serif`, `monospace`) plus weight and italics. Compose text and
  font resources resolve properly (`inter_bold` → "Inter Bold").
- **Compose text color**: text drawn through a color producer (e.g.
  `LocalContentColor`) reports no flat color; the font card omits the swatch
  rather than guessing.
- **Glass chrome**: floating controls use translucent surfaces with hairline
  borders rather than live backdrop blur — Compose has no public backdrop-blur,
  and the frozen-screenshot backdrop makes the difference negligible.
- **Screenshots**: captured via `PixelCopy` with a software-draw fallback, before
  the overlay attaches — the inspector never appears in its own captures.

## Demo

Open the project in Android Studio, run `demo` on any device or emulator
(minSdk 26), and tap the capture icon in the toolbar — or shake the device.
For scripted testing:

```bash
adb shell am broadcast -a com.naveengaur.designreviewkit.demo.TRIGGER_INSPECTOR
```

Draw a rectangle on the profile card, give it a severity and a comment, then
export the PDF from the document button in the chrome.
