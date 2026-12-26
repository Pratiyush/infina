pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "infina"
include(":app", ":runtime", ":terminal-emulator", ":terminal-view")
