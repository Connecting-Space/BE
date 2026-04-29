package CS.back.domain.member.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class EmailVerificationStore {

    private static final long CODE_TTL_MILLIS = 5L * 60L * 1000L;
    private static final long VERIFIED_TTL_MILLIS = 24L * 60L * 60L * 1000L;

    private final Map<String, VerificationData> verificationStore = new ConcurrentHashMap<>();
    private final Map<String, Long> verifiedEmails = new ConcurrentHashMap<>();

    /**
     * 인증번호 저장
     *
     * @param email 이메일 주소
     * @param code 인증번호
     */
    public void storeVerificationCode(String email, String code) {
        verificationStore.put(email, new VerificationData(code, System.currentTimeMillis()));
    }

    /**
     * 인증번호 검증
     *
     * @param email 이메일 주소
     * @param code 인증번호
     * @return 검증 성공 여부
     */
    public boolean verifyCode(String email, String code) {
        VerificationData data = verificationStore.get(email);
        if (data == null) {
            return false;
        }

        // 5분(300초) 만료 확인
        if (System.currentTimeMillis() - data.getTimestamp() > CODE_TTL_MILLIS) {
            verificationStore.remove(email);
            return false;
        }

        // 인증번호 일치 확인
        if (data.getCode().equals(code)) {
            verificationStore.remove(email);
            // 인증 완료 표시
            verifiedEmails.put(email, System.currentTimeMillis());
            return true;
        }

        return false;
    }

    /**
     * 이메일 인증 완료 여부 확인
     *
     * @param email 이메일 주소
     * @return 인증 완료 여부
     */
    public boolean isEmailVerified(String email) {
        Long verifiedAt = verifiedEmails.get(email);
        if (verifiedAt == null) {
            return false;
        }
        if (System.currentTimeMillis() - verifiedAt > VERIFIED_TTL_MILLIS) {
            verifiedEmails.remove(email);
            return false;
        }
        return true;
    }

    public void purgeExpiredData() {
        long now = System.currentTimeMillis();
        verificationStore.entrySet().removeIf(entry -> now - entry.getValue().getTimestamp() > VERIFIED_TTL_MILLIS);
        verifiedEmails.entrySet().removeIf(entry -> now - entry.getValue() > VERIFIED_TTL_MILLIS);
    }

    /**
     * 인증번호 데이터 클래스
     */
    private static class VerificationData {
        private final String code;
        private final long timestamp;

        public VerificationData(String code, long timestamp) {
            this.code = code;
            this.timestamp = timestamp;
        }

        public String getCode() {
            return code;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }
}
