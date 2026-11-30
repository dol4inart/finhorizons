plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.kotlin.compose.compiler)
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
            )
            packageName = "finhorizons"
            packageVersion = "0.1.0"
        }
    }
}
