package cn.lazzyy.qingke.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.Space
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val range = QingkeWidgets.rangeOf(this, id)
        val initialStyle = QingkeWidgets.styleOf(this, id)
        val snap = QingkeWidgets.snapshot(this)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        setContent {
            QingkeTheme(settings = snap.settings) {
                var selected by remember { mutableStateOf(initialStyle) }
                val dark = LocalQingkeDark.current
                val aspect = when (range) {
                    WidgetRange.Square -> 1f
                    WidgetRange.Week -> 1.33f
                    WidgetRange.Month -> 1.0f
                    WidgetRange.TodayTomorrow -> 2.0f
                    WidgetRange.Day -> 1.95f
                }
                val previewBitmap = remember(selected, range, dark) {
                    val wDp = when (range) {
                        WidgetRange.Square -> 158f
                        WidgetRange.Week, WidgetRange.Month -> 320f
                        WidgetRange.TodayTomorrow, WidgetRange.Day -> 320f
                    }
                    val hDp = wDp / aspect
                    QingkeWidgets.renderPreviewDp(
                        context = this@WidgetConfigActivity,
                        range = range,
                        style = selected,
                        widthDp = wDp,
                        heightDp = hDp,
                        snap = snap,
                    ).asImageBitmap()
                }
                val microPreviewBitmap = remember(selected, range, dark) {
                    if (range == WidgetRange.Square) {
                        QingkeWidgets.renderPreviewDp(
                            context = this@WidgetConfigActivity,
                            range = WidgetRange.Square,
                            style = selected,
                            widthDp = 74f,
                            heightDp = 74f,
                            snap = snap,
                        ).asImageBitmap()
                    } else null
                }

                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(WindowInsets.statusBars.asPaddingValues())
                        .padding(WindowInsets.navigationBars.asPaddingValues())
                        .padding(vertical = Space.l),
                ) {
                    ScreenHeader("", "小组件样式", "实时预览效果，添加到桌面后可自由缩放")
                    Spacer(Modifier.height(Space.m))

                    // 模拟桌面壁纸衬底，直观对比磨砂 / 玻璃 / 纯色三种通透度
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Inset.page)
                            .clip(Radius.large)
                            .background(
                                Brush.linearGradient(
                                    if (dark) {
                                        listOf(Color(0xFF1A2848), Color(0xFF341E46), Color(0xFF1A3A48))
                                    } else {
                                        listOf(Color(0xFFBFDFFF), Color(0xFFF6D2EA), Color(0xFFCFF3E8))
                                    },
                                ),
                            )
                            .padding(Space.l),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (range == WidgetRange.Square && microPreviewBitmap != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Space.m, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = microPreviewBitmap,
                                    contentDescription = "1×1 小组件预览",
                                    modifier = Modifier.size(82.dp),
                                    contentScale = ContentScale.Fit,
                                )
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "2×2 小组件预览",
                                    modifier = Modifier.size(164.dp),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                        } else {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "小组件实时预览",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }

                    SmallTitle(text = "材质外观")
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Inset.page),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        listOf(
                            Triple(WidgetStyle.Blur, "轻透磨砂（推荐）", "柔和半透明雾面底，壁纸透光且文字清晰"),
                            Triple(WidgetStyle.Glass, "晶透玻璃", "高通透液态玻璃与上下柔光边，贴合壁纸"),
                            Triple(WidgetStyle.Solid, "经典纯色", "不透明简洁卡片，极致对比度"),
                        ).forEach { (style, name, desc) ->
                            RadioButtonPreference(
                                title = name,
                                summary = desc,
                                selected = selected == style,
                                radioButtonLocation = RadioButtonLocation.End,
                                onClick = { selected = style },
                            )
                        }
                    }

                    Spacer(Modifier.height(Space.l))
                    Button(
                        onClick = { finishWith(id, selected) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Inset.page),
                        minHeight = 48.dp,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("应用到桌面小组件")
                    }
                }
            }
        }
    }

    private fun finishWith(id: Int, style: WidgetStyle) {
        QingkeWidgets.saveStyle(this, id, style)
        val manager = AppWidgetManager.getInstance(this)
        QingkeWidgets.update(this, manager, id, QingkeWidgets.rangeOf(this, id))
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }
}
