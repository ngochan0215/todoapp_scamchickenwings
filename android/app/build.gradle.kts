plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

android {
    namespace = "com.scamchickenwings.todoapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.scamchickenwings.todoapp"
        minSdk = 26 // java.time is used directly, no desugaring needed
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    // The AI planner's server (backend/). Set plannerUrl in ~/.gradle/gradle.properties or with -PplannerUrl=...
    val plannerUrl = providers.gradleProperty("plannerUrl").orNull?.trimEnd('/')

    buildTypes {
        debug {
            // 10.0.2.2 is the dev machine, seen from the emulator
            buildConfigField("String", "PLANNER_URL", "\"${plannerUrl ?: "http://10.0.2.2:8080"}\"")
        }
        release {
            // Empty: the planner is left out of the app
            buildConfigField("String", "PLANNER_URL", "\"${plannerUrl.orEmpty()}\"")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    bundle {
        // Both languages are always installed, because Settings can choose one the phone does not use
        language { enableSplit = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true // needed by Robolectric
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    // exportSchema: each database version generates a JSON file in app/schemas for writing and testing Migrations
    schemaDirectory("$projectDir/schemas")
}

// Hilt 2.61 can only read Kotlin metadata up to 2.4; force the newer kotlin-metadata-jvm for the annotation processor.
// Remove once a Hilt release supports Kotlin 2.5.
configurations.configureEach {
    resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:${libs.versions.kotlin.get()}")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.glance.appwidget) // Home screen widget (F14)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.auth) // Google Calendar permission (G06)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.androidx.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
