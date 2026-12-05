plugins {
    id("com.android.application") version "9.5.3" apply false
    // Not applied: AGP 9 compiles Kotlin itself. Listed so it uses this Kotlin version.
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
}
