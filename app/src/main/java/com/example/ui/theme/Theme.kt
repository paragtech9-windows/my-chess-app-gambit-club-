package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GambitDarkColorScheme = darkColorScheme(
    primary = AntiqueBrass,
    onPrimary = BrassInk,
    primaryContainer = BrassContainer,
    onPrimaryContainer = BrassBright,
    secondary = BaizeEmerald,
    onSecondary = BaizeInk,
    secondaryContainer = BaizeContainer,
    onSecondaryContainer = Color(0xFFBDE8CF),
    tertiary = TerracottaAlert,
    onTertiary = Color(0xFF280804),
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = Color(0xFFFFD0C8),
    background = EspressoVoid,
    onBackground = WarmIvory,
    surface = SmokedMahogany,
    onSurface = WarmIvory,
    surfaceVariant = BurnishedWalnut,
    onSurfaceVariant = MutedLinen,
    outline = WarmEspressoBorder,
    outlineVariant = Color(0xFF2F2821),
    surfaceContainerLowest = Color(0xFF0E0C0B),
    surfaceContainerLow = Color(0xFF191613),
    surfaceContainer = SmokedMahogany,
    surfaceContainerHigh = Color(0xFF26201B),
    surfaceContainerHighest = Color(0xFF312A23)
)

private val GambitLightColorScheme = lightColorScheme(
    primary = ClubBrassDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E2B8),
    onPrimaryContainer = Color(0xFF2C1E05),
    secondary = Color(0xFF2E6F4E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5EDE0),
    onSecondaryContainer = Color(0xFF0B2A1A),
    tertiary = Color(0xFFA84232),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD4),
    onTertiaryContainer = Color(0xFF3B0E08),
    background = AlabasterBg,
    onBackground = DeepWalnutInk,
    surface = ParchmentCard,
    onSurface = DeepWalnutInk,
    surfaceVariant = LinenVariant,
    onSurfaceVariant = WarmTaupeInk,
    outline = Color(0xFFD3C6B2),
    outlineVariant = Color(0xFFE3D9C9)
)

private val GambitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GambitClubTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GambitDarkColorScheme else GambitLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GambitTypography,
        shapes = GambitShapes,
        content = content
    )
}
