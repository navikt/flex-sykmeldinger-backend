package no.nav.helse.flex.api.dto

import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Sykmelding slik den eksponeres til KSG.
 *
 * @property sykmeldingId Unik ID for sykmeldingen.
 * @property type Kildeformat for sykmeldingen (`XML`, `PAPIR`, `UTENLANDSK` eller `DIGITAL`).
 * @property tiltakArbeidsplassen Forslag til tiltak på arbeidsplassen (ikke skjermet for pasient).
 * @property perioder Sykmeldingsperioder med fom, tom, periodetype og eventuelle detaljer (f.eks. grad).
 * @property sykmelder HPR-nummer og helsepersonellkategori for sykmelder (`null` for utenlandske sykmeldinger).
 * @property pasientskjermbareOpplysninger Opplysninger som skjules for pasienten når `skjermetForPasient` er `true`.
 * @property signaturDato Tidspunktet sykmeldingen ble generert/signert (`metadata.genDate`).
 * @property mottattTidspunkt Tidspunktet Nav mottok sykmeldingen (`metadata.mottattDato`).
 * @property status Gjeldende status fra siste hendelse (`APEN`, `AVBRUTT`, `SENDT_TIL_NAV`, `SENDT_TIL_ARBEIDSGIVER`, `BEKREFTET_AVVIST` eller `UTGATT`).
 * @property validering Resultat fra regelvalidering av sykmeldingen (`OK`, `PENDING` ved manuell behandling, eller `INVALID`).
 * @property arbeidsgiverOrgnummer Organisasjonsnummer arbeidsgiveren er knyttet til i siste hendelse, hvis satt.
 * @property arbeidssituasjon Brukerens oppgitte arbeidssituasjon i siste hendelse, hvis besvart.
 */
data class KSGSykmeldingDTO(
    val sykmeldingId: String,
    val type: KSGSykmeldingTypeDTO,
    val tiltakArbeidsplassen: String?,
    val perioder: List<KSGSykmeldingsperiodeDTO>,
    val sykmelder: KSGSykmelderDTO?,
    val pasientskjermbareOpplysninger: KSGPasientskjermbareOpplysningerDTO,
    val signaturDato: OffsetDateTime,
    val mottattTidspunkt: OffsetDateTime,
    val status: KSGStatusDTO,
    val validering: KSGValideringDTO,
    val arbeidsgiverOrgnummer: String?,
    val arbeidssituasjon: KSGArbeidssituasjonDTO?,
)

/**
 * Opplysninger i sykmeldingen som er skjermet for pasienten når [skjermetForPasient] er `true`.
 *
 * @property skjermetForPasient `true` hvis opplysningene i denne klassen ikke skal deles med pasienten.
 * @property medisinskVurdering Diagnoser, svangerskap, yrkesskade og annen fraværsårsak.
 * @property utdypendeSporsmal Utdypende spørsmål og svar fra behandler (svar merket `SKJERMET_FOR_NAV` er filtrert ut).
 * @property tiltakNAV Forslag til tiltak fra Nav.
 * @property andreTiltak Andre tiltak foreslått av behandler.
 */
data class KSGPasientskjermbareOpplysningerDTO(
    val skjermetForPasient: Boolean,
    val medisinskVurdering: KSGMedisinskVurderingDTO,
    val utdypendeSporsmal: List<KSGUtdypendeSporsmalDTO>,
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
}

data class KSGMedisinskVurderingDTO(
    val hovedDiagnose: KSGDiagnoseDTO?,
    val biDiagnoser: List<KSGDiagnoseDTO>,
    val annenFraversArsak: KSGAnnenFraversArsakDTO?,
    val svangerskap: Boolean,
    val yrkesskade: Boolean,
    val yrkesskadeDato: LocalDate?,
)

data class KSGSykmeldingsperiodeDTO(
    val fom: LocalDate,
    val tom: LocalDate,
    val type: KSGPeriodetypeDTO,
    val gradert: KSGGradertDTO? = null,
    val behandlingsdager: Int? = null,
    val innspillTilArbeidsgiver: String? = null,
    val aktivitetIkkeMulig: KSGAktivitetIkkeMuligDTO? = null,
    val reisetilskudd: Boolean = false,
)

data class KSGGradertDTO(
    val grad: Int,
    val reisetilskudd: Boolean,
)

enum class KSGPeriodetypeDTO {
    AKTIVITET_IKKE_MULIG,
    AVVENTENDE,
    BEHANDLINGSDAGER,
    GRADERT,
    REISETILSKUDD,
}

data class KSGAktivitetIkkeMuligDTO(
    val medisinskArsak: KSGMedisinskArsakDTO?,
    val arbeidsrelatertArsak: KSGArbeidsrelatertArsakDTO?,
)

