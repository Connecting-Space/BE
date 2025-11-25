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
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER4091", "이미 존재하는 이메일입니다."),
    PHONE_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER4092", "이미 존재하는 전화번호입니다."),
    NICKNAME_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER4093", "이미 사용 중인 닉네임입니다."),
    STUDENT_ID_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER4094", "이미 사용중인 학번입니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER4041", "존재하지 않는 이메일입니다."),
    INVALID_PASSWORD(HttpStatus.BAD_REQUEST, "MEMBER4042", "비밀번호가 맞지 않습니다."),
    INVALID_JWT_TOKEN(HttpStatus.UNAUTHORIZED,"AUTH_001", "유효하지 않은 JWT 토큰입니다."),
    MISSING_JWT_TOKEN(HttpStatus.UNAUTHORIZED,"AUTH_002", "쿠키에 accessToken이 존재하지 않습니다."),

    SHORTS_NOT_FOUND(HttpStatus.NOT_FOUND, "SHORTS4041", "존재하지 않는 쇼츠입니다."),

    SHORTS_CREATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "SHORTS5001", "쇼츠 생성에 실패했습니다."),

    QNA_NOT_FOUND(HttpStatus.NOT_FOUND, "QNA4041", "존재하지 않는 Q&A입니다."),

    PARENT_NOT_FOUND(HttpStatus.NOT_FOUND, "PARENT4041", "존재하지 않는 부모 댓글입니다."),

    COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "COURSE4041", "존재하지 않는 과목입니다."),

    NOTICE_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTICE4041", "존재하지 않는 공지사항입니다."),

    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "POST4041", "존재하지 않는 게시글입니다."),
    VIDEO_NOT_FOUND(HttpStatus.NOT_FOUND, "VIDEO4041", "존재하지 않는 영상입니다."),

    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "ENTITY4041", "존재하지 않는 게시글입니다."),
    BOARD_DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "ENTITY4042", "존재하지 않는 게시글 내용입니다."),

    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "EVENT4041", "존재하지 않는 이벤트입니다."),

    BOOTH_NOT_FOUND(HttpStatus.NOT_FOUND, "BOOTH4041", "존재하지 않는 부스입니다."),

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "400", "잘못된 요청입니다.");



    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
