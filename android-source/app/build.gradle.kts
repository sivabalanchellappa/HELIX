import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.tcprivatelimited.hitlerai"
    compileSdk = 36

    defaultConfig {
        val helixApiBaseUrl = providers.gradleProperty("helixApiBaseUrl").orElse("https://hitler-ai-backend.onrender.com").get()
        buildConfigField("String", "HELIX_API_BASE_URL", "\"$helixApiBaseUrl\"")
        applicationId = "Helix.com"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "4.0.2"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            // Android Gradle Plugin generates the standard debug keystore automatically.
        }
        release {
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
        buildConfig = true
    }
}


// Keep Android launcher and in-app logo artwork synchronized with the website's master asset.
val syncHelixLauncherIcon = tasks.register("syncHelixLauncherIcon") {
    doLast {
        val masterLogo = rootProject.projectDir.parentFile.resolve("public/helix-logo.jpg")
        check(masterLogo.isFile) { "Missing HELIX master logo: ${masterLogo.absolutePath}" }
        val sourceImage = javax.imageio.ImageIO.read(masterLogo)
            ?: error("Unable to read HELIX master logo: ${masterLogo.absolutePath}")
        val cropSide = (minOf(sourceImage.width, sourceImage.height) * 0.72).toInt()
        val cropLeft = (sourceImage.width - cropSide) / 2
        val cropTop = (sourceImage.height - cropSide) / 2

        fun renderIcon(size: Int, round: Boolean): BufferedImage {
            val output = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            val graphics = output.createGraphics()
            graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
            )
            graphics.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            )
            if (round) {
                graphics.clip(Ellipse2D.Float(0f, 0f, size.toFloat(), size.toFloat()))
            }
            graphics.drawImage(
                sourceImage,
                0, 0, size, size,
                cropLeft, cropTop, cropLeft + cropSide, cropTop + cropSide,
                null
            )
            graphics.dispose()
            return output
        }

        val resources = project.file("src/main/res")
        val appLogo = resources.resolve("drawable-nodpi/app_logo.png")
        appLogo.parentFile.mkdirs()
        javax.imageio.ImageIO.write(renderIcon(1024, false), "png", appLogo)

        val densitySizes = mapOf(
            "mipmap-mdpi" to 48,
            "mipmap-hdpi" to 72,
            "mipmap-xhdpi" to 96,
            "mipmap-xxhdpi" to 144,
            "mipmap-xxxhdpi" to 192
        )
        densitySizes.forEach { (directory, size) ->
            val targetDir = resources.resolve(directory)
            targetDir.mkdirs()
            javax.imageio.ImageIO.write(renderIcon(size, false), "png", targetDir.resolve("ic_launcher.png"))
            javax.imageio.ImageIO.write(renderIcon(size, true), "png", targetDir.resolve("ic_launcher_round.png"))
        }
        println("HELIX Android icons synchronized from public/helix-logo.jpg")
    }
}
tasks.named("preBuild").configure {
    dependsOn(syncHelixLauncherIcon)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.appcheck.recaptcha)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.config)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation("junit:junit:4.13.2")
}
