import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
	`java-library`
	id("org.openapi.generator") version "7.28.0"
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
	api("org.springframework:spring-webmvc")
	api("jakarta.validation:jakarta.validation-api")
	api("com.fasterxml.jackson.core:jackson-annotations")
	api("org.jspecify:jspecify")
	compileOnly("jakarta.annotation:jakarta.annotation-api")
	compileOnly("jakarta.servlet:jakarta.servlet-api")
}

val generatedApiPackage = "com.pis.cryptoexchange.api"
val generatedModelPackage = "$generatedApiPackage.model"
val generatedModelSuffix = "Rest"
val commonSpec = layout.projectDirectory.file("common.yaml")

// Schemas from common.yaml that the other specs use; each is generated once and reused by them
val commonSchemas = listOf("Error", "PageInfo")

val specs = fileTree(layout.projectDirectory) {
	include("*.yaml")
	exclude("common.yaml")
}

fun GenerateTask.configureSpring(name: String) {
	group = "openapi"
	generatorName = "spring"
	outputDir = layout.buildDirectory.dir("generated/openapi/$name")
	cleanupOutput = true
	apiPackage = generatedApiPackage
	modelPackage = generatedModelPackage
	modelNameSuffix = generatedModelSuffix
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

// common.yaml holds only components; the generator needs a whole document, so it gets a copy with a header
val commonSpecDocument = layout.buildDirectory.file("openapi/common.yaml")

val prepareCommonSpec = tasks.register("prepareCommonSpec") {
	group = "openapi"
	description = "Wraps common.yaml in a minimal OpenAPI document for the generator."
	val source = commonSpec
	val target = commonSpecDocument
	inputs.file(source)
	outputs.file(target)
	doLast {
		target.get().asFile.writeText(
			"openapi: 3.0.3\ninfo:\n  title: Common\n  version: 0.1.0\npaths: {}\n" + source.asFile.readText()
		)
	}
}

val generateCommon = tasks.register<GenerateTask>("generateCommon") {
	configureSpring("common")
	description = "Generates the shared models from common.yaml and the ApiUtil helper the delegates use."
	dependsOn(prepareCommonSpec)
	inputSpec = commonSpecDocument
	globalProperties = mapOf("models" to "", "supportingFiles" to "ApiUtil.java")
}

val generateApis = specs.map { spec ->
	tasks.register<GenerateTask>("generate${spec.nameWithoutExtension.replaceFirstChar(Char::uppercase)}Api") {
		configureSpring(spec.nameWithoutExtension)
		description = "Generates the Spring code for ${spec.name}."
		inputSpec = spec
		schemaLocations.from(commonSpec)
		globalProperties = mapOf("apis" to "", "models" to "")
		// Common schemas point at the classes from generateCommon instead of being generated again.
		// Streams are returned as Spring's SseEmitter, which Spring MVC sends as Server-Sent Events.
		schemaMappings = commonSchemas.associateWith { "$generatedModelPackage.$it$generatedModelSuffix" } +
			mapOf(
				"PriceStream" to "org.springframework.web.servlet.mvc.method.annotation.SseEmitter",
				"NotificationStream" to "org.springframework.web.servlet.mvc.method.annotation.SseEmitter",
			)
	}
}

val generateTasks = generateApis + generateCommon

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
