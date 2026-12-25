package cn.lazzyy.qingke.ui.adaptive

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders
import io.github.neoruaa.glasmio.glass.GlassBoxShadowAlpha
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.navigationGlassBackground
import io.github.neoruaa.glasmio.glass.navigationGlassBoxShadow
import io.github.neoruaa.glasmio.glass.rememberNavigationInnerShadows
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

private val LocalGlasmioBottomBarBackdrop = compositionLocalOf<Backdrop?> { null }

actual fun isNativeGlasmioBottomBarSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun GlasmioBottomBarBackdropHost(
    enabled: Boolean,
    content: @Composable (sourceModifier: Modifier) -> Unit,
) {
    val active = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val activeBackdrop: Backdrop?
    val sourceMod: Modifier
    if (active) {
        val rootBackdrop = LocalGlassBackdrop.current
        val pageBackdrop = rememberLayerBackdrop()
        activeBackdrop = rememberCombinedBackdrop(rootBackdrop, pageBackdrop)
        sourceMod = Modifier
            .glassBackdropSource(pageBackdrop)
            .trackBackdropPosition(pageBackdrop)
    } else {
        activeBackdrop = null
        sourceMod = Modifier
    }
    CompositionLocalProvider(LocalGlasmioBottomBarBackdrop provides activeBackdrop) {
        content(sourceMod)
    }
}

@Composable
actual fun Modifier.glasmioBottomBarNativeSurface(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
): Modifier {
    if (!blurEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val activeBackdrop = LocalGlasmioBottomBarBackdrop.current ?: LocalGlassBackdrop.current
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val innerShadows = rememberNavigationInnerShadows(enabled = true)
    return this
        .navigationGlassBoxShadow(
            shape = { shape },
            alpha = GlassBoxShadowAlpha,
            layerBlock = {},
        )
        .navigationGlassBackground(
            backdrop = activeBackdrop,
            shape = { shape },
            containerColor = colors.container,
            navigationMaterial = true,
            innerShadows = innerShadows,
            isDark = dark,
            appearance = appearance,
            material = NavigationGlassMaterial.RegularMedium,
        )
}

@Composable
actual fun Modifier.glasmioBottomBarNativeIndicator(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
    pressProgress: () -> Float,
    restingColor: Color,
): Modifier {
    if (!blurEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val activeBackdrop = LocalGlasmioBottomBarBackdrop.current ?: LocalGlassBackdrop.current
    val appearance = LocalGlassAppearance.current
    val canRefract = supportsLiquidGlassShaders() && appearance.usesRefraction
    return this.drawPlainBackdrop(
        backdrop = activeBackdrop,
        shape = { shape },
        effects = {
            if (canRefract) {
                nativeControlLens(
                    style = NativeControlLensStyle.TabBarIndicator,
                    liftProgress = pressProgress(),
                    isDark = dark,
                    restingColor = restingColor,
                    tint = Color.Unspecified,
                )
            }
        },
        onDrawSurface = {
            if (!canRefract) {
                drawRect(restingColor)
            }
        },
    )
}
