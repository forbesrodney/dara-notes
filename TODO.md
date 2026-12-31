<!-- cSpell:ignore markdownlint -->
# TODO

## Before Launch

- [ ] update Google Play Console's screen shots and other app store information
- [ ] Google Play: fill out the developer profile (Manage account > Developer account), the
  public page listing your apps
  - App Store has nothing to fill in: its developer page is built from the account name
    and the published apps
- [ ] finish the 1.0.0 section of `CHANGELOG.md` once Apple approves
  - replace `YYYY-MM-DD` with the release date
  - commit it as `chore(release): 1.0.0` (skipped by `.cliff.toml`, like other chores)
  - `v1.0.0` is already tagged and pushed, on the commit Apple's build came from
  - make the GitHub release: `gh release create v1.0.0 --latest`, with the 1.0.0 section as
    its notes (`dictionaries` shows as Latest until then, being the only release)

## After Launch

- [ ] list on <https://markdownlist.com/submit>
- [ ] list on <https://markdown.org/apps/>
- [ ] list on <https://www.markdowntools.com/directory>
- [ ] post on reddit - r/Markdown, r/PKMS, ...
- [ ] GitHub releases with the desktop builds, made by CI: pushing a version tag such as
  `v1.0.0` builds the Windows, Linux and macOS packages and attaches them to that tag's
  release; prerelease tags (`v1.0.0-rc.2`, `v1.1.0-beta.1`) start nothing
  - trigger on `tags: ['v*', '!v*-*']` (GitHub applies the patterns in order, so the `!`
    one excludes any tag with a prerelease part)
  - `desktop.yml` builds the .msi, .deb and .rpm today, but only from the Actions tab, and
    leaves them as run artifacts; run it on tag pushes too and upload them to the release
  - the macOS .dmg is built, signed and notarized locally by `scripts/macos-release.sh`;
    building it in CI needs the Developer ID certificate and notarization credentials as
    repository secrets (or keep building it locally and upload it with
    `gh release upload`)
  - the release notes come from `scripts/changelog.sh notes`
  - make it a draft release, to check and publish by hand
  - `v1.0.0` was pushed before this, so its tag won't start a build; add a version box to
    the Actions tab run for it (also handy for retrying a failed build)
  - leave the version out of the attached files' names (`dara-notes-windows-x64.msi`), so
    links to the newest one never change:
    `https://github.com/forbesrodney/dara-notes/releases/latest/download/<file>`
  - mark each new version as Latest when publishing it, or those links look in the wrong
    release
- [ ] download buttons on the Dara Notes web page, once the release has the files
  - Windows: straight to the `.msi`
  - Linux: to the release page, since there are four files (`.deb` and `.rpm`, each for
    x86-64 and ARM64)
  - macOS: keep the Mac App Store badge as the main choice, with a small link to the `.dmg`
    under it
- [ ] EU Digital Services Act: both stores are set to non-trader (App Store Connect:
  Business > Agreements > Compliance; Play Console: Manage account > Developer account >
  About you); switch to trader if Snakepit Software is ever registered (DBA, LLC) or the app
  ever earns money (a tip jar counts), and use a mailbox and virtual phone number, not home,
  since a trader's address and phone are public in the EU
- [ ] App Store: fill in App Accessibility (sidebar, under App Store) for iPhone, iPad and
  Mac; it opens only once the app is on the store
  - tick Dark Interface and Differentiate Without Color Alone
  - add others (Larger Text, VoiceOver, Voice Control and so on) only after testing them
  - an Accessibility URL is optional; add one if the website gets an accessibility page

## Known Issues

- iOS: with a hardware keyboard, a dialog with a text field (New note, Rename, Move, template
  names, Add a tag) takes two Esc presses to close; the first only drops the field's focus
  - the first Esc never reaches the app's code (no key event, no Back event); the second
    becomes Back, which closes the dialog
  - Compose shows dialogs in their own view controller (`ComposeLayersViewController`), and
    something in UIKit or Compose's iOS text input takes that first Esc there; in the editor,
    Esc goes Back on the first press
  - closing the dialog when its field loses focus would work, but would also close it at the
    wrong times (switching apps); check again after Compose updates
