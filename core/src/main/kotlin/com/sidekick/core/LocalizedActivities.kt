package com.sidekick.core

import java.time.*
import java.time.temporal.TemporalAdjusters

/** Small grounded multilingual grammar. Original words remain evidence, never translated guesses. */
object LocalizedActivities {
    private data class Word(val key: String, val pattern: Regex)
    private fun rx(value: String) = Regex(value, RegexOption.IGNORE_CASE)
    private val events = listOf(
        Word("party", rx("파[ \\t]*티|派对|派對|聚会|聚會|\\bfête\\b|\\bsoirée\\b|\\bparty\\b|вечеринк[а-я]*")),
        // 미팅/어포인트먼트 are everyday Korean loanwords, and what a Korean reading writes for English "meeting"/"appointment".
        // Chinese often names a plan by its verb: 开会 (hold a meeting), 上课 (attend class), 吃午饭 (eat lunch).
        Word("meeting", rx("회[ \\t]*의|모임|미팅|会议|會議|开会|開會|例会|例會|\\bréunion\\b|\\btreffen\\b|\\bbesprechung\\b|встреч[а-я]*|совещани[а-я]*")),
        // English nouns count only inside a non-English sentence (see [foreign]); English-only text stays with ActivityTiming.
        Word("appointment", rx("약속|진료|예약|치과|어포인트먼트|预约|預約|约会|約會|看医生|看醫生|看病|看牙|牙医|牙醫|门诊|門診|复诊|複診|\\brendez-vous\\b|\\btermin\\b|при[её]м[а-я]*|\\b(?:appointment|dentist)\\b")),
        Word("concert", rx("콘서트|공연|音乐会|音樂會|演唱会|演唱會|\\bconcert\\b|\\bkonzert\\b|концерт[а-я]*")),
        Word("dinner", rx("저녁\\s*식사|저녁\\s*(?:을\\s*)?먹|晚餐|晚饭|晚飯|\\bdîner\\b|\\babendessen\\b|ужин[а-я]*")),
        Word("lunch", rx("午饭|午飯|午餐|中饭|中飯")),
        Word("breakfast", rx("早饭|早飯|早餐")),
        Word("meal", rx("吃饭|吃飯|聚餐")),
        Word("class", rx("수업|课程|課程|上课|上課|补课|補課|\\bcours\\b|\\bunterricht\\b|урок[а-я]*")),
        Word("interview", rx("面试|面試")),
        Word("meetup", rx("见面|見面")),
        Word("movie", rx("电影|電影")),
        Word("birthday", rx("생일|生日|\\banniversaire\\b|\\bgeburtstag\\b|день рождения")),
        Word("wedding", rx("결혼식|婚礼|婚禮|\\bmariage\\b|\\bhochzeit\\b|свадьб[а-я]*")),
    )
    // English titles are typed by these words only. Newer Chinese-only types (lunch, movie...) would
    // otherwise change the type of an existing English title such as "Lunch meeting".
    private val englishKeys = rx("\\b(party|meeting|appointment|concert|dinner|class|birthday|wedding)\\b")
    // A habit (我每天晚上七点吃饭, "I eat at 7 every evening") is not a one-off plan.
    // Speech recognition often drops the question mark: 明天开会吗 is still a question.
    private val chineseQuestion = rx("[吗嗎][。.!！\\s]*$")
    private val habitual = rx("每(?:个|個)?(?:天|晚|周|週|星期|礼拜|禮拜|月|年)|天天|经常|經常|总是|總是|通常|平时|平時")
    // English-only sentences stay with ActivityTiming; a Party may occur in German.
    private val foreign = rx("[가-힣\u3400-\u9fffА-Яа-яЁё]|\\b(demain|aujourd'hui|heures?|minuit|fête|réunion|dîner|anniversaire|rendez-vous|mariage|cours|konzert|abendessen|termin|unterricht|geburtstag|hochzeit|morgen|heute|uhr|endet|treffen|besprechung)\\b")
    private val negative = rx("없(?:어|다|어요|습니다)|(?<![가-힣])안\\s*(?:가|갈|해|할)|않|아니|취소|어제|아마|만약|没|沒|不|取消|昨天|可能|如果|\\b(pas|jamais|annulé|annulée|hier|peut-être|si|nicht|kein\\w*|abgesagt|gestern|vielleicht|falls|wenn|не|нет|отмен[а-я]*|вчера|возможно|если)\\b")
    private val endMarker = rx("끝|종료|까지|结束|結束|到午夜|散会|散會|下课|下課|\\b(finit|finir|termine|terminer|jusqu['’]à|endet|enden|bis|законч[а-я]*|заверш[а-я]*|до|ends?|finishes|until|till)\\b")
    private val personal = rx("(?:저는|나는|제가|내가|전\\s|난\\s).*(?:갈|가요|갑니다|참석)|我(?:明天|今天|会|會|将|將|要|打算|计划|計劃|去|参加|參加)|\\b(?:je vais|je compte aller|j['’]ai rendez-vous|j['’]irai|je participerai|ich habe(?=\\s+(?:(?:morgen|heute|um|am|einen|\\d{1,2}(?::\\d{2})?|uhr)\\s+){0,8}termin\\b)|ich werde|ich gehe|ich nehme|у меня(?=\\s+(?:(?:завтра|сегодня|в|на|\\d{1,2}(?::\\d{2})?)\\s+){0,8}при[её]м\\b)|я пойду|я приду|я собираюсь|я буду)\\b")
    private val reported = rx("[\"“”«»「」『』]|말했|말하|라고|说|說|\\b(?:dit|disait|sagt|sagte|сказал[а-я]*|говорит)\\b")
    private val nextDay = rx("내[ \\t]*일|明天|明晚|明早|\\bdemain\\b|\\bmorgen\\b|\\bзавтра\\b|\\btomorrow\\b")
    private val sameDay = rx("오늘|今天|今晚|今早|\\baujourd['’]hui\\b|\\bce soir\\b|\\bheute\\b|\\bсегодня\\b|\\b(?:today|tonight)\\b")
    private val weekdays = listOf(
        "월요일|星期一|周一|週一|礼拜一|禮拜一|\\blundi\\b|\\bmontag\\b|\\bпонедельник\\b|\\bmonday\\b",
        "화요일|星期二|周二|週二|礼拜二|禮拜二|\\bmardi\\b|\\bdienstag\\b|\\bвторник\\b|\\btuesday\\b",
        "수요일|星期三|周三|週三|礼拜三|禮拜三|\\bmercredi\\b|\\bmittwoch\\b|\\bсреду\\b|\\bwednesday\\b",
        "목요일|星期四|周四|週四|礼拜四|禮拜四|\\bjeudi\\b|\\bdonnerstag\\b|\\bчетверг\\b|\\bthursday\\b",
        "금요일|星期五|周五|週五|礼拜五|禮拜五|\\bvendredi\\b|\\bfreitag\\b|\\bпятницу\\b|\\bfriday\\b",
        "토요일|星期六|周六|週六|礼拜六|禮拜六|\\bsamedi\\b|\\bsamstag\\b|\\bсубботу\\b|\\bsaturday\\b",
        "일요일|星期日|星期天|周日|週日|礼拜日|礼拜天|禮拜日|禮拜天|\\bdimanche\\b|\\bsonntag\\b|\\bвоскресенье\\b|\\bsunday\\b",
    ).map(::rx)
    private const val CHINESE_NUMBER = "(?:\\d{1,2}|[零〇一二两兩三四五六七八九十]{1,3})"
    // 11月5号, 2026年十一月五日. A past date without a year means next year.
    private val chineseMonthDay = rx("(?:(\\d{4})\\s*年\\s*)?($CHINESE_NUMBER)\\s*月\\s*($CHINESE_NUMBER)\\s*[日号號]")
    private val chineseDayCounts = listOf(rx("大后天|大後天") to 3L, rx("(?<![大明])(?:后天|後天)") to 2L)
    // Spans and choices ("weekend", "tomorrow or the day after", "next month") and a day of an unnamed month ("5号").
    private val chineseSpan = rx("周末|週末|明后天|明後天|今明|这两天|這兩天|过几天|過幾天|下下(?:个|個)?(?:周|週|星期|礼拜|禮拜)|下(?:个|個)月|月底|月初|年底")
    private val chineseBareDay = rx("$CHINESE_NUMBER\\s*[号號](?![楼樓房门門线線馆館厅廳室码碼])")
    private fun chineseUnresolved(text: String) = chineseSpan.containsMatchIn(text) ||
        chineseBareDay.findAll(text).any { day -> chineseMonthDay.findAll(text).none { day.range.first in it.range } }
    private fun chineseDate(match: MatchResult, today: LocalDate): LocalDate? = runCatching {
        val month = number(match.groupValues[2])!!
        val day = number(match.groupValues[3])!!
        match.groupValues[1].toIntOrNull()?.let { return@runCatching LocalDate.of(it, month, day) }
        LocalDate.of(today.year, month, day).takeUnless { it.isBefore(today) } ?: LocalDate.of(today.year + 1, month, day)
    }.getOrNull()
    private val numberWords = mapOf("한" to 1, "두" to 2, "세" to 3, "네" to 4, "다섯" to 5, "여섯" to 6,
        "일곱" to 7, "여덟" to 8, "아홉" to 9, "열" to 10, "열한" to 11, "열두" to 12,
        "un" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5, "six" to 6, "sept" to 7,
        "huit" to 8, "neuf" to 9, "dix" to 10, "onze" to 11, "douze" to 12, "vingt" to 20,
        "eins" to 1, "zwei" to 2, "drei" to 3, "vier" to 4, "fünf" to 5, "sechs" to 6, "sieben" to 7,
        "acht" to 8, "neun" to 9, "zehn" to 10, "elf" to 11, "zwölf" to 12, "zwanzig" to 20,
        "один" to 1, "два" to 2, "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6, "семь" to 7,
        "восемь" to 8, "девять" to 9, "десять" to 10, "одиннадцать" to 11, "двенадцать" to 12, "двадцать" to 20,
        "treize" to 13, "quatorze" to 14, "quinze" to 15, "seize" to 16, "dix-sept" to 17, "dix-huit" to 18, "dix-neuf" to 19,
        "dix sept" to 17, "dix huit" to 18, "dix neuf" to 19, "vingt et un" to 21, "vingt-deux" to 22, "vingt-trois" to 23,
        "dreizehn" to 13, "vierzehn" to 14, "fünfzehn" to 15, "sechzehn" to 16, "siebzehn" to 17, "achtzehn" to 18, "neunzehn" to 19,
        "einundzwanzig" to 21, "zweiundzwanzig" to 22, "dreiundzwanzig" to 23,
        "тринадцать" to 13, "четырнадцать" to 14, "пятнадцать" to 15, "шестнадцать" to 16, "семнадцать" to 17, "восемнадцать" to 18, "девятнадцать" to 19,
        "двадцать один" to 21, "двадцать два" to 22, "двадцать три" to 23)
    private val numeral = "(?:\\d{1,2}|[零〇一二两兩三四五六七八九十]{1,3}|" + numberWords.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")"
    private val germanEvening = rx("\\b(?:morgen|heute)\\s+abend\\s+um\\s+($numeral)(?![\\p{L}\\d:])")
    private val germanAttendance = rx("^ich bin\\s+(?:morgen|heute)\\s+abend\\s+um\\s+$numeral(?:\\s+uhr)?\\s+bei\\s+[^,;!?]{1,100}\\s+dabei[.!]?$")
    // Groups: 1 qualifier, 2 hour, 3 unit, 4 half, 5 quarter (一刻/三刻), 6 minutes, 7 minute unit, 8 trailing qualifier.
    private val hourPattern = rx("(?:(오전|오후|아침|저녁|밤|새벽|上午|下午|中午|晚上|早上|早晨|凌晨|傍晚)\\s*)?($numeral)\\s*(시(?!간)|点|點|heures?|h(?![a-z])|uhr|час[а-я]*)(?:\\s*(반|半)|\\s*([一三])刻|\\s*(\\d{1,2}|[零〇一二两兩三四五六七八九十]{1,3})\\s*(분|分)?)?(?:\\s*(du soir|du matin|abends|morgens|вечера|утра))?")
    private val pmWords = rx("오후|저녁|밤|下午|晚上|傍晚|soir|abends|вечера")
    private val amWords = rx("오전|아침|새벽|上午|早上|早晨|凌晨|matin|morgens|утра")
    private val chineseEvening = rx("晚上|傍晚")

