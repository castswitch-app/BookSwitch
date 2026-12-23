# Changelog

## v2.2.0 (beta)
- Bottom navigation bar with full labels (Home / Books / Audio / Wishlist / Discover) — no more truncated tabs on phones; buttons wrap instead of truncating.
- Reader: truly paginated with no scrolling and no clipped text; compact top bar; glued-word spacing fixes.
- Manage chapters: actions first (re-run, detect, online, delete a chapter, clear all with confirmation), chapter count, and a clear-and-re-run prompt when there are too many micro-chapters.
- Wishlist search: Enter/Search key searches instead of adding a new line.
- Connections: raw folder IDs hidden behind friendly labels; duplicate connections merged.
- Metadata cleanup: swapped title/author and study-guide covers corrected (e.g. Cannery Row, The Pearl, Lord of the Flies, Alive).

## v2.1.0 (beta)
- Connections manager: see every Premiumize / Google Drive / local folder connection in one place (Source tab and Settings), with Modify (rename library, change kind/folder, re-pick folder, reconnect Premiumize, edit Drive folder/key), Rescan, and Remove (connection only, or connection + its library items). Your actual cloud/local files are never touched.
- Audiobook info notes (info.txt, description/readme/.nfo, one-page title notes in audio folders) no longer appear as books; their text is used as the audiobook description/narrator where readable. Existing note-books are cleaned up on launch.
- Sleep timer: custom minutes option (1-1440, remembered) plus 5/10/90 min presets; dialog shows time remaining.

## v2.0.0 (beta)
- Home tab, wide split-pane library/detail, cover grid + columns, group by series/authors/narrators.
- Applied silence chapters now show in the player chapter list.

## v1.7.0 (beta) — first public beta
- Online chapter lookup (Audnexus/Audible) now runs automatically on scan and metadata match for single-file audiobooks, applying real chapter names/timings with a toast.
- Fixed "Detect spoken chapters" dialog: Standard (2.5s) / Strict (3.5s) start buttons, background notification.
- Reader: crisper 200ms page turns (Slide/Curl/Off), padded/clipped pages so text never bleeds off-edge.
- Buffering pill clears the moment audio plays; paired-book menu now offers Change/Unlink.
- Study-guide results (BookRags/SparkNotes/summaries) blocked from metadata and covers; stale study-guide covers refreshed.

Expect bugs in this beta — please report them via GitHub Issues or Discord.

## v1.9.0 (beta)
- Metadata match search box with auto-filled keywords; manual cover search + Google Images.
- Audio-folder covers no longer appear as books; included cover used for the audiobook. Source-type scanning.
- Chromebook/mouse reader page turns, keyboard ←/→, Prev/Next buttons.
- Chapter label off-by-one fix; re-run chapter match always available.
- False Paired badge fix (explicit/very-exact pairing only).
- Silence chapter scan truly background, non-modal progress pill.
