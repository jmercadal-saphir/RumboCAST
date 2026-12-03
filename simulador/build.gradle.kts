// Simulador de compañeros de grupo, para probar la función de grupo sin varios móviles.
// Compila los mismos ficheros de la app (protocolo, GPX, geometría): lo que se prueba es el código real.
//
//   .\gradlew :simulador:run --args="K7PXM2QD ruta.gpx 4"
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

val appSrc = "../app/src/main/java"

sourceSets {
    main {
        kotlin.srcDir(appSrc)
        kotlin.include(
            "com/jmercadal/rumbo/simulador/**",
            "com/jmercadal/rumbo/core/**",
            "com/jmercadal/rumbo/gpx/**",
            "com/jmercadal/rumbo/grupo/GroupLink.kt",
            "com/jmercadal/rumbo/grupo/GroupManager.kt",
        )
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.paho.mqtt)
}

application {
    mainClass.set("com.jmercadal.rumbo.simulador.SimuladorKt")
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}
