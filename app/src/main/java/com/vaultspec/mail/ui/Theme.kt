package com.vaultspec.mail.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.vaultspec.mail.R
import com.vaultspec.mail.sort.Section
import com.vaultspec.mail.sort.Sorter

// ─── Tokens ──────────────────────────────────────────────────────────────────
// The Security envelope look, the same values as web/src/styles.css: paper and navy ink, wax-seal red only for the
// seal, unread mail and danger, and the fine tint printed inside envelopes for what is still sealed.

@Immutable
data class MailColors(
    val background: Color, val side: Color, val surface: Color, val raised: Color, val pressed: Color,
    val outline: Color, val strong: Color,
    val text: Color, val body: Color, val muted: Color, val faint: Color,
    /** [accent] is the ink that fills the one primary control, under [onAccent]; [accentText] is for links. */
    val accent: Color, val onAccent: Color, val accentText: Color,
    /** Wax-seal red: the seal, unread mail, the caret. [tint] draws the envelope's security pattern. */
    val seal: Color, val tint: Color,
    val success: Color, val danger: Color, val favorite: Color, val dark: Boolean,
    /** Section inks for the stored palette (Sorter.PALETTE), drawn for this theme. */
    val sectionInks: List<Color>,
)

// Contrast (WCAG AA): every text colour passes 4.5:1 on its grounds, faint included, in both themes.
private val DarkColors = MailColors(
    background = Color(0xFF0D1322), side = Color(0xFF111A2C), surface = Color(0xFF152035), raised = Color(0xFF1C2842),
    pressed = Color(0xFF24314F), outline = Color(0xFF222E47), strong = Color(0xFF34425F),
    text = Color(0xFFEEF1F7), body = Color(0xFFC8CFDD), muted = Color(0xFFA0AAC0), faint = Color(0xFF8E99B2),
    accent = Color(0xFFE8ECF5), onAccent = Color(0xFF101A2E), accentText = Color(0xFFA9BFF2),
    seal = Color(0xFFE2656C), tint = Color(0xFF8B98B3),
    success = Color(0xFF6CC79A), danger = Color(0xFFF07A72), favorite = Color(0xFFE5B350), dark = true,
    sectionInks = listOf(0xFFEEF1F7, 0xFF7FA6EC, 0xFF6CC79A, 0xFF6EC3D3, 0xFFE0B55A, 0xFFEC84AE, 0xFFA9C868, 0xFFEE9670, 0xFFB59AE6, 0xFFD8C25A, 0xFFE68CC0).map { Color(it) },
)
private val LightColors = MailColors(
    background = Color(0xFFFBFBF8), side = Color(0xFFF1F3F7), surface = Color(0xFFF4F5F8), raised = Color(0xFFE9ECF2),
    pressed = Color(0xFFDFE3EB), outline = Color(0xFFE1E5EC), strong = Color(0xFFC6CDD9),
    text = Color(0xFF16213A), body = Color(0xFF34405A), muted = Color(0xFF56607A), faint = Color(0xFF626B82),
    accent = Color(0xFF16213A), onAccent = Color.White, accentText = Color(0xFF24448A),
    seal = Color(0xFFA3242B), tint = Color(0xFF5D6B85),
    success = Color(0xFF2C6A4C), danger = Color(0xFFB3261E), favorite = Color(0xFFA86A12), dark = false,
    sectionInks = listOf(0xFF16213A, 0xFF2F5FA8, 0xFF2C7A55, 0xFF2B7A8C, 0xFF9A6B12, 0xFFB0356A, 0xFF5F7A1E, 0xFFB5532C, 0xFF6F4FA0, 0xFF8A7414, 0xFFA8457E).map { Color(it) },
)

val LocalMailColors = staticCompositionLocalOf { DarkColors }
val Palette: MailColors @Composable get() = LocalMailColors.current

/** The Mail icon's tile: solid wax-seal red, the same in both themes. */
val LogoRed = Color(0xFFA3242B)

/** Starred mail: the theme's amber. */
val Favorite: Color @Composable get() = Palette.favorite

/**
 * A section's ink. Stored colours are Sorter.PALETTE values, shared with the web and synced settings; each one is
 * drawn in its ink for this theme, as the web's ink() does. A colour outside the palette keeps its own hex.
 */
@Composable
fun Section.ink(): Color {
    val i = Sorter.PALETTE.indexOfFirst { it.equals(color, ignoreCase = true) }
    return if (i >= 0) Palette.sectionInks[i] else parseHex(color) ?: Palette.faint
}

fun parseHex(hex: String): Color? =
    hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }


