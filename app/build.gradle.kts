plugins {
    id("com.android.application")
}

// Die Version steht nur in BuildInfo.java. versionCode muss mit jedem Release steigen: 0.5.0 -> 500, 1.2.3 -> 10203
val appVersion: String = providers.fileContents(layout.projectDirectory.file("src/main/java/app/liegestuetze/BuildInfo.java"))
    .asText.get().let { Regex("VERSION = \"(\\d+\\.\\d+\\.\\d+)\"").find(it) }?.groupValues?.get(1)
    ?: error("BuildInfo.VERSION fehlt oder ist nicht MAJOR.MINOR.PATCH")
val appVersionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) -> major * 10000 + minor * 100 + patch }

// Signatur: Passwort nur per Umgebungsvariable. Ohne KS_PASS entsteht eine unsignierte Release-APK.
val ksPass: String? = providers.environmentVariable("KS_PASS").orNull?.takeIf { it.isNotEmpty() }

android {
    namespace = "app.liegestuetze"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.liegestuetze" // nie ändern, sonst kein Update über ältere Versionen
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersion
    }

    signingConfigs {
        if (ksPass != null) create("release") {
            storeFile = rootProject.file(providers.environmentVariable("KEYSTORE").getOrElse("keystore/release.jks"))
            storePassword = ksPass
            keyAlias = "app"
            keyPassword = ksPass
            enableV3Signing = true
        }
    }

    buildTypes {
        // Beide Varianten ohne ungenutzten Code (sonst steckt die ganze Kotlin-Bibliothek in der APK).
        // Auch bei „repz Test“, damit fehlender Code schon beim Testen auf dem Handy auffällt.
        configureEach {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // „repz Test“: eigene App-ID, eigener Name (src/debug/res) und eigene Daten, installierbar neben repz
        debug {
            applicationIdSuffix = ".test"
            versionNameSuffix = providers.environmentVariable("TEST_LABEL").orNull?.let { "-$it" } ?: "-test"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Keine verschlüsselte Abhängigkeitsliste für Google in der APK
    dependenciesInfo {
        includeInApk = false
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517") // auf dem Handy Teil von Android, in Tests sonst nur Attrappe
}

// Jede Activity muss im Manifest stehen (sonst Absturz beim Öffnen)
val checkActivities = tasks.register("checkActivities") {
    val sources = fileTree("src/main") { include("**/*.java", "**/*.kt") }
    val manifest = file("src/main/AndroidManifest.xml")
    inputs.files(sources, manifest)
    doLast {
        val declared = manifest.readText()
        val missing = sources.files
            .filter { Regex("""extends Activity\b|:\s*Activity\(""").containsMatchIn(it.readText()) }
            .map { it.nameWithoutExtension }
            .filterNot { declared.contains("$it\"") }
        if (missing.isNotEmpty()) throw GradleException("Fehlt im Manifest: $missing")
    }
}
tasks.named("preBuild") { dependsOn(checkActivities) }
