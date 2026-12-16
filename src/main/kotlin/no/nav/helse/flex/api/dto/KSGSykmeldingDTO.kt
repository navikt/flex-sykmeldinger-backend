package no.nav.helse.flex.api.dto

import no.nav.helse.flex.sykmelding.tsm.SykmeldingType
import no.nav.helse.flex.sykmelding.tsm.values.HelsepersonellKategori
import no.nav.helse.flex.sykmelding.tsm.values.PersonIdType
import no.nav.helse.flex.sykmelding.tsm.values.Sykmelder
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Sykmelding slik den eksponeres til KSG.
 *
 * @property sykmeldingId Unik ID for sykmeldingen.
 * @property type Kildeformat for sykmeldingen (`XML`, `PAPIR`, `UTENLANDSK` eller `DIGITAL`).
 * @property tiltakArbeidsplassen Forslag til tiltak på arbeidsplassen (ikke skjermet for pasient).
 * @property aktivitet Sykmeldingsperioder med fom, tom, aktivitetstype og eventuelle detaljer (f.eks. grad).
 * @property sykmelder HPR-nummer og helsepersonellkategori for sykmelder (`null` for utenlandske sykmeldinger).
 * @property pasientskjermbareOpplysninger Opplysninger som skjules for pasienten når `skjermetForPasient` er `true`.
 * @property signaturDato Tidspunktet sykmeldingen ble generert/signert (`metadata.genDate`).
 * @property mottattTidspunkt Tidspunktet Nav mottok sykmeldingen (`metadata.mottattDato`).
 * @property status Gjeldende status fra siste hendelse (f.eks. `APEN`, `SENDT`, `AVBRUTT`, `BEKREFTET`).
 * @property arbeidsgiverOrgnummer Organisasjonsnummer arbeidsgiveren er knyttet til i siste hendelse, hvis satt.
 * @property arbeidssituasjon Brukerens oppgitte arbeidssituasjon i siste hendelse, hvis besvart.
 */
data class KSGSykmeldingDTO(
    val sykmeldingId: String,
    val type: KSGSykmeldingTypeDTO,
    val tiltakArbeidsplassen: String?,
    val aktivitet: List<KSGSykmeldingsperiodeDTO>,
    val sykmelder: KSGSykmelderDTO?,
    val pasientskjermbareOpplysninger: KSGPasientskjermbareOpplysningerDTO,
    val signaturDato: OffsetDateTime,
    val mottattTidspunkt: OffsetDateTime,
    val status: String,
    val arbeidsgiverOrgnummer: String?,
    val arbeidssituasjon: KSGArbeidssituasjonDTO?,
) {
    companion object {
        fun fra(
            sykmeldingDto: SykmeldingDTO,
            sykmeldingId: String,
            type: SykmeldingType,
            sykmelder: Sykmelder?,
            signaturDato: OffsetDateTime,
        ): KSGSykmeldingDTO =
            KSGSykmeldingDTO(
                sykmeldingId = sykmeldingId,
                type = KSGSykmeldingTypeDTO.fra(type),
                tiltakArbeidsplassen = sykmeldingDto.tiltakArbeidsplassen,
                aktivitet = sykmeldingDto.sykmeldingsperioder.map(KSGSykmeldingsperiodeDTO::fra),
                sykmelder =
                    sykmelder?.let {
                        KSGSykmelderDTO(
                            hpr = it.ids.firstOrNull { personId -> personId.type == PersonIdType.HPR }?.id,
                            helsepersonellKategori = KSGHelsepersonellKategoriDTO.fra(it.helsepersonellKategori),
                        )
                    },
                pasientskjermbareOpplysninger =
                    KSGPasientskjermbareOpplysningerDTO(
                        skjermetForPasient = sykmeldingDto.skjermesForPasient,
                        medisinskVurdering =
                            sykmeldingDto.medisinskVurdering?.let {
                                KSGMedisinskVurderingDTO(
                                    hovedDiagnose = it.hovedDiagnose?.let(KSGDiagnoseDTO::fra),
                                    biDiagnoser = it.biDiagnoser.map(KSGDiagnoseDTO::fra),
                                    annenFraversArsak = it.annenFraversArsak?.let(KSGAnnenFraversArsakDTO::fra),
                                    svangerskap = it.svangerskap,
                                    yrkesskade = it.yrkesskade,
                                    yrkesskadeDato = it.yrkesskadeDato,
                                )
                            },
                        utdypendeOpplysninger =
                            sykmeldingDto.utdypendeOpplysninger
                                .mapValues { (_, utdypendeOpplysninger) ->
                                    utdypendeOpplysninger
                                        .filterValues { svar ->
                                            SvarRestriksjonDTO.SKJERMET_FOR_NAV !in svar.restriksjoner
                                        }.mapValues { (_, svar) -> KSGSporsmalSvarDTO.fra(svar) }
                                }.filterValues { it.isNotEmpty() },
                        tiltakNAV = sykmeldingDto.tiltakNAV,
                        andreTiltak = sykmeldingDto.andreTiltak,
                    ),
                signaturDato = signaturDato,
                mottattTidspunkt = sykmeldingDto.mottattTidspunkt,
                status = sykmeldingDto.sykmeldingStatus.statusEvent,
                arbeidsgiverOrgnummer = sykmeldingDto.sykmeldingStatus.arbeidsgiver?.orgnummer,
                arbeidssituasjon =
                    sykmeldingDto.sykmeldingStatus.brukerSvar
                        ?.arbeidssituasjon
                        ?.svar
                        ?.let(KSGArbeidssituasjonDTO::fra),
            )
    }
}

