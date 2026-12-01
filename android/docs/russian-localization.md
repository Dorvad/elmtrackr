# Russian localization

Russian (`res/values-ru`) is the fourth UI language, alongside English
(`res/values`), Hebrew (`res/values-iw`) and Arabic (`res/values-ar`). This
document is the terminology contract: it exists so the same concept does not
arrive in the UI under three different Russian words, which is the usual failure
mode once more than one person edits the strings.

Its Arabic counterpart is [arabic-localization.md](./arabic-localization.md).
The mechanical rules below (placeholders, `translatable="false"`, product names)
are deliberately the same in both.

## Status

The Russian strings are a **complete first pass, pending native-speaker
review.** Every translatable key in `res/values` has a Russian counterpart —
2,170 in `:app` and 38 in `:wear` — so lint's `MissingTranslation` has nothing
to report and the language is fully usable. What has *not* happened is a native
Russian speaker reading the wording.

Review these first, in this order:

1. **Payroll, tax and leave vocabulary** — `strings_domain.xml`,
   `strings_settings.xml`, `strings_leave.xml`. These carry regulatory terms
   (premium stacking, statutory sick-pay tiers, deduction bases) where a loose
   synonym changes the meaning rather than just the register. Note that the
   presets describe US, UK, EU and Israeli law — the Russian must describe
   *those* systems, not map them onto ТК РФ equivalents, which would be wrong.
2. **The `<plurals>`** — 46 of them since release 1.4.0, most in
   `strings_orbit.xml`. The `one` / `few` / `many` split is the single
   most error-prone thing in this folder. See the table below.
3. **Legal text** — `strings_legal.xml` and the disclaimers at the bottom of
   `strings_leave.xml`. The English is deliberately hedged ("estimates only",
   never "legally owed"); the Russian must stay equally hedged.
4. **`strings_reports.xml` insight cards** — these are jokes, and jokes are
   where a faithful translation still lands wrong. Two separate questions for
   the product owner, not the translator: whether the wordplay survives
   (`insight_binge_text` leans on a Breaking Bad / Better Call Saul pun that
   does not), and whether the Israeli national references — Tel Aviv–Eilat,
   El Al, HaTikvah, army-service hours — are the right content for a
   Russian-reading audience. They were translated faithfully rather than
   substituted, because changing which content a locale shows is a product
   decision, not a translation one. The same cards also quote prices in ₪,
   which reads oddly outside Israel but is what the English does.
