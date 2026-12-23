package com.vaultspec.mail.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lucide icons (ISC licence, https://lucide.dev; licence in ICONS.md): the same icons as the web app (lucide-react),
 * stroke 2 on a 24 grid with round caps and joins. `Icon(…, tint = …)` colours them. Generated from lucide-react's
 * icon data by converting circles, rects and lines to paths.
 */
object Lucide {
    private fun icon(name: String, d: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(PathParser().parsePathString(d).toNodes(), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                     strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            .build()

    val Archive: ImageVector by lazy { icon("archive", "M3,3h18a1,1 0 0 1 1,1v3a1,1 0 0 1 -1,1h-18a1,1 0 0 1 -1,-1v-3a1,1 0 0 1 1,-1Z M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8 M10 12h4") }
    val ArrowLeft: ImageVector by lazy { icon("arrow-left", "M0 0m12 19-7-7 7-7 M19 12H5") }
    val Check: ImageVector by lazy { icon("check", "M20 6 9 17l-5-5") }
    val FileText: ImageVector by lazy { icon("file-text", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z M14 2v5a1 1 0 0 0 1 1h5 M10 9H8 M16 13H8 M16 17H8") }
    val Inbox: ImageVector by lazy { icon("inbox", "M22,12L16,12L14,15L10,15L8,12L2,12 M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11") }
    val Info: ImageVector by lazy { icon("info", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0 M12 16v-4 M12 8h.01") }
    val Lock: ImageVector by lazy { icon("lock", "M5,11h14a2,2 0 0 1 2,2v7a2,2 0 0 1 -2,2h-14a2,2 0 0 1 -2,-2v-7a2,2 0 0 1 2,-2Z M7 11V7a5 5 0 0 1 10 0v4") }
    val LogOut: ImageVector by lazy { icon("log-out", "M0 0m16 17 5-5-5-5 M21 12H9 M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4") }
    val MailOpen: ImageVector by lazy { icon("mail-open", "M21.2 8.4c.5.38.8.97.8 1.6v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V10a2 2 0 0 1 .8-1.6l8-6a2 2 0 0 1 2.4 0z M0 0m22 10-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 10") }
    val Menu: ImageVector by lazy { icon("menu", "M4 5h16 M4 12h16 M4 19h16") }
    val Paperclip: ImageVector by lazy { icon("paperclip", "M0 0m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551") }
    val PenLine: ImageVector by lazy { icon("pen-line", "M13 21h8 M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z") }
    val Pencil: ImageVector by lazy { icon("pencil", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z M0 0m15 5 4 4") }
    val Plus: ImageVector by lazy { icon("plus", "M5 12h14 M12 5v14") }
    val Reply: ImageVector by lazy { icon("reply", "M20 18v-2a4 4 0 0 0-4-4H4 M0 0m9 17-5-5 5-5") }
    val Search: ImageVector by lazy { icon("search", "M0 0m21 21-4.34-4.34 M3,11a8,8 0 1,0 16,0a8,8 0 1,0 -16,0") }
    val Send: ImageVector by lazy { icon("send", "M10.03 15.76a3 3 0 0 0-1.8-1.8l-5.71-2.08a1 1 0 0 1 .1-1.8l17-7a1 1 0 0 1 1.3 1.3l-7 17a1 1 0 0 1-1.86-.04z M20.7 3.3 9.34 14.66") }
    val OctagonAlert: ImageVector by lazy { icon("octagon-alert", "M12 16h.01 M12 8v4 M15.312 2a2 2 0 0 1 1.414.586l4.688 4.688A2 2 0 0 1 22 8.688v6.624a2 2 0 0 1-.586 1.414l-4.688 4.688a2 2 0 0 1-1.414.586H8.688a2 2 0 0 1-1.414-.586l-4.688-4.688A2 2 0 0 1 2 15.312V8.688a2 2 0 0 1 .586-1.414l4.688-4.688A2 2 0 0 1 8.688 2z") }
    val SlidersHorizontal: ImageVector by lazy { icon("sliders-horizontal", "M10 5H3 M12 19H3 M14 3v4 M16 17v4 M21 12h-9 M21 19h-5 M21 5h-7 M8 10v4 M8 12H3") }
    val Star: ImageVector by lazy { icon("star", "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z") }
    val Trash2: ImageVector by lazy { icon("trash-2", "M10 11v6 M14 11v6 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6 M3 6h18 M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
    val X: ImageVector by lazy { icon("x", "M18 6 6 18 M0 0m6 6 12 12") }
    val Monitor: ImageVector by lazy { icon("monitor", "M4,3h16a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-16a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2Z M8,21L16,21 M12,17L12,21") }
    val Sun: ImageVector by lazy { icon("sun", "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0 M12 2v2 M12 20v2 M0 0m4.93 4.93 1.41 1.41 M0 0m17.66 17.66 1.41 1.41 M2 12h2 M20 12h2 M0 0m6.34 17.66-1.41 1.41 M0 0m19.07 4.93-1.41 1.41") }
    val Moon: ImageVector by lazy { icon("moon", "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401") }
    val ShieldAlert: ImageVector by lazy { icon("shield-alert", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z M12 8v4 M12 16h.01") }
    val Undo2: ImageVector by lazy { icon("undo-2", "M9 14 4 9l5-5 M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11") }
    val ChevronDown: ImageVector by lazy { icon("chevron-down", "M0 0m6 9 6 6 6-6") }

    /** Star, filled: a starred message, as on the web. */
    val StarFilled: ImageVector by lazy {
        ImageVector.Builder("star-filled", 24.dp, 24.dp, 24f, 24f)
            .addPath(PathParser().parsePathString("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z").toNodes(), fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black),
                     strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            .build()
    }
}
