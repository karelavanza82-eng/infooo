# HOISLY v125 — unlock spring re-fitted to the 60 fps reference

Files changed: `ui/home/UnlockMotion.kt`, `ui/home/HomeScreen.kt` (one line: blur prewarm).
NOT compiled and NOT run on a device (no Android SDK / device here). Build with `./gradlew :app:assembleDebug`.

## Method
Every icon of the reference video (1001340390.mp4, 0.40-1.15 s) was tracked in every unique frame with multi-scale
template matching against the settled Home screen. Result: all icons scale about the screen centre (measured 0.50 / 0.505),
and the curve is NOT the one in v124. The v124 table was compared with the same data: error 9.8 % (log scale) -> 2.6 %.

## Measured vs. v124
- Start: ~3.6x (not 3.9x); first visible frame = only the 2-4 icons next to the centre, opaque and blurred.
- Middle icons: 3.6 -> 1.55 -> 1.06 -> 0.90 -> 0.83 (one reference frame = 33 ms each); v124 was one frame slower.
- Dip 0.83x (v124: 0.87x), flat for ~0.07 s, then a slow tail back to 1.0 (~0.4 s).
- Order: rows 3-4 (middle) first, rows 2/5/6 about 1 frame later, TOP row last (+0.07..0.115 s, 1.4x slower).
  v124 had a jump in row 4 (outer d .035) that does not exist in the reference.

## Changes
1. `ROW_MID`, `D_IN/D_OUT`, `K_IN/K_OUT`: new fitted values (all delays include a 25 ms start hold).
2. Icon/widget alpha is 1 from the first visible frame (was a 50 ms fade: the "two icons" frame was faint or skipped).
3. `playHome`: the first frame already has progress > 0 (it used to draw progress 0 = invisible = one wasted frame).
5. Second bounce: the curve passes ~1.02x once more (middle icons first, outer/top follow) before settling.
4. Blur radius step 1.5 px -> 1 px (no visible "ticking") and `prewarmBlur()` builds all blur effects before the unlock.

## Not changed (honest note)
`HoislyPinGate` is shown INSTEAD of the lock content (`else` branch in LockScreenRoot), so the PIN fade, the lock half and
Home's half cannot overlap without restructuring the composition. That seam (PIN -> lock content -> Home) is the most likely
place for any remaining hitch; it needs a device recording to tune.
