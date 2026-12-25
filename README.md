# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1 (Java 25).

## Implemented

- German in-game settings screen (press **O**).
- Adjustable, persistent outgoing-message delay.
- Incoming player-chat listener.
- Per-player local memory: interaction count and detected conversation style; raw chat is not written to disk.
- Optional local AI connection through an Ollama-compatible HTTP endpoint.
- AI is transparent: the system prompt identifies it as Autoresponse, not as a human player.
- Optional reconnect after an unexpected disconnect, with a retry limit.
- GitHub Actions build artifact.

## Local AI setup

The mod does not bundle a model or send player chat to a cloud provider. The optional AI defaults to disabled and expects a local endpoint:

- Endpoint: `http://127.0.0.1:11434/api/chat`
- Model: `qwen2.5:3b`

Enable `ki.aktiv=true` in `config/autoresponse.properties` after a compatible local model service is running. To reduce unsolicited messages, the default is mention-only: the message must mention your Minecraft name or `autoresponse`. The optional `ki.alle_nachrichten=true` setting changes this behavior.

## Privacy

Player memory is stored locally in `config/autoresponse-players.properties`. It stores player names, interaction counts, and a coarse style label only—not full chat transcripts. Delete that file to clear the local profiles.

## Reconnect

Automatic reconnect is opt-in. It only retries the last server after the client enters the disconnect screen, and stops after three attempts. It cannot bypass server access controls or bans.

## Build

Use Java 25 and Gradle 9.9.0:

```sh
gradle build
```

The JAR is written to `build/libs/`.
