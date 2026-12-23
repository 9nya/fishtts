# Fish TTS

by scep

I made this mod so I can talk in voice chat without actually talking. You type `/fish heya`, and the people near you hear it in Simple Voice Chat with whatever voice you picked on Fish Audio. If you are in a Simple Voice Chat group, your group hears it too, at any distance.

It's client side only, so other people on the server don't need it. Fabric, for 1.21.x and 26.x.

## Downloads

Grab the jar for your Minecraft version from [Releases](../../releases). There's one jar per version, so you only need one. The name tells you what it's for, so `fishtts-1.0.0+mc26.4.1.jar` is for 26.4.1.

Right now there are builds for these (newest first):

| Minecraft | Jar |
| --- | --- |
| 26.4.1 | `fishtts-1.0.0+mc26.4.1.jar` |
| 26.3 | `fishtts-1.0.0+mc26.3.jar` |
| 26.2 | `fishtts-1.0.0+mc26.2.jar` |
| 26.1.2 | `fishtts-1.0.0+mc26.1.2.jar` |
| 1.21.11 | `fishtts-1.0.0+mc1.21.11.jar` |
| 1.21.10 | `fishtts-1.0.0+mc1.21.10.jar` |
| 1.21.8 | `fishtts-1.0.0+mc1.21.8.jar` |
| 1.21.5 | `fishtts-1.0.0+mc1.21.5.jar` |
| 1.21.4 | `fishtts-1.0.0+mc1.21.4.jar` |
| 1.21.1 | `fishtts-1.0.0+mc1.21.1.jar` |

The `unstable` prerelease gets rebuilt every time I push to main. It has the newest changes, but it might be broken, so don't use it unless you want to test things.

You also need Fabric Loader, Fabric API, Simple Voice Chat and Mod Menu. Get the Mod Menu build for your Minecraft version. The 1.21.x jars need Java 21, the 26.x jars need Java 25.

## Setup

Open Mod Menu, click Fish TTS, then open the settings. Or press **H** in game to open the Fish TTS settings. You can change this key in Options, then Controls, then Key Binds (look under Miscellaneous). Paste your Fish Audio API key and your voice ID and press Save.

Don't have a voice ID yet? Press the **Voices** button next to the Voice ID field. The Voice Library opens in the game, so you don't have to open links on the Fish Audio site. Type in the search box and press Search to find a voice. The list shows public Fish Audio voices. Click the button above the list to switch to **My voices** and see the voices on your own account. Click a voice to pick it, press Back, then press Save. Press **Play** next to a voice to hear a short preview. Previews need your API key in the settings.

You can also paste a voice ID you already have into the Voice ID field, or find it on [My Voices](https://fish.audio/app/my-voices/) and click "Copy Model Id".

There are three toggle buttons under the fields:

- Hear yourself: also plays the audio on your own speakers. Off by default.
- Chat mode sends to chat: what `/fish toggle` does with the stuff you type. Off by default, so in chat mode it speaks your message but doesn't send it to server chat. Turn it on if you want it to do both.
- Only speak when not muted: when you are not in a group and your Simple Voice Chat microphone is muted, other people don't hear your Fish TTS messages. In a group, your group always hears your Fish TTS messages, even when you are muted. On by default. If "Hear yourself" is on, you still hear the message on your own speakers.

All of this is stored in `config/fishtts.properties`. If you don't feel like using the settings screen, just edit that file yourself:

```properties
api_key=sk-fish-...
voice_id=0123456789abcdef0123456789abcdef
hear_self=false
chat_mode_sends_to_chat=false
only_speak_when_unmuted=true
model=s3-pro-free
latency=balanced
```

## Commands

`/fish <message>` speaks your message in voice chat. Other people only hear it when your Simple Voice Chat microphone is not muted. In a group, your group hears it even when you are muted. You can change the mute setting in the settings with the "Only speak when not muted" button.

`/fish toggle` turns chat mode on or off and prints `Toggled!` in green. While chat mode is on, everything you type in chat is read aloud too. If "Chat mode sends to chat" is off, those messages don't get sent to the server, so you can talk without filling up chat. Chat mode turns off when you restart the game.

`/fish model` shows the TTS model. Change it with `/fish model <name>`. The default is `s3-pro-free`, which is free. The other models (`s3-pro`, `drama-3`, `s2.1-pro`, `s2-pro`) use Fish Audio credit from your account, so they need credit on your key.

`/fish quality` shows the quality setting. Change it with `/fish quality <fast|balanced|best>`. `fast` gives the lowest delay. `balanced` is the default. `best` uses normal latency, which gives the most stable speech, but it takes a little longer before it starts.

Messages play one after another so they don't step on each other.

## Groups

Fish TTS works in Simple Voice Chat groups. Join a group like normal, then use `/fish`. Your group hears the message at any distance, even when your microphone is muted. In a normal group, nearby players who are not in the group don't hear it. In an open group, nearby players hear it too. In an isolated group, only the group hears it.

Simple Voice Chat does not play group audio back to you, so turn on "Hear yourself" if you want to hear your own message.

## Building

The 1.21.x builds need Java 21 and Gradle 9.2. The 26.x builds need Java 25 and Gradle 9.9, because they use a newer Fabric Loom that won't run on the older Gradle. So you build one version at a time:

```bash
FISHTTS_TARGETS=v1_21_11 gradle :v1_21_11:build
FISHTTS_TARGETS=v26_4_1 gradle :v26_4_1:build
```

Jars end up in `versions/<project>/build/libs/`. If you leave out `FISHTTS_TARGETS`, Gradle loads all the projects at once, and that only works on Gradle 9.9.

The code is split up a little weirdly because Minecraft keeps moving things around. `src/main/java` is the 1.21.x code. The 26.x code is in `src/26/java`, except the screens, which live in `src/26_1/java` for 26.1 to 26.3 and in `src/26_4_1/java` for 26.4.1, since 26.4.1 changed the screen render method again. `FishVoiceLibrary.java` is the same in `src/main/java` and `src/26/java`. `versions/` has one Gradle project per Minecraft version, and `.github/workflows/build.yml` builds everything and updates the releases.

## License

MIT. See [LICENSE](LICENSE).
