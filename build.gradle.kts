// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
    // AGP 9 ships built-in Kotlin (KGP 2.2.10 for AGP 9.4.x). KSVG requires
    // Kotlin 2.4 metadata, so KGP 2.4.20 is put on the buildscript classpath
    // here (apply false). Modules keep using AGP's built-in Kotlin.
    alias(libs.plugins.kotlin.android) apply false
}