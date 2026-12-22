import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(17)

    // Miuix 0.9.5-rc05 桌面 artifact 为 Java 21 字节码。测试执行器跟随当前 JVM：
    // JDK 21+ 上跑离屏渲染测试，JDK 17（CI）跳过并保留纯逻辑回归。
    // 渲染测试一律按 `*RenderTest` 命名，新加渲染测试不用再改这里；
    // 之前 TodayRenderTest 就是漏登记，CI（JDK 17）上整批 UnsupportedClassVersionError。
    tasks.withType<Test>().configureEach {
        val current = JavaVersion.current()
        if (current >= JavaVersion.VERSION_21) {
            javaLauncher.set(
                javaToolchains.launcherFor {
                    languageVersion.set(JavaLanguageVersion.of(current.majorVersion))
                },
            )
            systemProperty("qingke.render.tests", "true")
        } else {
            exclude("**/*RenderTest.class")
        }
    }

    android {
        namespace = "cn.lazzyy.qingke.shared"
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        androidResources {
            enable = true
        }
    }

    jvm("desktop")

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.ui)
                implementation(libs.compose.animation)
                implementation(libs.compose.material3)
                implementation(libs.material.kolor.material3)
                implementation(libs.miuix.ui)
                implementation(libs.miuix.preference)
                implementation(libs.miuix.icons.symbol)
                implementation(libs.miuix.blur)
                implementation(libs.miuix.material)
                implementation(libs.miuix.squircle)
                implementation(libs.miuix.core)
                implementation(libs.miuix.glass)
                implementation(libs.miuix.nav)
                implementation(libs.ktor.client.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
            }
        }
        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.core.ktx)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.glasmio.core)
                implementation(libs.glasmio.glass)
                implementation(libs.glasmio.icons)
                implementation(libs.glasmio.ui)
                implementation(libs.glasmio.preference)
                implementation(libs.glasmio.scaffold.get().toString()) {
                    exclude(group = "top.yukonga.miuix.kmp")
                }
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.cio)
                implementation(libs.miuix.window)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "cn.lazzyy.qingke.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "qingke"
            packageVersion = "2.0.5"
        }
    }
}
