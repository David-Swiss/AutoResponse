# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1 (Java 25).

## Funktionen

- Deutsches Einstellungs-GUI mit Taste **O**.
- Konfigurierbare Schreibverzögerung mit zufälliger Pause und zusätzlicher Längenkomponente.
- Begrenzte Ausgangswarteschlange; Befehle und mehrzeilige KI-Ausgaben werden nicht als Chat gesendet.
- Mindest- und Höchstverzögerung direkt im GUI einstellbar; Einstellungen werden gespeichert.
- Konservative Erkennung üblicher englischer Servermeldungen für Duellstart, Ergebnis, Lobby und Queue-Bestätigung.
- Chat-Assistent reagiert während eines erkannten Duells auf eingehende Spielernachrichten; außerhalb eines Duells gelten Erwähnungs-/Nachrichten-Einstellungen.
- Kommunikation bleibt Chat-only: keine Angriffe, Bewegung, Klicks oder sonstige Kampfautomatisierung.
- Sendet nach einem erkannten Duellende **einmalig** `/queue sword`, aber erst nach einer eindeutigen Servermeldung zur Lobby-Rückkehr.
- Mehrdeutige Meldungen wie eine allgemeine Erwähnung von „lobby“, „victory“ oder „opponent“ lösen keine Duell-/Requeue-Aktion aus.
- Nach einem Disconnect wird ein ausstehender Requeue zurückgehalten, bis Reconnect und Lobbybestätigung erfolgt sind; ein veralteter Vorgang läuft nach zehn Minuten ab.
- KI-Antworten über Ollama; standardmäßig aktiviert. Ollama wird erkannt bzw. gestartet und das konfigurierte Modell bei Bedarf geladen.
- Das GUI bietet **KI STARTEN / KI STOPPEN**. START aktiviert die lokale KI und sendet automatisch `Hello! How are you?` in den Serverchat.
- Solange START aktiv ist, antwortet die KI automatisch auf eingehende Spielernachrichten, berücksichtigt einen begrenzten Gesprächsverlauf pro Spieler und stellt passende Rückfragen.
- Antworten werden nach der einstellbaren Schreibverzögerung automatisch gesendet. STOP leert die Warteschlange und beendet laufende Umfragen.
- Nach jeweils fünf KI-Antworten startet eine öffentliche Chat-Umfrage: `Was I helpful? Yes or No?`. Spieler antworten direkt im Chat mit `Yes` oder `No`.
- Jede Person kann pro Umfrage einmal abstimmen. Umfragen laufen 60 Sekunden; zwischen zwei Umfragen liegen mindestens fünf Minuten.
- Ja-/Nein-Stimmen, Prozentanteile und Zeitpunkt der letzten Antwort werden im GUI angezeigt. Jede Stimme wird mit Spielername, Antwort und lokalem Zeitstempel in `config/autoresponse-feedback-votes.csv` protokolliert; Summen stehen in `config/autoresponse-feedback.properties`.
- Fehlgeschlagene Ollama-Starts können erneut versucht werden; Modell-/Endpunktänderungen lösen eine neue Prüfung aus.
- KI-Antworten aus einer alten Serversitzung werden nach Serverwechsel verworfen.
- Lokale Profile für bis zu 200 Spieler mit Interaktionsanzahl und grobem Kommunikationsstil; keine vollständigen Chatverläufe.
- Standardmäßig nur Antworten auf direkte Erwähnungen außerhalb eines Duells; alternativ alle Nachrichten mit Cooldowns und Duplikat-Schutz.
- KI-Verbindung kann im GUI getestet werden; Spielerprofile können dort gelöscht werden.
- Optionale Wiederverbindung mit maximal drei Versuchen.
- GitHub Actions baut die Mod und führt Unit-Tests aus, bevor das JAR als Artefakt hochgeladen wird.

## Lokale KI einrichten

Die Mod enthält weder das Ollama-Programm noch das KI-Modell. **Ollama muss einmalig separat installiert sein.** Danach startet Autoresponse den lokalen Ollama-Dienst automatisch, prüft das Modell und lädt `qwen2.5:3b` bei Bedarf herunter.

- Endpunkt: `http://127.0.0.1:11434/api/chat`
- Modell: `qwen2.5:3b`

Der erste Modell-Download benötigt Internet und kann mehrere Minuten dauern. Der Dienst wird ausschließlich lokal angesprochen; Chatnachrichten werden nicht an einen externen Anbieter übertragen.

Die Abstimmungsdaten werden dauerhaft in `config/autoresponse-feedback.properties` zusammengefasst. Jede einzelne Stimme wird zusätzlich mit Spielername, Antwort und lokalem Zeitstempel in `config/autoresponse-feedback-votes.csv` protokolliert. Umfragen laufen 60 Sekunden und haben fünf Minuten Abstand.

## Spielergedächtnis

Profile liegen in `config/autoresponse-players.properties`. Gespeichert werden Spielername, Interaktionsanzahl, letzter Kontakt und ein grober Kommunikationsstil. Es werden keine vollständigen Chatverläufe gespeichert. Maximal 200 Profile. Im GUI kann der Profilspeicher geleert werden.

## Duell-Erkennung und Requeue

Die Erkennung verwendet bewusst konservative, englische Formulierungen. Nach einem eindeutigen Ergebnis wartet die Mod auf eine eindeutige Lobbymeldung und sendet anschließend genau einen `/queue sword`-Befehl. Danach wartet sie maximal 15 Sekunden auf eine Queue-Bestätigung und sendet nicht automatisch erneut.

Server können andere Texte verwenden. Falls der Trainingsserver andere Start-, Ergebnis-, Lobby- oder Queue-Meldungen ausgibt, müssen die Muster in `DuelMessageClassifier.java` ergänzt werden. Der erfolgreiche CI-Build und die Unit-Tests ersetzen keinen vollständigen Ingame-Test auf dem Zielserver.

## Wiederverbindung

Die Funktion ist standardmäßig ausgeschaltet. Nach einem Disconnect wartet Autoresponse fünf Sekunden und versucht bis zu dreimal, den zuletzt bekannten Server zu erreichen. Server-Zugriffsbeschränkungen oder Bans werden nicht umgangen.

## Grenzen

- Die Mod spielt keine Duelle und führt keine Kampfaktionen aus; sie kommuniziert ausschließlich im Chat.
- Ollama muss einmalig installiert sein; die Mod installiert keine ausführbaren Programme auf dem PC.
- Die Servermeldungsmuster sind generisch. Für einen vollständig zuverlässigen Betrieb auf einem konkreten Server müssen dessen exakte Chatmeldungen bekannt sein.
- Ein CI-Build bestätigt die Kompilierung und Unit-Tests, ersetzt aber keinen vollständigen Ingame-Test auf dem Zielserver.

## Build

Java 25 und Gradle 9.9.0:

```sh
gradle test build
```

Das JAR wird unter `build/libs/` erstellt. GitHub Actions stellt das JAR als Workflow-Artefakt bereit.
