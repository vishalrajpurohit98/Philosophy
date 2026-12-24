# Ashvattha wisdom cards

An illustrated app for learning the Bhagavad Gita, the Upanishads and world philosophy.

- 30 cards with the verse, meaning, story, viewpoints, a practice and a private reflection
- Journey map, picture stories, five sages, a web of ideas and a tree that grows with your reflections
- AI chat about any card, using your own key for Groq, OpenRouter, Google Gemini, Mistral, Cerebras or an OpenAI-compatible service
- Light and dark themes
- Progress saved in the browser, with manual backup and restore

## Run it

Open `site/index.html` in a browser. There is nothing to install or build.

## Deploy

Each push to `main` runs `scripts/check.mjs` and then deploys `site/` to GitHub Pages.
Pages must be switched on once: **Settings > Pages > Build and deployment > Source: GitHub Actions**.

## Change the content

Cards, stories, places and ideas are plain data in the `<script id="data">` block of `site/index.html`.
Run `node scripts/check.mjs` after an edit.

## Privacy

Progress and API keys stay in the reader's browser. A key is stored unencrypted, is sent only to the provider the reader picks and is never part of a backup. Never put a key in this repository.

## Accuracy

The English meanings and stories are paraphrases. Have a knowledgeable reader review them, and the verses, before relying on them.
