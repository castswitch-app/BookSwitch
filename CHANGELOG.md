# Changelog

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
