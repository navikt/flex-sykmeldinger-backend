package no.nav.helse.flex.config

import jakarta.servlet.http.HttpServletRequest
import no.nav.helse.flex.gateways.texas.TexasClient
import no.nav.helse.flex.gateways.texas.TexasResponse
import no.nav.helse.flex.utils.logger
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

@Service
class TokenValideringService(
    private val texasClient: TexasClient,
    @param:Value($$"${flex.group.id}")
    private val flexGruppe: String,
) {
    private val log = logger()

    fun validerTokenOgRolle(
        token: String?,
        identityProvider: String,
        forventedeRoller: List<Roles>,
    ) {
        validerTokenOgRolleOgHentRespons(token, identityProvider, forventedeRoller)
    }

    fun validerGruppeOgHentNavIdent(
        token: String?,
        identityProvider: String,
        gruppe: String = flexGruppe,
    ): String {
        val respons = validerTokenOgHentRespons(token, identityProvider)
        if (!respons.groups.contains(gruppe)) {
            throw IngenTilgang("Token mangler påkrevd gruppe")
        }
        return respons.NAVident ?: throw Uautorisert("Ugyldig token")
    }

    fun validerSaksbehandler(
        token: String?,
        identityProvider: String,
        forventetScope: Scopes,
        gruppe: String = flexGruppe,
    ): ValidertSaksbehandler {
        val gyldigToken = token ?: throw Uautorisert("Ugyldig token")
        val respons = validerTokenOgHentRespons(gyldigToken, identityProvider)

        if (respons.idtyp == "app") {
            throw IngenTilgang("Applikasjonstoken er ikke tillatt")
        }

        val scopes = respons.scp.orEmpty().split(" ")
        if (forventetScope.value !in scopes) {
            throw IngenTilgang("Token mangler påkrevd scope")
        }

        if (!respons.groups.contains(gruppe)) {
            throw IngenTilgang("Token mangler påkrevd gruppe")
        }
        val navIdent = respons.NAVident?.takeIf { it.isNotBlank() } ?: throw Uautorisert("Ugyldig token")

        return ValidertSaksbehandler(
            token = gyldigToken,
            navIdent = navIdent,
        )
    }

    private fun validerTokenOgRolleOgHentRespons(
        token: String?,
        identityProvider: String,
        forventedeRoller: List<Roles>,
    ): TexasResponse {
        val respons = validerTokenOgHentRespons(token, identityProvider)

        val harRolleMedTilgang =
            respons.roles
                .map { it.asRolleOrNull() }
                .any { it in forventedeRoller }

        if (!harRolleMedTilgang) {
            throw IngenTilgang("Token mangler påkrevd rolle")
        }

        return respons
    }

    private fun validerTokenOgHentRespons(
        token: String?,
        identityProvider: String,
    ): TexasResponse {
        if (token == null) {
            throw Uautorisert("Ugyldig token")
        }

        val respons =
            texasClient.introspect(
                identityProvider = identityProvider,
                token = token,
            )

        if (!respons.active) {
            log.info("Texas-token er inaktivt")
            throw Uautorisert("Ugyldig token")
        }

        return respons
    }

    private fun String.asRolleOrNull(): Roles? {
        val role = Roles.entries.firstOrNull { it.value == this }
        if (role == null) {
            log.warn("Ukjent rolle i token")
        }
        return role
    }
}

data class ValidertSaksbehandler(
    val token: String,
    val navIdent: String,
)

enum class Roles(
    val value: String,
) {
    ROLE_SYKEPENGESOKNAD_BACKEND("role-sykepengesoknad-backend"),
    ROLE_ACCESS_AS_APPLICATION("access_as_application"),
}

enum class Scopes(
    val value: String,
) {
    SCOPE_KSG_SYKMELDINGER("ksg-sykmeldinger"),
}

fun HttpServletRequest.getToken(): String? =
    this
        .getHeader("Authorization")
        ?.takeIf { it.startsWith("Bearer ") }
        ?.removePrefix("Bearer ")
        ?.takeIf { it.isNotBlank() }
