package cn.lazzyy.qingke.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.CareMood
import cn.lazzyy.qingke.data.DailyCareHint
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.Sleep
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** OS4 智能情境贴士卡：按场景匹配 Miuix Symbol 图标与柔光微渐变，无弹窗压力。 */
@Composable
internal fun TodayCareCard(hint: DailyCareHint) {
    val dark = LocalQingkeDark.current
    val (symbol, accent) = when (hint.mood) {
        CareMood.Exam -> MiuixIcons.Symbol.Alarm to Tone.danger()
        CareMood.Room -> MiuixIcons.Symbol.Location to Tone.warning()
        CareMood.Night -> MiuixIcons.Symbol.Sleep to if (dark) Color(0xFFA98CFF) else Color(0xFF6B4CE6)
        CareMood.Weekend -> MiuixIcons.Symbol.Smile to Tone.success()
        CareMood.Cheer -> MiuixIcons.Symbol.Starred to MiuixTheme.colorScheme.primary
        CareMood.Busy -> MiuixIcons.Symbol.Timer to Tone.warning()
        CareMood.Info -> MiuixIcons.Symbol.Schedule to MiuixTheme.colorScheme.primary
    }
    val shape = Radius.squircle(GlassCardDefaults.CornerRadius)
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page),
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = if (dark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                )
                .border(
                    width = 0.6.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (dark) 0.28f else 0.18f),
                            Color.Transparent,
                        ),
                    ),
                    shape = shape,
                )
                .padding(Inset.card),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SettingsIconBadge(
                    symbol = symbol,
                    tint = accent,
                    size = 36.dp,
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(
                        hint.title,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        hint.detail,
                        modifier = Modifier.padding(top = 3.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Tone.muted(),
                    )
                }
            }
        }
    }
}
