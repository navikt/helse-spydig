package no.nav.helse

class Config(
    val topic: String,
    val consumerGroup: String,
    val cluster: String?,
) {
    companion object {
        fun fromEnv(): Config {
            val appName = System.getenv("NAIS_APP_NAME")
            return Config(
                System.getenv("SUBSUMSJON_TOPIC"),
                System.getenv("SUBSUMSJON_CONSUMER_GROUP") ?: "consumer-$appName-v2",
                System.getenv("NAIS_CLUSTER_NAME"),
            )
        }
    }
}
