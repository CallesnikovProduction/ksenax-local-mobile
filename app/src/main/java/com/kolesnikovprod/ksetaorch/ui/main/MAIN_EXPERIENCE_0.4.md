# Surreal Fantasy Main Experience

@since 0.4

`KsenaxMainScreen` retains navigation, permissions and existing ViewModel callbacks.
The refinement uses `KsenaxThemeId.SurrealFantasy`. Other themes retain their
pixel controls, typewriter, background resources and partial history panel.

## Rendering ownership

```text
ui/main/graphics/              cached scene geometry, paths and lighting
ui/main/center/                vector Ksenax and complete-text opacity reveal
ui/main/sidepanel/             full-window history, existing reveal state/gestures
ui/main/bottombar/             input state, IME layout, send/stop/microphone controls
communication/voice/view/     RMS ribbons, smoothing, processing and pixel variant
download/view/                compact download plus the existing full download UI
ui/shared/glass/              GlassSurface, GlassLighting, GlassVisualTokens,
                              GlassControls and GlassDropdown
ui/shared/pixel/               PixelBarFrame retained for other themes
```

Features depend on shared material/theme, not settings UI. The former
model-selection palette is `glassTokens`; existing colors are unchanged.
Only Surreal surfaces receive the new directional rim/reflections. Input has a
separate solid graphite fill; coral is a functional recording token. Settings
action/context chips reuse the surface without layout changes. There is no
backdrop capture, true refraction or backdrop blur.

## Scene and branding

One isotropic scale preserves the cubic portal arches and circular sphere.
Asymmetric hills, a fading upper orbit, crescent shading, perspective planes and
three faceted diamonds share portal light and anchored elliptical reflections.
Paths/brushes are cached by size/theme; the static scene has no frame loop.
Active chats retain only a subdued atmosphere. Landscape places art on the right
and branding on the left, preserving object proportions.

Manual Ksenax paths have internal folds in K/x. Standard press interaction lights
the wordmark and invokes the existing About callback. The existing localized
phrase list is shuffled without an immediate repeat. A single complete Text
preserves shaping, geometry and accessibility; a soft per-line mask reveals it
and retreats in reverse. Hold time is 4.6s. The loop pauses outside RESUMED/while
covered and honors animation scale. Short/enlarged-font layouts can scroll.

## History

Surreal history fills the actual window in both layouts. Existing reveal state
receives delta/width and release velocity, settles to the nearest anchor unless
a fling chooses direction, and restores its prior anchor on cancellation.
Opening clears focus/IME; covered content is hidden from accessibility and
blocks focus entry. Back, the panel button and left swipe close history; popup
and dialog windows retain their own Back handling. LazyColumn keys use mode+ID,
preserving order and caller-owned selection. Basic uses a rounded square,
Agentic a diamond, Temporaric a circle fallback. Rename/delete/settings/new-chat
callbacks remain unchanged. The right addon panel was not redesigned.

## Voice and compact download

Input keeps the state-based BasicTextField, selection synchronization, three-line
limit and send/stop callbacks. Measured height, horizontal safeDrawing insets and
existing IME interpolation protect 48dp controls. Recording light follows confirmed
native AudioRecord start; a separate pending flag permits stopping acquisition.

Voice consumes `voiceSnapshot.voiceLevel`: normalized PCM16 RMS, not FFT bins.
There is no extra capture, permission request or audio listener. A bounded
36-value history samples latest amplitude at up to 30Hz, with 65ms attack/180ms
release, finite guards and a noise floor. Cubic ribbons use an artistic edge
taper. The last shape settles for 280ms into a processing line; its highlight
exists only during real processing. Frames are limited to RESUMED, and hidden
voice UI leaves Composition. Reduced motion removes processing travel.

Compact download consumes the original minimized state/expand callback. Existing
ring/robot and linear bar share actual progress and distinguish unknown totals
from true zero. Transfer 100% does not change verification into completion.
Download retains priority over input/voice. Long text grows the measured surface;
horizontal cutout insets and bounded width support landscape.

## Cleanup and verification limits

Settings glass files/token mapper and voice panel were moved without old wrappers.
Compact drawing was removed from BottomBar.kt; PixelBarFrame and voice constants
now live with their actual consumers. Raster controls, theme backgrounds, pixel
center/typewriter and partial history still serve the other four themes. No
image resource became globally unused in this task.

Compile/unit/lint and Android-test compilation are local checks. Previews were
declared but not rendered: no standalone renderer is configured. The four named
reference PNGs were not attached; geometry follows their written specification.
Phone checks must cover IME, rotation, large fonts, gestures/Back/focus, actual
voice/processing and GPU cost. APK packaging, installation, connected tests and
push were not performed.
