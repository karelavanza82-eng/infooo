# Hoisly v51 — three glass modes and blur-strength correction

## Modes
- **Prisma**: optical mode using the Prismal material recipe as the tuning reference (stronger refraction/scattering profile).
- **Hiosly Liquid Glass**: Hoisly's native AGSL renderer, retaining its adaptive tone, rim lighting, touch response and tilt.
- **Frosted**: blurred wallpaper with tint and gradient edge.

The selected enum value is stored by the existing settings repository. Legacy stored value `Liquid` remains mapped to Hoisly Liquid Glass. Both optical modes require Android 13+ (API 33+) and a successfully compiled RuntimeShader; otherwise Hoisly safely falls back to Frosted. Performance mode continues to force Frosted.

## Blur correction
Previously the Liquid body bitmap was pre-mixed with only `LiquidGlassTokens.Frost` (40%) of the blurred image. The shader then mixed that already weak image using the slider, meaning 100% in Settings could never produce full blur. The body is now fully blurred before the shader, and the `blurStrength` uniform performs the sole sharp-to-blurred blend. The body blur radius was also raised from 12 to 18 downscaled pixels. Tint opacity remains independent.

## Important implementation note
Prismal's upstream source archive was supplied as a separate project. This patch applies its documented material recipe (blur/vibrancy/deeper refraction) to Hoisly's existing, tested AGSL surface path so that all Hoisly surfaces keep using the same wallpaper capture and lifecycle. It does **not** embed Prismal's complete multiplatform module or claim binary/source-level equivalence to the upstream library. The upstream source and its license are retained in the separately supplied `PrismalAGSL-master.zip`.
