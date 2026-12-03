# Hoisly patch — 2026-12-04

Implemented in this source snapshot:

- Removed **Simpan Setup** from the Home Screen edit pop-up and added it to the Hoisly Settings > Layar Utama section.
- Opening the settings entry returns to the launcher and opens the existing setup manager.
- Saving a setup now also captures the current Home Screen as a JPEG preview; saved setups show that preview in the manager.
- Existing layout snapshot serialization is retained, including pages, folders, dock, grid and widget entries.
- Lock Screen clock tint now includes **black**.
- Removed the rectangular selection outline around the clock preview; the clock's own restrained glass bevel/rim remains.
- Hoisly Settings category icons now use one monochrome tint instead of multiple accent colors.
- Home app icons and home-screen widgets now stagger from the centre of the grid outward during unlock rather than entering row-by-row.

## Verification

- Source-level inspection completed.
- `git diff --check` could not be used because the uploaded ZIP is not a Git checkout.
- Gradle compilation was attempted, but the wrapper could not download Gradle because this environment has no network/DNS access. The APK has therefore **not** been built or runtime-tested here.
