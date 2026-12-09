buildscript {
    val kotlinVersion = "2.4.20"

    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:9.4.1")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:$kotlinVersion") // версия — как у Kotlin
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
