package CS.back.qa.fixture;

import java.util.Map;

/** Secret 값·원문 fixture 내용은 기록하지 않고, QA namespace 내 생성 식별자만 반환한다. */
public record QaE2eFixtureResult(
        boolean reused,
        Map<String, Long> memberIds,
        long eventId,
        long boothId,
        long boardId,
        String mongoBoardId,
        String variant,
        String fixtureFingerprint) {}
