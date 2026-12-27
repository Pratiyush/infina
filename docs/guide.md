# Using Infina

## First ten minutes

1. **Install:** download the APK from [Releases](https://github.com/Pratiyush/infina/releases), open it, and allow installs when Android asks.
2. **Open Infina.** Linux is ready in seconds.
3. **Add an agent:** menu **≡ > Tools**, then Claude Code, Codex, OpenCode or Antigravity. The size is shown first. Add **tmux** too, which agents and projects need.
4. **Sign in:** start the agent once and follow its own sign-in.
5. **Make it your home screen, if you like:** **≡ > System > Home screen**. The same button turns it off.

## The home screen

| Do | How |
|---|---|
| See agents, what is running, earlier conversations | Swipe right |
| See live terminals | Swipe left |
| Open an app, a project or a setting | Type it in the bar at the bottom |
| Ask your agent | Type or speak anything longer. It carries on your current conversation |
| Start a new conversation | Type, then tap **In a new conversation** and choose the folder |
| Change the default agent | Tap its name in the bar |

## Agents and folders

Starting an agent asks where it should work. Infina suggests a name from your task. Change it, or tap a folder you have. Everything lives in `~/projects`.

To go back to an earlier conversation: swipe right, tap the project under **Earlier conversations**, tap the conversation.

## Things to say

| Say | What happens |
|---|---|
| "Set a timer for ten minutes", "wake me at 7" | Done at once |
| "Remind me in half an hour to stretch" | Mithu tells you |
| "Open google dot com", "open WhatsApp", "take me to the station" | It opens |
| "Call my wife" | Tap **Yes**, and it calls on loudspeaker |
| "Where is my wife?" | Tap **Yes**. Infina asks by text and tells you the answer |
| "Message my wife I am late" | Tap **Yes**, and it is sent |

These work in English without an agent. The first time, pick the person once and allow it in Android.

## Keys in the terminal

Two rows sit above the keyboard. **Enter** is beside the arrows. Tap **ctrl** or **alt** once for the next key, twice to lock. **pane** jumps to the next part of a project. Pinch to change the text size.

## When something is wrong

| Problem | Do |
|---|---|
| Linux behaves oddly | **≡ > System**, run the health check and tap repair. Or type `infina doctor --fix` |
| Nothing helps | **System > Reset Linux**. Your projects, keys and sign-ins stay, tools must be installed again |
| The phone is full | **System > Clean up**. It never removes unsaved work |
| Android refuses calls or texts | Phone settings > Apps > Infina > three dots > **Allow restricted settings** |
| Android closed Infina | Open it again and resume the conversation |
| Claude Code broke after updating itself | `infina install claude` |
| An answer to your question is not shown | It came as RCS chat or WhatsApp. Only plain SMS is seen so far |

More: [commands](commands.md) · [skills](skills.md) · [all features](features.md) · [privacy](../PRIVACY.md)
