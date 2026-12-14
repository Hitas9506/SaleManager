# Cream Palette and Camera Nav UI Spec

## Goal
Make HitasShop background visibly warm cream, improve separation of white/glass controls from background, and make the center bottom-navigation action read clearly as a camera button.

## Design
- Set shared `HitasColors.Background` to warm cream `#F5F0E6`.
- Set glass fallback surface and neutral glass tint toward cream; keep cards brighter than background with a visible border/shadow.
- Preserve red center action and its existing camera callback. Add an accessible label/test tag if needed; don't add camera permission or scanner behavior.
- Preserve existing dirty user edits. No business logic or dependencies.

## Acceptance
- All screens consuming shared background inherit cream.
- White cards and controls remain distinct on cream, with readable text.
- Nav center control displays camera glyph, responds via existing callback, and test proves click.
- Unit tests, compile, APK build pass.
