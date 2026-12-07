package no.nav.helse.flex.api

import jakarta.servlet.http.HttpServletRequest
import no.nav.helse.flex.api.dto.FlexInternalSykmeldingDto
import no.nav.helse.flex.api.dto.KSGSykmeldingResponse
import no.nav.helse.flex.config.IdentService
import no.nav.helse.flex.config.Roles
import no.nav.helse.flex.config.TokenValideringService
import no.nav.helse.flex.config.getToken
import no.nav.helse.flex.domain.AuditEntry
import no.nav.helse.flex.domain.EventType
import no.nav.helse.flex.gateways.AuditLogProducer
import no.nav.helse.flex.sykmelding.SykmeldingKafkaMessage
import no.nav.helse.flex.sykmelding.SykmeldingLeser
import no.nav.helse.flex.sykmelding.tsm.NorskSykmeldingGrunnlag
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI
import java.time.Instant
import java.time.LocalDate

@RestController
class SykmeldingTexasController(
    private val sykmeldingDtoKonverterer: SykmeldingDtoKonverterer,
    private val sykmeldingLeser: SykmeldingLeser,
    private val tokenValideringService: TokenValideringService,
    private val identService: IdentService,
    private val auditLogProducer: AuditLogProducer,
    private val sykmeldingKafkaMessageKonverterer: SykmeldingKafkaMessageKonverterer,
    private val sykmeldingOptInService: SykmeldingOptInService,
    @param:Value($$"${ksg.lesetilgang.group.id}")
    private val ksgLesetilgangGruppe: String,
) {
    @PostMapping(value = ["/api/v1/sykmeldinger/kafka"])
    @ResponseBody
    fun hentSykmeldingerKafkaMessage(
        @RequestBody sykmeldingerKafkaMessageRequest: SykmeldingerKafkaMessageRequest,
        request: HttpServletRequest,
    ): ResponseEntity<SykmeldingKafkaMessageResponse> {
        request
            .getToken()
            .let {
                tokenValideringService.validerTokenOgRolle(
                    token = it,
                    identityProvider = "entra_id",
                    forventedeRoller = listOf(Roles.ROLE_SYKEPENGESOKNAD_BACKEND),
                )
            }

        val sykmeldinger =
            sykmeldingLeser.hentAlleSykmeldingerFraIderFom(
                sykmeldingIder = sykmeldingerKafkaMessageRequest.sykmeldingIder,
                fom = sykmeldingerKafkaMessageRequest.fom,
            )

        val sykmeldingDtoer =
            sykmeldinger.mapNotNull {
                sykmeldingKafkaMessageKonverterer.opprettTilsvarendeSykmeldingKafkaMessage(it)
            }
        return ResponseEntity.ok(SykmeldingKafkaMessageResponse(sykmeldingDtoer))
    }

    @PostMapping(value = ["/api/v1/flex/sykmeldinger"])
    @ResponseBody
    fun hentSykmeldingerForFlexInternal(
        @RequestBody fnrRequest: FnrRequest,
        request: HttpServletRequest,
    ): ResponseEntity<FlexInternalResponse> {
        val navIdent =
            tokenValideringService.validerGruppeOgHentNavIdent(
                token = request.getToken(),
                identityProvider = "entra_id",
            )

        val identer = identService.hentFolkeregisterIdenterMedHistorikkForFnr(fnrRequest.fnr)
        val sykmeldinger = sykmeldingLeser.hentAlleSykmeldinger(identer)
        val optInPerSykmelding = sykmeldingOptInService.hentOptInPerSykmelding(sykmeldinger.map { it.sykmeldingId })

        auditLogProducer.lagAuditLog(
            AuditEntry(
                appNavn = "flex-sykmeldinger-backend",
                utførtAv = navIdent,
                oppslagPå = fnrRequest.fnr,
                eventType = EventType.READ,
                forespørselTillatt = true,
                oppslagUtførtTid = Instant.now(),
                beskrivelse = "Henter alle sykmeldinger",
                requestUrl = URI.create(request.requestURL.toString()),
                requestMethod = "POST",
            ),
        )

        return ResponseEntity.ok(
            FlexInternalResponse(
                sykmeldinger.map {
                    FlexInternalSykmeldingDto.fra(
                        sykmeldingDto = sykmeldingDtoKonverterer.konverter(it),
                        hendelser = it.hendelser,
                        optIn = optInPerSykmelding[it.sykmeldingId].orEmpty(),
                    )
                },
            ),
        )
    }

    @GetMapping(value = ["/api/v1/flex/sykmeldinger/{sykmeldingId}"])
    @ResponseBody
    fun hentSykmeldingForFlexInternal(
        @PathVariable("sykmeldingId") sykmeldingId: String,
        request: HttpServletRequest,
    ): ResponseEntity<FlexInternalSykmeldingDto> {
        val navIdent =
            tokenValideringService.validerGruppeOgHentNavIdent(
                token = request.getToken(),
                identityProvider = "entra_id",
            )

        val sykmelding =
            sykmeldingLeser.hentSykmelding(sykmeldingId)
                ?: return ResponseEntity.notFound().build()

        auditLogProducer.lagAuditLog(
            AuditEntry(
                appNavn = "flex-sykmeldinger-backend",
                utførtAv = navIdent,
                oppslagPå = sykmelding.pasientFnr,
                eventType = EventType.READ,
                forespørselTillatt = true,
                oppslagUtførtTid = Instant.now(),
                beskrivelse = "Henter en sykmelding",
                requestUrl = URI.create(request.requestURL.toString()),
                requestMethod = "GET",
            ),
        )

        return ResponseEntity.ok(
            FlexInternalSykmeldingDto.fra(
                sykmeldingDto = sykmeldingDtoKonverterer.konverter(sykmelding),
                hendelser = sykmelding.hendelser,
                optIn = sykmeldingOptInService.hentOptIn(sykmelding.sykmeldingId),
            ),
        )
    }

    @PostMapping(value = ["/api/v1/ksg/sykmeldinger"])
    @ResponseBody
    fun hentSykmeldingerForKSG(
        @RequestBody fnrRequest: FnrRequest,
        request: HttpServletRequest,
    ): ResponseEntity<KSGSykmeldingerResponse> {
        val navIdent =
            tokenValideringService.validerGruppeOgHentNavIdent(
                token = request.getToken(),
                identityProvider = "entra_id",
                gruppe = ksgLesetilgangGruppe,
            )

        if (fnrRequest.fnr.length != 11 || !fnrRequest.fnr.all(Char::isDigit)) {
            throw FeilIdentException()
        }

        val identer = identService.hentFolkeregisterIdenterMedHistorikkForFnr(fnrRequest.fnr)
        val sykmeldinger = sykmeldingLeser.hentAlleSykmeldinger(identer)

        auditLogProducer.lagAuditLog(
            AuditEntry(
                appNavn = "flex-sykmeldinger-backend",
                utførtAv = navIdent,
                oppslagPå = fnrRequest.fnr,
                eventType = EventType.READ,
                forespørselTillatt = true,
                oppslagUtførtTid = Instant.now(),
                beskrivelse = "Henter sykmeldinger for KSG",
                requestUrl = URI.create(request.requestURL.toString()),
                requestMethod = "POST",
            ),
        )

        return ResponseEntity.ok(
            KSGSykmeldingerResponse(
                sykmeldinger.map {
                    KSGSykmeldingResponse.fra(
                        sykmeldingDto = sykmeldingDtoKonverterer.konverter(it),
                        sykmeldingId = it.sykmeldingId,
                        fnr = it.pasientFnr,
                        type = it.sykmeldingGrunnlag.type,
                        sykmelder = (it.sykmeldingGrunnlag as? NorskSykmeldingGrunnlag)?.sykmelder,
                    )
                },
            ),
        )
    }
}

data class SykmeldingKafkaMessageResponse(
    val sykmeldinger: List<SykmeldingKafkaMessage>,
)

data class SykmeldingerKafkaMessageRequest(
    val sykmeldingIder: List<String>,
    val fom: LocalDate? = null,
)

data class FnrRequest(
    val fnr: String,
)

data class FlexInternalResponse(
    val sykmeldinger: List<FlexInternalSykmeldingDto>,
)

data class KSGSykmeldingerResponse(
    val sykmeldinger: List<KSGSykmeldingResponse>,
)

class FeilIdentException :
    AbstractApiError(
        message = "Forventer ident med 11 siffer",
        httpStatus = HttpStatus.BAD_REQUEST,
        reason = "UGYLDIG_FNR",
        loglevel = LogLevel.WARN,
    )
