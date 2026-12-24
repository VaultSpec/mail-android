package com.vaultspec.mail.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * The tint printed inside security envelopes: two crossed sets of fine lines (web: --tint-pattern in styles.css,
 * 135deg every 4px at 22%, 45deg every 6px at 13%). It marks only what is still sealed: unopened rows, and the
 * reader's envelope header. [strength] fades it (0 = gone), [reveal] uncovers it from the top edge (0 to 1).
 */
fun Modifier.securityTint(tint: Color, strength: () -> Float = { 1f }, reveal: () -> Float = { 1f }): Modifier = drawBehind {
    val a = strength()
    val r = reveal()
    if (a <= 0f || r <= 0f) return@drawBehind
    clipRect(bottom = size.height * r) { hatch(tint, a) }
}

private fun DrawScope.hatch(tint: Color, alpha: Float) {
    val w = size.width
    val h = size.height
    val px = density
    val dense = tint.copy(alpha = 0.22f * alpha)
    val light = tint.copy(alpha = 0.13f * alpha)
    val stroke = 1f * px
    // 135deg lines: x - y = c, every 4px
    var c = -h
    while (c < w) {
        drawLine(dense, Offset(c, 0f), Offset(c + h, h), stroke)
        c += 4f * px
    }
    // 45deg lines: x + y = c, every 6px
    c = 0f
    while (c < w + h) {
        drawLine(light, Offset(c, 0f), Offset(c - h, h), stroke)
        c += 6f * px
    }
}
