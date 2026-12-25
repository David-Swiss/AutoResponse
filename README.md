# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1 (Java 25).

## Funktionen

- Deutsches Einstellungs-GUI mit Taste **O**.
- Schreibverzögerung mit variabler, nach Nachrichtenlänge abgestufter Pause; bei deaktivierter Verzögerung wird sofort gesendet.
- Mindest- und Höchstverzögerung direkt im GUI einstellbar; Einstellungen werden gespeichert.
- Eingehender Spielerchat wird erkannt und lokal ausgewertet.
- Lokale Profile für bis zu 200 Spieler mit Interaktionsanzahl und grobem Kommunikationsstil; keine vollständigen Chatverläufe.
- KI-Antworten über Ollama; standardmäßig aktiviert.
- Ollama wird beim Start der Mod automatisch erkannt und – falls installiert, aber nicht aktiv – gestartet.
- Das Modell `qwen2.5:3b` wird automatisch heruntergeladen, wenn es lokal noch fehlt.
- Der Status von Ollama und dem Modell wird im Einstellungs-GUI angezeigt.
- Antworten sind Englisch, kurz und freundlich. Autoresponse gibt sich nicht als menschlicher Spieler aus.
- Standardmäßig nur Antworten auf direkte Erwähnungen; alternativ alle Nachrichten mit Cooldowns und Duplikat-Schutz.
- KI-Verbindung kann im GUI getestet werden.
- Spielerprofile können im GUI gelöscht werden.
- Live-Anzeige der gespeicherten Profile und der ausgehenden Nachrichten-Warteschlange.
- Optionale Wiederverbindung mit maximal drei Versuchen.
- Ausstehende Antworten werden beim Trennen vom Server verworfen.
- GitHub Actions baut die Mod und lädt das JAR als Artefakt hoch.

## Lokale KI einrichten

Die Mod enthält weder das Ollama-Programm noch das KI-Modell. **Ollama muss einmalig separat installiert sein.** Danach startet Autoresponse den lokalen Ollama-Dienst automatisch, prüft das Modell und lädt `qwen2.5:3b` bei Bedarf herunter. Die KI ist standardmäßig aktiviert und nutzt:

- Endpunkt: `http://127.0.0.1:11434/api/chat`
- Modell: `qwen2.5:3b`

Du musst Ollama nicht manuell starten und `ki.aktiv=true` nicht selbst setzen. Autoresponse übernimmt das beim Minecraft-Start. Im GUI lässt sich die Verbindung testen und der Vorbereitungsstatus ablesen. Wenn Ollama nicht installiert oder nicht im PATH bzw. an einem üblichen Installationsort liegt, zeigt die Mod eine entsprechende Fehlermeldung im Log. Der erste Modell-Download benötigt Internet und kann mehrere Minuten dauern.

Standardmäßig antwortet die KI nur, wenn dein Minecraft-Spielername oder `Autoresponse` direkt erwähnt wird. Mit `ki.alle_nachrichten=true` reagiert sie auf alle eingehenden Spielernachrichten; Cooldowns und Duplikat-Schutz bleiben aktiv.

Aus Datenschutzgründen akzeptiert die KI nur HTTP-Endpunkte auf `localhost`, `127.0.0.1` oder `::1`. Chat wird nicht an einen externen Anbieter übertragen.

## Spielergedächtnis

Profile liegen in `config/autoresponse-players.properties`. Gespeichert werden Spielername, Interaktionsanzahl, letzter Kontakt und ein grober Kommunikationsstil. Es werden keine vollständigen Chatverläufe gespeichert. Maximal 200 Profile. Im GUI kann der Profilspeicher geleert werden.

## Wiederverbindung

Die Funktion ist standardmäßig ausgeschaltet. Nach einem Disconnect wartet Autoresponse fünf Sekunden und versucht bis zu dreimal, den zuletzt bekannten Server zu erreichen. Minecraft unterscheidet in diesem einfachen Client-Event nicht zuverlässig zwischen jedem absichtlichen Verlassen und jeder unerwarteten Trennung. Deaktiviere die Funktion, wenn du nicht automatisch zurückverbunden werden möchtest. Server-Zugriffsbeschränkungen oder Bans werden nicht umgangen.

## Grenzen

- Keine Kampf-, Duel- oder PvP-Warteschlangen-Automatisierung.
- Ollama muss einmalig installiert sein; die Mod installiert keine ausführbaren Programme auf dem PC. Der Modell-Download erfolgt danach automatisch über den lokalen Ollama-Dienst.
- Ein erfolgreicher CI-Build bestätigt die Kompilierung, ersetzt aber keinen vollständigen Ingame-Test auf jedem Server.

## Build

Java 25 und Gradle 9.9.0:

```sh
gradle build
```

Das JAR wird unter `build/libs/` erstellt. GitHub Actions stellt das JAR als Workflow-Artefakt bereit.
