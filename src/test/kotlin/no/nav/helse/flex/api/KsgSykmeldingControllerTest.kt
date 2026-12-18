package no.nav.helse.flex.api

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.github.navikt.tbd_libs.populasjonstilgang.api.TilgangSomMangler
import com.github.navikt.tbd_libs.populasjonstilgang.api.TilgangskontrollResultat
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import no.nav.helse.flex.api.dto.KSGArbeidssituasjonDTO
import no.nav.helse.flex.api.dto.KSGDiagnoseSystemDTO
import no.nav.helse.flex.api.dto.KSGHelsepersonellKategoriDTO
import no.nav.helse.flex.api.dto.KSGMedisinskArsakTypeDTO
import no.nav.helse.flex.api.dto.KSGPeriodetypeDTO
import no.nav.helse.flex.api.dto.KSGRegelStatusDTO
import no.nav.helse.flex.api.dto.KSGSporsmalstypeDTO
import no.nav.helse.flex.api.dto.KSGStatusDTO
import no.nav.helse.flex.api.dto.KSGSykmeldingTypeDTO
import no.nav.helse.flex.gateways.pdl.FunctionalPdlError
import no.nav.helse.flex.gateways.pdl.PdlIdent
import no.nav.helse.flex.sykmelding.tsm.ArbeidsrelatertArsak
import no.nav.helse.flex.sykmelding.tsm.ArbeidsrelatertArsakType
import no.nav.helse.flex.sykmelding.tsm.PapirSykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.RuleType
import no.nav.helse.flex.sykmelding.tsm.SporsmalSvar
import no.nav.helse.flex.sykmelding.tsm.SvarRestriksjon
import no.nav.helse.flex.sykmelding.tsm.SykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.SykmeldingType
import no.nav.helse.flex.sykmelding.tsm.values.HelsepersonellKategori
import no.nav.helse.flex.sykmelding.tsm.values.PersonId
import no.nav.helse.flex.sykmelding.tsm.values.PersonIdType
import no.nav.helse.flex.sykmelding.tsm.values.Sykmelder
import no.nav.helse.flex.sykmeldinghendelse.HendelseStatus
import no.nav.helse.flex.testconfig.FakesTestOppsett
import no.nav.helse.flex.testconfig.fakes.PdlClientFake
import no.nav.helse.flex.testdata.lagAktivitetAvventende
import no.nav.helse.flex.testdata.lagAktivitetBehandlingsdager
import no.nav.helse.flex.testdata.lagAktivitetGradert
import no.nav.helse.flex.testdata.lagAktivitetIkkeMulig
import no.nav.helse.flex.testdata.lagAktivitetReisetilskudd
import no.nav.helse.flex.testdata.lagArbeidsgiver
import no.nav.helse.flex.testdata.lagArbeidstakerBrukerSvar
import no.nav.helse.flex.testdata.lagArbeidstakerTilleggsinfo
import no.nav.helse.flex.testdata.lagDigitalSykmeldingGrunnlag
import no.nav.helse.flex.testdata.lagIkkeDigitalMedisinskVurdering
import no.nav.helse.flex.testdata.lagPasient
import no.nav.helse.flex.testdata.lagSykmelding
import no.nav.helse.flex.testdata.lagSykmeldingGrunnlag
import no.nav.helse.flex.testdata.lagSykmeldingHendelse
import no.nav.helse.flex.testdata.lagUtenlandskSykmeldingGrunnlag
import no.nav.helse.flex.testdata.lagValidation
import no.nav.helse.flex.testdata.lagXMLSykmeldingGrunnlag
import no.nav.helse.flex.utils.objectMapper
import no.nav.helse.flex.utils.serialisertTilString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import tools.jackson.module.kotlin.readValue
import java.time.Instant

class KsgSykmeldingControllerTest : FakesTestOppsett() {
    private val url = "/api/v1/ksg/sykmeldinger"
    private val fnr = "01010112345"
    private val gyldigKsgToken = "gyldig-token-ksg-gruppe"

    @Autowired
    private lateinit var pdlClientFake: PdlClientFake

