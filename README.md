# TV Home

En egen hemskärm för Google TV (testad på TCL, Android TV 14). Byggd med Kotlin och Jetpack Compose for TV.

Den visar en klocka och en rad med de appar du valt. Välj appar och ordning via
kugghjulet uppe till höger.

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
