package com.vaultspec.mail.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * The VaultSpec Mail icon (vaultspec-mail web/public/landing/mail.svg): the VaultSpec twelve-bar mark with an
 * envelope cut out, white on the wax-seal red tile. Drawn on the icon's 108 grid.
 */
@Composable
fun MailLogo(size: Dp, modifier: Modifier = Modifier, label: String? = null) {
    val bars = listOf(21 to 34, 27 to 42, 33 to 52, 39 to 62, 45 to 72, 51 to 78, 57 to 78, 63 to 72, 69 to 62, 75 to 52, 81 to 42, 87 to 34)
    Canvas(modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        val s = this.size.minDimension / 108f
        drawRoundRect(LogoRed, size = Size(108 * s, 108 * s), cornerRadius = CornerRadius(24.3f * s))
        // The bars go on their own layer so the envelope clears only them, not the tile
        drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, 108 * s, 108 * s), androidx.compose.ui.graphics.Paint())
        for ((cx, h) in bars) {
            drawRoundRect(Color.White, topLeft = Offset((cx - 2) * s, (54 - h / 2f) * s), size = Size(4 * s, h * s), cornerRadius = CornerRadius(2 * s))
        }
        val cut = Stroke(width = 4.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(Color.Black, topLeft = Offset(31 * s, 38 * s), size = Size(46 * s, 32 * s), cornerRadius = CornerRadius(4 * s),
                      style = cut, blendMode = BlendMode.Clear)
        drawPath(Path().apply { moveTo(33 * s, 41 * s); lineTo(54 * s, 57 * s); lineTo(75 * s, 41 * s) }, Color.Black, style = cut,
                 blendMode = BlendMode.Clear)
        drawContext.canvas.restore()
    }
}
