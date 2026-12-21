package no.nav.helse.flex.config

import no.nav.helse.flex.testconfig.fakes.PopulasjonstilgangskontrollFake
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile

@Configuration
@Profile("test | fakeunleash")
class TilgangsmaskinTestConfig {
    @Bean
    fun populasjonstilgangskontrollProvider(): PopulasjonstilgangskontrollFake = PopulasjonstilgangskontrollFake()
}
