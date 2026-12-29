# ChessMate AI

Android chess position editor and offline analysis companion.

## Implemented in version 0.2

- Editable 8×8 chessboard with piece placement, captures and undo.
- FEN import/export with side-to-move, castling rights, en-passant target and move counters.
- Bundled Stockfish 18 Lite engine for on-device offline analysis.
- Best-move search, deeper quick-mate search, evaluation and principal variation.
- Best-move squares and arrow overlay on the board.
- Manual move history.
- Android screen-capture permission flow.

## Not implemented yet

- Automatic detection of a chessboard in a screen capture.
- Reliable chess-piece recognition and automatic move tracking.
- Full legal-move validation, complete PGN/SAN history and all special moves in the manual editor.
- A system-wide floating dashboard.

The screen-capture service currently captures frames but does not classify them. The board editor is manual and should not be treated as a legal chess game recorder. FEN positions created by manual edits are intended for analysis and may need correction before use.

## Analysis scope

Stockfish analysis is intended for offline study, puzzles, bot practice and post-game review—not for assistance during live games against people.

## Build

GitHub Actions builds the Android debug APK from pushes to `main`:
https://github.com/studytrans03-tech/ChessMateAI/actions

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for Stockfish licensing information.
