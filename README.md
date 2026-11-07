# TV Home

En egen hemskärm för Google TV (testad på TCL, Android TV 14). Byggd med Kotlin och Jetpack Compose for TV.

Den visar en klocka och de appar du valt, högst sex per rad. Under apparna finns
ett dolt kugghjul: första nedåtpilen från nedersta raden visar det, den andra
markerar det (uppåtpil eller Tillbaka döljer det igen). Det öppnar redigeringsläget:
OK lyfter en app, vänster och höger flyttar den, OK släpper den och Tillbaka ångrar
flytten. Nedåtpil väljer papperskorgen under den lyfta appen, och OK tar då bort
appen (efter en fråga). +-kortet lägger till en
app från listan över installerade appar. Bakåtpilen längst ner, eller Tillbaka,
avslutar redigeringen.

## Bygga och installera

1. Slå på utvecklarläge och trådlös felsökning på tv:n.
2. Parkoppla och anslut:
   ```
   adb pair <tv-ip>:<parkopplingsport> <kod>
   adb connect <tv-ip>:<port>
   ```
3. Installera:
   ```
   ./gradlew installRelease
   ```
   Release-bygget är optimerat och märkbart snabbare än `installDebug`. Båda
   signeras med samma debug-nyckel, så de kan ersätta varandra.

Appen hamnar bland tv:ns appar som "TV Home".

## Bildspel från Google Drive

Hemskärmen kan visa ett bildspel i bakgrunden med bilderna i en eller flera
Drive-mappar. Tv:n läser mapparna med ett tjänstekonto i Google Cloud, så den
behöver aldrig logga in och ser bara det du delar med kontot.

1. Skapa ett projekt på [console.cloud.google.com](https://console.cloud.google.com)
   och slå på **Google Drive API** under APIs & Services → Library.
2. Skapa ett tjänstekonto under IAM & Admin → Service Accounts (inga roller behövs).
   Skapa en nyckel för det under Keys → Add key → JSON.
3. Spara nyckeln som `app/src/main/assets/drive-service-account.json`. Filen är
   gitignorerad och får aldrig checkas in.
4. Dela Drive-mappen som Läsare med tjänstekontots e-postadress (`client_email`
   i nyckelfilen). Dela flera mappar om du vill ha flera album.
5. Bygg och installera appen igen.

Lägg till bilder genom att dela dem till mappen, till exempel från Google Photos
med Dela → Drive. Tv:n hämtar ändringar högst var 15:e minut när hemskärmen visas
och sparar bilderna nedskalade, så bildspelet fungerar även utan nät.

## Göra den till hemskärm

Google TV saknar inställning för att byta hemskärm. I stället fångar en
tillgänglighetstjänst i appen Home-knappen och öppnar TV Home. Samma tjänst
öppnar TV Home när tv:n startar, både vid kallstart och när den vaknar ur
standby. Googles hemskärm finns kvar och kommer tillbaka om tjänsten stängs av.

Engångssteg efter första installationen:

```
# TCL blockerar appar som inte får autostarta (samma som "Autostart" i appen Guard)
adb shell appops set io.github.sunckist.tvhome AUTO_START allow

# Slå på tjänsten (eller: Inställningar → Tillgänglighet → "TV Home – Home-knappen")
adb shell settings put secure enabled_accessibility_services io.github.sunckist.tvhome/io.github.sunckist.tvhome.home.HomeButtonService
adb shell settings put secure accessibility_enabled 1
```

Kommandot `settings put` ersätter listan över påslagna tillgänglighetstjänster.
Har du andra tjänster påslagna, lägg till TV Home i listan i stället (separera med `:`).

Simulerade knapptryck (`adb shell input keyevent`) går inte via tjänsten, så testa
Home-knappen med den riktiga fjärrkontrollen.
