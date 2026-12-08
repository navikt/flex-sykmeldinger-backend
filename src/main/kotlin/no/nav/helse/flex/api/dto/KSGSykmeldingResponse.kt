package no.nav.helse.flex.api.dto

import no.nav.helse.flex.sykmelding.tsm.SykmeldingType
import no.nav.helse.flex.sykmelding.tsm.values.HelsepersonellKategori
import no.nav.helse.flex.sykmelding.tsm.values.PersonIdType
import no.nav.helse.flex.sykmelding.tsm.values.Sykmelder
import java.time.LocalDate
import java.time.OffsetDateTime

data class KSGSykmeldingResponse(
    val sykmeldingId: String,
    val fnr: String,
    val type: KSGSykmeldingTypeDTO,
    val tiltak: KSGTiltakDTO?,
    val aktivitet: List<SykmeldingsperiodeDTO>,
    val sykmelder: KSGSykmelderDTO?,
    val utdypendeOpplysninger: Map<String, Map<String, SporsmalSvarDTO>>,
    val medisinskVurdering: KSGMedisinskVurderingDTO?,
    val mottattTidspunkt: OffsetDateTime,
    val status: String,
    val arbeidsgiverOrgnummer: String?,
    val arbeidssituasjon: ArbeidssituasjonDTO?,
) {
    companion object {
        fun fra(
            sykmeldingDto: SykmeldingDTO,
            sykmeldingId: String,
            fnr: String,
            type: SykmeldingType,
            sykmelder: Sykmelder?,
        ): KSGSykmeldingResponse {
            val tiltak =
                KSGTiltakDTO(
                    tiltakArbeidsplassen = sykmeldingDto.tiltakArbeidsplassen,
                    tiltakNAV = sykmeldingDto.tiltakNAV,
                    andreTiltak = sykmeldingDto.andreTiltak,
                ).takeIf { it.tiltakArbeidsplassen != null || it.tiltakNAV != null || it.andreTiltak != null }

            return KSGSykmeldingResponse(
                sykmeldingId = sykmeldingId,
                fnr = fnr,
                type = KSGSykmeldingTypeDTO.fra(type),
                tiltak = tiltak,
                aktivitet = sykmeldingDto.sykmeldingsperioder,
                sykmelder =
                    sykmelder?.let {
                        KSGSykmelderDTO(
                            hpr = it.ids.firstOrNull { personId -> personId.type == PersonIdType.HPR }?.id,
                            helsepersonellKategori = KSGHelsepersonellKategoriDTO.fra(it.helsepersonellKategori),
                        )
                    },
                utdypendeOpplysninger =
                    sykmeldingDto.utdypendeOpplysninger
                        .mapValues { (_, utdypendeOpplysninger) ->
                            utdypendeOpplysninger.filterValues { svar ->
                                SvarRestriksjonDTO.SKJERMET_FOR_NAV !in svar.restriksjoner
                            }
                        }.filterValues { it.isNotEmpty() },
                medisinskVurdering =
                    sykmeldingDto.medisinskVurdering?.let {
                        KSGMedisinskVurderingDTO(
                            hovedDiagnose = it.hovedDiagnose,
                            biDiagnoser = it.biDiagnoser,
                            annenFraversArsak = it.annenFraversArsak,
                            svangerskap = it.svangerskap,
                            yrkesskade = it.yrkesskade,
                            yrkesskadeDato = it.yrkesskadeDato,
                            skjermetForPasient = sykmeldingDto.skjermesForPasient,
                        )
                    },
                mottattTidspunkt = sykmeldingDto.mottattTidspunkt,
                status = sykmeldingDto.sykmeldingStatus.statusEvent,
                arbeidsgiverOrgnummer = sykmeldingDto.sykmeldingStatus.arbeidsgiver?.orgnummer,
                arbeidssituasjon =
                    sykmeldingDto.sykmeldingStatus.brukerSvar
                        ?.arbeidssituasjon
                        ?.svar,
            )
        }
    }
}

data class KSGTiltakDTO(
    val tiltakArbeidsplassen: String?,
    val tiltakNAV: String?,
    val andreTiltak: String?,
)

data class KSGSykmelderDTO(
    val hpr: String?,
    val helsepersonellKategori: KSGHelsepersonellKategoriDTO,
)

enum class KSGSykmeldingTypeDTO {
    XML,
    PAPIR,
    UTENLANDSK,
    DIGITAL,
    ;

    companion object {
        fun fra(type: SykmeldingType): KSGSykmeldingTypeDTO =
            when (type) {
                SykmeldingType.XML -> XML
                SykmeldingType.PAPIR -> PAPIR
                SykmeldingType.UTENLANDSK -> UTENLANDSK
                SykmeldingType.DIGITAL -> DIGITAL
            }
    }
}

enum class KSGHelsepersonellKategoriDTO {
    HELSESEKRETAR,
    KIROPRAKTOR,
    LEGE,
    MANUELLTERAPEUT,
    TANNLEGE,
    FYSIOTERAPEUT,
    SYKEPLEIER,
    HJELPEPLEIER,
    HELSEFAGARBEIDER,
    USPESIFISERT,
    JORDMOR,
    AUDIOGRAF,
    NAPRAPAT,
    AMBULANSEARBEIDER,
    PSYKOLOG,
    FOTTERAPEUT,
    TANNHELSESEKRETAR,
    UGYLDIG,
    IKKE_OPPGITT,
    ;

    companion object {
        fun fra(kategori: HelsepersonellKategori): KSGHelsepersonellKategoriDTO =
            when (kategori) {
                HelsepersonellKategori.HELSESEKRETAR -> HELSESEKRETAR
                HelsepersonellKategori.KIROPRAKTOR -> KIROPRAKTOR
                HelsepersonellKategori.LEGE -> LEGE
                HelsepersonellKategori.MANUELLTERAPEUT -> MANUELLTERAPEUT
                HelsepersonellKategori.TANNLEGE -> TANNLEGE
                HelsepersonellKategori.FYSIOTERAPEUT -> FYSIOTERAPEUT
                HelsepersonellKategori.SYKEPLEIER -> SYKEPLEIER
                HelsepersonellKategori.HJELPEPLEIER -> HJELPEPLEIER
                HelsepersonellKategori.HELSEFAGARBEIDER -> HELSEFAGARBEIDER
                HelsepersonellKategori.USPESIFISERT -> USPESIFISERT
                HelsepersonellKategori.JORDMOR -> JORDMOR
                HelsepersonellKategori.AUDIOGRAF -> AUDIOGRAF
                HelsepersonellKategori.NAPRAPAT -> NAPRAPAT
                HelsepersonellKategori.AMBULANSEARBEIDER -> AMBULANSEARBEIDER
                HelsepersonellKategori.PSYKOLOG -> PSYKOLOG
                HelsepersonellKategori.FOTTERAPEUT -> FOTTERAPEUT
                HelsepersonellKategori.TANNHELSESEKRETAR -> TANNHELSESEKRETAR
                HelsepersonellKategori.UGYLDIG -> UGYLDIG
                HelsepersonellKategori.IKKE_OPPGITT -> IKKE_OPPGITT
            }
    }
}

data class KSGMedisinskVurderingDTO(
    val hovedDiagnose: DiagnoseDTO?,
    val biDiagnoser: List<DiagnoseDTO>,
    val annenFraversArsak: AnnenFraversArsakDTO?,
    val svangerskap: Boolean,
    val yrkesskade: Boolean,
    val yrkesskadeDato: LocalDate?,
    val skjermetForPasient: Boolean,
)
