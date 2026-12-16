plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    jvm("desktop")
    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation("org.json:json:20240303")
                implementation("org.apache.pdfbox:pdfbox:3.0.4")
                // Catalog product photos are WebP; Java ImageIO needs this reader plugin.
                implementation("org.sejda.imageio:webp-imageio:0.1.6")
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "tj.techcom.desktop.MainKt"
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe
            )
            packageName = "KP-Techcom-Desktop"
            packageVersion = "1.0.0"
            description = "Techcom Quotation Desktop"
            vendor = "Techcom"
        }
    }
}
