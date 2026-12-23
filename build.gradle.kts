// AGP 9 compiles Kotlin itself; the Compose plugin version also selects the Kotlin version.
plugins {
    id("com.android.application") version "9.3.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
