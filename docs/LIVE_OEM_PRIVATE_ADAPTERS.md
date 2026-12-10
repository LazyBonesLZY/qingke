# 实况通知与多厂商通道说明

青课在 Android 端实现了统一的四平台实况通知路由与分级回退引擎，并在设置页（「实况通知与提醒」）提供通道风格切换、实时胶囊预览与一键权限体检。

## 支持的通知通道

| 通道 | 适用系统 | 实现方式与特点 |
| --- | --- | --- |
| **ColorOS 流体云** | OPPO / 一加 / 真我（Android 16+） | 使用 Android 16 `Notification.ProgressStyle` + `setRequestPromotedOngoing(true)` + `setShortCriticalText`，显式渲染分钟文案规避流体云吞噬 Chronometer，课前/课中跨阶段双槽位轮换防止模板残留；配置官方凭证后可选启用 T/TAF 283-2025 `IntelligentIntent` 本地意图共享。 |
| **荣耀 YOYO / 灵动胶囊** | 荣耀 MagicOS | Android 16+ 走原生 Promoted Ongoing 实况胶囊；MagicOS 8/9（API < 36）启用原生 `setUsesChronometer(true)` + `setChronometerCountDown(true)` 倒计时与课中进度条，锁屏与息屏由系统流畅跳秒。 |
| **小米超级岛 / 焦点通知** | 小米 / Redmi / POCO（HyperOS 2/3） | 遵循小米官方焦点通知协议（`miui.focus.param` `param_v2` / `param_island`、`miui.focus.pics`、`miui.focus.actions`），使用原生 `timerInfo` 倒计时、`outer_glow` 动效与快捷勿扰按钮；严格校验 `canShowFocus` 权限与官方审批业务标识，未配置或未授权时不注入私有字段，自动回退原生实况或标准通知。 |
| **Android 16 原生实况** | Pixel / 类原生 Android 16+ | 使用 `POST_PROMOTED_NOTIFICATIONS` 与 `ProgressStyle` / `BigTextStyle` 展示状态栏芯片、课中进度与快捷操作。 |
| **标准常驻通知** | 全平台通用兜底 | 当厂商通道不可用、权限未开启或用户手动选择标准通知时，稳定提供含进度条与快捷勿扰按钮的标准常驻通知。 |

## 后台刷新与保活机制

1. **零漂移亮屏刷新**：`LiveForegroundService` 独立维护静默保活通道，真实课程通知携带 `setTimeoutAfter` 独立投递（避免进程被冻结后残留负数倒计时）；同时注册 `ACTION_TIME_TICK`、`ACTION_SCREEN_ON` 与 `ACTION_USER_PRESENT`，亮屏每分钟及解锁瞬间立即校准文案与进度。
2. **Doze 自愈检查点**：活动课程窗口内除上下课精确边界闹钟外，每 9 分钟安排一次低频保活校时（符合 Android Deep Doze `setExactAndAllowWhileIdle` 配额），即便厂商冻结前台服务也能在关键节点恢复。
3. **广播短时唤醒锁**：`LiveTickReceiver`、`LiveDismissReceiver`、`TomorrowReminderReceiver` 与 `WidgetClockReceiver` 均在 `onReceive` 返回前同步持有短时 `PARTIAL_WAKE_LOCK`，避免异步协程执行中途 CPU 再次休眠。
4. **系统事件自愈**：监听 `BOOT_COMPLETED`、`LOCKED_BOOT_COMPLETED`、`DATE_CHANGED`、`TIME_SET`、`TIMEZONE_CHANGED`、`MY_PACKAGE_REPLACED` 与 `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`，自动恢复全部课程闹钟、明日智能预告与桌面小组件。
5. **智能晚间预告避让**：次日课程预告默认 20:30 触发；若当天有晚课且在 20:20 之后下课，自动推迟至最晚一节下课后 10 分钟（最晚 23:25），且在正在上课时静默顺延，绝不打扰晚课。

## 可选官方私有通道配置

如需在正式签名包中启用小米超级岛/焦点通知或 OPPO 本地 `IntelligentIntent` 通道，请在用户级 `~/.gradle/gradle.properties` 或 CI 参数中配置厂商审批的真实参数（默认留空，不注入私有参数）：

```properties
qingkeHyperOsBusiness=YOUR_CONFIRMED_BUSINESS
qingkeOppoIntentName=YOUR_APPROVED_INTENT_NAME
qingkeOppoIntentVersion=YOUR_APPROVED_VERSION
qingkeOppoIntentDescription=青课课程实时进度
qingkeOppoServiceIds=YOUR_APPROVED_SERVICE_ID
qingkeOppoMilestoneUpcoming=YOUR_APPROVED_UPCOMING_CODE
qingkeOppoMilestoneOngoing=YOUR_APPROVED_ONGOING_CODE
qingkeOppoMilestoneEnded=YOUR_APPROVED_ENDED_CODE
```
