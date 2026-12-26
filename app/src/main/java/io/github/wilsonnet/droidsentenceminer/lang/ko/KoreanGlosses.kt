package io.github.wilsonnet.droidsentenceminer.lang.ko

/** Short English for the endings and particles learners meet daily, shown with their name in the popup. */
@Suppress("MultilineRawStringIndentation") // ktlint wants the tables level with their quotes.
internal object KoreanGlosses {
    private val GLOSSES =
        """
        -다|plain
        -아/어|casual
        -아/어요|polite
        -(스)ㅂ니다|formal
        -(스)ㅂ니까|formal question
        -(느)ㄴ다|plain present
        -았/었|past
        -았/었었|distant past
        -겠|will, would
        -(으)시|honorific
        -(으)세요|polite honorific
        -(으)십시오|formal command
        -(으)ㅂ시다|formal "let's"
        -자|"let's"
        -아/어라|command
        -(으)라|command, quoted
        -고|and
        -지만|but
        -(으)면|if, when
        -(으)니까|because, since
        -(으)니|as, since; question
        -아/어서|so, and then
        -아/어도|even if
        -아/어야|only if, must
        -아/어야지|should
        -(으)면서|while
        -(으)며|and, while
        -(으)려고|in order to
        -(으)려|about to
        -(으)러|to go and do
        -(으)려면|if one means to
        -(으)려는|intending to
        -게|so that, -ly
        -도록|so that
        -기|-ing (noun)
        -(으)ㅁ|-ing, -ness (noun)
        -는|present modifier
        -(으)ㄴ|modifier
        -(으)ㄹ|future modifier
        -던|used to, past modifier
        -(으/느)ㄴ데|but, and (background)
        -(으/느)ㄴ지|whether
        -(으)ㄹ지|whether … will
        -(으/느)ㄴ가|question
        -(으)ㄹ까|shall, I wonder
        -(으)ㄹ게|I will
        -(으)ㄹ래|want to
        -(으)ㄹ걸|probably; should have
        -(으)ㄹ수록|the more …
        -(으)ㄹ 거야|will
        -(으)ㄹ 거예요|will, polite
        -(으)ㄹ 것이다|will
        -(으)ㄹ 것입니다|will, formal
        -(으)ㄹ 거다|will
        -(으)ㄹ 겁니다|will, formal
        -지|isn't it, negation stem
        -죠|isn't it, polite
        -지요|isn't it, polite
        -잖|as you know
        -네|oh, I see
        -군|I see
        -구나|I see
        -는구나|I see
        -거든|you see; if
        -거나|or
        -다가|while, then
        -자마자|as soon as
        -느라고|because of doing
        -나|question; or
        -(으)냐|question
        -니|question
        -더라|I saw that
        -더라도|even if
        -던데|I noticed that
        -든지|or, whatever
        -기에|because
        -길래|because
        -므로|because (written)
        -(으)므로|because (written)
        -듯이|as if
        -듯|as if
        -((느)ㄴ)다고|quoted
        -((느)ㄴ)다는|quoted, modifier
        -((느)ㄴ)다면|if
        -((느)ㄴ)대|I hear
        -((느)ㄴ)대요|I hear, polite
        -(으)라고|quoted; as
        -(으)라는|called; quoted command
        -(으)라면|if it is
        -라서|because it is
        -자고|quoted "let's"
        -(으)냐고|quoted question
        -아/어지다|become
        -아/어 주다|do for someone
        -아/어 드리다|do for someone, humble
        -아/어 보다|try doing
        -아/어 버리다|do completely
        -아/어 놓다|do in advance
        -아/어 두다|do in advance
        -아/어 내다|manage to
        -아/어 가다|go on doing
        -아/어 오다|have been doing
        -아/어 대다|do repeatedly
        -아/어 하다|show a feeling
        -아/어 있다|be in a state
        -아/어야 하다|must
        -아/어야 되다|must
        -고 있다|be doing
        -고 싶다|want to
        -고 싶어하다|wants to
        -고 계시다|be doing, honorific
        -지 않다|not
        -지 못하다|cannot
        -지 말다|don't
        -게 하다|make someone
        -게 되다|come to
        -(으)ㄹ 수 있다|can
        -(으)ㄹ 수 없다|cannot
        -(으)ㄴ/는/(으)ㄹ 것 같다|seem
        어간|stem
        은|topic
        는|topic
        이|subject
        가|subject
        을|object
        를|object
        의|of
        도|also, even
        만|only
        까지|until, even
        부터|from
        조차|even
        마저|even
        밖에|only (with negative)
        뿐|only
        마다|every
        대로|as
        만큼|as much as
        처럼|like
        같이|like
        보다|than
        에|at, to
        에서|at, from
        에게|to someone
        에게서|from someone
        한테|to someone
        한테서|from someone
        께|to someone, honorific
        께서|subject, honorific
        으로|by, toward
        로|by, toward
        으로서|as
        로서|as
        으로써|by means of
        로써|by means of
        와|and, with
        과|and, with
        하고|and, with
        랑|and, with
        이랑|and, with
        들|plural
        요|polite
        이나|or, as many as
        나|or, as many as
        이라도|at least
        라도|at least
        이다|to be
        인|to be, modifier
        이에요|to be, polite
        입니다|to be, formal
        이야|to be, casual
        """.trimIndent().lines().associate {
            it.substringBefore('|') to it.substringAfter('|')
        }

    /** "-았/었 (past)", or the bare [name] for the rarer ones. */
    fun label(name: String): String {
        val gloss = GLOSSES[name]
        return if (gloss == null) name else "$name ($gloss)"
    }
}
