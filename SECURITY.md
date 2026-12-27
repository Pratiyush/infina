# Security

## Report a problem

Please report it privately: on GitHub, open the **Security** tab and choose **Report a vulnerability**. Do not open a public issue for it. Say what you did, what happened, and which version you use.

Only the newest version gets fixes. Infina is a beta and has **not had an outside security review yet**.

## What protects you

- Android keeps Infina apart from your other apps. It has no root and no access to your files outside the app.
- Calls, messages, contact lookups and shares need your tap on screen, for every single one.
- Debian packages are checked by Debian's own signatures. The Debian image and PRoot are pinned to exact versions.
- Adding a theme from an address never runs its code.
- Nothing in the app is included in Android backups.

## What does not

- **Programs inside Infina are not walled off from each other.** Any program or agent there can read your projects, SSH keys and agent sign-ins. PRoot is not a security wall.
- They run with the app's own rights. If you allowed calls, texts or contacts, a harmful program could try to use that without the question on screen. Allow them only if you need them, and install only what you trust.
- Agents do what their makers built them to do. Check their own permission settings.
- The beta is signed with a test key.
