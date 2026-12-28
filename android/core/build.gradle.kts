plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
// Le catalogue partagé avec le serveur est embarqué tel quel, sous /catalog.
val catalogRes = tasks.register<Sync>("catalogResources") {
    from("../../catalog") { into("catalog") }
    into(layout.buildDirectory.dir("catalogRes"))
}
sourceSets.main { resources.srcDir(catalogRes) }
dependencies {
    api(libs.serialization.json)
    testImplementation(libs.junit)
}
