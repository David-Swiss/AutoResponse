# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1 (Java 25).

## Implemented in the current source

- German settings screen, opened with **O**.
- Adjustable outgoing AI-message delay with a variable pause based on message length.
- Persistent settings in `config/autoresponse.properties`.
- Incoming player-chat listener.
- Per-player local profile: interaction count and a coarse conversation-style label. Full chat transcripts are not stored.
- Optional local AI integration through an Ollama-compatible `/api/chat` endpoint.
- English, concise AI replies that identify themselves as Autoresponse rather than pretending to be a human.
- Mention-only replies by default, with a per-player and global cooldown.
- Optional reconnect to the last known server, with a maximum of three attempts.
- GitHub Actions CI build and JAR artifact upload when compilation succeeds.

## Local AI setup

The mod does not bundle a model. AI is disabled by default and uses a local endpoint:

- Endpoint: `http://127.0.0.1:11434/api/chat`
- Model: `qwen2.5:3b`

Enable `ki.aktiv=true` in `config/autoresponse.properties` after a compatible local service is running. By default, the assistant responds only when a message mentions your Minecraft name or `Autoresponse`. Set `ki.alle_nachrichten=true` to react to all player chat; the cooldowns still apply.

The endpoint is intentionally restricted to localhost/127.0.0.1 so chat is not sent to a remote AI provider.

## Local player profiles

Profiles are stored in `config/autoresponse-players.properties`. They contain player names, interaction counts, last-seen timestamps, and a coarse style label—not complete chat logs. Delete that file to clear the profiles.

## Reconnect behavior

Reconnect is opt-in. After a disconnect event, the mod waits five seconds and tries the last known server, with a maximum of three attempts and increasing delays. Minecraft does not expose a reliable distinction here between every intentional leave and every unexpected disconnect through this simple client event, so manually leaving may also trigger reconnect. Turn the setting off if that behavior is unwanted. It does not bypass server access controls or bans.

## Not included

This mod does not automate sword-PvP duels, combat, or match queues.

## Build

Use Java 25 and Gradle 9.9.0:

```sh
gradle build
```

The JAR is written to `build/libs/`.
