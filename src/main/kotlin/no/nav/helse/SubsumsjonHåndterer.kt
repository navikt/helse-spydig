package no.nav.helse

import com.networknt.schema.Error
import io.prometheus.client.Counter
import org.apache.kafka.clients.consumer.ConsumerRecord
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper

private const val DEFAULT_CHANNEL = "#team-bømlo-alerts"

class SubsumsjonHåndterer(
    private val valider: (JsonNode) -> List<Error>?,
    private val cluster: String?,
) {
    private val objectMapper = jacksonObjectMapper()

    companion object {
        private val total_counter =
            Counter
                .build()
                .labelNames("slack_channel", "failing_app")
                .name("spydig_validation_errors_total")
                .help("Total errors.")
                .register()
    }

    // team sykmelding er eneste som skiller på alerts fra spydig i dev og prod
    private fun teamTilKanaler(sykmelding: String): Map<String, String> =
        mapOf(
            "spleis" to "#team-bømlo-alerts",
            "syfosmregler" to sykmelding,
            "syfosoknad" to "#flex",
            "flex-syketilfelle" to "#flex",
            "syfosmpapirregler" to sykmelding,
            "riskvurderer-sykdom" to "#helse-risk-alerts",
        )

    fun håndter(record: ConsumerRecord<String, String>) {
        val value = record.value()
        sikkerlogger.info("Leser melding med {}", value)
        val melding = objectMapper.readTree(value)
        if (melding.path("eventName").asString("") != "subsumsjon") {
            logger.info("melding id: {}, eventName: {} blir ikke validert", melding.path("id").asString(""), melding.path("eventName").asString(""))
            return
        }

        valider(melding)?.let {
            val kilde = melding.path("kilde").asString("null")
            val id = melding.get("id")
            logger.warn("fant feil i melding id: {}, kilde: {}, feil: {}", id, kilde, it)
            sikkerlogger.warn("fant feil: {}, melding: {}", it, value)

            if (kilde == "null") {
                total_counter.labels(DEFAULT_CHANNEL, kilde).inc()
                return
            }
            when (cluster) {
                "dev-gcp" -> {
                    val kanal = teamTilKanaler("#sykmelding-alerts-dev").getOrDefault(kilde, DEFAULT_CHANNEL)
                    total_counter.labels(kanal, kilde).inc()
                }

                else -> {
                    val kanal = teamTilKanaler("#sykmelding-alerts").getOrDefault(kilde, DEFAULT_CHANNEL)
                    total_counter.labels(kanal, kilde).inc()
                }
            }
        }
    }
}
