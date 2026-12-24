package com.xylon.todo.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion

internal const val COMPILE_SDK = 37
internal const val COMPILE_SDK_MINOR = 2
internal const val MIN_SDK = 26
internal const val TARGET_SDK = 37

internal fun ApplicationExtension.configureTodoApplication() {
    compileSdk = COMPILE_SDK
    compileSdkMinor = COMPILE_SDK_MINOR
    defaultConfig {
        minSdk = MIN_SDK
        targetSdk = TARGET_SDK
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

internal fun LibraryExtension.configureTodoLibrary() {
    compileSdk = COMPILE_SDK
    compileSdkMinor = COMPILE_SDK_MINOR
    defaultConfig {
        minSdk = MIN_SDK
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}
