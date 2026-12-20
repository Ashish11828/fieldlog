package com.fieldlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FieldLogSemanticColors(
    val synced: Color,
    val syncedContainer: Color,
    val onSyncedContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
    val failed: Color,
    val failedContainer: Color,
    val onFailedContainer: Color,
    val offlineBannerSurface: Color,
    val offlineBannerContent: Color,
    val offlineBannerAccent: Color,
)

private val LightSemanticColors = FieldLogSemanticColors(
    synced = SyncedGreen,
    syncedContainer = SyncedGreenContainer,
    onSyncedContainer = SyncedOnGreenContainer,
    pending = PendingAmber,
    pendingContainer = PendingAmberContainer,
    onPendingContainer = PendingOnAmberContainer,
    failed = FailedCrimson,
    failedContainer = FailedCrimsonContainer,
    onFailedContainer = FailedOnCrimsonContainer,
    offlineBannerSurface = OfflineBannerSurface,
    offlineBannerContent = OfflineBannerContent,
    offlineBannerAccent = OfflineBannerAccent,
)

private val DarkSemanticColors = FieldLogSemanticColors(
    synced = SyncedGreenDark,
    syncedContainer = SyncedGreenContainerDark,
    onSyncedContainer = SyncedOnGreenContainerDark,
    pending = PendingAmberDark,
    pendingContainer = PendingAmberContainerDark,
    onPendingContainer = PendingOnAmberContainerDark,
    failed = FailedCrimsonDark,
    failedContainer = FailedCrimsonContainerDark,
    onFailedContainer = FailedOnCrimsonContainerDark,
    offlineBannerSurface = OfflineBannerSurfaceDark,
    offlineBannerContent = OfflineBannerContentDark,
    offlineBannerAccent = OfflineBannerAccentDark,
)

val LocalFieldLogColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = FieldCobalt,
    onPrimary = Color.White,
    primaryContainer = FieldCobaltContainer,
    onPrimaryContainer = FieldOnCobaltContainer,
    secondary = SyncedGreen,
    onSecondary = Color.White,
    secondaryContainer = SyncedGreenContainer,
    onSecondaryContainer = SyncedOnGreenContainer,
    tertiary = PendingAmber,
    onTertiary = Color.White,
    tertiaryContainer = PendingAmberContainer,
    onTertiaryContainer = PendingOnAmberContainer,
    background = FieldPaperBackground,
    onBackground = FieldInk,
    surface = FieldCardSurface,
    onSurface = FieldInk,
    surfaceVariant = FieldSurfaceVariant,
    onSurfaceVariant = FieldInkMuted,
    surfaceContainerLow = FieldPaperBackground,
    surfaceContainer = FieldCardSurface,
    surfaceContainerHigh = FieldSurfaceContainerHigh,
    outline = FieldOutline,
    outlineVariant = FieldOutlineVariant,
    error = FailedCrimson,
    onError = Color.White,
    errorContainer = FailedCrimsonContainer,
    onErrorContainer = FailedOnCrimsonContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = FieldCobaltDark,
    onPrimary = FieldOnCobaltDark,
    primaryContainer = FieldCobaltContainerDark,
    onPrimaryContainer = FieldOnCobaltContainerDark,
    secondary = SyncedGreenDark,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = SyncedGreenContainerDark,
    onSecondaryContainer = SyncedOnGreenContainerDark,
    tertiary = PendingAmberDark,
    onTertiary = Color(0xFF3F2305),
    tertiaryContainer = PendingAmberContainerDark,
    onTertiaryContainer = PendingOnAmberContainerDark,
    background = FieldNightBackground,
    onBackground = FieldNightInk,
    surface = FieldNightCard,
    onSurface = FieldNightInk,
    surfaceVariant = FieldNightSurfaceVariant,
    onSurfaceVariant = FieldNightInkMuted,
    surfaceContainerLow = FieldNightBackground,
    surfaceContainer = FieldNightCard,
    surfaceContainerHigh = FieldNightSurfaceVariant,
    outline = FieldNightOutline,
    outlineVariant = FieldNightOutlineVariant,
    error = FailedCrimsonDark,
    onError = Color(0xFF450A0A),
    errorContainer = FailedCrimsonContainerDark,
    onErrorContainer = FailedOnCrimsonContainerDark,
)

val FieldLogShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun FieldLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalFieldLogColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FieldLogTypography,
            shapes = FieldLogShapes,
            content = content
        )
    }
}

object FieldLogThemeTokens {
    val semantic: FieldLogSemanticColors
        @Composable get() = LocalFieldLogColors.current
}
