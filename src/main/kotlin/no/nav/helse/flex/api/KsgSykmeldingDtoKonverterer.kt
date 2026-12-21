package no.nav.helse.flex.api

import no.nav.helse.flex.api.dto.*
import no.nav.helse.flex.sykmelding.Sykmelding
import no.nav.helse.flex.sykmelding.tsm.*
import no.nav.helse.flex.sykmelding.tsm.SporsmalSvar
import no.nav.helse.flex.sykmelding.tsm.values.HelsepersonellKategori
import no.nav.helse.flex.sykmelding.tsm.values.PersonIdType
import no.nav.helse.flex.sykmelding.tsm.values.Sykmelder
import no.nav.helse.flex.sykmeldinghendelse.*

fun Sykmelding.tilKsgSykmeldingDTO(): KSGSykmeldingDTO {
    val grunnlag = sykmeldingGrunnlag
    val norskGrunnlag =
        when (grunnlag) {
            is NorskSykmeldingGrunnlag -> grunnlag
            is UtenlandskSykmeldingGrunnlag -> null
        }
    val sisteHendelse = sisteHendelse()

    return KSGSykmeldingDTO(
        sykmeldingId = sykmeldingId,
        type = grunnlag.type.tilKsgDTO(),
        tiltakArbeidsplassen = norskGrunnlag?.arbeidsgiver?.getTiltakArbeidsplassen(),
        perioder = grunnlag.aktivitet.map(Aktivitet::tilKsgDTO),
        sykmelder = norskGrunnlag?.sykmelder?.tilKsgDTO(),
        pasientskjermbareOpplysninger =
            KSGPasientskjermbareOpplysningerDTO(
                skjermetForPasient = grunnlag.medisinskVurdering.skjermetForPasient,
                medisinskVurdering = grunnlag.medisinskVurdering.tilKsgDTO(),
                utdypendeSporsmal = grunnlag.tilKsgUtdypendeSporsmal(),
                tiltakNAV = norskGrunnlag?.tiltak?.tiltakNav,
                andreTiltak = norskGrunnlag?.tiltak?.andreTiltak,
            ),
        signaturDato = grunnlag.metadata.genDate,
        mottattTidspunkt = grunnlag.metadata.mottattDato,
        status = sisteHendelse.status.tilKsgDTO(),
        validering = validation.tilKsgDTO(),
        arbeidsgiverOrgnummer = sisteHendelse.tilleggsinfo?.finnOrgnummer(),
        arbeidssituasjon =
            sisteHendelse.brukerSvar
                ?.arbeidssituasjon
                ?.svar
                ?.tilKsgDTO(),
    )
}

private fun SykmeldingGrunnlag.tilKsgUtdypendeSporsmal(): List<KSGUtdypendeSporsmalDTO> =
    when (this) {
        is DigitalSykmeldingGrunnlag ->
            utdypendeSporsmal
                .orEmpty()
                .map(UtdypendeSporsmal::tilKsgDTO)
        is NorskSykmeldingGrunnlag ->
            utdypendeOpplysninger
                .orEmpty()
                .values
                .flatMap { gruppe ->
                    gruppe.values
                        .filter { SvarRestriksjon.SKJERMET_FOR_NAV !in it.restriksjoner }
                        .map(SporsmalSvar::tilKsgDTO)
                }
        is UtenlandskSykmeldingGrunnlag -> emptyList()
    }

private fun Tilleggsinfo.finnOrgnummer(): String? =
    when (this) {
        is ArbeidstakerTilleggsinfo -> arbeidsgiver.orgnummer
        is FiskerTilleggsinfo -> arbeidsgiver?.orgnummer
        is UtdatertFormatTilleggsinfo -> arbeidsgiver?.orgnummer
        is ArbeidsledigTilleggsinfo,
        is PermittertTilleggsinfo,
        FrilanserTilleggsinfo,
        JordbrukerTilleggsinfo,
        NaringsdrivendeTilleggsinfo,
        VernepliktigTilleggsinfo,
        AnnetArbeidssituasjonTilleggsinfo,
        -> null
    }

private fun Sykmelder.tilKsgDTO(): KSGSykmelderDTO =
    KSGSykmelderDTO(
        hpr = ids.firstOrNull { it.type == PersonIdType.HPR }?.id,
        helsepersonellKategori = helsepersonellKategori.tilKsgDTO(),
    )

