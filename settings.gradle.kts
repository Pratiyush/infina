pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "infinna"
include(":app", ":runtime", ":terminal-emulator", ":terminal-view")
