-keepattributes *Annotation*, InnerClasses, Signature, Exceptions

# 仅保留 @Serializable 数据模型与其生成序列化器（配合 kotlinx-serialization 官方 R8 规则），
# 释放 data 包内网络客户端/HTML 解析器/协程状态机给 R8 裁剪与混淆。
-keep @kotlinx.serialization.Serializable class cn.lazzyy.qingke.** { *; }
-keepclassmembers class cn.lazzyy.qingke.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class **$$serializer {
    *;
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-dontwarn kotlinx.serialization.**

# Ktor 自带 ktor.pro 已保留 volatile 字段与 HttpClientEngineContainer；
# 仅额外保留异常类名，确保 NetworkErrors.kt 通过 Throwable::class.simpleName 准确分类超时与解析异常。
-keepnames class io.ktor.** extends java.lang.Throwable
-keepnames class kotlinx.serialization.** extends java.lang.Throwable

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn kotlinx.datetime.**
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean

# 桌面小组件 Receiver / Config Activity 保持完整符号
-keep class cn.lazzyy.qingke.widget.** { *; }
