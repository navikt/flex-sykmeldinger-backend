package no.nav.helse.flex.api.dto

import no.nav.helse.flex.api.getTiltakArbeidsplassen
import no.nav.helse.flex.sykmelding.Sykmelding
import no.nav.helse.flex.sykmelding.tsm.Aktivitet
import no.nav.helse.flex.sykmelding.tsm.AktivitetIkkeMulig
import no.nav.helse.flex.sykmelding.tsm.AktivitetType
import no.nav.helse.flex.sykmelding.tsm.AnnenFravarArsakType
import no.nav.helse.flex.sykmelding.tsm.AnnenFraverArsak
import no.nav.helse.flex.sykmelding.tsm.ArbeidsrelatertArsak
import no.nav.helse.flex.sykmelding.tsm.ArbeidsrelatertArsakType
import no.nav.helse.flex.sykmelding.tsm.Avventende
import no.nav.helse.flex.sykmelding.tsm.Behandlingsdager
import no.nav.helse.flex.sykmelding.tsm.DiagnoseInfo
import no.nav.helse.flex.sykmelding.tsm.DiagnoseSystem
import no.nav.helse.flex.sykmelding.tsm.DigitalMedisinskVurdering
import no.nav.helse.flex.sykmelding.tsm.DigitalSykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.Gradert
import no.nav.helse.flex.sykmelding.tsm.IkkeDigitalMedisinskVurdering
import no.nav.helse.flex.sykmelding.tsm.InvalidRule
import no.nav.helse.flex.sykmelding.tsm.MedisinskArsak
import no.nav.helse.flex.sykmelding.tsm.MedisinskArsakType
import no.nav.helse.flex.sykmelding.tsm.MedisinskVurdering
import no.nav.helse.flex.sykmelding.tsm.NorskSykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.OKRule
import no.nav.helse.flex.sykmelding.tsm.PendingRule
import no.nav.helse.flex.sykmelding.tsm.Reason
import no.nav.helse.flex.sykmelding.tsm.Reisetilskudd
import no.nav.helse.flex.sykmelding.tsm.Rule
import no.nav.helse.flex.sykmelding.tsm.RuleType
import no.nav.helse.flex.sykmelding.tsm.SporsmalSvar
import no.nav.helse.flex.sykmelding.tsm.Sporsmalstype
import no.nav.helse.flex.sykmelding.tsm.SvarRestriksjon
import no.nav.helse.flex.sykmelding.tsm.SykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.SykmeldingType
import no.nav.helse.flex.sykmelding.tsm.UtdypendeSporsmal
import no.nav.helse.flex.sykmelding.tsm.UtenlandskSykmeldingGrunnlag
import no.nav.helse.flex.sykmelding.tsm.ValidationResult
import no.nav.helse.flex.sykmelding.tsm.ValidationType
import no.nav.helse.flex.sykmelding.tsm.values.HelsepersonellKategori
import no.nav.helse.flex.sykmelding.tsm.values.PersonIdType
import no.nav.helse.flex.sykmelding.tsm.values.Sykmelder
import no.nav.helse.flex.sykmeldinghendelse.Arbeidssituasjon
import no.nav.helse.flex.sykmeldinghendelse.ArbeidstakerTilleggsinfo
import no.nav.helse.flex.sykmeldinghendelse.FiskerTilleggsinfo
import no.nav.helse.flex.sykmeldinghendelse.HendelseStatus
import no.nav.helse.flex.sykmeldinghendelse.Tilleggsinfo
import no.nav.helse.flex.sykmeldinghendelse.UtdatertFormatTilleggsinfo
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
) {
    companion object {
        fun fra(sykmelding: Sykmelding): KSGSykmeldingDTO {
            val grunnlag = sykmelding.sykmeldingGrunnlag
            val norskGrunnlag =
                when (grunnlag) {
                    is NorskSykmeldingGrunnlag -> grunnlag
                    is UtenlandskSykmeldingGrunnlag -> null
                }
            val sisteHendelse = sykmelding.sisteHendelse()

            return KSGSykmeldingDTO(
                sykmeldingId = sykmelding.sykmeldingId,
                type = KSGSykmeldingTypeDTO.fra(grunnlag.type),
                tiltakArbeidsplassen = norskGrunnlag?.arbeidsgiver?.getTiltakArbeidsplassen(),
                perioder = grunnlag.aktivitet.map(KSGSykmeldingsperiodeDTO::fra),
                sykmelder = norskGrunnlag?.sykmelder?.let(KSGSykmelderDTO::fra),
                pasientskjermbareOpplysninger =
                    KSGPasientskjermbareOpplysningerDTO(
                        skjermetForPasient = grunnlag.medisinskVurdering.skjermetForPasient,
                        medisinskVurdering = KSGMedisinskVurderingDTO.fra(grunnlag.medisinskVurdering),
                        utdypendeSporsmal = konverterUtdypendeSporsmal(grunnlag),
                        tiltakNAV = norskGrunnlag?.tiltak?.tiltakNav,
                        andreTiltak = norskGrunnlag?.tiltak?.andreTiltak,
                    ),
                signaturDato = grunnlag.metadata.genDate,
                mottattTidspunkt = grunnlag.metadata.mottattDato,
                status = KSGStatusDTO.fra(sisteHendelse.status),
                validering = KSGValideringDTO.fra(sykmelding.validation),
                arbeidsgiverOrgnummer = sisteHendelse.tilleggsinfo?.finnOrgnummer(),
                arbeidssituasjon =
                    sisteHendelse.brukerSvar
                        ?.arbeidssituasjon
                        ?.svar
                        ?.let(KSGArbeidssituasjonDTO::fra),
            )
        }

        private fun konverterUtdypendeSporsmal(grunnlag: SykmeldingGrunnlag): List<KSGUtdypendeSporsmalDTO> =
            when (grunnlag) {
                is DigitalSykmeldingGrunnlag ->
                    grunnlag.utdypendeSporsmal
                        .orEmpty()
                        .map(KSGUtdypendeSporsmalDTO::fra)
                is NorskSykmeldingGrunnlag ->
                    grunnlag.utdypendeOpplysninger
                        .orEmpty()
                        .values
                        .flatMap { gruppe ->
                            gruppe.values
                                .filter { SvarRestriksjon.SKJERMET_FOR_NAV !in it.restriksjoner }
                                .map(KSGUtdypendeSporsmalDTO::fra)
                        }
                is UtenlandskSykmeldingGrunnlag -> emptyList()
            }
    }
}

