pluginManagement {
    // Miroir public de Maven Central hébergé par Google, en premier : Maven Central limite le débit (erreur 429), surtout en CI.
    repositories { google(); maven("https://maven-central.storage-download.googleapis.com/maven2/"); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "CoffeeAnalyzer"
include(":core", ":app")
