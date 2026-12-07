package com.sidekick.core

import java.time.Instant
import java.time.ZoneId
import kotlin.test.*

class LocalizedActivitiesTest {
    @Test fun `spaced Korean end time refines an English party without rewriting evidence`() {
        val at = Instant.parse("2026-11-13T17:00:00Z")
        val text = "The party starts tomorrow at 8pm at The James.\n내일 있을 파 티는 자 정에 끝날 예정이에요."
        val result = ActivityTiming.extract(Transcript(text, at, ZoneId.of("America/New_York"), Speaker.OTHER, true), true).single()
        assertEquals(Instant.parse("2026-11-15T05:00:00Z"), result.activityEndAt)
        assertTrue(result.evidence.contains("파 티는 자 정에"))
        val wrong = text.replace("파 티", "회의")
        assertNull(ActivityTiming.extract(Transcript(wrong, at, ZoneId.of("America/New_York"), Speaker.OTHER, true), true).single().activityEndAt)
    }
    @Test fun `alternative local clocks and conflicting date forms are never chosen arbitrarily`() {
        listOf("내일 오후 8시 또는 오후 9시에 파티가 있어요.", "明天晚上八点或者晚上九点有派对。",
            "Il y a une fête demain à 20 heures ou 21 heures.", "Morgen ist eine Party um 20 Uhr oder 21 Uhr.",
            "Завтра вечеринка в 20:00 или 21:00.", "내일 2026-11-12 오후 8시에 파티가 있어요.")
            .forEach { assertTrue(ActivityTiming.extract(source(it)).isEmpty(), it) }
    }
    private val now = Instant.parse("2026-10-23T17:00:00Z")
    private fun source(text: String) = Transcript(text, now, ZoneId.of("America/Chicago"), Speaker.USER, true)
    private val examples = listOf(
        "내일 오후 8시에 The James에서 파티가 있어요. 자정에 끝나요.",
        "明天晚上八点在The James有派对。午夜结束。",
        "Il y a une fête demain à vingt heures au The James. Ça finit à minuit.",
        "Morgen ist eine Party um 20 Uhr im The James. Sie endet um Mitternacht.",
        "Завтра вечеринка в 20:00 в The James. Она закончится в полночь.",
    )
    @Test fun `all five languages retain source venue and resolve next-day midnight`() {
        examples.forEach { text ->
            val result = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse("2026-10-25T01:00:00Z"), result.activityStartAt, text)
            assertEquals(Instant.parse("2026-10-25T05:00:00Z"), result.activityEndAt, text)
            assertEquals("The James", result.placeName, text)
            assertTrue(result.informational)
            assertTrue(result.evidence.lines().all { text.contains(it) })
        }
    }
    @Test fun `Korean word hours five six eleven and twelve keep the venue`() {
        for ((hour, utc) in listOf("다섯" to "2026-10-24T22:00:00Z", "여섯" to "2026-10-24T23:00:00Z", "열한" to "2026-10-25T04:00:00Z")) {
            val text = "내일 오후 ${hour}시에 The James에서 파티가 있어요."
            val result = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse(utc), result.activityStartAt, text)
            assertEquals("The James", result.placeName, text)
        }
    }
    @Test fun `live Pixel bilingual script lines resolve date and time`() {
        val at = Instant.parse("2026-11-14T05:26:00Z"); val zone = ZoneId.of("America/New_York")
        val pipeline = CommitmentPipeline(RuleIntentExtractor())
        mapOf(
            "금요일 오전 10시에 dentist appointment 있어요." to "2026-11-20T15:00:00Z",
            "금요일 오전 10시에 덴티스트 어포인트먼트 있어요." to "2026-11-20T15:00:00Z",
            "수요일 저녁 7시에 친구랑 저녁 먹어요." to "2026-11-19T00:00:00Z",
            "수요일 저녁 7 시에 친랑 저녁 먹 어요." to "2026-11-19T00:00:00Z",
            "I'm meeting with Sarah for lunch at 1230 on Monday 월요일 점심 약속이에요." to "2026-11-16T17:30:00Z",
            "i'm meeting with sarah for lunch at twelve thirty on monday 월요일 점심 약속이에요" to "2026-11-16T17:30:00Z",
        ).forEach { (text, utc) ->
            val input = Transcript(text, at, zone, Speaker.USER, true)
            val result = ActivityTiming.merge(input, pipeline.process(input)).single()
            assertEquals(Instant.parse(utc), result.activityStartAt, text)
            assertNull(result.placeName, text)
        }
    }
    @Test fun `negative conditional and ambiguous local statements are not invented`() {
        listOf("내일 오후 8시에 파티가 없어요.", "明天晚上八点没有派对。", "Il n'y a pas de fête demain à 20 heures.",
            "Morgen ist keine Party um 20 Uhr.", "Завтра не будет вечеринки в 20:00.",
            "아마 내일 오후 8시에 파티가 있어요.", "如果明天晚上八点有派对。", "Vielleicht ist morgen eine Party um 20 Uhr.",
            "내일 8시에 파티가 있어요.", "明天八点有派对。", "Il y a une fête demain à huit heures.")
            .forEach { assertTrue(ActivityTiming.extract(source(it)).isEmpty(), it) }
    }
    @Test fun `explicit self attendance is personal only for the enrolled user`() {
        listOf("저는 내일 오후 8시에 파티에 갈 거예요.", "我明天晚上八点去参加派对。", "Je vais à la fête demain à 20 heures.",
            "Ich werde morgen zur Party um 20 Uhr gehen.", "Я пойду на вечеринку завтра в 20:00.")
            .forEach { text ->
                assertFalse(ActivityTiming.extract(source(text)).single().informational, text)
                assertTrue(ActivityTiming.extract(source(text).copy(speaker = Speaker.OTHER)).isEmpty())
                assertTrue(ActivityTiming.extract(source(text).copy(speaker = Speaker.OTHER), informationalOnly = true).single().informational)
                assertTrue(ActivityTiming.extract(source(text).copy(processingAllowed = false)).isEmpty())
            }
    }
    @Test fun `cross-language end corrections retain original evidence`() {
        val text = "내일 오후 8시에 파티가 있어요. It ends at midnight."
        val activity = ActivityTiming.extract(source(text)).single()
        assertEquals(Instant.parse("2026-10-25T05:00:00Z"), activity.activityEndAt)
        val inverse = ActivityTiming.extract(source("There's a party tomorrow at 8pm. 자정에 끝나요.")).single()
        assertEquals(activity.activityEndAt, inverse.activityEndAt)
        assertEquals(Instant.parse("2026-10-25T01:30:00Z"), ActivityTiming.extract(source("내일 party at 8:30pm.")).single().activityStartAt)
        assertEquals(Instant.parse("2026-10-25T01:30:00Z"), ActivityTiming.extract(source("明天晚上8:30有派对。")).single().activityStartAt)
    }
    @Test fun `Chinese minutes quarter hours and times of day are read exactly`() {
        mapOf(
            "明天晚上八点十五分有派对。" to "2026-10-25T01:15:00Z", "明天晚上八點十五分有派對。" to "2026-10-25T01:15:00Z",
            "明天晚上八点一刻有派对。" to "2026-10-25T01:15:00Z", "明天晚上八点三刻有派对。" to "2026-10-25T01:45:00Z",
            "明天晚上八点二十有派对。" to "2026-10-25T01:20:00Z", "明天晚上八点零五有派对。" to "2026-10-25T01:05:00Z",
            "明天晚上八点五分有派对。" to "2026-10-25T01:05:00Z", "今晚八点有派对。" to "2026-10-24T01:00:00Z",
            "明天中午一点有会议。" to "2026-10-24T18:00:00Z", "明天中午十二点有会议。" to "2026-10-24T17:00:00Z",
            "明天中午有会议。" to "2026-10-24T17:00:00Z", "明天凌晨两点有会议。" to "2026-10-24T07:00:00Z",
            "明天傍晚六点有派对。" to "2026-10-24T23:00:00Z", "明早八点有会议。" to "2026-10-24T13:00:00Z",
        ).forEach { (text, utc) -> assertEquals(Instant.parse(utc), ActivityTiming.extract(source(text)).single().activityStartAt, text) }
    }
    @Test fun `Chinese day counts month days and weekdays name their own date`() {
        mapOf(
            "后天晚上八点有派对。" to "2026-10-26T01:00:00Z", "後天晚上八點有派對。" to "2026-10-26T01:00:00Z",
            "大后天晚上八点有派对。" to "2026-10-27T01:00:00Z", "11月5号晚上八点有派对。" to "2026-11-06T02:00:00Z",
            "十一月五日晚上八点有派对。" to "2026-11-06T02:00:00Z", "2026年12月25日晚上八点有派对。" to "2026-12-26T02:00:00Z",
            "礼拜五晚上八点有派对。" to "2026-10-31T01:00:00Z", "明天晚上八点在3号楼有会议。" to "2026-10-25T01:00:00Z",
        ).forEach { (text, utc) ->
            val activity = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse(utc), activity.activityStartAt, text)
            assertFalse(activity.needsReview.contains("Date inferred"), text)
        }
        val monday = Instant.parse("2026-10-26T17:00:00Z")
        for (text in listOf("下周五晚上八点有派对。", "下星期五晚上八点有派对。", "下礼拜五晚上八点有派对。"))
            assertEquals(Instant.parse("2026-11-07T02:00:00Z"), ActivityTiming.extract(source(text).copy(capturedAt = monday)).single().activityStartAt, text)
    }
    @Test fun `unclear Chinese days and clocks are not guessed`() {
        listOf("周末晚上八点有派对。", "明后天晚上八点有派对。", "下下周五晚上八点有派对。", "下个月晚上八点有派对。",
            "5号晚上八点有派对。", "2月29号晚上八点有派对。", "明天晚上十二点有派对。", "明天晚上八点五有派对。",
            "明天晚上八点十五分钟有派对。", "明天晚上八点三个人有派对。")
            .forEach { assertTrue(ActivityTiming.extract(source(it)).isEmpty(), it) }
    }
    @Test fun `common Chinese plan words are recognized`() {
        mapOf(
            "明天下午三点开会。" to "2026-10-24T20:00:00Z", "明天下午三點開會。" to "2026-10-24T20:00:00Z",
            "明天上午九点上课。" to "2026-10-24T14:00:00Z", "明天中午十二点吃午饭。" to "2026-10-24T17:00:00Z",
            "明天早上八点吃早餐。" to "2026-10-24T13:00:00Z", "明天晚上七点吃晚饭。" to "2026-10-25T00:00:00Z",
            "明天晚上七点吃饭。" to "2026-10-25T00:00:00Z", "明天下午两点面试。" to "2026-10-24T19:00:00Z",
            "明天下午四点看医生。" to "2026-10-24T21:00:00Z", "明天晚上七点见面。" to "2026-10-25T00:00:00Z",
            "明天晚上八点看电影。" to "2026-10-25T01:00:00Z", "明天晚上八点有演唱会。" to "2026-10-25T01:00:00Z",
        ).forEach { (text, utc) -> assertEquals(Instant.parse(utc), ActivityTiming.extract(source(text)).single().activityStartAt, text) }
    }
    @Test fun `Chinese habits questions and negations are not plans`() {
        listOf("我每天晚上七点吃饭。", "我们通常下午三点开会。", "每个星期五晚上八点上课。", "明天下午三点开会吗",
            "明天下午三点开会吗？", "明天下午三点不开会。", "我昨天下午三点开会了。")
            .forEach { assertTrue(ActivityTiming.extract(source(it)).isEmpty(), it) }
        assertEquals(1, ActivityTiming.extract(source("明天晚上八点有派对，每个人都会去。")).size)
    }
    @Test fun `Chinese plan words match saved events when cancelling`() {
        assertTrue(EventChange.parse("取消开会。")!!.matches("明天下午三点有会议"))
        assertTrue(EventChange.parse("取消开会。")!!.matches("Meeting with Alice tomorrow at 3pm"))
        assertTrue(EventChange.parse("取消午饭。")!!.matches("明天中午十二点吃午饭"))
        assertFalse(EventChange.parse("取消午饭。")!!.matches("Meeting with Alice tomorrow at 3pm"))
        // Chinese-only types must not change the type of existing English titles.
        assertEquals("meeting", LocalizedActivities.eventKey("Lunch meeting with Bob"))
        assertTrue(EventChange.parse("회의를 취소해줘.")!!.matches("Lunch meeting with Bob"))
    }
    @Test fun `Chinese time ranges and end statements give the end time`() {
        mapOf(
            "明天下午三点到五点开会。" to "2026-10-24T22:00:00Z", "明天下午三点至五点开会。" to "2026-10-24T22:00:00Z",
            "明天下午3点-5点开会。" to "2026-10-24T22:00:00Z", "明天下午三点到下午五点开会。" to "2026-10-24T22:00:00Z",
            "明天下午三点开会，五点结束。" to "2026-10-24T22:00:00Z", "明天下午三点开会。五点结束。" to "2026-10-24T22:00:00Z",
            "明天下午三点开会。下午五点散会。" to "2026-10-24T22:00:00Z", "明天下午三点开会，四点半结束。" to "2026-10-24T21:30:00Z",
            "明天下午三点开会，持续两个小时。" to "2026-10-24T22:00:00Z", "明天下午三点开会，持续一个半小时。" to "2026-10-24T21:30:00Z",
            "明天下午三点开会，持续半小时。" to "2026-10-24T20:30:00Z",
        ).forEach { (text, utc) ->
            val activity = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse("2026-10-24T20:00:00Z"), activity.activityStartAt, text)
            assertEquals(Instant.parse(utc), activity.activityEndAt, text)
        }
        // An end without 上午/下午 is the next such clock after the start, even past noon or midnight.
        mapOf(
            "明天上午十点到十二点上课。" to ("2026-10-24T15:00:00Z" to "2026-10-24T17:00:00Z"),
            "明天上午九点上课。中午十二点下课。" to ("2026-10-24T14:00:00Z" to "2026-10-24T17:00:00Z"),
            "明天晚上十点到十二点有派对。" to ("2026-10-25T03:00:00Z" to "2026-10-25T05:00:00Z"),
            "明天晚上八点到一点有派对。" to ("2026-10-25T01:00:00Z" to "2026-10-25T06:00:00Z"),
            "明天下午两点半到四点一刻面试。" to ("2026-10-24T19:30:00Z" to "2026-10-24T21:15:00Z"),
        ).forEach { (text, times) ->
            val activity = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse(times.first), activity.activityStartAt, text)
            assertEquals(Instant.parse(times.second), activity.activityEndAt, text)
        }
    }
    @Test fun `unclear Chinese ends keep the start but not a guessed end`() {
        for (text in listOf("明天下午三点到五点或者六点开会。", "明天下午三点开会，五点或者六点结束。", "明天下午三点开会。后天五点结束。", "明天下午三点到公司开会。")) {
            val activity = ActivityTiming.extract(source(text)).single()
            assertEquals(Instant.parse("2026-10-24T20:00:00Z"), activity.activityStartAt, text)
            assertNull(activity.activityEndAt, text)
        }
        for (text in listOf("三点到五点开会。", "五点结束的会议，明天下午三点开始。"))
            assertTrue(ActivityTiming.extract(source(text)).isEmpty(), text)
    }
    @Test fun `another activity breaks local pronoun association`() {
        val activity = ActivityTiming.extract(source("내일 오후 8시에 파티가 있어요. 내일 오후 9시에 회의가 있어요. 자정에 끝나요."))
        assertEquals(2, activity.size)
        assertNull(activity[0].activityEndAt)
        assertNotNull(activity[1].activityEndAt)
    }
    @Test fun `weekday and place corrections are grounded`() {
        val activity = ActivityTiming.extract(source("금요일 오후 8시에 파티가 있어요. 장소는 The James예요. 장소는 The Sylvee예요. 주소는 25 S Livingston Street예요.")).single()
        assertEquals(Instant.parse("2026-10-31T01:00:00Z"), activity.activityStartAt)
        assertEquals("The Sylvee", activity.placeName)
        assertEquals("25 S Livingston Street", activity.placeAddress)
    }
    @Test fun `explicit local durations and quoted ownership remain conservative`() {
        listOf("내일 오후 8시에 파티가 있어요. 2시간 동안 해요.", "明天晚上八点有派对。持续两小时。",
            "Une fête demain à 20 heures. Ça dure deux heures.", "Morgen ist eine Party um 20 Uhr. Sie dauert zwei Stunden.",
            "Завтра вечеринка в 20:00. Она длится два часа.").forEach {
            assertEquals(Instant.parse("2026-10-25T03:00:00Z"), ActivityTiming.extract(source(it)).single().activityEndAt, it)
        }
        assertTrue(ActivityTiming.extract(source("Il dit «Je vais à la fête demain à 20 heures».")).single().informational)
        assertTrue(ActivityTiming.extract(source("2026-02-30 오후 8시에 파티가 있어요.")).isEmpty())
        assertTrue(ActivityTiming.extract(source("Une réunion le 2026-11-01 à 1:30.")).isEmpty())
        assertTrue(ActivityTiming.extract(source("Une fête demain lundi à 20 heures.")).isEmpty())
        val monday = source("다음 주 금요일 오후 8시에 파티가 있어요.").copy(capturedAt = Instant.parse("2026-10-26T17:00:00Z"))
        assertEquals(Instant.parse("2026-11-07T02:00:00Z"), ActivityTiming.extract(monday).single().activityStartAt)
    }
}
