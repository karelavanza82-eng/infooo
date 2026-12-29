package io.github.itshedimisawi.vitro

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp

/** Thin, slightly raised glass. Fractions are 0..1. */
@Immutable
public data class Raised(
    public val opacity: Float,
    public val adaptive: Boolean,
    public val depth: Float,
    public val bevelWidth: Dp,
    public val bevelStrength: Float,
    public val borderWidth: Dp,
    public val border: Float,
    public val specular: Float,
    public val innerShadow: Float,
    public val lift: Float,
)
