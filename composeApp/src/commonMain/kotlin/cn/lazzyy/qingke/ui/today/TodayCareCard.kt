package cn.lazzyy.qingke.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.CareMood
import cn.lazzyy.qingke.data.DailyCareHint
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.Sleep
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 智能情境贴士卡：复用统一的 Miuix 磨砂/玻璃卡片，保持界面简洁一致。 */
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
    QingkeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page),
        insideMargin = Inset.card,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SettingsIconBadge(
                symbol = symbol,
                tint = accent,
                size = 34.dp,
                iconSize = 19.dp,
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
