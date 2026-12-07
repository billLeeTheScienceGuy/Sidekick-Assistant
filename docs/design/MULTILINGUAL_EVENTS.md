# Basic multilingual event understanding — 0.11.0

Transcription and event understanding are separate layers. Version 0.10.0 installed
multilingual Whisper, but the event grammar still expected English vocabulary. Version
0.11.0 adds a small local grammar for Korean, Chinese, French, German and Russian,
in addition to the existing English path. It preserves literal titles, evidence and
place names; it does not translate a conversation into invented English details.

Supported patterns include common party/meeting/appointment/concert/dinner/class/
birthday/wedding nouns, today/tomorrow, weekdays and explicit next-calendar-week
weekdays, ISO dates, explicit 24-hour clocks, selected spoken hour words with explicit
AM/PM context, noon/midnight, explicit durations and later end/place/address details.
Korean and Chinese clocks support afternoon/evening qualifiers. Chinese sentence
punctuation no longer requires whitespace. English and local end statements may be
mixed within the same attributed conversation context.

All inferred details stay review proposals. Explicit first-person attendance can
produce a personal plan only for the user speaker; others' statements remain
informational. Negation/uncertainty is conservative; ambiguous morning/evening,
contradictory dates, invalid dates and DST gaps/overlaps remain unknown or produce
no suggestion. Another event topic interrupts pronoun-based end association. Changing
the venue clears the previous address unless a new explicit address is available.

Typed/shared/notification and live attributed text use the same event extraction
path. Recognized local event statements have a fast path in smart analysis, so they
do not require loading or importing Qwen. Existing English model behavior remains
separate. Generic non-English promises, complex grammar, local month-name formats,
every number-word form, cancellation/rescheduling and arbitrary coreference are not
comprehensively supported. This is a bounded baseline, not general fluent reasoning.

## Chinese dates and clocks

Chinese clocks read Chinese-numeral minutes (八点十五分, 八点二十, 八点零五) and quarter
hours (八点一刻, 八点三刻). Before this, these were silently saved as the full hour.
A single-digit minute without 分 (八点五) is unclear, so the clock is not used.
今晚/明晚, 傍晚, 凌晨, 早晨 and 明早 work as time-of-day words. 中午一点 is 1 pm,
while 中午 alone is 12:00. 晚上十二点 stays unknown because the day it belongs to is unclear.

Chinese plans can also name their own date:
- day counts: 后天 (+2 days), 大后天 (+3 days)
- month and day: 11月5号, 十一月五日, 2026年12月25日. A past date without a year
  means next year.
- 礼拜 weekdays
- next-week forms: 下星期五, 下礼拜五

Before this, these dates were missed, and the plan was given the next occurrence of
its time with only a review note. Spans and choices (周末, 明后天, 下个月,
下下周), and a day without a month (5号), make the date unknown, so no plan is
suggested. Building and line numbers such as 3号楼 and 1号线 are not dates.

## Chinese end times

Ranges give an end time: 下午三点到五点, 三点至五点, 3点-5点, 三点到下午五点. End statements
work too: 五点结束, 下午五点散会, 中午十二点下课. Lengths are read with the counter 个 and halves:
持续两个小时, 一个半小时, 半小时.

An end with no 上午/下午 of its own means the next such clock after the start:
- 下午三点到五点 ends at 5 pm
- 上午十点到十二点 ends at noon
- 晚上八点到一点 ends at 1 am

Chinese speakers usually say the time-of-day word only once, so this follows the
start rather than guessing. A start clock with no time-of-day word (三点到五点) is still
unclear, so no plan is suggested.

These keep the start but leave the end unknown:
- a choice of ends: 五点或者六点结束
- an end on another day: 后天五点结束

Before this, 下午三点开会，五点结束 and 三点到下午五点 gave no plan at all.

## Chinese plan words

Chinese often names a plan by its verb rather than a noun, so these words also count
as plans:

| Type | Words |
|---|---|
| meeting | 开会, 例会 |
| class | 上课, 补课 |
| meals | 午饭/午餐, 早饭/早餐, 晚饭, 吃饭, 聚餐 |
| appointment | 看医生, 看病, 看牙, 门诊, 约会 |
| other | 面试, 见面, 电影, 演唱会 |

For example, 明天下午三点开会 is a meeting tomorrow at 3 pm, and 取消开会 cancels a saved 会议
or English "Meeting". The new types (lunch, movie, interview...) match Chinese wording
only. They do not change how English titles are typed, so "Lunch meeting" is still a meeting.

These are not plans:
- habits: 每天, 每个星期, 通常, 经常, 平时
- questions ending in 吗, even when speech recognition drops the question mark

## Equivalent synthetic examples

Each example means an informational party tomorrow at 20:00 at The James, ending
at the following midnight. Place names are literal test inputs, not verified venues.

- Korean: 내일 오후 8시에 The James에서 파티가 있어요. 자정에 끝나요.
- Chinese: 明天晚上八点在The James有派对。午夜结束。
- French: Il y a une fête demain à vingt heures au The James. Ça finit à minuit.
- German: Morgen ist eine Party um 20 Uhr im The James. Sie endet um Mitternacht.
- Russian: Завтра вечеринка в 20:00 в The James. Она закончится в полночь.

Use one example at a time in typed notes first, or speak it with the corresponding
speech language selected. Microphone transcription errors can still change or lose
words; successful typed parsing does not prove end-to-end speech accuracy. Voice
matching remains a separate gate and can still leave short or uncertain speech
unassigned. The prior English short-correction recording remains a failed test;
this grammar change does not restore its discarded audio or establish an ASR fix.

## Verification

65 core tests pass, including five-language equivalent events, native spoken clock
forms, negations, uncertain/ambiguous times, midnight rollover, ownership, literal
evidence/venue/address corrections, cross-language endings, durations, next-week
dates and DST/invalid-date rejection. Device regressions exercise live draft updates,
message ownership, no automatic persistence and a typed local event with no Qwen
model installed in its isolated test context. No automated test uses the physical mic.
Six Pixel event-flow tests passed in 0.281 seconds; both builds and lint passed.
