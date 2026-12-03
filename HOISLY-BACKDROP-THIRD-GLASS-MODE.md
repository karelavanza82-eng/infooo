# Hoisly third glass mode: Backdrop

- Existing `Frosted` and `Liquid` modes remain in place and keep their stored names.
- Added `Backdrop`, backed by `io.github.kyant0:backdrop:2.0.2`.
- The Backdrop renderer samples Hoisly's already-loaded wallpaper image; it does not add a second wallpaper permission flow.
- On Android 12 the library can apply its supported blur path; its RuntimeShader lens is automatically skipped. On Android 13+ the lens effect is available when the platform accepts the shader.
- If Hoisly has no wallpaper source, the modifier falls back to the existing Frosted renderer.
- Home/lock animations and their source files were not intentionally edited.
