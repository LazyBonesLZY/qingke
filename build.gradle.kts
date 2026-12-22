plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
}

// compose-material3 1.13.0 传递依赖 kotlinx-datetime 0.7.1（移除了 0.6.x 的 Clock.System / Instant ABI）；
// 全工程未使用 Material3 DatePicker，统一对齐到 0.6.2 以确保 Android / Desktop 运行时 ABI 一致。
subprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-datetime")) {
                useVersion("0.6.2")
            }
        }
    }
}
