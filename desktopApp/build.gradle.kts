import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.components.resources)
    implementation(libs.compose.uiToolingPreview)
}

val defaultAppVersion = "1.0.0"
val resolvedAppVersion = providers.gradleProperty("appVersion")
    .orElse(defaultAppVersion)
    .get()
    .removePrefix("v")

val linuxIconFile = project.file("icons/icon.png")

compose.desktop {
    application {
        mainClass = "ru.sotber.sapr_wolf.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "SAPR-WOLF"
            packageVersion = resolvedAppVersion
            vendor = "SoTBeR"

            includeAllModules = true

            windows {
                menuGroup = "SAPR-WOLF"
                shortcut = true
                dirChooser = true
                upgradeUuid = "b8c4e7f2-6d3a-4b1e-9c2d-5a7f8e1b3c4d"
                iconFile.set(project.file("icons/icon.ico"))
            }

            macOS {
                bundleID = "ru.sotber.sapr_wolf"
                dockName = "SAPR-WOLF"
                iconFile.set(project.file("icons/icon.icns"))
            }

            linux {
                packageName = "sapr-wolf"
                menuGroup = "SAPR-WOLF"
                appCategory = "Science"
                if (linuxIconFile.exists()) {
                    iconFile.set(linuxIconFile)
                }
            }
        }

        jvmArgs += listOf(
            "--enable-native-access=ALL-UNNAMED"
        )
    }
}