import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.xylon.todo.buildlogic"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.android.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.ksp.gradlePlugin)
    implementation(libs.compose.compiler.gradlePlugin)
    implementation(libs.hilt.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "todo.android.application"
            implementationClass = "com.xylon.todo.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "todo.android.library"
            implementationClass = "com.xylon.todo.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "todo.android.compose"
            implementationClass = "com.xylon.todo.buildlogic.AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "todo.android.hilt"
            implementationClass = "com.xylon.todo.buildlogic.AndroidHiltConventionPlugin"
        }
        register("jvmLibrary") {
            id = "todo.jvm.library"
            implementationClass = "com.xylon.todo.buildlogic.JvmLibraryConventionPlugin"
        }
    }
}
