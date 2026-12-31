package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.prefs.HudTheme

@Immutable
data class JarvisPalette(
    val theme: HudTheme,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val accentAlt: Color,
    val bgVoid: Color,
    val bgHorizon: Color,
    val bgTopRight: Color,
    val bgDeep: Color,
    val panel: Color,
    val panelHigh: Color,
    val panelHighest: Color,
    val border: Color,
    val borderAccent: Color,
    val divider: Color,
    val primaryContainer: Color,
    val secondaryContainer: Color,
    val tertiaryContainer: Color,
    val hudCarbon: Color,
    val hudPanel: Color,
    val dockBg: Color,
    val askGradTop: Color,
    val askGradMid: Color,
    val askGradBot: Color,
    val micGradStart: Color,
    val micGradEnd: Color,
    val orbTint: Color,
    val orbRimA: Color,
    val orbRimB: Color,
    val inkPrimary: Color,
    val inkMuted: Color,
)

val StarkBluePalette = JarvisPalette(
    theme = HudTheme.STARK_BLUE,
    primary = ElectricCyan,
    secondary = SapphireBlue,
    tertiary = AuroraViolet,
    accentAlt = Color(0xFFFFB300),
    bgVoid = Color(0xFF02040A),
    bgHorizon = Color(0xFF1557C0),
    bgTopRight = Color(0xFF193C8C),
    bgDeep = Color(0xFF0A245C),
    panel = GlassNavy,
    panelHigh = ElevatedNavy,
    panelHighest = HighNavy,
    border = GlassBorder,
    borderAccent = CyanBorder,
    divider = SubtleDivider,
    primaryContainer = DeepCyanContainer,
    secondaryContainer = DeepSapphireContainer,
    tertiaryContainer = DeepVioletContainer,
    hudCarbon = Color(0xFF0A0B0E),
    hudPanel = Color(0xFF101520),
    dockBg = Color(0xFF04060D),
    askGradTop = Color(0xFF4C8BE6),
    askGradMid = Color(0xFF7CB6F5),
    askGradBot = Color(0xFF5D9CEB),
    micGradStart = Color(0xFF3EA8FF),
    micGradEnd = Color(0xFF5B4BDB),
    orbTint = Color.Transparent,
    orbRimA = Color(0xFF93D5FF),
    orbRimB = Color(0xFF7C3AED),
    inkPrimary = IceWhite,
    inkMuted = MistBlue,
)

val IronManPalette = JarvisPalette(
    theme = HudTheme.IRON_MAN,
    primary = Color(0xFFFFB300),
    secondary = Color(0xFFFF3B30),
    tertiary = Color(0xFFFF7A00),
    accentAlt = Color(0xFFFFD54F),
    bgVoid = Color(0xFF0A0404),
    bgHorizon = Color(0xFFA61C1C),
    bgTopRight = Color(0xFF8A3D00),
    bgDeep = Color(0xFF4A0D0D),
    panel = Color(0xFF1A0E0E),
    panelHigh = Color(0xFF281414),
    panelHighest = Color(0xFF381C1C),
    border = Color(0xFF4A231B),
    borderAccent = Color(0xFFB37412),
    divider = Color(0xFF331814),
    primaryContainer = Color(0xFF422800),
    secondaryContainer = Color(0xFF4A1210),
    tertiaryContainer = Color(0xFF421F00),
    hudCarbon = Color(0xFF0B0505),
    hudPanel = Color(0xFF170C0C),
    dockBg = Color(0xFF0A0404),
    askGradTop = Color(0xFFB83B28),
    askGradMid = Color(0xFFE09124),
    askGradBot = Color(0xFFA83220),
    micGradStart = Color(0xFFFFB300),
    micGradEnd = Color(0xFFD92626),
    orbTint = Color(0xFFFF8800),
    orbRimA = Color(0xFFFFD54F),
    orbRimB = Color(0xFFFF3B30),
    inkPrimary = Color(0xFFFFF6EB),
    inkMuted = Color(0xFFE0C2AD),
)

