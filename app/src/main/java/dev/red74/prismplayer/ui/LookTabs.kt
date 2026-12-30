package dev.red74.prismplayer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One tab of the library's top row. In the glass look it is the usual glass button; the other looks draw their own
 * kind of tab, the way those apps do: Netflix a bare word with a bar under the chosen one, Sky Go a word with an
 * accent bar and a soft highlight, Apple TV a pill. Same height as the glass button, so the page below never moves,
 * and the same focus handling, so the cursor rules (return to the tab it came from) are untouched.
 */
@Composable
fun LookTab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val look = Appearance.look
    if (look == Look.PRISM) {
        GlassButton(text = text, onClick = onClick, emphasized = selected, modifier = modifier)
        return
    }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, PrismSprings.Focus, label = "lookTabScale")
    val accent = PrismColors.Accent
    val pill = look == Look.APPLE
    val shape = RoundedCornerShape(if (pill) 40.dp else (8.dp.forLook()))
    val textColor = when {
        pill && selected && !focused -> Color(0xFF101014)
        selected || focused -> Color.White
        else -> PrismColors.TextSecondary
    }
    val fill = when {
        pill && selected -> if (focused) Color.White.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.85f)
        pill && focused -> Color.White.copy(alpha = 0.28f)
        pill -> Color.White.copy(alpha = 0.10f)
        look == Look.SKY && focused -> accent.copy(alpha = 0.30f)
        look == Look.NETFLIX && focused -> Color.White.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    Column(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fill)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            // The bar under the word is as wide as the word, never wider: it must not take the room of the other tabs.
            .width(IntrinsicSize.Max)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrismText(
            text = text,
            size = 22.sp,
            weight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        // The bar under a tab: the chosen one in white (Netflix) or the accent (Sky); none in Apple's pills.
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(if (!pill && (selected || focused)) (if (look == Look.NETFLIX) Color.White else accent) else Color.Transparent),
        )
    }
}
