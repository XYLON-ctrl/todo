plugins {
    id("todo.android.application")
    id("todo.android.compose")
    id("todo.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

fun supabaseCredential(flavor: String, name: String): String =
    providers.gradleProperty("todo.supabase.$flavor.$name")
        .orElse(providers.gradleProperty("todo.supabase.$name"))
        .getOrElse("")

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.xylon.todo"

    defaultConfig {
        applicationId = "com.xylon.todo"
        versionCode = 1
        versionName = "0.1.0"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField(
                "String",
                "SUPABASE_URL",
                supabaseCredential("dev", "url").asBuildConfigString(),
            )
            buildConfigField(
                "String",
                "SUPABASE_ANON_KEY",
                supabaseCredential("dev", "anonKey").asBuildConfigString(),
            )
        }
        create("prod") {
            dimension = "environment"
            buildConfigField(
                "String",
                "SUPABASE_URL",
                supabaseCredential("prod", "url").asBuildConfigString(),
            )
            buildConfigField(
                "String",
                "SUPABASE_ANON_KEY",
                supabaseCredential("prod", "anonKey").asBuildConfigString(),
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:auth"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)
    testImplementation(libs.robolectric)
    testImplementation(libs.test.core)
    testImplementation(libs.test.ext.junit)
    testImplementation(libs.junit4)
}
