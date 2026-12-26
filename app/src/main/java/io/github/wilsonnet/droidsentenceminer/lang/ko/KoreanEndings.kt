package io.github.wilsonnet.droidsentenceminer.lang.ko

/**
 * The verb, adjective and 이다 endings [KoreanRules] undoes, ported from Yomitan's Korean transforms
 * (`ext/js/language/ko/korean-transforms.js`, GPL-3.0) into one line per ending shape:
 *
 * `shape hosts prefinals : endings` — hosts are v(erb), a(djective), i(da); prefinals the pre-final
 * endings it can follow: p (았/었), f (겠), e ((으)시) and the old polite o b s t u j k l and d (더);
 * `-` is none and `_` a space inside an ending. The shapes are explained at [KoreanRules].
 */
@Suppress("MultilineRawStringIndentation") // ktlint wants the tables level with their quotes.
internal object KoreanEndings {
    /** Endings of one shape, named after it: `eu … : 면` is -(으)면. */
    val SIMPLE =
        """
        plain vai pfbe : 거나 거늘 거니 건
        plain vai pfe : 거니와 거던 거드면 거든 거들랑 건마는 건만 걸랑 것마는 구려 구료 구만 구먼 구면 군 기 기로 기에 긴 길 다가는 단 더구나 더구려 더구료 더구만 더구먼 더구면 더군 더냐 더뇨 더니라
        plain vai pfe : 더니마는 더니만 더니이까 더니이다 더라도 더이까 더이다 던 던가 던감 던걸 던고 던데 던바 던지 데 데요 도다 드구나 드구료 드구면 드군 드냐 드니 드니라 드라 드라도 드래도 든걸 든고
        plain vai pfe : 든데 듯 듯이 디 언만 죠 지 지마는 지만서도 지요 진 질
        plain v : 거라 노라고 는도다 세나 자고 자구 자꾸나 자느니 자니까 자며 자면 자면서 자손
        plain v pej : 건대
        plain vai pe : 것다 게 고말고 관데 길래 다마다 든 든가 든지
        plain va e : 게끔 게시리 고는 곤 도록
        plain v e : 게나 고야 누나 누만 누먼 느라 느라고 는구나 는구려 는구료 는구만 는구먼 는구면 는군 자마자
        plain vai pfetboujl : 고
        plain vai e : 고도 오이까
        plain ai pfe : 구나
        plain vai : 기로니
        plain vai p : 기로서 기로서니 기로선들
        eu vai e p : ㄹ ㄹ걸 ㄹ_거야 ㄹ_거예요 ㄹ_것이다 ㄹ_것입니다 ㄹ_거다 ㄹ_겁니다 려나 려니 려니와 려면 련마는 련만 렷다 리라 ㄴ즉 ㄴ즉슨 ㄹ까 ㄹ깝쇼 ㄹ꼬 ㄹ는지 ㄹ라 ㄹ라고 ㄹ러니 ㄹ러라 ㄹ런가
        eu vai e p : ㄹ런고 ㄹ런지 ㄹ레 ㄹ레라 ㄹ망정 ㄹ밖에 ㄹ뿐더러 ㄹ새 ㄹ세 ㄹ세라 ㄹ세말이지 ㄹ소냐 ㄹ손가 ㄹ수록 ㄹ시 ㄹ싸록 ㄹ쏘냐 ㄹ쏜가 ㄹ지 ㄹ지나 ㄹ지니 ㄹ지니라 ㄹ지라 ㄹ지라도 ㄹ지로다 ㄹ지며
        eu vai e p : ㄹ지언정 ㄹ진대 ㄹ진대는 ㄹ진댄 ㄹ진저
        eu vai e pf : ㄹ거나 나마 니까 니까느루 니까는 니깐 되 랴 매 며 면서 므로 옵니까 옵니다 옵디까 옵디다 옵소서 외다 ㅁ ㅁ도 ㅁ에랴
        eu v : ㄹ게 마 세 시압 십사 십시다 십시오 ㅁ세 ㅂ쇼 ㅂ시다 ㅂ시오
        eu vai : ㄹ께 세요 셔요 시어요
        eu vai pfes pf : 나
        plain v pfeub : 나니 노니
        plain va pfetb : 나이까
        plain va pfetjlb : 나이다
        plain v pfe : 남
        eu vai pfe pfe : 냐 냐고
        after v : 너라
        plain v pf : 노라
        plain va : 노라니 노라니까
        eu vai e : 뇨 ㄴ들
        plain va pf : 누
        plain va pfe : 느냐 느냐고 느뇨 느니 다간
        eu vai ef : ㄴ
        euneun ai e : 가 감 고 뎁쇼 지
        euneun vai e : 걸 바 지고 지라
        nda a v : 다고 다나 다네 다느니 다니까 다더라 다며 다면 다면서 다손 다지 단다 담
        nda va v : 다니 다오 답니까 답니다 답시고 대 댄다
        nda a vi : 다마는 다만
        euneun ai es : 데
        eu vai pfeosk pf : 니
        plain va pe : 다가
        plain vai pfebou : 더니
        copula : 라도 요
        copula - e : 라서 라야 라야만 랍시고 러니 러니라 러니이까 러니이다 러라 러이까 러이다 런가 런들 로고 로고나 로구나 로구려 로구료 로구만 로구먼 로구면 로군 로다 로되 로라 로서니 로세
        eu va : 락 사 사이다 소서
        eu vi e : 러
        eu v e p : 려 려거든 려든 려마 려무나 련 렴 렵니까 렵니다
        eu va e p : 려고
        eu vai eo p : 리 리까 리니 리니라 리다 리로다 리만치 리만큼 리오 ㄹ이만큼
        eu vai eok pf : 면 와
        after va pf : 사오니까 사오리까 사오리다 사오리이까 사오리이다 사오이다 사옵니까 사옵니다 사옵디까 사옵디다 사와 사외다 소 소다 소이다 쇠다
        after vai pf : 소이까
        seup : 네 늰다 니까 니다 디까 디다 딘다 죠 지요
        eu va e pf : 오니까 오이다
        eu va e : 오리이까 오리이다
        eu a e : ㄹ데라니
        eu v e : ㄹ라치면 ㄹ래 ㄹ려고 ㄹ작시면 ㄹ지어다
        eu a : ㄹ사
        eu ai e p : ㄹ시고
        plain vi : 자
        plain vai pfobe : 지만
        """.trimIndent()

