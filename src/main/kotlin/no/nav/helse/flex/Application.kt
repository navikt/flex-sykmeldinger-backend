package no.nav.helse.flex

import no.nav.security.token.support.spring.api.EnableJwtTokenValidation
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.resilience.annotation.EnableResilientMethods
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableCaching
@EnableJwtTokenValidation(
    ignore = [
        "org.springframework",
        "no.nav.helse.flex.api.SykmeldingTexasController",
        "no.nav.helse.flex.api.KsgSykmeldingController",
    ],
)
class Application

@Profile("default")
@Configuration
@EnableScheduling
@EnableResilientMethods
class DeployApplicationConfig

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
