// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    dependencies {
        // LiteRT-LM is built with Kotlin 2.4; AGP 9's built-in Kotlin uses this version. Keep in sync with `kotlin` in libs.versions.toml.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