/**
 * Opplysninger i sykmeldingen som er skjermet for pasienten når [skjermetForPasient] er `true`.
 *
 * @property skjermetForPasient `true` hvis opplysningene i denne klassen ikke skal deles med pasienten.
 * @property medisinskVurdering Diagnoser, svangerskap, yrkesskade og annen fraværsårsak.
 * @property utdypendeOpplysninger Dynamiske spørsmål og svar fra behandler (svar merket `SKJERMET_FOR_NAV` er filtrert ut).
 * @property tiltakNAV Forslag til tiltak fra Nav.
 * @property andreTiltak Andre tiltak foreslått av behandler.
 */
data class KSGPasientskjermbareOpplysningerDTO(
    val skjermetForPasient: Boolean,
    val medisinskVurdering: KSGMedisinskVurderingDTO?,
    val utdypendeOpplysninger: Map<String, Map<String, KSGSporsmalSvarDTO>>,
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
    val gradert: KSGGradertDTO?,
    val behandlingsdager: Int?,
    val innspillTilArbeidsgiver: String?,
    val type: KSGPeriodetypeDTO,
    val aktivitetIkkeMulig: KSGAktivitetIkkeMuligDTO?,
    val reisetilskudd: Boolean,
) {
    companion object {
        fun fra(periode: SykmeldingsperiodeDTO): KSGSykmeldingsperiodeDTO =
            KSGSykmeldingsperiodeDTO(
                fom = periode.fom,
                tom = periode.tom,
                gradert = periode.gradert?.let(KSGGradertDTO::fra),
                behandlingsdager = periode.behandlingsdager,
                innspillTilArbeidsgiver = periode.innspillTilArbeidsgiver,
                type = KSGPeriodetypeDTO.fra(periode.type),
                aktivitetIkkeMulig = periode.aktivitetIkkeMulig?.let(KSGAktivitetIkkeMuligDTO::fra),
                reisetilskudd = periode.reisetilskudd,
            )
    }
}

data class KSGGradertDTO(
    val grad: Int,
    val reisetilskudd: Boolean,
) {
    companion object {
        fun fra(gradert: GradertDTO): KSGGradertDTO =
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
        fun fra(type: PeriodetypeDTO): KSGPeriodetypeDTO =
            when (type) {
                PeriodetypeDTO.AKTIVITET_IKKE_MULIG -> AKTIVITET_IKKE_MULIG
                PeriodetypeDTO.AVVENTENDE -> AVVENTENDE
                PeriodetypeDTO.BEHANDLINGSDAGER -> BEHANDLINGSDAGER
                PeriodetypeDTO.GRADERT -> GRADERT
                PeriodetypeDTO.REISETILSKUDD -> REISETILSKUDD
            }
    }
}

data class KSGAktivitetIkkeMuligDTO(
    val medisinskArsak: KSGMedisinskArsakDTO?,
    val arbeidsrelatertArsak: KSGArbeidsrelatertArsakDTO?,
) {
    companion object {
        fun fra(aktivitetIkkeMulig: AktivitetIkkeMuligDTO): KSGAktivitetIkkeMuligDTO =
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
        fun fra(arsak: MedisinskArsakDTO): KSGMedisinskArsakDTO =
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
        fun fra(type: MedisinskArsakTypeDTO): KSGMedisinskArsakTypeDTO =
            when (type) {
                MedisinskArsakTypeDTO.TILSTAND_HINDRER_AKTIVITET -> TILSTAND_HINDRER_AKTIVITET
                MedisinskArsakTypeDTO.AKTIVITET_FORVERRER_TILSTAND -> AKTIVITET_FORVERRER_TILSTAND
                MedisinskArsakTypeDTO.AKTIVITET_FORHINDRER_BEDRING -> AKTIVITET_FORHINDRER_BEDRING
                MedisinskArsakTypeDTO.ANNET -> ANNET
            }
    }
}

