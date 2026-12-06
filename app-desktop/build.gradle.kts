plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.composecompiler)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(project(":ui-shared"))
    implementation(project(":core"))
}

compose.desktop {
    application {
        mainClass = "dev.finhorizons.desktop.MainKt"
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.AppImage,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
            )
            packageName = "finhorizons"
            packageVersion = "1.0.1"
            description = "Financial Horizons — offline personal finance planner"
            vendor = "dol4inart"
            modules("java.sql")
            linux {
                iconFile.set(project.file("icons/finhorizons.png"))
                menuGroup = "Finance"
                shortcut = true
            }
            windows {
                iconFile.set(project.file("icons/finhorizons.ico"))
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
            }
        }
    }
}
