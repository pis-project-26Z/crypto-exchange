import net.ltgt.gradle.errorprone.errorprone
import net.ltgt.gradle.nullaway.nullaway

plugins {
	`maven-publish`
	java
	jacoco
	id("org.springframework.boot") version "4.2.0"
	id("io.spring.dependency-management") version "1.1.7"
	id("net.ltgt.errorprone") version "5.2.0"
	id("net.ltgt.nullaway") version "3.3.0"
}

group = "com.pis"
// The pipeline sets APP_VERSION from GitVersion (see README)
version = providers.environmentVariable("APP_VERSION").getOrElse("0.0.0-SNAPSHOT")

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

nullaway {
	onlyNullMarked = true
	jspecifyMode = true
}

tasks.withType<JavaCompile>().configureEach {
	options.errorprone {
		disableAllChecks = true
		excludedPaths = ".*/build/generated/.*"
		nullaway {
			error()
			handleTestAssertionLibraries = true
		}
	}
	options.compilerArgs.addAll(listOf(
		"-Amapstruct.defaultComponentModel=spring",
		"-Amapstruct.unmappedTargetPolicy=ERROR",
	))
}

val mapstructVersion = "1.6.3"

// After changing dependencies run: ./gradlew dependencies --write-locks
dependencyLocking {
	lockAllConfigurations()
}

dependencies {
	implementation(project(":api"))
	implementation("org.jspecify:jspecify")
	implementation("org.mapstruct:mapstruct:$mapstructVersion")
	compileOnly("org.projectlombok:lombok")
	annotationProcessor("org.projectlombok:lombok")
	annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")
	annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-websocket")
	implementation("org.springframework.boot:spring-boot-starter-restclient")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-jdbc")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("io.micrometer:micrometer-registry-prometheus")
	runtimeOnly("org.flywaydb:flyway-database-postgresql")
	runtimeOnly("org.postgresql:postgresql")
	developmentOnly("org.springframework.boot:spring-boot-docker-compose")
	testCompileOnly("org.projectlombok:lombok")
	testAnnotationProcessor("org.projectlombok:lombok")
	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-jdbc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.testcontainers:testcontainers-junit-jupiter")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	errorprone("com.google.errorprone:error_prone_core:2.53.0")
	errorprone("com.uber.nullaway:nullaway:0.14.4")
}

// A fixed name, so the Docker image does not depend on the project version
tasks.bootJar {
	archiveFileName = "cryptoexchange.jar"
}

springBoot {
	buildInfo()
}

tasks.bootRun {
	systemProperty("spring.profiles.active", "dev")
}

tasks.withType<Test> {
	useJUnitPlatform()
}

jacoco {
	toolVersion = "0.8.16"
}

tasks.test {
	finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
	dependsOn(tasks.test)
	reports {
		xml.required = true
		html.required = true
	}
	// The *Application class just starts Spring, so leave it out of coverage
	classDirectories.setFrom(
		files(classDirectories.files.map {
			fileTree(it) { exclude("**/*Application.class") }
		})
	)
}

publishing {
	publications {
		create<MavenPublication>("mavenJava") {
			artifact(tasks.named("bootJar"))
		}
	}
	repositories {
		maven {
			val nexusBaseUrl = System.getenv("NEXUS_URL") ?: "http://localhost:8081"
			val repo = if (version.toString().endsWith("SNAPSHOT")) {
				"maven-snapshots"
			} else {
				"maven-releases"
			}
			url = uri("$nexusBaseUrl/repository/$repo/")
			isAllowInsecureProtocol = true
			credentials {
				username = System.getenv("NEXUS_USER") ?: ""
				password = System.getenv("NEXUS_PASS") ?: ""
			}
		}
	}
}
