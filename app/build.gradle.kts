plugins {
    id("com.android.application") version "8.8.2"
}
android {
    namespace = "com.janeenglish.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.janeenglish.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    androidResources { noCompress += listOf("mp3", "mp4") }
}