private fun SykmeldingType.tilKsgDTO(): KSGSykmeldingTypeDTO =
    when (this) {
        SykmeldingType.XML -> KSGSykmeldingTypeDTO.XML
        SykmeldingType.PAPIR -> KSGSykmeldingTypeDTO.PAPIR
        SykmeldingType.UTENLANDSK -> KSGSykmeldingTypeDTO.UTENLANDSK
        SykmeldingType.DIGITAL -> KSGSykmeldingTypeDTO.DIGITAL
    }

private fun HelsepersonellKategori.tilKsgDTO(): KSGHelsepersonellKategoriDTO =
    when (this) {
        HelsepersonellKategori.HELSESEKRETAR -> KSGHelsepersonellKategoriDTO.HELSESEKRETAR
        HelsepersonellKategori.KIROPRAKTOR -> KSGHelsepersonellKategoriDTO.KIROPRAKTOR
        HelsepersonellKategori.LEGE -> KSGHelsepersonellKategoriDTO.LEGE
        HelsepersonellKategori.MANUELLTERAPEUT -> KSGHelsepersonellKategoriDTO.MANUELLTERAPEUT
        HelsepersonellKategori.TANNLEGE -> KSGHelsepersonellKategoriDTO.TANNLEGE
        HelsepersonellKategori.FYSIOTERAPEUT -> KSGHelsepersonellKategoriDTO.FYSIOTERAPEUT
        HelsepersonellKategori.SYKEPLEIER -> KSGHelsepersonellKategoriDTO.SYKEPLEIER
        HelsepersonellKategori.HJELPEPLEIER -> KSGHelsepersonellKategoriDTO.HJELPEPLEIER
        HelsepersonellKategori.HELSEFAGARBEIDER -> KSGHelsepersonellKategoriDTO.HELSEFAGARBEIDER
        HelsepersonellKategori.USPESIFISERT -> KSGHelsepersonellKategoriDTO.USPESIFISERT
        HelsepersonellKategori.JORDMOR -> KSGHelsepersonellKategoriDTO.JORDMOR
        HelsepersonellKategori.AUDIOGRAF -> KSGHelsepersonellKategoriDTO.AUDIOGRAF
        HelsepersonellKategori.NAPRAPAT -> KSGHelsepersonellKategoriDTO.NAPRAPAT
        HelsepersonellKategori.AMBULANSEARBEIDER -> KSGHelsepersonellKategoriDTO.AMBULANSEARBEIDER
        HelsepersonellKategori.PSYKOLOG -> KSGHelsepersonellKategoriDTO.PSYKOLOG
        HelsepersonellKategori.FOTTERAPEUT -> KSGHelsepersonellKategoriDTO.FOTTERAPEUT
        HelsepersonellKategori.TANNHELSESEKRETAR -> KSGHelsepersonellKategoriDTO.TANNHELSESEKRETAR
        HelsepersonellKategori.UGYLDIG -> KSGHelsepersonellKategoriDTO.UGYLDIG
        HelsepersonellKategori.IKKE_OPPGITT -> KSGHelsepersonellKategoriDTO.IKKE_OPPGITT
    }

private fun MedisinskVurdering.tilKsgDTO(): KSGMedisinskVurderingDTO =
    KSGMedisinskVurderingDTO(
        hovedDiagnose = hovedDiagnose?.tilKsgDTO(),
        biDiagnoser = biDiagnoser.orEmpty().map(DiagnoseInfo::tilKsgDTO),
        annenFraversArsak =
            when (this) {
                is DigitalMedisinskVurdering ->
                    annenFravarsgrunn?.let {
                        KSGAnnenFraversArsakDTO(
                            beskrivelse = null,
                            grunn = listOf(it.tilKsgDTO()),
                        )
                    }
                is IkkeDigitalMedisinskVurdering -> annenFraversArsak?.tilKsgDTO()
            },
        svangerskap = svangerskap,
        yrkesskade = yrkesskade != null,
        yrkesskadeDato = yrkesskade?.yrkesskadeDato,
    )

