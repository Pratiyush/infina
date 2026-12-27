# Handover

To let any agent carry on with Infina, on a phone or a computer, open the project folder and paste this:

```
You are taking over Infina, an open-source Android home screen for developers with real Linux and coding agents inside.

1. Read AGENTS.md first, then do.md and docs/features.md. If private/STATUS.md exists, read it too: it says where work stopped and what the owner decided.
2. Check the state yourself: git status, git log --oneline -10, and git log origin/main..HEAD for work that is not published. Where a document and the code disagree, trust the code and fix the document.
3. Tell me in a few short lines: which version we are on, what is finished, what is not tested, and the three most important open points. Then suggest the next step and wait for my yes before building something big.

While you work:
- Small, finished pieces. One commit each. Never push, release or change the website without my OK.
- Nothing may call, message or look up a person without my tap on screen.
- Never commit keys, sign-ins, phone numbers, email addresses or anything in private/.
- Say honestly what you tested and how. Not tested is fine, hidden is not.
- Add every new wish to do.md and move finished ones to Done. Keep CHANGELOG.md, docs/features.md and private/STATUS.md current.
- Answer in short, simple words.

If you run inside Infina on a phone: you can read, plan, write and commit, but not build the Android app. Note unbuilt changes in private/STATUS.md so they are built and tested on a computer.
```

## Coming back to the computer

On the phone, commit and write what changed in `private/STATUS.md`. Then either push a branch, with the owner's OK:

```bash
git switch -c phone-work
git push -u origin phone-work
```

or make one file and share it from Infina's Files screen:

```bash
git bundle create ~/infina.bundle origin/main..HEAD
```

`private/` is not in Git, so copy `private/STATUS.md` by hand. Then build and run all tests as described in [AGENTS.md](AGENTS.md).
