plugins {
    id("todo.jvm.library")
}

dependencies {
    api(libs.kotlinx.datetime)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
