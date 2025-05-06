import com.android.build.api.dsl.Packaging
import org.gradle.internal.impldep.org.junit.experimental.categories.Categories.CategoryFilter.exclude

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.example.navi26"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.navi26"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    packaging {
        resources {
            excludes += "META-INF/INDEX.LIST"
        }
    }
    android {
        // ... 他の設定

        packagingOptions {
            resources {
                excludes += "META-INF/DEPENDENCIES"
            }
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.play.services.auth.base)
    implementation("com.github.mik3y:usb-serial-for-android:3.8.1")
//    implementation(libs.play.services.maps)
//    implementation("com.google.android.gms:play-services-auth:21.3.0") // 最新バージョンを確認
    implementation("net.sf.kxml:kxml2:2.3.0")
    implementation(files("libs/fit_21.105.00.jar"))
    implementation(files("libs/android-antplus-plugin-lib-release_3.9.0.aar"))
    implementation("org.osmdroid:osmdroid-android:6.1.17")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // Apache POI for Excel
    implementation("org.apache.poi:poi:5.2.5") {
        exclude(group = "org.apache.poi", module = "poi-ooxml")
    }
    implementation("org.apache.poi:poi-ooxml:5.2.5") {
        exclude(group = "org.apache.poi", module = "poi")
    }

    // Google Drive API + サービスアカウント用
//    implementation(libs.google.oauth.client) // 認証用 (Jetty は必須ではない)
//    implementation(libs.google.http.client.google.http.client.gson) // 最新版を確認
    // Google API Client for Android
    implementation("com.google.api-client:google-api-client-android:2.0.0") {
        exclude(group = "org.apache.httpcomponents", module = "httpclient")
    }
    implementation("com.google.apis:google-api-services-drive:v3-rev20240509-2.0.0") {
        exclude(group = "org.apache.httpcomponents", module = "httpclient")
    }
    implementation("com.squareup.okhttp3:okhttp:4.12.0") {
        exclude(group = "org.apache.httpcomponents", module = "httpclient")
    }
    implementation("com.google.code.gson:gson:2.10.1") {
        exclude(group = "org.apache.httpcomponents", module = "httpclient")
    }
}