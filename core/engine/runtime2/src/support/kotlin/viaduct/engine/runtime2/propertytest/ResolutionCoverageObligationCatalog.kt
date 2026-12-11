package viaduct.engine.runtime2.propertytest

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.fasterxml.jackson.module.kotlin.readValue
import viaduct.engine.runtime2.resolution.ResolutionCoverageObligation
import viaduct.engine.runtime2.resolution.ResolutionCoverageScope
import viaduct.engine.runtime2.resolution.ResolutionStructuralSignature

internal const val RESOLUTION_COVERAGE_OBLIGATIONS_RESOURCE =
    "/viaduct/engine/runtime2/property-tests/resolution-coverage-obligations.yaml"

internal data class ResolutionCoverageObligationManifest(
    val formatVersion: Int,
    val obligations: List<ResolutionCoverageObligationDefinition>,
)

internal data class ResolutionCoverageObligationDefinition(
    val id: String,
    val signature: String,
    val scope: ResolutionCoverageScope,
    val scopeId: String? = null,
    val minimumCases: Int = 1,
    val minimumRegistries: Int = 1,
    val minimumSchemas: Int = 1,
    val priority: Int = 0,
) {
    fun toObligation(): ResolutionCoverageObligation {
        val resolvedSignature =
            ResolutionStructuralSignature.entries.singleOrNull { candidate ->
                candidate.name.lowercase().replace('_', '-') == signature
            } ?: error("Unknown coverage signature '$signature' for obligation '$id'")
        return ResolutionCoverageObligation(
            id = id,
            signature = resolvedSignature,
            scope = scope,
            scopeId = scopeId,
            minimumCases = minimumCases,
            minimumRegistries = minimumRegistries,
            minimumSchemas = minimumSchemas,
            priority = priority,
        )
    }
}

/** YAML catalog defining scope and support requirements for the broad Resolution suite. */
internal class ResolutionCoverageObligationCatalog private constructor(
    private val obligationsById: Map<String, ResolutionCoverageObligation>,
) {
    val ids: Set<String>
        get() = obligationsById.keys

    operator fun get(id: String): ResolutionCoverageObligation {
        return obligationsById[id]
            ?: error("Unknown Resolution coverage obligation '$id'; ids=${ids.sorted()}")
    }

    companion object {
        fun load(
            resource: String = RESOLUTION_COVERAGE_OBLIGATIONS_RESOURCE,
            classLoader: ClassLoader =
                Thread.currentThread().contextClassLoader
                    ?: ResolutionCoverageObligationCatalog::class.java.classLoader,
        ): ResolutionCoverageObligationCatalog {
            val mapper =
                com.fasterxml.jackson.databind.ObjectMapper(YAMLFactory())
                    .registerModule(kotlinModule())
                    .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            val manifest =
                requireNotNull(classLoader.getResourceAsStream(resource.removePrefix("/"))) {
                    "Missing Resolution coverage obligation resource $resource"
                }.use { input -> mapper.readValue<ResolutionCoverageObligationManifest>(input) }
            require(manifest.formatVersion == 1) {
                "Unsupported Resolution coverage obligation formatVersion ${manifest.formatVersion}"
            }
            require(manifest.obligations.map(ResolutionCoverageObligationDefinition::id).distinct().size == manifest.obligations.size) {
                "Resolution coverage obligation ids must be unique"
            }
            val obligations = manifest.obligations.map(ResolutionCoverageObligationDefinition::toObligation)
            return ResolutionCoverageObligationCatalog(obligations.associateBy(ResolutionCoverageObligation::id))
        }
    }
}
