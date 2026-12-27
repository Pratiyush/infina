# The `infina` command

Everything the app can do, from any terminal in Infina. Agents use the same command. This list is what `infina help` prints in version 0.9.2.

```
Infina: control this phone's Linux environment

  infina status                  Storage, processes and open terminals
  infina doctor [--fix]          Check Linux for problems, optionally repair them
  infina tools                   List tools with status and size
  infina install [--yes] TOOL..  Install a tool, or update it if installed
  infina remove TOOL..           Remove a tool
  infina projects                 List projects
  infina new NAME|GIT-ADDRESS     Make or clone a project, then open it
  infina open NAME [AGENT..]      Open a project, optionally with claude or codex beside it
  infina open NAME --continue [AGENT..]    Open it and carry on the last conversation
  infina agent [claude|codex] [--project NAME] [--continue]    Go to an agent, or start it
  infina agent prompt "TASK"       Start the default agent on a task
  infina agent conversations [PROJECT]    Earlier conversations. Open one: infina agent AGENT --project NAME --resume ID
  infina agent --send "TEXT"       Carry on with the default agent
  infina skill [list|link]        Skills every agent can use, kept in ~/.skills
  infina agent account list|add|use|remove claude|codex NAME    Work and personal sign-ins
  infina agent stop AGENT PROJECT    End one agent. It can be resumed
  infina agent list | usage       Agents, and how much of each plan is left
  infina default agent [NAME]     Show or choose the default agent
  infina running                  Agents and commands working in projects now
  infina stop NAME                Close a project's terminals
  infina layout AGENT [AGENT]     Editor, agent and shell in this window (short: tdl)
  infina worktree add|list|remove [BRANCH]    Work on two branches at once (short: ga, gd)
  infina clean [--safe|ID..]      See and remove files you no longer need
  infina ssh [NAME]               List servers, or connect and reconnect to one
  infina ssh add NAME USER@HOST [PORT] | key
  infina ssh forward NAME PORT.. | forwards | unforward PORT
  infina notify TEXT              Phone alert, shown only while Infina is in the background
  infina tab new [COMMAND..]     Open a terminal, optionally running a command
  infina tab list|switch N|close N
  infina theme list|current|next|set NAME    One look for the app and terminals
  infina theme install ADDRESS | remove NAME | make "IDEA"    From a Git address, or made by your agent
  infina wallpaper launch|jungle|theme|own|system|plain
  infina font list | set NAME     The typeface. Add your own in ~/.config/infina/fonts
  infina update                   Linux, agents and themes together
  infina phone timer 10m [LABEL] | alarm 07:30 [LABEL] | open ADDRESS or APP | search TEXT
               map PLACE | dial NUMBER | event TITLE | share TEXT | settings wifi
               email ADDRESS SUBJECT TEXT | sms NUMBER TEXT | whatsapp NUMBER TEXT
  infina phone call WHO|NUMBER     Call on loudspeaker, after the user's yes
  infina message WHO|NUMBER "TEXT"  Send a text message, after the user's yes
  infina ask WHO|NUMBER "QUESTION"  Ask by text message, after the user's yes. Answers: infina ask replies
  infina contacts find NAME       Look someone up, if the user allowed it
  infina remind 20m|18:30 TEXT | list
  infina webapp add NAME ADDRESS | list | remove NAME
  infina pet say TEXT|name NAME|show|hide|talk|mute    The parrot on the home screen
  infina font SIZE|+|-|reset     Change text size (8 to 32)
  infina copy                    Copy standard input to the phone's clipboard
  infina show projects|agents|files|tools|system|clean|look|menu|keys|clips|reminders  Open a screen in the app

Resetting Linux needs a tap in the app: infina show system
```

Calls, messages, contact lookups and shares ask you on screen first. A program cannot answer for you.

## Short names

From Omarchy: `a` starts your default agent, `tdl AGENT` opens editor, agent and shell, `ga BRANCH` makes a Git worktree and `gd` removes it.
