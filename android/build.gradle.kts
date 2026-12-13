// Plugin versions live in gradle/libs.versions.toml.
// AGP 9 compiles Kotlin itself ("built-in Kotlin"); kotlin-android is only
// declared here to pin the Kotlin version, it is not applied to :app.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