private fun Tilleggsinfo.finnOrgnummer(): String? =
    when (this) {
        is ArbeidstakerTilleggsinfo -> arbeidsgiver.orgnummer
        is FiskerTilleggsinfo -> arbeidsgiver?.orgnummer
        is UtdatertFormatTilleggsinfo -> arbeidsgiver?.orgnummer
        else -> null
    }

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
) {
    companion object {
        fun fra(sykmelder: Sykmelder): KSGSykmelderDTO =
            KSGSykmelderDTO(
                hpr = sykmelder.ids.firstOrNull { personId -> personId.type == PersonIdType.HPR }?.id,
                helsepersonellKategori = KSGHelsepersonellKategoriDTO.fra(sykmelder.helsepersonellKategori),
            )
    }
}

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
    val hovedDiagnose: KSGDiagnoseDTO?,
    val biDiagnoser: List<KSGDiagnoseDTO>,
    val annenFraversArsak: KSGAnnenFraversArsakDTO?,
    val svangerskap: Boolean,
    val yrkesskade: Boolean,
    val yrkesskadeDato: LocalDate?,
) {
    companion object {
        fun fra(vurdering: MedisinskVurdering): KSGMedisinskVurderingDTO =
            KSGMedisinskVurderingDTO(
                hovedDiagnose = vurdering.hovedDiagnose?.let(KSGDiagnoseDTO::fra),
                biDiagnoser = vurdering.biDiagnoser.orEmpty().map(KSGDiagnoseDTO::fra),
                annenFraversArsak =
                    when (vurdering) {
                        is DigitalMedisinskVurdering ->
                            vurdering.annenFravarsgrunn?.let {
                                KSGAnnenFraversArsakDTO(
                                    beskrivelse = null,
                                    grunn = listOf(KSGAnnenFraverGrunnDTO.fra(it)),
                                )
                            }
                        is IkkeDigitalMedisinskVurdering ->
                            vurdering.annenFraversArsak?.let(KSGAnnenFraversArsakDTO::fra)
                    },
                svangerskap = vurdering.svangerskap,
                yrkesskade = vurdering.yrkesskade != null,
                yrkesskadeDato = vurdering.yrkesskade?.yrkesskadeDato,
            )
    }
}

