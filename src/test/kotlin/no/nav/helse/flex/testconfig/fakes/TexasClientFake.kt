package no.nav.helse.flex.testconfig.fakes

import no.nav.helse.flex.config.Roles
import no.nav.helse.flex.config.Scopes
import no.nav.helse.flex.gateways.texas.TexasClient
import no.nav.helse.flex.gateways.texas.TexasResponse

class TexasClientFake(
    private val flexGroupId: String,
    private val ksgLesetilgangGruppe: String,
) : TexasClient {
    override fun introspect(
        identityProvider: String,
        token: String,
    ): TexasResponse =
        when (token) {
            "gyldig-token-uten-rolle" -> {
                TexasResponse(true)
            }

            "gyldig-token-annen-rolle" -> {
                TexasResponse(
                    active = true,
                    roles = listOf(Roles.ROLE_ACCESS_AS_APPLICATION.value),
                )
            }

            "gyldig-token-uten-gruppe" -> {
                TexasResponse(
                    active = true,
                    groups = emptyList(),
                    scp = "defaultaccess ${Scopes.SCOPE_FLEX_INTERNAL.value} ${Scopes.SCOPE_KSG_SYKMELDINGER.value}",
                )
            }

            "gyldig-token-role-sykepengesoknad-backend" -> {
                TexasResponse(
                    true,
                    listOf(Roles.ROLE_SYKEPENGESOKNAD_BACKEND.value),
                    idtyp = "app",
                )
            }

            "gyldig-token-flex-gruppe" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(flexGroupId),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_FLEX_INTERNAL.value}",
                )
            }

            "gyldig-token-ksg-gruppe" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_KSG_SYKMELDINGER.value}",
                )
            }

            "gyldig-token-ksg-gruppe-uten-navident" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    scp = "defaultaccess ${Scopes.SCOPE_KSG_SYKMELDINGER.value}",
                )
            }

            "gyldig-token-annen-gruppe" -> {
                TexasResponse(
                    active = true,
                    groups = listOf("annen-gruppe"),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_FLEX_INTERNAL.value} ${Scopes.SCOPE_KSG_SYKMELDINGER.value}",
                )
            }

            "gyldig-token-ksg-gruppe-uten-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = "defaultaccess",
                )
            }

            "gyldig-token-flex-uten-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(flexGroupId),
                    NAVident = "A123456",
                    scp = "defaultaccess",
                )
            }

            "gyldig-token-ksg-gruppe-mangler-scp" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = null,
                )
            }

            "gyldig-token-ksg-gruppe-delstreng-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_KSG_SYKMELDINGER.value}-ekstra",
                )
            }

            "gyldig-token-ksg-gruppe-feil-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = "defaultaccess annet-scope",
                )
            }

            "gyldig-token-flex-delstreng-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(flexGroupId),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_FLEX_INTERNAL.value}-ekstra",
                )
            }

            "gyldig-token-flex-feil-scope" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(flexGroupId),
                    NAVident = "A123456",
                    scp = "defaultaccess annet-scope",
                )
            }

            "gyldig-token-ksg-gruppe-app" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(ksgLesetilgangGruppe),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_KSG_SYKMELDINGER.value}",
                    idtyp = "app",
                )
            }

            "gyldig-token-flex-gruppe-app" -> {
                TexasResponse(
                    active = true,
                    groups = listOf(flexGroupId),
                    NAVident = "A123456",
                    scp = "defaultaccess ${Scopes.SCOPE_FLEX_INTERNAL.value}",
                    idtyp = "app",
                )
            }

            "ikke-gyldig-token" -> {
                TexasResponse(false)
            }

            else -> {
                TexasResponse(false)
            }
        }
}
