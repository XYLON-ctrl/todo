# Keep line numbers for readable crash reports; obfuscate the rest.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin reflection metadata is required by kotlinx.serialization (Phase 3+).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# Hilt generated code
-keep,allowobfuscation @interface dagger.hilt.**

# OkHttp / Ktor warnings that are not actionable at runtime.
-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
