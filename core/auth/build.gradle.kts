plugins {
    id("todo.android.library")
    id("todo.android.hilt")
}

android {
    namespace = "com.xylon.todo.core.auth"
}

dependencies {
    api(project(":core:common"))

    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
