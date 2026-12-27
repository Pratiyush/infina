# To do

Everything asked for or suggested, in one place. New ideas go at the bottom of "Next". Finished ones move to "Done" with their version.

## Next

- [ ] Talk mode: a live spoken conversation with the default agent, all on the phone, without ADB. Hold or tap to talk, the agent answers aloud, then it listens again. English, Hindi, German
- [ ] `talk` skill: short spoken answers, no code read aloud, confirm before acting
- [ ] Optional natural voice download: Supertonic 3 (99M parameters, has English, Hindi and German, Open RAIL-M licence, must say it is a machine voice)
- [ ] Antigravity: list every earlier conversation with its title, not only the latest
- [ ] Ask "Continue where you left off?" when Infina comes back after Android closed it
- [ ] Skills screen: see, turn on or off, remove
- [ ] `infina skill add ADDRESS`: install from a link, showing what is inside and warning first
- [ ] Reviewed list of community skills with one-tap install (GitHub version only)
- [ ] More for skills to use: flashlight, volume, media play and pause
- [ ] More starter skills: notes, calendar, Git helper
- [ ] Phone requests in other languages without an agent

## Ideas: calls and messages (exploring, nothing decided)

- [ ] Call helper skill: finds the number and opening hours, writes what to say in German, English or Hindi, puts the number in the dialler
- [ ] An even more natural voice, as an optional download, for German, English and Hindi
- [ ] Answer incoming messages from the bar or the parrot, after the user approves the text (needs notification access)
- [ ] Paused: calls on your own SIM card. Needs ADB, which the owner does not want. First test: dialing worked, but it was a Wi-Fi call and stayed silent (`tools/call`)
- [ ] AI calls without ADB: Infina as its own internet phone (SIP). It then owns the sound, so an agent can speak and listen. Needs a phone account of the user's own and costs money per minute
- [ ] Agents that tap inside other apps. GitHub version only, with approval before anything is sent

## What agents can do on the phone: without and with ADB

ADB is Android's debugging access. The user has to switch it on, and after a restart again. It is far more powerful, so it stays off unless the user wants it, and never goes in the Google Play version.

| Ability | Without ADB (now) | With ADB (planned) |
|---|---|---|
| Timer, alarm, reminder, open apps and pages | Yes | Yes |
| Look up a contact by name | Yes, if allowed | Yes |
| Write a text, WhatsApp or email | Yes, the user presses send | Same |
| Call someone | Opens the dialler, the user presses call | Places the call after a yes |
| Speak and listen in a normal call | No | Yes, on phones that pass the check |
| Switch Wi-Fi, Bluetooth, brightness | Opens the settings page | Switches it directly |
| Tap inside other apps | No | Possible, not planned |

- [ ] A switch "Phone control (ADB)" in System, off by default, with a clear warning. Open question: programs in Infina are not walled off from each other, so an agent could use that access without asking. It must be limited to a short list of actions inside the app first.

## Before a wide launch

- [ ] One real task with a signed-in agent (owner)
- [ ] Security review
- [ ] Other phones, Android 11 to 16, a full day on battery, TalkBack
- [ ] Final signing key, kept and backed up by the owner
- [ ] Google Play version, without the contacts, call and SMS permissions
- [ ] Check that the name "Infina" is free to use (owner)
- [ ] Crash reports, sent only if the user chooses

## Later

- [ ] Android widgets such as weather and calendar on the home screen
- [ ] Community widgets, themes and tools
- [ ] Agents on your computer, live on your phone
- [ ] Shared space for working together
- [ ] Settings per project

## Not possible for a normal Android app

- Switching Wi-Fi or Bluetooth on or off. Infina opens the page, you tap the switch.
- Tapping inside other apps, on the Google Play version.

## Done

- [x] 0.9.1 Call, ask and message people from the home screen or through an agent, on the phone alone
- [x] 0.9.0 WhatsApp and text drafts to a number, with the country code added
- [x] 0.9.0 `contact-grab` skill: agents find one person by name, off until allowed
- [x] 0.9.0 Better parrot voice, with a button to try others
- [x] 0.9.0 Earlier conversations: open the list, tap one, carry on exactly there
- [x] 0.9.0 Messages from the home screen continue with the default agent
- [x] 0.9.0 One skills folder for all agents, with five starter skills, and email and text drafts
- [x] 0.8.1 Clock and battery icons readable on any wallpaper
- [x] 0.8.0 Everyday phrases such as "ten minutes" and "half an hour"

Older versions are in the [changelog](CHANGELOG.md).
