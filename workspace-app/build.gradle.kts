plugins {
    application
    alias(libs.plugins.javafx)
}

javafx {
    version = libs.versions.javafx.get()
    modules = listOf("javafx.controls", "javafx.fxml")
}

application {
    mainClass.set("com.workspace.app.Main")
}

dependencies {
    implementation(project(":workspace-core"))
    implementation(libs.jackson.databind)
    implementation(libs.jackson.jsr310)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.archunit.junit5)
}

tasks.register<Exec>("createWindowsAppImage") {
    group = "distribution"
    description = "JDK 21 jpackage aracıyla bağımsız Windows uygulama paketi (app-image) üretir."
    dependsOn("installDist")

    val distLibDir = layout.buildDirectory.dir("install/workspace-app/lib")
    val outputDir = layout.buildDirectory.dir("jpackage")

    doFirst {
        outputDir.get().asFile.deleteRecursively()
        val javaHome = System.getProperty("java.home")
        val jpackageBin = file("$javaHome/bin/jpackage.exe").takeIf { it.exists() }
            ?: file("$javaHome/bin/jpackage")
        commandLine(
            jpackageBin.absolutePath,
            "--type", "app-image",
            "--name", "PersonalWorkspace",
            "--app-version", "1.0.0",
            "--input", distLibDir.get().asFile.absolutePath,
            "--main-jar", "workspace-app-${project.version}.jar",
            "--main-class", "com.workspace.app.Main",
            "--dest", outputDir.get().asFile.absolutePath
        )
    }
}
