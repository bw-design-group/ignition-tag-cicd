plugins {
  alias(libs.plugins.ignition.module)
  id("eclipse")
  id("com.diffplug.spotless") version "6.25.0"
}

val ignitionTarget = rootProject.findProperty("ignitionTarget")?.toString() ?: "8.3"

// Determine the project version once and reuse it everywhere
val versionProp = project.findProperty("version")?.toString()
// For SNAPSHOT builds, generate an auto-incrementing build number so you can tell
// whether the gateway is running the latest build.  Uses a compact YYMMddHH format
// (2-digit year + 2-digit month + 2-digit day + 2-digit hour) which fits in an int
// and matches the canonical pattern from drivers/ignition.modules.redis-driver.
// Example: 2026-05-13 14:00 → 26051314
val snapshotBuildNumber: String by lazy {
  java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("YYMMddHH"))
}
val projectVersion =
    if (versionProp.isNullOrBlank() || versionProp == "unspecified") "0.0.1-SNAPSHOT"
    else versionProp
// Ignition's Version class only supports major.minor.patch.build (integers only),
// so strip any SemVer pre-release suffix (e.g., "3.0.0-beta.1" -> "3.0.0").
// For SNAPSHOT builds, append the build number as the 4th version segment so it
// shows up in the gateway's module list (e.g., 0.0.1.26051314).
val ignitionVersion =
    projectVersion.replace(Regex("-.*"), "").let { base ->
      if (projectVersion.contains("SNAPSHOT")) "${base}.${snapshotBuildNumber}" else base
    }

// Configure settings that apply to all projects in the build
allprojects {
  apply(plugin = "com.diffplug.spotless")

  spotless {
    java {
      target("src/*/java/**/*.java")
      googleJavaFormat("1.15.0").aosp()
      removeUnusedImports()
      trimTrailingWhitespace()
      endWithNewline()
    }
    kotlinGradle {
      target("*.gradle.kts")
      ktfmt()
      trimTrailingWhitespace()
      endWithNewline()
    }
  }
  version = projectVersion
  apply(plugin = "eclipse")
}

subprojects {
  apply(plugin = "jacoco")

  tasks.withType<Test> {
    useJUnitPlatform()
    finalizedBy(tasks.withType<JacocoReport>())
  }

  tasks.withType<JacocoReport> {
    dependsOn(tasks.withType<Test>())
    reports {
      xml.required.set(true)
      html.required.set(true)
    }
  }
}

ignitionModule {
  name.set("Tag CICD")
  fileName.set("Tag-CICD.modl")
  id.set("tag-cicd")
  moduleVersion.set(ignitionVersion)
  license.set("LICENSE.txt")
  moduleDescription.set("A module to provide Tag related CICD Endpoints")
  requiredIgnitionVersion.set(if (ignitionTarget == "8.1") "8.1.44" else "8.3.1")

  projectScopes.putAll(mapOf(":common" to "GCD", ":gateway" to "G", ":designer" to "D"))

  moduleDependencies.putAll(mapOf())

  hooks.putAll(
      mapOf(
          "dev.bwdesigngroup.ignition.tag_cicd.gateway.TagCICDGatewayHook" to "G",
          "dev.bwdesigngroup.ignition.tag_cicd.designer.TagCICDDesignerHook" to "D"))

  applyInductiveArtifactRepo.set(true)
  skipModlSigning.set(!findProperty("signModule").toString().toBoolean())
}

// Configure the Deploy task provided by the IA plugin
tasks.withType<io.ia.sdk.gradle.modl.task.Deploy>().configureEach {
  hostGateway.set(project.findProperty("hostGateway")?.toString() ?: "")
}

// Custom task for deep cleaning the project
val deepClean by
    tasks.registering {
      dependsOn(allprojects.map { "${it.path}:clean" })
      description = "Executes clean tasks and remove node plugin caches."
      doLast { delete(file(".gradle")) }
    }
