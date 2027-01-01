plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.thoitiet"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.thoitiet"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        // Trang thong tin ung dung cua Android hien phien ban, nen ghi kem ten tac gia
        versionName = "1.5 · Nguyễn Đức Hưng"
    }
    buildTypes {
        release {
            // Bo ma va tai nguyen khong dung toi de file cai nho va nap nhanh hon
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // App thu thoi tiet gia (src/thu), cai song song voi app chinh
        create("thu") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".thu"
            matchingFallbacks += "debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    testImplementation("junit:junit:4.13.2")
}