data class KSGArbeidsrelatertArsakDTO(
    val beskrivelse: String?,
    val arsak: List<KSGArbeidsrelatertArsakTypeDTO>,
) {
    companion object {
        fun fra(arsak: ArbeidsrelatertArsakDTO): KSGArbeidsrelatertArsakDTO =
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
        fun fra(type: ArbeidsrelatertArsakTypeDTO): KSGArbeidsrelatertArsakTypeDTO =
            when (type) {
                ArbeidsrelatertArsakTypeDTO.MANGLENDE_TILRETTELEGGING -> MANGLENDE_TILRETTELEGGING
                ArbeidsrelatertArsakTypeDTO.ANNET -> ANNET
            }
    }
}

data class KSGSporsmalSvarDTO(
    val sporsmal: String?,
    val svar: String,
    val restriksjoner: List<KSGSvarRestriksjonDTO>,
) {
    companion object {
        fun fra(svar: SporsmalSvarDTO): KSGSporsmalSvarDTO =
            KSGSporsmalSvarDTO(
                sporsmal = svar.sporsmal,
                svar = svar.svar,
                restriksjoner = svar.restriksjoner.mapNotNull(KSGSvarRestriksjonDTO::fraOrNull),
            )
    }
}

enum class KSGSvarRestriksjonDTO {
    SKJERMET_FOR_ARBEIDSGIVER,
    SKJERMET_FOR_PASIENT,
    ;

    companion object {
        fun fraOrNull(restriksjon: SvarRestriksjonDTO): KSGSvarRestriksjonDTO? =
            when (restriksjon) {
                SvarRestriksjonDTO.SKJERMET_FOR_ARBEIDSGIVER -> SKJERMET_FOR_ARBEIDSGIVER
                SvarRestriksjonDTO.SKJERMET_FOR_PASIENT -> SKJERMET_FOR_PASIENT
                SvarRestriksjonDTO.SKJERMET_FOR_NAV -> null
            }
    }
}

data class KSGDiagnoseDTO(
    val kode: String,
    val system: String,
    val tekst: String?,
) {
    companion object {
        fun fra(diagnose: DiagnoseDTO): KSGDiagnoseDTO =
            KSGDiagnoseDTO(
                kode = diagnose.kode,
                system = diagnose.system,
                tekst = diagnose.tekst,
            )
    }
}

data class KSGAnnenFraversArsakDTO(
    val beskrivelse: String?,
    val grunn: List<KSGAnnenFraverGrunnDTO>,
) {
    companion object {
        fun fra(arsak: AnnenFraversArsakDTO): KSGAnnenFraversArsakDTO =
            KSGAnnenFraversArsakDTO(
                beskrivelse = arsak.beskrivelse,
                grunn = arsak.grunn.map(KSGAnnenFraverGrunnDTO::fra),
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
        fun fra(grunn: AnnenFraverGrunnDTO): KSGAnnenFraverGrunnDTO =
            when (grunn) {
                AnnenFraverGrunnDTO.GODKJENT_HELSEINSTITUSJON -> GODKJENT_HELSEINSTITUSJON
                AnnenFraverGrunnDTO.BEHANDLING_FORHINDRER_ARBEID -> BEHANDLING_FORHINDRER_ARBEID
                AnnenFraverGrunnDTO.ARBEIDSRETTET_TILTAK -> ARBEIDSRETTET_TILTAK
                AnnenFraverGrunnDTO.MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND -> MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND
                AnnenFraverGrunnDTO.NODVENDIG_KONTROLLUNDENRSOKELSE -> NODVENDIG_KONTROLLUNDENRSOKELSE
                AnnenFraverGrunnDTO.SMITTEFARE -> SMITTEFARE
                AnnenFraverGrunnDTO.ABORT -> ABORT
                AnnenFraverGrunnDTO.UFOR_GRUNNET_BARNLOSHET -> UFOR_GRUNNET_BARNLOSHET
                AnnenFraverGrunnDTO.DONOR -> DONOR
                AnnenFraverGrunnDTO.BEHANDLING_STERILISERING -> BEHANDLING_STERILISERING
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
        fun fra(arbeidssituasjon: ArbeidssituasjonDTO): KSGArbeidssituasjonDTO =
            when (arbeidssituasjon) {
                ArbeidssituasjonDTO.ARBEIDSTAKER -> ARBEIDSTAKER
                ArbeidssituasjonDTO.FRILANSER -> FRILANSER
                ArbeidssituasjonDTO.NAERINGSDRIVENDE -> NAERINGSDRIVENDE
                ArbeidssituasjonDTO.FISKER -> FISKER
                ArbeidssituasjonDTO.JORDBRUKER -> JORDBRUKER
                ArbeidssituasjonDTO.ARBEIDSLEDIG -> ARBEIDSLEDIG
                ArbeidssituasjonDTO.PERMITTERT -> PERMITTERT
                ArbeidssituasjonDTO.VERNEPLIKTIG -> VERNEPLIKTIG
                ArbeidssituasjonDTO.ANNET -> ANNET
            }
    }
}
