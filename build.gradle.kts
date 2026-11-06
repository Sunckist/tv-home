plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 has Kotlin built in; declaring the Kotlin plugin here only pins its version.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
