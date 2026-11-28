# Spydig

Sjekker at subsumsjonsmeldinger følger det felles JSON-skjemaet for subsumsjoner.

## Hva appen gjør

- Leser alle meldinger med `eventName` `subsumsjon` fra etterlevelsestrømmen og validerer dem mot [JSON-skjemaet for subsumsjoner](https://github.com/navikt/helse/blob/main/subsumsjon/json-schema-1.0.0.json).
- Teller meldinger med feil i metrikken `spydig_validation_errors_total`. Metrikken er merket med appen som sendte meldingen (`kilde`) og Slack-kanalen til teamet som eier den, slik at varsler kan gå til riktig team. Er avsenderen ukjent, brukes `#team-bømlo-alerts`.
- Logger feilene. Hele meldingen logges bare i sikker logg.

## Integrasjoner

- **Mottar** subsumsjoner fra topicen `flex.omrade-helse-etterlevelse`. Flere team sender dit, blant annet Spleis (via spre-subsumsjon), Team Sykmelding og Team Flex.
- **Henter** JSON-skjemaet fra `raw.githubusercontent.com`.
- **Sender** ingenting videre. Resultatet er metrikker og logger.

## Henvendelser

Spørsmål knyttet til koden eller prosjektet kan stilles som issues her på GitHub.

### For NAV-ansatte

Interne henvendelser kan sendes via Slack i kanalen [#sykepenger-værsågod](https://nav-it.slack.com/archives/C019637N90X).