data class KSGSykmeldingsperiodeDTO(
    val fom: LocalDate,
    val tom: LocalDate,
    val gradert: KSGGradertDTO?,
    val behandlingsdager: Int?,
    val innspillTilArbeidsgiver: String?,
    val type: KSGPeriodetypeDTO,
    val aktivitetIkkeMulig: KSGAktivitetIkkeMuligDTO?,
    val reisetilskudd: Boolean,
) {
    companion object {
        fun fra(aktivitet: Aktivitet): KSGSykmeldingsperiodeDTO =
            when (aktivitet) {
                is AktivitetIkkeMulig ->
                    KSGSykmeldingsperiodeDTO(
                        fom = aktivitet.fom,
                        tom = aktivitet.tom,
                        gradert = null,
                        behandlingsdager = null,
                        innspillTilArbeidsgiver = null,
                        type = KSGPeriodetypeDTO.AKTIVITET_IKKE_MULIG,
                        aktivitetIkkeMulig = KSGAktivitetIkkeMuligDTO.fra(aktivitet),
                        reisetilskudd = false,
                    )
                is Avventende ->
                    KSGSykmeldingsperiodeDTO(
                        fom = aktivitet.fom,
                        tom = aktivitet.tom,
                        gradert = null,
                        behandlingsdager = null,
                        innspillTilArbeidsgiver = aktivitet.innspillTilArbeidsgiver,
                        type = KSGPeriodetypeDTO.AVVENTENDE,
                        aktivitetIkkeMulig = null,
                        reisetilskudd = false,
                    )
                is Behandlingsdager ->
                    KSGSykmeldingsperiodeDTO(
                        fom = aktivitet.fom,
                        tom = aktivitet.tom,
                        gradert = null,
                        behandlingsdager = aktivitet.antallBehandlingsdager,
                        innspillTilArbeidsgiver = null,
                        type = KSGPeriodetypeDTO.BEHANDLINGSDAGER,
                        aktivitetIkkeMulig = null,
                        reisetilskudd = false,
                    )
                is Gradert ->
                    KSGSykmeldingsperiodeDTO(
                        fom = aktivitet.fom,
                        tom = aktivitet.tom,
                        gradert = KSGGradertDTO.fra(aktivitet),
                        behandlingsdager = null,
                        innspillTilArbeidsgiver = null,
                        type = KSGPeriodetypeDTO.GRADERT,
                        aktivitetIkkeMulig = null,
                        reisetilskudd = false,
                    )
                is Reisetilskudd ->
                    KSGSykmeldingsperiodeDTO(
                        fom = aktivitet.fom,
                        tom = aktivitet.tom,
                        gradert = null,
                        behandlingsdager = null,
                        innspillTilArbeidsgiver = null,
                        type = KSGPeriodetypeDTO.REISETILSKUDD,
                        aktivitetIkkeMulig = null,
                        reisetilskudd = true,
                    )
            }
    }
}

data class KSGGradertDTO(
    val grad: Int,
    val reisetilskudd: Boolean,
) {
    companion object {
        fun fra(gradert: Gradert): KSGGradertDTO =
            KSGGradertDTO(
                grad = gradert.grad,
                reisetilskudd = gradert.reisetilskudd,
            )
    }
}

enum class KSGPeriodetypeDTO {
    AKTIVITET_IKKE_MULIG,
    AVVENTENDE,
    BEHANDLINGSDAGER,
    GRADERT,
    REISETILSKUDD,
    ;

    companion object {
        fun fra(type: AktivitetType): KSGPeriodetypeDTO =
            when (type) {
                AktivitetType.AKTIVITET_IKKE_MULIG -> AKTIVITET_IKKE_MULIG
                AktivitetType.AVVENTENDE -> AVVENTENDE
                AktivitetType.BEHANDLINGSDAGER -> BEHANDLINGSDAGER
                AktivitetType.GRADERT -> GRADERT
                AktivitetType.REISETILSKUDD -> REISETILSKUDD
            }
    }
}

