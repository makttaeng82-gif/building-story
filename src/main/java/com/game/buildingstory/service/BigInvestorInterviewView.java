package com.game.buildingstory.service;

import java.util.List;

/**
 * 화면(HTML/JSON)에 내려보내는 큰손 인터뷰 표시 전용 뷰 모델.
 *
 * <p>신사업 성공 여부(결과 날 전), 다음 열기, 난수, 믿음 수치, 내부 열기(p)·비율(c)은
 * 절대 포함하지 않는다.</p>
 */
public record BigInvestorInterviewView(
        long id,
        String stockKey,
        String stockName,
        String decisionTitle,
        String stage,
        int remainingDays,
        int answerRemainingDays,
        String newsBadge,
        String newsText,
        String newsDueText,
        String listTag,
        int crowdCount,
        String crowdStatusText,
        String questionPrompt,
        String speakerName,
        String speakerAvatarUrl,
        int trustLevel,
        String trustLabel,
        boolean trustCanRecover,
        List<CompanyDecisionView.Fact> companyFacts,
        String reactionBubble,
        String candleDirection,
        List<ChartMarker> markers,
        ArticleView article
) {
    public record ChartMarker(int elapsedDays, String label) {}

    public record ArticleView(
            String stockName,
            String headline,
            String subhead,
            String saidText,
            String sellTimingText,
            String actualResultText,
            String profitLabel,
            String profitText,
            boolean profitPositive,
            int trustLevelBefore,
            int trustLevelAfter,
            String trustChangeLabel,
            String trustNote
    ) {}
}