5. **`strings_orbit.xml` and `strings_december.xml`** (release 1.4.0) — the
   year in review, the December look and the "What's new" cards. This is
   voice, not vocabulary: persona names, headlines, and idioms that were
   replaced rather than translated. See
   [Orbit and the December release](#orbit-and-the-december-release-140).

## Variant

Standard Russian, resource folder `values-ru`, no regional qualifier. Russian
has no meaningful UI-level regional split (unlike, say, pt-BR/pt-PT), so a
single folder serves every Russian-reading audience.

## Conventions

**Infinitives for actions.** Buttons and menu items use the infinitive —
`Сохранить`, not `Сохрани` or `Сохранение`. This is the Russian software
standard and what Android itself uses. Section headers and labels are nouns
(`Настройки`, `Перерыв`).

**Formal «вы», lowercase.** The app addresses the user as `вы`, not `ты`, and
not capitalised `Вы` — matching modern Russian UI practice. This also solves a
grammatical problem for free: the plural verb form that `вы` takes is
gender-neutral (`вы отработали`), so no string has to guess the reader's
gender. Never introduce a gendered past-tense singular (`отработал`) — it would
be wrong for half the users.

**Guillemets for quotes.** `«Создать уведомление»`, not `"…"` or `“…”`. The
few strings that quote a user-supplied name use `«%1$s»`.

**Decimal comma.** Literal numbers written into strings use the Russian
decimal comma: `1,5 = оплата 150%`. Numbers the app formats at runtime are
already localised by the platform — do not touch those.

**Units.** Hours `ч`, minutes `мин`, seconds `с`, kilometres `км`. Abbreviated
without a full stop, as Russian typography does for these.

**No bidi marks.** Russian is left-to-right, so unlike `values-iw` and
`values-ar` there are no RIGHT-TO-LEFT MARK characters in this folder. If you
copy a string across from Arabic, strip the `‏`.

**Placeholders are never reordered casually.** `%1$s` / `%1$d` may move within a
sentence — and in Russian they often must, because the case ending follows the
word order — but positional indices must keep pointing at the same argument.
Strings with a bare `%s` / `%d` have exactly one argument and must keep exactly
one. Strings carrying `formatted="false"` in `res/values` keep that attribute
here too.

**Plurals need four categories.** Russian's CLDR set is `one, few, many,
other`. There is no `zero` — nought takes `many` — and no `two`. Every
`<plurals>` in the app supplies all four, and `StringResourceParityTest` fails
the build if one in `strings_orbit.xml` or `strings_december.xml` does not:

| Category | Applies to | Noun form after the number |
|----------|-----------|---------------------------|
| `one`    | 1, 21, 31, 101 … (n%10=1, n%100≠11) | nominative singular (`1 смена`) |
| `few`    | 2–4, 22–24 … (n%10=2–4, n%100≠12–14) | genitive singular (`2 смены`) |
| `many`   | 0, 5–20, 25–30 … | genitive plural (`5 смен`) |
| `other`  | fractions (1,5) | genitive singular (`1,5 смены`) |

Two traps machine translation reliably falls into. First, `one` is **not** just
the literal number 1 — it covers 21, 31, 101 — so its string must keep the
`%d` placeholder even where the English `one` case spelled the digit out.
Second, 11–14 are `many`, not `few`, despite ending in 1–4.

**Not translated.** The six `translatable="false"` widget-preview strings in
`strings_widgets.xml` are absent from `values-ru` by design — they are Android
Studio preview scaffolding, not UI. `ElmTrackr` is a product name and stays in
Latin script everywhere, as do `Supabase`, `Google Play`, `Wear OS`, `PayPal`,
`Netflix`, `Spotify` and `SQLCipher`. Currency codes (`ILS`, `USD`) stay Latin;
only the currency *names* are translated.

## Glossary

The left column is the English string as it appears in `res/values`.

### Core objects

| English | Russian | Note |
|---------|---------|------|
| Shift | смена | 1 смена / 2 смены / 5 смен |
| Home | Главная | nav tab |
| Reports | Отчёты | |
| Projects | Проекты | |
| Settings | Настройки | |
| Task | задача | |
| Project | проект | |
| Client | клиент | |
| Leave | отпуск | paid time off; sick leave is больничный |
| Break | перерыв | |
| Receipt | чек | |
| Ride | поездка | travel-refund context |
| Refund claim | заявка на компенсацию | |
| Workplace | место работы | |

### Time tracking

| English | Russian | Note |
|---------|---------|------|
| Punch in / Clock in | отметить приход | |
| Punch out / Clock out | отметить уход | |
| On shift | на смене | |
| Clocked out | смена завершена | |
| Duration | продолжительность | |
| Overnight shift | ночная смена через полночь | one crossing midnight |
| Timezone | часовой пояс | |

### Pay

| English | Russian | Note |
|---------|---------|------|
| Pay | оплата | never зарплата — this app pays by the hour, not a salary |
| Hourly rate | почасовая ставка | |
| Rate | ставка | |
| Base rate | базовая ставка | |
| Gross pay | оплата до вычетов | |
| Overtime | сверхурочные | |
| Premium | надбавка | the extra above the base rate |
| Multiplier | коэффициент | |
| Stacking | суммирование надбавок | how premiums combine |
| Threshold | порог | |
| Tier | ступень | |
| Deduction | удержание | |
| Tax | налог | |
| VAT | НДС | |
| Fee | гонорар | what a freelancer charges |
| Compensation profile | профиль оплаты | |
| Payroll | расчёт зарплаты | the employer's payroll function |
| Estimate | оценка | pay figures are always estimates — keep the hedge |
| Payslip | расчётный листок | |

### App mechanics

| English | Russian | Note |
|---------|---------|------|
| Sync | синхронизация | |
| Backup | резервная копия | |
| Widget | виджет | home-screen widget |
| Tile | плитка | Wear OS tile |
| Complication | дополнение циферблата | Wear OS; review — no settled Russian term |
| App lock | блокировка приложения | |
| Device language | язык устройства | |
| Discard | отменить изменения | |
| Retry | повторить | |

### Orbit and the December release (1.4.0)

| English | Russian | Note |
|---------|---------|------|
| ElmTrackr Orbit, Orbit | ElmTrackr Orbit, Orbit | the feature's name; Latin script, not declined |
| Satellite (clock face) | Спутник | the face stored as `ORBIT`; it was «Орбита» until 1.4.0 |
| Card | карточка | one screen of Orbit, and of "What's new" |
| Play / Replay | Смотреть / Ещё раз | «Пересмотреть» where the year is named |
| So far / Final | на сегодня / итог | the two editions of a year |
| Persona | образ | |
| Pay ladder | лестница ставок | |
| Streak | серия | consecutive work days |
| Holiday (pack) | Зима | see below |
| Holiday pack | зимний набор | |
| Seasonal touches | сезонные штрихи | |
| Face (clock face) | циферблат | as before |

**The season has no holiday in it.** The app does not guess who celebrates
what, so the English "Holiday" pack is the *winter* pack in Russian («Зима»,
«зимний набор»), the copy speaks of December and of winter, and the Evergreen
face is «Хвоя», not «Ёлка». Do not introduce «праздник» for the pack: it
already means a paid public holiday everywhere else in the app.

**Persona names.** «Сова» and «Жаворонок» (Night Owl, Early Bird — the pair
Russian already has); «Дежурный по выходным» (Weekend Warrior); «Покоритель
сверхурочных» (Overtime Climber); «Жонглёр»; «Метроном»; «Ровный ход» (Steady
Hand — not «твёрдая рука», which reads as a strongman). All seven need a
native ear.

**A month is never put after a preposition.** Month names reach these strings
in the nominative («август»), so "44 days in September" is written
«44 дня (сентябрь)» and "August was your busiest month" as «Самый загруженный
месяц — август». Dates arrive as «3 марта» and do follow «с» and «по».

**Sentences built around a noun.** Where the verb would have to agree in
gender with a clock face or a creature — «Папоротник вырос», «Капелька
выросла» — the sentence states the fact without one: «рост за год — 212 раз».
Names the user typed, and face names inside a sentence, go in guillemets.

**Percentages inside Orbit take a no-break space** («100 %», written
`100\u00A0%`), because the rates on the same card come from the number
formatter, which writes «125 %». Elsewhere in this folder they are written
without one; that has not been changed.

**Shortened to fit.** «Ещё раз» (Replay) shares a row with the year's figures
in Reports; «Циферблат» and «До налогов» sit beside a value on the share
card, and the line under that card carries the word "estimate"; the dashboard
card's label is «Orbit · на сегодня», without «ElmTrackr», because with it the
line does not fit beside the badge.
