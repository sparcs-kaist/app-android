import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.mikepenz.aboutlibraries.plugin.android") version "15.3.0"
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.gradle.plugin)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("io.github.takahirom.roborazzi")
}

aboutLibraries {
    collect { configPath = file("licenses") }
}

roborazzi {
    generateComposePreviewRobolectricTests {
        enable = true
        packages = listOf("org.sparcs.soap")
        includePrivatePreviews = true
        robolectricConfig = mapOf("sdk" to "[35]", "qualifiers" to "\"w411dp-h891dp-xhdpi\"")
    }
}

val properties = Properties().apply {
    load(rootProject.file("local.properties").inputStream())
}
val sidAuthToken: String = properties.getProperty("otl_sid_auth_token", "")
val kakaoMapKey: String = properties.getProperty("KAKAO_MAP_KEY")
val kakaoNaviKey: String = properties.getProperty("KAKAO_NAVI_KEY")
val channelPluginKey: String = properties.getProperty("CHANNEL_PLUGIN_KEY")

android {
    namespace = "org.sparcs.soap"
    compileSdk = 37
    defaultConfig {

        manifestPlaceholders += mapOf(
            "kakaoMapKey" to kakaoMapKey,
            "kakaoNaviKey" to kakaoNaviKey,
            "appAuthRedirectScheme" to "sparcsapp"
        )
        applicationId = "org.sparcs.soap"
        minSdk = 31
        targetSdk = 37
        versionCode = 48
        versionName = "2.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "OTL_SID_AUTH_TOKEN", "\"\"")
        buildConfigField("String", "KAKAO_MAP_KEY", "\"$kakaoMapKey\"")
        buildConfigField("String", "KAKAO_NAVI_KEY", "\"$kakaoNaviKey\"")
        buildConfigField("String", "CHANNEL_PLUGIN_KEY", "\"$channelPluginKey\"")
    }

    buildTypes {

        getByName("debug") {
            buildConfigField("String", "OTL_SID_AUTH_TOKEN", "\"${sidAuthToken.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
            manifestPlaceholders["taxihost"] = "taxi.dev.sparcs.org"
            manifestPlaceholders["arahost"] = "newara.dev.sparcs.org"
            manifestPlaceholders["feedhost"] = "buddy-dev.sparcs.org"

            buildConfigField("String", "TAXI_HOST", "\"taxi.dev.sparcs.org\"")
            buildConfigField("String", "ARA_HOST", "\"newara.dev.sparcs.org\"")
            buildConfigField("String", "FEED_HOST", "\"buddy-dev.sparcs.org\"")
            buildConfigField("String", "OTL_HOST", "\"api.otl.dev.sparcs.org\"")
        }

        getByName("release") {
            manifestPlaceholders["taxihost"] = "taxi.sparcs.org"
            manifestPlaceholders["arahost"] = "newara.sparcs.org"
            manifestPlaceholders["feedhost"] = "sparcs.org"

            buildConfigField("String", "TAXI_HOST", "\"taxi.sparcs.org\"")
            buildConfigField("String", "ARA_HOST", "\"newara.sparcs.org\"")
            buildConfigField("String", "FEED_HOST", "\"buddy.sparcs.org\"")
            buildConfigField("String", "OTL_HOST", "\"otl.sparcs.org\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.testLogging {
                events("passed", "skipped", "failed")
            }
        }
    }

}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {

    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    constraints {
        implementation(libs.material.views) { because("Use Android 15 compatible Material dialogs in SDK screens") }
    }
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.adaptive.navigation.suite)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.navigation.fragment)
    implementation(libs.androidx.hilt.work)
    implementation(libs.converter.gson.v290)
    implementation(libs.google.gson)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.room.common.jvm)
    implementation(libs.androidx.room.runtime.android)
    testImplementation(libs.kotlinx.coroutines.test)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.material.icons.extended)

    implementation(libs.androidx.compiler)
    implementation(libs.coil.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.glance.preview)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose-preview-scanner-support:1.77.0")
    testImplementation("io.github.sergio-sastre.ComposablePreviewScanner:android:0.9.3")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    releaseImplementation(libs.androidx.ui.tooling)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.security.crypto)
    implementation(libs.socket.io.client)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics.ndk)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging.ktx)

    implementation(libs.app.update)
    implementation(libs.app.update.ktx)

    implementation(libs.androidx.glance)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.glance.appwidget.preview)

    implementation(libs.androidx.core.splashscreen)
    implementation(libs.aboutlibraries.compose.m3)

    implementation(libs.timber)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kakao.maps)
    implementation(libs.play.services.wearable)

    implementation("io.channel:plugin-android:13.4.0")

    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(libs.mlkit.genai.summarization)
    implementation(libs.mlkit.genai.prompt)
}
