package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsDeviceType;

/** track 요청 시 저장할 클라이언트 IP·기기 정보 */
public record AnalyticsClientContext(String clientIp, AnalyticsDeviceType deviceType) {}
