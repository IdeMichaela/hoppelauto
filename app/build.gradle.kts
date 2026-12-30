plugins {
    alias(libs.plugins.android.application)
}

repositories {
    google()
    mavenCentral()
}

android {
    namespace = "com.github.idemichaela.hoppelauto"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.github.idemichaela.hoppelauto"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.1.0"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }

    bundle {
        // Beide Sprachen immer mitliefern, weil man sie in der App umschalten kann.
        // Die Warnung dazu bleibt absichtlich stehen: Android bietet bisher nur diese vorläufige Einstellung an.
        language { enableSplit = false }
    }

    // Diese Liste wäre für Google verschlüsselt und nützt sonst niemandem (F-Droid lehnt sie ab).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Robolectric braucht für die Tests der Bildschirme die Texte der App.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxParallelForks = 2
                // Mit -PwriteMusic schreibt MusicTest die Hörbeispiele im Ordner musik neu.
                if (providers.gradleProperty("writeMusic").isPresent) it.systemProperty("writeMusic", "true")
                // Mit -PwritePictures malt StorePicturesTest die Bilder für die Stores neu.
                if (providers.gradleProperty("writePictures").isPresent) it.systemProperty("writePictures", "true")
                // TextsTest liest auch diese Dateien; ohne Angabe überspringt Gradle den Test, wenn nur sie sich ändern.
                it.inputs.files(rootProject.fileTree("fastlane") { include("metadata/**", "play-foldable/**") }, rootProject.fileTree(".") { include("*.md") })
                    .withPropertyName("storeTexts").withPathSensitivity(PathSensitivity.RELATIVE)
            }
        }
    }

    // Lizenztexte der Bibliotheken, in der App unter „Für Eltern“ zu lesen.
    sourceSets.getByName("main").assets.directories.add("../licenses")
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
