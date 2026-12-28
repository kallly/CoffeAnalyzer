pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central limite le téléchargement des gros fichiers de Robolectric (erreur 429) : miroir public de Google.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { content { includeGroupAndSubgroups("org.robolectric") } }
        mavenCentral()
    }
}
rootProject.name = "CoffeeAnalyzer"
include(":core", ":app")
