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
    val AtSign: ImageVector by lazy { icon("at-sign", "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0 M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8") }
    val Globe: ImageVector by lazy { icon("globe", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0 M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20 M2 12h20") }
    val Settings: ImageVector by lazy { icon("settings", "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915 M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val ShieldCheck: ImageVector by lazy { icon("shield-check", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z M9 12l2 2 4-4") }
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
    val ReplyAll: ImageVector by lazy { icon("reply-all", "M7 17l-5-5 5-5 M22 18v-2a4 4 0 0 0-4-4H7 M12 17l-5-5 5-5") }
    val Forward: ImageVector by lazy { icon("forward", "M15 17l5-5-5-5 M4 18v-2a4 4 0 0 1 4-4h12") }
    val Reply: ImageVector by lazy { icon("reply", "M20 18v-2a4 4 0 0 0-4-4H4 M0 0m9 17-5-5 5-5") }
    val Search: ImageVector by lazy { icon("search", "M0 0m21 21-4.34-4.34 M3,11a8,8 0 1,0 16,0a8,8 0 1,0 -16,0") }
    val Send: ImageVector by lazy { icon("send", "M10.03 15.76a3 3 0 0 0-1.8-1.8l-5.71-2.08a1 1 0 0 1 .1-1.8l17-7a1 1 0 0 1 1.3 1.3l-7 17a1 1 0 0 1-1.86-.04z M20.7 3.3 9.34 14.66") }
    val OctagonAlert: ImageVector by lazy { icon("octagon-alert", "M12 16h.01 M12 8v4 M15.312 2a2 2 0 0 1 1.414.586l4.688 4.688A2 2 0 0 1 22 8.688v6.624a2 2 0 0 1-.586 1.414l-4.688 4.688a2 2 0 0 1-1.414.586H8.688a2 2 0 0 1-1.414-.586l-4.688-4.688A2 2 0 0 1 2 15.312V8.688a2 2 0 0 1 .586-1.414l4.688-4.688A2 2 0 0 1 8.688 2z") }
    val SlidersHorizontal: ImageVector by lazy { icon("sliders-horizontal", "M10 5H3 M12 19H3 M14 3v4 M16 17v4 M21 12h-9 M21 19h-5 M21 5h-7 M8 10v4 M8 12H3") }
    val Star: ImageVector by lazy { icon("star", "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z") }
    val Trash2: ImageVector by lazy { icon("trash-2", "M10 11v6 M14 11v6 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6 M3 6h18 M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
    val Compass: ImageVector by lazy { icon("compass", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0 M16.24 7.76l-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z") }
    val X: ImageVector by lazy { icon("x", "M18 6 6 18 M0 0m6 6 12 12") }
    val Monitor: ImageVector by lazy { icon("monitor", "M4,3h16a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-16a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2Z M8,21L16,21 M12,17L12,21") }
    val Sun: ImageVector by lazy { icon("sun", "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0 M12 2v2 M12 20v2 M0 0m4.93 4.93 1.41 1.41 M0 0m17.66 17.66 1.41 1.41 M2 12h2 M20 12h2 M0 0m6.34 17.66-1.41 1.41 M0 0m19.07 4.93-1.41 1.41") }
    val Moon: ImageVector by lazy { icon("moon", "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401") }
    val ShieldAlert: ImageVector by lazy { icon("shield-alert", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z M12 8v4 M12 16h.01") }
    val Undo2: ImageVector by lazy { icon("undo-2", "M9 14 4 9l5-5 M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11") }
    val ChevronDown: ImageVector by lazy { icon("chevron-down", "M0 0m6 9 6 6 6-6") }

    // Sign-in and unlock
    val Eye: ImageVector by lazy { icon("eye", "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0 M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val EyeOff: ImageVector by lazy { icon("eye-off", "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49 M14.084 14.158a3 3 0 0 1-4.242-4.242 M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143 M0 0m2 2 20 20") }
    val Fingerprint: ImageVector by lazy { icon("fingerprint-pattern", "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4 M14 13.12c0 2.38 0 6.38-1 8.88 M17.29 21.02c.12-.6.43-2.3.5-3.02 M2 12a10 10 0 0 1 18-6 M2 16h.01 M21.8 16c.2-2 .131-5.354 0-6 M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2 M8.65 22c.21-.66.45-1.32.57-2 M9 6.8a6 6 0 0 1 9 5.2v2") }
    val Copy: ImageVector by lazy { icon("copy", "M10,8h10a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-10a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2Z M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2") }
    val KeyRound: ImageVector by lazy { icon("key-round", "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z M16,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0") }
    val RotateCw: ImageVector by lazy { icon("rotate-cw", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8 M21 3v5h-5") }
    val LockKeyhole: ImageVector by lazy { icon("lock-keyhole", "M11,16a1,1 0 1,0 2,0a1,1 0 1,0 -2,0 M5,10h14a2,2 0 0 1 2,2v8a2,2 0 0 1 -2,2h-14a2,2 0 0 1 -2,-2v-8a2,2 0 0 1 2,-2Z M7 10V7a5 5 0 0 1 10 0v3") }

    val CloudOff: ImageVector by lazy { icon("cloud-off", "m2 2 20 20 M5.782 5.782A7 7 0 0 0 9 19h8.5a4.5 4.5 0 0 0 1.307-.193 M21.532 16.5A4.5 4.5 0 0 0 17.5 10h-1.79A7.008 7.008 0 0 0 10 5.07") }
    val Download: ImageVector by lazy { icon("download", "M12 15V3 M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5") }
    val Picture: ImageVector by lazy { icon("image", "M5,3h14a2,2 0 0 1 2,2v14a2,2 0 0 1 -2,2h-14a2,2 0 0 1 -2,-2v-14a2,2 0 0 1 2,-2Z M7,9a2,2 0 1,0 4,0a2,2 0 1,0 -4,0 M21 15l-3.086-3.086a2 2 0 0 0-2.828 0L6 21") }

    val ArrowUp: ImageVector by lazy { icon("arrow-up", "M5 12l7-7 7 7 M12 19V5") }
    val ArrowDown: ImageVector by lazy { icon("arrow-down", "M12 5v14 M19 12l-7 7-7-7") }
    val ArrowRight: ImageVector by lazy { icon("arrow-right", "M5 12h14 M12 5l7 7-7 7") }
    val RotateCcw: ImageVector by lazy { icon("rotate-ccw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8 M3 3v5h5") }

    // Section icons (Sorter.SECTION_ICONS)
    val User: ImageVector by lazy { icon("user", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2 M8,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val Briefcase: ImageVector by lazy { icon("briefcase", "M16 20V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16 M4,6h16a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-16a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2Z") }
    val Receipt: ImageVector by lazy { icon("receipt", "M12 17V7 M16 8h-6a2 2 0 0 0 0 4h4a2 2 0 0 1 0 4H8 M4 3a1 1 0 0 1 1-1 1.3 1.3 0 0 1 .7.2l.933.6a1.3 1.3 0 0 0 1.4 0l.934-.6a1.3 1.3 0 0 1 1.4 0l.933.6a1.3 1.3 0 0 0 1.4 0l.933-.6a1.3 1.3 0 0 1 1.4 0l.934.6a1.3 1.3 0 0 0 1.4 0l.933-.6A1.3 1.3 0 0 1 19 2a1 1 0 0 1 1 1v18a1 1 0 0 1-1 1 1.3 1.3 0 0 1-.7-.2l-.933-.6a1.3 1.3 0 0 0-1.4 0l-.934.6a1.3 1.3 0 0 1-1.4 0l-.933-.6a1.3 1.3 0 0 0-1.4 0l-.933.6a1.3 1.3 0 0 1-1.4 0l-.934-.6a1.3 1.3 0 0 0-1.4 0l-.933.6a1.3 1.3 0 0 1-.7.2 1 1 0 0 1-1-1z") }
    val Bell: ImageVector by lazy { icon("bell", "M10.268 21a2 2 0 0 0 3.464 0 M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326") }
    val Newspaper: ImageVector by lazy { icon("newspaper", "M15 18h-5 M18 14h-8 M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-4 0v-9a2 2 0 0 1 2-2h2 M11,6h6a1,1 0 0 1 1,1v2a1,1 0 0 1 -1,1h-6a1,1 0 0 1 -1,-1v-2a1,1 0 0 1 1,-1Z") }
    val Users: ImageVector by lazy { icon("users", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M16 3.128a4 4 0 0 1 0 7.744 M22 21v-2a4 4 0 0 0-3-3.87 M5,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val Tag: ImageVector by lazy { icon("tag", "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z M7,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0") }
    val Plane: ImageVector by lazy { icon("plane", "M17.8 19.2 16 11l3.5-3.5C21 6 21.5 4 21 3c-1-.5-3 0-4.5 1.5L13 8 4.8 6.2c-.5-.1-.9.1-1.1.5l-.3.5c-.2.5-.1 1 .3 1.3L9 12l-2 3H4l-1 1 3 2 2 3 1-1v-3l3-2 3.5 5.3c.3.4.8.5 1.3.3l.5-.2c.4-.3.6-.7.5-1.2") }
    val House: ImageVector by lazy { icon("house", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8 M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
    val Landmark: ImageVector by lazy { icon("landmark", "M10 18v-7 M11.119 2.205a2 2 0 0 1 1.762 0l7.84 3.846A.5.5 0 0 1 20.5 7h-17a.5.5 0 0 1-.22-.949z M14 18v-7 M18 18v-7 M3 22h18 M6 18v-7") }
    val ShoppingBag: ImageVector by lazy { icon("shopping-bag", "M16 10a4 4 0 0 1-8 0 M3.103 6.034h17.794 M3.4 5.467a2 2 0 0 0-.4 1.2V20a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6.667a2 2 0 0 0-.4-1.2l-2-2.667A2 2 0 0 0 17 2H7a2 2 0 0 0-1.6.8z") }
    val GraduationCap: ImageVector by lazy { icon("graduation-cap", "M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57 3.908a2 2 0 0 0 1.66 0z M22 10v6 M6 12.5V16a6 3 0 0 0 12 0v-3.5") }
    val HeartPulse: ImageVector by lazy { icon("heart-pulse", "M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5 M3.22 13H9.5l.5-1 2 4.5 2-7 1.5 3.5h5.27") }
    val Code: ImageVector by lazy { icon("code", "M0 0m16 18 6-6-6-6 M0 0m8 6-6 6 6 6") }
    val Car: ImageVector by lazy { icon("car", "M19 17h2c.6 0 1-.4 1-1v-3c0-.9-.7-1.7-1.5-1.9C18.7 10.6 16 10 16 10s-1.3-1.4-2.2-2.3c-.5-.4-1.1-.7-1.8-.7H5c-.6 0-1.1.4-1.4.9l-1.4 2.9A3.7 3.7 0 0 0 2 12v4c0 .6.4 1 1 1h2 M5,17a2,2 0 1,0 4,0a2,2 0 1,0 -4,0 M9 17h6 M15,17a2,2 0 1,0 4,0a2,2 0 1,0 -4,0") }
    val Gamepad2: ImageVector by lazy { icon("gamepad-2", "M6,11L10,11 M8,9L8,13 M15,12L15.01,12 M18,10L18.01,10 M17.32 5H6.68a4 4 0 0 0-3.978 3.59l-.017.152C2.604 9.416 2 14.456 2 16a3 3 0 0 0 3 3c1 0 1.5-.5 2-1l1.414-1.414A2 2 0 0 1 9.828 16h4.344a2 2 0 0 1 1.414.586L17 18c.5.5 1 1 2 1a3 3 0 0 0 3-3c0-1.545-.604-6.584-.685-7.258q-.01-.075-.017-.151A4 4 0 0 0 17.32 5") }
    val Utensils: ImageVector by lazy { icon("utensils", "M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2 M7 2v20 M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2zm0 0v7") }

    /** Star, filled: a starred message, as on the web. */
    val StarFilled: ImageVector by lazy {
        ImageVector.Builder("star-filled", 24.dp, 24.dp, 24f, 24f)
            .addPath(PathParser().parsePathString("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z").toNodes(), fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black),
                     strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            .build()
    }

    /** The icon for a Sorter.SECTION_ICONS name. */
    fun section(name: String): ImageVector = when (name) {
        "user" -> User; "briefcase" -> Briefcase; "receipt" -> Receipt; "bell" -> Bell; "newspaper" -> Newspaper; "users" -> Users
        "plane" -> Plane; "house" -> House; "landmark" -> Landmark; "shopping-bag" -> ShoppingBag; "graduation-cap" -> GraduationCap
        "heart-pulse" -> HeartPulse; "code" -> Code; "car" -> Car; "gamepad-2" -> Gamepad2; "utensils" -> Utensils; "star" -> Star
        else -> Tag
    }
}
