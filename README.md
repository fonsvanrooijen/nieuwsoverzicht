# Nieuwsoverzicht – versie 0.1.0

Android-app die de RSS-feeds van een aantal publieke omroepen ophaalt, alleen het nieuws van de afgelopen 24 uur toont en dat per categorie sorteert. Geen afbeeldingen, één regel per bericht: tijd, kop en bron. Tik op een regel om het artikel in de browser te openen.

Gemaakt met hulp van AI (Claude), 14-12-2026.

## Openen en draaien (vanavond)

1. Pak de zip uit naar een map naar keuze.
2. Android Studio → **File → Open** → kies de map `Nieuwsoverzicht`.
3. Laat Gradle synchroniseren. Vraagt Android Studio om de Gradle wrapper of om een upgrade van de Android Gradle Plugin, accepteer dat.
4. Sluit je telefoon aan (USB-foutopsporing aan) of start een emulator, en klik op **Run**.
5. Kijk onderaan het scherm bij **Niet bereikbaar** welke feeds het niet doen. Vooral NRK, BBC en VRT zijn nog niet zelf getest.

Deze versie is in de werkomgeving van Claude **niet gebouwd**: daar is geen Android SDK. De datumverwerking is wel getest tegen de echte datumnotaties van de feeds. Verwacht dus dat de eerste build nog een kleine correctie kan vragen.

## Bronnen en indeling

| Bron | Feed | Categorie | Status test 14-12 |
|---|---|---|---|
| NOS | Binnenland, Politiek | Binnenland | Binnenland werkt; Politiek niet apart getest |
| NOS | Buitenland | Buitenland | niet apart getest (zelfde opbouw als Binnenland) |
| NOS | Economie, Tech, Sport | Economie, Tech, Sport | niet apart getest (zelfde opbouw als Binnenland) |
| VRT NWS | Headlines (Atom) | België en Zwitserland; Economie, Sport, Tech, Buitenland op basis van het label | alleen opgeslagen kopie gezien |
| SRF | Übersicht (1646) | op basis van het adres: Zwitserland, Buitenland, Economie, Sport, Tech | werkt |
| ZDFheute | Nachrichten | op basis van het adres: Duitsland, Buitenland, Economie, Sport; video's overgeslagen | werkt |
| BBC | UK, Business, Technology | Verenigd Koninkrijk, Economie, Tech | niet zelf getest |
| PBS NewsHour | Headlines | VS en Noorwegen; World → Buitenland, Economy → Economie | werkt |
| NRK | Toppsaker | VS en Noorwegen; sport → Sport | niet zelf getest |

Channel 4 is vervangen door BBC (geen RSS-feed gevonden). Aftenposten is vervangen door NRK (betaalmuur niet te herkennen in de feed).

De feeds en indelingsregels staan in `app/src/main/java/nl/vanrooijen/nieuws/Feeds.kt`. Een feed toevoegen of weghalen is daar één regel.

## Hoe het werkt

- Alle feeds worden tegelijk opgehaald bij het openen en met de knop **Vernieuw**.
- Berichten ouder dan 24 uur vallen weg. Er wordt niets opgeslagen, dus oud nieuws verdwijnt vanzelf.
- Bij Atom-feeds (VRT) telt de laatste van de publicatie- en bijwerkdatum, zodat bijgewerkte liveblogs blijven staan.
- Hetzelfde artikel in twee NOS-feeds wordt één keer getoond. Hetzelfde nieuws van verschillende bronnen wordt niet samengevoegd.
- Maximaal 10 berichten per categorie; met **Toon alle** zie je de rest.
- Koppen staan in de oorspronkelijke taal (geen vertaling).
- Licht en donker thema volgen de telefoon.

## Gebruiksvoorwaarden

De NOS staat gebruik van de feeds toe voor niet-commercieel, persoonlijk gebruik, met de kop ongewijzigd en duidelijke bronvermelding. De app voldoet daaraan zolang hij voor eigen gebruik blijft.

## Beveiliging (stand van versie 0.1.0)

- Alleen de machtiging INTERNET; alleen HTTPS (`usesCleartextTraffic="false"`).
- Geen API-sleutels of andere geheimen in de code.
- `allowBackup="false"`; de app slaat geen gegevens op.
- Alleen de startactiviteit is `exported="true"` (nodig voor het startscherm).
- Release-build: R8/minify en resource shrinking aan. Signeren met een eigen keystore via **Build → Generate Signed App Bundle / APK**. Keystore en wachtwoorden horen niet in Git (staan in `.gitignore`).
- Nog te doen vóór de eerste release: Lint draaien (**Analyze → Inspect Code**).

Installeer de APK alleen vanaf je eigen pc en zet daarna **Onbekende apps installeren** weer uit.

## Bekende beperkingen en ideeën voor een volgende versie

- Nog geen eigen app-icoon.
- Geen automatische verversing op de achtergrond.
- De bibliotheekversies zijn een bekende, samenwerkende set van eind 2024; Android Studio stelt nieuwere versies voor. `compileSdk`/`targetSdk` staan op 35 en kunnen naar de nieuwste stabiele versie.
- Eventueel: vertaling van koppen, een instelling om bronnen aan of uit te zetten, BBC Sport toevoegen.
