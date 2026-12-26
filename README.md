# Ashvattha wisdom cards

An illustrated app for learning the Bhagavad Gita, the Upanishads and world philosophy.

- 550 short facts on thirteen topics, in one list with search, each shareable as a picture
- 40 cards with the verse, meaning, story, viewpoints, a practice and a private reflection
- Journey map, picture stories, five sages, a web of ideas and a tree that grows with your reflections
- AI chat about any card, using your own key for Groq, OpenRouter, Google Gemini, Mistral, Cerebras or an OpenAI-compatible service
- Light and dark themes
- Progress saved in the browser, with manual backup and restore

## Run it

Open `site/index.html` in a browser. There is nothing to install or build.

## Deploy

Each push to `main` runs `scripts/check.mjs`, builds the website with `scripts/build.mjs` and deploys it to GitHub Pages.
`site/index.html` is one complete file that also works on its own. The build moves its fonts and long texts into files of their own, and adds a service worker so that the site opens quickly and works offline after the first visit.
Pages must be switched on once: **Settings > Pages > Build and deployment > Source: GitHub Actions**.

## Android app

`android/` is a native app written in **Kotlin** with **Jetpack Compose**. It has no web page inside. The **Build APK** workflow tests every screen, builds the app on each push that changes it and opens it on an emulator.

Its words, card pictures and symbols come from `site/index.html`. After you change them there, run:

```
node scripts/export.mjs      # writes the app's text files in android/app/src/main/assets
python3 scripts/scenes.py    # only if a story picture changed
```

**Get the APK:** open the latest run under **Actions > Build APK**, download **ashvattha-apk**, unzip it and open the `.apk` on your phone. Android asks you to allow installs from that source.

**Keep one signing key.** Without your own key, each build is signed with a temporary one, and Android refuses to install it over an older build. Create a key once and keep a safe copy:

```
keytool -genkeypair -v -keystore release.jks -alias ashvattha -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks
```

Then add these under **Settings > Secrets and variables > Actions**. Never commit the key.

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | output of the `base64` command |
| `ANDROID_KEYSTORE_PASSWORD` | the keystore password |
| `ANDROID_KEY_ALIAS` | `ashvattha` |
| `ANDROID_KEY_PASSWORD` | the key password |

**Public release:** with the key in place, push a tag such as `v1.0`. The workflow adds the APK to a GitHub release.

The Android app has three screens: Today, Learn (journey, stories, facts, big questions and all cards) and You (the tree and saved cards). A card shows its short meaning first; “Go deeper” opens the rest.

**Read and to read:** Every card, story and fact has a “Mark as read” button. Opening one does not mark it. The lists show what is still to read, what is read, or both.

**Daily plan:** One card a day for 40 days, one fact a day, or both. A day counts when its reading is marked as read, so a missed day waits. The rules are in `Plan.kt` for the app and in the “daily plan” part of `site/index.html`; both keep the same data, so backups work in either.

**Questions about facts:** Each fact opens with “Ask about this fact” and “Report this fact”. Facts that were checked show their source, listed in `content/facts.mjs`; the others say that they are not checked yet.

**In the app only:** Hinglish text, a daily reminder, a home screen widget, sharing a card as a picture, a reading view and text size. The short Hinglish text is in `content/hinglish.mjs`.

**Longer explanations, full stories and facts** are in `content/deep.mjs`, `content/deep-hinglish.mjs` and `content/facts.mjs`. Short facts are one line each in `content/more-facts.txt`; keep their numbers. Run `node scripts/export.mjs` after a change; it updates the app and the website.

## Change the content

Cards, stories, places and ideas are plain data in the `<script id="data">` block of `site/index.html`.
Run `node scripts/check.mjs` after an edit.

## Privacy

Progress and API keys stay in the reader's browser. The website stores a key unencrypted, and the Android app encrypts it. A key is sent only to the provider the reader picks and is never part of a backup. Never put a key in this repository.

## Accuracy

The English meanings and stories are paraphrases. Have a knowledgeable reader review them, and the verses, before relying on them.
