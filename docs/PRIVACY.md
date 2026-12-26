# HintReader privacy policy

Effective 26 December 2026. This policy covers the Android app HintReader
(`com.hintreader.app`), published by Pavel Sergeev.

**In short: HintReader has no accounts, ads, analytics or tracking, and its developer receives
no data from it. Nothing goes online unless you look for free books in "Find books" or set up the
optional AI assistant.**

## What stays on your device

HintReader keeps the following in its own private storage:

- the books you add or download, with their covers, reading positions and progress;
- the history of words you looked up: the word, its translation, the sentence, the book and
  the time, and any AI explanation you asked for;
- your settings, including the AI assistant's address, model and API key. The key is encrypted.

The dictionary is built into the app, so looking up a word does not use the network.

You can delete a book in the library, and history entries in Settings → Lookup history. Deleting
a book keeps the words you looked up in it until you delete them from the history.
Clearing the app's data or uninstalling HintReader deletes everything it stored on the device.

## Finding free books

"Find books" shows the catalog of [Project Gutenberg](https://www.gutenberg.org), a library of free
books. HintReader is not affiliated with it. The app contacts the site only when you open "Find
books" or tap "Search Project Gutenberg".

- The app asks the site for the lists you open, the words you search for, the pages and covers of
  the books shown, and the books you download. The connection is encrypted.
- The requests name the app and its version. They carry no account, identifier or other data
  about you. The site sees your IP address, as any server does.
- What the site does with this is governed by its
  [privacy policy](https://www.gutenberg.org/policy/privacy_policy.html).

The developer receives none of this.

## The optional AI assistant

The assistant is off until you enter the address of an AI service in Settings → AI assistant.
You choose the service; HintReader does not run one.

- When you tap **Translate**, the app sends that service the word, the sentence it is in, and the
  book's title and author.
- When you test the connection, the app sends a short built-in phrase; when you load the list of
  models, it only asks for the list. Neither sends anything from your books.
- If you entered an API key, it is sent with these requests so that the service accepts them.
  The service also sees your IP address, as any server does.

The app sends the data directly to the service, never to the developer. What the service does
with it is governed by its own privacy policy; some free plans may use it to train models.
To stop, clear the service's address in Settings → AI assistant.

The connection is encrypted when the address starts with `https://`. An `http://` address, meant
for a server on your own network, is not encrypted, and the app warns you about it.

## Android backup

If backup is turned on in your device's settings, Android may include HintReader's data in your
device backup. That backup is handled by your device and backup provider (for example, Google),
and the developer has no access to it. You can turn it off in the device's settings.

## Google Play

If you install HintReader from Google Play, Google processes data about the installation and may
give the developer statistics and crash reports under
[Google's privacy policy](https://policies.google.com/privacy). HintReader itself contains no
code for this.

## Children

HintReader is not directed at children and does not knowingly collect data from anyone.

## Changes and contact

Changes to this policy are published on this page; its
[history](https://github.com/SergeevPavel/HintReader/commits/main/docs/PRIVACY.md) is public.
Questions: open an [issue](https://github.com/SergeevPavel/HintReader/issues) (issues are public)
or write to the developer's email address on the app's Google Play page.
