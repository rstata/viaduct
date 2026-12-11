package viaduct.engine.runtime2.resolution

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import viaduct.engine.runtime2.arbitrary.ResolverTestCoordinates

class ResolutionCoverageObligationsTest {
    @Test
    fun `support counts distinct cases registries and schemas`() {
        val obligation =
            ResolutionCoverageObligation(
                id = "mixed-binding-sources",
                signature = ResolutionStructuralSignature.MIXED_BINDING_SOURCES,
                scope = ResolutionCoverageScope.WHOLE_RESULT,
                minimumCases = 3,
                minimumRegistries = 2,
                minimumSchemas = 2,
            )
        val ledger = ResolutionCoverageObligationLedger(setOf(obligation))
        val evidence =
            setOf(
                ResolutionCoverageEvidence(
                    signature = obligation.signature,
                    scope = obligation.scope,
                    scopeId = "result",
                ),
            )

        ledger.record(evidence, coordinates(1, 1, 1), "1:1")
        ledger.record(evidence, coordinates(1, 1, 1), "1:1")
        ledger.record(evidence, coordinates(1, 2, 1), "1:2")
        ledger.record(evidence, coordinates(2, 1, 1), "2:1")

        val status = ledger.statuses().single()
        assertEquals(3, status.distinctCases)
        assertEquals(3, status.distinctRegistries)
        assertEquals(2, status.distinctSchemas)
        assertEquals(3, status.examples.size)
        assertTrue(status.satisfied)
    }

    @Test
    fun `evidence outside a targeted scope cannot satisfy the obligation`() {
        val obligation =
            ResolutionCoverageObligation(
                id = "resolver-variable-owner",
                signature = ResolutionStructuralSignature.OBJECT_PATH_VARIABLE_OWNER,
                scope = ResolutionCoverageScope.RESOLVER_OCCURRENCE,
                scopeId = "Query.user.name",
            )
        val ledger = ResolutionCoverageObligationLedger(setOf(obligation))

        ledger.record(
            evidence =
                setOf(
                    ResolutionCoverageEvidence(
                        signature = obligation.signature,
                        scope = obligation.scope,
                        scopeId = "Query.user.email",
                    ),
                ),
            coordinates = coordinates(1, 1, 1),
            registryId = "1:1",
        )

        val status = ledger.statuses().single()
        assertFalse(status.satisfied)
        assertEquals(0, status.distinctCases)
    }

    private fun coordinates(
        schema: Int,
        registry: Int,
        query: Int,
    ) = ResolverTestCoordinates(
        profile = "coverage-test",
        seed = 42L,
        schemaIndex = schema,
        registryIndex = registry,
        queryIndex = query,
    )
}
