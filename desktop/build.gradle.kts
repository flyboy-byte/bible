plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin { jvmToolchain(21) }

sourceSets["main"].kotlin.srcDir("../shared/kotlin")
sourceSets["main"].resources.srcDir("../shared/resources")

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    testImplementation(kotlin("test"))
    @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
    testImplementation(compose.uiTest)
}

compose.desktop { application { mainClass = "com.flyboybyte.bible.MainKt" } }

tasks.register<JavaExec>("shots") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.flyboybyte.bible.ShotsKt"
    args(providers.gradleProperty("out").getOrElse("build/shots"))
}
