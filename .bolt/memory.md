# Project memory

## Product intent & audience

- Atmos UI (aUI): a custom Android launcher/shell replacing the stock home experience — Home Screen, App Library, Control Center, Volume Indicator, wallpaper theming, and now a frosted-glass lock screen replacing the stock keyguard visually.
- Single-user power-user audience customizing their own device via an AccessibilityService-based overlay system.

## Brand personality & voice

- Premium, precise, iOS-inspired "liquid glass" aesthetic but Android-native; craftsmanship detail matters (squircle radii derived from 62dp app icon, specular glints, warm sheen sweeps).
- Internal naming convention: `Aos`/`Atmos` prefixes (`AosShadeService`, `LiquidGlassSurface`, `LocalLuminaTokens`); "Midnight" is the dark tone variant.

## Visual design & UX direction

- All glass surfaces go through a single `LiquidGlassSurface` recipe: variable blur (heavy at rim, light center), AGSL refraction shader bending wallpaper at edges, top-left specular glint, sheen sweep, double rim (gradient outer stroke + inner bevel glow).
- Blur radii in use: 16dp (mini clusters), 24–26dp (pills/folders), 28dp (widgets/dock/Spotlight), 36dp (Control Center blur-behind). Midnight mode swaps fills to `#161B26`/`#111827` via `LocalLuminaTokens`.
- Wallpaper rendered by `MeshWallpaperLayer`/`WallpaperArtCanvas` (preset gradients, custom photo, bundled `aos_wallpaper.png`) with parallax/blur/dim.
- Custom edge back-gesture strips and top shade strips are separate touch windows.
- Lock screen (planned/in progress): frosted-glass clock/date with translucent vertical gradient fills, localized frost blur, thin specular edge strokes; pulsing glass fingerprint button bottom center; swipe-up glass sheet with 4-digit circular PIN pad and 3x3 pattern grid (glowing node lines, haptics); unlock = fade + scale-out spring into home.

## Decisions, constraints & rationale

- Architecture: `AosShadeService` (AccessibilityService) hosts full-screen `TYPE_ACCESSIBILITY_OVERLAY` Compose windows via `OverlayLifecycleOwner`; Control Center panel is the reference pattern. Already has `BroadcastReceiver` for `ACTION_SCREEN_OFF`/`ACTION_USER_PRESENT`, `wasKeyguardLocked` tracking, `captureBackdropInto()` screenshot backdrop, key-event filtering.
- Lock plan: pre-attach lock window on screen-off so it's visible at wake; match-parent window with `FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS`, cutout-always, focusable to trap touches; back intercepted in root `dispatchKeyEvent`; suppress back strips/top strip and shade while locked.
- Auth: `androidx.biometric.BiometricPrompt` (BIOMETRIC_STRONG); PIN/pattern stored as SHA-256 hash in `EncryptedSharedPreferences` (new `data/LockRepository.kt`) — never store plaintext secrets. Setup/toggles inside `LauncherSettingsOverlay` (CustomizationOverlays.kt glass sheet pattern).
- New lock UI to live in `ui/lock/LockScreenContent.kt`, reusing service ViewModel's wallpaper/midnight state.
- Known limitation acknowledged: full keyguard replacement can't block SystemUI affordances (notifications, camera/power shortcuts); scope is covering visually + trapping custom gestures.

## Open questions & assumptions

- Lock screen role unresolved: full keyguard replacement (when device lock disabled) vs. cosmetic layer atop armed system keyguard.
- Fallback auth: PIN and pattern both active, or one selected method at a time?
- Settings placement: inside existing Launcher Settings sheet (recommended) vs. separate edit-mode entry.