    @AfterEach
    fun ryddOpp() {
        slettDatabase()
        pdlClientFake.reset()
    }

    @Nested
    inner class AutentiseringOgAutorisasjon {
        @TestFactory
        fun `autentiserer og autoriserer KSG-token etter krav`(): List<DynamicTest> =
            listOf(
                Triple(gyldigKsgToken, 200, "godtar riktig KSG-token"),
                Triple("gyldig-token-flex-gruppe", 403, "avviser flex-token"),
                Triple("gyldig-token-ksg-gruppe-mangler-scp", 403, "avviser token uten scp-claim"),
                Triple("gyldig-token-ksg-gruppe-uten-scope", 403, "avviser token med kun defaultaccess"),
                Triple("gyldig-token-ksg-gruppe-delstreng-scope", 403, "avviser delstreng-match på scope"),
                Triple("gyldig-token-ksg-gruppe-feil-scope", 403, "avviser feil scope selv med KSG-gruppe"),
                Triple("gyldig-token-ksg-gruppe-app", 403, "avviser M2M KSG-token"),
                Triple("gyldig-token-uten-gruppe", 403, "avviser token uten gruppe"),
                Triple("gyldig-token-annen-gruppe", 403, "avviser token med annen gruppe"),
                Triple("gyldig-token-ksg-gruppe-uten-navident", 401, "avviser token uten NAVident"),
                Triple("ikke-gyldig-token", 401, "avviser ugyldig token"),
                Triple(null, 401, "avviser manglende token"),
            ).map { (token, forventetStatus, navn) ->
                DynamicTest.dynamicTest(navn) {
                    slettDatabase()
                    pdlClientFake.reset()
                    utførPost(token).response.status shouldBe forventetStatus
                }
            }

        @TestFactory
        fun `avviser ugyldig Authorization-header med 401`(): List<DynamicTest> =
            listOf(
                "uten Bearer-prefiks" to gyldigKsgToken,
                "tomt Bearer-token" to "Bearer   ",
                "Basic-header" to "Basic abc123",
            ).map { (navn, headerVerdi) ->
                DynamicTest.dynamicTest(navn) {
                    slettDatabase()
                    pdlClientFake.reset()
                    val respons =
                        mockMvc
                            .perform(
                                MockMvcRequestBuilders
                                    .post(url)
                                    .header("Authorization", headerVerdi)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(KsgSykmeldingRequest(fnr).serialisertTilString()),
                            ).andReturn()
                            .response

                    respons.status shouldBe 401
                    respons.getHeader("Cache-Control") shouldBe "no-store"
                    populasjonstilgangskontroll.accessToken shouldBe null
                    pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
                }
            }

        @Test
        fun `sender KSG-tokenet uendret og fnr til Tilgangsmaskinen`() {
            utførPost(gyldigKsgToken).response.status shouldBe 200

            populasjonstilgangskontroll.accessToken shouldBe gyldigKsgToken
            populasjonstilgangskontroll.fnr shouldBe fnr
        }
    }

