# AutoResponse

Clientseitige Fabric-Mod für Minecraft Java 26.4.1 (Java 25).

## Funktionen

- Einstellungs-GUI mit Taste **O**.
- Lokaler KI-Chat-Assistent über Ollama.
- KI im GUI starten und stoppen; beim erfolgreichen Start wird eine Begrüssung gesendet.
- Reaktion auf direkte Erwähnungen oder optional auf jede Spielernachricht.
- Aktive Gespräche können für kurze Zeit mit passenden Rückfragen fortgesetzt werden.
- Begrenzter Gesprächskontext pro Spieler, Cooldowns und Duplikat-Schutz.
- Einstellbare Schreibverzögerung mit Minimum und Maximum.
- KI-Verbindungstest und Ollama-Status im GUI.\n- Auto-updater prüft beim Start GitHub-Releases, lädt neue Versionen automatisch und installiert sie nach dem Schließen des Spiels für den nächsten Start.
- Lokale Profile für maximal 200 Spieler; keine vollständigen Chatverläufe dauerhaft speichern.
- Nach fünf KI-Antworten wird eine öffentliche Umfrage gestellt: „Was I helpful? Yes or No?“
- Umfragen laufen 60 Sekunden; pro Spieler wird je Umfrage höchstens eine Stimme gezählt.
- Ja-/Nein-Stimmen, Prozentwerte, Gesamtstimmen und letzter Abstimmungszeitpunkt werden gespeichert.
- Stimmen werden in einer CSV-Datei protokolliert; die Gesamtwerte stehen in einer Properties-Datei
- Erkennt englische Runden-/Lobby-Meldungen, stellt sich zu Beginn jeder Sword-Runde im Chat auf Englisch vor und sendet nach bestätigtem Rundenende automatisch einmal `/queue Sword`..

## Lokale KI

Ollama muss einmalig separat installiert sein. Danach versucht AutoResponse, den lokalen Dienst zu starten und das Modell bei Bedarf zu laden.

- API: `http://127.0.0.1:11434/api/chat`
- Standardmodell: `qwen2.5:3b`

Die Mod verwendet den lokalen Ollama-Endpunkt und sendet Chatnachrichten nicht an einen externen KI-Anbieter.

## Dateien

Im Minecraft-Konfigurationsordner:
- `autoresponse.properties`: Einstellungen
- `autoresponse-feedback.properties`: gespeicherte Umfrage-Summen und Zeitpunkte
- `autoresponse-feedback-votes.csv`: einzelne Stimmen mit Zeitstempel und Antwort
- `autoresponse-players.properties`: begrenzte Spielerprofile

## Build

Java 25 und Gradle 9.9.0:

```sh
gradle clean test build
```

GitHub Actions führt Tests aus und lädt das JAR nach erfolgreichem Build als Artefakt hoch. Versionierte Tags wie `v0.1.1` erzeugen zusätzlich ein GitHub Release mit `autoresponse-0.1.1.jar`, das der Auto-updater verwendet.

AutoResponse automatisiert den Chat-Assistenten und den erneuten Sword-Queue-Beitritt nach einer erkannten Runde. Es führt keine Kampfaktionen, Bewegungen oder Angriffe aus. Die Erkennung der Servermeldungen ist serverabhängig und muss im Spiel geprüft werden. Sämtliche KI-Nachrichten und Runden-Ankündigungen erfolgen auf Englisch.
