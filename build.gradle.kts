// LiteRT 2.4.x is compiled with newer Kotlin metadata than AGP's built-in
// KGP; raise KGP via buildscript classpath (AGP 9 way).
buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    // Latest stable. (9.6.0-alpha08 was tried for the setVisible deprecation
    // warnings, but that alpha itself reintroduces them plus manifest
    // merger warnings; 9.5.3 is clean.)
    id("com.android.application") version "9.5.3" apply false
}
