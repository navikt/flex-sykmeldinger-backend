package no.nav.helse.flex.testconfig.fakes

import no.nav.helse.flex.outbox.OutboxDbRecord
import no.nav.helse.flex.outbox.OutboxDbRepository
import no.nav.helse.flex.testutils.AbstractCrudRepositoryFake
import no.nav.helse.flex.testutils.sekvensIdGenerator
import java.time.Instant

class OutboxDbRepositoryFake :
    AbstractCrudRepositoryFake<OutboxDbRecord, Long>(
        getEntityId = { it.id },
        setEntityId = { entity, id -> entity.copy(id = id) },
        lagId = sekvensIdGenerator(),
    ),
    OutboxDbRepository {
    // Uten låser gir dette samme svar som spørringen: eldste usendte rad per fnr, så lenge den ikke venter på nytt forsøk.
    override fun finnEldsteLedigeRadOgLas(): OutboxDbRecord? {
        val nå = Instant.now()
        val eldsteFørst = compareBy<OutboxDbRecord>({ it.opprettetTimestamp }, { it.id })
        return entities.values
            .filter { it.sendtTimestamp == null }
            .groupBy { it.fnr }
            .values
            .map { rader -> rader.minWith(eldsteFørst) }
            .filter { it.nesteForsokTimestamp?.isAfter(nå) != true }
            .minWithOrNull(eldsteFørst)
    }

    override fun slettSendteEldreEnn(
        grense: Instant,
        antall: Int,
    ): Int {
        val rader =
            entities.values
                .filter { it.sendtTimestamp?.isBefore(grense) == true }
                .sortedBy { it.sendtTimestamp }
                .take(antall)
        rader.forEach { delete(it) }
        return rader.size
    }
}
