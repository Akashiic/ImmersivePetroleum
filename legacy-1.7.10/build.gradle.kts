
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// Visual check of the multiblock renderers: IP_SHOWCASE=all ./gradlew runClient
tasks.withType<JavaExec>().configureEach {
    System.getenv("IP_SHOWCASE")?.let { systemProperty("immersivepetroleum.showcase", it) }
}
