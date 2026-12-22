import org.gradle.api.tasks.PathSensitivity
import java.util.Properties

// Release signing: credentials live in the gitignored root `key.properties`
// (storeFile points at the keystore kept outside the repo). When the file is
// absent (fresh contributor clone), the release build simply stays unsigned
// and debug builds are unaffected.
val keystoreProperties = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use(::load)
}
val hasReleaseSigning = keystoreProperties.containsKey("storeFile")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.penguiniq.ai"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.penguiniq.ai"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Phase 5: public Supabase config from gitignored local.properties.
        // Absent values become empty strings; the client then refuses to send
        // anything (MissingConfig) instead of guessing.
        val localProps = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.exists()) f.inputStream().use(::load)
        }
        buildConfigField(
            "String", "SUPABASE_URL",
            "\"" + (localProps.getProperty("SUPABASE_URL", "").trim()) + "\"",
        )
        buildConfigField(
            "String", "SUPABASE_ANON_KEY",
            "\"" + (localProps.getProperty("SUPABASE_ANON_KEY", "").trim()) + "\"",
        )
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // F-03: release must be R8-optimised. The previous explicit
            // disable shipped unshrunk, unobfuscated bytecode.
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // Batch 5A: enable core library desugaring so java.time works on
        // minSdk 24/25 (Android 7.x). Without this, UsageTracker.kt crashes
        // at runtime on those devices with NoClassDefFoundError.
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            // KSVG instruments parse/render with androidx.tracing (android.os.Trace),
            // which the JVM android.jar stub otherwise throws on. Returning default
            // values keeps diagram parsing unit-testable on the JVM (no Robolectric).
            isReturnDefaultValues = true
        }
    }
    // Batch 1 / P0-fix (#1): expose the exported schema JSONs as androidTest
    // assets so MigrationTestHelper can load 4.json and validate 5.json.
    // AGP 9.4 deprecates `srcDir(Any)`; use the `directories` mutable set.
    // `directories` holds String paths, not File objects.
    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
}

// Phase 10: Room schema export (migration verification; schemas/ is committed).
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// PromptContractTest / PromptDiagramTest read `src/main/assets/prompts/*.txt` from disk
// (not through the APK), so they are invisible to Gradle's up-to-date check. Without this
// wiring an asset-only prompt edit left `testDebugUnitTest` UP-TO-DATE and the contract
// tests silently kept the previous pass. Declaring the directory as an input makes any
// prompt edit re-run the JVM suite.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets/prompts")
        .withPropertyName("promptAssets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // F-06: lifecycle-aware Compose state collection (STARTED-gated).
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.vectordrawable.animated)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kotlinx.serialization.json)
    // Pinned to the version already on the classpath via Coil (no upgrade).
    implementation(libs.okhttp)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)
    ksp(libs.androidx.room.compiler)
    implementation(libs.lottie.compose)
    // Phase 11 (rich rendering): markdown GFM + compose-latex math.
    // Excluded by §0.3: image/coil transformer, syntax-highlight (-code),
    // latex export/editor/preview modules.
    implementation(libs.markdown.renderer.m3.android)
    implementation(libs.latex.base)
    implementation(libs.latex.parser)
    implementation(libs.latex.renderer)
    // M0: SVG diagram rendering (KSVG). Pinned beta; see .agent-memory decisions.
    implementation(libs.ksvg)
    // Batch 5A: desugar_jdk_libs provides java.time (and other JDK APIs) on
    // API < 26. Minimal APK footprint (~500KB), standard Android practice.
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    testImplementation(libs.junit)
    // Compose UI-test artifacts are versioned by the BOM; the platform must be
    // present on the androidTest configuration too (implementation platforms do
    // not extend into androidTest).
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}