private fun Aktivitet.tilKsgDTO(): KSGSykmeldingsperiodeDTO =
    when (this) {
        is AktivitetIkkeMulig ->
            KSGSykmeldingsperiodeDTO(
                fom = fom,
                tom = tom,
                type = KSGPeriodetypeDTO.AKTIVITET_IKKE_MULIG,
                aktivitetIkkeMulig = tilKsgAktivitetIkkeMuligDTO(),
            )
        is Avventende ->
            KSGSykmeldingsperiodeDTO(
                fom = fom,
                tom = tom,
                type = KSGPeriodetypeDTO.AVVENTENDE,
                innspillTilArbeidsgiver = innspillTilArbeidsgiver,
            )
        is Behandlingsdager ->
            KSGSykmeldingsperiodeDTO(
                fom = fom,
                tom = tom,
                type = KSGPeriodetypeDTO.BEHANDLINGSDAGER,
                behandlingsdager = antallBehandlingsdager,
            )
        is Gradert ->
            KSGSykmeldingsperiodeDTO(
                fom = fom,
                tom = tom,
                type = KSGPeriodetypeDTO.GRADERT,
                gradert = KSGGradertDTO(grad = grad, reisetilskudd = reisetilskudd),
            )
        is Reisetilskudd ->
            KSGSykmeldingsperiodeDTO(
                fom = fom,
                tom = tom,
                type = KSGPeriodetypeDTO.REISETILSKUDD,
                reisetilskudd = true,
            )
    }

private fun AktivitetIkkeMulig.tilKsgAktivitetIkkeMuligDTO(): KSGAktivitetIkkeMuligDTO =
    KSGAktivitetIkkeMuligDTO(
        medisinskArsak = medisinskArsak?.tilKsgDTO(),
        arbeidsrelatertArsak = arbeidsrelatertArsak?.tilKsgDTO(),
    )

private fun MedisinskArsak.tilKsgDTO(): KSGMedisinskArsakDTO =
    KSGMedisinskArsakDTO(
        beskrivelse = beskrivelse,
        arsak = arsak.map(MedisinskArsakType::tilKsgDTO),
    )

private fun MedisinskArsakType.tilKsgDTO(): KSGMedisinskArsakTypeDTO =
    when (this) {
        MedisinskArsakType.TILSTAND_HINDRER_AKTIVITET -> KSGMedisinskArsakTypeDTO.TILSTAND_HINDRER_AKTIVITET
        MedisinskArsakType.AKTIVITET_FORVERRER_TILSTAND -> KSGMedisinskArsakTypeDTO.AKTIVITET_FORVERRER_TILSTAND
        MedisinskArsakType.AKTIVITET_FORHINDRER_BEDRING -> KSGMedisinskArsakTypeDTO.AKTIVITET_FORHINDRER_BEDRING
        MedisinskArsakType.ANNET -> KSGMedisinskArsakTypeDTO.ANNET
    }

private fun ArbeidsrelatertArsak.tilKsgDTO(): KSGArbeidsrelatertArsakDTO =
    KSGArbeidsrelatertArsakDTO(
        beskrivelse = beskrivelse,
        arsak = arsak.map(ArbeidsrelatertArsakType::tilKsgDTO),
    )

private fun ArbeidsrelatertArsakType.tilKsgDTO(): KSGArbeidsrelatertArsakTypeDTO =
    when (this) {
        ArbeidsrelatertArsakType.MANGLENDE_TILRETTELEGGING -> KSGArbeidsrelatertArsakTypeDTO.MANGLENDE_TILRETTELEGGING
        ArbeidsrelatertArsakType.ANNET -> KSGArbeidsrelatertArsakTypeDTO.ANNET
    }

private fun UtdypendeSporsmal.tilKsgDTO(): KSGUtdypendeSporsmalDTO =
    KSGUtdypendeSporsmalDTO(
        type = type.tilKsgDTO(),
        sporsmal = sporsmal,
        svar = svar,
        restriksjoner =
            if (skjermetForArbeidsgiver) {
                listOf(KSGSvarRestriksjonDTO.SKJERMET_FOR_ARBEIDSGIVER)
            } else {
                emptyList()
            },
    )

private fun SporsmalSvar.tilKsgDTO(): KSGUtdypendeSporsmalDTO =
    KSGUtdypendeSporsmalDTO(
        type = null,
        sporsmal = sporsmal,
        svar = svar,
        restriksjoner = restriksjoner.mapNotNull(SvarRestriksjon::tilKsgDTOOrNull),
    )