    /** `chain name = shape ending args + …`: pre-final endings (reached only through the chain) and irregular ones. */
    val SPECIAL =
        """
        f -겠 = plain 겠 vai pe
        v -고는_하다 = plain 고는_하다 v e
        v -곤_하다 = plain 곤_하다 v e
        - -고서 = plain 고서 v e + anida 고서
        - -고자 = plain 고자 v e + exist 고자
        - -고저 = plain 고저 v e + exist 고저
        - -네 = plain 네 vai pfe + suffix 네>ㅎ다 a
        - -노라면 = plain 노라면 v e + exist 노라면
        v -느니만 = plain 느니만_못하다 va
        - -는 = plain 는 v ef + exist 는
        - -는궈니 = plain 는궈니 v pfe + exist 는궈니
        - -는과니 = plain 는과니 v pfe + exist 는과니
        - -(느)ㄴ다 = plain ㄴ다 v e + after 는다 v
        - -((느)ㄴ)대요 = nda 대요 va vi + exist 는대요
        - -(으/느)니라 = eu 니라 ai e pfe + plain 느니라 va pfe
        - -(으/느)니만치 = eu 니만치 vai e pf + plain 느니만치 va e
        - -(으/느)니만큼 = eu 니만큼 vai e pf + plain 느니만큼 va e
        - -다 = suffix 다> pfe
        - -다시피 = plain 다시피 va pfe + exist 다시피
        d -더 = plain 더 vai pfe
        - -던들 = suffix 던들> p
        - -드라면 = suffix 드라면> p
        - -든들 = suffix 든들> p
        - -(으)라 = eu 라 vi ed + anida 라
        - -(으)라고 = eu 라고 vi ed + anida 라고
        - -(으)라구 = eu 라구 vi ed + anida 라구
        - -(으)라나 = eu 라나 vi ed + anida 라나
        - -(으)라네 = eu 라네 vi ed + anida 라네
        - -(으)라느니 = eu 라느니 vi ed + anida 라느니
        - -(으)라니 = eu 라니 vi ed + anida 라니
        - -(으)라니까 = eu 라니까 vi ed + anida 라니까
        - -(으)라며 = eu 라며 vi ed + anida 라며
        - -(으)라면 = eu 라면 vi ed + anida 라면
        - -(으)라면서 = eu 라면서 vi ed + anida 라면서
        - -(으)라손 = eu 라손 vi ed + anida 라손
        - -(으)라오 = eu 라오 vi ed + anida 라오
        - -(으)라지 = eu 라지 vi ed + anida 라지
        - -(으)란 = eu 란 vi ed + anida 란
        - -(으)란다 = eu 란다 vi ed + anida 란다
        - -(으)람 = eu 람 vi ed + anida 람
        - -(으)랍니까 = eu 랍니까 vi ed + anida 랍니까
        - -(으)랍니다 = eu 랍니다 vi ed + anida 랍니다
        - -(으)래 = eu 래 vi ed + anida 래
        - -(으)래요 = eu 래요 vi ed + anida 래요
        s -사오 = after 사오 va pf
        t -사옵 = after 사옵 va pf
        u -삽 = after 삽 va pf
        e -(으)시 = eu 시 vai tbj
        - -아/어 = aeo 0 - pf nh
        - -아/어다 = aeo 다 - pf n
        - -아/어다가 = aeo 다가 - pf
        - -아/어도 = aeo 도 - pf h
        - -아/어라 = aeo 라 - pf
        - -아/어서 = aeo 서 - pf h
        - -아/어선 = aeo 선 - pf h
        - -아/어야 = aeo 야 - pf h
        f -아/어야겠 = aeo 야겠 - - h
        - -아/어야만 = aeo 야만 - pf h
        - -아/어야지 = aeo 야지 - pf h
        - -아/어요 = aeo 요 - pf + suffix 에요>다 ai + suffix 예요>이다 ai
        - -아/어지이다 = aeo 지이다 - pf
        v -아/어지다 = aeo 지다 - pf x
        p -았/었 = aeo ㅆ - - h
        p -았/었었 = aeo ㅆ었 - - h
        - -았/었자 = aeo ㅆ자 - - h
        - -야 = suffix 아니야>아니다 a + suffix 이야>이다 i
        - -언마는 = suffix 아니언마는>아니다 a + suffix 이언마는>이다 i + suffix 언마는> e
        - -언정 = suffix 아니언정>아니다 a + suffix 이언정>이다 i + suffix 언정> e
        - -에라 = suffix 에라> p
        o -(으)오 = eu 오 va e pf
        - -올습니다 = suffix 아니올습니다>아니다 a + suffix 이올습니다>이다 i
        - -올시다 = suffix 아니올시다>아니다 a + suffix 이올시다>이다 i
        b -(으)옵 = eu 옵 vai e pf
        - -(으)우 = eu 우 vai e pf + suffix 우>ㄹ다 va
        - -(으)이 = suffix 이>다 a + suffix 이>ㄹ다 a + suffix 으이>다 a + suffix 우이>ㅂ다 a
        - -(으)ㄹ락 = eu ㄹ락_말락 v e p
        k -자오 = plain 자오 v
        j -자옵 = plain 자옵 v
        l -잡 = plain 잡 v
        va -잖 = plain 잖다 vai pfe
        """.trimIndent()

