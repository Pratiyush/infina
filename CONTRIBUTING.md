# Helping with Infina

You do not need to be an Android developer. These are good first contributions, easiest first.

| Want to | Change | Size |
|---|---|---|
| Fix a wrong or stiff translation | `app/src/main/res/values-LANG/strings.xml` | 5 minutes |
| Add your language | See below | 1 hour |
| Give the parrot a new line | `pet_tips` or `pet_woken` in `values/values.xml` | 5 minutes |
| Share a theme | Your own repository named `infina-NAME-theme` or `omarchy-NAME-theme`, with a `colors.toml` | 30 minutes |
| Add a tool people can install | One small file in `app/src/main/assets/guest/tools/` | 30 minutes |
| Write a skill for all agents | A folder in `app/src/main/assets/guest/agents/skills/`. See [docs/skills.md](docs/skills.md) | 1 hour |
| Teach Infina a phrase | A line in `PhoneTest.kt` or `ReachTest.kt`, then the rule in `Phone.kt` or `Reach.kt` | 1 hour |
| Draw the parrot a costume | Sprites like `res/drawable-nodpi/parrot.png` | An evening |

## Adding a language

1. Copy `app/src/main/res/values/values.xml` to `values-LANG/strings.xml`, such as `values-ta` for Tamil. Keep only the `string`, `plurals` and `string-array` entries, without `app_name`.
2. Translate the text. Keep `%1$s` and `%2$d` exactly as they are, and commands such as `infina theme next` in English.
3. Leave out anything you are unsure of. It appears in English until someone adds it.
4. Open a pull request. Say if you are a native speaker. A second speaker is asked to read it before it is merged.

Shipped now: English, Hindi, German, Spanish, French, Brazilian Portuguese and Simplified Chinese. All except English and Hindi were translated by a local AI model, so corrections from native speakers are especially welcome.

Wanted next: Arabic, Bengali, Indonesian, Japanese, Korean, Marathi, Polish, Russian, Tamil, Telugu, Turkish, Ukrainian, Urdu, Vietnamese.

## Building

See [AGENTS.md](AGENTS.md) for the build steps, where things are, and the rules. It is written for coding agents and works for people too. Open work is in [do.md](do.md).

## Checks

`./gradlew :app:testDevUnitTest :runtime:testDebugUnitTest :app:lintDebug` must pass. On-screen tests: `tools/device-test.sh`, which uses a separate app so your own is not touched.
