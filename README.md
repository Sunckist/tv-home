# TV Home

En egen hemskärm för Google TV (testad på TCL, Android TV 14). Byggd med Kotlin och Jetpack Compose for TV.

Just nu visar den en klocka och en rad med installerade appar.

## Bygga och installera

1. Slå på utvecklarläge och trådlös felsökning på tv:n.
2. Parkoppla och anslut:
   ```
   adb pair <tv-ip>:<parkopplingsport> <kod>
   adb connect <tv-ip>:<port>
   ```
3. Installera:
   ```
   ./gradlew installDebug
   ```

Appen hamnar bland tv:ns appar som "TV Home".