data class KSGMedisinskArsakDTO(
    val beskrivelse: String?,
    val arsak: List<KSGMedisinskArsakTypeDTO>,
)

enum class KSGMedisinskArsakTypeDTO {
    TILSTAND_HINDRER_AKTIVITET,
    AKTIVITET_FORVERRER_TILSTAND,
    AKTIVITET_FORHINDRER_BEDRING,
    ANNET,
}

data class KSGArbeidsrelatertArsakDTO(
    val beskrivelse: String?,
    val arsak: List<KSGArbeidsrelatertArsakTypeDTO>,
)

enum class KSGArbeidsrelatertArsakTypeDTO {
    MANGLENDE_TILRETTELEGGING,
    ANNET,
}

/**
 * Utdypende spørsmål og svar fra behandler.
 *
 * @property type Strukturert spørsmålstype for digitale sykmeldinger (`null` for XML- og papirsykmeldinger).
 * @property sporsmal Spørsmålstekst hvis satt.
 * @property svar Behandlerens svar.
 * @property restriksjoner Hvem svaret er skjermet for (`SKJERMET_FOR_NAV` filtreres ut før eksponering).
 */
data class KSGUtdypendeSporsmalDTO(
    val type: KSGSporsmalstypeDTO?,
    val sporsmal: String?,
    val svar: String,
    val restriksjoner: List<KSGSvarRestriksjonDTO>,
)

enum class KSGSporsmalstypeDTO {
    UTFORDRINGER_MED_GRADERT_ARBEID,
    UTFORDRINGER_MED_ARBEID,
    MEDISINSK_OPPSUMMERING,
    HENSYN_PA_ARBEIDSPLASSEN,
    BEHANDLING_OG_FREMTIDIG_ARBEID,
    UAVKLARTE_FORHOLD,
    FORVENTET_HELSETILSTAND_UTVIKLING,
    MEDISINSKE_HENSYN,
}

enum class KSGSvarRestriksjonDTO {
    SKJERMET_FOR_ARBEIDSGIVER,
    SKJERMET_FOR_PASIENT,
}

data class KSGDiagnoseDTO(
    val kode: String,
    val system: KSGDiagnoseSystemDTO,
    val tekst: String?,
)

enum class KSGDiagnoseSystemDTO {
    ICPC2,
    ICD10,
    ICPC2B,
    PHBU,
    UGYLDIG,
}

data class KSGAnnenFraversArsakDTO(
    val beskrivelse: String?,
    val grunn: List<KSGAnnenFraverGrunnDTO>,
)

enum class KSGAnnenFraverGrunnDTO {
    GODKJENT_HELSEINSTITUSJON,
    BEHANDLING_FORHINDRER_ARBEID,
    ARBEIDSRETTET_TILTAK,
    MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND,
    NODVENDIG_KONTROLLUNDENRSOKELSE,
    SMITTEFARE,
    ABORT,
    UFOR_GRUNNET_BARNLOSHET,
    DONOR,
    BEHANDLING_STERILISERING,
}

enum class KSGArbeidssituasjonDTO {
    ARBEIDSTAKER,
    FRILANSER,
    NAERINGSDRIVENDE,
    FISKER,
    JORDBRUKER,
    ARBEIDSLEDIG,
    PERMITTERT,
    VERNEPLIKTIG,
    ANNET,
}

enum class KSGStatusDTO {
    APEN,
    AVBRUTT,
    SENDT_TIL_NAV,
    SENDT_TIL_ARBEIDSGIVER,
    BEKREFTET_AVVIST,
    UTGATT,
}

/**
 * Resultat fra regelvalidering av sykmeldingen.
 *
 * @property status Samlet utfall: `OK`, `PENDING` (avventer manuell behandling) eller `INVALID` (avvist).
 * @property tidspunkt Tidspunktet for siste validering.
 * @property regler Enkeltregler som inngår i valideringsresultatet.
 */
data class KSGValideringDTO(
    val status: KSGRegelStatusDTO,
    val tidspunkt: OffsetDateTime,
    val regler: List<KSGRegelDTO>,
)

enum class KSGRegelStatusDTO {
    OK,
    PENDING,
    INVALID,
}

enum class KSGValideringstypeDTO {
    AUTOMATIC,
    MANUAL,
}

data class KSGRegelDTO(
    val type: KSGRegelStatusDTO,
    val navn: String,
    val valideringstype: KSGValideringstypeDTO,
    val tidspunkt: OffsetDateTime,
    val begrunnelse: KSGRegelBegrunnelseDTO?,
)

data class KSGRegelBegrunnelseDTO(
    val sykmeldt: String,
    val sykmelder: String,
)
