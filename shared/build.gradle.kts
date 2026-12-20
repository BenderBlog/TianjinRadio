plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.multiplatform.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "io.github.benderblog.tianjinradio.shared"
        compileSdk = 37
        minSdk = 30
        androidResources { enable = true }
    }
    jvm("desktop")
    jvmToolchain(21)
    applyDefaultHierarchyTemplate()

    sourceSets {
        val commonMain = getByName("commonMain") {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation("org.jetbrains.compose.material3:material3:${libs.versions.composeMaterial3.get()}")
                implementation(compose.components.resources)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.datetime)
                implementation(libs.ktor.client.core)
                implementation(libs.coil.compose)
                implementation(libs.coil.network.ktor)
            }
        }
        val jvmSharedMain = create("jvmSharedMain") { dependsOn(commonMain) }
        getByName("androidMain") {
            dependsOn(jvmSharedMain)
            dependencies { implementation(libs.ktor.client.engine.defaults) }
        }
        getByName("desktopMain") {
            dependsOn(jvmSharedMain)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.client.engine.defaults)
                implementation("org.openani.mediamp:mediamp-mpv:0.5.1")
                implementation("com.github.k2-fsa.sherpa-onnx:sherpa-onnx-jvm:v1.13.5")
            }
        }
    }
}

compose.resources {
    packageOfResClass = "io.github.benderblog.tianjinradio.resources"
    publicResClass = true
}
