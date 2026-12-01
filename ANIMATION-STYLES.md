# Hoisly app open/close animation styles

The app open/close animation picker contains exactly three built-in Hoisly styles:

1. **HIOSLY 1** (`HOISLY`, default) — the original Hoisly icon-to-screen surface morph.
2. **HIOSLY 2** (`HOISLY2`) — a full-screen zoom card with smooth deceleration and a continuously painted app icon.
3. **HIOSLY 3** (`HOISLY3`) — a soft elastic zoom with a restrained halo and a continuously painted app icon.

All three styles use the same launcher transition lifecycle, cancellation/switching path, speed preference, and close-to-icon transition. They differ only in the visual geometry and easing. Previous app-open styles (iOS 27, Aura, Shutter, Orbit, Anticipate, Scan and Mist) are removed from the picker and any saved selection of those styles falls back to HIOSLY 1.

Lock-screen unlock styles are separate and unchanged.
