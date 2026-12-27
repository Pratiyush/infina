---
name: message
description: Write an email or text message for the user and open it ready to send. Use when the user asks to email, mail, text, SMS or message someone.
---

# Email and text messages

1. You need who it is for and what it should say. If the address or number is missing, ask. Never guess one or take it from a file without saying so.
2. Write it short, in the user's own tone and language.
3. Open it:
   - Email: `infina phone email "sam@example.org" "Subject" "The text"`
   - Text message: `infina phone sms "+49 151 0000000" "The text"`
   - WhatsApp and others: `infina phone share "The text"`. The user picks the app and the person.
4. Say that it is ready and that **the user presses send**. Nothing is sent by you, so never say it was sent.

Do not put passwords, keys or private files in a message unless the user asked for exactly that.
