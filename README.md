# BookSwitch 📖🎧

**Your books and audiobooks, together in one beautiful library — wherever you store them.**

BookSwitch is a free, independent Android app for people who already own a collection of ebooks and audiobooks and want one elegant place to read, listen, organise and track them. No account, no ads, no hosting — your library stays yours.

> ⚠️ **Beta:** BookSwitch is in active beta. Expect bugs and rough edges, and please report them — [open an issue](../../issues) with your Android version, where your files live (local / Google Drive / Premiumize), and what happened. Screenshots and screen recordings help enormously.

## The problem it solves

Most book/audiobook apps assume you bought everything from their store, or they import your *entire* cloud account into one undifferentiated pile. If your collection lives in folders — your audiobooks in one Premiumize folder, the kids' in another, ebooks in Google Drive, some files on the phone — BookSwitch is built for you:

- **Folder-scoped libraries:** connect *one folder at a time* from **Premiumize** (WebDAV/REST), **Google Drive**, or **local storage**, and name it ("My Audiobooks", "Kids' Books"…). Libraries stay completely separate — family collections never mix.
- **Stream or download:** stream straight from your cloud folder, or download offline copies to save mobile data. The cloud copy remains your backup, so your books are never lost.
- **Read ⇄ Listen sync:** pair an ebook with its audiobook and switch sides mid-book — BookSwitch jumps to the matching chapter/percentage in the other format, both ways.
- **A proper reader:** paginated, Kobo/Google Play Books-style reading with Paper/Sepia/Twilight/OLED themes, typography controls, bookmarks, highlights and in-book search. EPUB, PDF, TXT, MOBI/AZW3, FB2, HTML, RTF and DOCX (DRM-free files).
- **A proper audiobook player:** background playback with lock-screen/notification controls, Bluetooth and Android Auto support, per-book speed memory, sleep timer with fade-out, smart rewind, and chapter tools — embedded chapters, online chapter lookup, silence/spoken-chapter detection, auto-split and manual markers for single-file audiobooks.
- **Automatic metadata & covers:** multi-file audiobooks group by folder into one entry with chapters; titles/authors/covers are matched automatically (Google Books, Open Library, iTunes) with a confidence score, and you can re-match or pick a cover manually.
- **Series, sorting & filters:** automatic + manual series grouping in book order, sort by title/author/series/recent/in-progress, filter pills, mark finished / reset progress.
- **Wishlist & Discover:** search for books you want, keep a wishlist with Hardcover/Goodreads and legal/free links, get recommendations from your authors and reading habits, and track want/reading/finished with star ratings (CSV export/import included).
- **Every screen:** responsive layouts for phone, foldable, tablet and Chromebook (installs as an APK), keyboard/mouse friendly.
- **Backup/restore:** export your library data, series, bookmarks, chapters, progress and settings to JSON.

BookSwitch hosts nothing and sells nothing. Only add books and audiobooks you own or that are public-domain/free — and please support authors by buying their work.

## Download

Grab the latest APK from [Releases](../../releases) and install it (you may need to allow installs from your browser/files app). Android 8.0+.

## Support development

BookSwitch's core is free and never paywalled. If it earns a place on your phone:

- ☕ [Buy Me a Coffee](https://buymeacoffee.com/castswitch) — supporters get beautiful extra themes, priority updates, priority feature requests and early beta builds.
- 💬 [Join the Discord](https://discord.gg/34TxsYAbqy) — help, feedback, beta chat and supporter lounge.
- ⭐ Star this repo and share it with a fellow reader/listener — that genuinely helps.

Everyone can report bugs and request features, supporter or not.

## Roadmap

Planned / under consideration — [request features](../../issues) and vote with 👍:

- ☁️ **More cloud storage:** Dropbox, OneDrive, generic WebDAV servers, and other providers alongside Premiumize and Google Drive.
- 🔐 One-tap Google Drive sign-in (OAuth) folder browsing.
- 📚 Deeper Hardcover/Goodreads sync (progress, shelves).
- 🎙️ Smarter chapter detection and true spoken-chapter transcription.
- 📖 Reading statistics, streaks and yearly wrap-ups.
- 🔊 Text-to-speech for ebooks, and read-along highlighting.
- 🖥️ Wider-screen polish for Chromebook/desktop-style use.

## Sister apps

- [CastSwitch](https://github.com/castswitch-app/CastSwitch) — podcast app that switches between audio and YouTube video at the same timestamp.
- [NewsSwitch](https://github.com/castswitch-app/NewsSwitch) — RSS news reader with a "Find your balance" algorithm mixer.

## Building

Native Android (Java, no Gradle): see `build-apk.sh` (needs JDK 17 + Android SDK build-tools 34; signing keystore/password via `KEYSTORE`/`KEYSTORE_PASS` environment variables).

## Licence

GPL-3.0-or-later — see [LICENSE](LICENSE).
