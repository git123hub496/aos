# Project memory

## Product intent & audience

- Atmos UI (aUI): a custom Android launcher/shell replacing the stock home experience — Home Screen, App Library, Control Center, Volume Indicator, wallpaper theming, and a frosted-glass lock screen that sits on top of the stock keyguard (cosmetic cover layer, not a keyguard replacement).
- Single-user power-user audience customizing their own device via an AccessibilityService-based overlay system.

## Brand personality & voice

- Premium, precise, iOS-inspired "liquid glass" aesthetic but Android-native; craftsmanship detail matters (squircle radii derived from 62dp app icon, specular glints, warm sheen sweeps).
- Internal naming convention: `Aos`/`Atmos` prefixes (`AosShadeService`, `LiquidGlassSurface`, `LocalLuminaTokens`); "Midnight" is the dark tone variant.

## Visual design & UX direction

- All glass surfaces go through a single `LiquidGlassSurface` recipe: variable blur (heavy at rim, light center), AGSL refraction shader bending wallpaper at edges, top-left specular glint, sheen sweep, double rim (gradient outer stroke + inner bevel glow).
- Blur radii in use: 16dp (mini clusters), 24–26dp (pills/folders), 28dp (widgets/dock/Spotlight), 36dp (Control Center blur-behind). Midnight mode swaps fills to `#161B26`/`#111827` via `LocalLuminaTokens`.
- Wallpaper rendered by `MeshWallpaperLayer`/`WallpaperArtCanvas` (preset gradients, custom photo, bundled `aos_wallpaper.png`) with parallax/blur/dim.
- Custom edge back-gesture strips and top shade strips are separate touch windows.
- Lock screen: frosted-glass clock/date with translucent vertical gradient fills, localized frost blur, thin specular edge strokes; pulsing glass fingerprint button bottom center. Unlock = fade + scale-out spring into home; wrong attempt = shake + error tint.
- Auth UI: only the selected method shows — swipe-up glass sheet with 4-digit circular PIN pad, or 3x3 pattern grid (glowing node lines, haptics). Biometric auto-triggers on wake and on tapping the fingerprint icon.

## Decisions, constraints & rationale

- Architecture: `AosShadeService` (AccessibilityService) hosts full-screen `TYPE_ACCESSIBILITY_OVERLAY` Compose windows via `OverlayLifecycleOwner`; Control Center panel is the reference pattern. Already has `BroadcastReceiver` for `ACTION_SCREEN_OFF`/`ACTION_USER_PRESENT`, `wasKeyguardLocked` tracking, `captureBackdropInto()` screenshot backdrop, key-event filtering.
- Lock window: pre-attach on screen-off so it covers the stock keyguard instantly at wake (no flash of stock keyguard); detach on `USER_PRESENT` and restore gesture strips. Match-parent window with `FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS`, cutout-always, focusable to trap touches; back intercepted in root `dispatchKeyEvent`; suppress back strips/top strip and shade while locked.
- Auth policy (user-confirmed): exactly ONE unlock method active at a time, chosen in settings (Fingerprint via `androidx.biometric.BiometricPrompt` BIOMETRIC_STRONG, 4-digit PIN, or 3x3 pattern). No-method default and failsafe: simple swipe-up unlock so the user can never be locked out. Secrets stored as SHA-256 hashes in `EncryptedSharedPreferences` (`data/LockRepository.kt`) — never plaintext, no hardcoded demo codes.
- Lock UI lives in `ui/lock/LockScreenContent.kt`, reusing service ViewModel's wallpaper/midnight state. Setup inside `LauncherSettingsOverlay` (CustomizationOverlays glass sheet pattern) with master toggle + method selection.
- Scope accepted: the lock screen covers the stock keyguard visually and traps custom gestures; underlying device security (system keyguard) stays intact — aUI adds its own unlock step on top.

## Open questions & assumptions

- Assumed acceptable: system keyguard affordances (notifications, camera/power shortcuts) may still be reachable beneath the cosmetic cover — unresolved how much to visually mask them.
- Assumed swipe-up fallback is acceptable even when a method is configured (failsafe); confirm whether it should ever be disabled.