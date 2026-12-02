# Getting started

## Connecting a repository

Your notes live in a Git repository, such as one on GitHub. The app keeps a copy (a clone)
on your device and syncs it with the repository. New to GitHub, or need a repository and a
token? See [Setting up GitHub](#setting-up-github) first.

1. Create a personal access token with read and write access to the repository. On GitHub,
   use a fine-grained token with *Contents: Read and write*.
2. Open the app. In Settings > *Repo*, enter the repository's HTTPS clone URL (for example
   `https://github.com/you/notes.git`) under *Remote URL*, the *Branch* (`main` if you leave
   it blank), your *Username* and the *Access token*.
3. Tap *Clone repository*. Your other devices connect the same way, with the same URL.

To keep notes on this device only, leave the URL blank and tap *Create local repository*.
Connecting it to a Git host later means starting over (see *Discard local copy* below),
which deletes the notes on this device, so copy out any you want to keep first.

*Commit author name* and *Commit author email* are recorded with each change the app saves
to the repository (each commit), so you can tell which changes are yours.
*Device name* says which device each change came from, and names this device's version
of a note in a [merge conflict](troubleshooting.md#merge-conflicts). Left blank, it's the
name the device gives itself.
*Discard local copy* deletes the notes on this device and takes you back to setting up, as
on first launch, with your settings kept: tap *Clone repository* to clone again, or clear
the URL and tap *Create local repository* to start a new local one. Changes that haven't
been synced yet are lost, and so is everything in a local-only repository. Saving a new
URL or branch does the same, after asking.

## Setting up GitHub

GitHub is free for private repositories, and most people use it, so these steps use it.
GitLab, Bitbucket, Codeberg and other Git hosts work too; the steps are much the same, but
the menus differ. If you already have a repository, such as a Foam workspace, skip to
[Create an access token](#create-an-access-token).

### Create an account

1. Go to [github.com/signup](https://github.com/signup) and follow the prompts. You'll
   choose a username, which becomes part of your repository's address.
2. Verify your email address when GitHub asks.
3. Turn on two-factor authentication (your profile picture > *Settings* > *Password and
   authentication*). Your notes are only as safe as the account.

### Create a private repository

A private repository is one only you can see; that's what you want for personal notes.

1. On GitHub, click the *+* at the top right, then *New repository*.
2. Give it a name, such as `notes`.
3. Choose *Private*.
4. Turn on the option to add a README, so the repository starts with a `main` branch.
5. Click *Create repository*.

Its address is `https://github.com/` followed by your username, the name and `.git`: for
example `https://github.com/you/notes.git`. That's the *Remote URL* in the app.

### Create an access token

The app signs in to GitHub with a token instead of your password. A fine-grained token can
be limited to the one repository, so it can't touch anything else in your account.

1. Click your profile picture, then *Settings*.
2. At the bottom of the sidebar, click *Developer settings*, then *Personal access tokens*
   > *Fine-grained tokens*.
3. Click *Generate new token*.
4. Give it a name, such as `Dara Notes`, and pick an expiration.
5. Under *Repository access*, choose *Only select repositories* and pick your notes
   repository.
6. Under *Permissions*, give *Contents* *Read and write* access.
7. Click *Generate token*, and copy the token. GitHub shows it only once.
8. Paste it into the app's *Access token* field, along with your GitHub username. If you
   type it instead, tap the eye at the end of the field to check it.

Use the same token on each of your devices, or make one per device so you can revoke one
without affecting the others. When a token expires, syncing fails until you make a new one
and enter it in Settings > *Repo*. A longer expiration means fewer renewals, but more time
for a lost token to be misused.

## How syncing works

A sync commits your changes, fetches changes made elsewhere, merges them and pushes the
result. The app syncs:

- when it opens,
- about 30 seconds after you stop editing (Settings > *Sync* > *Sync shortly after editing*),
- when you pull down on the note list, or choose *Sync now* in its menu (on the desktop,
  the sync button in the toolbar),
- in the background, every so often (Settings > *Sync* > *Background sync every*).

If you and another device changed the same lines, nothing is lost: see
[Merge conflicts](troubleshooting.md#merge-conflicts).

### On Android

Background sync runs at most every 15 minutes, which is Android's minimum.

### On iPhone and iPad

*Background sync every* asks iOS to sync no sooner than that; iOS decides when it actually
runs, usually while the phone is idle and online. The app also syncs when it goes to the
background if edits are waiting to be pushed (iOS allows about 30 seconds for that).

### On the desktop

*Background sync every* runs while the app is open, with no minimum. The app also syncs
when its window comes to the front, and before it quits if edits are waiting to be pushed:
the window closes first, and the app gives up after 20 seconds.

In the desktop app, the *Today* and *New note* buttons are in the toolbar. Cmd+N and Cmd+D
(Ctrl+N and Ctrl+D on Windows and Linux) start a new note and open today's note from any
screen; see
[Keyboard shortcuts](writing.md#keyboard-shortcuts).

## Where things are kept

- **Notes:**
  - Android/iOS: app's private storage on the device
  - macOS: depends on how it was installed
    - installed from a `.dmg`: `~/Library/Application Support/Dara Notes/repo`
    - installed from the App Store: `~/Library/Containers/app.daranotes/Data/Library/Application Support/Dara Notes/repo` (Finder shows the `app.daranotes` portion of that folder as *Dara Notes*)
  - Windows: `%APPDATA%\Dara Notes\repo`
  - Linux: `$XDG_DATA_HOME/dara-notes/repo` (`~/.local/share/dara-notes/repo` if `$XDG_DATA_HOME` isn't set)
- **Settings:**
  - Android/iOS: app's preferences on the device
  - macOS: depends on how it was installed
    - installed from a `.dmg`: `~/Library/Preferences/com.apple.java.util.prefs.plist` (under `app/daranotes`, shared with other Java apps)
    - installed from the App Store: `~/Library/Containers/app.daranotes/Data/Library/Preferences/com.apple.java.util.prefs.plist` (Finder shows the `app.daranotes` portion of that folder as *Dara Notes*)
  - Windows: Windows Registry (`HKEY_CURRENT_USER\Software\JavaSoft\Prefs\app\daranotes`)
  - Linux: `~/.java/.userPrefs/app/daranotes/prefs.xml`
- **Access token:**
  - Android: encrypted preferences
  - iOS/macOS: Keychain
  - Windows: Credential Manager
  - Linux: Secret Service (typically gnome-keyring-daemon or KWallet)

On macOS, the `~/Library` folder is typically hidden. To open it in Finder, choose Go > Go to Folder and paste the path.

See the [privacy policy](../PRIVACY.md) for more.
