package no.nav.helse

import com.github.navikt.tbd_libs.kafka.AivenConfig
import com.github.navikt.tbd_libs.kafka.ConsumerProducerFactory
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.apache.kafka.clients.consumer.ConsumerConfig
import java.util.*

class ConsumerRunner(
    config: Config,
    builder: () -> EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>,
) {
    private val validator = JsonSchemaValidator()
    private val recordConsumer =
        ConsumerProducerFactory(AivenConfig.default).createRecordConsumer(
            groupId = config.consumerGroup,
            topics = listOf(config.topic),
            properties = Properties().apply { this[ConsumerConfig.AUTO_OFFSET_RESET_CONFIG] = "earliest" },
            håndterer = SubsumsjonHåndterer(validator::errors, config.cluster)::håndter,
        )
    private val ktor = builder()

    fun startBlocking() {
        runBlocking { start() }
    }

    suspend fun start() {
        val ktorServer = ktor.start(false)
        try {
            coroutineScope {
                val consumerJob = launch { recordConsumer.run() }
                Runtime.getRuntime().addShutdownHook(
                    Thread {
                        recordConsumer.stop()
                        runBlocking { consumerJob.join() }
                    },
                )
            }
        } catch (err: Exception) {
            logger.error("alvorlig feil: ${err.message}", err)
            sikkerlogger.error("alvorlig feil: ${err.message}", err)
        } finally {
            val gracePeriod = 5000L
            val forcefulShutdownTimeout = 30000L
            logger.info("shutting down ktor, waiting $gracePeriod ms for workers to exit. Forcing shutdown after $forcefulShutdownTimeout ms")
            ktorServer.stop(gracePeriod, forcefulShutdownTimeout)
            logger.info("ktor shutdown complete: end of life. goodbye.")
        }
    }
}
