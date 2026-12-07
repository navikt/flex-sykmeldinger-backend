package no.nav.helse.flex.api

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import no.nav.helse.flex.api.dto.ArbeidssituasjonDTO
import no.nav.helse.flex.api.dto.FlexInternalSykmeldingDto
import no.nav.helse.flex.api.dto.KSGHelsepersonellKategoriDTO
import no.nav.helse.flex.api.dto.KSGSykmeldingTypeDTO
import no.nav.helse.flex.api.dto.MedisinskArsakTypeDTO
import no.nav.helse.flex.api.dto.MerknadtypeDTO
import no.nav.helse.flex.api.dto.PeriodetypeDTO
import no.nav.helse.flex.api.dto.RegelStatusDTO
import no.nav.helse.flex.gateways.pdl.PdlIdent
import no.nav.helse.flex.optin.OptInDbRecord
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
import no.nav.helse.flex.testconfig.fakes.EnvironmentTogglesFake
import no.nav.helse.flex.testconfig.fakes.PdlClientFake
import no.nav.helse.flex.testdata.*
import no.nav.helse.flex.utils.objectMapper
import no.nav.helse.flex.utils.serialisertTilString
import org.junit.jupiter.api.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.result.MockMvcResultMatchers
import tools.jackson.module.kotlin.readValue
import java.time.Instant

class SykmeldingTexasControllerTest : FakesTestOppsett() {
    @Autowired
    private lateinit var environmentToggles: EnvironmentTogglesFake

    @Autowired
    private lateinit var pdlClientFake: PdlClientFake

    @BeforeAll
    fun setup() {
        environmentToggles.setEnvironment("prod")
    }

    @AfterEach
    fun ryddOpp() {
        slettDatabase()
        pdlClientFake.reset()
    }

    @Nested
    inner class HentSykmeldingerKafka {
        val url = "/api/v1/sykmeldinger/kafka"

        @TestFactory
        fun tilgangskontroll(): List<DynamicTest?> {
            val sykmelding = sykmeldingRepository.save(lagSykmelding())
            return listOf(
                Triple("gyldig-token-role-sykepengesoknad-backend", HttpStatus.OK, "godtar riktig rolle"),
                Triple("gyldig-token-uten-rolle", HttpStatus.FORBIDDEN, "avviser token uten rolle"),
                Triple("gyldig-token-annen-rolle", HttpStatus.FORBIDDEN, "avviser token med annen rolle"),
                Triple("ikke-gyldig-token", HttpStatus.UNAUTHORIZED, "avviser ugyldig token"),
                Triple(null, HttpStatus.UNAUTHORIZED, "avviser manglende token"),
            ).map { (token, expectedStatus, name) ->
                DynamicTest.dynamicTest(name) {
                    sjekkStatus(
                        url = url,
                        token = token,
                        expectedStatus = expectedStatus,
                        content = SykmeldingerKafkaMessageRequest(listOf(sykmelding.sykmeldingId)),
                    )
                }
            }
        }

        @Test
        fun `burde returnere sykmelding i kafka format med siste pending merknad`() {
            val sykmelding = sykmeldingRepository.save(lagSykmelding(validation = lagValidation(RuleType.PENDING)))
            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content = SykmeldingerKafkaMessageRequest(listOf(sykmelding.sykmeldingId)),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .run {
                    this.sykmelding.id shouldBe "1"
                    this.sykmelding.merknader!!.size shouldBe 1
                    this.sykmelding.merknader
                        .first()
                        .type shouldBe MerknadtypeDTO.UNDER_BEHANDLING
                }
        }

        @Test
        fun `burde returnere sykmelding i kafka format med siste merknad ved avvist validering`() {
            val sykmelding = sykmeldingRepository.save(lagSykmelding(validation = lagValidation(RuleType.INVALID)))
            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content = SykmeldingerKafkaMessageRequest(listOf(sykmelding.sykmeldingId)),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .run {
                    this.sykmelding.id shouldBe "1"
                    this.sykmelding.behandlingsutfall.status shouldBe RegelStatusDTO.INVALID
                    this.sykmelding.merknader!!.size shouldBe 1
                    this.sykmelding.merknader
                        .first()
                        .type shouldBe MerknadtypeDTO.TILBAKEDATERING_KREVER_FLERE_OPPLYSNINGER
                }
        }

        @Test
        fun `burde returnere sykmelding i kafka format uten merknader med ok validering`() {
            val sykmelding = sykmeldingRepository.save(lagSykmelding())
            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content = SykmeldingerKafkaMessageRequest(listOf(sykmelding.sykmeldingId)),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .run {
                    this.sykmelding.id shouldBe "1"
                    this.sykmelding.merknader shouldBe null
                }
        }

        @Test
        fun `burde returnere sykmelding i kafka format etter oppgitt dato`() {
            val sykmelding = sykmeldingRepository.save(lagSykmelding())
            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content = SykmeldingerKafkaMessageRequest(listOf(sykmelding.sykmeldingId), sykmelding.tom),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .sykmelding.id shouldBe "1"
        }

        @Test
        fun `burde ikke returnere sykmelding i kafka format før oppgitt dato`() {
            val sykmelding = sykmeldingRepository.save(lagSykmelding())
            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content =
                        SykmeldingerKafkaMessageRequest(
                            listOf(sykmelding.sykmeldingId),
                            sykmelding.tom.plusDays(1),
                        ),
                )

            respons.sykmeldinger shouldBe emptyList()
        }

