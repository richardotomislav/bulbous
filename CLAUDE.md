# CLAUDE.md

This repo has one agent guide: **[AGENTS.md](./AGENTS.md)**. Read it - architecture,
protocol invariants, coding and testing standards, issue tracking and every build command
live there. Nothing is duplicated here on purpose.

Two things worth repeating because they bite on the first command:

- Run Gradle from WSL through `cmd.exe` against the Windows toolchain (WSL's JDK is too new
  for this Gradle line) - the exact command is in AGENTS.md, section 11.
- Desktop packaging needs a full JDK with jpackage; Android Studio's JBR lacks it.
