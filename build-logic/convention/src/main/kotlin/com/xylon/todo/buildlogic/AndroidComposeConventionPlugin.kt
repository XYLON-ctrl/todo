package com.xylon.todo.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            pluginManager.withPlugin("com.android.application") {
                extensions.configure<ApplicationExtension> { buildFeatures.compose = true }
            }
            pluginManager.withPlugin("com.android.library") {
                extensions.configure<LibraryExtension> { buildFeatures.compose = true }
            }

            val bom = library("compose-bom").get()
            dependencies.add("implementation", dependencies.platform(bom))
            dependencies.add("implementation", library("compose-ui").get())
            dependencies.add("implementation", library("compose-ui-graphics").get())
            dependencies.add("implementation", library("compose-ui-tooling-preview").get())
            dependencies.add("implementation", library("compose-material3").get())
            dependencies.add("debugImplementation", library("compose-ui-tooling").get())
            dependencies.add("debugImplementation", library("compose-ui-test-manifest").get())
            dependencies.add("testImplementation", dependencies.platform(bom))
            dependencies.add("testImplementation", library("compose-ui-test-junit4").get())
            dependencies.add("androidTestImplementation", dependencies.platform(bom))
            dependencies.add("androidTestImplementation", library("compose-ui-test-junit4").get())
        }
    }
}
