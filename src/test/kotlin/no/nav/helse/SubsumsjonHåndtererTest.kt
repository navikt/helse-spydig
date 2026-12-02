package no.nav.helse

import com.networknt.schema.Error
import io.prometheus.client.CollectorRegistry
import org.apache.kafka.clients.consumer.ConsumerRecord
import tools.jackson.databind.JsonNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class SubsumsjonHåndtererTest {
    private val validerteMeldinger = mutableListOf<JsonNode>()
    private var valideringsfeil: List<Error>? = null

    private fun håndterer(cluster: String = "prod-gcp") =
        SubsumsjonHåndterer(
            valider = {
                validerteMeldinger.add(it)
                valideringsfeil
            },
            cluster = cluster,
        )

    @Test
    fun `melding som ikke er en subsumsjon blir ikke validert`() {
        håndterer().håndter(lagRecord("""{"id": "1", "eventName": "noe_annet"}"""))

        assertTrue(validerteMeldinger.isEmpty())
    }

    @Test
    fun `ugyldig subsumsjon telles på kanalen til kilden`() {
        valideringsfeil = listOf(Error.builder().message("mangler felt").build())
        val før = antallFeil("#flex", "syfosoknad")

        håndterer().håndter(lagRecord(lagSubsumsjon(kilde = "syfosoknad")))

        assertEquals(før + 1, antallFeil("#flex", "syfosoknad"))
    }

    @Test
    fun `gyldig subsumsjon telles ikke`() {
        val før = antallFeil("#flex", "flex-syketilfelle")

        håndterer().håndter(lagRecord(lagSubsumsjon(kilde = "flex-syketilfelle")))

        assertEquals(1, validerteMeldinger.size)
        assertEquals(før, antallFeil("#flex", "flex-syketilfelle"))
    }

    @Test
    fun `ugyldig subsumsjon fra sykmelding i dev telles på dev-kanalen`() {
        valideringsfeil = listOf(Error.builder().message("mangler felt").build())
        val før = antallFeil("#sykmelding-alerts-dev", "syfosmregler")

        håndterer(cluster = "dev-gcp").håndter(lagRecord(lagSubsumsjon(kilde = "syfosmregler")))

        assertEquals(før + 1, antallFeil("#sykmelding-alerts-dev", "syfosmregler"))
    }

    @Test
    fun `ugyldig subsumsjon med ukjent eller manglende kilde telles på standardkanalen`() {
        valideringsfeil = listOf(Error.builder().message("mangler felt").build())
        val førUkjent = antallFeil("#team-bømlo-alerts", "ukjent-app")
        val førManglende = antallFeil("#team-bømlo-alerts", "null")

        håndterer().håndter(lagRecord(lagSubsumsjon(kilde = "ukjent-app")))
        håndterer().håndter(lagRecord(lagSubsumsjon(kilde = null)))

        assertEquals(førUkjent + 1, antallFeil("#team-bømlo-alerts", "ukjent-app"))
        assertEquals(førManglende + 1, antallFeil("#team-bømlo-alerts", "null"))
    }

    @Test
    fun `ugyldig json kastes videre`() {
        assertFails { håndterer().håndter(lagRecord("ikke json")) }
    }

    private fun lagSubsumsjon(kilde: String? = "spleis") = """{"id": "1", "eventName": "subsumsjon"${kilde?.let { """, "kilde": "$it"""" } ?: ""}}"""

    private fun antallFeil(
        kanal: String,
        kilde: String,
    ) = CollectorRegistry.defaultRegistry.getSampleValue(
        "spydig_validation_errors_total",
        arrayOf("slack_channel", "failing_app"),
        arrayOf(kanal, kilde),
    ) ?: 0.0

    private fun lagRecord(value: String) = ConsumerRecord<String, String>("topic", 0, 0, null, value)
}