data class KSGAktivitetIkkeMuligDTO(
    val medisinskArsak: KSGMedisinskArsakDTO?,
    val arbeidsrelatertArsak: KSGArbeidsrelatertArsakDTO?,
) {
    companion object {
        fun fra(aktivitetIkkeMulig: AktivitetIkkeMulig): KSGAktivitetIkkeMuligDTO =
            KSGAktivitetIkkeMuligDTO(
                medisinskArsak = aktivitetIkkeMulig.medisinskArsak?.let(KSGMedisinskArsakDTO::fra),
                arbeidsrelatertArsak = aktivitetIkkeMulig.arbeidsrelatertArsak?.let(KSGArbeidsrelatertArsakDTO::fra),
            )
    }
}

data class KSGMedisinskArsakDTO(
    val beskrivelse: String?,
    val arsak: List<KSGMedisinskArsakTypeDTO>,
) {
    companion object {
        fun fra(arsak: MedisinskArsak): KSGMedisinskArsakDTO =
            KSGMedisinskArsakDTO(
                beskrivelse = arsak.beskrivelse,
                arsak = arsak.arsak.map(KSGMedisinskArsakTypeDTO::fra),
            )
    }
}

enum class KSGMedisinskArsakTypeDTO {
    TILSTAND_HINDRER_AKTIVITET,
    AKTIVITET_FORVERRER_TILSTAND,
    AKTIVITET_FORHINDRER_BEDRING,
    ANNET,
    ;

    companion object {
        fun fra(type: MedisinskArsakType): KSGMedisinskArsakTypeDTO =
            when (type) {
                MedisinskArsakType.TILSTAND_HINDRER_AKTIVITET -> TILSTAND_HINDRER_AKTIVITET
                MedisinskArsakType.AKTIVITET_FORVERRER_TILSTAND -> AKTIVITET_FORVERRER_TILSTAND
                MedisinskArsakType.AKTIVITET_FORHINDRER_BEDRING -> AKTIVITET_FORHINDRER_BEDRING
                MedisinskArsakType.ANNET -> ANNET
            }
    }
}

data class KSGArbeidsrelatertArsakDTO(
    val beskrivelse: String?,
    val arsak: List<KSGArbeidsrelatertArsakTypeDTO>,
) {
    companion object {
        fun fra(arsak: ArbeidsrelatertArsak): KSGArbeidsrelatertArsakDTO =
            KSGArbeidsrelatertArsakDTO(
                beskrivelse = arsak.beskrivelse,
                arsak = arsak.arsak.map(KSGArbeidsrelatertArsakTypeDTO::fra),
            )
    }
}

enum class KSGArbeidsrelatertArsakTypeDTO {
    MANGLENDE_TILRETTELEGGING,
    ANNET,
    ;

    companion object {
        fun fra(type: ArbeidsrelatertArsakType): KSGArbeidsrelatertArsakTypeDTO =
            when (type) {
                ArbeidsrelatertArsakType.MANGLENDE_TILRETTELEGGING -> MANGLENDE_TILRETTELEGGING
                ArbeidsrelatertArsakType.ANNET -> ANNET
            }
    }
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
) {
    companion object {
        fun fra(sporsmal: UtdypendeSporsmal): KSGUtdypendeSporsmalDTO =
            KSGUtdypendeSporsmalDTO(
                type = KSGSporsmalstypeDTO.fra(sporsmal.type),
                sporsmal = sporsmal.sporsmal,
                svar = sporsmal.svar,
                restriksjoner =
                    if (sporsmal.skjermetForArbeidsgiver) {
                        listOf(KSGSvarRestriksjonDTO.SKJERMET_FOR_ARBEIDSGIVER)
                    } else {
                        emptyList()
                    },
            )

        fun fra(svar: SporsmalSvar): KSGUtdypendeSporsmalDTO =
            KSGUtdypendeSporsmalDTO(
                type = null,
                sporsmal = svar.sporsmal,
                svar = svar.svar,
                restriksjoner = svar.restriksjoner.mapNotNull(KSGSvarRestriksjonDTO::fraOrNull),
            )
    }
}

enum class KSGSporsmalstypeDTO {
    UTFORDRINGER_MED_GRADERT_ARBEID,
    UTFORDRINGER_MED_ARBEID,
    MEDISINSK_OPPSUMMERING,
    HENSYN_PA_ARBEIDSPLASSEN,
    BEHANDLING_OG_FREMTIDIG_ARBEID,
    UAVKLARTE_FORHOLD,
    FORVENTET_HELSETILSTAND_UTVIKLING,
    MEDISINSKE_HENSYN,
    ;

