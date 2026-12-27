package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

/** 输入即过滤；清空只改文本，不退出搜索。键盘搜索键收起输入法，留出浏览结果的空间。 */
@Composable
internal fun SearchField(state: TextFieldState, hint: String, limit: Int) {
    val focus = LocalFocusManager.current
    val palette = QingkeAdaptiveTheme.palette
    val miuix = palette.mode == QingkeUiMode.Miuix
    QingkeTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        label = hint,
        useLabelAsPlaceholder = true,
        inputTransformation = InputTransformation.maxLengthTrim(limit),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        cornerRadius = when (palette.mode) {
            QingkeUiMode.Material -> 26.dp
            QingkeUiMode.Glasmio -> 18.dp
            else -> palette.innerRadius
        },
        leadingIcon = {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                contentDescription = null,
                modifier = Modifier.padding(start = if (miuix) Space.m else 0.dp, end = if (miuix) Space.s else 0.dp).size(18.dp),
                tint = palette.secondaryInk,
            )
        },
        trailingIcon = if (state.text.isNotEmpty()) {
            {
                QingkeIconButton(
                    onClick = { state.setTextAndPlaceCursorAtEnd("") },
                    modifier = Modifier.semantics { contentDescription = "清空搜索" },
                    minSize = 30.dp,
                ) {
                    Canvas(Modifier.size(16.dp)) {
                        val stroke = 1.8.dp.toPx()
                        val offset = Offset(size.width * 0.3f, size.height * 0.3f)
                        drawLine(palette.secondaryInk, center - offset, center + offset, stroke, StrokeCap.Round)
                        val other = offset.copy(x = -offset.x)
                        drawLine(palette.secondaryInk, center - other, center + other, stroke, StrokeCap.Round)
                    }
                }
            }
        } else null,
    )
}