    /** Applies a time-of-day word to a 12-hour clock; null when the combination is unclear. */
    private fun qualified(hour: Int, qualifier: String): Int? = when {
        qualifier.contains("中午") -> when (hour) { 11, 12 -> hour; in 1..3 -> hour + 12; else -> null }
        // 晚上十二点 is midnight, so which day it belongs to is unclear.
        chineseEvening.containsMatchIn(qualifier) && hour == 12 -> null
        pmWords.containsMatchIn(qualifier) -> if (hour in 1..12) hour % 12 + 12 else null
        amWords.containsMatchIn(qualifier) -> if (hour in 1..12) hour % 12 else null
        hour in 1..12 -> null // Do not guess morning versus evening.
        else -> hour
    }

    /** Chinese-numeral minutes need 分, or a form that can only be minutes (十五, 二十, 零五). */
    private fun chineseMinute(value: String, hasUnit: Boolean): Int? {
        if (!hasUnit && '十' !in value && value.first() !in "零〇") return null
        val minute = if (value.length > 1 && value.first() in "零〇") number(value.drop(1)) else number(value)
        return minute?.takeIf { it in 0..59 }
    }
    private val durationMarker = rx("동안|지속|持续|持續|\\b(?:dure|dauert|длится)\\b")
    // Groups: 1 number, 2 半 after it (一个半小时), 3 半 alone (半小时), 4 unit. 个 is the Chinese counter (两个小时).
    private val duration = rx("(?:($numeral)\\s*(?:个|個)?\\s*(半)?|(半)\\s*(?:个|個)?)\\s*(시간|분|小时|小時|分钟|分鐘|heures?|minutes?|stunden?|minuten?|час[а-я]*|минут[а-я]*)")
    private val colon = rx("(?<!\\d)([01]?\\d|2[0-3]):([0-5]\\d)(?!\\d)")
    private val midnight = rx("자[ \\t]*정|午夜|\\bminuit\\b|\\bmitternacht\\b|\\bполноч[а-я]*\\b|\\bmidnight\\b")
    // 中午 before a clock (中午一点) qualifies that clock instead of meaning 12:00.
    private val noon = rx("정[ \\t]*오|中午(?!\\s*(?:$numeral\\s*[点點]|\\d{1,2}:))|\\bmidi\\b|\\bmittag\\b|\\bполдень\\b|\\bnoon\\b")
    private data class Clock(val time: LocalTime, val position: Int)

