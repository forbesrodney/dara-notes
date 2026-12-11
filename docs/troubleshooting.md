# Troubleshooting

## Merge conflicts

When this device and another change the same lines of a note between syncs, Git can't
combine them by itself. Nothing is lost: the app saves the note with both versions in it,
each named after the device it came from, between marker lines:

```text
<<<<<<< Pixel 9
The line as the Pixel had it.
=======
The line as the MacBook had it.
>>>>>>> MacBook Air
```

In the note list, a note with a conflict shows the merge icon (two lines joining into one)
and *Merge conflict*, and the top of the list names it under *Merge conflicts to resolve*,
on every device, until it's fixed. Tap the note, or that line, to open it for editing. In
the preview, each conflict shows as a box with a dashed border, holding both versions, each
under the name of its device. A *merge conflict* chip under the toolbar counts its
conflicts. Tap it for the merge conflicts list, which shows each one with the start of both
versions; choose *Keep* one version or *Keep both* (one after the other). To combine them
by hand instead, edit the note: keep what you want, and delete the rest along with the
three marker lines. The next sync sends the result to your
other devices.

Each device's name comes from the device itself, such as the name in the phone's settings
or the Mac's computer name. iPhones and iPads only tell apps their model, so they all show
as *iPhone* or *iPad*; to tell yours apart, set *Device name* in Settings > *Repo*. A
version edited somewhere else, such as in VS Code, shows as *another device*.

To make conflicts rarer, let the app sync before you switch devices: open it, or pull down
on the note list.

## Sync fails

The error is shown at the top of the note list, often with a hint, and in Settings > *Repo*
as *Last error*. Common causes:

- **The token expired or lacks access.** Fine-grained GitHub tokens expire; create a new
  one with *Contents: Read and write* for the repository, and enter it in Settings.
- **The URL or branch is wrong.** Use the HTTPS clone URL (not the SSH one, which starts
  with `git@`) and check the branch name, often `main`.
- **No connection.** Changes stay committed on the device and are pushed at the next sync.

## A repository setting doesn't seem to apply

The app only sees what's in the repository, so commit and push `.vscode/settings.json`
and your markdownlint configuration, then sync in the app.

**Check that Git isn't ignoring `.vscode`.** A global gitignore that excludes `.vscode/`
hides `settings.json` from Git. To check, run this in the notes repository; no output means
it isn't ignored:

```bash
git check-ignore -v .vscode/settings.json
```

If it is ignored, add these lines to the repository's `.gitignore`, then commit and push the
file. Git can't include a file inside an ignored folder, so the folder is included first and
its other files ignored again:

```gitignore
!/.vscode/
/.vscode/*
!/.vscode/settings.json
```

**`.code-workspace` settings aren't read.** If you open your notes in VS Code through a
`.code-workspace` file, VS Code also uses the `"settings"` in it, but the app doesn't. Put
settings the app should follow in `.vscode/settings.json`.

## Background sync on iPhone seems slow

iOS decides when background work runs, usually while the phone is idle and online,
so *Background sync every* is a minimum, not a schedule. The app always syncs when it opens.

## The Mac asks to use the Keychain

The desktop app keeps your access token in the macOS Keychain. After you install or update
the app, macOS may ask once whether Dara Notes may use it. Choose *Always Allow* so it
doesn't ask again.

## Linux shows a "Permission denied" notice while installing

Installing the `.deb` from your Downloads folder with `sudo apt install` may end with:

```text
Notice: Download is performed unsandboxed as root as file '.../dara-notes_1.0.0_amd64.deb'
couldn't be accessed by user '_apt'. - pkgAcquire::Run (13: Permission denied)
```

It's harmless: the app installed correctly. apt reads packages as a limited user, which
can't see into your home folder, so it read the file as root instead and says so. To avoid
the notice, copy the file somewhere every user can read, such as `/tmp`, and install it
from there:

```bash
cp ~/Downloads/dara-notes_*.deb /tmp/
sudo apt install /tmp/dara-notes_*.deb
```

## Removing the app completely

Uninstalling the app never touches your repository on your Git host. To remove everything
from a device:

1. In Settings > *Repo*, clear *Access token* and save. That deletes the token from the
   system's secure storage, which uninstalling doesn't always do (on an iPhone or iPad, the
   Keychain keeps it).
2. Uninstall the app.
3. On a computer, also delete the app's folder and settings, listed under
   [Where things are kept](getting-started.md#where-things-are-kept):
   - **Windows:** the `%APPDATA%\Dara Notes` folder, and the registry key
     `HKEY_CURRENT_USER\Software\JavaSoft\Prefs\app\daranotes` (with Registry Editor).
   - **macOS:** the `Dara Notes` folder in `~/Library/Application Support` or, for the App
     Store version, the `~/Library/Containers/app.daranotes` folder (shown as *Dara Notes*).
     The `.dmg` version's settings are in a file shared with other Java apps, so leave that
     file alone; what's left in it is small and harmless.
   - **Linux:** the `~/.local/share/dara-notes` folder and the
     `~/.java/.userPrefs/app/daranotes` folder.

On Android, uninstalling removes everything else by itself; on an iPhone or iPad, so does
deleting the app.

## Reporting a problem

If nothing here helps, open an issue on
[GitHub Issues](https://github.com/forbesrodney/dara-notes/issues), or email
[support@snakepitsoftware.com](mailto:support@snakepitsoftware.com) if you have no GitHub
account or would rather not post publicly. Include the version and build from the About
box: tap *Dara Notes* at the top of the note list, or the About button in Settings; on a
Mac, choose *Dara Notes > About Dara Notes*.
