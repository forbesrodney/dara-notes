# CHANGELOG

All notable changes to this project will be documented in this file.

The format is loosely based on both the [Keep a Changelog](https://keepachangelog.com/) and [Conventional Commits](https://www.conventionalcommits.org/) specifications, and adheres to [Semantic Versioning](https://semver.org/).

---

## [1.0.0-rc.2] - 2026-12-02

The second release candidate of Dara Notes: Markdown notes kept in a Git repository
you own, targeting Android, iPhone, iPad, Mac, Windows and Linux (distribution is
still being worked out).

### New

- About box: shows the version, build number and build date, with a link to the
  source on GitHub.
  - Open it by tapping or clicking Dara Notes at the top of the note list, with the
    About button in Settings, or on a Mac from the app menu.
  - It's the easiest way to find this information if you need to report a problem.
- Merge conflicts are easier to see and fix:
  - A new Device name setting in Settings > Repo names this device. It defaults to
    the name set on the device, such as "Pixel 9" or "MacBook Air", and becomes part
    of each commit from that device. It also lets you tell apart devices that share a
    name: Apple only lets apps see the model, so every iPhone shows as iPhone and
    every iPad as iPad.
  - The top of the note list lists the notes with merge conflicts to resolve.
  - Each note with a conflict is marked in the note list.
  - The editor shows which device each version came from, and the merge conflicts
    list fixes each conflict by keeping one version or both.
  - The preview shows each conflict as a box with both versions, each labeled.
  - Notes with a merge conflict stay marked on every device until the conflict is
    fixed.

### Fixed

- iPhone: the top bar no longer slides off the screen while typing.  
  I missed this because I mostly tested with a Bluetooth keyboard, which keeps the
  on-screen keyboard from appearing.

### Changed

- Settings > Repo: the `Discard local copy and re-clone` button is now
  `Discard local copy`. It deletes the notes on this device and goes back to setup,
  where you choose to clone again or start a local repository (clear `Remote URL`
  first for a local one). It's the easiest way to remove every note from a device;
  the repository on your Git host isn't touched.
- Settings > Notes: reworded items for consistency and moved some things around.

### Help and docs

- Help pages reworded to be more accurate and less technical.
- Privacy policy updated to name the developer, mention the new `Discard local copy`
  button and give a new effective date.

## [1.0.0-rc.1] - 2026-11-28

The first release candidate of Dara Notes: Markdown notes kept in a Git repository
you own, targeting Android, iPhone, iPad, Mac, Windows and Linux (distribution is
still being worked out).

### Notes and syncing

- Keep your notes in a Git repository, such as a private one on GitHub, and sync them
  across your devices; or keep them on one device with a local repository
- Sync when you open the app, as you edit, and in the background
- Merge conflicts are handled, and sync errors explain what went wrong and how to fix it
- Works with Foam workspaces: its links, templates, daily notes and settings

### Writing

- A formatting toolbar for headings, bold, italic, lists, checkboxes, links, wikilinks,
  math, footnotes, Mermaid diagrams and code; arrows show when it has more buttons
- Suggestions for notes to link to as you start typing a wikilink (triggered by `[[`)
- Lists continue when you press Enter, and Tab and Shift+Tab indent and outdent
- Keyboard shortcuts with a hardware keyboard: new note, today's note, back, bold, italic,
  strike-through and checking off a task
- Word and line counts below the toolbar
- Checklists that can strike through checked items and add the date they were completed
- Add and remove tags without editing front matter by hand
- Add a table of contents that keeps itself up to date
- Rename and move notes, with every link to them fixed

### Preview

- See a note as Foam and VS Code show it, offline: wikilinks, embedded notes and images,
  Mermaid diagrams, math, footnotes, superscript and subscript
- Check off tasks right in the preview

### Finding and organizing

- Browse notes as a list or by folder
- A graph of how your notes link together
- A calendar of daily notes and of the days notes were edited
- Browse tags, see each note's links and backlinks, and find notes nothing links to and
  links to notes that don't exist yet

### Daily notes and templates

- Today's note in one tap
- Templates, compatible with Foam's, with date and time variables; create and edit them in
  the app

### Checking your writing

- Optional spell checking compatible with VS Code's Code Spell Checker, with downloadable languages
  and your repository's own word lists
- Optional Markdown syntax checking with markdownlint and your repository's configuration, with one-tap
  fixes; ignore a rule in one note or turn it off for the repository

### Sharing

- Share a note as Markdown, PDF or plain text, or print it on the Mac

### Help and privacy

- Help pages built into the app, available offline
- No accounts, no analytics, no ads and no tracking: your notes go only to the Git host you
  choose

<!-- generated by git-cliff -->
