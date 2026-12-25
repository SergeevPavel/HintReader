# Google Play store page and forms

What to enter in Play Console for HintReader. Images are in [images/](images/). The privacy
policy is [PRIVACY.md](../PRIVACY.md).

## Store page: English (en-US, default)

**App name** (max 30)
```
HintReader: Read in English
```

**Short description** (max 80)
```
Read English books. Press and hold a word to see its Russian translation.
```

**Full description** (max 4000)
```
Read books in English and understand every word. Press and hold a word, and its English–Russian dictionary article slides up from the bottom of the page. Close it and you are back in the book.

HintReader is for Russian speakers who want to read real English books without stopping to look up every unknown word.

TRANSLATION ON THE PAGE
• A full English–Russian dictionary is built in and works offline
• Finds the dictionary form for you: press "gave" and see "give"
• Recognises phrasal verbs and idioms in the sentence
• Shows pronunciation

YOUR WORDS
• Every word you look up is saved with its sentence and book

COMFORTABLE READING
• Light and dark themes
• Four fonts and adjustable text size
• Brightness control while reading
• Contents and a progress slider with chapter marks
• Works on phones and tablets

YOUR BOOKS
• Opens FB2 books, plain or zipped (.fb2, .fb2.zip), and EPUB books without DRM
• Add books from your device or open them from another app
• Find free classics in English on Project Gutenberg and download them with one tap
• See how hard a book is to read before you start
• Your library by author, genre or series, with search

OPTIONAL AI ASSISTANT
Connect an AI service of your choice with your own API key to get an explanation of a word in its sentence. The assistant is off until you set it up. AI answers can be wrong.

PRIVATE AND OPEN
• No account, no ads, no tracking
• Nothing goes online unless you look for free books or set up the AI assistant
• Free and open source under the GNU GPL: github.com/SergeevPavel/HintReader

HintReader is not affiliated with Project Gutenberg.
```

## Store page: Russian (ru-RU)

**App name**
```
HintReader: книги с переводом
```

**Short description**
```
Читайте книги на английском: удерживайте слово, чтобы увидеть перевод.
```

**Full description**
```
Читайте книги на английском и понимайте каждое слово. Нажмите на слово и удерживайте его: снизу появится статья англо-русского словаря. Закройте её и читайте дальше.

HintReader для тех, кто хочет читать настоящие английские книги и не отвлекаться на поиск каждого незнакомого слова.

ПЕРЕВОД ПРЯМО НА СТРАНИЦЕ
• Полный англо-русский словарь встроен в приложение и работает без интернета
• Словарная форма находится сама: нажмите на «gave» и увидите «give»
• Распознаёт фразовые глаголы и идиомы в предложении
• Показывает транскрипцию

ВАШИ СЛОВА
• Каждое найденное слово сохраняется вместе с предложением и книгой

УДОБНОЕ ЧТЕНИЕ
• Светлая и тёмная темы
• Четыре шрифта и настройка размера текста
• Регулировка яркости во время чтения
• Оглавление и ползунок прогресса с отметками глав
• Для телефонов и планшетов

ВАШИ КНИГИ
• Открывает книги FB2, в том числе в архиве (.fb2, .fb2.zip), и EPUB без DRM
• Добавляйте книги с устройства или открывайте их из другого приложения
• Находите бесплатную классику на английском в Project Gutenberg и скачивайте одним нажатием
• Сразу видно, насколько трудно читать книгу
• Библиотека по авторам, жанрам и сериям, с поиском

ИИ-ПОМОЩНИК ПО ЖЕЛАНИЮ
Подключите выбранный вами ИИ-сервис со своим ключом API, чтобы получить объяснение слова в его предложении. Пока вы не настроите помощника, он выключен. Ответы ИИ могут быть неточными.

КОНФИДЕНЦИАЛЬНО И ОТКРЫТО
• Без регистрации, рекламы и слежки
• Приложение выходит в интернет, только если вы ищете бесплатные книги или настроили ИИ-помощника
• Бесплатно, с открытым исходным кодом по лицензии GNU GPL: github.com/SergeevPavel/HintReader

Интерфейс приложения на английском языке. HintReader не связан с Project Gutenberg.
```

## Store settings

| Field | Value |
|---|---|
| App or game | App |
| Category | Books & Reference |
| Price | Free |
| Website | `https://github.com/SergeevPavel/HintReader` |
| Contact email | chosen by the owner; shown publicly |

## Images

| Field | Files | Size |
|---|---|---|
| App icon | `images/icon-512.png` | 512×512 |
| Feature graphic | `images/feature-graphic.png`; Russian page: `images/feature-graphic-ru.png` | 1024×500 |
| Phone screenshots | `images/phone-1…7.png`, in this order | 1080×1920 |
| 7-inch and 10-inch tablet screenshots | `images/tablet-1…5.png`, in this order | 1440×2560 |

The icon is drawn from the app's launcher icon. Screenshots are taken on the emulators with
public-domain books ([EMULATOR.md](../EMULATOR.md#readme-screenshots)); for the phone,
`wm size 1080x1920` and `wm density 420`; for the tablet, `wm size 1440x2560`: Play takes
only 9:16 or 16:9. Upload images one at a time: a batch is attached in the order the uploads finish.

## App content forms

| Form | Answer |
|---|---|
| Privacy policy | `https://github.com/SergeevPavel/HintReader/blob/main/docs/PRIVACY.md` |
| Ads | No |
| App access | All functions are available without special access. The AI assistant is optional and needs the user's own service and key |
| Target audience | 13–15, 16–17, 18 and over. Not under 13 (the Families rules would apply) |
| News app, government app, financial features, health features | No / none |
| Advertising ID | No (the app does not have the `AD_ID` permission) |

**Content rating.** Category: reference, news or educational (or "all other app types").
Restricted content in the app package: Yes, because the bundled dictionary has entries for
swear words and a slur (reference entries only). Violence, sexual content, drugs, gambling,
purchases, location sharing, interaction between users: No. If asked about AI-generated
content: Yes, an optional assistant explains words from the user's books through a service
the user connects.

**Data safety.** Google counts anything the app sends off the device as collected, even when
the developer never receives it, so the AI assistant and the search for free books have to be
declared.

| Question | Answer | Why |
|---|---|---|
| Does the app collect or share user data? | Yes | "Translate" sends text to the AI service; a search for free books goes to Project Gutenberg |
| Is all collected data encrypted in transit? | No | `http://` addresses are allowed for servers on the user's own network |
| Account creation | The app has no accounts | |
| Can users request deletion of their data? | No | The developer holds no data |
| Data type | App activity → Other user-generated content | The word, its sentence, the book's title and author |
| Data type | App activity → In-app search history | The words searched for in "Find books" |
| Collected or shared (both) | Collected, not shared | The user taps "Translate" for a service they set up themselves, or searches in "Find books": user-initiated transfers |
| Processed ephemerally (both) | No | The service or site decides what it keeps |
| Required or optional (both) | Optional | The assistant is off by default; the app works without "Find books" |
| Purpose | App functionality | |
