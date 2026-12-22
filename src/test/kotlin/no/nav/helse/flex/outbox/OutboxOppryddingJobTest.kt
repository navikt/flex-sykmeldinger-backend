package no.nav.helse.flex.outbox

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import no.nav.helse.flex.testconfig.IntegrasjonTestOppsett
import no.nav.helse.flex.testdata.lagOutboxDbRecord
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.time.temporal.ChronoUnit.DAYS

class OutboxOppryddingJobTest : IntegrasjonTestOppsett() {
    @Autowired
    lateinit var outboxOppryddingJob: OutboxOppryddingJob

    private val nå = Instant.now()
    private val grense = nå.minus(30, DAYS)

    @AfterEach
    fun cleanUp() {
        slettDatabase()
    }

    @Test
    fun `Sletter sendte rader eldre enn grensen og beholder nyere og usendte rader`() {
        lagreRad(opprettet = nå.minus(41, DAYS), sendt = nå.minus(40, DAYS))
        val nySendt = lagreRad(opprettet = nå.minus(11, DAYS), sendt = nå.minus(10, DAYS))
        val gammelUsendt = lagreRad(opprettet = nå.minus(60, DAYS), sendt = null)

        outboxOppryddingJob.slettEnBatch(grense) shouldBe 1

        outboxDbRepository.findAll().map { it.id } shouldContainExactlyInAnyOrder listOf(nySendt.id, gammelUsendt.id)
    }

    @Test
    fun `Sletter bare én batch per kall og de eldste først`() {
        lagreRad(opprettet = nå.minus(51, DAYS), sendt = nå.minus(50, DAYS))
        lagreRad(opprettet = nå.minus(46, DAYS), sendt = nå.minus(45, DAYS))
        val nyest = lagreRad(opprettet = nå.minus(41, DAYS), sendt = nå.minus(40, DAYS))

        outboxOppryddingJob.slettEnBatch(grense, batchStørrelse = 2) shouldBe 2

        outboxDbRepository.findAll().map { it.id } shouldContainExactly listOf(nyest.id)
    }

    @Test
    fun `Jobben sletter sendte rader eldre enn en måned`() {
        lagreRad(opprettet = nå.minus(41, DAYS), sendt = nå.minus(40, DAYS))
        val nySendt = lagreRad(opprettet = nå.minus(11, DAYS), sendt = nå.minus(10, DAYS))

        outboxOppryddingJob.kjørJobb()

        outboxDbRepository.findAll().map { it.id } shouldContainExactly listOf(nySendt.id)
    }

    private fun lagreRad(
        opprettet: Instant,
        sendt: Instant?,
    ): OutboxDbRecord =
        outboxDbRepository.save(
            lagOutboxDbRecord(
                fnr = "fnr-opprydding",
                opprettetTimestamp = opprettet,
                sendtTimestamp = sendt,
            ),
        )
}