val StealthBlackPalette = JarvisPalette(
    theme = HudTheme.STEALTH_BLACK,
    primary = Color(0xFFD4DFEC),
    secondary = Color(0xFF7E8FA6),
    tertiary = Color(0xFFA3B1C6),
    accentAlt = Color(0xFFE2E8F0),
    bgVoid = Color(0xFF020304),
    bgHorizon = Color(0xFF262E3A),
    bgTopRight = Color(0xFF1F252E),
    bgDeep = Color(0xFF14181F),
    panel = Color(0xFF0D1014),
    panelHigh = Color(0xFF161B22),
    panelHighest = Color(0xFF212832),
    border = Color(0xFF2A313C),
    borderAccent = Color(0xFF556275),
    divider = Color(0xFF1E242D),
    primaryContainer = Color(0xFF202731),
    secondaryContainer = Color(0xFF1B212A),
    tertiaryContainer = Color(0xFF252C36),
    hudCarbon = Color(0xFF050608),
    hudPanel = Color(0xFF0E1116),
    dockBg = Color(0xFF040507),
    askGradTop = Color(0xFF2E3744),
    askGradMid = Color(0xFF4B5768),
    askGradBot = Color(0xFF2B3440),
    micGradStart = Color(0xFF94A3B8),
    micGradEnd = Color(0xFF334155),
    orbTint = Color(0xFF64748B),
    orbRimA = Color(0xFFE2E8F0),
    orbRimB = Color(0xFF64748B),
    inkPrimary = Color(0xFFF3F6FA),
    inkMuted = Color(0xFF9AA7B8),
)

val MatrixGreenPalette = JarvisPalette(
    theme = HudTheme.MATRIX_GREEN,
    primary = Color(0xFF00FF66),
    secondary = Color(0xFF00B84D),
    tertiary = Color(0xFF66FF99),
    accentAlt = Color(0xFFA3FF12),
    bgVoid = Color(0xFF020703),
    bgHorizon = Color(0xFF087A37),
    bgTopRight = Color(0xFF065C2A),
    bgDeep = Color(0xFF043318),
    panel = Color(0xFF07140C),
    panelHigh = Color(0xFF0C2114),
    panelHighest = Color(0xFF12301E),
    border = Color(0xFF144026),
    borderAccent = Color(0xFF1B8F4C),
    divider = Color(0xFF0F301C),
    primaryContainer = Color(0xFF05381A),
    secondaryContainer = Color(0xFF062E16),
    tertiaryContainer = Color(0xFF083D1D),
    hudCarbon = Color(0xFF030804),
    hudPanel = Color(0xFF07120B),
    dockBg = Color(0xFF020704),
    askGradTop = Color(0xFF0E8A43),
    askGradMid = Color(0xFF26B863),
    askGradBot = Color(0xFF0B7036),
    micGradStart = Color(0xFF00E65C),
    micGradEnd = Color(0xFF007A33),
    orbTint = Color(0xFF00E65C),
    orbRimA = Color(0xFF66FF99),
    orbRimB = Color(0xFF00B84D),
    inkPrimary = Color(0xFFE9FFF0),
    inkMuted = Color(0xFF9AD9B2),
)

fun paletteFor(theme: HudTheme): JarvisPalette = when (theme) {
    HudTheme.STARK_BLUE -> StarkBluePalette
    HudTheme.IRON_MAN -> IronManPalette
    HudTheme.STEALTH_BLACK -> StealthBlackPalette
    HudTheme.MATRIX_GREEN -> MatrixGreenPalette
}

val LocalJarvisPalette = staticCompositionLocalOf { StarkBluePalette }

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    hudTheme: HudTheme = HudTheme.STARK_BLUE,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(hudTheme)
    val scheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.bgVoid,
        primaryContainer = palette.primaryContainer,
        onPrimaryContainer = palette.inkPrimary,
        secondary = palette.secondary,
        onSecondary = palette.bgVoid,
        secondaryContainer = palette.secondaryContainer,
        onSecondaryContainer = palette.inkPrimary,
        tertiary = palette.tertiary,
        onTertiary = palette.bgVoid,
        tertiaryContainer = palette.tertiaryContainer,
        onTertiaryContainer = palette.inkPrimary,
        background = palette.bgVoid,
        onBackground = palette.inkPrimary,
        surface = palette.panel,
        onSurface = palette.inkPrimary,
        surfaceVariant = palette.panelHigh,
        onSurfaceVariant = palette.inkMuted,
        surfaceContainerLowest = palette.bgVoid,
        surfaceContainerLow = palette.hudCarbon,
        surfaceContainer = palette.panel,
        surfaceContainerHigh = palette.panelHigh,
        surfaceContainerHighest = palette.panelHighest,
        outline = palette.border,
        outlineVariant = palette.divider,
        error = ErrorCoral,
        onError = palette.bgVoid,
        errorContainer = DeepErrorContainer,
        onErrorContainer = palette.inkPrimary,
    )

    CompositionLocalProvider(LocalJarvisPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = JarvisTypography,
            shapes = JarvisShapes,
            content = content,
        )
    }
}
