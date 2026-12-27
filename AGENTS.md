# AGENTS.md

A plain, old-paper Bible for Android and Linux. Read [docs/INTENT.md](docs/INTENT.md) first;
commands and layout are in [CLAUDE.md](CLAUDE.md), current state in [docs/STATUS.md](docs/STATUS.md).

## Principles

- Reason to the cause, make the change, look at the screens. No piles of tests, gates or trackers.
- Keep it simple to use. A new feature has to earn its place on the screen.
- One UI for both platforms, in `shared/`.

## Limits that cannot be undone

- **No copyrighted translations or texts** in the repo or a release. Open ones only.
- **Never lose what someone wrote.** Thoughts, favorites and progress must survive updates; a damaged file stops the app
  and is not overwritten.
- **No account, ads or tracking.** The network is for translations, the user's own sync server and app updates.
- **The signing key and join codes never go into the repo or CI.**
