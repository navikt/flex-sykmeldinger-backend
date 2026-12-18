package no.nav.helse.flex.testconfig.fakes

import no.nav.helse.flex.domain.AuditEntry
import no.nav.helse.flex.gateways.AuditLogProducer

class AuditLogProducerFake : AuditLogProducer {
    private val entries = mutableListOf<AuditEntry>()
    private var feilVedNesteKall: Exception? = null
    private var feilVedAlleKall: Exception? = null

    fun hentAuditEntries(): List<AuditEntry> = entries.toList()

    fun feilVedNesteAuditkall(feil: Exception = IllegalStateException("Auditlogging feilet")) {
        feilVedNesteKall = feil
    }

    fun feilVedAlleAuditkall(feil: Exception = IllegalStateException("Auditlogging feilet")) {
        feilVedAlleKall = feil
    }

    fun reset() {
        entries.clear()
        feilVedNesteKall = null
        feilVedAlleKall = null
    }

    override fun lagAuditLog(auditEntry: AuditEntry) {
        val feil = feilVedNesteKall ?: feilVedAlleKall
        feilVedNesteKall = null
        if (feil != null) {
            throw feil
        }
        entries.add(auditEntry)
    }
}
