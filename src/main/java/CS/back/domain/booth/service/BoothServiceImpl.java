package CS.back.domain.booth.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.UpdateRequestDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.dto.CreateRequestDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventRoleService;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class BoothServiceImpl implements BoothService {

    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final EventRoleService eventRoleService;
    private final S3UploadUtil s3UploadUtil;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;


    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> createBooth(Long memberId, String boothData, List<MultipartFile> boothImages)
            throws JsonProcessingException {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId));

        CreateRequestDto requestDto = objectMapper.readValue(boothData, CreateRequestDto.class);

        // 누구나 부스 생성 가능 (이벤트 연결은 별도 API에서 처리)
        String pathPrefix = "booth_images/" + requestDto.getTitle();
        String defaultImageUrl = "";
        List<String> uploadedUrls = s3UploadUtil.uploadAsync(boothImages, pathPrefix, defaultImageUrl).join();
        Booth booth = BoothMapper.toEntity(member, requestDto, uploadedUrls.isEmpty() ? "" : uploadedUrls.get(0));
        booth.setImageUrls(uploadedUrls);
        boothRepository.save(booth);
        return CompletableFuture.completedFuture(BoothMapper.toResponseDto(booth));
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> updateBooth(Long memberId, Long boothId, String boothData, List<MultipartFile> boothImages)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        UpdateRequestDto requestDto = objectMapper.readValue(boothData, UpdateRequestDto.class);

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        if (requestDto.getName() != null) booth.setName(requestDto.getName());
        if (requestDto.getTitle() != null) booth.setTitle(requestDto.getTitle());
        if (requestDto.getDescription() != null) booth.setDescription(requestDto.getDescription());

        if (boothImages != null && !boothImages.isEmpty()) {
            String pathPrefix = "booth_images/" + (requestDto.getTitle() != null ? requestDto.getTitle() : booth.getTitle());
            List<String> oldUrls = booth.getImageUrls();

            // 새 이미지들 업로드 (동기)
            List<String> uploadedUrls = s3UploadUtil.uploadSync(boothImages, pathPrefix, "");

            // 기존 이미지들 삭제 비동기 요청
            if (oldUrls != null) {
                for (String oldUrl : oldUrls) {
                    if (oldUrl != null && !oldUrl.isEmpty()) s3AsyncService.deleteFile(oldUrl);
                }
            }

            // 대표 이미지는 첫번째
            booth.setTitleImage(uploadedUrls.isEmpty() ? null : uploadedUrls.get(0));
            booth.setImageUrls(uploadedUrls);

        } else {
            // 사용자가 이미지 필드를 비워서 전달했을 경우 기존 이미지를 삭제
            List<String> oldUrls = booth.getImageUrls();
            if (oldUrls != null) {
                for (String oldUrl : oldUrls) {
                    if (oldUrl != null && !oldUrl.isEmpty()) s3AsyncService.deleteFile(oldUrl);
                }
            }
            booth.setTitleImage(null);
            booth.setImageUrls(new java.util.ArrayList<>());
        }

        Booth updated = boothRepository.save(booth);
        return CompletableFuture.completedFuture(BoothMapper.toResponseDto(updated));
    }

    @Override
    @Transactional
    public void deleteBooth(Long memberId, Long boothId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        if(!booth.getOwner().getId().equals(memberId)){
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to delete this booth");
        }

        if (booth.getTitleImage() != null && !booth.getTitleImage().isEmpty()) {
            s3AsyncService.deleteFile(booth.getTitleImage());
        }

        // 연결된 모든 이벤트에서 제거
        var connectedEvents = booth.getEvents();
        for (Event e : connectedEvents.toArray(new Event[0])) {
            e.removeBooth(booth);
            booth.removeEvent(e);
        }
        boothRepository.delete(booth);
    }

    @Override
    public List<BoothResponseDto> getByMemberId(Long memberId){

        List<Booth> booths = boothRepository.findAllByOwnerIdWithOwner(memberId);

        return booths.stream()
                .map(BoothMapper::toResponseDto)
                .toList();
    }

    @Override
    public Optional<List<BoothResponseDto>> getByEventId(Long eventId){

        List<Booth> booths = boothRepository.findAllByOwnerIdWithOwnerAndEvents(eventId);

        List<BoothResponseDto> boothDtos = booths.stream()
                .map(BoothMapper::toResponseDto)
                .toList();

        return Optional.of(boothDtos);
    }

    @Override
    @Transactional
    public BoothResponseDto getBooth(Long memberId, Long boothId) {

        Booth booth = boothRepository.findByIdWithOwner(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        // 요청자가 부스 소유자면 방문자 수 증가를 생략
        if (booth.getOwner() == null || !booth.getOwner().getId().equals(memberId)) {
            int updated = boothRepository.increaseVisitorsCount(boothId);
            if (updated == 0) {
                throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
            }
            // 증가된 값을 반영하기 위해 엔티티 재조회
            booth = boothRepository.findByIdWithOwner(boothId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        }

        return BoothMapper.toResponseDto(booth);
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> linkBoothToEvent(Long memberId, Long boothId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = member.getRole() != null && member.getRole().name().equals("ADMIN");
        boolean isOrganizer = eventRoleService.hasOrganizerRole(memberId, eventId);
        boolean isBoothOwnerRole = eventRoleService.hasBoothOwnerRole(memberId, eventId);

        // BOOTH_OWNER는 자신의 부스만 연결할 수 있도록 제한
        if (!isAdmin && !isOrganizer && !(isBoothOwnerRole && booth.getOwner() != null && booth.getOwner().getId().equals(memberId))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to link this booth to the event");
        }

        // 다대다: 기존 연결을 제거하지 않고 다중 이벤트에 추가
        booth.addEvent(event);
        Booth saved = boothRepository.save(booth);
        return CompletableFuture.completedFuture(BoothMapper.toResponseDto(saved));
    }

    @Override
    @Transactional
    public void unlinkBoothFromEvent(Long memberId, Long boothId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        // 이미 해당 이벤트에 연결되어 있지 않으면 아무 작업 안함
        if (!booth.getEvents().contains(event)) {
            return;
        }

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = member.getRole() != null && member.getRole().name().equals("ADMIN");
        boolean isOrganizer = eventRoleService.hasOrganizerRole(memberId, event.getId());
        boolean isBoothOwnerRole = eventRoleService.hasBoothOwnerRole(memberId, event.getId());

        if (!isAdmin && !isOrganizer && !(isBoothOwnerRole && booth.getOwner() != null && booth.getOwner().getId().equals(memberId))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to unlink this booth from the event");
        }

        // 다대다: 해당 이벤트에서만 제거
        event.removeBooth(booth);
        booth.removeEvent(event);
        boothRepository.save(booth);
    }
}
