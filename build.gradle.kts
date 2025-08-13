// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    id("com.google.gms.google-services") version "4.4.0" apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Add this buildscript block if not using version catalogs for all dependencies
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // Add any classpath dependencies that aren't in your version catalog
        classpath("com.google.firebase:firebase-crashlytics-gradle:2.9.9")
    }
}