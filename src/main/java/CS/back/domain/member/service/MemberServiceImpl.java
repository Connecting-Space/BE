package CS.back.domain.member.service;

import CS.back.domain.member.dto.EmailCheckResponseDto;
import CS.back.domain.member.dto.EmailVerificationDto;
import CS.back.domain.member.dto.EmailVerificationRequestDto;
import CS.back.domain.member.dto.EmailVerificationResponseDto;
import CS.back.domain.member.dto.MemberChangePasswordRequestDto;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberOnboardingRequestDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import CS.back.domain.consent.entity.PolicyConsentActionType;
import CS.back.domain.consent.service.PolicyConsentHistoryService;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.board.service.BoardService;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.consent.repository.ContentConsentHistoryRepository;
import CS.back.domain.consent.repository.PolicyConsentHistoryRepository;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.event.repository.BoothSlotInviteTokenRepository;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventParticipationRequestRepository;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.boardLike.repository.BoardLikeRepository;
import CS.back.domain.eventBookmark.repository.EventBookmarkRepository;
import CS.back.domain.eventLike.repository.EventLikeRepository;
import CS.back.domain.member.dto.MemberUpdateRequestDto;
import CS.back.domain.member.dto.MemberWithdrawRequestDto;
import CS.back.domain.member.dto.TempPasswordRequestDto;
import CS.back.domain.member.dto.TempPasswordResponseDto;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.OAuthProvider;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.mapper.MemberMapper;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import CS.back.global.security.JwtTokenProvider;
import CS.back.global.security.ratelimit.ClientIpResolver;
import CS.back.global.security.ratelimit.RateLimitGuard;
import CS.back.global.security.signup.SocialSignupProtectionService;
import java.security.SecureRandom;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;


