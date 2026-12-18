package no.nav.helse.flex.api

import io.kotest.matchers.shouldBe
import no.nav.helse.flex.testconfig.FakesTestOppsett
import no.nav.helse.flex.testconfig.fakes.PdlClientFake
import no.nav.helse.flex.utils.serialisertTilString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders

@TestPropertySource(properties = ["ksg.enabled=false"])
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class KsgDeaktivertControllerTest : FakesTestOppsett() {
    @Autowired
    private lateinit var pdlClientFake: PdlClientFake

    @AfterEach
    fun ryddOpp() {
        slettDatabase()
        pdlClientFake.reset()
    }

    @Test
    fun `returnerer 503 med no-store uten kall til avhengigheter når KSG er deaktivert`() {
        val respons =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post("/api/v1/ksg/sykmeldinger")
                        .header("Authorization", "Bearer gyldig-token-ksg-gruppe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(KsgSykmeldingRequest("01010112345").serialisertTilString()),
                ).andReturn()
                .response

        respons.status shouldBe 503
        respons.getHeader("Cache-Control") shouldBe "no-store"
        populasjonstilgangskontroll.accessToken shouldBe null
        pdlClientFake.antallKallTilHentIdenterMedHistorikk shouldBe 0
        auditLogProducer.hentAuditEntries().size shouldBe 0
    }
}
