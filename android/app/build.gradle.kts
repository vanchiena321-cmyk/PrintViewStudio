import java.util.Properties
import javax.inject.Inject
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val orcaBuildRoot = rootProject.extra["orcaBuildRoot"] as String
val orcaSrc = rootProject.file("../src-orca")

// Upstream OrcaSlicer version and commit.
val orcaVersion: String = Regex("""SoftFever_VERSION\s+"([^"]+)"""")
    .find(File(orcaSrc, "version.inc").takeIf { it.exists() }?.readText().orEmpty())?.groupValues?.get(1) ?: "unknown"

val orcaCommit: String = providers.exec {
    commandLine("git", "-C", orcaSrc.path, "rev-parse", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.get().trim().ifEmpty { "unknown" }

val sourceUrl: String = providers.gradleProperty("orca.sourceUrl")
    .getOrElse("https://github.com/vanchiena321-cmyk/PrintViewStudio")

// Exact application source revision, for the corresponding-source link.
val appSourceCommit: String = providers.environmentVariable("GITHUB_SHA").orElse(
    providers.exec {
        commandLine("git", "-C", rootProject.projectDir.path, "rev-parse", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText.map { it.trim() }
).getOrElse("").takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) } ?: ""

// Release signing configuration.
// Never commit key.properties or keystore files.
val keystoreProperties = Properties().apply {
    rootProject.file("key.properties")
        .takeIf { it.exists() }
        ?.inputStream()
        ?.use { load(it) }
}

android {
    namespace = "app.orcaandroid"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.printviewstudio.app"

        minSdk = 29
        targetSdk = 36

        versionCode = 12
        versionName = "0.11.0"

        ndk {
            abiFilters += "arm64-v8a"
        }

        buildConfigField("String", "ORCA_VERSION", "\"$orcaVersion\"")
        buildConfigField("String", "ORCA_COMMIT", "\"$orcaCommit\"")
        buildConfigField("String", "SOURCE_URL", "\"$sourceUrl\"")
        buildConfigField("String", "APP_SOURCE_COMMIT", "\"$appSourceCommit\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            keystoreProperties.getProperty("storeFile")?.let {
                storeFile = rootProject.file(it)
            }

            storePassword = keystoreProperties.getProperty("storePassword")
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystoreProperties.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            // Require a release signing key on the main branch.
            if (
                System.getenv("GITHUB_REF") == "refs/heads/main" &&
                keystoreProperties.isEmpty
            ) {
                throw GradleException("release key missing on main")
            }

            isMinifyEnabled = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName(
                if (keystoreProperties.isEmpty) "debug" else "release"
            )
        }

        debug {
            applicationIdSuffix = ".debug"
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

    androidResources {
        noCompress += "zip"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Optional Compose compiler reports.
if (providers.gradleProperty("orca.composeReports").orNull == "true") {
    composeCompiler {
        reportsDestination.set(
            layout.buildDirectory.dir("compose-reports")
        )

        metricsDestination.set(
            layout.buildDirectory.dir("compose-reports")
        )
    }
}

// Pack OrcaSlicer resources into Android assets.
abstract class PackOrcaAssets : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resources: ConfigurableFileCollection

    @get:Input
    abstract val resourcesRoot: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tabCpp: RegularFileProperty

    @get:InputFile
    abstract val script: RegularFileProperty

    @get:Input
    abstract val python: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val execOps: ExecOperations

    @TaskAction
    fun pack() {
        val out = outputDir.get().asFile

        out.deleteRecursively()

        execOps.exec {
            commandLine(
                python.get(),
                script.get().asFile.path,
                "--resources",
                resourcesRoot.get(),
                "--assets",
                out.path,
                "--tab-cpp",
                tabCpp.get().asFile.path
            )
        }
    }
}

val packOrcaAssets = tasks.register<PackOrcaAssets>("packOrcaAssets") {

    val res = File(orcaSrc, "resources")

    resourcesRoot.set(res.path)

    resources.from(
        fileTree(res) {
            include(
                "profiles/**",
                "info/**",
                "flush/**",
                "filament_mixing/**",
                "printers/**",
                "custom_gcodes/**",
                "shapes/**",
                "calib/**",
                "handy_models/**",
                "cert/printer.cer"
            )
        }
    )

    script.set(
        rootProject.file("scripts/pack_resources.py")
    )

    python.set(
        providers.gradleProperty("orca.python").orElse("python3")
    )

    tabCpp.set(
        File(orcaSrc, "src/slic3r/GUI/Tab.cpp")
    )

    inputs.file(
        rootProject.file("scripts/extract_settings_layout.py")
    )
}

// Preserve open-source license notices.
abstract class CopyNotices : DefaultTask() {

    @get:InputFile
    abstract val notices: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        notices.get().asFile.copyTo(
            File(
                outputDir.get().asFile,
                "THIRD_PARTY_NOTICES.md"
            ),
            overwrite = true
        )
    }
}

val copyNotices = tasks.register<CopyNotices>(
    "copyThirdPartyNotices"
) {
    notices.set(
        rootProject.file("../THIRD_PARTY_NOTICES.md")
    )
}

androidComponents {
    onVariants { variant ->

        // Open-source notices.
        variant.sources.assets?.addGeneratedSourceDirectory(
            copyNotices,
            CopyNotices::outputDir
        )

        // Printer and filament profiles.
        variant.sources.assets?.addGeneratedSourceDirectory(
            packOrcaAssets,
            PackOrcaAssets::outputDir
        )

        // Native OrcaSlicer engine.
        variant.sources.jniLibs?.addStaticSourceDirectory(
            "$orcaBuildRoot/jniLibs"
        )

        // Python standard library.
        variant.sources.assets?.addStaticSourceDirectory(
            "$orcaBuildRoot/python-assets"
        )

        // Optional OpenSCAD native engine.
        variant.sources.jniLibs?.addStaticSourceDirectory(
            "$orcaBuildRoot/openscad-jniLibs"
        )

        // OpenSCAD resources.
        variant.sources.assets?.addStaticSourceDirectory(
            "$orcaBuildRoot/openscad-assets"
        )
    }
}

dependencies {

    val composeBom = platform(
        "androidx.compose:compose-bom:2026.09.00"
    )

    implementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")

    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // XZ decoder for printer vendor profiles.
    implementation("org.tukaani:xz:1.10")

    // Unit tests.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    // Android instrumented tests.
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("junit:junit:4.13.2")
}

