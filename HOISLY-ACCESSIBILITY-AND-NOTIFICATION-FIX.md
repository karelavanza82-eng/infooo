# Hoisly accessibility + notification fix

- Control Center now runs inside the existing IslandService instance (one Android Accessibility entry: Hiosly).
- Combined accessibility configuration retains interactive-window/content access for Dynamic Island and window events for Control Center.
- Removed the separate ShadeService manifest registration. Existing Control Center callers continue using ShadeService.running, now populated by the shared IslandService instance.
- Removed KeepAliveService and its foreground notification, which produced the persistent “Pulau sedang berjalan / Pulihkan island” card.
- The earlier Dynamic Island recording and charging indicator changes are preserved from the input ZIP.

Build verification is still required through GitHub Actions.
