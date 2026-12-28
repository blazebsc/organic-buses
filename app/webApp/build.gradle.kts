plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    js {
        browser()
        useEsModules()
        binaries.executable()
    }

    sourceSets {
        jsMain.dependencies {
            implementation(project(":app:shared"))
            implementation(libs.compose.ui)
            implementation(libs.wrappers.browser)
            implementation(libs.maplibre.compose)
            implementation(npm("@js-joda/timezone", "2.22.0"))
        }
    }
}
