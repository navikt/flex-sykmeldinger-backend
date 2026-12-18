package no.nav.helse.flex.testconfig.fakes

import com.github.navikt.tbd_libs.populasjonstilgang.api.PopulasjonstilgangskontrollProvider
import com.github.navikt.tbd_libs.populasjonstilgang.api.TilgangskontrollResultat

class PopulasjonstilgangskontrollFake : PopulasjonstilgangskontrollProvider {
    var accessToken: String? = null
        private set
    var fnr: String? = null
        private set
    var resultat: (String, String) -> TilgangskontrollResultat = { _, _ -> TilgangskontrollResultat.Ok }

    fun settResultat(resultat: TilgangskontrollResultat) {
        this.resultat = { _, _ -> resultat }
    }

    fun settResultat(resultat: (String, String) -> TilgangskontrollResultat) {
        this.resultat = resultat
    }

    fun reset() {
        accessToken = null
        fnr = null
        resultat = { _, _ -> TilgangskontrollResultat.Ok }
    }

    override fun kontrollerKjerneTilgang(
        accessToken: String,
        fødselsnummer: String,
    ): TilgangskontrollResultat {
        this.accessToken = accessToken
        fnr = fødselsnummer
        return resultat(accessToken, fødselsnummer)
    }

    override fun kontrollerKomplettTilgang(
        accessToken: String,
        fødselsnummer: String,
    ): TilgangskontrollResultat = throw UnsupportedOperationException()

    override fun kontrollerKjerneTilgangForAnsatt(
        ansattId: String,
        fødselsnummer: String,
    ): TilgangskontrollResultat = throw UnsupportedOperationException()
}
