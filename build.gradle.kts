plugins {
    id("com.android.application").apply(false)
    alias(libs.plugins.ksp).apply(false)
    alias(libs.plugins.detekt).apply(false)
    alias(libs.plugins.compose.compiler).apply(false)
}
