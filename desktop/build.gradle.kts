plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val arm = arch == "aarch64" || arch == "arm64"
    val x64 = arch == "x86_64" || arch == "amd64"
    val platform = when {
        os.startsWith("mac") && arm -> "macos-arm64"
        os.startsWith("mac") && x64 -> "macos-x64"
        os.startsWith("windows") && arm -> "windows-arm64"
        os.startsWith("windows") && x64 -> "windows-x64"
        os.startsWith("linux") && x64 -> "linux-x64"
        else -> error("Unsupported mpv platform: $os $arch")
    }
    runtimeOnly("org.openani.mediamp:mediamp-mpv-runtime-$platform:0.5.1")
    val speechPlatform = when (platform) {
        "macos-arm64" -> "osx-aarch64"
        "macos-x64" -> "osx-x64"
        "windows-arm64" -> "win-arm64"
        "windows-x64" -> "win-x64"
        else -> "linux-x64"
    }
    runtimeOnly("com.github.k2-fsa.sherpa-onnx:sherpa-onnx-native-lib-$speechPlatform:v1.13.5")
}

compose.desktop {
    application {
        mainClass = "io.github.benderblog.tianjinradio.desktop.MainKt"
        javaHome = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
            .get().metadata.installationPath.asFile.absolutePath
        nativeDistributions {
            packageName = "TianjinRadio"
            packageVersion = "1.0.0"
            includeAllModules = true
            appResourcesRootDir.set(layout.buildDirectory.dir("nativeResources"))
        }
    }
}

val hostOs = System.getProperty("os.name")
val isWindows = hostOs.startsWith("Windows")
val isMac = hostOs.startsWith("Mac")
val isLinux = hostOs.startsWith("Linux")
val playerBinary = layout.buildDirectory.file(if (isWindows) "nativeResources/common/radio-player.exe" else "nativeResources/common/radio-player")
val compilePlayer = tasks.register<Exec>("compileNativePlayer") {
    val source = layout.projectDirectory.file(when {
        isMac -> "src/macos/RadioPlayer.swift"
        isWindows -> "src/windows/radio_player.cpp"
        isLinux -> "src/linux/radio_player.c"
        else -> error("Unsupported desktop system: $hostOs")
    })
    inputs.file(source)
    outputs.file(playerBinary)
    doFirst { outputs.files.singleFile.parentFile.mkdirs() }
    when {
        isMac -> commandLine("swiftc", source.asFile, "-o", playerBinary.get().asFile)
        isLinux -> commandLine(
            "sh", "-c", "exec cc \"\$1\" -o \"\$2\" \$(pkg-config --cflags --libs gstreamer-1.0)",
            "sh", source.asFile, playerBinary.get().asFile,
        )
        isWindows -> commandLine(
            "cl", "/nologo", "/EHsc", "/std:c++17", source.asFile,
            "/Fe:${playerBinary.get().asFile.absolutePath}", "/Fo:${playerBinary.get().asFile.parent}/radio_player.obj",
            "/link", "windowsapp.lib", "crypt32.lib", "mmdevapi.lib", "ole32.lib",
        )
    }
}
tasks.withType<JavaExec>().configureEach {
    if (name == "run") {
        dependsOn(compilePlayer)
        systemProperty("tianjin.player", playerBinary.get().asFile.absolutePath)
    }
}
tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(compilePlayer) }
