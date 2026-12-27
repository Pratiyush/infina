---
name: message
description: Write an email, text message or WhatsApp message for the user and open it ready to send. Use when the user asks to email, mail, text, SMS or message someone.
---

# Email and text messages

1. You need who it is for and what it should say. If the address or number is missing, use the contact-grab skill, or ask. Never guess one.
2. Write it short, in the user's own tone and language.
3. **Confirm first.** Show who it goes to and the full text, and ask "Shall I open this?". Go on only after a clear yes. A change to the text needs a new yes.
4. Open it:
   - Email: `infina phone email "sam@example.org" "Subject" "The text"`
   - Text message: `infina phone sms "+49 151 0000000" "The text"`
   - WhatsApp: `infina phone whatsapp "0151 0000000" "The text"`
   - Other apps: `infina phone share "The text"`. The user picks the app and the person.

   Numbers may be written as at home, such as `0151 2345678` in Germany. The country code is added.
5. Infina also asks the user on screen before opening it, so tell them to look there. If they say no, stop. Do not try another way.
6. Say that it is ready and that **the user presses send**. Nothing is sent by you, so never say it was sent.

Do not put passwords, keys or private files in a message unless the user asked for exactly that.
