# Isolated Download UI

@since 0.4

- `KsenaxDownloadOverlay` is the external drawing entry point. The existing
  `ui.main.overlays.KsenaxDownloadOverlayHost` supplies ViewModel state/events
  and retains the separate post-install runtime-validation host.
- This package owns rendering only. No HTTP, filesystem IO, WorkManager,
  model runtime, observers, new transfer state, or install effects in composition.
- Reuse `KsenaxDownloadPresentation` and its formatters. Unknown transfer totals
  are indeterminate; completed transfer does not complete verification.
- `DownloadOfferMetadata` reads existing pinned size constants, never creates a
  gateway. Do not duplicate a size catalogue or invent model recommendations.
- Theme comes from `LocalKsenaxThemeVisuals` and stable `KsenaxThemeId`.
  `DownloadVisualTokens` and `DownloadTypography` are local to these windows.
  Manrope in `KsenaxFontFamily` is opt-in, never global.
- Greeting/progress/cancellation share surface and controls. Portrait/landscape
  is based on available constraints and font scale; overflow is scrollable.
- Scrims cover the whole dialog window. Apply safe insets and margins only
  to content, never to the scrim, or an undimmed rectangular border appears.
- `DownloadScrollLayout` reserves a non-scrolling command footer and a separate
  ribbon area. Never place command buttons back into the information scroller.
  Normal landscape exposes both steps and actions; large fonts may scroll only
  information. Test unclipped versus visible bounds, not mere node existence.
- Decorative graphics have no semantics or input handlers. Only the linear bar
  announces progress. Switch rows have one controlled toggle target.
- Cancel requests confirmation; only the affirmative callback cancels. Outside
  and Back reject confirmation. Minimize never calls offer dismissal.
- Hide cancellation confirmation once `canCancel` becomes false. Guard repeated
  affirmative taps locally, but do not replace the host's command ownership.
- Previews contain sample values only. Production values always come from the
  caller. Device/visual tests are not implied by compilation.
- Pixel helpers still used by permissions/about/runtime-validation overlays stay
  outside this package. Do not migrate those screens in Download UI work.
- The metered toggle uses transfer arrows, not Wi-Fi: meteredness is a network
  property, not a transport type. Preserve the existing controlled policy callback.