    private fun number(value: String): Int? {
        value.toIntOrNull()?.let { return it }
        numberWords[value.lowercase()]?.let { return it }
        val digits = mapOf('零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2, '兩' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
        if (value == "十") return 10
        if ('十' in value) {
            val parts = value.split('十')
            if (parts.size != 2) return null
            val tens = if (parts[0].isEmpty()) 1 else digits[parts[0].singleOrNull()] ?: return null
            val units = if (parts[1].isEmpty()) 0 else digits[parts[1].singleOrNull()] ?: return null
            return tens * 10 + units
        }
        return value.singleOrNull()?.let(digits::get)
    }
    internal fun recognitionNumberContext(text: String): String = listOf(hourPattern, colon, germanEvening).fold(text) { value, pattern -> pattern.replace(value, " ") }

    internal fun recognitionClocks(text: String): List<java.time.LocalTime> = runCatching { clocks(text).map { it.time } }.getOrDefault(emptyList())

    /** The time-of-day words around an [hourPattern] match, including 今晚/明早 just before it. */
    private fun qualifier(match: MatchResult, text: String): String {
        val before = text.substring(0, match.range.first)
        val context = when {
            rx("(?:明晚|今晚)\\s*$").containsMatchIn(before) -> "晚上"
            rx("(?:明早|今早)\\s*$").containsMatchIn(before) -> "早上"
            else -> ""
        }
        return match.groupValues[1] + match.groupValues[8] + context
    }

    /** The spoken hour (not yet morning/evening) and minute of an [hourPattern] match; null when the minutes are unclear. */
    private fun spokenClock(match: MatchResult, text: String): Pair<Int, Int>? {
        val hour = number(match.groupValues[2]) ?: return null
        val minutes = match.groupValues[6]
        val minute = when {
            match.groupValues[4].isNotEmpty() -> 30
            match.groupValues[5].isNotEmpty() -> if (match.groupValues[5] == "一") 15 else 45
            minutes.isEmpty() -> 0
            // 八点十五分钟 is a length, and 八点三个人 is a count: neither is a clock.
            text.getOrNull(match.range.last + 1)?.let { it in "钟鐘个個位人" } == true -> return null
            else -> minutes.toIntOrNull() ?: chineseMinute(minutes, match.groupValues[7].isNotEmpty()) ?: return null
        }
        return hour to minute
    }

    /**
     * Chinese 点 clocks with no 上午/下午 (五点). Alone they are unclear, but as the end of a plan
     * with a known start they mean the next such clock after it. The time is the morning reading.
     */
    private fun bareChineseClocks(text: String): List<Clock> = hourPattern.findAll(text).mapNotNull { match ->
        if (match.groupValues[3] !in setOf("点", "點") || qualifier(match, text).isNotEmpty()) return@mapNotNull null
        val (hour, minute) = spokenClock(match, text) ?: return@mapNotNull null
        if (hour !in 1..12 || minute !in 0..59) return@mapNotNull null
        Clock(LocalTime.of(hour % 12, minute), match.range.first)
    }.toList()

    /** The first moment after [start] showing one of [times]; null if it is not a valid end. */
    private fun nextAfter(start: Instant, times: List<LocalTime>, zone: ZoneId): Instant? = times.mapNotNull { time ->
        runCatching {
            val day = start.atZone(zone).toLocalDate()
            at(day, time, zone).takeIf { it.isAfter(start) } ?: at(day.plusDays(1), time, zone)
        }.getOrNull()
    }.minOrNull()?.takeIf { runCatching { CalendarOverlap.validate(start.toEpochMilli(), it.toEpochMilli()) }.isSuccess }

    private fun endingAt(start: Instant, clock: Clock, bare: Boolean, zone: ZoneId) =
        nextAfter(start, if (bare) listOf(clock.time, clock.time.plusHours(12)) else listOf(clock.time), zone)

    private val rangeLink = rx("\\s*(?:到|至|～|~|-|—|－)\\s*")
    private data class RangeEnd(val clock: Clock, val bare: Boolean)

    /** 下午三点到五点: the clock right after 到/至 is the end of the plan starting at the clock before it. */
    private fun chineseRangeEnd(text: String): RangeEnd? {
        val found = hourPattern.findAll(text).filter { it.groupValues[3] in setOf("点", "點") }.toList()
        for ((first, second) in found.zipWithNext()) {
            if (!rangeLink.matches(text.substring(first.range.last + 1, second.range.first))) continue
            bareChineseClocks(text).firstOrNull { it.position == second.range.first }?.let { return RangeEnd(it, true) }
            return clocks(text).firstOrNull { it.position == second.range.first }?.let { RangeEnd(it, false) }
        }
        return null
    }

    private fun clocks(text: String): List<Clock> {
        val values = mutableListOf<Clock>()
        colon.findAll(text).forEach { match ->
            if (!rx("^\\s*[ap]\\.?m").containsMatchIn(text.substring(match.range.last + 1))) {
                var hour = match.groupValues[1].toInt()
                val prefix = text.substring(maxOf(0, match.range.first - 5), match.range.first)
                if (hour in 1..12 && rx("中午\\s*$").containsMatchIn(prefix)) { if (hour in 1..3) hour += 12 }
                else if (hour in 1..12 && rx("(?:오후|저녁|밤|下午|晚上|傍晚|今晚|明晚)\\s*$").containsMatchIn(prefix)) hour = hour % 12 + 12
                else if (hour in 1..12 && rx("(?:오전|아침|새벽|上午|早上|早晨|凌晨|今早|明早)\\s*$").containsMatchIn(prefix)) hour %= 12
                values += Clock(LocalTime.of(hour, match.groupValues[2].toInt()), match.range.first)
            }
        }
        // Same meaning as the colon form ("at 1230" == "12:30"), so it follows the same 24-hour reading.
        EnglishClocks.digitless(text).forEach { (hour, minute, position) -> values += Clock(LocalTime.of(hour, minute), position) }
        midnight.findAll(text).forEach { values += Clock(LocalTime.MIDNIGHT, it.range.first) }
        noon.findAll(text).forEach { values += Clock(LocalTime.NOON, it.range.first) }
        rx("\\b(1[0-2]|0?[1-9])(?::([0-5]\\d))?\\s*([ap])\\.?m\\.?(?!\\w)").findAll(text).forEach { match ->
            values += Clock(LocalTime.of(match.groupValues[1].toInt() % 12 + if (match.groupValues[3].equals("p", true)) 12 else 0,
                match.groupValues[2].toIntOrNull() ?: 0), match.range.first)
        }
        rx("($numeral)\\s+(вечера|утра)\\b").findAll(text).forEach { match ->
            val hour = number(match.groupValues[1]) ?: return@forEach
            if (hour in 1..12) values += Clock(LocalTime.of(hour % 12 + if (match.groupValues[2].equals("вечера", true)) 12 else 0, 0), match.range.first)
        }
        hourPattern.findAll(text).forEach { match ->
            val (raw, minute) = spokenClock(match, text) ?: return@forEach
            val hour = qualified(raw, qualifier(match, text)) ?: return@forEach
            runCatching { LocalTime.of(hour, minute) }.getOrNull()?.let { values += Clock(it, match.range.first) }
        }
        germanEvening.findAll(text).forEach { match ->
            val hour = number(match.groupValues[1]) ?: return@forEach
            if (hour !in 6..11 && hour !in 13..23) return@forEach
            if (values.none { it.position in match.range }) values += Clock(LocalTime.of(if (hour <= 11) hour + 12 else hour, 0), match.groups[1]!!.range.first)
        }
        return values.sortedBy { it.position }
    }
    private fun date(text: String, today: LocalDate): LocalDate? {
        val candidates = mutableSetOf<LocalDate>()
        rx("\\b\\d{4}-\\d{2}-\\d{2}\\b").findAll(text).forEach {
            candidates += runCatching { LocalDate.parse(it.value) }.getOrNull() ?: return null
        }
        if (chineseUnresolved(text)) return null
        chineseMonthDay.findAll(text).forEach { candidates += chineseDate(it, today) ?: return null }
        chineseDayCounts.forEach { (pattern, days) -> if (pattern.containsMatchIn(text)) candidates += today.plusDays(days) }
        if (nextDay.containsMatchIn(text)) candidates += today.plusDays(1)
        if (sameDay.containsMatchIn(text)) candidates += today
        val nextWeek = rx("다음\\s*주|下(?:个|個)?(?:周|週|星期|礼拜|禮拜)|semaine prochaine|nächste\\w* woche|следующей неделе").containsMatchIn(text)
        weekdays.forEachIndexed { i, day -> if (day.containsMatchIn(text)) candidates +=
            if (nextWeek) today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(DayOfWeek.of(i + 1)))
            else today.with(TemporalAdjusters.next(DayOfWeek.of(i + 1))) }
        return candidates.singleOrNull()
    }
    private val chineseDatePatterns = listOf(chineseMonthDay) + chineseDayCounts.map { it.first }
    private fun hasDate(text: String) = nextDay.containsMatchIn(text) || sameDay.containsMatchIn(text) || weekdays.any { it.containsMatchIn(text) } ||
        rx("\\d{4}-\\d{2}-\\d{2}").containsMatchIn(text) || chineseDatePatterns.any { it.containsMatchIn(text) } || chineseUnresolved(text)
    internal fun hasExplicitDate(text: String) = hasDate(text) || ArabicActivities.hasDate(text)

