plugins {
    id("todo.android.library")
    id("todo.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.xylon.todo.core.auth"
}

dependencies {
    api(project(":core:common"))

    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.datastore.preferences)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.test.core)
    testImplementation(libs.ktor.client.mock)
}
