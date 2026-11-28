package io.github.wilsonnet.droidsentenceminer.video.subs

import io.github.wilsonnet.droidsentenceminer.lang.en.EnglishLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ja.JapaneseLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTextTest {
    private fun card(text: String) = SubtitleText.forCard(text = text, language = JapaneseLanguage)

    private fun cue(text: String) = SubtitleCue(startMs = 0L, endMs = 1_000L, text = text)

    @Test
    fun `speaker labels go, half-width katakana is normalized, wrapped lines join`() {
        assertEquals("ドモンさん また ホナミさんからメール来てますよ", card("(ｼｵﾝ)ﾄﾞﾓﾝさん また ﾎﾅﾐさんから\nﾒｰﾙ来てますよ"))
        assertEquals("まだ続いていたのか？よくやるな お前も", card("(ｱﾔｾ)まだ続いていたのか？\nよくやるな お前も"))
        assertEquals("はい", card("（竜也）はい"))
    }

    @Test
    fun `a speaker change inside one cue becomes a space`() {
        assertEquals("竜也 はい", card("(ﾕｳﾘ)竜也\n(竜也)はい"))
        assertEquals("ええっ!? でも", card("ええっ!?\n(竜也)でも"))
    }

    @Test
    fun `narration brackets are unwrapped, label-only lines dropped`() {
        assertEquals("西暦３０００年の未来人たちと", card("(ﾅﾚｰﾀｰ)\n<西暦３０００年の未来人たちと"))
        assertEquals("１人の男が出会った", card("１人の男が出会った>"))
        assertEquals("新しい時を刻むために", card("＜新しい時を刻むために＞"))
        assertEquals("タイムレンジャー ケースファイル２５「とぎれた信頼」", card("<ﾀｲﾑﾚﾝｼﾞｬｰ ｹｰｽﾌｧｲﾙ２５\n｢とぎれた信頼｣>"))
    }

    @Test
    fun `music and sound-effect lines are empty for cards and non-speech for sync`() {
        assertEquals("", card("♬～"))
        assertEquals("", card("(銃声)"))
        assertEquals("", card("（爆発音）\n♪～"))
        assertTrue(SubtitleText.isNonSpeech(cue = cue("♬～"), language = JapaneseLanguage))
        assertTrue(SubtitleText.isNonSpeech(cue = cue("(銃声)"), language = JapaneseLanguage))
        assertTrue(SubtitleText.isNonSpeech(cue = cue("♪ 時を越えて ♪"), language = JapaneseLanguage))
        assertTrue(SubtitleText.isNonSpeech(cue = cue("看板").copy(isSign = true), language = JapaneseLanguage))
        assertFalse(SubtitleText.isNonSpeech(cue = cue("(ﾕｳﾘ)竜也"), language = JapaneseLanguage))
    }

    @Test
    fun `english captions join with spaces and lose SDH labels`() {
        assertEquals("Where are you going?", SubtitleText.forCard(text = "JOHN: Where are you\ngoing?", language = EnglishLanguage))
        assertEquals("Hi. Hello.", SubtitleText.forCard(text = "- Hi.\n- Hello.", language = EnglishLanguage))
        assertEquals("", SubtitleText.forCard(text = "[door slams]", language = EnglishLanguage))
    }

    @Test
    fun `half-width normalization leaves other text alone`() {
        assertEquals("ガンバレ！ ＡＢＣ abc", SubtitleText.normalizeHalfwidth("ｶﾞﾝﾊﾞﾚ！ ＡＢＣ abc"))
        assertEquals("(ユウリ)竜也\n(竜也)はい", SubtitleText.forDisplay("(ﾕｳﾘ)竜也\n(竜也)はい"))
    }
}