private fun Sporsmalstype.tilKsgDTO(): KSGSporsmalstypeDTO =
    when (this) {
        Sporsmalstype.UTFORDRINGER_MED_GRADERT_ARBEID -> KSGSporsmalstypeDTO.UTFORDRINGER_MED_GRADERT_ARBEID
        Sporsmalstype.UTFORDRINGER_MED_ARBEID -> KSGSporsmalstypeDTO.UTFORDRINGER_MED_ARBEID
        Sporsmalstype.MEDISINSK_OPPSUMMERING -> KSGSporsmalstypeDTO.MEDISINSK_OPPSUMMERING
        Sporsmalstype.HENSYN_PA_ARBEIDSPLASSEN -> KSGSporsmalstypeDTO.HENSYN_PA_ARBEIDSPLASSEN
        Sporsmalstype.BEHANDLING_OG_FREMTIDIG_ARBEID -> KSGSporsmalstypeDTO.BEHANDLING_OG_FREMTIDIG_ARBEID
        Sporsmalstype.UAVKLARTE_FORHOLD -> KSGSporsmalstypeDTO.UAVKLARTE_FORHOLD
        Sporsmalstype.FORVENTET_HELSETILSTAND_UTVIKLING -> KSGSporsmalstypeDTO.FORVENTET_HELSETILSTAND_UTVIKLING
        Sporsmalstype.MEDISINSKE_HENSYN -> KSGSporsmalstypeDTO.MEDISINSKE_HENSYN
    }

private fun SvarRestriksjon.tilKsgDTOOrNull(): KSGSvarRestriksjonDTO? =
    when (this) {
        SvarRestriksjon.SKJERMET_FOR_ARBEIDSGIVER -> KSGSvarRestriksjonDTO.SKJERMET_FOR_ARBEIDSGIVER
        SvarRestriksjon.SKJERMET_FOR_PASIENT -> KSGSvarRestriksjonDTO.SKJERMET_FOR_PASIENT
        SvarRestriksjon.SKJERMET_FOR_NAV -> null
    }

private fun DiagnoseInfo.tilKsgDTO(): KSGDiagnoseDTO =
    KSGDiagnoseDTO(
        kode = kode,
        system = system.tilKsgDTO(),
        tekst = tekst,
    )

private fun DiagnoseSystem.tilKsgDTO(): KSGDiagnoseSystemDTO =
    when (this) {
        DiagnoseSystem.ICPC2 -> KSGDiagnoseSystemDTO.ICPC2
        DiagnoseSystem.ICD10 -> KSGDiagnoseSystemDTO.ICD10
        DiagnoseSystem.ICPC2B -> KSGDiagnoseSystemDTO.ICPC2B
        DiagnoseSystem.PHBU -> KSGDiagnoseSystemDTO.PHBU
        DiagnoseSystem.UGYLDIG -> KSGDiagnoseSystemDTO.UGYLDIG
    }

private fun AnnenFraverArsak.tilKsgDTO(): KSGAnnenFraversArsakDTO =
    KSGAnnenFraversArsakDTO(
        beskrivelse = beskrivelse,
        grunn = arsak.orEmpty().map(AnnenFravarArsakType::tilKsgDTO),
    )

private fun AnnenFravarArsakType.tilKsgDTO(): KSGAnnenFraverGrunnDTO =
    when (this) {
        AnnenFravarArsakType.GODKJENT_HELSEINSTITUSJON -> KSGAnnenFraverGrunnDTO.GODKJENT_HELSEINSTITUSJON
        AnnenFravarArsakType.BEHANDLING_FORHINDRER_ARBEID -> KSGAnnenFraverGrunnDTO.BEHANDLING_FORHINDRER_ARBEID
        AnnenFravarArsakType.ARBEIDSRETTET_TILTAK -> KSGAnnenFraverGrunnDTO.ARBEIDSRETTET_TILTAK
        AnnenFravarArsakType.MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND -> KSGAnnenFraverGrunnDTO.MOTTAR_TILSKUDD_GRUNNET_HELSETILSTAND
        AnnenFravarArsakType.NODVENDIG_KONTROLLUNDENRSOKELSE -> KSGAnnenFraverGrunnDTO.NODVENDIG_KONTROLLUNDENRSOKELSE
        AnnenFravarArsakType.SMITTEFARE -> KSGAnnenFraverGrunnDTO.SMITTEFARE
        AnnenFravarArsakType.ABORT -> KSGAnnenFraverGrunnDTO.ABORT
        AnnenFravarArsakType.UFOR_GRUNNET_BARNLOSHET -> KSGAnnenFraverGrunnDTO.UFOR_GRUNNET_BARNLOSHET
        AnnenFravarArsakType.DONOR -> KSGAnnenFraverGrunnDTO.DONOR
        AnnenFravarArsakType.BEHANDLING_STERILISERING -> KSGAnnenFraverGrunnDTO.BEHANDLING_STERILISERING
    }

