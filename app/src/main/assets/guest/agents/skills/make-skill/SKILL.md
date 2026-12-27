---
name: make-skill
description: Create or improve a skill that all agents on this phone can use. Use when the user wants to teach agents something new, save a way of working, or says "make a skill".
---

# Making a skill

A skill is one folder with a `SKILL.md`. All agents on this phone share `~/.skills`.

1. Ask what should trigger it and what a good result looks like, if that is not clear.
2. Pick a short lowercase name with dashes. Do not reuse a name from `infina skill list`.
3. Write `~/.skills/NAME/SKILL.md`:

   ```
   ---
   name: NAME
   description: What it does. Use when the user asks for ... (the words they would really say)
   ---

   # Title

   Short steps, exact commands, and what not to do.
   ```
4. Keep it under 100 lines. Agents always see the description, and read the rest only when it is needed.
5. Try every command in it once. Put longer scripts in the same folder and name them in the text.
6. Run `infina skill link`, then tell the user to start a new conversation to use it.

Never put passwords or keys in a skill. Before saving one from the internet, show the user what it runs.
