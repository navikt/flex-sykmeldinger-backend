package no.nav.helse.flex.api

import com.github.navikt.tbd_libs.populasjonstilgang.api.PopulasjonstilgangskontrollProvider
import com.github.navikt.tbd_libs.populasjonstilgang.api.TilgangskontrollResultat
import jakarta.servlet.http.HttpServletRequest
import no.nav.helse.flex.api.dto.KSGSykmeldingDTO
import no.nav.helse.flex.config.*
import no.nav.helse.flex.domain.AuditEntry
import no.nav.helse.flex.domain.EventType
import no.nav.helse.flex.gateways.AuditLogProducer
import no.nav.helse.flex.sykmelding.SykmeldingLeser
import no.nav.helse.flex.sykmelding.tsm.NorskSykmeldingGrunnlag
import no.nav.helse.flex.utils.logger
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.time.Instant

@RestController
class KsgSykmeldingController(
    private val sykmeldingDtoKonverterer: SykmeldingDtoKonverterer,
    private val sykmeldingLeser: SykmeldingLeser,
    private val tokenValideringService: TokenValideringService,
    private val identService: IdentService,
    private val auditLogProducer: AuditLogProducer,
    private val tilgangskontroll: PopulasjonstilgangskontrollProvider,
    @param:Value($$"${ksg.lesetilgang.group.id}")
    private val ksgLesetilgangGruppe: String,
    @param:Value($$"${ksg.enabled:false}")
    private val ksgAktivert: Boolean,
) {
    private val log = logger()

    @PostMapping(value = ["/api/v1/ksg/sykmeldinger"])
    @ResponseBody
    fun hentSykmeldingerForKSG(
        @RequestBody ksgRequest: KsgSykmeldingRequest,
        request: HttpServletRequest,
    ): ResponseEntity<KSGSykmeldingerResponse> {
        if (!ksgAktivert) {
            throw TjenesteUtilgjengeligException("KSG-endepunktet er ikke tilgjengelig")
        }

        val saksbehandler =
            tokenValideringService.validerTilgangForAnsatt(
                token = request.getToken(),
                identityProvider = "entra_id",
                forventetScope = Scopes.SCOPE_KSG_SYKMELDINGER,
                gruppe = ksgLesetilgangGruppe,
            )

        if (ksgRequest.ident.length != 11 || !ksgRequest.ident.all { it in '0'..'9' }) {
            throw FeilIdentException()
        }

        kontrollerTilgang(saksbehandler, ksgRequest.ident, request)

        try {
            lagAuditLogg(saksbehandler.navIdent, ksgRequest.ident, request, true)
        } catch (ex: Exception) {
            log.error("Kunne ikke auditlogge tillatt KSG-oppslag (${ex.javaClass.simpleName})")
            throw TjenesteUtilgjengeligException("Kunne ikke auditlogge tillatt KSG-oppslag")
        }

        val identer = hentIdenter(ksgRequest.ident)
        val sykmeldinger = sykmeldingLeser.hentAlleSykmeldinger(identer)
        val respons =
            KSGSykmeldingerResponse(
                sykmeldinger.map {
                    KSGSykmeldingDTO.fra(
                        sykmeldingDto = sykmeldingDtoKonverterer.konverter(it),
                        sykmeldingId = it.sykmeldingId,
                        type = it.sykmeldingGrunnlag.type,
                        sykmelder = (it.sykmeldingGrunnlag as? NorskSykmeldingGrunnlag)?.sykmelder,
                        signaturDato = it.sykmeldingGrunnlag.metadata.genDate,
                        status = it.sisteHendelse().status,
                        validation = it.validation,
                    )
                },
            )

        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(respons)
    }

    private fun hentIdenter(fnr: String) =
        try {
            identService.hentFolkeregisterIdenterMedHistorikkForFnr(fnr)
        } catch (ex: Exception) {
            log.error("Oppslag mot PDL feilet under KSG-forespørsel (${ex.javaClass.simpleName})")
            throw TjenesteUtilgjengeligException("Oppslag mot PDL feilet")
        }

    private fun kontrollerTilgang(
        saksbehandler: ValidertAnsatt,
        fnr: String,
        request: HttpServletRequest,
    ) {
        val resultat =
            try {
                tilgangskontroll.kontrollerKjerneTilgang(saksbehandler.token, fnr)
            } catch (ex: Exception) {
                log.error("Kall til Tilgangsmaskinen feilet (${ex.javaClass.simpleName})")
                throw TjenesteUtilgjengeligException("Kall til Tilgangsmaskinen feilet")
            }

        when (resultat) {
            TilgangskontrollResultat.Ok -> return
            is TilgangskontrollResultat.ManglerTilgang,
            TilgangskontrollResultat.IdentIkkeFunnet,
            -> avvisTilgang(saksbehandler.navIdent, fnr, request)
            is TilgangskontrollResultat.UventetFeil -> {
                log.error("Tilgangsmaskinen returnerte uventet feil")
                throw TjenesteUtilgjengeligException("Tilgangsmaskinen returnerte uventet feil")
            }
        }
    }

    private fun avvisTilgang(
        navIdent: String,
        fnr: String,
        request: HttpServletRequest,
    ): Nothing {
        try {
            lagAuditLogg(navIdent, fnr, request, false)
        } catch (ex: Exception) {
            log.error("Kunne ikke auditlogge avvist KSG-oppslag (${ex.javaClass.simpleName})")
        }
        throw IngenTilgang("Saksbehandler mangler tilgang til person")
    }

    private fun lagAuditLogg(
        navIdent: String,
        fnr: String,
        request: HttpServletRequest,
        tillatt: Boolean,
    ) {
        auditLogProducer.lagAuditLog(
            AuditEntry(
                appNavn = "flex-sykmeldinger-backend",
                utførtAv = navIdent,
                oppslagPå = fnr,
                eventType = EventType.READ,
                forespørselTillatt = tillatt,
                oppslagUtførtTid = Instant.now(),
                beskrivelse = "Henter sykmeldinger for KSG",
                requestUrl = URI.create(request.requestURL.toString()),
                requestMethod = "POST",
            ),
        )
    }
}

data class KsgSykmeldingRequest(
    val ident: String,
)

data class KSGSykmeldingerResponse(
    val sykmeldinger: List<KSGSykmeldingDTO>,
)

class FeilIdentException :
    AbstractApiError(
        message = "Forventer ident med 11 siffer",
        httpStatus = HttpStatus.BAD_REQUEST,
        reason = "UGYLDIG_IDENT",
        loglevel = LogLevel.WARN,
    )

class TjenesteUtilgjengeligException(
    message: String,
) : AbstractApiError(
        message = message,
        httpStatus = HttpStatus.SERVICE_UNAVAILABLE,
        reason = "TJENESTE_UTILGJENGELIG",
        loglevel = LogLevel.OFF,
    )
