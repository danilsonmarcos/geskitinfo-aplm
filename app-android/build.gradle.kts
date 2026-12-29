buildscript {
    dependencies {
        // Kotlin mais recente do que o incluido no plugin Android; a biblioteca googleid precisa dele
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
}
