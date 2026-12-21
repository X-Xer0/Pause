plugins {
    alias(libs.plugins.android.application)
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val fixture = providers.gradleProperty("pauseFixture").orNull == "true"

android {
    if (fixture) sourceSets.getByName("debug").setRoot("src/fixture")
    namespace = "dev.pause.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.pause.app"
        minSdk = 21
        targetSdk = 35
        buildConfigField("boolean", "FIXTURE", "false")
        versionCode = 6
        versionName = "0.4.2"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("boolean", "FIXTURE", fixture.toString())
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.tooling)
    testImplementation(libs.junit)
}
