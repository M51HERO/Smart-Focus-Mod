import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

/**
 * Downloads the two face models at build time and checks every file against a pinned SHA-256 and size.
 * A file whose bytes differ from the pin is rejected (the build fails), never silently accepted.
 * The models are NOT committed to git; they are generated into the build directory and packaged as assets
 * under "models/". Downloads are skipped when a verified copy already exists.
 *
 * Each entry: "fileName|sha256|sizeInBytes|url1|url2|...". URLs are tried in order.
 */
abstract class DownloadFaceModelsTask : DefaultTask() {

    @get:Input
    abstract val models: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val dir = File(outputDir.get().asFile, "models")
        dir.mkdirs()
        for (spec in models.get()) {
            val parts = spec.split("|")
            val name = parts[0]
            val expectedSha = parts[1]
            val expectedSize = parts[2].toLong()
            val urls = parts.drop(3)
            val target = File(dir, name)

            if (target.isFile && target.length() == expectedSize && sha256Of(target) == expectedSha) {
                logger.lifecycle("Face model $name: verified copy already present.")
                continue
            }

            val problems = mutableListOf<String>()
            var done = false
            for (url in urls) {
                val partial = File(dir, "$name.part")
                try {
                    logger.lifecycle("Face model $name: downloading from $url")
                    fetch(url, partial)
                    val actualSha = sha256Of(partial)
                    if (actualSha != expectedSha || partial.length() != expectedSize) {
                        problems += "$url -> content mismatch (sha256=$actualSha, size=${partial.length()})"
                        partial.delete()
                        continue
                    }
                    Files.move(partial.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    logger.lifecycle("Face model $name: OK (sha256 $actualSha, ${target.length()} bytes)")
                    done = true
                } catch (e: IOException) {
                    problems += "$url -> ${e.javaClass.simpleName}: ${e.message}"
                    partial.delete()
                }
                if (done) break
            }
            if (!done) {
                throw GradleException(
                    "Could not obtain face model '$name' with the pinned SHA-256 $expectedSha " +
                        "($expectedSize bytes).\n" + problems.joinToString("\n") { " - $it" } +
                        "\nIf the files moved or changed, review the new file before updating the pin in app/build.gradle.kts."
                )
            }
        }
    }

    private fun fetch(url: String, to: File) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 120_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "SmartLock-build/1.0")
        try {
            val code = connection.responseCode
            if (code != 200) throw IOException("HTTP $code")
            connection.inputStream.use { input -> to.outputStream().use { out -> input.copyTo(out) } }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

// Pinned models (both published by OpenCV Zoo):
//  - YuNet 2023mar (MIT): face detector with 5 landmarks, fixed 640x640 input.
//  - SFace 2021dec (Apache-2.0): 112x112 aligned face -> 128-d embedding.
val faceModelSpecs = listOf(
    "face_detection_yunet_2023mar.onnx|8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4|232589" +
        "|https://huggingface.co/opencv/face_detection_yunet/resolve/main/face_detection_yunet_2023mar.onnx" +
        "|https://github.com/opencv/opencv_zoo/raw/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx" +
        "|https://huggingface.co/opencv/opencv_zoo/resolve/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx",
    "face_recognition_sface_2021dec.onnx|0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79|38696353" +
        "|https://huggingface.co/opencv/face_recognition_sface/resolve/main/face_recognition_sface_2021dec.onnx" +
        "|https://github.com/opencv/opencv_zoo/raw/main/models/face_recognition_sface/face_recognition_sface_2021dec.onnx" +
        "|https://huggingface.co/opencv/opencv_zoo/resolve/main/models/face_recognition_sface/face_recognition_sface_2021dec.onnx",
)

/**
 * Release signing material, taken ONLY from environment variables (GitHub Actions secrets). Nothing secret is ever
 * stored in the repository. When none of the four variables is set (a local or unsigned build) there is no release
 * signing and the build behaves exactly as before. A half-set configuration is a mistake and fails the build.
 */
class ReleaseSigningInputs(
    val file: File,
    val storePassword: String,
    val alias: String,
    val keyPassword: String,
)

val releaseSigningInputs: ReleaseSigningInputs? = run {
    val path = System.getenv("SMARTLOCK_KEYSTORE_FILE").orEmpty()
    val storePassword = System.getenv("SMARTLOCK_KEYSTORE_PASSWORD").orEmpty()
    val alias = System.getenv("SMARTLOCK_KEY_ALIAS").orEmpty()
    val keyPassword = System.getenv("SMARTLOCK_KEY_PASSWORD").orEmpty()
    val values = listOf(path, storePassword, alias, keyPassword)
    when {
        values.none { it.isNotBlank() } -> null
        values.any { it.isBlank() } -> throw GradleException(
            "Incomplete release signing configuration: SMARTLOCK_KEYSTORE_FILE, SMARTLOCK_KEYSTORE_PASSWORD, " +
                "SMARTLOCK_KEY_ALIAS and SMARTLOCK_KEY_PASSWORD must all be set, or none of them."
        )
        !File(path).isFile -> throw GradleException("SMARTLOCK_KEYSTORE_FILE points to a file that does not exist.")
        else -> ReleaseSigningInputs(File(path), storePassword, alias, keyPassword)
    }
}

android {
    namespace = "com.smartlock.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smartlock.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.0.0"

        // Real phones only (64-bit and 32-bit ARM). Keeps the APK smaller: ONNX Runtime ships a native library per ABI.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        releaseSigningInputs?.let { inputs ->
            create("release") {
                storeFile = inputs.file
                storePassword = inputs.storePassword
                keyAlias = inputs.alias
                keyPassword = inputs.keyPassword
            }
        }
    }

    buildTypes {
        release {
            // Kept off on purpose: shrinking ONNX Runtime / ML Kit needs keep rules that cannot be verified without a phone.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Signed with the persistent key when the secrets are present; otherwise left unsigned (and never published).
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            // Same persistent key as release, so debug and release builds can be installed over each other and over
            // earlier builds without uninstalling (which would delete the registered face). Without the key, the
            // usual generated debug key is used.
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }

    packaging {
        jniLibs {
            // Several native libraries (ML Kit, ONNX Runtime) may bundle the same C++ runtime; keep one copy.
            pickFirsts += "**/libc++_shared.so"
        }
    }
}

androidComponents {
    onVariants { variant ->
        val taskName = "download${variant.name.replaceFirstChar { it.uppercase() }}FaceModels"
        val downloadTask = tasks.register<DownloadFaceModelsTask>(taskName) {
            models.set(faceModelSpecs)
        }
        variant.sources.assets?.addGeneratedSourceDirectory(downloadTask, DownloadFaceModelsTask::outputDir)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.material)

    // Phase 2: front camera preview/analysis and on-device face detection (bundled model, no download).
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.face.detection)

    // Phase 4: the protection service gives CameraX a lifecycle (LifecycleRegistry lives in lifecycle-runtime).
    implementation(libs.androidx.lifecycle.runtime)

    // Phase 2B: runs the YuNet (detector) and SFace (recognition) ONNX models on the phone.
    implementation(libs.onnxruntime.android)

    testImplementation(libs.junit)
}
