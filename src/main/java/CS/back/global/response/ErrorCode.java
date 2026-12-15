package CS.back.global.response;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Common
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "500", "서버 에러, 관리자에게 문의 바랍니다."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "400", "잘못된 요청입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "401", "인증이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "403", "금지된 요청입니다."),

    ANALYTICS_QUEUE_FULL(
            HttpStatus.SERVICE_UNAVAILABLE,
            "ANALYTICS5031",
            "조회 기록 처리량이 초과되었습니다. 잠시 후 다시 시도해 주세요."
    ),

    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER4091", "이미 존재하는 이메일입니다."),
    SIGNUP_DISABLED(HttpStatus.FORBIDDEN, "USER4031", "회원가입이 일시적으로 제한되어 있습니다."),
    SIGNUP_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "USER4001", "가입할 수 없는 계정입니다."),
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "USER4290", "요청 횟수가 제한되었습니다. 잠시 후 다시 시도해 주세요."),
    SIGNUP_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "USER4291", "가입 시도 횟수가 제한되었습니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER4041", "존재하지 않는 이메일입니다."),
    INVALID_PASSWORD(HttpStatus.BAD_REQUEST, "MEMBER4042", "비밀번호가 맞지 않습니다."),
    INVALID_JWT_TOKEN(HttpStatus.UNAUTHORIZED,"AUTH_001", "유효하지 않은 JWT 토큰입니다."),
    MISSING_JWT_TOKEN(HttpStatus.UNAUTHORIZED,"AUTH_002", "쿠키에 accessToken이 존재하지 않습니다."),

    // Board
    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "ENTITY4041", "존재하지 않는 게시글입니다."),
    BOARD_DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "ENTITY4042", "존재하지 않는 게시글 내용입니다."),
    INVALID_BOARD_SCOPE(HttpStatus.BAD_REQUEST, "ENTITY4001", "게시글 범위가 유효하지 않습니다."),

    // Event
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "EVENT4041", "존재하지 않는 이벤트입니다."),

    // Booth
    BOOTH_NOT_FOUND(HttpStatus.NOT_FOUND, "BOOTH4041", "존재하지 않는 부스입니다."),

    // Schedule
    INVALID_SCHEDULE_TIME(HttpStatus.BAD_REQUEST, "SCHEDULE4001", "일정의 시작 시간은 종료 시간보다 이전이어야 합니다."),
    INVALID_SCHEDULE_RANGE(HttpStatus.BAD_REQUEST, "SCHEDULE4002", "일정은 이벤트 기간 내에 있어야 합니다."),
    SCHEDULE_NOT_FOUND(HttpStatus.NOT_FOUND, "SCHEDULE4041", "존재하지 않는 일정입니다."),
    INVALID_NOTIFICATION_SETTING_1(HttpStatus.BAD_REQUEST, "SCHEDULE4003", "알림이 활성화된 경우, 알림 시간은 양수여야 합니다."),
    INVALID_NOTIFICATION_SETTING_2(HttpStatus.BAD_REQUEST, "SCHEDULE4004", "알림이 비활성화된 경우, 알림 시간은 null이어야 합니다."),
    INVALID_SCHEDULE_ORDER_GROUP(HttpStatus.BAD_REQUEST, "SCHEDULE4005", "일정 순서 그룹이 유효하지 않습니다."),
    INVALID_SCHEDULE_ORDER_REQUEST(HttpStatus.BAD_REQUEST, "SCHEDULE4006", "일정 순서 그룹 요청이 유효하지 않습니다." ),

    // Evaluation
    DUPLICATE_RESOURCE(HttpStatus.BAD_REQUEST, "EVALUATION4001", "이미 존재하는 리소스입니다."),
    EVALUATION_TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "EVALUATION4041", "존재하지 않는 평가 템플릿입니다."),
    EVALUATION_ASSIGNMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "EVALUATION4042", "존재하지 않는 평가 배정입니다."),

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "400", "잘못된 요청입니다.");



    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