private fun Arbeidssituasjon.tilKsgDTO(): KSGArbeidssituasjonDTO =
    when (this) {
        Arbeidssituasjon.ARBEIDSTAKER -> KSGArbeidssituasjonDTO.ARBEIDSTAKER
        Arbeidssituasjon.FRILANSER -> KSGArbeidssituasjonDTO.FRILANSER
        Arbeidssituasjon.NAERINGSDRIVENDE -> KSGArbeidssituasjonDTO.NAERINGSDRIVENDE
        Arbeidssituasjon.FISKER -> KSGArbeidssituasjonDTO.FISKER
        Arbeidssituasjon.JORDBRUKER -> KSGArbeidssituasjonDTO.JORDBRUKER
        Arbeidssituasjon.ARBEIDSLEDIG -> KSGArbeidssituasjonDTO.ARBEIDSLEDIG
        Arbeidssituasjon.PERMITTERT -> KSGArbeidssituasjonDTO.PERMITTERT
        Arbeidssituasjon.VERNEPLIKTIG -> KSGArbeidssituasjonDTO.VERNEPLIKTIG
        Arbeidssituasjon.ANNET -> KSGArbeidssituasjonDTO.ANNET
    }

private fun HendelseStatus.tilKsgDTO(): KSGStatusDTO =
    when (this) {
        HendelseStatus.APEN -> KSGStatusDTO.APEN
        HendelseStatus.AVBRUTT -> KSGStatusDTO.AVBRUTT
        HendelseStatus.SENDT_TIL_NAV -> KSGStatusDTO.SENDT_TIL_NAV
        HendelseStatus.SENDT_TIL_ARBEIDSGIVER -> KSGStatusDTO.SENDT_TIL_ARBEIDSGIVER
        HendelseStatus.BEKREFTET_AVVIST -> KSGStatusDTO.BEKREFTET_AVVIST
        HendelseStatus.UTGATT -> KSGStatusDTO.UTGATT
    }

private fun ValidationResult.tilKsgDTO(): KSGValideringDTO =
    KSGValideringDTO(
        status = status.tilKsgDTO(),
        tidspunkt = timestamp,
        regler = rules.map(Rule::tilKsgDTO),
    )

private fun RuleType.tilKsgDTO(): KSGRegelStatusDTO =
    when (this) {
        RuleType.OK -> KSGRegelStatusDTO.OK
        RuleType.PENDING -> KSGRegelStatusDTO.PENDING
        RuleType.INVALID -> KSGRegelStatusDTO.INVALID
    }

private fun ValidationType.tilKsgDTO(): KSGValideringstypeDTO =
    when (this) {
        ValidationType.AUTOMATIC -> KSGValideringstypeDTO.AUTOMATIC
        ValidationType.MANUAL -> KSGValideringstypeDTO.MANUAL
    }

private fun Rule.tilKsgDTO(): KSGRegelDTO =
    KSGRegelDTO(
        type = type.tilKsgDTO(),
        navn = name,
        valideringstype = validationType.tilKsgDTO(),
        tidspunkt = timestamp,
        begrunnelse =
            when (this) {
                is InvalidRule -> reason.tilKsgDTO()
                is PendingRule -> reason.tilKsgDTO()
                is OKRule -> null
            },
    )

private fun Reason.tilKsgDTO(): KSGRegelBegrunnelseDTO =
    KSGRegelBegrunnelseDTO(
        sykmeldt = sykmeldt,
        sykmelder = sykmelder,
    )
