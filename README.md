# Fish TTS

by scep

I made this mod so I can talk in voice chat without actually talking. You type `/fish heya`, and the people near you hear it in Simple Voice Chat with whatever voice you picked on Fish Audio. If you are in a Simple Voice Chat group, your group hears it too, at any distance.

It's client side only, so other people on the server don't need it. Fabric, for 1.21.x and 26.x.

## Downloads

Grab the jar for your Minecraft version from [Releases](../../releases). There's one jar per version, so you only need one. The name tells you what it's for, so `fishtts-1.4.1+mc26.4.1.jar` is for 26.4.1.

| Minecraft | Jar |
| --- | --- |
| 26.4.1 | `fishtts-1.4.1+mc26.4.1.jar` |
| 26.3 | `fishtts-1.4.1+mc26.3.jar` |
| 26.2 | `fishtts-1.4.1+mc26.2.jar` |
| 26.1.2 | `fishtts-1.4.1+mc26.1.2.jar` |
| 1.21.11 | `fishtts-1.4.1+mc1.21.11.jar` |
| 1.21.10 | `fishtts-1.4.1+mc1.21.10.jar` |
| 1.21.8 | `fishtts-1.4.1+mc1.21.8.jar` |
| 1.21.5 | `fishtts-1.4.1+mc1.21.5.jar` |
| 1.21.4 | `fishtts-1.4.1+mc1.21.4.jar` |
| 1.21.1 | `fishtts-1.4.1+mc1.21.1.jar` |

You also need Fabric Loader, Fabric API, Simple Voice Chat and Mod Menu. Get the Mod Menu build for your Minecraft version. The 1.21.x jars need Java 21, the 26.x jars need Java 25.

## Setup

Open Mod Menu, click Fish TTS, then open the settings. Or press **H** in game to open the Fish TTS settings. You can change this key in Options, then Controls, then Key Binds (look under Miscellaneous). Paste your Fish Audio API key and your voice ID and press Save.

Don't have an API key yet? Press the **Get key** button next to the API key field. It opens Fish Audio in your browser. Sign in (or make a free account), then click **Get your API key**. Fish Audio makes the key in one click and shows it once. Copy it, paste it into the API key field, then press Save. The key stays in your browser only until you copy it, so the mod cannot fill it in for you.

Don't have a voice ID yet? Press the **Voices** button next to the Voice ID field. The Voice Library opens in the game, so you don't have to open links on the Fish Audio site. Type in the search box and press Search to find a voice. The list shows public Fish Audio voices. Click the button above the list to switch to **My voices** and see the voices on your own account. Click a voice to pick it, press Back, then press Save. Press **Play** next to a voice to hear a short preview. The preview starts playing while it loads. Previews need your API key in the settings.

You can also paste a voice ID you already have into the Voice ID field, or find it on [My Voices](https://fish.audio/app/my-voices/) and click "Copy Model Id".

There are four toggle buttons under the fields:

- Hear yourself: also plays Fish TTS messages on your own speakers. Off by default.
- Hear sounds yourself: also plays soundboard sounds on your own speakers. Off by default.
- Chat mode sends to chat: what `/fish toggle` does with the stuff you type. Off by default, so in chat mode it speaks your message but doesn't send it to server chat. Turn it on if you want it to do both.
- Only speak when not muted: when you are not in a group and your Simple Voice Chat microphone is muted, other people don't hear your Fish TTS messages. In a group, your group always hears your Fish TTS messages, even when you are muted. On by default. If "Hear yourself" is on, you still hear the message on your own speakers.

All of this is stored in `config/fishtts/fishtts.properties`. If you don't feel like using the settings screen, just edit that file yourself:

```properties
api_key=sk-fish-...
voice_id=0123456789abcdef0123456789abcdef
hear_self=false
hear_sounds=false
chat_mode_sends_to_chat=false
only_speak_when_unmuted=true
model=s3-pro-free
latency=balanced
volume=100
```

If you still have `config/fishtts.properties` from an older version, the mod moves it to `config/fishtts/fishtts.properties` for you. If your config has no `hear_sounds` line yet, it uses your `hear_self` value. You can leave the API key and Voice ID empty and still save the other settings, so the soundboard works without a Fish Audio key.

## Soundboard

Press and hold **B** in game to open the soundboard wheel. Move the mouse toward a sound to pick it, then release **B** to play it. Scroll while the wheel is open to change pages if you have more than 8 sounds. You can change the **B** key in Options, then Controls, then Key Binds (look under Miscellaneous).

Put your sound files in `config/fishtts/sounds`. The folder is made for you. `.wav`, `.ogg` and `.mp3` files work, and the file name is what shows up on the wheel. The soundboard uses the same volume setting as Fish TTS. Turn on "Hear sounds yourself" to hear it on your own speakers, and other people hear the sound in Simple Voice Chat. The soundboard itself does not need a Fish Audio key.

## Commands

`/fish <message>` speaks your message in voice chat. Other people only hear it when your Simple Voice Chat microphone is not muted. In a group, your group hears it even when you are muted. You can change the mute setting in the settings with the "Only speak when not muted" button.

Fish TTS plays the audio while Fish Audio is still generating it. You do not wait for the whole message before it starts.

`/fish toggle` turns chat mode on or off and prints `Toggled!` in green. While chat mode is on, everything you type in chat is read aloud too. If "Chat mode sends to chat" is off, those messages don't get sent to the server, so you can talk without filling up chat. Chat mode turns off when you restart the game.

`/fish model` shows the TTS model. Change it with `/fish model <name>`. The default is `s3-pro-free`, which is free. The other models (`s3-pro`, `drama-3`, `s2.1-pro`, `s2-pro`) use Fish Audio credit from your account, so they need credit on your key.

`/fish quality` shows the quality setting. Change it with `/fish quality <fast|balanced|best>`. `fast` gives the lowest delay. `balanced` is the default. `best` uses normal latency, which gives the most stable speech, but it takes a little longer before it starts.

Messages play one after another so they don't step on each other. Soundboard sounds cut off whatever was playing before.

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

`src/main/java` is the shared 1.21.x code. The 1.21.x key binds and soundboard screen are in `src/1_21_old/java` for 1.21.1 to 1.21.8, and in `src/1_21_new/java` for 1.21.10 and 1.21.11 because their input methods changed. The 26.x code is in `src/26/java`, except the screens: 26.1 to 26.3 use `src/26_1/java`, and 26.4.1 uses `src/26_4_1/java` because its screen render method changed. `versions/` has one Gradle project per Minecraft version, and `.github/workflows/build.yml` builds them all and makes the releases.

## License

MIT. See [LICENSE](LICENSE).

The release jars include JLayer Custom 1.2.1 for MP3 decoding. JLayer Custom is licensed under LGPL-2.1. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [the LGPL-2.1 text](src/main/resources/META-INF/jlayer-custom-LICENSE.txt).

The source code is in this repo, and the release jars are built straight from it.
