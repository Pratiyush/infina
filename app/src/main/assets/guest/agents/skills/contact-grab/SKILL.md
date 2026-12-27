---
name: contact-grab
description: Find someone's phone number or email address in the user's phone contacts by name. Use before calling, texting, WhatsApping or emailing a person the user names, such as "message Anna", "call my wife" or "what is Tom's number".
allowed-tools: Bash(infina contacts find:*)
---

# Finding a contact

1. For "my wife", "mom", "the dentist" and so on, look in `~/.config/infina/people` first. Each line is `word = Name in contacts`. If it is not there, ask who that is once, and add the line.
2. Run `infina contacts find "Name"`. Each result is name, kind (phone or email) and value.
3. One person found: use it. Several people: show the names only and ask which one. Nobody: say so, and ask for the number.
4. **Confirm before using it.** Say the name and what you are about to do, and wait for a clear yes. Infina also asks the user on screen before opening it, so tell them to look there. If they say no, stop. Do not try another way.
5. Then hand over:
   - Call: `infina phone dial "NUMBER"`
   - Text or WhatsApp: use the message skill

If it says looking up contacts is off, tell the user where to turn it on, or ask for the number instead. Do not try another way.

Look up only the person the user named. Never collect several contacts, never save numbers to a file, and never put them in code, commits or web requests.