@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class MemberServiceImpl implements MemberService {

    private static final String MEMBER_PROFILE_S3_PREFIX = "member_profile/signup";
    private static final String MEMBER_PROFILE_ACCOUNT_S3_PREFIX = "member_profile/account";

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationStore emailVerificationStore;
    private final EmailService emailService;
    private final S3UploadUtil s3UploadUtil;
    private final EventLikeRepository eventLikeRepository;
    private final EventBookmarkRepository eventBookmarkRepository;
    private final BoothLikeRepository boothLikeRepository;
    private final BoardLikeRepository boardLikeRepository;
    private final CommentRepository commentRepository;
    private final EventRoleRepository eventRoleRepository;
    private final BoardRepository boardRepository;
    private final BoardService boardService;
    private final BoothRepository boothRepository;
    private final BoothOwnerMemberRepository boothOwnerMemberRepository;
    private final BoothService boothService;
    private final S3AsyncService s3AsyncService;
    private final PolicyConsentHistoryService policyConsentHistoryService;
    private final JwtTokenProvider jwtTokenProvider;
    private final SocialSignupProtectionService socialSignupProtectionService;
    private final RateLimitGuard rateLimitGuard;
    private final ContentConsentHistoryRepository contentConsentHistoryRepository;
    private final PolicyConsentHistoryRepository policyConsentHistoryRepository;
    private final EventParticipationRequestRepository eventParticipationRequestRepository;
    private final EventBoothSlotAssignmentRepository eventBoothSlotAssignmentRepository;
    private final BoothSlotInviteTokenRepository boothSlotInviteTokenRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationAssignmentRepository evaluationAssignmentRepository;
    private final AnalyticsLogService analyticsLogService;

    @Override
    @Transactional
    public MemberSignUpResponseDto signUp(
            MemberSignUpRequestDto requestDto, MultipartFile profileImage, HttpServletRequest request) {
        rateLimitGuard.assertSignupAllowed(ClientIpResolver.resolve(request));

        // 이메일 중복 확인
        if (memberRepository.findByEmail(requestDto.getEmail()).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        String profileImageUrl = uploadProfileImageIfPresent(profileImage);

        Member member = memberMapper.toEntity(requestDto, profileImageUrl);
        member.acceptRequiredPolicies();
        Member savedMember = memberRepository.save(member);
        rateLimitGuard.recordSignupSuccess(ClientIpResolver.resolve(request));
        policyConsentHistoryService.recordRequiredPolicyConsent(savedMember, PolicyConsentActionType.SIGN_UP);

        analyticsLogService.trackMemberAction(
                savedMember.getId(),
                AnalyticsActionType.MEMBER_SIGNUP,
                null,
                null,
                "EMAIL",
                request);

        return memberMapper.toSignUpResponseDto(savedMember);
    }

    @Override
    @Transactional
    public MemberSignUpResponseDto adminSignUp(MemberSignUpRequestDto requestDto, MultipartFile profileImage) {
        // 이메일 중복 확인
        if (memberRepository.findByEmail(requestDto.getEmail()).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        String profileImageUrl = uploadProfileImageIfPresent(profileImage);

        Member member = memberMapper.toAdminEntity(requestDto, profileImageUrl);
        member.acceptRequiredPolicies();
        Member savedMember = memberRepository.save(member);
        policyConsentHistoryService.recordRequiredPolicyConsent(savedMember, PolicyConsentActionType.ADMIN_SIGN_UP);

        return memberMapper.toSignUpResponseDto(savedMember);
    }

    /** 비어 있으면 null. 있으면 image/* 만 허용 후 {@link S3UploadUtil#uploadSync} 업로드. */
    private String uploadProfileImageIfPresent(MultipartFile profileImage) {
        if (profileImage == null || profileImage.isEmpty()) {
            return null;
        }
        String contentType = profileImage.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "프로필 이미지는 이미지 파일만 업로드할 수 있습니다.");
        }
        return s3UploadUtil.uploadSync(profileImage, MEMBER_PROFILE_S3_PREFIX, null);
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
    public MemberInfoResponseDto completeMemberProfile(Long memberId, MemberOnboardingRequestDto requestDto) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        member.completeProfileDetails(
                requestDto.getName(),
                requestDto.getAddress(),
                requestDto.getGender(),
                requestDto.getBirthday()
        );
        member.acceptRequiredPolicies();

        Member saved = memberRepository.save(member);
        policyConsentHistoryService.recordRequiredPolicyConsent(saved, PolicyConsentActionType.SOCIAL_ONBOARDING);
        return memberMapper.toMemberInfoResponseDto(saved);
    }

    @Override
    @Transactional
    public MemberInfoResponseDto completeSocialSignup(
            String pendingToken, MemberOnboardingRequestDto requestDto, HttpServletRequest request) {
        rateLimitGuard.assertSignupAllowed(ClientIpResolver.resolve(request));

        if (!StringUtils.hasText(pendingToken)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "소셜 가입 세션이 없습니다.");
        }
        if (!jwtTokenProvider.validateToken(pendingToken) || !jwtTokenProvider.isSocialSignupToken(pendingToken)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "소셜 가입 세션이 유효하지 않거나 만료되었습니다.");
        }

        Map<String, String> claims = jwtTokenProvider.getSocialSignupClaims(pendingToken);
        String providerRaw = claims.get("provider");
        String providerId = claims.get("providerId");
        String email = claims.get("email");
        String defaultName = claims.get("name");

        OAuthProvider provider;
        try {
            provider = OAuthProvider.valueOf(providerRaw);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "지원하지 않는 소셜 제공자입니다.");
        }

        if (memberRepository.findByOauthProviderAndOauthProviderId(provider, providerId).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "이미 가입된 소셜 계정입니다. 로그인해 주세요.");
        }

        memberRepository.findByEmail(email).ifPresent(existing -> {
            if (existing.getOauthProvider() == null || existing.getOauthProvider() == OAuthProvider.LOCAL) {
                throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "이미 일반 회원가입된 이메일입니다.");
            }
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "이미 다른 소셜 계정으로 가입된 이메일입니다.");
        });

        socialSignupProtectionService.assertSignupDedupKeyAvailable(email);

        Member member = Member.createOAuthMember(email, defaultName, provider, providerId);
        member.assignSignupDedupKey(socialSignupProtectionService.resolveSignupDedupKey(email));
        member.completeProfileDetails(
                requestDto.getName(),
                requestDto.getAddress(),
                requestDto.getGender(),
                requestDto.getBirthday());
        member.acceptRequiredPolicies();
        Member saved = memberRepository.save(member);
        rateLimitGuard.recordSignupSuccess(ClientIpResolver.resolve(request));
        policyConsentHistoryService.recordRequiredPolicyConsent(saved, PolicyConsentActionType.SOCIAL_ONBOARDING);
        return memberMapper.toMemberInfoResponseDto(saved);
    }

    @Override
    @Transactional
    public MemberInfoResponseDto updateProfileImage(Long memberId, MultipartFile profileImage) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        if (profileImage == null || profileImage.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "프로필 이미지 파일을 선택해 주세요.");
        }
        String contentType = profileImage.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "프로필 이미지는 이미지 파일만 업로드할 수 있습니다.");
        }

        String newUrl = s3UploadUtil.uploadSync(profileImage, MEMBER_PROFILE_ACCOUNT_S3_PREFIX, null);
        String oldUrl = member.getProfileImageUrl();
        if (StringUtils.hasText(oldUrl)) {
            s3AsyncService.deleteFile(oldUrl);
        }
        member.updateProfileImageUrl(newUrl);
        Member saved = memberRepository.save(member);
        return memberMapper.toMemberInfoResponseDto(saved);
    }

    @Override
    @Transactional
    public MemberInfoResponseDto updateUserInfo(Long memberId, MemberUpdateRequestDto requestDto) {
        log.info("사용자 정보 수정 시작: userId={}", memberId);

        try {
            // 사용자 조회
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            boolean isLocal =
                    member.getOauthProvider() == null || member.getOauthProvider() == OAuthProvider.LOCAL;
            if (isLocal) {
                if (!StringUtils.hasText(requestDto.getCurrentPassword())) {
                    throw new ApiException(ErrorCode.BAD_REQUEST, "일반 회원은 저장 시 현재 비밀번호 확인이 필요합니다.");
                }
                if (member.getPassword() == null
                        || !passwordEncoder.matches(requestDto.getCurrentPassword(), member.getPassword())) {
                    throw new ApiException(ErrorCode.INVALID_PASSWORD, "현재 비밀번호가 일치하지 않습니다.");
                }
            }

            member.updateMemberInfo(
                    null,
                    requestDto.getName(),
                    requestDto.getAddress(),
                    requestDto.getGender(),
                    requestDto.getBirthday());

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
    public MemberInfoResponseDto changePassword(Long memberId, MemberChangePasswordRequestDto requestDto) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        boolean isLocal =
                member.getOauthProvider() == null || member.getOauthProvider() == OAuthProvider.LOCAL;
        if (!isLocal || member.getPassword() == null) {
            throw new ApiException(
                    ErrorCode.BAD_REQUEST, "소셜 로그인 계정은 비밀번호를 변경할 수 없습니다.");
        }

        if (!passwordEncoder.matches(requestDto.getCurrentPassword(), member.getPassword())) {
            throw new ApiException(ErrorCode.INVALID_PASSWORD, "현재 비밀번호가 일치하지 않습니다.");
        }

        if (passwordEncoder.matches(requestDto.getNewPassword(), member.getPassword())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "새 비밀번호는 현재 비밀번호와 달라야 합니다.");
        }

        member.updatePassword(passwordEncoder.encode(requestDto.getNewPassword()));
        Member saved = memberRepository.save(member);
        return memberMapper.toMemberInfoResponseDto(saved);
    }

    @Override
    @Transactional
    public TempPasswordResponseDto sendTempPassword(TempPasswordRequestDto requestDto, HttpServletRequest request) {
        rateLimitGuard.assertTempPasswordAllowed(
                ClientIpResolver.resolve(request), requestDto.getEmail());

        // 사용자 조회
        Member member = memberRepository.findByEmail(requestDto.getEmail())
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        if (member.getPassword() == null) {
            throw new ApiException(
                    ErrorCode.BAD_REQUEST,
                    "소셜 로그인으로 가입한 계정입니다. 구글·네이버·카카오 로그인을 이용해 주세요.");
        }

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
    public EmailVerificationResponseDto sendEmailVerificationCode(
            EmailVerificationRequestDto requestDto, HttpServletRequest request) {
        rateLimitGuard.assertEmailVerificationSendAllowed(
                ClientIpResolver.resolve(request), requestDto.getEmail());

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
    public EmailVerificationResponseDto verifyEmailCode(EmailVerificationDto requestDto, HttpServletRequest request) {
        rateLimitGuard.assertEmailVerificationVerifyAllowed(
                ClientIpResolver.resolve(request), requestDto.getEmail());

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

    @Override
    @Transactional
    public void withdraw(Long memberId, MemberWithdrawRequestDto requestDto) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        if (member.getRole() == Role.ADMIN) {
            throw new ApiException(ErrorCode.FORBIDDEN, "관리자 계정은 탈퇴할 수 없습니다.");
        }

        boolean isLocal = member.getOauthProvider() == null || member.getOauthProvider() == OAuthProvider.LOCAL;
        if (isLocal) {
            if (!StringUtils.hasText(requestDto.getPassword())) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "일반 회원 탈퇴 시 비밀번호를 입력해 주세요.");
            }
            if (member.getPassword() == null
                    || !passwordEncoder.matches(requestDto.getPassword(), member.getPassword())) {
                throw new ApiException(ErrorCode.INVALID_PASSWORD);
            }
        }

        if (StringUtils.hasText(member.getProfileImageUrl())) {
            s3AsyncService.deleteFile(member.getProfileImageUrl());
        }

        boothLikeRepository.deleteByMemberId(memberId);
        boardLikeRepository.deleteByMemberId(memberId);
        eventBookmarkRepository.deleteByMemberId(memberId);
        eventLikeRepository.deleteByMemberId(memberId);
        boothOwnerMemberRepository.deleteAllByMemberId(memberId);
        commentRepository.deleteRepliesWhereParentAuthoredByMember(memberId);
        commentRepository.deleteByMemberId(memberId);
        evaluationAssignmentRepository.deleteByJudgeMember_Id(memberId);
        evaluationRepository.deleteByJudgeMember_Id(memberId);
        boothSlotInviteTokenRepository.clearUsedByMember(memberId);
        eventParticipationRequestRepository.deleteByMember_Id(memberId);
        eventBoothSlotAssignmentRepository.deleteByMember_Id(memberId);
        eventRoleRepository.deleteByMemberId(memberId);
        contentConsentHistoryRepository.deleteByMember_Id(memberId);
        policyConsentHistoryRepository.deleteByMember_Id(memberId);

        var boardIds = boardRepository.findByAuthor_Id(memberId).stream()
                .map(b -> b.getId())
                .toList();
        for (Long boardId : boardIds) {
            boardRepository.deleteById(boardId);
        }

        var boothIds = boothRepository.findAllByOwnerIdWithOwner(memberId).stream()
                .map(b -> b.getId())
                .toList();
        for (Long boothId : boothIds) {
            boothService.deleteBooth(memberId, boothId);
        }

        memberRepository.hardDeleteById(memberId);
    }
}

