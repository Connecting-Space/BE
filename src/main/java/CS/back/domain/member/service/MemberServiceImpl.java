package CS.back.domain.member.service;

import CS.back.domain.member.dto.EmailCheckResponseDto;
import CS.back.domain.member.dto.EmailVerificationDto;
import CS.back.domain.member.dto.EmailVerificationRequestDto;
import CS.back.domain.member.dto.EmailVerificationResponseDto;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import CS.back.domain.member.dto.MemberUpdateRequestDto;
import CS.back.domain.member.dto.TempPasswordRequestDto;
import CS.back.domain.member.dto.TempPasswordResponseDto;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.mapper.MemberMapper;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class MemberServiceImpl implements MemberService{

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationStore emailVerificationStore;
    private final EmailService emailService;

    @Override
    @Transactional
    public MemberSignUpResponseDto signUp(MemberSignUpRequestDto requestDto) {
        // 이메일 중복 확인
        if (memberRepository.findByEmail(requestDto.getEmail()).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // Member 엔티티 생성
        Member member = memberMapper.toEntity(requestDto);
        Member savedMember = memberRepository.save(member);

        return memberMapper.toSignUpResponseDto(savedMember);
    }

    @Override
    @Transactional
    public MemberSignUpResponseDto adminSignUp(MemberSignUpRequestDto requestDto) {
        // 이메일 중복 확인
        if (memberRepository.findByEmail(requestDto.getEmail()).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // Member 엔티티 생성
        Member member = memberMapper.toAdminEntity(requestDto);
        Member savedMember = memberRepository.save(member);

        return memberMapper.toSignUpResponseDto(savedMember);
    }

    @Override
    public EmailCheckResponseDto checkEmail(String email) {
        log.info("이메일 중복 확인: email={}", email);

        try {
            // 이메일 검증
            if (email == null || email.trim().isEmpty()) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "이메일을 입력해주세요.");
            }

            String normalizedEmail = email.trim().toLowerCase();

            if (!normalizedEmail.contains("@") || !normalizedEmail.contains(".")) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "이메일 형식이 아닙니다.");
            }

            boolean exists = memberRepository.findByEmail(normalizedEmail).isPresent();

            if (exists) {
                log.warn("이메일 중복 확인 실패 - 이미 존재: email={}", normalizedEmail);
                throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, new EmailCheckResponseDto(false));
            }

            log.info("이메일 중복 확인 성공 - 사용 가능: email={}", normalizedEmail);
            return new EmailCheckResponseDto(true);

        } catch (ApiException e) {
            log.error("이메일 중복 확인 실패: email={}, error={}", email, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("이메일 중복 확인 중 예상치 못한 오류: email={}", email, e);
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "이메일 중복 확인 중 오류가 발생했습니다.");
        }
    }

    @Override
    public MemberInfoResponseDto getMemberInfoById(Long memberId) {
        log.info("사용자 정보 조회: userId={}", memberId);

        try {
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            log.info("사용자 정보 조회 성공: userId={}", memberId);
            return memberMapper.toMemberInfoResponseDto(member);

        } catch (ApiException e) {
            log.error("사용자 정보 조회 실패: userId={}, error={}", memberId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("사용자 정보 조회 중 예상치 못한 오류: userId={}", memberId, e);
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "사용자 정보 조회 중 오류가 발생했습니다.");
        }
    }

    @Override
    @Transactional
    public MemberInfoResponseDto updateUserInfo(Long memberId, MemberUpdateRequestDto requestDto) {
        log.info("사용자 정보 수정 시작: userId={}", memberId);

        try {
            // 사용자 조회
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            // 비밀번호 암호화
            String encodedPassword = passwordEncoder.encode(requestDto.getPassword());

            // 사용자 정보 업데이트
            member.updateMemberInfo(
                    encodedPassword,
                    requestDto.getName(),
                    requestDto.getAddress(),
                    requestDto.getGender(),
                    requestDto.getBirthday()
            );

            Member savedMember = memberRepository.save(member);

            log.info("사용자 정보 수정 완료: userId={}", memberId);
            return memberMapper.toMemberInfoResponseDto(savedMember);

        } catch (ApiException e) {
            log.error("사용자 정보 수정 실패: userId={}, error={}", memberId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("사용자 정보 수정 중 예상치 못한 오류: userId={}", memberId, e);
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "사용자 정보 수정 중 오류가 발생했습니다.");
        }
    }

    @Override
    @Transactional
    public TempPasswordResponseDto sendTempPassword(TempPasswordRequestDto requestDto) {
        // 사용자 조회
        Member member = memberRepository.findByEmail(requestDto.getEmail())
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        // 임시 비밀번호 생성 (8자리 영문+숫자)
        String tempPassword = generateTempPassword();

        // 사용자 비밀번호를 임시 비밀번호로 업데이트
        String encodedTempPassword = passwordEncoder.encode(tempPassword);
        member.updatePassword(encodedTempPassword);
        memberRepository.save(member);

        // 이메일로 임시 비밀번호 발송
        emailService.sendTempPassword(requestDto.getEmail(), tempPassword);

        return new TempPasswordResponseDto("임시 비밀번호가 이메일로 발송되었습니다.");
    }

    @Override
    @Transactional
    public EmailVerificationResponseDto sendEmailVerificationCode(EmailVerificationRequestDto requestDto) {
        // 이메일 중복 확인
        if (memberRepository.findByEmail(requestDto.getEmail()).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // 6자리 인증번호 생성
        String verificationCode = generateVerificationCode();

        // 인증번호 저장 (5분 유효)
        emailVerificationStore.storeVerificationCode(requestDto.getEmail(), verificationCode);

        // 이메일 발송
        emailService.sendVerificationCode(requestDto.getEmail(), verificationCode);

        return new EmailVerificationResponseDto("인증번호가 이메일로 발송되었습니다.");
    }

    @Override
    public EmailVerificationResponseDto verifyEmailCode(EmailVerificationDto requestDto) {
        // 인증번호 검증
        boolean isValid = emailVerificationStore.verifyCode(requestDto.getEmail(), requestDto.getCode());

        if (!isValid) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "인증번호가 올바르지 않거나 만료되었습니다.");
        }

        return new EmailVerificationResponseDto("이메일 인증이 완료되었습니다.");
    }

    private String generateTempPassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder password = new StringBuilder(8);

        for (int i = 0; i < 8; i++) {
            password.append(chars.charAt(random.nextInt(chars.length())));
        }

        return password.toString();
    }

    private String generateVerificationCode() {
        SecureRandom random = new SecureRandom();
        return String.format("%06d", random.nextInt(1000000));
    }

    @Override
    public boolean isAdmin(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        return member.getRole() == Role.ADMIN;
    }
}

