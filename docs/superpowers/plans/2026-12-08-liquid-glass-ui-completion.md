# Liquid Glass UI Completion Plan

> **For agentic workers:** Execute UI feature batches without replacing existing uncommitted edits.

**Goal:** Complete Liquid Glass styling across existing HitasShop feature screens.

**Architecture:** Reuse existing Compose components, GlassSurface and GlassTokens. Keep view models, routes, data flow and dependencies unchanged.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, existing Haze integration.

**Spec:** Existing visual direction in `docs/superpowers/plans/2026-12-08-liquid-glass-unslop.md` and current UI implementation.

## Constraints
- Preserve four existing modified files; inspect edits before touching.
- No business logic, route, or dependency changes.
- Keep controls accessible, usable with keyboard/IME, and correctly inset.

## Tasks
- [x] Fix DashboardScreen missing Brush import; run Kotlin compile.
- [x] Review and finish Dashboard, ProductList, Sale, HitasComponents existing UI changes; run unit tests/build.
- [x] Bring remaining feature screens into same visual system using current reusable components; avoid blanket restyling of forms where it harms usability.
- [x] Run unit tests and debug build; report any unresolved issues.