    /** Hands-off all-day plans: a non-English event sentence with one explicit day and no clock. (key, day, personal) */
    internal fun undated(sentence: String, today: LocalDate, ownerSpeaking: Boolean): Triple<String, LocalDate, Boolean>? {
        if (!foreign.containsMatchIn(sentence) || negative.containsMatchIn(sentence) || reported.containsMatchIn(sentence) ||
            alternatives.containsMatchIn(sentence) || sentence.endsWith('?') || sentence.endsWith('？')) return null
        val event = events.firstOrNull { it.pattern.containsMatchIn(sentence) } ?: return null
        val timed = runCatching { clocks(sentence).isNotEmpty() }.getOrDefault(true) ||
            listOf(hourPattern, colon, midnight, noon).any { it.containsMatchIn(sentence) }
        if (timed || !hasDate(sentence)) return null
        val day = date(sentence, today) ?: return null
        return Triple(event.key, day, ownerSpeaking && personal.containsMatchIn(sentence))
    }
    internal fun timingFragment(text: String): Boolean {
        if (ArabicActivities.isArabic(text)) return ArabicActivities.timingFragment(text)
        var rest = text
        val patterns = listOf(nextDay, sameDay, hourPattern, colon, midnight, noon, rx("\\d{4}-\\d{2}-\\d{2}")) + weekdays + chineseDatePatterns
        val found = patterns.any { it.containsMatchIn(text) }
        patterns.forEach { rest = it.replace(rest, " ") }
        return found && rest.replace(rx("\\b(?:at|on|à|au|um|в|на)\\b|[\\s,.!。]"), "").isEmpty()
    }
    /** Every character must belong to a supported date, clock, or harmless connector. */
    fun changeStart(text: String, previous: Instant, capturedAt: Instant, zone: ZoneId): Instant? = runCatching {
        if (ArabicActivities.isArabic(text)) return ArabicActivities.changeStart(text, previous, capturedAt, zone)
        val times = clocks(text)
        require(times.size <= 1)
        val day = date(text, capturedAt.atZone(zone).toLocalDate())
        require(!hasDate(text) || day != null)
        val covered = BooleanArray(text.length)
        val datePatterns = listOf(nextDay, sameDay, rx("\\d{4}-\\d{2}-\\d{2}")) + weekdays + chineseDatePatterns
        val clockPatterns = listOf(hourPattern, colon, midnight, noon,
            rx("\\b(1[0-2]|0?[1-9])(?::([0-5]\\d))?\\s*([ap])\\.?m\\.?(?!\\w)"), rx("($numeral)\\s+(вечера|утра)\\b"))
        fun mark(pattern: Regex) { pattern.findAll(text).forEach { match -> match.range.forEach { covered[it] = true } } }
        datePatterns.forEach(::mark); clockPatterns.forEach(::mark)
        mark(rx("\\b(?:at|on|à|au|um|в|на)\\b|[\\s,.!。]"))
        require(covered.all { it })
        require(times.isNotEmpty() || (day != null && clockPatterns.none { it.containsMatchIn(text) }))
        at(day ?: previous.atZone(zone).toLocalDate(), times.singleOrNull()?.time ?: previous.atZone(zone).toLocalTime(), zone)
            .takeIf { it.isAfter(capturedAt) }
    }.getOrNull()
    private fun at(day: LocalDate, time: LocalTime, zone: ZoneId) = TimeResolver.parseEditor("$day ${time.toString().take(5)}", zone)
    fun hasEvent(text: String) = ArabicActivities.kind(text) != null || (foreign.containsMatchIn(text) && events.any { it.pattern.containsMatchIn(text) })
    fun bareEventKey(text: String): String? = ArabicActivities.bareKind(text) ?: events.firstOrNull { it.pattern.matches(text) }?.key
    fun eventKey(text: String): String? {
        ArabicActivities.kind(text)?.let { return it }
        val found = events.mapNotNull { word -> word.pattern.find(text)?.let { it.range.first to word.key } }.toMutableList()
        englishKeys.findAll(text).forEach { found += it.range.first to it.value.lowercase() }
        return found.minByOrNull { it.first }?.second
    }
    fun eventName(text: String): String? = ArabicActivities.name(text) ?: if (!hasEvent(text)) null else events.mapNotNull { it.pattern.find(text) }.minByOrNull { it.range.first }?.value
    fun referenceOpening(title: String, start: Instant, zone: ZoneId): String? = eventName(title)?.let {
        val local = start.atZone(zone)
        "$it ${local.toLocalDate()} ${local.toLocalTime().toString().take(5)}."
    }
    fun isContinuation(text: String) = ArabicActivities.isContinuation(text) || endMarker.containsMatchIn(text) || durationMarker.containsMatchIn(text) || place(text).let { it.name != null || it.address != null }
    private val alternatives = rx("또는|아니면|혹은|或者|还是|還是|\\b(?:ou|oder|или)\\b")

