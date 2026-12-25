package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** A faint light under the finger, instead of a ripple. */
object PressGlow : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = GlowNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 1

    private class GlowNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val alpha = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collectLatest {
                    when (it) {
                        is PressInteraction.Press -> alpha.animateTo(0.05f, almanacTween(120))
                        is PressInteraction.Release, is PressInteraction.Cancel -> alpha.animateTo(0f, almanacTween())
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (alpha.value > 0f) drawRect(Color.White, alpha = alpha.value)
        }
    }
}
