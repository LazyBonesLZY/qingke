# 青课（Qingke）

一款面向高校学生的跨平台课表与校园助手（Android & Desktop），基于 **Kotlin Multiplatform + Compose Multiplatform** 构建，包名 `cn.lazzyy.qingke`。

## 核心特性

- **多校与自定义教务**：内置广州软件学院（统一身份认证 + 正方教务）、仲恺农业工程学院、广州理工学院、广东生态工程职业学院、电子科技大学中山学院，并支持自定义接入常见正方 / 强智 / 联奕教务系统。
- **四种界面风格**：在「我的」右上角打开「主题与外观」，实时切换 MIUIX（HyperOS 4 / 3）、Glasmio、Material 或 Fluent。Glasmio 在支持的 Android 设备上使用原生组件，桌面和低版本 Android 使用共享实现。
- **周月课表**：
  - 极简顶栏 + 单行周次快切条，支持跟手弹簧滑动换周、周/月双视图切换、5 天（隐藏周末）与 7 天自适应比例与内容密度。
  - 柔光渐变课程卡片 + 顶部高光描边 + 超椭圆圆角，支持单课自定义配色、个人备注、课程/教室缩写、自定义加课、非本周虚影预览与调休补课。
  - 从课表顶栏搜索课名、缩写、教师、教室、课程号、星期或备注。结果按课程汇总，分行列出每个时段和教室。
- **今日首页与智能情境贴士**：
  - 点选首页日期条预览本周任意一天的实际课程，包含调休和单课调整。圆点提示每天的课程量，最多显示三个；点击「回今天」恢复实时进度与倒计时。
  - 课程按上午、下午、晚上等时段分组。预览其他日期时，隐藏今天的倒计时和实时状态。
  - 内置智能情境贴士（可切换文案风格）：自动识别深夜看课表、周五放学/周末无课、早课冲锋、满课强度、连堂换教室、临近考试倒计时；严格避开正在进行的晚课，绝不在上课时弹出明日剧透。
- **四平台实况通知与高可靠保活**：
  - 支持 **ColorOS 流体云**、**荣耀 MagicOS YOYO / 灵动胶囊**、**小米澎湃 OS 超级岛 / 焦点通知** 与 **Android 16 原生 Live Updates**，并可在设置页自由切换通道风格与课前胶囊文案，不可用时自动优雅回退标准通知。
  - 结合 `ACTION_TIME_TICK` / 亮屏解锁即时校准、9 分钟低频 Doze 校时检查点、精确上下课边界闹钟、短时唤醒锁以及开机/跨天/改时区自愈，彻底解决后台倒计时漂移与停滞。
  - **智能晚间明日预告**：开启后，按 20:30 和当日末课下课后 10 分钟中较晚的时间安排，计划最晚为 23:25。正在上课或明天无课时不发送。
  - **上课自动静音 / 勿扰**：开课自动静音或切至优先勿扰，下课自动恢复课前系统状态，不覆写课中手动调整。
- **成绩、考试、空教室与校园服务**：
  - 成绩加权 GPA 计算、分数段分布、多学期趋势图、关键词与学期筛选。窄屏大字号下，分布图自动改为横向排列。
  - 考试倒计时、教务通知正文、空教室查询、广软宿舍水电与办事大厅/请假集成。
- **桌面小组件与数据互通**：
  - 提供今日课程、一周课表、方形卡片、月历课表 4 种桌面小组件，支持固态/模糊/玻璃样式及应用内一键固定。
  - 支持 JSON 全量备份与恢复，以及标准 `.ics` 日历导出。

## 项目结构

```text
├── androidApp/     # Android 应用壳、清单、签名与构建配置
├── composeApp/     # Kotlin Multiplatform 共享代码（commonMain / androidMain / desktopMain / 测试）
├── docs/           # 实况通知与 OEM 通道说明文档
└── gradle/         # 版本目录（libs.versions.toml）与 Gradle Wrapper
```

## 构建与测试

Kotlin、Compose Multiplatform 和 Miuix 的版本由 [`gradle/libs.versions.toml`](gradle/libs.versions.toml) 统一管理。构建使用 JDK 17 工具链，运行离屏渲染测试还需要用 JDK 21 或更高版本启动 Gradle。

```bash
# 运行全部共享单元测试与 Skiko 离屏渲染回归测试（推荐 JDK 21）
./gradlew :composeApp:desktopTest

# 编译 Android Debug 测试包（JDK 17+）
./gradlew :androidApp:assembleDebug

# 运行桌面端预览
./gradlew :composeApp:run
```

> 签名配置（`keystore.properties`、`*.jks`）与本地路径（`local.properties`）已加入 `.gitignore`，切勿提交至版本库。

## 厂商实况通知说明

关于 ColorOS 流体云、荣耀 MagicOS YOYO / 灵动胶囊、小米超级岛 / 焦点通知及 Android 16 原生实况通知的协议、权限校验与配置方式，请参阅 [docs/LIVE_OEM_PRIVATE_ADAPTERS.md](docs/LIVE_OEM_PRIVATE_ADAPTERS.md)。
