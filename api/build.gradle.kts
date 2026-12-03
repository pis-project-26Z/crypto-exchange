import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
	`java-library`
	id("org.openapi.generator") version "7.26.0"
}

group = "com.pis"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

// After changing dependencies run: ./gradlew :api:dependencies --write-locks
dependencyLocking {
	lockAllConfigurations()
}

dependencies {
	api(platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
	api("org.springframework:spring-web")
	api("org.springframework:spring-context")
	api("jakarta.validation:jakarta.validation-api")
	api("com.fasterxml.jackson.core:jackson-annotations")
	api("org.jspecify:jspecify")
	compileOnly("jakarta.annotation:jakarta.annotation-api")
	compileOnly("jakarta.servlet:jakarta.servlet-api")
}

val sharedSpecs = files("common.yaml")

val specs = fileTree(layout.projectDirectory) {
	include("*.yaml")
	exclude("common.yaml")
}

val generateTasks = specs.map { spec ->
	tasks.register<GenerateTask>("generate${spec.nameWithoutExtension.replaceFirstChar(Char::uppercase)}Api") {
		group = "openapi"
		description = "Generates the Spring code for ${spec.name}."

		generatorName = "spring"
		inputSpec = spec
		schemaLocations.from(sharedSpecs)
		outputDir = layout.buildDirectory.dir("generated/openapi/${spec.nameWithoutExtension}")
		cleanupOutput = true

		apiPackage = "com.pis.cryptoexchange.api"
		modelPackage = "com.pis.cryptoexchange.api.model"
		modelNameSuffix = "Rest"
		globalProperties = mapOf("apis" to "", "models" to "", "supportingFiles" to "ApiUtil.java")
		configOptions = mapOf(
			"useSpringBoot4" to "true",
			"useJackson3" to "true",
			"delegatePattern" to "true",
			"useTags" to "true",
			"useSpringBuiltInValidation" to "true",
			"useJspecify" to "true",
			"documentationProvider" to "none",
			"annotationLibrary" to "none",
			"openApiNullable" to "false",
			"generateJsonIncludeAnnotations" to "false",
			"generateJsonSetterNullsAnnotations" to "false",
			"hideGenerationTimestamp" to "true",
		)
	}
}

sourceSets {
	main {
		java {
			generateTasks.forEach { task -> srcDir(task.map { it.outputDir.get().dir("src/main/java") }) }
		}
	}
}

tasks.register("generateApi") {
	group = "openapi"
	description = "Generates the Spring code for all API specs."
	dependsOn(generateTasks)
}
