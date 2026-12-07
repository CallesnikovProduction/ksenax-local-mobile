# Settings Presentation

@since 0.4

- `AppSettingsScreen` is the existing settings entry point, not a new navigation
  or persistence owner. Consume `KsenaxSettingsUiState`, render the draft, emit
  existing callbacks. Saved status is the real draft/saved comparison.
- `settingsUseTwoColumns` uses content constraints and font scale. Both layouts
  share the same section functions; resize must never trigger a save/download.
- Keep model picker menus and their existing navigation command distinct from
  typed context selection. Permissions delegate to the existing overlay.
- Glass primitives live in `templates/components`; atmospheric hills and the
  appearance graphic are presentation only. Reuse the existing token mapper
  and Manrope resources. No dependency on Download rendering or model runtime.
- Animation state is read during drawing, not by the settings list. Clip inner
  reflections only; do not clip the external corner halo with the glass shape.
- Startup animation was intentionally removed. Do not restore its preference,
  route, delays, resources or compatibility toggle. Ignore its obsolete stored
  key without clearing unrelated preferences.
- Android owns orientation; no portrait lock or broad configChanges workaround.
  ViewModel owns draft/runtime operations; local navigation uses saveable state.
- Delete replaced code/resources only after checking all source sets, XML and
  dynamic references. Shared pixel primitives still used by ThemeSwitcher stay.
- New/updated declarations require KDoc `@since 0.4`.
- APK packaging/install still requires separate permission. The follow-up
  authorizes checking the user-installed screen on the connected phone, not
  replacing its APK. Leave unrelated picture-in-picture video untouched.
  Compile/unit/lint and manifest processing are allowed. Preview declarations
  or successful compilation alone do not prove visual fidelity.
