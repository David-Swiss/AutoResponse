# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1 (Java 25).

## Funktionen

- Deutsches Einstellungs-GUI mit Taste **O**.
- Schreibverzögerung mit variabler, nach Nachrichtenlänge abgestufter Pause; bei deaktivierter Verzögerung wird sofort gesendet.
- Mindest- und Höchstverzögerung direkt im GUI einstellbar; Einstellungen werden gespeichert.
- Eingehender Spielerchat wird erkannt und lokal ausgewertet.
- Lokale Profile für bis zu 200 Spieler mit Interaktionsanzahl und grobem Kommunikationsstil; keine vollständigen Chatverläufe.
- Optionale KI-Antworten über einen lokalen Ollama-kompatiblen `/api/chat`-Dienst.
- Antworten sind Englisch, kurz und freundlich. Autoresponse gibt sich nicht als menschlicher Spieler aus.
- Standardmäßig nur Antworten auf direkte Erwähnungen; alternativ alle Nachrichten mit Cooldowns und Duplikat-Schutz.
- KI-Verbindung kann im GUI getestet werden.
- Spielerprofile können im GUI gelöscht werden.
- Live-Anzeige der gespeicherten Profile und der ausgehenden Nachrichten-Warteschlange.
- Optionale Wiederverbindung mit maximal drei Versuchen.
- Ausstehende Antworten werden beim Trennen vom Server verworfen.
- GitHub Actions baut die Mod und lädt das JAR als Artefakt hoch.

## Lokale KI einrichten

Die Mod enthält kein KI-Modell. Die KI ist standardmäßig deaktiviert und nutzt:

- Endpunkt: `http://127.0.0.1:11434/api/chat`
- Modell: `qwen2.5:3b`

Starte einen kompatiblen lokalen Ollama-Dienst und aktiviere anschließend `ki.aktiv=true` in `config/autoresponse.properties`. Im GUI lässt sich die Verbindung testen.

Standardmäßig antwortet die KI nur, wenn dein Minecraft-Spielername oder `Autoresponse` direkt erwähnt wird. Mit `ki.alle_nachrichten=true` reagiert sie auf alle eingehenden Spielernachrichten; Cooldowns und Duplikat-Schutz bleiben aktiv.

Aus Datenschutzgründen akzeptiert die KI nur HTTP-Endpunkte auf `localhost`, `127.0.0.1` oder `::1`. Chat wird nicht an einen externen Anbieter übertragen.

## Spielergedächtnis

Profile liegen in `config/autoresponse-players.properties`. Gespeichert werden Spielername, Interaktionsanzahl, letzter Kontakt und ein grober Kommunikationsstil. Es werden keine vollständigen Chatverläufe gespeichert. Maximal 200 Profile. Im GUI kann der Profilspeicher geleert werden.

## Wiederverbindung

Die Funktion ist standardmäßig ausgeschaltet. Nach einem Disconnect wartet Autoresponse fünf Sekunden und versucht bis zu dreimal, den zuletzt bekannten Server zu erreichen. Minecraft unterscheidet in diesem einfachen Client-Event nicht zuverlässig zwischen jedem absichtlichen Verlassen und jeder unerwarteten Trennung. Deaktiviere die Funktion, wenn du nicht automatisch zurückverbunden werden möchtest. Server-Zugriffsbeschränkungen oder Bans werden nicht umgangen.

## Grenzen

- Keine Kampf-, Duel- oder PvP-Warteschlangen-Automatisierung.
- KI-Antworten benötigen einen separat laufenden lokalen KI-Dienst.
- Ein erfolgreicher CI-Build bestätigt die Kompilierung, ersetzt aber keinen vollständigen Ingame-Test auf jedem Server.

## Build

Java 25 und Gradle 9.9.0:

```sh
gradle build
```

Das JAR wird unter `build/libs/` erstellt. GitHub Actions stellt das JAR als Workflow-Artefakt bereit.
