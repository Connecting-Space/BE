package CS.back.domain.booth.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.UpdateRequestDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.dto.CreateRequestDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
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
    private final S3UploadUtil s3UploadUtil;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;


    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> createBooth(Long memberId, Long eventId, String boothData, MultipartFile boothImage)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        CreateRequestDto requestDto = objectMapper.readValue(boothData, CreateRequestDto.class);

        // Event 존재 확인
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));


        // 프로필 이미지 업로드 (비동기 처리)
        String pathPrefix = "booth_images/" + requestDto.getTitle();
        String defaultImageUrl = "";
        String imageUrl = s3UploadUtil.uploadAsync(boothImage, pathPrefix, defaultImageUrl).join();
        Booth booth = BoothMapper.toEntity(requestDto, imageUrl);
        event.addBooth(booth);
        boothRepository.save(booth);
        return CompletableFuture.completedFuture(BoothMapper.toResponseDto(booth));
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> updateBooth(Long memberId, Long boothId, String boothData, MultipartFile boothImage)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        UpdateRequestDto requestDto = objectMapper.readValue(boothData, UpdateRequestDto.class);

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Booth not found with id: " + boothId));

        if (requestDto.getName() != null) booth.setName(requestDto.getName());
        if (requestDto.getTitle() != null) booth.setTitle(requestDto.getTitle());
        if (requestDto.getDescription() != null) booth.setDescription(requestDto.getDescription());

        if (boothImage != null && !boothImage.isEmpty()) {
            String pathPrefix = "booth_images/" + (requestDto.getTitle() != null ? requestDto.getTitle() : booth.getTitle());
            String oldUrl = booth.getTitleImage();

            // 새 이미지 업로드
            String uploadedUrl = s3UploadUtil.uploadSync(boothImage, pathPrefix, oldUrl);

            // 기존 이미지 삭제
            if (oldUrl != null && !oldUrl.isEmpty()) {
                s3AsyncService.deleteFile(oldUrl);
            }

            booth.setTitleImage(uploadedUrl);

        } else {
            String oldUrl = booth.getTitleImage();

            if (oldUrl != null && !oldUrl.isEmpty()) {
                s3AsyncService.deleteFile(oldUrl);
            }

            booth.setTitleImage(null);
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

        Event event = booth.getEvent();
        if (event != null) {
            event.removeBooth(booth); // 컬렉션에서 제거 + 소유쪽 해제
        }
    }

    @Override
    public Optional<List<BoothResponseDto>> getByEventId(Long memberId, Long eventId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        List<Booth> booths = boothRepository.findByEventId(eventId).orElse(List.of());
        List<BoothResponseDto> boothDtos = booths.stream()
                .map(BoothMapper::toResponseDto)
                .toList();
        return Optional.of(boothDtos);
    }

    @Override
    public Optional<BoothResponseDto> getBooth(Long memberId, Long eventId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Event not found with id: " + eventId));

        BoothResponseDto boothResponseDto = BoothMapper.toResponseDto(booth);
        return Optional.of(boothResponseDto);
    }
}
