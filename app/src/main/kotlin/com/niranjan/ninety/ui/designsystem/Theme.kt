package com.niranjan.ninety.ui.designsystem

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.withContext

// Existing controls use these names until their component migration.
internal object NinetyDimensions {
    val hairline = SpaceTokens.hairline
    val tight = SizeTokens.dot / 2
    val small = SizeTokens.dot
    val medium = SpaceTokens.itemGap
    val content = SpaceTokens.sectionGapCompact
    val gutter = SpaceTokens.screenX
    val touchTarget = SizeTokens.attendButton
    val pill = RoundedCornerShape(RadiusTokens.pill)
    val field = RoundedCornerShape(RadiusTokens.field)
    val panel = CardShape
    val materialPanel = RoundedCornerShape(RadiusTokens.card)
    val listCard = RoundedCornerShape(RadiusTokens.menu)
    val sheet = RoundedCornerShape(topStart = RadiusTokens.sheetTop, topEnd = RadiusTokens.sheetTop)
}

private fun Palette.scheme() = lightColorScheme(
    primary = accent, onPrimary = bg, primaryContainer = bg, onPrimaryContainer = accent,
    secondary = mute, onSecondary = bg, secondaryContainer = bg, onSecondaryContainer = accent,
    tertiary = warn, onTertiary = bg, tertiaryContainer = bg, onTertiaryContainer = warn,
    background = bg, onBackground = ink, surface = bg, onSurface = ink,
    surfaceVariant = bg, onSurfaceVariant = mute, surfaceDim = bg, surfaceBright = bg,
    surfaceContainerLowest = bg, surfaceContainerLow = bg, surfaceContainer = bg,
    surfaceContainerHigh = bg, surfaceContainerHighest = bg, surfaceTint = Color.Transparent,
    outline = mute, outlineVariant = shadowDark, inverseSurface = ink, inverseOnSurface = bg,
    inversePrimary = bg, scrim = scrim, error = danger, onError = bg,
    errorContainer = bg, onErrorContainer = danger,
    primaryFixed = bg, primaryFixedDim = bg, onPrimaryFixed = accent, onPrimaryFixedVariant = ink,
    secondaryFixed = bg, secondaryFixedDim = bg, onSecondaryFixed = mute, onSecondaryFixedVariant = ink,
    tertiaryFixed = bg, tertiaryFixedDim = bg, onTertiaryFixed = warn, onTertiaryFixedVariant = ink,
)

internal val LightColors = LightPalette.scheme()
internal val DarkColors = DarkPalette.scheme()
internal val ActionTypography = TypeTokens.label
private val NinetyTypography = with(TypeTokens) {
    Typography(
        displayLarge = display, displayMedium = display, displaySmall = title,
        headlineLarge = display, headlineMedium = title, headlineSmall = rowTitle,
        titleLarge = rowTitle, titleMedium = itemTitle, titleSmall = label,
        bodyLarge = body, bodyMedium = body, bodySmall = caption,
        labelLarge = label, labelMedium = label, labelSmall = caption,
    )
}

internal data class CautionColors(val foreground: Color, val container: Color)
internal val LightCaution = CautionColors(LightPalette.warn, LightPalette.bg)
internal val DarkCaution = CautionColors(DarkPalette.warn, DarkPalette.bg)
internal val Palette.cardSurface: Color
    get() = lerp(shadowLight, ink, .035f)

// Schedule and course tiles have a charcoal surface in both modes.
@Composable
internal fun CharcoalTileContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPalette provides DarkPalette,
        androidx.compose.material3.LocalContentColor provides DarkPalette.ink,
    ) {
        MaterialTheme(colorScheme = DarkColors, content = content)
    }
}

internal val LocalIslandInset = compositionLocalOf { Metrics.zero }
internal val LocalPalette = compositionLocalOf { LightPalette }
internal val LocalReducedMotion = compositionLocalOf { false }
internal val MaterialTheme.caution: CautionColors
    @Composable get() = with(LocalPalette.current) { CautionColors(warn, bg) }

@Composable
private fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val key = Settings.Global.ANIMATOR_DURATION_SCALE
    fun disabled() = Settings.Global.getFloat(resolver, key, 1f) == 0f
    var reduced by remember(resolver) { mutableStateOf(disabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = disabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

// Compose would otherwise skip even the handoff's reduced-motion color fade at scale zero.
internal object ColorFadeScale : MotionDurationScale { override val scaleFactor = 1f }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun NinetyTheme(
    dark: Boolean = isSystemInDarkTheme(),
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reduced = reducedMotion()
    val target = if (dark) 1f else 0f
    val mix = remember { Animatable(target) }
    LaunchedEffect(target, reduced) {
        if (mix.value != target) {
            if (reduced) withContext(ColorFadeScale) {
                mix.animateTo(target, tween(Motion.reducedFade, easing = Motion.standard))
            } else mix.animateTo(target, tween(Motion.base, easing = Motion.standard))
        }
    }
    val palette = LightPalette.blend(DarkPalette, mix.value)
    CompositionLocalProvider(
        LocalPalette provides palette,
        // Disable Material press overlays for controls and the default clickable indication.
        LocalRippleConfiguration provides null,
        LocalReducedMotion provides reduced,
        LocalHaptics provides rememberHaptics(hapticsEnabled),
    ) {
        MaterialTheme(
            colorScheme = palette.scheme(),
            typography = NinetyTypography,
            shapes = Shapes(extraSmall = NinetyDimensions.field, small = NinetyDimensions.materialPanel,
                medium = NinetyDimensions.materialPanel, large = NinetyDimensions.materialPanel,
                extraLarge = RoundedCornerShape(RadiusTokens.cardLg)),
            content = content,
        )
    }
}