    companion object {
        fun fra(type: Sporsmalstype): KSGSporsmalstypeDTO =
            when (type) {
                Sporsmalstype.UTFORDRINGER_MED_GRADERT_ARBEID -> UTFORDRINGER_MED_GRADERT_ARBEID
                Sporsmalstype.UTFORDRINGER_MED_ARBEID -> UTFORDRINGER_MED_ARBEID
                Sporsmalstype.MEDISINSK_OPPSUMMERING -> MEDISINSK_OPPSUMMERING
                Sporsmalstype.HENSYN_PA_ARBEIDSPLASSEN -> HENSYN_PA_ARBEIDSPLASSEN
                Sporsmalstype.BEHANDLING_OG_FREMTIDIG_ARBEID -> BEHANDLING_OG_FREMTIDIG_ARBEID
                Sporsmalstype.UAVKLARTE_FORHOLD -> UAVKLARTE_FORHOLD
                Sporsmalstype.FORVENTET_HELSETILSTAND_UTVIKLING -> FORVENTET_HELSETILSTAND_UTVIKLING
                Sporsmalstype.MEDISINSKE_HENSYN -> MEDISINSKE_HENSYN
            }
    }
}

enum class KSGSvarRestriksjonDTO {
    SKJERMET_FOR_ARBEIDSGIVER,
    SKJERMET_FOR_PASIENT,
    ;

    companion object {
        fun fraOrNull(restriksjon: SvarRestriksjon): KSGSvarRestriksjonDTO? =
            when (restriksjon) {
                SvarRestriksjon.SKJERMET_FOR_ARBEIDSGIVER -> SKJERMET_FOR_ARBEIDSGIVER
                SvarRestriksjon.SKJERMET_FOR_PASIENT -> SKJERMET_FOR_PASIENT
                SvarRestriksjon.SKJERMET_FOR_NAV -> null
            }
    }
}

data class KSGDiagnoseDTO(
    val kode: String,
    val system: KSGDiagnoseSystemDTO,
    val tekst: String?,
) {
    companion object {
        fun fra(diagnose: DiagnoseInfo): KSGDiagnoseDTO =
            KSGDiagnoseDTO(
                kode = diagnose.kode,
                system = KSGDiagnoseSystemDTO.fra(diagnose.system),
                tekst = diagnose.tekst,
            )
    }
}

enum class KSGDiagnoseSystemDTO {
    ICPC2,
    ICD10,
    ICPC2B,
    PHBU,
    UGYLDIG,
    ;

    companion object {
        fun fra(system: DiagnoseSystem): KSGDiagnoseSystemDTO =
            when (system) {
                DiagnoseSystem.ICPC2 -> ICPC2
                DiagnoseSystem.ICD10 -> ICD10
                DiagnoseSystem.ICPC2B -> ICPC2B
                DiagnoseSystem.PHBU -> PHBU
                DiagnoseSystem.UGYLDIG -> UGYLDIG
            }
    }
}

data class KSGAnnenFraversArsakDTO(
    val beskrivelse: String?,
    val grunn: List<KSGAnnenFraverGrunnDTO>,
) {
    companion object {
        fun fra(arsak: AnnenFraverArsak): KSGAnnenFraversArsakDTO =
            KSGAnnenFraversArsakDTO(
                beskrivelse = arsak.beskrivelse,
                grunn = arsak.arsak.orEmpty().map(KSGAnnenFraverGrunnDTO::fra),
            )
    }
}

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
    ;

    companion object {
        fun fra(grunn: AnnenFravarArsakType): KSGAnnenFraverGrunnDTO =
            when (grunn) {
                AnnenFravarArsakType.GODKJENT_HELSEINSTITUSJON -> GODKJENT_HELSEINSTITUSJON
                AnnenFravarArsakType.BEHANDLING_FORHINDRER_ARBEID -> BEHANDLING_FORHINDRER_ARBEID
                AnnenFravarArsakType.ARBEIDSRETTET_TILTAK -> ARBEIDSRETTET_TILTAK
                AnnenFravarArsakType.MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND -> MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND
                AnnenFravarArsakType.NODVENDIG_KONTROLLUNDENRSOKELSE -> NODVENDIG_KONTROLLUNDENRSOKELSE
                AnnenFravarArsakType.SMITTEFARE -> SMITTEFARE
                AnnenFravarArsakType.ABORT -> ABORT
                AnnenFravarArsakType.UFOR_GRUNNET_BARNLOSHET -> UFOR_GRUNNET_BARNLOSHET
                AnnenFravarArsakType.DONOR -> DONOR
                AnnenFravarArsakType.BEHANDLING_STERILISERING -> BEHANDLING_STERILISERING
            }
    }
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
    ;

    companion object {
        fun fra(arbeidssituasjon: Arbeidssituasjon): KSGArbeidssituasjonDTO =
            when (arbeidssituasjon) {
                Arbeidssituasjon.ARBEIDSTAKER -> ARBEIDSTAKER
                Arbeidssituasjon.FRILANSER -> FRILANSER
                Arbeidssituasjon.NAERINGSDRIVENDE -> NAERINGSDRIVENDE
                Arbeidssituasjon.FISKER -> FISKER
                Arbeidssituasjon.JORDBRUKER -> JORDBRUKER
                Arbeidssituasjon.ARBEIDSLEDIG -> ARBEIDSLEDIG
                Arbeidssituasjon.PERMITTERT -> PERMITTERT
                Arbeidssituasjon.VERNEPLIKTIG -> VERNEPLIKTIG
                Arbeidssituasjon.ANNET -> ANNET
            }
    }
}

