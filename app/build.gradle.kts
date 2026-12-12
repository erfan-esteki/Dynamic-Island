import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("../keystore/release.jks")
            storePassword = "dynamicisland"
            keyAlias = "release"
            keyPassword = "dynamicisland"
        }
        create("release") {
            storeFile = file("../keystore/release.jks")
            storePassword = "dynamicisland"
            keyAlias = "release"
            keyPassword = "dynamicisland"
        }
    }
    namespace = "ir.dynamicisland.persian"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.dynamicisland.persian"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

val downloadVazirmatn = tasks.register("downloadVazirmatn") {
    group = "resources"
    description = "Downloads Vazirmatn TTF fonts into app/src/main/res/font/ with safe offline fallback."

    val fontDir = layout.projectDirectory.dir("src/main/res/font").asFile
    val workTempDir = temporaryDir
    val fontSpecs = listOf(
        "vazirmatn_regular.ttf" to listOf(
            "https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/fonts/ttf/Vazirmatn-Regular.ttf",
            "https://raw.githubusercontent.com/rastikerdar/vazirmatn/master/fonts/ttf/Vazirmatn-Regular.ttf"
        ),
        "vazirmatn_medium.ttf" to listOf(
            "https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/fonts/ttf/Vazirmatn-Medium.ttf",
            "https://raw.githubusercontent.com/rastikerdar/vazirmatn/master/fonts/ttf/Vazirmatn-Medium.ttf"
        ),
        "vazirmatn_bold.ttf" to listOf(
            "https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/fonts/ttf/Vazirmatn-Bold.ttf",
            "https://raw.githubusercontent.com/rastikerdar/vazirmatn/master/fonts/ttf/Vazirmatn-Bold.ttf"
        )
    )

    fun isValidFontHeader(header: ByteArray): Boolean {
        if (header.size < 4) return false
        val isTtf = header[0] == 0x00.toByte() &&
            header[1] == 0x01.toByte() &&
            header[2] == 0x00.toByte() &&
            header[3] == 0x00.toByte()
        val isOtf = header[0] == 'O'.code.toByte() &&
            header[1] == 'T'.code.toByte() &&
            header[2] == 'T'.code.toByte() &&
            header[3] == 'O'.code.toByte()
        return isTtf || isOtf
    }

    fun isValidExistingFont(file: File): Boolean {
        if (!file.exists() || file.length() < 10_000L) return false
        return try {
            val header = ByteArray(4)
            file.inputStream().use { input ->
                if (input.read(header) != 4) return false
            }
            isValidFontHeader(header)
        } catch (ignored: Exception) {
            false
        }
    }

    doLast {
        // Purge any stray temp files from res/font so AAPT2 never sees invalid filenames
        if (fontDir.exists()) {
            fontDir.listFiles()?.forEach { existing ->
                if (existing.name.endsWith(".tmp")) {
                    existing.delete()
                }
            }
        }
        if (!workTempDir.exists()) {
            workTempDir.mkdirs()
        }

        for ((fileName, urls) in fontSpecs) {
            val targetFile = File(fontDir, fileName)
            if (isValidExistingFont(targetFile)) {
                logger.lifecycle("Vazirmatn font already present: $fileName")
                continue
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }

            var downloaded = false
            for (urlString in urls) {
                var connection: HttpURLConnection? = null
                val stagingFile = File(workTempDir, "$fileName.download")
                try {
                    connection = (URI(urlString).toURL().openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6_000
                        readTimeout = 8_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "DynamicIsland-GradleBuild")
                    }
                    if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                        val bytes = connection.inputStream.use { it.readBytes() }
                        if (bytes.size >= 10_000 && isValidFontHeader(bytes)) {
                            stagingFile.writeBytes(bytes)
                            if (!fontDir.exists()) {
                                fontDir.mkdirs()
                            }
                            try {
                                Files.move(
                                    stagingFile.toPath(),
                                    targetFile.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING
                                )
                            } catch (ignored: Exception) {
                                stagingFile.copyTo(targetFile, overwrite = true)
                                stagingFile.delete()
                            }
                            logger.lifecycle("Downloaded Vazirmatn font: $fileName (${bytes.size} bytes)")
                            downloaded = true
                            break
                        }
                    }
                } catch (e: Exception) {
                    logger.lifecycle("Unable to download $fileName from $urlString (${e.javaClass.simpleName}); trying fallback.")
                } finally {
                    connection?.disconnect()
                    if (stagingFile.exists()) {
                        stagingFile.delete()
                    }
                }
            }

            if (!downloaded) {
                if (targetFile.exists()) targetFile.delete()
                logger.lifecycle("Offline or unreachable: skipping $fileName; app will fall back safely to system font.")
            }
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(downloadVazirmatn)
}

tasks.matching { task ->
    task.name.startsWith("merge") && task.name.endsWith("Resources")
}.configureEach {
    dependsOn(downloadVazirmatn)
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