    @Nested
    inner class TilgangskontrollOgAudit {
        @TestFactory
        fun `avviser sykmeldinger når Tilgangsmaskinen mangler tilgang`(): List<DynamicTest> =
            listOf(
                TilgangskontrollResultat.ManglerTilgang(TilgangSomMangler.Habilitet),
                TilgangskontrollResultat.IdentIkkeFunnet,
            ).map { resultat ->
                DynamicTest.dynamicTest(resultat.javaClass.simpleName) {
                    slettDatabase()
                    pdlClientFake.reset()
                    populasjonstilgangskontroll.settResultat(resultat)

                    val respons = utførPost(gyldigKsgToken).response

                    respons.status shouldBe 403
                    pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
                    auditLogProducer.hentAuditEntries().single().forespørselTillatt shouldBe false
                    respons.contentAsString.contains("sykmeldinger") shouldBe false
                }
            }

        @Test
        fun `fortsatt 403 når auditlogging av avslag feiler`() {
            populasjonstilgangskontroll.settResultat(
                TilgangskontrollResultat.ManglerTilgang(TilgangSomMangler.Habilitet),
            )
            auditLogProducer.feilVedNesteAuditkall()

            utførPost(gyldigKsgToken).response.status shouldBe 403

            pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
            auditLogProducer.hentAuditEntries().size shouldBe 0
        }

        @TestFactory
        fun `gir 503 når tilgangskontrollen feiler`(): List<DynamicTest> =
            listOf(
                "uventet resultat" to
                    {
                        populasjonstilgangskontroll.settResultat(
                            TilgangskontrollResultat.UventetFeil("Tilgangsmaskinen feilet"),
                        )
                    },
                "kastet exception" to
                    {
                        populasjonstilgangskontroll.settResultat { _, _ ->
                            throw IllegalStateException("Tilgangsmaskinen feilet")
                        }
                    },
            ).map { (navn, oppsett) ->
                DynamicTest.dynamicTest(navn) {
                    slettDatabase()
                    pdlClientFake.reset()
                    oppsett()

                    val respons = utførPost(gyldigKsgToken).response

                    respons.status shouldBe 503
                    pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
                    auditLogProducer.hentAuditEntries().size shouldBe 0
                }
            }

        @Test
        fun `kaller PDL én gang og returnerer sykmelding ved tillatelse`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            val resultat = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())

            pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 1
            resultat.sykmeldinger.single().sykmeldingId shouldBe "1"
        }

        @Test
        fun `gir 503 uten sykmeldinger når auditlogging ved tillatt oppslag feiler`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))
            auditLogProducer.feilVedNesteAuditkall()

            val respons = utførPost(gyldigKsgToken).response

            respons.status shouldBe 503
            respons.contentAsString.contains("sykmeldinger") shouldBe false
            pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
            auditLogProducer.hentAuditEntries().size shouldBe 0
        }

        @TestFactory
        fun `bruker no-store for KSG-responser`(): List<DynamicTest> =
            listOf(
                "200" to { slettDatabase() },
                "403" to {
                    slettDatabase()
                    populasjonstilgangskontroll.settResultat(
                        TilgangskontrollResultat.ManglerTilgang(TilgangSomMangler.Habilitet),
                    )
                },
                "503" to {
                    slettDatabase()
                    populasjonstilgangskontroll.settResultat(
                        TilgangskontrollResultat.UventetFeil("Tilgangsmaskinen feilet"),
                    )
                },
            ).map { (status, oppsett) ->
                DynamicTest.dynamicTest(status) {
                    pdlClientFake.reset()
                    oppsett()

                    val respons = utførPost(gyldigKsgToken).response

                    respons.status shouldBe status.toInt()
                    respons.getHeader("Cache-Control") shouldBe "no-store"
                }
            }

        @Test
        fun `setter no-store også ved ugyldig JSON før controlleren kalles`() {
            val respons =
                mockMvc
                    .perform(
                        MockMvcRequestBuilders
                            .post(url)
                            .authorizationHeader(gyldigKsgToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ugyldig-json"),
                    ).andReturn()
                    .response

            respons.status shouldBe 500
            respons.getHeader("Cache-Control") shouldBe "no-store"
            populasjonstilgangskontroll.accessToken shouldBe null
            pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
        }

        @Test
        fun `logger ikke fnr, token eller claims ved avslag og tekniske feil`() {
            val appLogger = LoggerFactory.getLogger("no.nav.helse.flex") as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            appLogger.addAppender(appender)
            try {
                populasjonstilgangskontroll.settResultat(
                    TilgangskontrollResultat.ManglerTilgang(TilgangSomMangler.FortroligAdresse),
                )
                utførPost(gyldigKsgToken).response.status shouldBe 403

                populasjonstilgangskontroll.settResultat { token, ident ->
                    throw IllegalStateException("Feil for $ident med token $token")
                }
                utførPost(gyldigKsgToken).response.status shouldBe 503

                populasjonstilgangskontroll.reset()
                pdlClientFake.setIdentMedHistorikk(FunctionalPdlError("PDL-feil for $fnr"), fnr)
                utførPost(gyldigKsgToken).response.status shouldBe 503

                val allLoggTekst =
                    appender.list.joinToString("\n") { event ->
                        listOfNotNull(event.formattedMessage, event.throwableProxy?.message).joinToString(" ")
                    }
                allLoggTekst shouldNotContain fnr
                allLoggTekst shouldNotContain gyldigKsgToken
                allLoggTekst shouldNotContain "A123456"
                allLoggTekst shouldNotContain "ksg-lesetilgang-gruppe"
            } finally {
                appLogger.detachAppender(appender)
                appender.stop()
            }
        }
    }

    @Nested
    inner class KsgKontrakt {
        @Test
        fun `returnerer feltene KSG trenger uten hendelseshistorikk`() {
            val grunnlag =
                lagXMLSykmeldingGrunnlag(
                    pasient = lagPasient(fnr = fnr),
                    aktiviteter =
                        listOf(
                            lagAktivitetIkkeMulig().copy(
                                arbeidsrelatertArsak =
                                    ArbeidsrelatertArsak(
                                        beskrivelse = "Manglende tilrettelegging",
                                        arsak = listOf(ArbeidsrelatertArsakType.MANGLENDE_TILRETTELEGGING),
                                    ),
                            ),
                            lagAktivitetGradert(),
                            lagAktivitetBehandlingsdager(),
                            lagAktivitetReisetilskudd(),
                            lagAktivitetAvventende(),
                        ),
                ).copy(
                    sykmelder =
                        Sykmelder(
                            ids =
                                listOf(
                                    PersonId(id = "00000000000", type = PersonIdType.FNR),
                                    PersonId(id = "1234567", type = PersonIdType.HPR),
                                ),
                            helsepersonellKategori = HelsepersonellKategori.LEGE,
                        ),
                )
            sykmeldingRepository.save(
                lagSykmelding(
                    sykmeldingGrunnlag = grunnlag,
                    hendelser =
                        listOf(
                            lagSykmeldingHendelse(
                                status = HendelseStatus.SENDT_TIL_NAV,
                                tilleggsinfo = lagArbeidstakerTilleggsinfo(lagArbeidsgiver(orgnummer = "111111111")),
                                brukerSvar = lagArbeidstakerBrukerSvar(),
                                hendelseOpprettet = Instant.parse("2026-01-01T00:00:00Z"),
                            ),
                            lagSykmeldingHendelse(
                                status = HendelseStatus.SENDT_TIL_ARBEIDSGIVER,
                                tilleggsinfo = lagArbeidstakerTilleggsinfo(lagArbeidsgiver(orgnummer = "999999999")),
                                brukerSvar = lagArbeidstakerBrukerSvar(),
                                hendelseOpprettet = Instant.parse("2026-01-02T00:00:00Z"),
                            ),
                        ),
                ),
            )

            val responsJson = hentKSGSykmeldinger()
            val respons = objectMapper.readValue<KSGSykmeldingerResponse>(responsJson).sykmeldinger.single()

            respons.sykmeldingId shouldBe "1"
            respons.type shouldBe KSGSykmeldingTypeDTO.XML
            respons.sykmelder?.hpr shouldBe "1234567"
            respons.sykmelder?.helsepersonellKategori shouldBe KSGHelsepersonellKategoriDTO.LEGE
            respons.tiltakArbeidsplassen shouldBe "Dette er et tiltak"
            respons.pasientskjermbareOpplysninger.tiltakNAV shouldBe "Behov for tilrettelegging"
            respons.pasientskjermbareOpplysninger.andreTiltak shouldBe "Redusert arbeidstid"
            val aktivitetIkkeMulig =
                respons.perioder.first { it.type == KSGPeriodetypeDTO.AKTIVITET_IKKE_MULIG }.aktivitetIkkeMulig
            aktivitetIkkeMulig?.medisinskArsak?.arsak shouldBe listOf(KSGMedisinskArsakTypeDTO.TILSTAND_HINDRER_AKTIVITET)
            aktivitetIkkeMulig?.arbeidsrelatertArsak?.beskrivelse shouldBe "Manglende tilrettelegging"
            respons.perioder
                .first { it.type == KSGPeriodetypeDTO.GRADERT }
                .gradert
                ?.grad shouldBe 1
            respons.perioder.first { it.type == KSGPeriodetypeDTO.BEHANDLINGSDAGER }.behandlingsdager shouldBe 1
            respons.perioder.first { it.type == KSGPeriodetypeDTO.REISETILSKUDD }.reisetilskudd shouldBe true
            respons.perioder.first { it.type == KSGPeriodetypeDTO.AVVENTENDE }.innspillTilArbeidsgiver shouldBe "Ingen"
            respons.pasientskjermbareOpplysninger.medisinskVurdering
                .hovedDiagnose
                ?.kode shouldBe "R51"
            respons.pasientskjermbareOpplysninger.medisinskVurdering
                .hovedDiagnose
                ?.system shouldBe KSGDiagnoseSystemDTO.ICPC2
            respons.pasientskjermbareOpplysninger.medisinskVurdering
                .biDiagnoser
                .size shouldBe 1
            respons.signaturDato shouldBe grunnlag.metadata.genDate
            respons.mottattTidspunkt shouldBe grunnlag.metadata.mottattDato
            respons.status shouldBe KSGStatusDTO.SENDT_TIL_ARBEIDSGIVER
            respons.validering.status shouldBe KSGRegelStatusDTO.OK
            respons.arbeidsgiverOrgnummer shouldBe "999999999"
            respons.arbeidssituasjon shouldBe KSGArbeidssituasjonDTO.ARBEIDSTAKER
            respons.pasientskjermbareOpplysninger.utdypendeSporsmal.isNotEmpty() shouldBe true
            respons.pasientskjermbareOpplysninger.skjermetForPasient shouldBe false
            val sykmeldingJson = objectMapper.readTree(responsJson).at("/sykmeldinger/0")
            sykmeldingJson.at("/type").asString() shouldBe "XML"
            sykmeldingJson.at("/sykmelder/helsepersonellKategori").asString() shouldBe "LEGE"
            sykmeldingJson.at("/status").asString() shouldBe "SENDT_TIL_ARBEIDSGIVER"
            sykmeldingJson.at("/validering/status").asString() shouldBe "OK"
            sykmeldingJson.at("/arbeidssituasjon").asString() shouldBe "ARBEIDSTAKER"
            sykmeldingJson.at("/perioder/0/type").asString() shouldBe "AKTIVITET_IKKE_MULIG"
            sykmeldingJson.at("/perioder/0/aktivitetIkkeMulig/medisinskArsak/arsak/0").asString() shouldBe "TILSTAND_HINDRER_AKTIVITET"
            sykmeldingJson.at("/perioder/0/aktivitetIkkeMulig/arbeidsrelatertArsak/arsak/0").asString() shouldBe
                "MANGLENDE_TILRETTELEGGING"
            sykmeldingJson.at("/pasientskjermbareOpplysninger/medisinskVurdering/hovedDiagnose/kode").asString() shouldBe "R51"
            sykmeldingJson.at("/pasientskjermbareOpplysninger/medisinskVurdering/hovedDiagnose/system").asString() shouldBe "ICPC2"
            sykmeldingJson.has("fnr") shouldBe false
            sykmeldingJson.has("hendelser") shouldBe false
            sykmeldingJson.has("sykmelding") shouldBe false
        }

        @Test
        fun `serialiserer bare kontraktsfeltene på KSG-rotnivå`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            val sykmeldingJson = objectMapper.readTree(hentKSGSykmeldinger()).at("/sykmeldinger/0")

            sykmeldingJson.propertyNames().toSet() shouldBe
                setOf(
                    "sykmeldingId",
                    "type",
                    "tiltakArbeidsplassen",
                    "perioder",
                    "sykmelder",
                    "pasientskjermbareOpplysninger",
                    "signaturDato",
                    "mottattTidspunkt",
                    "status",
                    "validering",
                    "arbeidsgiverOrgnummer",
                    "arbeidssituasjon",
                )
            sykmeldingJson.at("/pasientskjermbareOpplysninger").propertyNames().toSet() shouldBe
                setOf(
                    "skjermetForPasient",
                    "medisinskVurdering",
                    "utdypendeSporsmal",
                    "tiltakNAV",
                    "andreTiltak",
                )
            sykmeldingJson.has("fnr") shouldBe false
            sykmeldingJson.has("hendelser") shouldBe false
            sykmeldingJson.has("sykmelding") shouldBe false
        }

        @Test
        fun `inkluderer pasientskjermede opplysninger og flagger dem i pasientskjermbareOpplysninger`() {
            val grunnlag =
                lagXMLSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr)).copy(
                    medisinskVurdering = lagIkkeDigitalMedisinskVurdering().copy(skjermetForPasient = true),
                )
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = grunnlag))

            val skjermbare =
                objectMapper
                    .readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())
                    .sykmeldinger
                    .single()
                    .pasientskjermbareOpplysninger

            skjermbare.skjermetForPasient shouldBe true
            skjermbare.medisinskVurdering.hovedDiagnose?.kode shouldBe "R51"
            skjermbare.utdypendeSporsmal.isNotEmpty() shouldBe true
            skjermbare.tiltakNAV shouldBe "Behov for tilrettelegging"
            skjermbare.andreTiltak shouldBe "Redusert arbeidstid"
        }

        @Test
        fun `fjerner svar som er skjermet for Nav`() {
            val grunnlag =
                lagXMLSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr)).copy(
                    utdypendeOpplysninger =
                        mapOf(
                            "blandetGruppe" to
                                mapOf(
                                    "skjermetSvar" to
                                        SporsmalSvar(
                                            sporsmal = "Skjermet spørsmål",
                                            svar = "Skjermet svar",
                                            restriksjoner = listOf(SvarRestriksjon.SKJERMET_FOR_NAV),
                                        ),
                                    "synligSvar" to
                                        SporsmalSvar(
                                            sporsmal = "Synlig spørsmål",
                                            svar = "Synlig svar",
                                            restriksjoner = emptyList(),
                                        ),
                                ),
                            "skjermetGruppe" to
                                mapOf(
                                    "skjermetSvar" to
                                        SporsmalSvar(
                                            sporsmal = "Skjermet spørsmål",
                                            svar = "Skjermet svar",
                                            restriksjoner = listOf(SvarRestriksjon.SKJERMET_FOR_NAV),
                                        ),
                                ),
                        ),
                )
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = grunnlag))

            val utdypendeSporsmal =
                objectMapper
                    .readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())
                    .sykmeldinger
                    .single()
                    .pasientskjermbareOpplysninger
                    .utdypendeSporsmal

            utdypendeSporsmal.size shouldBe 1
            utdypendeSporsmal.single().svar shouldBe "Synlig svar"
            utdypendeSporsmal.single().type shouldBe null
        }

        @Test
        fun `returnerer alle sykmeldinger for personen og historiske identer`() {
            val gammelIdent = "02020212345"
            pdlClientFake.setIdentMedHistorikk(
                listOf(
                    PdlIdent(gruppe = "FOLKEREGISTERIDENT", ident = fnr),
                    PdlIdent(gruppe = "FOLKEREGISTERIDENT", ident = gammelIdent),
                ),
                fnr,
            )
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "1", pasient = lagPasient(fnr = fnr))))
            sykmeldingRepository.save(
                lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "2", pasient = lagPasient(fnr = gammelIdent))),
            )
            sykmeldingRepository.save(
                lagSykmelding(
                    sykmeldingGrunnlag =
                        lagSykmeldingGrunnlag(
                            id = "3",
                            pasient = lagPasient(fnr = "03030312345"),
                        ),
                ),
            )

            val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())

            respons.sykmeldinger.map { it.sykmeldingId }.toSet() shouldBe setOf("1", "2")
        }

        @Test
        fun `bruker ikke verdier fra eldre hendelser`() {
            sykmeldingRepository.save(
                lagSykmelding(
                    hendelser =
                        listOf(
                            lagSykmeldingHendelse(
                                status = HendelseStatus.SENDT_TIL_ARBEIDSGIVER,
                                tilleggsinfo = lagArbeidstakerTilleggsinfo(lagArbeidsgiver(orgnummer = "111111111")),
                                brukerSvar = lagArbeidstakerBrukerSvar(),
                                hendelseOpprettet = Instant.parse("2026-01-01T00:00:00Z"),
                            ),
                            lagSykmeldingHendelse(
                                status = HendelseStatus.APEN,
                                hendelseOpprettet = Instant.parse("2026-01-02T00:00:00Z"),
                            ),
                        ),
                ),
            )

            val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger()).sykmeldinger.single()

            respons.status shouldBe KSGStatusDTO.APEN
            respons.arbeidsgiverOrgnummer shouldBe null
            respons.arbeidssituasjon shouldBe null
        }

        @TestFactory
        fun `skiller alle hendelsesstatuser direkte i statusfeltet`(): List<DynamicTest> =
            HendelseStatus.entries.map { hendelseStatus ->
                DynamicTest.dynamicTest("returnerer ${hendelseStatus.name}") {
                    slettDatabase()
                    pdlClientFake.reset()
                    sykmeldingRepository.save(
                        lagSykmelding(
                            sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr)),
                            hendelser = listOf(lagSykmeldingHendelse(status = hendelseStatus)),
                        ),
                    )

                    val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger()).sykmeldinger.single()

                    respons.status.name shouldBe hendelseStatus.name
                }
            }

        @TestFactory
        fun `returnerer valideringsstatus og regler for OK, PENDING og INVALID`(): List<DynamicTest> =
            RuleType.entries.map { ruleType ->
                DynamicTest.dynamicTest("returnerer ${ruleType.name}") {
                    slettDatabase()
                    pdlClientFake.reset()
                    val validation = lagValidation(ruleType)
                    sykmeldingRepository.save(
                        lagSykmelding(
                            sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr)),
                            validation = validation,
                        ),
                    )

                    val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger()).sykmeldinger.single()

                    respons.validering.status.name shouldBe ruleType.name
                    respons.validering.tidspunkt shouldBe validation.timestamp
                    respons.validering.regler.size shouldBe validation.rules.size
                    respons.validering.regler.zip(validation.rules).forEach { (dtoRegel, domeneRegel) ->
                        dtoRegel.type.name shouldBe domeneRegel.type.name
                        dtoRegel.navn shouldBe domeneRegel.name
                        dtoRegel.valideringstype.name shouldBe domeneRegel.validationType.name
                        dtoRegel.tidspunkt shouldBe domeneRegel.timestamp
                        (dtoRegel.begrunnelse != null) shouldBe (domeneRegel.type != RuleType.OK)
                    }
                }
            }

        @TestFactory
        fun `støtter alle sykmeldingsgrunnlag`(): List<DynamicTest> {
            val xml = lagXMLSykmeldingGrunnlag(id = "xml")
            val papir =
                PapirSykmeldingGrunnlag(
                    id = "papir",
                    metadata = xml.metadata,
                    pasient = xml.pasient,
                    medisinskVurdering = xml.medisinskVurdering,
                    aktivitet = xml.aktivitet,
                    behandler = xml.behandler,
                    arbeidsgiver = xml.arbeidsgiver,
                    sykmelder = xml.sykmelder,
                    prognose = xml.prognose,
                    tiltak = xml.tiltak,
                    bistandNav = xml.bistandNav,
                    tilbakedatering = xml.tilbakedatering,
                    utdypendeOpplysninger = xml.utdypendeOpplysninger,
                )
            val grunnlag: List<SykmeldingGrunnlag> =
                listOf(
                    xml,
                    papir,
                    lagDigitalSykmeldingGrunnlag(id = "digital"),
                    lagUtenlandskSykmeldingGrunnlag(id = "utenlandsk"),
                )

            return grunnlag.map { sykmeldingGrunnlag ->
                DynamicTest.dynamicTest("støtter ${sykmeldingGrunnlag.type}") {
                    sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = sykmeldingGrunnlag))
                    val respons =
                        objectMapper
                            .readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())
                            .sykmeldinger
                            .single { it.sykmeldingId == sykmeldingGrunnlag.id }
                    respons.type.name shouldBe sykmeldingGrunnlag.type.name
                    if (sykmeldingGrunnlag.type == SykmeldingType.UTENLANDSK) {
                        respons.sykmelder shouldBe null
                        respons.tiltakArbeidsplassen shouldBe null
                        respons.pasientskjermbareOpplysninger.tiltakNAV shouldBe null
                        respons.pasientskjermbareOpplysninger.andreTiltak shouldBe null
                        respons.pasientskjermbareOpplysninger.utdypendeSporsmal.isEmpty() shouldBe true
                    } else {
                        (respons.sykmelder == null) shouldBe false
                    }
                    if (sykmeldingGrunnlag.type == SykmeldingType.DIGITAL) {
                        respons.pasientskjermbareOpplysninger.utdypendeSporsmal
                            .map { it.type }
                            .contains(KSGSporsmalstypeDTO.MEDISINSK_OPPSUMMERING) shouldBe true
                    }
                    respons.perioder.isNotEmpty() shouldBe true
                    respons.pasientskjermbareOpplysninger.medisinskVurdering
                        .hovedDiagnose
                        ?.kode shouldBe "R51"
                }
            }
        }

        @Test
        fun `returnerer tom liste når personen ikke har sykmeldinger`() {
            val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger("02020212345"))

            respons.sykmeldinger.isEmpty() shouldBe true
        }

        @TestFactory
        fun `returnerer 400 når ident er ugyldig`(): List<DynamicTest> =
            listOf(
                "ikke siffer" to "ikke-funnet",
                "for kort" to "0101011234",
                "for lang (aktørId)" to "1234567890123",
                "ikke-ASCII-siffer" to "٠١٠١٠١١٢٣٤٥",
            ).map { (navn, ugyldigIdent) ->
                DynamicTest.dynamicTest(navn) {
                    slettDatabase()
                    pdlClientFake.reset()

                    val respons = utførPost(gyldigKsgToken, ugyldigIdent).response

                    respons.status shouldBe 400
                    objectMapper.readTree(respons.contentAsString)["reason"].asString() shouldBe "UGYLDIG_IDENT"
                    auditLogProducer.hentAuditEntries().size shouldBe 0
                }
            }

        @TestFactory
        fun `godtar d-nummer og NPID som 11-sifret ident`(): List<DynamicTest> =
            listOf(
                "d-nummer" to "41010112345",
                "NPID" to "01210112345",
            ).map { (navn, ident) ->
                DynamicTest.dynamicTest(navn) {
                    slettDatabase()
                    pdlClientFake.reset()

                    utførPost(gyldigKsgToken, ident).response.status shouldBe 200
                    populasjonstilgangskontroll.fnr shouldBe ident
                }
            }

        @Test
        fun `produserer audit-logg med riktig navident og fnr`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            hentKSGSykmeldinger()

            val entries = auditLogProducer.hentAuditEntries()
            entries.size shouldBe 1
            entries.first().utførtAv shouldBe "A123456"
            entries.first().oppslagPå shouldBe fnr
        }
    }

    private fun hentKSGSykmeldinger(requestFnr: String = fnr): String {
        val resultat = utførPost(gyldigKsgToken, requestFnr)
        resultat.response.status shouldBe 200
        return resultat.response.contentAsString
    }

    private fun utførPost(
        token: String?,
        requestIdent: String = fnr,
    ): MvcResult =
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post(url)
                    .authorizationHeader(token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(KsgSykmeldingRequest(requestIdent).serialisertTilString()),
            ).andReturn()
}

private fun MockHttpServletRequestBuilder.authorizationHeader(token: String?): MockHttpServletRequestBuilder =
    if (token == null) this else this.header("Authorization", "Bearer $token")
