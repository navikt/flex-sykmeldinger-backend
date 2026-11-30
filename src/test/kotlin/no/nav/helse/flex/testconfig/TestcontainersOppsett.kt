package no.nav.helse.flex.testconfig

import no.nav.helse.flex.utils.logger
import org.testcontainers.containers.GenericContainer
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

// TODO: Bytt fra latest til en konkret versjon når det er tilgjengelig i dockerhub
private class ValkeyContainer : GenericContainer<ValkeyContainer>("bitnamisecure/valkey:latest")

private class PostgreSQLContainer18 : PostgreSQLContainer("postgres:18-alpine")

object TestcontainersOppsett {
    private val logger = logger()

    private val kafkaContainer =
        KafkaContainer(DockerImageName.parse("apache/kafka-native:4.4.0")).apply {
            start()
            System.setProperty("KAFKA_BROKERS", bootstrapServers)

            logger.info(
                "Started kafka testcontainer: bootstrapServers=${this.bootstrapServers}, " +
                    "image=${this.dockerImageName}, containerId=${this.containerId.take(12)}",
            )
        }

    private val postgresContainer =
        PostgreSQLContainer18().apply {
            withCommand("postgres", "-c", "wal_level=logical")
            start()

            logger.info(
                "Started Postgres testcontainer: jdbcUrl=${this.jdbcUrl}, " +
                    "image=${this.dockerImageName}, containerId=${this.containerId.take(12)}",
            )
        }

    private val valkeyContainer =
        ValkeyContainer().apply {
            withEnv("ALLOW_EMPTY_PASSWORD", "yes")
            withExposedPorts(6379)
            start()

            logger.info(
                "Started Velkey testcontainer: host=${this.host}, port=${this.firstMappedPort}, " +
                    "image=${this.dockerImageName}, containerId=${this.containerId.take(12)}",
            )
        }

    init {
        postgresContainer.run {
            System.setProperty("spring.datasource.url", "$jdbcUrl&reWriteBatchedInserts=true")
            System.setProperty("spring.datasource.username", username)
            System.setProperty("spring.datasource.password", password)
        }
        kafkaContainer.run {
            System.setProperty("KAFKA_BROKERS", bootstrapServers)
        }
        valkeyContainer.run {
            System.setProperty("VALKEY_HOST_FLEX_SYKMELDINGER_BACKEND_VALKEY", host)
            System.setProperty("VALKEY_PORT_FLEX_SYKMELDINGER_BACKEND_VALKEY", firstMappedPort.toString())
            System.setProperty("VALKEY_USERNAME_FLEX_SYKMELDINGER_BACKEND_VALKEY", "default")
            System.setProperty("VALKEY_PASSWORD_FLEX_SYKMELDINGER_BACKEND_VALKEY", "")
        }
    }

    fun initIfNotRunning() {
        // trigger init
    }
}
