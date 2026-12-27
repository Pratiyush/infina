# Skills

A skill is a folder with a `SKILL.md`: short instructions that teach an agent one job. Infina keeps them once, for all agents.

| Agent | How it finds them |
|---|---|
| Codex, OpenCode | Read `~/.agents/skills` by themselves |
| Claude Code | Infina links each skill into `~/.claude/skills` |
| Antigravity | Infina links each skill into `~/.gemini/config/skills` |

`~/.skills` is a short name for `~/.agents/skills`.

## The ones that come with Infina

| Skill | Teaches agents to |
|---|---|
| `infina` | Work inside Infina: its commands, limits and what does not work |
| `phone` | Set timers and alarms, open apps and pages, search, maps, calendar |
| `ask-someone` | Choose between calling, asking and messaging a person |
| `message` | Write an email, text or WhatsApp message |
| `contact-grab` | Find one person in your contacts, if you allow it |
| `settings` | Change Infina's settings, or open the right phone settings page |
| `make-skill` | Write a new skill with you |

## Make your own

Ask your agent: "Make a skill that ...". Or by hand:

1. Create `~/.skills/NAME/SKILL.md`:

   ```
   ---
   name: NAME
   description: What it does. Use when the user asks for ... (the words people really say)
   ---

   # Title

   Short steps, exact commands, and what not to do.
   ```
2. Run `infina skill link`.
3. Start a new conversation.

Keep it under 100 lines. Never put passwords or keys in it. A skill of yours with the same name as a built-in one wins.

**From the internet:** a skill can make an agent run commands, and programs in Infina can read your whole home folder. Read it before you add it.