- iOS: with a hardware keyboard, Up and Down arrows skip empty lines (fix after the current
  build clears Apple's review)
  - the test note (each `.` is an empty line; the last one is where the note ends):

    ```markdown
    # blah
    .
    * wtf
    * ffff
    .
    .
    ffxxff     ffff       dddd
    .
    .
    ```

  - Down: from the middle of the `ffxxff` line, Down almost always skips the first empty
    line and lands at the start of the last one
  - Up: from the empty last line, Up often jumps to the start of the very first line
    (`# blah`), past everything in between
  - everywhere else in the note, including the empty lines after `* ffff`, Up and Down move
    a line at a time, so it seems tied to the empty lines at the end of the note
  - only iOS does it: the same note on macOS and Android moves a line at a time (Windows and
    Linux not tried, but they share the macOS desktop code)
- a brief flash when a new view opens (a note, the preview, Settings and so on), before the
  view draws
  - check which platforms and which views do it, and what shows in the flash (a blank or
    wrongly colored frame, or the old view)
  - on the desktop, the preview's first draw in the JavaFX web view flashed before; that may
    be one cause, but not all of them
- Desktop: opening a web view (the preview or the graph) sometimes shows an error dialog,
  "performMeasureAndLayout called during measure layout", and the app quits when it's
  dismissed; can't be made to happen on purpose yet
  - 2026-12-03, Windows 11 ARM VM (VMware Fusion), the x86-64 `.msi` under emulation:
    the first preview after launch; the preview still appeared behind the dialog; later
    first previews, including the same note, opened fine (about 1 in 4)
  - 2026-12-03, Ubuntu ARM64 VM on the same Mac, the native `linux-arm64` build: several
    launches with no error on the preview, which also opened much faster than on Windows;
    then the same error when opening the graph
  - so it isn't Windows-only or caused by emulation; both views are a JavaFX web view in a
    Compose `SwingPanel` (`ui/src/jvmMain/.../PlatformViews.jvm.kt`), the likeliest suspect;
    never seen on macOS so far
  - the message comes from Compose (layout started again while one was running); the
    dialog shows no stack trace
  - next: on Linux, start the app from a terminal (`/opt/dara-notes/bin/Dara\ Notes`), which
    may print the stack trace when it happens; otherwise add a crash log (the stack trace
    written to a file in the app's data folder)
- markdownlint complains about a wikilink with an alias until the note has been to Preview
  and back
  - to reproduce: create a note, add a wikilink with an alias (`[[note|alias]]`), and
    markdownlint complains; go to Preview, then Edit again, and the complaint is gone
  - likely cause: Foam's link definitions at the end of the note are only updated on going to
    Preview or leaving the note (`refreshToc` and `tidied` in `EditorScreen.kt`), but
    markdownlint checks the text as typed
    - a link that already has its definition (`[note]: note.md "Note"`) and then gets an
      alias needs a new one (`[note|alias]: ...`); until Preview swaps them, the old one is
      reported as MD053, "Unused link or image reference definition"
    - removing or changing any wikilink that has a definition should do the same
  - not confirmed: a new alias link in a note with no definitions yet passes markdownlint's
    default rules, so note which rule (MD number) the app shows next time
    - MD012 (blank lines at the end of the note) also goes away after Preview, with or
      without an alias
    - MD052 (missing definition) would fit too, but only with `shortcut_syntax` turned on in
      the markdownlint config
  - possible fix: give markdownlint the text with its definitions brought up to date
    (`withLinkReferences`), without changing the note being typed; the lines above the
    definitions keep their numbers, but issues in the definitions themselves, and Fix all,
    need care
- editor: when a selection covers several lines, the blank lines in it look unselected
  - wanted: a small highlight at the start of each selected blank line, the same color as the
    rest of the selection
  - Compose's text field draws the selection (the app doesn't), and only behind characters, so
    a line with none gets nothing; the blank lines are still part of the selection
  - possible fix: draw it ourselves behind the text field in `EditorScreen.kt`: for each empty
    line in the selection, a block about one character wide, placed with the saved
    `textLayout`, in the theme's selection color (`LocalTextSelectionColors`)
  - seen on macOS; check the other platforms, and that the fix doesn't draw twice on any that
    already show blank lines
- macOS desktop app (and probably Windows/Linux) can be jumpy when scrolling

## Future Ideas/Work

Not all of these will become reality.

- Package managers, ordered by how many new people might find the app there (rules checked
  2026-12-29); all but the first need the desktop release workflow (see After Launch)
  - [ ] Homebrew on macOS, from our own tap (a GitHub repository with a cask file); little
    work, and gives Mac users a one-line install, but people won't find the app through it
    - needs only the notarized `.dmg` on a GitHub release
    - users have to trust a tap that isn't Homebrew's own; put the command in the instructions
    - the App Store and `.dmg` versions keep notes in different folders, so say in the
      instructions to sync before switching
  - [ ] Snap: Ubuntu's App Center searches the Snap Store
    - access to saved passwords isn't connected automatically, so saving the access token
      could fail until the user allows it; solve this first
  - [ ] AUR (Arch Linux): a `PKGBUILD` that installs our prebuilt package, named
    `dara-notes-bin`; must be kept up to date with each release
  - [ ] Flathub: shown in many Linux app stores, but the hardest to get into
    - must build from source with no network access, and very new apps are generally turned
      down, so wait until the app has some history
    - AI-generated code must be disclosed, and reviewers can reject the app over it
    - the manifest and the submission can't be AI-assisted at all, so write those by hand
    - https://docs.flathub.org/docs/for-app-authors/requirements
  - [ ] Homebrew's official list, which `brew search` covers: normally takes 75 stars, 30
    forks or 30 watchers, or 225, 90 or 90 if we submit it ourselves
    - after launch, ask for stars in the README
  - [ ] for easy installs and updates; people have to know about the app already
    - Fedora and Red Hat: COPR, Fedora's free hosting for outside packages
      - doesn't require Fedora's packaging guidelines, only licenses Fedora allows (check the
        bundled Java runtime and JavaFX too)
      - first check that repackaging our prebuilt `.rpm` is allowed; the rules don't say
    - Ubuntu and Debian: our own signed apt repository
      - needs a signing key, kept safe and backed up
      - the `.deb` is probably over GitHub's 100 MB file limit, so keep it on GitHub Releases
        and host only the index elsewhere
    - Homebrew on Linux, from our tap; needs an AppImage, which we don't build yet
  - not realistic: Debian's and Fedora's own repositories; Debian needs every library already
    in Debian, and Fedora needs everything built from source
- iOS
  - [ ] let `scripts/ios-run.sh` install on a paired iPhone too (USB or Wi-Fi), so testing on a
    device doesn't need Xcode open: build for the device with automatic signing
    (`xcodebuild -allowProvisioningUpdates`), then `xcrun devicectl device install app` and
    `device process launch`; pick the phone by name, or the first paired one
- Windows
  - [ ] properly sign build
  - [ ] add to Microsoft Store
- General
  - [ ] About box, after the first version
    - a button that copies the version, platform and OS version, for bug reports
      - maybe also one that starts an email to support with that information at the top
        (a `mailto:` link with a subject and body); with no email app set up, the link does
        nothing or shows an error, so fall back to copying it and saying so
      - or one that opens a new GitHub issue with it filled in (`issues/new?body=...`)
      - maybe also the kind of repository ("GitHub, private repository", "local only") and
        the last sync error; a GitHub issue is public, so nothing that identifies the user
      - for the sync error, use the app's own explanation of it (or its error kind), not the
        raw Git or HTTP text, which can hold remote URLs with the account and repository
        names (sometimes a token), local paths with the user's name, commit authors' names
        and email addresses, and note file names
    - a link to the product page, once the website is rewritten without donations
    - maybe the open source licenses of the libraries the app uses
  - [ ] desktop crash log, always on (an opt-in setting would miss the first crash, which is
    usually the one that matters); first wanted for the web view error in Known Issues
    - on an unexpected error, write the stack trace, time, version and build to
      `crash.log` in the app's data folder, then show the error dialog as now (Compose's
      default dialog shows only the message, and nothing reaches the terminal); keep the
      newest few crashes, not an ever-growing file
    - show it in the About box when one exists: where the file is, with *Copy* and
      *Delete* (next to the copy-version-info button above), not in Settings
    - the trace can hold local paths with the user's name; say so where it's copied, since
      a GitHub issue is public
    - PRIVACY.md says no crash reporting: still true (the file never leaves the device
      unless the user sends it), but mention the file there
    - Android and iOS already get crash reports from Play Console and TestFlight; add the
      log there too only if those miss something
    - Settings tabs: if Settings ever needs more than its four tabs, switch the tab row to
      `PrimaryScrollableTabRow`, which scrolls like the editor's toolbar
  - [ ] connect a local-only repository to a Git host without losing its notes; today adding
    a URL means *Discard local copy*, which deletes them
    - first: the remote is empty (the usual case: tried the app locally, then made a new
      repository to sync): add it as `origin` and push; notes, history and edit dates all
      survive, and nothing can conflict
    - then: the remote already has notes: merge the two with
      `--allow-unrelated-histories`, which keeps both histories
      - with no common history, a same-named file with different content would become one
        conflict covering most or all of the note, so never let Git conflict: before
        merging, rename the local copy (`ideas (from Pixel).md`) and fix links to it, as
        Rename does
      - identical files merge cleanly as they are; files on one side only just combine
      - `Index.md` will usually collide and get renamed too; tidy it by hand afterward
    - check whether JGit and libgit2 both allow merging unrelated histories
  - [ ] edit the repository's settings files in the app, so changing them doesn't need VS Code:
    `.vscode/settings.json` (Foam and `cSpell.*`), `cspell.json` and the markdownlint config
    (`.markdownlint.json`, `.jsonc`, `.yaml`, `.yml`, `.markdownlint-cli2.*`); see
    docs/foam-settings.md for what the app reads from each
    - first: a plain text editor for them, e.g. *Repository settings files* in Settings > Repo
      (and an *Edit* link beside each file in the help page), listing the ones that exist and
      offering to create the usual ones that don't
      - a JSON editor rather than plain text, since nearly all of them are JSON (with
        comments, as VS Code allows): monospace, syntax coloring, Enter keeps the indent and
        indents after `{` or `[`, typing a closing bracket outdents it; no formatting toolbar,
        preview, spelling or markdownlint
      - checks the file on save and shows the line of an error, so a typo doesn't quietly
        turn off the repository's lint or spelling settings
      - markdownlint's YAML configs (`.yaml`, `.yml`) are the only non-JSON ones; edit those as
        plain text with just the check on save, or leave them to VS Code
    - later, if the text editor isn't enough: forms for the common parts, changing only what
      was edited so comments and formatting survive (as *Add to dictionary* and *Turn off
      MD013* already do)
      - word lists (`words`, `ignoreWords`, `flagWords`): add, remove, sort
      - markdownlint rules: each rule with its description, on or off, and its options
      - Foam settings the app uses (daily note folder and so on)
    - the point is non-developers on phones and tablets, who have no VS Code there; the
      desktop could also offer *Open in external editor* (the system's editor for .json and
      .yaml), cheap but desktop only, and with no check on save
    - either way, warn when a settings file can't be read, wherever it was edited (VS Code,
      an external editor, GitHub's website): today a typo makes the app treat the file as
      empty without a word (FoamConfig's `vscode`, and CSpell.kt likewise; check what
      markdownlint does with a broken config, which LintModel.kt passes it as it is), so the
      repository's settings quietly stop applying; e.g. a line in the sync
      status or Settings naming the file and the line of the error
    - not: showing dotfiles in the note list; it would show `.git` and `.obsidian` clutter, and
      opening any file as text invites editing things the app doesn't understand
  - [ ] ability to encrypt the repo with PGP keys, compatible with git-remote-gcrypt (roughly 4-6 weeks)
    - only the remote is encrypted (packs plus an encrypted manifest); the local repo stays plain,
      so merging, history and edit dates work as now
    - Foam still works for anyone who clones with `git clone gcrypt::<url>` (git-remote-gcrypt and GnuPG);
      the repo is unusable only without the key
    - per-file encryption (git-crypt) ruled out: leaks file names (note titles) and history,
      and every concurrent edit becomes a whole-file conflict
    - hard parts
      - reimplement gcrypt's protocol for JGit (Android, desktop) and libgit2 (iOS), matching it exactly
      - OpenPGP: Bouncy Castle on Android and desktop; on iOS GopenPGP, rPGP or ObjectivePGP
        (check ObjectivePGP's license for commercial use)
      - keys: import a private key, store it in the Keychain/Keystore/OS keychain, handle passphrases;
        no hardware keys (YubiKey) at first
      - every gcrypt push is effectively a force push: two devices syncing at once could lose a push;
        check the manifest before pushing and retry, and see how gcrypt handles it first
      - packs pile up and repacking re-uploads everything, noticeable for big repos on phones
      - setup and recovery: turn it on, clone on a new device, warn that losing the key loses the notes
    - not covered: notes on the device stay unencrypted (relies on device/disk encryption);
      the server still sees repo size and push times
    - order
      1. read gcrypt's source: pin down the format and how concurrent pushes are handled
      2. desktop-only proof of concept (Bouncy Castle, JGit), tested both ways against real git-remote-gcrypt
      3. port to Android (shares the JVM code)
      4. iOS crypto library last (riskiest choice)
  - [ ] ability to sync with multiple repos
    - Foam is often used for notes within a project repo, it would be nice to have access to these notes too  
      Cloning the whole repo of a software project to get access to notes is out of the question.  
      Command-line git can do it with a partial clone (saves the download) and a sparse checkout (saves disk):

     ```bash
      git clone --no-checkout --depth=1 --filter=tree:0 <repository-url>
      cd <repository-name>
      git sparse-checkout set --cone <path/to/directory>
      git checkout
      ```

    - Dara's git libraries can't do either (check their trackers first, findings were a few years old)
      - JGit (5.13.3) fails on files a partial clone left out; no sparse checkout support known
      - libgit2 (1.9.7) has no partial clone (issue #5564); sparse checkout PR #6394 seemed stalled
      - both support shallow clones (latest snapshot, no history)
    - option 1 (recommended, about 3-5 days): a "notes folder" repo setting plus shallow clones
      - Dara lists, searches, links and creates notes only under the folder (e.g. `docs/notes`)
      - root config still applies: `.foam/templates`, `.vscode/settings.json`, `cspell.json`, `.markdownlint.json`
      - optional depth-1 clone skips history, usually the bulk of a project's download;
        the current snapshot of everything is still downloaded and kept on disk
      - calendar edit dates come from history: in a shallow clone older notes all look edited on
        the clone date; show only later edits, or fetch more history in the background
    - option 2 (several weeks): host APIs (GitHub, GitLab, Gitea) to read and commit one folder;
      truly partial, but per host, no plain git/SSH, and sync and merging rebuilt around the API
    - option 3 (months, not realistic): add partial clone support to JGit and libgit2, or fork them
    - project repo issues, whichever option
      - Dara's automatic sync commits fill a team repo's history with small commits
      - protected `main` (pull requests required) rejects pushes; syncing to a `notes` branch
        avoids that, but someone has to merge it
      - wikilinks to files outside the folder break or show as missing
      - large files or Git LFS, and pushing may need write access the user doesn't have
    - do option 1 first, then see whether truly partial downloads are still needed
  - [ ] sync through Google Drive or OneDrive, for people with no Git host account (an idea;
    may never happen)
    - never keep the repository itself in a synced Drive or OneDrive folder: they sync file by
      file, with no locking, so two devices can corrupt `.git`
    - option 1 (recommended): use the drive as a Git remote. Keep a bare repository's objects
      and refs as plain files on the drive and push and fetch through the drive's API, so
      merging, history and conflict handling stay Git's
      - JGit already does this for Amazon S3 (`TransportAmazonS3`, a "dumb" transport), a
        model for a Drive one; iOS (libgit2) would need its own
      - no locking: two devices pushing at the same moment can race, so check the ref
        before and after writing it and retry; rare with one person's devices
    - option 2: sync the notes as plain files through the API, with no Git; simpler to start,
      but the app would own conflicts (keep both copies?) and history, which Git gives free
    - sign-in through each service (Google OAuth, Microsoft Graph). Google's `drive.file` or
      app-folder scope avoids the security review that full Drive access requires
    - existing notes in a synced Drive folder could be imported; Obsidian users often keep
      vaults there
  - [ ] enhance template support
    - support missing variables
      - $FOAM_DATE_FORMAT (${FOAM_DATE_FORMAT:YYYY-MM-DD})
      - $FOAM_CURRENT_DIR (not sure why)
      - $FOAM_PREVIOUS_DAILY_NOTE (not sure how)
    - support missing VSCode style variables
      - ${1:placeholder} tab stops  
        supporting $1 might be enough, would allow text above and below where it leaves the cursor
      - ${VAR:default} (not sure how)
  - [ ] share to Dara: create a new note from text shared by another app
    - e.g. meeting transcripts (Voice Memos, Google Recorder), web clippings, emails
    - Android: intent filter for shared text (about a day)
    - iOS: Share Extension, sharing the repo with the app via an App Group (a few days)
    - desktop: drag and drop text or `.md` files onto the window, or an Import command
  - [ ] clear the Compose deprecation warnings (after launch; retest each platform afterwards)
    - `BackHandler` in `App.kt` and `SettingsScreen.kt`: use `NavigationEventHandler` (navigation-event library);
      test the Android back gesture and the unsaved-changes prompt in Settings
    - `LocalClipboardManager` in `EditorScreen.kt`: use `LocalClipboard` (suspend functions); test copy and paste
    - `SwingPanel(background = ...)` in `PlatformViews.jvm.kt` (desktop): use the overload without `background`,
      setting the color in the panel's factory; test the preview and graph web views
  - [ ] Android: turn on R8 for release builds (Play Console warns that DEX optimization is
    below its threshold, obfuscation 0%; fix by Feb 2027, or it may limit visibility and
    publishing on Google Play)
    - `isMinifyEnabled = false` in `androidApp/build.gradle.kts`; turn it on and add keep rules
    - code reached by name at run time breaks without keep rules: JGit (reflection, Java
      classes Android lacks), the WebViews' `@JavascriptInterface` methods (preview, graph,
      export), and JSON parsing (settings, cSpell, markdownlint)
    - failures show only at run time, so retest everything on a release build (sync, preview,
      graph, export, spelling, markdownlint)
    - do it with clearing the build warnings (above), so one retest covers both
    - the app bundle carries R8's mapping file, so Play can still decode crash reports
  - [ ] list the editor's shortcuts (Bold, Italic, Strike-through, check or uncheck task) in the
    system's shortcut lists; they work, but only New note, Today's note and Back are listed
    - Android (Meta+/): add an "Editor" group in `MainActivity.onProvideKeyboardShortcuts`;
      it only lists them, a few lines
    - iPad (hold Cmd): a `UIKeyCommand` would run the shortcut itself instead of the editor,
      so it needs a way to list them without taking the keys, or to pass them on to the editor
  - [ ] editor: more Tab work (after launch); Tab already types spaces, never a tab character,
    to the next 4-column stop outside a list or selection (`TextFieldValue.tab()` in
    `Indenting.kt`)
    - a more context-aware width: the note's indent unit (2 or 4) rather than a fixed 4
    - tab characters already in notes: offer a fix (markdownlint's MD010 flags them, if enabled)
    - pasted text with tabs: turn them into spaces (markdownlint flags those too, for now)
  - [ ] editor: a live preview mode, as in Obsidian, where the note looks formatted while you
    edit it (after launch)
    - in steps, each useful on its own:
      - styled source: headings larger, bold and italic shown as such, links, code and quotes
        styled, with the Markdown markers dimmed but still there (annotated text in the
        editor; the text itself doesn't change)
      - markers hidden except on the line (or block) with the cursor, as Obsidian does; needs
        careful cursor and selection mapping, and must not break typing, undo or the
        markdownlint and spelling underlines
      - checkboxes tappable in the editor; maybe images, math and Mermaid shown inline (hard:
        they need the web view the preview uses)
    - a setting to choose source or live preview, keeping today's source editing as it is
    - large notes: styling has to keep up with typing
  - [ ] guess the Git username from the remote URL (about half a day)
    - show it as the Username field's hint, and use it when the field is left blank (today blank means `git`)
    - a username in the URL (`https://user@bitbucket.org/...`, as Bitbucket's clone URLs have) is the login
    - the repo owner (`github.com/owner/repo`) is only a guess: wrong for organization or team repos
    - GitHub and Azure DevOps ignore the username with a token, so keep sending `git` there (maybe show 'git' and make read-only);
      it matters for Bitbucket and maybe Gitea/Forgejo
    - a wrong guess needs a clear sync error ("check the username and token")
  - [ ] simpler repository setup for people new to Git (from an iOS tester; after launch)
    - first run: two choices, "Keep notes on this device" (set up in one tap, no fields) and
      "Sync with a Git repository" (today's fields)
    - after setup, the Repository tab shows the Git fields only for a synced repository; for
      a local one, it says the notes are on this device only, with a way to start syncing
    - first, a safe way from local-only to synced: as the code reads, setting a remote URL on
      a local repository goes through "Save & re-clone", which deletes the local notes (check
      this on the emulator); instead, add the remote to the existing repository and push,
      handling a remote that's empty and one that already has notes
  - [ ] optionally start a new repository with default settings and templates (after launch)
    - the files live in this repository: settings (`.vscode/settings.json`, `cspell.json`,
      `.markdownlint.json`) and templates (`.foam/templates`)
    - an option on the setup screen, for a new local repository or an empty remote; never
      replace a file that's already there
    - bundle the files in every app at build time, from the one shared folder, as `web/` is
      today: Android assets, desktop resources, and the Xcode project for iOS
    - Android's build leaves out assets whose names start with a dot (check this), so store
      them without it and add it when copying, or bundle them as a zip
    - they go up with the first sync, like any other file
  - [ ] settings: pick a folder (Folder for new notes, Daily notes folder) with a folder picker
    instead of typing its path
    - the folders are inside the repository, so the picker must stay in the repository and
      save the path relative to it
    - desktop: the system's folder dialog (Finder on a Mac) opened at the repository, with a
      chosen folder outside it rejected
    - Android and iOS: the repository is in the app's private storage, where the system
      pickers can't reach, so an in-app list of the repository's folders (maybe with
      *New folder*)
  - [ ] create a note directly in a folder; today it goes to the folder for new notes, and
    moving it is a second step
    - New note dialog: a Folder field with the list of folders, as in the Move dialog
      (`MoveNoteDialog`), starting at the folder for new notes; typing a new name creates it
    - folder view of the note list: a menu on each folder (long press or right-click, as notes
      have) with *New note here* and *New note from template here*, opening the dialog with that
      folder filled in
    - the template one matters most: with a folder per manuscript, one set of templates
      (new-character, new-setting, new-chapter) should work for all of them
    - a template's own `filepath` decides the folder today; when a folder was picked, use the
      `filepath` inside it: `characters/$FOAM_SLUG.md` on `My Novel` makes the note in
      `My Novel/characters`; with no folder picked, it works as now (and as in Foam)
    - share the folder list with the Settings folder picker (above)
  - [ ] count wikilinks in front matter as links, as Obsidian does, in Connections, the graph
    and Placeholders
    - e.g. a chapter's `characters:` list with `- "[[Jane Doe]]"` (the double quotes are
      needed, or YAML reads the brackets as a list)
    - today only links in the body count (`NoteParser` in `Graph.kt` skips front matter), the
      same as Foam; renaming or moving a note already updates them
    - Foam wouldn't show these connections; decide whether that's fine or needs a setting
    - link definitions: still none for links only in front matter, as in Foam; other Markdown
      viewers don't make links there anyway
    - maybe later: suggest notes after `[[` there with the quotes added, and show the links in
      the preview, which leaves out front matter
  - [ ] Kanban boards, compatible with Obsidian's Kanban plugin
    - a board is a note with `kanban-plugin` front matter: `##` headings are columns, list items are cards
      (check real files for the exact format, e.g. the Archive section and settings block)
    - open such notes as a board instead of the preview, with the raw Markdown still editable
    - read-only board (about a day), then add/check/move cards (about a week with drag and drop)
    - stays plain Markdown, so Foam can still read and edit boards
  - [ ] card layout for any note, sharing the Kanban boards' cards; build those with this in mind
    - a front matter option (`layout: cards`, say) shows the note as cards in the preview;
      without it, or in Foam, it's an ordinary note
    - each `##` heading is a card, with the text below it as the card's body
    - for writing a book, much as in Scrivener: a folder of notes, some as cards (ideas,
      characters) and some as ordinary prose
    - maybe later: show a folder's notes as cards (title and a short summary from the front
      matter), like Scrivener's corkboard
    - maybe later: put the chapters together in order for sharing; a note that embeds each one
      (`![[Chapter 1]]`) may already do it, so try that first
  - [ ] custom CSS for the preview and for sharing as PDF, instead of settings for fonts, sizes
    and spacing
    - a CSS file in the repository, so it syncs; check whether VS Code's `markdown.styles`
      setting can name it, so Foam's preview matches
    - only the preview and PDF, not the editor; check it in each platform's web view
    - for people who know CSS: no theme picker, and no support for particular themes
    - ready-made CSS files should mostly drop in: load the file after `preview.css`, and give
      `#content` the `markdown-body` class that GitHub-style ones look for; try a few, in dark
      mode too
    - an easy way to turn it off, in case a file makes notes unreadable
  - [ ] Dataview queries (a subset)
    - e.g. `LIST`/`TABLE` of notes by tag or folder, simple `WHERE` and `SORT`, rendered in the preview
    - needs a query parser and an index of front matter, tags, tasks and inline fields (`key:: value`)
    - a week or two for a small subset; full compatibility (including DataviewJS) isn't realistic
    - ask which queries people actually use before starting
    - "#wifi && #hacking WHERE note created Date > 2010" could maybe be worked into the search box
  - [ ] carry unchecked tasks over to the next daily note (asked for by an iOS tester, a
    longtime Obsidian user; after launch)
    - simplest: when today's daily note is created, copy the unchecked tasks from the most
      recent earlier daily note (as Obsidian's Rollover Daily Todos plugin does); today's
      note is then the live list, so nothing needs to search back later
    - a setting or template front matter option turns it on; maybe a choice to move the tasks
      (removing them from the old note) rather than copy, so old notes don't show them open
    - care needed: nested tasks, tasks under headings, and moving out of an old note that's
      also being edited on another device
    - other ways: search back and check off older copies of the same task when one is checked
      (gets ugly), or a Tasks screen listing unchecked tasks across notes and checking them
      in place (cleaner, but bigger, and overlaps Dataview)
  - [ ] graph view on small phones: a pinch that starts on a node drags the node instead of zooming
    (each node's touch area is at least 14 points across, so on a crowded graph they cover a lot of the screen)
    - zoom in and out buttons (+ and -) in the graph's toolbar, beside the fit button (about half a day)
    - turn off node dragging on touch screens (`enableNodeDrag(false)` when the main pointer is coarse;
      a one-line change): tap to select, panning and pinching still work anywhere; dragged nodes spring back
      anyway, so little is lost, but tablets lose dragging too
    - harder: keep dragging, but cancel the drag and zoom instead when a second finger touches down;
      means working around force-graph's own touch handling, fiddly on both iOS and Android
  - [ ] forms: a template that asks for fields instead of just a title (about a week, native)
    - fields in a `dara_form` block in the template's front matter, beside `foam_template` (Foam ignores it)
      - types: text, multiline, number, date, choice, checkbox; label, required, default (e.g. `today`)
      - body uses `${FORM_field}` variables; check what Foam does with unknown variables first
    - answers saved as the new note's front matter (`form: <template>`, one key per field), also filled into the body
    - "Edit as form" on notes with `form:` updates only the front matter, never redoes the body
    - naming: the template's `filepath`, also accepting field variables
      - no `filepath`: a field marked as the title, else the first required text field
      - repeated forms: add time variables (`$FOAM_DATE_HOUR$FOAM_DATE_MINUTE`)
      - name taken: add `-2`, `-3`; clean unsafe characters like `FOAM_TITLE_SAFE`
    - native Compose form recommended over a JS library in the web view (SurveyJS, JSON Forms,
      react-jsonschema-form): no bridge, no web view keyboard quirks, matches the app;
      keep field definitions close to a JSON Schema subset so a library stays possible
    - Obsidian's Modal Form keeps forms in plugin settings, nothing to be compatible with;
      front matter values work with Obsidian properties and Dataview
  - support importing images into the repo
    - will need to show directories with images in the file list
    - maybe limit the size or allow resizing after import
  - support showing a preview of a note when hovering over or long pressing the wikilink
    - show the note's first lines and, if it has one, its first image, small (e.g. a character
      note with a picture of the character)

## Not Planned

- Vim key bindings: they'd only make sense with a hardware keyboard, mostly on the desktop,
  and the app aims to work the same on every platform; the notes are plain Markdown in a Git
  repository, so Vim itself can edit them alongside the app
