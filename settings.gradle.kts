plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}
rootProject.name = "UniFace"
include("MizanAi")
include("Iris")
include("Matrix")
include("core")
include("academic")