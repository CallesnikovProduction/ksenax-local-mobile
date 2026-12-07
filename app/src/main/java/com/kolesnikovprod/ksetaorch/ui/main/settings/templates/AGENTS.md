# Settings Templates And Model Selection UI

@since 0.4

- `components/` also owns shared settings glass surfaces, dropdowns and actions;
  keep them independent of model catalogues, persistence and concrete screens.
- ModelSelection-specific files own presentation of response/voice model pickers. Do not change Download
  UI, runtime, settings persistence or navigation as part of this template.
- Both typed adapters preserve catalogue metadata, experimental labels and
  caller-owned selection/availability. Their existing model callback handles
  both installed selection and the existing installation offer.
- Never call selection and download callbacks together for a nested action.
- Unique stable item IDs belong to callers, not display titles. No local
  selected-model state or second catalogue.
- Theme mapping is local. Manrope is shared through KsenaxFontFamily; no
  dependency on download.view or duplicate font resources.
- Portrait hides the visual circle but retains selectable semantics. Wide
  layouts keep one vertical list, not a two-column model grid.
- Keep cards/content scrollable, safe insets respected and ribbon space reserved.
- Reuse Path containers; read the shared 14-second phase only while drawing.
  Geometry, fold and halo move together. Keep one continuous surface, no
  hard-edged highlight patches or transformed full-screen halo rectangles.
- Zero Legacy Policy: remove replaced code/resources after usage checks and
  successful compilation. Preserve shared settings primitives only for their
  actual remaining consumers, listed in README.md.
- Every new/updated function, class and field has KDoc with @since 0.4.
- No phone installation, ADB or connected tests in this task without new explicit
  permission. Preview source/compilation does not prove visual fidelity.