    /**
     * Endings Yomitan leaves out: quotations contracted with 하다 (-다는, -라는) and auxiliary verbs
     * written without their space (해주다, 먹어봤어요, 하고싶다), which subtitles do all the time.
     * Their results are verbs or adjectives again, so further endings chain onto them.
     */
    val EXTRA =
        """
        - -((느)ㄴ)다는 = nda 다는 a v
        - -((느)ㄴ)다던 = nda 다던 a v
        - -((느)ㄴ)다든지 = nda 다든지 a v
        - -(으)라는 = eu 라는 vi ed + anida 라는
        - -(으)라던 = eu 라던 vi ed + anida 라던
        - -자는 = plain 자는 v
        - -자던 = plain 자던 v
        - -(으)냐는 = eu 냐는 vai pfe pfe
        - -느냐는 = plain 느냐는 va pfe
        - -(으)려는 = eu 려는 v e p
        - -(으)려던 = eu 려던 v e p
        - -(으)려다 = eu 려다 v e p
        - -(으)려다가 = eu 려다가 v e p
        - -아/어 = suffix 마>말다 v
        - -아/어요 = suffix 마요>말다 v
        v -아/어_주다 = aeo 주다 - - x
        v -아/어_드리다 = aeo 드리다 - - x
        v -아/어_보다 = aeo 보다 - - x
        v -아/어_버리다 = aeo 버리다 - - x
        v -아/어_놓다 = aeo 놓다 - - x
        v -아/어_두다 = aeo 두다 - - x
        v -아/어_내다 = aeo 내다 - - x
        v -아/어_가다 = aeo 가다 - - x
        v -아/어_오다 = aeo 오다 - - x
        v -아/어_대다 = aeo 대다 - - x
        v -아/어_하다 = aeo 하다 - - x
        va -아/어_있다 = aeo 있다 - - x
        v -아/어야_하다 = aeo 야하다 - - x
        v -아/어야_되다 = aeo 야되다 - - x
        va -고_있다 = plain 고있다 v
        a -고_싶다 = plain 고싶다 v
        v -고_싶어하다 = plain 고싶어하다 v
        v -고_계시다 = plain 고계시다 v
        va -지_않다 = plain 지않다 va pfe
        va -지_못하다 = plain 지못하다 va pfe
        v -지_말다 = plain 지말다 v
        v -게_하다 = plain 게하다 va
        v -게_되다 = plain 게되다 va
        va -(으)ㄹ_수_있다 = eu ㄹ수있다 va e
        va -(으)ㄹ_수_없다 = eu ㄹ수없다 va e
        a -(으)ㄴ/는/(으)ㄹ_것_같다 = eu ㄹ것같다 vai e p + euneun 것같다 vai e
        """.trimIndent()
}
