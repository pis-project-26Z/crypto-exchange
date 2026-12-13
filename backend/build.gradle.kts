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

// Versions come from v* tags: a tagged commit is its release (1.6.0), any other commit a snapshot of the next
// version (1.7.0-SNAPSHOT-abc1234 on main, 1.6.1-SNAPSHOT-abc1234 on release/1.6); the commit keeps Docker tags unique.
// Releasing: `./gradlew createMinorRelease` (or createMajorRelease) on an up-to-date main tags vX.Y.0 and pushes the
// new branch release/X.Y, which Jenkins deploys to prod. Patches: Jenkins runs createPatchRelease (RELEASE_PATCH).
val versionTag = Regex("""v(\d+)\.(\d+)\.(\d+)""")
val releaseBranch = Regex("""release/(\d+)\.(\d+)""")

fun git(vararg args: String): String {
	val process = ProcessBuilder("git", *args).directory(projectDir).redirectErrorStream(true).start()
	val output = process.inputStream.bufferedReader().readText().trim()
	if (process.waitFor() != 0) {
		throw GradleException("git ${args.joinToString(" ")} failed:\n$output")
	}
	return output
}

fun versionsOf(tags: String): List<List<Int>> = tags.lines()
	.mapNotNull { versionTag.matchEntire(it.trim()) }
	.map { match -> match.groupValues.drop(1).map(String::toInt) }
	.sortedWith(compareBy({ it[0] }, { it[1] }, { it[2] }))

// Jenkins checks out a detached HEAD and names the branch in BRANCH_NAME
fun currentBranch(): String = System.getenv("BRANCH_NAME") ?: git("rev-parse", "--abbrev-ref", "HEAD")

fun nextPatch(branch: MatchResult): List<Int> {
	val (major, minor) = branch.groupValues.drop(1).map(String::toInt)
	val released = versionsOf(git("tag", "--list", "v$major.$minor.*")).lastOrNull()
	return listOf(major, minor, released?.let { it[2] + 1 } ?: 0)
}

fun appVersion(): String {
	// The pipeline computes the version once and passes it on, because its build containers have no git
	System.getenv("APP_VERSION")?.let { return it }
	return try {
		versionsOf(git("tag", "--points-at", "HEAD", "--list", "v*")).lastOrNull()?.let { return it.joinToString(".") }
		val next = releaseBranch.matchEntire(currentBranch())?.let(::nextPatch)
			?: versionsOf(git("tag", "--list", "v*")).lastOrNull()?.let { listOf(it[0], it[1] + 1, 0) }
			?: listOf(0, 1, 0)
		"${next.joinToString(".")}-SNAPSHOT-${git("rev-parse", "--short=7", "HEAD")}"
	} catch (e: Exception) {
		logger.warn("No version from git (${e.message?.lineSequence()?.first()}), using 0.0.0-SNAPSHOT")
		"0.0.0-SNAPSHOT"
	}
}

version = appVersion()

fun requireReleasable(branch: String) {
	// Untracked files do not change what gets tagged, and CI workspaces keep some from earlier builds
	if (git("status", "--porcelain", "--untracked-files=no").isNotEmpty()) {
		throw GradleException("Commit or stash your changes first")
	}
	git("fetch", "--quiet", "--tags", "origin", branch)
	if (git("rev-parse", "HEAD") != git("rev-parse", "origin/$branch")) {
		throw GradleException("HEAD must be the same as origin/$branch; pull or push first")
	}
	val releasedHere = git("tag", "--points-at", "HEAD", "--list", "v*")
	if (releasedHere.isNotEmpty()) {
		throw GradleException("This commit is already released as $releasedHere")
	}
}

fun pushRelease(version: List<Int>, branch: String?) {
	val tag = "v${version.joinToString(".")}"
	git("tag", "--annotate", tag, "--message", "Release ${version.joinToString(".")}")
	branch?.let { git("branch", it) }
	try {
		git("push", "--atomic", "origin", *listOfNotNull(branch, tag).toTypedArray())
	} catch (e: GradleException) {
		git("tag", "--delete", tag)
		branch?.let { git("branch", "--delete", "--force", it) }
		throw e
	}
	logger.lifecycle("Released ${version.joinToString(".")}: pushed ${listOfNotNull(branch, tag).joinToString(" and ")}")
}

fun createReleaseBranch(major: Boolean) {
	if (currentBranch() != "main") {
		throw GradleException("Releases are created from main")
	}
	requireReleasable("main")
	val latest = versionsOf(git("tag", "--list", "v*")).lastOrNull()
	val version = when {
		latest == null -> if (major) listOf(1, 0, 0) else listOf(0, 1, 0)
		major -> listOf(latest[0] + 1, 0, 0)
		else -> listOf(latest[0], latest[1] + 1, 0)
	}
	pushRelease(version, "release/${version[0]}.${version[1]}")
}

tasks.register("createMinorRelease") {
	group = "release"
	description = "Tags the next minor version on main and pushes its release branch"
	doLast { createReleaseBranch(major = false) }
}

tasks.register("createMajorRelease") {
	group = "release"
	description = "Tags the next major version on main and pushes its release branch"
	doLast { createReleaseBranch(major = true) }
}

tasks.register("createPatchRelease") {
	group = "release"
	description = "Tags the next patch version on a release branch (run by Jenkins with RELEASE_PATCH)"
	doLast {
		val branch = currentBranch()
		val match = releaseBranch.matchEntire(branch) ?: throw GradleException("Patches are released from release/X.Y branches")
		requireReleasable(branch)
		pushRelease(nextPatch(match), null)
	}
}

tasks.register("printVersion") {
	group = "release"
	description = "Prints the version of this build"
	val printed = version.toString()
	doLast { println(printed) }
}
