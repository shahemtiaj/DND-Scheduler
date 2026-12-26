# Help translate DND Scheduler

DND Scheduler silences your phone for prayer, sleep and focus. It's free, has no ads, and
today it speaks **English** and **Bangla**. We'd love it to speak your language too.

You don't need to know how to code. If you can write your language the way people really
talk, you can help.

## Languages we're looking for

| Language | Code | Status |
|---|---|---|
| Urdu | `ur` | Wanted |
| Arabic | `ar` | Wanted |
| Indonesian | `in` | Wanted |
| Malay | `ms` | Wanted |
| Turkish | `tr` | Wanted |
| Hindi | `hi` | Wanted |
| French | `fr` | Wanted |
| Your language? | | Open an issue |

## The one rule: write it the way people talk

The app should sound like a friend explaining something, not like a government form or a
machine translation.

- **Use everyday words.** Keep common English tech words if that's what people say
  (in Bangla we write পারমিশন, অটোমেশন, থিম instead of inventing new words).
- **Short is better.** Buttons and titles have little room.
- **Use your people's words for prayer.** For example, Bangla uses জামাত, কাজা, শবে কদর, as people say them.
- **Don't translate the app name.** "DND Scheduler" stays as it is.

## Placeholders: keep them exactly

Some text has slots that the app fills in:

```xml
<string name="mosque_added">%1$s added. The phone will go quiet when you get there.</string>
```

Keep `%1$s`, `%2$s`, `\n` and `%%` exactly as they are. You can move them inside the sentence:

```xml
<string name="cal_next_in">%2$s দিন পর %1$s</string>
```

## How to send a translation

### The easy way (no Git needed)

1. Open the English texts: [`app/src/main/res/values/`](app/src/main/res/values/).
   Every file starting with `strings` holds text (about 1,000 lines in all).
2. Download them, translate the text **between** `>` and `</string>`, and leave everything else.
3. [Open an issue](../../issues/new?title=Translation:%20LANGUAGE&labels=translation) titled
   "Translation: your language" and attach the files (zip them if you like).
   A partial translation is welcome too: say which files you did.

### The developer way

1. Fork the repo.
2. Copy `app/src/main/res/values/strings*.xml` into a new folder `app/src/main/res/values-XX/`
   (`XX` = the code from the table, for example `values-ur`).
3. Translate, then open a pull request.

Maintainers then add the language to `app/src/main/res/xml/locales_config.xml` and to
`localeFilters` in `app/build.gradle.kts`.

## Checking your work

If you have an Android phone, we'll send you a test version in your language before it goes
to everyone, so you can see that it fits and reads well.

## Credit

Every translator is thanked by name in the app's About screen and in the release notes,
unless you'd rather stay anonymous.

Jazakallahu khairan for helping. 🤲
