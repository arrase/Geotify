import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    jacoco
}

fun getSecretFromKWallet(entryName: String): String? {
    if (System.getenv("CI") == "true" || System.getenv("GITHUB_ACTIONS") == "true") return null
    return try {
        providers.exec {
            commandLine("kwallet-query", "-r", entryName, "-f", "Geotify", "kdewallet")
            isIgnoreExitValue = true
        }.standardOutput.asText.orNull?.trim()?.let {
            if (it.isEmpty() || it.contains("fallado")) null else it
        }
    } catch (e: Exception) {
        null
    }
}

fun getSigningSecret(entryName: String, propertyKey: String, envVar: String): String? {
    // 1. Try KWallet
    getSecretFromKWallet(entryName)?.let { return it }

    // 2. Try local.properties
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        val localProperties = Properties().apply {
            localPropertiesFile.inputStream().use { load(it) }
        }
        localProperties.getProperty(propertyKey)?.let { return it }
    }

    // 3. Try Environment Variable
    System.getenv(envVar)?.let { return it }

    return null
}

android {
    sourceSets {
        // MigrationTestHelper reads the exported schemas from the test APK's assets.
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }

    namespace = "dev.arrase.geotify"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "dev.arrase.geotify"
        minSdk = 24
        targetSdk = 36
        versionCode = 17
        versionName = "1.0.0-beta.11"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    signingConfigs {
        create("release") {
            storeFile = file("geotify-upload-key.keystore")
            storePassword = getSigningSecret("keystore_password", "signing.storePassword", "GEOTIFY_KEYSTORE_PASSWORD") ?: ""
            keyAlias = "geotify-key"
            keyPassword = getSigningSecret("key_password", "signing.keyPassword", "GEOTIFY_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val keystoreFile = file("geotify-upload-key.keystore")
            if (keystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
                val storePass = signingConfigs.getByName("release").storePassword
                if (storePass.isNullOrEmpty()) {
                    logger.warn("WARNING: geotify-upload-key.keystore exists but storePassword could not be retrieved from KWallet, local.properties, or environment variables. Build might fail or be unsigned.")
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "${projectDir}/schemas")
}

dependencies {
    // room-testing's generated schema parser is compiled against the serialization 1.8.x API, so
    // the whole build resolves to that version to satisfy Gradle's consistent resolution between
    // the main and androidTest classpaths.
    constraints {
        add("implementation", "org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    }

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // DataStore
    implementation(libs.androidx.datastore.preferences)

    // WorkManager
    implementation(libs.androidx.work.runtime)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // AppFunctions
    implementation(libs.androidx.appfunctions)
    ksp(libs.androidx.appfunctions.compiler)

    // Play Services Location (FusedLocationProvider + GeofencingClient)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)

    // OSM Maps
    implementation(libs.osmdroid.android)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}


tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    reports {
        xml.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/jacoco.xml"))
        html.required.set(false)
    }
    val debugTree = fileTree("${project.layout.buildDirectory.get()}/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes") {
        exclude(
            "**/R.class",
            "**/R$*.class",
            "**/BuildConfig.*",
            "**/Manifest*.*",
            "**/*Test*.*",
            "android/**/*.*",
            "appfunctions_aggregated_deps/**",
            "hilt_aggregated_deps/**",
            "**/ui/component/**",
            "**/ui/screen/*Screen*.*",
            "**/ui/screen/*Content*.*",
            "**/ui/screen/*Form*.*",
            "**/ui/screen/*Modal*.*",
            "**/ui/screen/*Dialog*.*",
            "**/ui/screen/*Slider*.*",
            "**/ui/screen/*Card*.*",
            "**/ui/screen/*Inputs*.*",
            "**/ui/screen/*Buttons*.*",
            "**/ui/screen/*Selector*.*",
            "**/ui/screen/*Header*.*",
            "**/ui/screen/*Item*.*",
            "**/ui/theme/**",
            "**/ui/navigation/**",
            "**/*Activity*.*",
            "**/*Application*.*",
            "**/di/**",
            "**/permission/**",
            "**/geofence/AndroidGeofenceManager*.*",
            "**/geofence/BootCompletedReceiver*.*",
            "**/geofence/GeofenceBroadcastReceiver*.*",
            "**/geofence/GeofenceRecalculationWorker*.*",
            "**/notification/**",
            "**/location/**",
            "**/util/**",
            "**/data/*Database*.*"
        )
    }
    val mainSrc = "${project.projectDir}/src/main/java"
    sourceDirectories.setFrom(files(mainSrc))
    classDirectories.setFrom(files(debugTree))
    executionData.setFrom(fileTree(project.layout.buildDirectory.get()) {
        include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
    })
}