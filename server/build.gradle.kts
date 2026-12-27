val ktor_version = project.property("ktor_version") as String
val kotlin_version = project.property("kotlin_version") as String
val logback_version = project.property("logback_version") as String

plugins {
    id("io.ktor.plugin") version "3.6.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
    application
}

dependencies {
    implementation("io.ktor:ktor-server-content-negotiation-jvm")
    implementation("io.ktor:ktor-server-core-jvm")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm")
    implementation("io.ktor:ktor-server-default-headers-jvm")
    implementation("io.ktor:ktor-server-cors-jvm")
    implementation("io.ktor:ktor-server-auth-jvm")
    implementation("com.auth0:java-jwt:4.6.2")
    implementation("org.jline:jline:4.7.1")
    implementation("io.ktor:ktor-server-netty-jvm")
    implementation("io.ktor:ktor-server-call-logging-jvm")
    implementation("io.ktor:ktor-server-metrics-jvm")
    implementation("io.ktor:ktor-server-status-pages-jvm")
    implementation("ch.qos.logback:logback-classic:$logback_version")
    implementation("com.github.docker-java:docker-java-transport-okhttp:3.7.1")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("redis.clients:jedis:8.1.0")
    implementation("org.jetbrains.exposed:exposed-core:1.6.2")
    implementation("org.jetbrains.exposed:exposed-jdbc:1.6.2")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("com.github.98ping:amber:0736407e62")
    implementation("com.github.Carleslc.Simple-YAML:Simple-Yaml:1.8.9")
    testImplementation("io.ktor:ktor-server-test-host-jvm")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:$kotlin_version")
}

application {
    mainClass.set("ltd.matrixstudios.skeleton.SkeletonServer")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment", "--enable-native-access=ALL-UNNAMED")
}

tasks.withType<Jar> {
    manifest {
        attributes("Enable-Native-Access" to "ALL-UNNAMED", "Enable-Final-Field-Mutation" to "ALL-UNNAMED")
    }
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}
