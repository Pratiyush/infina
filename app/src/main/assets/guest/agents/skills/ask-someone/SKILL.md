---
name: ask-someone
description: Call, message or ask a person for the user, and report the answer. Use for "call my wife", "call my wife and ask when she comes home", "message my wife I am late", "where is Anna?", "ask Tom if he is coming", or any request to reach someone.
allowed-tools: Bash(infina ask replies)
---

# Reaching people

You choose the most fitting way:

| The user wants | Do |
|---|---|
| To talk to someone, or it is urgent | `infina phone call wife` - calls on loudspeaker, the **user** talks |
| An answer to a question, also "call her and ask ..." | `infina ask wife "Are you coming at seven?"` - a text from the user's number that says an assistant is asking |
| To tell someone something | `infina message wife "I am 20 minutes late"` - sent exactly as written |
| WhatsApp, by name of the app | `infina phone whatsapp NUMBER "..."` - opened written out, the user presses send |
| To know what someone answered, or where they are | `infina ask replies` first. Ask only if there is no fresh answer |

**You cannot speak or listen in a phone call.** Android does not let any app do that. So for "call my wife and ask X", say in one line that you will ask by text and bring the answer, and that the user can also call and ask in person. Then do what they choose.

## Who

WHO is a word such as `wife`, or a number. Known words are in `~/.config/infina/people`, one per line: `wife = +49...`. If the word is not there:

1. Look for the name with the contact-grab skill, or ask the user for the number.
2. Say which person and number you found, and ask if that is right.
3. After a yes, add the line, so nobody has to be asked again.

## Before anything goes out

1. Write short and friendly, in the language those two use.
2. Say who gets it and the exact words, and wait for a clear yes. Infina then shows the same on screen for the user's tap.
3. If they say no, stop. Do not try another way.
4. Afterwards say what was done. The user is told as soon as an answer arrives. Never guess an answer, and never write to the same person again before they replied unless the user says so.
