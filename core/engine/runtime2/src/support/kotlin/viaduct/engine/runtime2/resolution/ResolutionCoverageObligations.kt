package viaduct.engine.runtime2.resolution

import viaduct.engine.runtime2.arbitrary.ResolverTestCoordinates

/** The boundary within which a coverage observation must satisfy an obligation. */
internal enum class ResolutionCoverageScope {
    RESOLVER_OCCURRENCE,
    DEPENDENCY_SLICE,
    WHOLE_RESULT,
}

/** A named requirement for independently supported structural coverage. */
internal data class ResolutionCoverageObligation(
    val id: String,
    val signature: ResolutionStructuralSignature,
    val scope: ResolutionCoverageScope,
    val scopeId: String? = null,
    val minimumCases: Int = 1,
    val minimumRegistries: Int = 1,
    val minimumSchemas: Int = 1,
    val priority: Int = 0,
) {
    init {
        require(id.isNotBlank())
        require(scope == ResolutionCoverageScope.WHOLE_RESULT || !scopeId.isNullOrBlank()) {
            "A resolver-occurrence or dependency-slice obligation needs a target scope id"
        }
        require(minimumCases > 0)
        require(minimumRegistries > 0)
        require(minimumSchemas > 0)
        require(priority >= 0)
    }
}

/** Identifies the evidence scope associated with one signature in one generated case. */
internal data class ResolutionCoverageEvidence(
    val signature: ResolutionStructuralSignature,
    val scope: ResolutionCoverageScope,
    val scopeId: String,
) {
    init {
        require(scopeId.isNotBlank())
    }
}

/** Minimum-support and replay data for one coverage obligation. */
internal data class ResolutionCoverageStatus(
    val obligation: ResolutionCoverageObligation,
    val distinctCases: Int,
    val distinctRegistries: Int,
    val distinctSchemas: Int,
    val examples: List<ResolverTestCoordinates>,
) {
    val satisfied: Boolean
        get() =
            distinctCases >= obligation.minimumCases &&
                distinctRegistries >= obligation.minimumRegistries &&
                distinctSchemas >= obligation.minimumSchemas
}

/** Collects support without allowing one case to count more than once per obligation. */
internal class ResolutionCoverageObligationLedger(
    obligations: Set<ResolutionCoverageObligation>,
) {
    private val obligationsBySignatureAndScope: Map<Pair<ResolutionStructuralSignature, ResolutionCoverageScope>, List<ResolutionCoverageObligation>> =
        obligations.groupBy { obligation -> obligation.signature to obligation.scope }
    private val casesByObligation: MutableMap<String, MutableMap<ResolverTestCoordinates, String>> =
        obligations
            .associate { obligation ->
                obligation.id to linkedMapOf<ResolverTestCoordinates, String>()
            }.toMutableMap()

    init {
        require(obligations.map(ResolutionCoverageObligation::id).distinct().size == obligations.size) {
            "Coverage obligation ids must be unique"
        }
    }

    fun record(
        evidence: Set<ResolutionCoverageEvidence>,
        coordinates: ResolverTestCoordinates,
        registryId: String,
    ) {
        require(registryId.isNotBlank())
        evidence.forEach { item ->
            obligationsBySignatureAndScope[item.signature to item.scope].orEmpty().forEach { obligation ->
                if (obligation.scopeId == null || obligation.scopeId == item.scopeId) {
                    casesByObligation.getValue(obligation.id).putIfAbsent(coordinates, registryId)
                }
            }
        }
    }

    fun statuses(): List<ResolutionCoverageStatus> =
        obligationsBySignatureAndScope.values.flatten().map { obligation ->
            val cases = casesByObligation.getValue(obligation.id)
            ResolutionCoverageStatus(
                obligation = obligation,
                distinctCases = cases.size,
                distinctRegistries = cases.values.toSet().size,
                distinctSchemas = cases.keys.map(ResolverTestCoordinates::schemaIndex).toSet().size,
                examples = cases.keys.take(3),
            )
        }

    fun requireSatisfied() {
        val missed = statuses().filterNot(ResolutionCoverageStatus::satisfied)
        check(missed.isEmpty()) {
            "Coverage obligations are under-supported: " +
                missed.joinToString { status ->
                    "${status.obligation.id}(scope=${status.obligation.scope}, " +
                        "cases=${status.distinctCases}/${status.obligation.minimumCases}, " +
                        "registries=${status.distinctRegistries}/" +
                        "${status.obligation.minimumRegistries}, schemas=" +
                        "${status.distinctSchemas}/${status.obligation.minimumSchemas}, " +
                        "replay=${status.examples.joinToString { it.summary() }})"
                }
        }
    }

    fun render(): String =
        statuses().joinToString(prefix = "[", postfix = "]") { status ->
            val obligation = status.obligation
            "${obligation.id}{scope=${obligation.scope}" +
                "${obligation.scopeId?.let { id -> ":$id" }.orEmpty()}, " +
                "priority=${obligation.priority}, cases=${status.distinctCases}/" +
                "${obligation.minimumCases}, registries=${status.distinctRegistries}/" +
                "${obligation.minimumRegistries}, schemas=${status.distinctSchemas}/" +
                "${obligation.minimumSchemas}, satisfied=${status.satisfied}, " +
                "replay=${status.examples.joinToString { it.summary() }}}"
        }
}