    fun resolveEnd(text: String, start: Instant, source: Transcript): Instant? {
        if (ArabicActivities.isArabic(text)) return ArabicActivities.resolveEnd(text, start, source)
        if (negative.containsMatchIn(text)) return null
        if (durationMarker.containsMatchIn(text)) {
            val length = duration.find(text) ?: return null
            val unit = if (rx("^(?:분|分钟|分鐘|minute|minuten|минут)").containsMatchIn(length.groupValues[4])) 60L else 3600L
            val whole = if (length.groupValues[3].isNotEmpty()) 0 else number(length.groupValues[1]) ?: return null
            val half = length.groupValues[2].isNotEmpty() || length.groupValues[3].isNotEmpty()
            return runCatching {
                val end = start.plusSeconds(whole * unit + if (half) unit / 2 else 0L)
                CalendarOverlap.validate(start.toEpochMilli(), end.toEpochMilli()); end
            }.getOrNull()
        }
        if (!endMarker.containsMatchIn(text)) return null
        val bare = bareChineseClocks(text)
        if (alternatives.containsMatchIn(text) && clocks(text).size + bare.size > 1) return null
        val clock = clocks(text).lastOrNull()
        // 五点结束 after a 3 pm start: the next 5 o'clock, if any date named is the start's own day.
        bare.lastOrNull()?.takeIf { clock == null || it.position > clock.position }?.let { end ->
            val startDay = start.atZone(source.zoneId).toLocalDate()
            if (hasDate(text) && date(text, source.capturedAt.atZone(source.zoneId).toLocalDate()) != startDay) return null
            return endingAt(start, end, bare = true, source.zoneId)
        }
        val time = clock?.time ?: return null
        return runCatching {
            val startDay = start.atZone(source.zoneId).toLocalDate()
            val explicit = date(text, source.capturedAt.atZone(source.zoneId).toLocalDate())
            if (hasDate(text) && explicit == null) return null
            var day = explicit ?: startDay
            var end = at(day, time, source.zoneId)
            if (!end.isAfter(start) && (explicit == null || explicit == startDay)) { day = day.plusDays(1); end = at(day, time, source.zoneId) }
            CalendarOverlap.validate(start.toEpochMilli(), end.toEpochMilli()); end
        }.getOrNull()
    }
    private fun place(text: String): PlaceHint {
        val explicit = listOf(
            rx("장소(?:는|가)\\s*(.+?)(?:입니다|이에요|예요|이다|[.!?。]|$)"),
            rx("(?:\\d{1,2}|열한|열두|다섯|여섯|여덟|일곱|아홉|열|한|두|세|네)\\s*시(?:에)?\\s+(.+?)에서"),
            rx("(?:地点|地點|场地|場地)(?:是|在)?\\s*(.+?)(?:[.!?。]|$)"),
            rx("(?:le lieu est|lieu est|der ort ist|место(?: встречи)?[: ]+)\\s*(.+?)(?:[.!?。]|$)"),
            rx("在\\s*(.+?)(?:举办|舉辦|举行|舉行|有|[.!?。]|$)"),
            rx("(?=(?:^|\\s)(?:à|au|chez|bei|im|в)\\s+([^\\d].+?)(?:[.!?。]|$))"),
        ).flatMap { it.findAll(text).map { found -> found.groupValues[1].trim() }.toList() }
            .firstOrNull { clocks(it).isEmpty() }
        val address = listOf(rx("주소(?:는|가)\\s*(.+?)(?:입니다|이에요|예요|[.!?。]|$)"),
            rx("地址(?:是|为|為)?\\s*(.+?)(?:[.!?。]|$)"),
            rx("(?:l['’]adresse est|die adresse ist|адрес[: ]+)\\s*(.+?)(?:[.!?。]|$)"))
            .firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.trim() }
        val english = PlaceHints.extract(text)
        return PlaceHint(explicit?.takeIf { it.length in 2..120 } ?: english.name, address ?: english.address)
    }

    fun extract(source: Transcript, informationalOnly: Boolean): List<ProposedCommitment> {
        if (!source.processingAllowed || (source.speaker != Speaker.USER && !(informationalOnly && source.speaker == Speaker.OTHER))) return emptyList()
        val sentences = Sentences.split(source.text)
        return ArabicActivities.extract(source, informationalOnly) + sentences.mapIndexedNotNull { index, sentence ->
            if (!foreign.containsMatchIn(sentence) || negative.containsMatchIn(sentence) || habitual.containsMatchIn(sentence) ||
                sentence.endsWith('?') || sentence.endsWith('？') || chineseQuestion.containsMatchIn(sentence)) return@mapIndexedNotNull null
            val event = events.firstOrNull { it.pattern.containsMatchIn(sentence) } ?: return@mapIndexedNotNull null
            val range = chineseRangeEnd(sentence)
            val times = clocks(sentence).filter { it.position != range?.clock?.position }
            val ending = endMarker.containsMatchIn(sentence)
            // 下午三点开会，五点结束: a start clock followed by an end with no 上午/下午 of its own.
            val bareEnd = ending && times.isNotEmpty() && bareChineseClocks(sentence).any { it.position > times.first().position }
            if (times.isEmpty() || (times.size == 1 && ending && !bareEnd)) return@mapIndexedNotNull null
            if (times.size > 1 && (times.size != 2 || !endMarker.containsMatchIn(sentence) || alternatives.containsMatchIn(sentence))) return@mapIndexedNotNull null
            // Never skip an earlier unresolved clock to borrow a later statement's clear time.
            if (hourPattern.find(sentence)?.range?.first?.let { it < times.first().position } == true) return@mapIndexedNotNull null
            val localDay = source.capturedAt.atZone(source.zoneId).toLocalDate()
            val explicit = date(sentence, localDay)
            if (hasDate(sentence) && explicit == null) return@mapIndexedNotNull null
            val start = runCatching {
                var value = at(explicit ?: localDay, times.first().time, source.zoneId)
                if (explicit == null && !value.isAfter(source.capturedAt)) value = at(localDay.plusDays(1), times.first().time, source.zoneId)
                value.takeIf { it.isAfter(source.capturedAt) }
            }.getOrNull() ?: return@mapIndexedNotNull null
            // 三点到五点或者六点: the start is clear but the end is a choice, so it stays unknown.
            var end: Instant? = range?.takeUnless { alternatives.containsMatchIn(sentence) }?.let { endingAt(start, it.clock, it.bare, source.zoneId) }
            var venue = place(sentence)
            val evidence = mutableListOf(sentence)
            for (following in sentences.drop(index).take(24)) {
                if (following != sentence) {
                    val other = events.filter { it.pattern.containsMatchIn(following) }
                    if (other.any { it.key != event.key } || (other.isNotEmpty() && clocks(following).isNotEmpty() && !endMarker.containsMatchIn(following))) break
                    if (negative.containsMatchIn(following) || following.endsWith('?') || following.endsWith('？') || !isContinuation(following)) continue
                }
                val foundEnd = resolveEnd(following, start, source)
                val foundPlace = place(following)
                if (foundEnd != null) end = foundEnd
                if (foundPlace.name != null || foundPlace.address != null) {
                    val changed = foundPlace.name != null && venue.name != null && !foundPlace.name.equals(venue.name, true)
                    venue = PlaceHint(foundPlace.name ?: venue.name, foundPlace.address ?: if (changed) null else venue.address)
                }
                if (foundEnd != null || foundPlace.name != null || foundPlace.address != null) evidence += following
            }
            val attending = !informationalOnly && source.speaker == Speaker.USER &&
                (personal.containsMatchIn(sentence) || germanAttendance.matches(sentence)) && !reported.containsMatchIn(sentence)
            ProposedCommitment(sentence.trimEnd('.', '!', '。').take(500), evidence.distinct().joinToString("\n"), source.capturedAt, source.zoneId,
                (if (attending) "Personal plan detected; verify ownership. " else "Attendance is unconfirmed. ") +
                    (if (explicit == null) "Date inferred from the next occurrence; check it. " else "") +
                    "Basic multilingual rule; check activity times and place. " + if (end == null) "End time is unknown." else "End may be approximate.",
                start, end, informational = !attending, placeName = venue.name, placeAddress = venue.address)
        }
    }
}