enum class KSGStatusDTO {
    APEN,
    AVBRUTT,
    SENDT_TIL_NAV,
    SENDT_TIL_ARBEIDSGIVER,
    BEKREFTET_AVVIST,
    UTGATT,
    ;

    companion object {
        fun fra(status: HendelseStatus): KSGStatusDTO =
            when (status) {
                HendelseStatus.APEN -> APEN
                HendelseStatus.AVBRUTT -> AVBRUTT
                HendelseStatus.SENDT_TIL_NAV -> SENDT_TIL_NAV
                HendelseStatus.SENDT_TIL_ARBEIDSGIVER -> SENDT_TIL_ARBEIDSGIVER
                HendelseStatus.BEKREFTET_AVVIST -> BEKREFTET_AVVIST
                HendelseStatus.UTGATT -> UTGATT
            }
    }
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
) {
    companion object {
        fun fra(validation: ValidationResult): KSGValideringDTO =
            KSGValideringDTO(
                status = KSGRegelStatusDTO.fra(validation.status),
                tidspunkt = validation.timestamp,
                regler = validation.rules.map(KSGRegelDTO::fra),
            )
    }
}

enum class KSGRegelStatusDTO {
    OK,
    PENDING,
    INVALID,
    ;

    companion object {
        fun fra(type: RuleType): KSGRegelStatusDTO =
            when (type) {
                RuleType.OK -> OK
                RuleType.PENDING -> PENDING
                RuleType.INVALID -> INVALID
            }
    }
}

enum class KSGValideringstypeDTO {
    AUTOMATIC,
    MANUAL,
    ;

    companion object {
        fun fra(type: ValidationType): KSGValideringstypeDTO =
            when (type) {
                ValidationType.AUTOMATIC -> AUTOMATIC
                ValidationType.MANUAL -> MANUAL
            }
    }
}

data class KSGRegelDTO(
    val type: KSGRegelStatusDTO,
    val navn: String,
    val valideringstype: KSGValideringstypeDTO,
    val tidspunkt: OffsetDateTime,
    val begrunnelse: KSGRegelBegrunnelseDTO?,
) {
    companion object {
        fun fra(rule: Rule): KSGRegelDTO =
            KSGRegelDTO(
                type = KSGRegelStatusDTO.fra(rule.type),
                navn = rule.name,
                valideringstype = KSGValideringstypeDTO.fra(rule.validationType),
                tidspunkt = rule.timestamp,
                begrunnelse =
                    when (rule) {
                        is InvalidRule -> KSGRegelBegrunnelseDTO.fra(rule.reason)
                        is PendingRule -> KSGRegelBegrunnelseDTO.fra(rule.reason)
                        is OKRule -> null
                    },
            )
    }
}

data class KSGRegelBegrunnelseDTO(
    val sykmeldt: String,
    val sykmelder: String,
) {
    companion object {
        fun fra(reason: Reason): KSGRegelBegrunnelseDTO =
            KSGRegelBegrunnelseDTO(
                sykmeldt = reason.sykmeldt,
                sykmelder = reason.sykmelder,
            )
    }
}
