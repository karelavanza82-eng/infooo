package com.hoisly.launcher.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch

/** Replaces the Android ripple: the touched item shrinks a little and springs back. */
object IosPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = IosPressNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 2
}

private class IosPressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val amount = Animatable(1f)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                val target = when (interaction) {
                    is PressInteraction.Press -> 0.96f
                    is PressInteraction.Release, is PressInteraction.Cancel -> 1f
                    else -> return@collect
                }
                // Launched so a release can interrupt a running press.
                launch { amount.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 600f)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        scale(amount.value) { this@draw.drawContent() }
    }
}
