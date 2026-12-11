// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package cn.lazzyy.qingke.ui.blur

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 纯色背景采样源：[isCoordinatesDependent] 为 false，
 * 列表快速滚动时 DrawBackdropNode 不会因窗口坐标变化逐帧重录与重跑着色器。
 */
@Stable
class SolidColorBackdrop(val color: Color) : Backdrop {
    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        drawRect(color)
    }

    override fun equals(other: Any?): Boolean =
        other is SolidColorBackdrop && other.color == color

    override fun hashCode(): Int = color.hashCode()
}

@Composable
fun rememberSolidColorBackdrop(color: Color): Backdrop =
    remember(color) { SolidColorBackdrop(color) }

@Stable
class CombinedBackdrop(
    val first: Backdrop,
    val second: Backdrop,
) : Backdrop {

    override val isCoordinatesDependent: Boolean = first.isCoordinatesDependent || second.isCoordinatesDependent

    override val offsetResidualX: Float
        get() = if (first.isCoordinatesDependent) first.offsetResidualX else second.offsetResidualX
    override val offsetResidualY: Float
        get() = if (first.isCoordinatesDependent) first.offsetResidualY else second.offsetResidualY

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        with(first) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        with(second) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
    }
}

@Composable
fun rememberCombinedBackdrop(first: Backdrop, second: Backdrop): Backdrop =
    remember(first, second) { CombinedBackdrop(first, second) }
