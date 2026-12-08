# Surreal Fantasy optical contract

@since 0.4

This contract covers the Surreal Fantasy theme in the native Android app. Other
themes retain their existing presentation. Reference images live in
`metadocs/new-ui-v.0.4/references`; they are comparison material, never APK assets.

## Color and type

`SurrealFantasyPalette` owns the graphite, silver and text roles. Main, settings,
model selection, voice and download map those roles into their existing UI tokens.
The background is #101012; the opaque glass body is #222224. Silver is #B8B8BF,
primary text #F5F5F7 and secondary text #B1B1B7. Coral identifies recording or
destructive commands. Decorative violet/blue accents do not belong to this theme.
Use the bundled Manrope family for controls and copy. Ksenax remains vector art.

## Material and light

`GlassSurface` owns body, clipping and input semantics. `glassLighting` draws the
sharp rim and internal reflections; `GlassLight` owns the expanded external light.
Standard controls are quiet, Selected and Floating surfaces stronger, Emphasized
appearance surfaces strongest. A press/focus boosts the existing role. Text and
icons remain sharp. API 31+ blurs only an isolated light layer with transparent
padding; API 28–30 uses analytic scattering. There is no backdrop capture.
The input capsule has a flat graphite fill and retains the original IME layout.

## Scene and composition

One isotropic geometry maps the portal, sphere, upper orbit, hills and three
faceted platforms. The portal base anchors core, bloom, ground and ambient light.
Hill outlines illuminate their open crests, never their closing contours.
Platform reflections follow their computed lower facets. Light fields fade to
zero at their support boundary; there is no floor grid or hard Canvas seam.
Landscape preserves proportions and reserves a separate region for branding.

## Interaction and layout

The compact centered mode anchor opens a native modal. A three-segment vertical
track previews drag movement locally and commits only a changed release; cancel
returns to caller-owned selection. Tap selection remains open. Descriptions and
workspace actions use existing application data/callbacks. Back/outside dismiss.
Details crossfade; short windows scroll inside safe drawing and IME bounds.

Agentic workspace text sits above Ksenax. The complete real phrase deck is measured
at the current width, type and font scale; its maximum height reserves a stable
region. The workspace action follows that region. The existing phrase reveal and
timing are retained. Wordmark press light follows the union of actual glyphs,
including counters; release/cancel and About navigation retain normal click rules.

History keeps its full-window gestures and authoritative navigation. Its Back
button differs from the main hamburger. Rename uses neutral readable menu roles;
delete uses coral. Settings preserve drafts, save behavior and adaptive layouts.

## Evidence boundary

Compile, unit tests and lint establish local correctness, not visual fidelity.
Device screenshots must be compared with the references after installation of
the newly built APK. Runtime validation uses real state and never fabricated
progress, model capabilities, audio capture or workspace data.

Design review used native Impeccable principles and adapted unslop guidance
(Damir Sokolovsky, CC BY 4.0). The product's specified silver light takes precedence
over generic recommendations to remove decorative glow.
