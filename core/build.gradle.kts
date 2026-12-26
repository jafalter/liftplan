import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktlint)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

ktlint {
    version = libs.versions.ktlint
}

// The tests read the published examples and the code samples in the docs, so those stay correct.
sourceSets.test {
    resources.srcDirs(rootDir.resolve("examples"), rootDir.resolve("docs"))
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.snakeyaml.engine)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // The tests also check the exercise catalogue that is bundled with the app.
    systemProperty("liftplan.root", rootDir.path)
    inputs.dir(rootDir.resolve("app/src/main/assets/exercises")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootDir.resolve("MEDIA_LICENSES.md")).withPathSensitivity(PathSensitivity.RELATIVE)
}
