plugins { id("com.android.application") }
android {
    namespace = "tr.enes.uni"
    compileSdk = 36
    defaultConfig {
        applicationId = "tr.enes.uni"
        minSdk = 29
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}
