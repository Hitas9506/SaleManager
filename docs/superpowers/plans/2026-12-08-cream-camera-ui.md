# Cream Palette and Camera Nav Implementation Plan

> **For agentic workers:** Follow this plan task-by-task. Preserve existing uncommitted UI edits.

**Goal:** Set warm cream background and clear card/button contrast; verify center nav camera button.

**Architecture:** Update shared color tokens consumed by all screens and `GlassSurface`; retain center button callback/icon implementation, add test tag and callback assertion.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, existing Haze.

**Spec:** `docs/superpowers/specs/2026-12-08-cream-camera-ui.md`

## Constraints
- Preserve all unrelated user edits.
- No new dependency, camera permission, scanner feature, or business behavior.
- Keep readable contrast and touch target.

## Tasks
- [x] Update `HitasColors.Background` to `0xFFF5F0E6`, `GlassFallbackSurface` to a cream-adjacent `0xFFFFFCF5`, and `GlassTokens.NeutralGlassBackground` to warm-white tinted transparency.
- [x] Add `nav_camera_button` test tag and test button click calls `onCameraClick`; confirm `CameraGlyph` remains center icon and description identifies camera/scan.
- [x] Run `:app:testDebugUnitTest`, `:app:compileDebugKotlin`, `:app:assembleDebug`, `git diff --check`.
