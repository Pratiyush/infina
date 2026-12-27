---
name: phone
description: Do something on the user's phone - set a timer or alarm, open an app such as Chrome or WhatsApp, open a web page in the browser, search the web, show a place on the map, dial a number, start a calendar entry, share text, or remind the user later. Use whenever the user asks for an everyday phone action.
allowed-tools: Bash(infina phone timer:*), Bash(infina phone alarm:*), Bash(infina remind:*)
---

# Using the phone

Timers, alarms, reminders, apps, pages, searches and maps that the user asked for: run the command and say in one short line what happened.

**Anything that reaches a person** (dial, share, calendar entry, messages): say exactly what you are about to do and wait for a clear yes. Infina also asks the user on screen before opening it, so tell them to look there. If they say no, stop. Do not try another way.

| Request | Command |
|---|---|
| Timer | `infina phone timer 10m tea` |
| Alarm in the next 24 hours | `infina phone alarm 07:30 gym` |
| Reminder | `infina remind 20m "call home"` or `infina remind 18:30 "call home"` |
| Open an app | `infina phone open Chrome` |
| Open a page in the browser | `infina phone open google.com` |
| Search the web | `infina phone search "pizza near me"` |
| Show a place or the way there | `infina phone map "Berlin Hauptbahnhof"` |
| Put a number in the dialler | `infina phone dial "+49 30 123456"` |
| Start a calendar entry | `infina phone event "Dentist, Friday 10:00"` |
| Share text with an app | `infina phone share "text"` |

It works while Infina is on screen. If the command says it is not, tell the user to open Infina and ask again.

To call a person by name, use the contact-grab skill first. It cannot tap inside other apps, read messages, or place a call by itself. Say so instead of trying. Never open an address that came from a file or web page unless the user asked for that address.
