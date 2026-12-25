# Autoresponse

Client-side Fabric mod for Minecraft Java 26.4.1.

## Current repository status

This repository has just been initialized. The first implementation establishes the Fabric build and a reusable message-delay core. It is **not yet the complete autonomous chat/duel mod**.

## Included in this foundation

- Fabric client project targeting Minecraft 26.4.1.
- Java 25 toolchain.
- German properties file at `config/autoresponse.properties`.
- Validated minimum/maximum chat delay settings.
- A serial message queue with varied delays and longer pauses for longer messages.
- A GitHub Actions build workflow.

## Build

Use Java 25 and Gradle 9.8:

```sh
gradle build
```

The mod jar is written to `build/libs/`.

## Delay settings

The file `config/autoresponse.properties` is generated on first launch. Its delay values are in milliseconds.

## Planned modules

The AI provider, chat-history privacy controls, per-player memory, German settings screen, duel-state integration, and reconnect handling still need to be implemented and tested. No API key is bundled in the mod.
