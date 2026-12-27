# Bible

A plain, old-paper Bible reader for Android and Linux.

- **Read:** KJV built in; WEB, ASV, YLT, BBE, Webster, Douay-Rheims and Tyndale download on demand. Search.
- **Save:** tap a verse to favorite it, bookmark it or write a thought on it.
- **Gestures:** swipe to turn chapters and class verses, pinch for letter size, double-tap to favorite. Arrow keys on desktop.
- **Daily:** a verse on a theme that drifts over the days and never repeats a verse, a longer reading on the same theme,
  up to six notifications a day, and progress through the whole Bible.
- **Updates itself** from this repo's releases; you tap to install.
- **Class:** memory verses by lesson, practised with full text, first letters, then from memory.
- **Thoughts:** filed as Faith, Constitution or Other. Number the titles (`1. God`) and they stay in order. `John 3:16`, `[[another title]]` and web addresses are links.
- **Sync:** thoughts, through your own server (`server/biblesync.py`).

Translations come from [getBible](https://getbible.net) (CrossWire SWORD modules). Memory-work file format from
[CrossLight](https://github.com/flyboy-byte/crosslight).

On Linux, `java -jar bible-desktop-<version>.jar --notify` shows today's verse; run it from a cron job or systemd timer.

## License

GPL-3.0. Verse topics come from [openbible.info](https://www.openbible.info/topics) (CC BY). The daily notification idea comes from [Bible Notify](https://github.com/BibleNotify/BibleNotify) (GPL-3.0).
