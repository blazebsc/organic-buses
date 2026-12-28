import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// MapLibre desktop artifacts ship Java 25+ bytecode; this module targets Java 25 to match.
java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}

kotlin {
    compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25 }
}

// MapLibre desktop artifacts ship Java 25+ bytecode; run them on a JDK that can load them.
tasks.register<JavaExec>("runBuses") {
    group = "application"
    description = "Run the desktop app on a JDK new enough for MapLibre desktop artifacts"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "eu.org.blake7.organicbuses.MainKt"
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    setExecutable("/usr/lib/jvm/java-27-openjdk/bin/java")
}

dependencies {
    implementation(project(":app:shared"))

    implementation(compose.desktop.currentOs)
    // desktop presentation host classes live in the main artifact on 0.20
    implementation("org.maplibre.compose:maplibre-compose:0.20.0")
    implementation(libs.kotlinx.coroutinesSwing)

    // MapLibre desktop render backend (native lib) — Vulkan; the EGL backend fails on NVIDIA+Wayland
    runtimeOnly("org.maplibre.compose:maplibre-compose-runtime-vulkan-linux-x64:0.20.0")

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "eu.org.blake7.organicbuses.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "eu.org.blake7.organicbuses"
            packageVersion = "1.0.0"
        }
    }
}