fun initials(name: String, email: String): String {
    val words = name.filter { it.isLetterOrDigit() || it == ' ' }.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val s = ((words.firstOrNull()?.take(1) ?: "") + (if (words.size > 1) words.last().take(1) else "")).uppercase()
    return s.ifEmpty { email.take(1).uppercase() }
}

/** 4pt steps. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii, as on the web: 6 (controls, rows), 8 (grouped lists, sheets), 12 (dialogs). */
object Radius {
    val small = 10.dp
    val medium = 14.dp
    val large = 18.dp
}

/** Buttons and chips: softly rounded, like the web's 10px controls. (The name stays from the older pill look.) */
val Pill: Shape = RoundedCornerShape(Radius.small)

// Public Sans for the interface, Source Serif 4 for subjects and titles: one variable file each (OFL, see licenses/).
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: FontWeight) =
    Font(res, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Sans = FontFamily(
    variable(R.font.public_sans, FontWeight.Normal), variable(R.font.public_sans, FontWeight.Medium),
    variable(R.font.public_sans, FontWeight.SemiBold), variable(R.font.public_sans, FontWeight.Bold),
)
val Serif = FontFamily(variable(R.font.source_serif_4, FontWeight.SemiBold), variable(R.font.source_serif_4, FontWeight.Bold))

private fun style(size: Double, weight: FontWeight, line: Double = size * 1.4, tracking: Double = 0.0, features: String? = null, family: FontFamily = Sans) =
    TextStyle(fontFamily = family, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = tracking.sp,
              fontFeatureSettings = features)

private val MailTypography = Typography(
    displaySmall = style(32.0, FontWeight.SemiBold, line = 40.0, tracking = -0.4, family = Serif),
    headlineLarge = style(28.0, FontWeight.SemiBold, line = 34.0, tracking = -0.3, family = Serif),
    headlineMedium = style(24.0, FontWeight.SemiBold, line = 30.0, tracking = -0.25, family = Serif),
    headlineSmall = style(21.0, FontWeight.SemiBold, line = 27.0, tracking = -0.2, family = Serif),
    titleLarge = style(18.0, FontWeight.SemiBold, tracking = -0.2), titleMedium = style(16.0, FontWeight.SemiBold, tracking = -0.1),
    titleSmall = style(14.0, FontWeight.SemiBold), bodyLarge = style(16.0, FontWeight.Normal, line = 24.0),
    bodyMedium = style(14.0, FontWeight.Normal), bodySmall = style(13.0, FontWeight.Normal),
    labelLarge = style(15.0, FontWeight.SemiBold), labelMedium = style(13.0, FontWeight.Medium, features = "tnum"),
    labelSmall = style(12.0, FontWeight.Medium, features = "tnum"),
)

private val MailShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.small), small = RoundedCornerShape(Radius.small),
    medium = RoundedCornerShape(Radius.medium), large = RoundedCornerShape(Radius.large), extraLarge = RoundedCornerShape(Radius.large),
)

/** Light, dark, or the same as Android, kept in the app's preferences. */
object Appearance {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    private var state: MutableState<String>? = null
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun mode(context: Context): MutableState<String> =
        state ?: mutableStateOf(prefs(context).getString("mode", SYSTEM) ?: SYSTEM).also { state = it }

    fun set(context: Context, mode: String) {
        mode(context).value = mode
        prefs(context).edit().putString("mode", mode).apply()
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun MailTheme(content: @Composable () -> Unit) {
    val dark = when (Appearance.mode(LocalContext.current).value) {
        Appearance.DARK -> true
        Appearance.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        view.context.activity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.accentText, onPrimary = p.onAccent, primaryContainer = p.raised, onPrimaryContainer = p.text,
        secondary = p.muted, onSecondary = p.background, secondaryContainer = p.pressed, onSecondaryContainer = p.text,
        tertiary = p.muted, background = p.background, onBackground = p.text, surface = p.background, onSurface = p.text,
        surfaceVariant = p.raised, onSurfaceVariant = p.muted, outline = p.strong, outlineVariant = p.outline,
        surfaceContainerLowest = p.background, surfaceContainerLow = p.side, surfaceContainer = p.surface,
        surfaceContainerHigh = p.raised, surfaceContainerHighest = p.pressed, surfaceTint = Color.Transparent,
        inverseSurface = p.text, inverseOnSurface = p.background, error = p.danger, onError = Color.White,
    )
    CompositionLocalProvider(LocalMailColors provides p) {
        MaterialTheme(colorScheme = scheme, typography = MailTypography, shapes = MailShapes) {
            CompositionLocalProvider(LocalContentColor provides p.text, content = content)
        }
    }
}
