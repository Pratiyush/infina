# To do

Everything asked for or suggested, in one place, in order. Agents: add new wishes here, and move finished ones to "Done" with the version. What already works is in [docs/features.md](docs/features.md).

## Now

- [ ] **See answers that come as RCS chat or WhatsApp.** Today only plain SMS answers are caught, and the first real answer came as RCS. Needs Android's notification access behind a switch, looking only at people who were just asked
- [ ] **Phone control (ADB) switch** in System, off by default. Lets Infina switch Wi-Fi, Bluetooth and brightness, place WhatsApp messages after a yes, and more, without a computer. Proven on an emulator: Infina paired with its own phone and switched Bluetooth and Wi-Fi. Details below
- [ ] **Try a real task with a signed-in agent** on the phone, using the skills (owner)

- [ ] **Keep programs inside Infina from calling or texting on their own.** They run with the app's rights, so the question on screen protects against agents that follow the rules, not against harmful programs

## Next

- [ ] Talk mode: a spoken conversation with the default agent. Tap, talk, the agent answers aloud, then it listens again. English, Hindi, German, all on the phone
- [ ] `talk` skill: short spoken answers, no code read aloud, confirms before acting
- [ ] More natural voice as an optional download: Supertonic 3 (has English, Hindi, German; Open RAIL-M licence; must say it is a machine voice)
- [ ] "Continue where you left off?" when Infina comes back after Android closed it
- [ ] Antigravity: list every earlier conversation with its title, not only the latest
- [ ] Skills screen: see, turn on or off, remove
- [ ] `infina skill add ADDRESS`: install a skill from a link, showing what is inside and warning first
- [ ] More starter skills: notes, calendar, Git helper, call helper (finds number and opening hours, writes what to say)
- [ ] For skills to use: flashlight, volume, media play and pause
- [ ] Phone requests in more languages without an agent. English only today
- [ ] Environment variables and settings per project

## AI voice in phone calls

- [x] Dialing, hearing the other side and understanding yes, no and the answer. Works on the owner's phone with Wi-Fi Calling off
- [ ] Prove that the other side hears the AI. The check from the phone's own side was nearly silent, which may only be the wrong place to record. Next step: call a second phone of the owner's and listen
- [ ] Then move it from the computer into Infina. Needs phone control (ADB)
- [ ] Another way without ADB: Infina as its own internet phone (SIP). Needs the user's own account and costs money per minute
- Rules that stay: it says at once that it is an AI and for whom it calls, asks before recording, keeps nothing without a clear yes, and the user approves number and words before every call

## Phone control (ADB): what it adds

ADB is Android's debugging access. The user pairs once; after a restart it must be switched on again, and it needs Wi-Fi.

| Ability | Without it (now) | With it (planned) |
|---|---|---|
| Timers, reminders, opening apps and pages | Yes | Yes |
| Calling someone | Yes, after a yes | Yes, after a yes |
| Text message | Sent after a yes | Same |
| WhatsApp | Written out, the user presses send | Could press send after a yes. WhatsApp may block accounts for automation |
| Wi-Fi, Bluetooth, brightness | Opens the settings page | Switches it |
| AI voice in a call | No | Possible, once speaking is proven |

- [ ] Before building: programs in Infina are not walled off from each other, so any of them could use this access. It must be limited to a short list of actions, each with a yes on screen, and be easy to switch off

## Community

- [ ] `infina plugin add`, following Omarchy: themes, tools, widgets, agent skills, key rows
- [ ] Reviewed list inside the app, plus adding by link after a strong warning. GitHub version only for anything that runs
- [ ] Ask your agent to build a widget, see it live, submit it to GitHub. Themes and translations: 1 maintainer. Widgets and tools: 2 reviewers and 1 maintainer. "Verified" badge: 5 developers and 1 maintainer
- [ ] Android widgets such as weather and calendar on the home screen
- [ ] More languages by the community

## Before a wide launch

- [ ] Security review, also of calls, texts, contacts and the command socket
- [ ] Final signing key, kept and backed up by the owner. Beta users reinstall once
- [ ] Move projects from the beta to the final version
- [ ] Google Play version, without contacts, calls, SMS and phone control
- [ ] Other phones, Android 11 to 16, a full day on battery, TalkBack, a real keyboard
- [ ] Import and export of files, and SSH to another computer, tried for real
- [ ] Check that the name "Infina" is free to use (owner)
- [ ] Crash reports, sent only if the user chooses
- [ ] A 20-second film, then launch to Omarchy users first

## Later

- [ ] Agents on your computer, live on your phone
- [ ] A shared space for working together
- [ ] Java as an installable tool
- [ ] An iOS companion

## Decided against

- Docker, systemd, root, a desktop or a virtual machine
- An MCP server for calling: the `ask-someone` skill and the `infina` command already do it
- Ads, tracking, a server of our own

## Done

- [x] 0.9.2 Agents ask which folder to work in, with a suggested name · Enter key beside the arrows · AGENTS.md, feature list and this list · guide, commands, skills, security page and handover prompt
- [x] 0.9.1 Call, ask and message people by name, on the phone alone
- [x] 0.9.0 Resume the exact conversation · home messages continue with the default agent · one skills folder for all agents · contact lookup · WhatsApp, text and email drafts · a yes on screen before anything reaches a person · better parrot voice
- [x] 0.8.1 Readable clock and battery icons on any wallpaper
- [x] 0.8.0 Everyday spoken phrases · public beta, website, changelog

Older versions are in the [changelog](CHANGELOG.md).