        @Test
        fun `burde hoppe over sykmelding med utdatert brukersvar format`() {
            val utdatertSykmelding =
                sykmeldingRepository.save(
                    lagSykmelding(
                        hendelser =
                            listOf(
                                lagSykmeldingHendelse(
                                    status = HendelseStatus.SENDT_TIL_ARBEIDSGIVER,
                                    brukerSvar = lagUtdatertFormatBrukerSvar(),
                                ),
                            ),
                    ),
                )
            val gyldigSykmelding =
                sykmeldingRepository.save(
                    lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "2")),
                )

            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content =
                        SykmeldingerKafkaMessageRequest(
                            listOf(utdatertSykmelding.sykmeldingId, gyldigSykmelding.sykmeldingId),
                        ),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .sykmelding.id shouldBe gyldigSykmelding.sykmeldingId
        }

        @Test
        fun `burde hoppe over sykmelding med utdatert tilleggsinfo format`() {
            val utdatertSykmelding =
                sykmeldingRepository.save(
                    lagSykmelding(
                        hendelser =
                            listOf(
                                lagSykmeldingHendelse(
                                    status = HendelseStatus.SENDT_TIL_ARBEIDSGIVER,
                                    brukerSvar = lagArbeidstakerBrukerSvar(),
                                    tilleggsinfo = lagUtdatertFormatTilleggsinfo(),
                                ),
                            ),
                    ),
                )
            val gyldigSykmelding =
                sykmeldingRepository.save(
                    lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "2")),
                )

            val respons =
                utførHentSykmeldingerMedKafkaFormat(
                    url = url,
                    token = "gyldig-token-role-sykepengesoknad-backend",
                    expectedStatus = HttpStatus.OK,
                    content =
                        SykmeldingerKafkaMessageRequest(
                            listOf(utdatertSykmelding.sykmeldingId, gyldigSykmelding.sykmeldingId),
                        ),
                )

            respons.sykmeldinger.size shouldBe 1
            respons.sykmeldinger
                .first()
                .sykmelding.id shouldBe gyldigSykmelding.sykmeldingId
        }
    }

    @Nested
    inner class HentSykmeldingerForFlexInternal {
        private val url = "/api/v1/flex/sykmeldinger"
        private val fnr = "01010112345"
        private val annetFnr = "12345678901"

        @TestFactory
        fun tilgangskontroll() =
            listOf(
                Triple("gyldig-token-flex-gruppe", HttpStatus.OK, "godtar riktig gruppe"),
                Triple("gyldig-token-uten-gruppe", HttpStatus.FORBIDDEN, "avviser token uten gruppe"),
                Triple("gyldig-token-annen-gruppe", HttpStatus.FORBIDDEN, "avviser token med annen gruppe"),
                Triple("gyldig-token-role-sykepengesoknad-backend", HttpStatus.FORBIDDEN, "avviser sykepengesoknad-backend-rolle"),
                Triple("ikke-gyldig-token", HttpStatus.UNAUTHORIZED, "avviser ugyldig token"),
                Triple(null, HttpStatus.UNAUTHORIZED, "avviser manglende token"),
            ).map { (token, expectedStatus, name) ->
                DynamicTest.dynamicTest(name) {
                    sjekkStatus(url = url, token = token, expectedStatus = expectedStatus, content = FnrRequest(fnr))
                }
            }

        @Test
        fun `returnerer kun sykmeldinger for oppgitt fnr`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))
            sykmeldingRepository.save(
                lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "2", pasient = lagPasient(fnr = annetFnr))),
            )

            val sykmeldinger = postOgParseRespons(FnrRequest(fnr = fnr))

            sykmeldinger.size shouldBe 1
            sykmeldinger.map { it.id } shouldContain "1"
        }

        @Test
        fun `returnerer tom liste når ingen sykmeldinger finnes`() {
            postOgParseRespons(FnrRequest(fnr = fnr)).size shouldBe 0
        }

        @Test
        fun `returnerer alle sykmeldinger for fnr`() {
            repeat(3) { i ->
                sykmeldingRepository.save(
                    lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "$i", pasient = lagPasient(fnr = fnr))),
                )
            }

            postOgParseRespons(FnrRequest(fnr = fnr)).size shouldBe 3
        }

        @Test
        fun `returnerer opt-in per sykmelding`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "1", pasient = lagPasient(fnr = fnr))))
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(id = "2", pasient = lagPasient(fnr = fnr))))
            optInDbRepository.save(OptInDbRecord(sykmeldingId = "1", opprettet = Instant.parse("2025-01-01T12:00:00Z")))
            optInDbRepository.save(OptInDbRecord(sykmeldingId = "1", opprettet = Instant.parse("2025-01-02T12:00:00Z")))

            val sykmeldinger = postOgParseRespons(FnrRequest(fnr = fnr)).associateBy { it.id }

            sykmeldinger.getValue("1").optIn.map { it.opprettet } shouldBe
                listOf(Instant.parse("2025-01-01T12:00:00Z"), Instant.parse("2025-01-02T12:00:00Z"))
            sykmeldinger.getValue("2").optIn.size shouldBe 0
        }

        @Test
        fun `produserer audit-logg med riktig navident og fnr`() {
            postOgParseRespons(FnrRequest(fnr = fnr))

            val entries = auditLogProducer.hentAuditEntries()
            entries.size shouldBe 1
            entries.first().utførtAv shouldBe "A123456"
            entries.first().oppslagPå shouldBe fnr
        }

        private fun postOgParseRespons(body: FnrRequest): List<FlexInternalSykmeldingDto> {
            val respons =
                mockMvc
                    .perform(
                        MockMvcRequestBuilders
                            .post(url)
                            .header("Authorization", "Bearer gyldig-token-flex-gruppe")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body.serialisertTilString()),
                    ).andExpect(MockMvcResultMatchers.status().isOk)
                    .andReturn()
                    .response
                    .contentAsString
            return objectMapper.readValue<FlexInternalResponse>(respons).sykmeldinger
        }
    }

    @Nested
    inner class HentSykmeldingForFlexInternal {
        private val url = "/api/v1/flex/sykmeldinger/1"
        private val fnr = "01010112345"

        @TestFactory
        fun tilgangskontroll(): List<DynamicTest> {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))
            return listOf(
                Triple("gyldig-token-flex-gruppe", HttpStatus.OK, "godtar riktig gruppe"),
                Triple("gyldig-token-uten-gruppe", HttpStatus.FORBIDDEN, "avviser token uten gruppe"),
                Triple("gyldig-token-annen-gruppe", HttpStatus.FORBIDDEN, "avviser token med annen gruppe"),
                Triple("gyldig-token-role-sykepengesoknad-backend", HttpStatus.FORBIDDEN, "avviser sykepengesoknad-backend-rolle"),
                Triple("ikke-gyldig-token", HttpStatus.UNAUTHORIZED, "avviser ugyldig token"),
                Triple(null, HttpStatus.UNAUTHORIZED, "avviser manglende token"),
            ).map { (token, expectedStatus, name) ->
                DynamicTest.dynamicTest(name) {
                    sjekkStatus(url = url, token = token, expectedStatus = expectedStatus, httpMethod = HttpMethod.GET)
                }
            }
        }

        @Test
        fun `returnerer sykmelding med riktig id`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            val sykmelding = hentSykmeldingOgParseRespons(sykmeldingId = "1")

            sykmelding.id shouldBe "1"
        }

        @Test
        fun `returnerer 404 når sykmelding ikke finnes`() {
            sjekkStatus(
                url = "/api/v1/flex/sykmeldinger/finnes-ikke",
                httpMethod = HttpMethod.GET,
                token = "gyldig-token-flex-gruppe",
                expectedStatus = HttpStatus.NOT_FOUND,
            )
        }

        @Test
        fun `produserer audit-logg med riktig navident og fnr`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            hentSykmeldingOgParseRespons(sykmeldingId = "1")

            val entries = auditLogProducer.hentAuditEntries()
            entries.size shouldBe 1
            entries.first().utførtAv shouldBe "A123456"
            entries.first().oppslagPå shouldBe fnr
        }

        @Test
        fun `returnerer hendelser for sykmeldingen`() {
            sykmeldingRepository.save(
                lagSykmelding(
                    sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr)),
                    hendelser =
                        listOf(
                            lagSykmeldingHendelse(status = HendelseStatus.APEN),
                            lagSykmeldingHendelse(
                                status = HendelseStatus.SENDT_TIL_ARBEIDSGIVER,
                                brukerSvar = lagArbeidstakerBrukerSvar(),
                            ),
                        ),
                ),
            )

            val sykmelding = hentSykmeldingOgParseRespons(sykmeldingId = "1")

            sykmelding.hendelser.size shouldBe 2
            sykmelding.hendelser[0].status shouldBe "APEN"
            sykmelding.hendelser[1].status shouldBe "SENDT_TIL_ARBEIDSGIVER"
        }

        @Test
        fun `returnerer opt-in for sykmeldingen sortert på opprettet`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))
            optInDbRepository.save(OptInDbRecord(sykmeldingId = "1", opprettet = Instant.parse("2025-01-02T12:00:00Z")))
            optInDbRepository.save(OptInDbRecord(sykmeldingId = "1", opprettet = Instant.parse("2025-01-01T12:00:00Z")))

            val sykmelding = hentSykmeldingOgParseRespons(sykmeldingId = "1")

            sykmelding.optIn.map { it.opprettet } shouldBe
                listOf(Instant.parse("2025-01-01T12:00:00Z"), Instant.parse("2025-01-02T12:00:00Z"))
        }

        @Test
        fun `returnerer tom opt-in-liste når sykmeldingen ikke har opt-in`() {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))

            hentSykmeldingOgParseRespons(sykmeldingId = "1").optIn.size shouldBe 0
        }

        private fun hentSykmeldingOgParseRespons(sykmeldingId: String): FlexInternalSykmeldingDto {
            val respons =
                mockMvc
                    .perform(
                        MockMvcRequestBuilders
                            .get(url.replace("1", sykmeldingId))
                            .header("Authorization", "Bearer gyldig-token-flex-gruppe"),
                    ).andExpect(MockMvcResultMatchers.status().isOk)
                    .andReturn()
                    .response
                    .contentAsString
            return objectMapper.readValue(respons)
        }
    }

    @Nested
    inner class HentSykmeldingerForKSG {
        private val url = "/api/v1/ksg/sykmeldinger"
        private val fnr = "01010112345"

        @TestFactory
        fun tilgangskontroll(): List<DynamicTest> {
            sykmeldingRepository.save(lagSykmelding(sykmeldingGrunnlag = lagSykmeldingGrunnlag(pasient = lagPasient(fnr = fnr))))
            return listOf(
                Triple("gyldig-token-ksg-gruppe", HttpStatus.OK, "godtar riktig KSG-gruppe"),
                Triple("gyldig-token-flex-gruppe", HttpStatus.FORBIDDEN, "avviser token med bare flex-gruppe"),
                Triple("gyldig-token-uten-gruppe", HttpStatus.FORBIDDEN, "avviser token uten gruppe"),
                Triple("gyldig-token-annen-gruppe", HttpStatus.FORBIDDEN, "avviser token med annen gruppe"),
                Triple(
                    "gyldig-token-ksg-gruppe-uten-navident",
                    HttpStatus.UNAUTHORIZED,
                    "avviser token uten Nav-ident",
                ),
                Triple(
                    "gyldig-token-role-sykepengesoknad-backend",
                    HttpStatus.FORBIDDEN,
                    "avviser sykepengesoknad-backend-rolle",
                ),
                Triple("ikke-gyldig-token", HttpStatus.UNAUTHORIZED, "avviser ugyldig token"),
                Triple(null, HttpStatus.UNAUTHORIZED, "avviser manglende token"),
            ).map { (token, forventetStatus, navn) ->
                DynamicTest.dynamicTest(navn) {
                    sjekkStatus(
                        url = url,
                        token = token,
                        content = FnrRequest(fnr),
                        expectedStatus = forventetStatus,
                    )
                }
            }
        }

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
            respons.fnr shouldBe fnr
            respons.type shouldBe KSGSykmeldingTypeDTO.XML
            respons.sykmelder?.hpr shouldBe "1234567"
            respons.sykmelder?.helsepersonellKategori shouldBe KSGHelsepersonellKategoriDTO.LEGE
            respons.tiltak?.tiltakArbeidsplassen shouldBe "Dette er et tiltak"
            respons.tiltak?.tiltakNAV shouldBe "Behov for tilrettelegging"
            respons.tiltak?.andreTiltak shouldBe "Redusert arbeidstid"
            val aktivitetIkkeMulig =
                respons.aktivitet.first { it.type == PeriodetypeDTO.AKTIVITET_IKKE_MULIG }.aktivitetIkkeMulig
            aktivitetIkkeMulig?.medisinskArsak?.arsak shouldBe listOf(MedisinskArsakTypeDTO.TILSTAND_HINDRER_AKTIVITET)
            aktivitetIkkeMulig?.arbeidsrelatertArsak?.beskrivelse shouldBe "Manglende tilrettelegging"
            respons.aktivitet
                .first { it.type == PeriodetypeDTO.GRADERT }
                .gradert
                ?.grad shouldBe 1
            respons.aktivitet.first { it.type == PeriodetypeDTO.BEHANDLINGSDAGER }.behandlingsdager shouldBe 1
            respons.aktivitet.first { it.type == PeriodetypeDTO.REISETILSKUDD }.reisetilskudd shouldBe true
            respons.aktivitet.first { it.type == PeriodetypeDTO.AVVENTENDE }.innspillTilArbeidsgiver shouldBe "Ingen"
            respons.medisinskVurdering?.hovedDiagnose?.kode shouldBe "R51"
            respons.medisinskVurdering?.biDiagnoser?.size shouldBe 1
            respons.status shouldBe "SENDT"
            respons.arbeidsgiverOrgnummer shouldBe "999999999"
            respons.arbeidssituasjon shouldBe ArbeidssituasjonDTO.ARBEIDSTAKER
            respons.utdypendeOpplysninger.isNotEmpty() shouldBe true
            respons.medisinskVurdering?.skjermetForPasient shouldBe false
            val sykmeldingJson = objectMapper.readTree(responsJson).at("/sykmeldinger/0")
            sykmeldingJson.at("/type").asString() shouldBe "XML"
            sykmeldingJson.at("/sykmelder/helsepersonellKategori").asString() shouldBe "LEGE"
            sykmeldingJson.has("hendelser") shouldBe false
            sykmeldingJson.has("sykmelding") shouldBe false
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

            val utdypendeOpplysninger =
                objectMapper
                    .readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger())
                    .sykmeldinger
                    .single()
                    .utdypendeOpplysninger

            utdypendeOpplysninger["blandetGruppe"]?.containsKey("skjermetSvar") shouldBe false
            utdypendeOpplysninger["blandetGruppe"]?.containsKey("synligSvar") shouldBe true
            utdypendeOpplysninger.containsKey("skjermetGruppe") shouldBe false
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

            respons.status shouldBe "APEN"
            respons.arbeidsgiverOrgnummer shouldBe null
            respons.arbeidssituasjon shouldBe null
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
                        respons.tiltak shouldBe null
                        respons.utdypendeOpplysninger.isEmpty() shouldBe true
                    } else {
                        (respons.sykmelder == null) shouldBe false
                    }
                    respons.aktivitet.isNotEmpty() shouldBe true
                    respons.medisinskVurdering?.hovedDiagnose?.kode shouldBe "R51"
                }
            }
        }

        @Test
        fun `returnerer tom liste når personen ikke har sykmeldinger`() {
            val respons = objectMapper.readValue<KSGSykmeldingerResponse>(hentKSGSykmeldinger("02020212345"))

            respons.sykmeldinger.isEmpty() shouldBe true
        }

        @Test
        fun `returnerer 400 når fnr er ugyldig`() {
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post(url)
                        .authorizationHeader("gyldig-token-ksg-gruppe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(FnrRequest("ikke-funnet").serialisertTilString()),
                ).andExpect(MockMvcResultMatchers.status().isBadRequest)
                .andExpect(MockMvcResultMatchers.jsonPath("$.reason").value("UGYLDIG_FNR"))

            auditLogProducer.hentAuditEntries().size shouldBe 0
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

        private fun hentKSGSykmeldinger(requestFnr: String = fnr): String =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post(url)
                        .authorizationHeader("gyldig-token-ksg-gruppe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(FnrRequest(requestFnr).serialisertTilString()),
                ).andExpect(MockMvcResultMatchers.status().isOk)
                .andReturn()
                .response
                .contentAsString
    }

    fun sjekkStatus(
        url: String,
        httpMethod: HttpMethod = HttpMethod.POST,
        token: String?,
        content: Any? = null,
        expectedStatus: HttpStatus = HttpStatus.OK,
    ) {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .request(httpMethod, url)
                    .authorizationHeader(token)
                    .apply {
                        if (content != null) {
                            this.contentType(MediaType.APPLICATION_JSON)
                            this.content(content.serialisertTilString())
                        }
                    },
            ).andExpect(MockMvcResultMatchers.status().`is`(expectedStatus.value()))
    }

    fun utførHentSykmeldingerMedKafkaFormat(
        url: String,
        httpMethod: HttpMethod = HttpMethod.POST,
        token: String,
        content: SykmeldingerKafkaMessageRequest? = null,
        expectedStatus: HttpStatus = HttpStatus.OK,
    ): SykmeldingKafkaMessageResponse {
        val respons =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .request(httpMethod, url)
                        .authorizationHeader(token)
                        .apply {
                            if (content != null) {
                                this.contentType(MediaType.APPLICATION_JSON)
                                this.content(content.serialisertTilString())
                            }
                        },
                ).andExpect(MockMvcResultMatchers.status().`is`(expectedStatus.value()))
                .andReturn()
                .response
                .contentAsString

        return objectMapper.readValue(respons)
    }
}

private fun MockHttpServletRequestBuilder.authorizationHeader(token: String?): MockHttpServletRequestBuilder =
    if (token == null) this else this.header("Authorization", "Bearer $token")
