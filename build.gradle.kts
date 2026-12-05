plugins {
    java
}

group = "dev.kride"
version = "0.1.0"

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

repositories {
    // Paper 저장소가 Maven Central 의 라이브러리도 함께 내준다. 먼저 두면 Central 의 요청 제한에 덜 걸린다.
    maven("https://repo.papermc.io/repository/maven-public/")
    mavenCentral()
}

val paperApi = "1.21.4-R0.1-SNAPSHOT"

dependencies {
    // 서버(Paper)가 실행할 때 갖고 있는 것이라 플러그인 파일에는 넣지 않는다. Gson 도 Paper 안에 들어 있다.
    compileOnly("io.papermc.paper:paper-api:$paperApi")

    testImplementation("io.papermc.paper:paper-api:$paperApi")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.45.1")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }

tasks.processResources {
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("failed"); showStandardStreams = false }
}
