package CS.back.domain.map.service;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.map.dto.MapLayoutDto;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.domain.member.entity.Role;
import CS.back.domain.event.service.EventRoleService;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MapLayoutServiceImpl implements MapLayoutService {

    private static final String LAYOUT_IMAGE_PREFIX = "map-layout";

    private final MapLayoutRepository mapLayoutRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final EventRoleService eventRoleService;
    private final S3UploadUtil s3UploadUtil;

    @Override
    @Transactional
    public MapLayoutDto createOrUpdate(Long operatorMemberId, Long eventId, String mapJson) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        // 권한 검사: ADMIN 이거나 해당 이벤트의 ORGANIZER 여야 함
        boolean isAdmin = memberRepository.findById(operatorMemberId)
                .map(m -> m.getRole() == Role.ADMIN)
                .orElse(false);
        boolean isOrganizer = eventRoleService.hasOrganizerRole(operatorMemberId, eventId);
        if (!isAdmin && !isOrganizer) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }

        Optional<MapLayout> existing = mapLayoutRepository.findByEventId(eventId);
        MapLayout layout;
        if (existing.isPresent()) {
            layout = existing.get();
            layout.setMapJson(mapJson);
        } else {
            layout = MapLayout.builder()
                    .event(event)
                    .mapJson(mapJson)
                    .build();
        }
        mapLayoutRepository.save(layout);
        return new MapLayoutDto(layout.getId(), eventId, layout.getMapJson());
    }

    @Override
    public Optional<MapLayoutDto> getByEventId(Long eventId) {
        return mapLayoutRepository
                .findByEventId(eventId)
                .map(l -> new MapLayoutDto(l.getId(), l.getEvent().getId(), l.getMapJson()))
                .or(
                        () ->
                                eventRepository
                                        .findById(eventId)
                                        .filter(
                                                e ->
                                                        e.getMapLayout() != null
                                                                && !e.getMapLayout().isBlank())
                                        .map(e -> new MapLayoutDto(null, eventId, e.getMapLayout())));
    }

    @Override
    @Transactional
    public void deleteByEventId(Long operatorMemberId, Long eventId) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        MapLayout layout = mapLayoutRepository.findByEventId(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        boolean isAdmin = memberRepository.findById(operatorMemberId)
                .map(m -> m.getRole() == Role.ADMIN)
                .orElse(false);
        boolean isOrganizer = eventRoleService.hasOrganizerRole(operatorMemberId, eventId);
        if (!isAdmin && !isOrganizer) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }

        mapLayoutRepository.delete(layout);
    }

    @Override
    @Transactional
    public String uploadLayoutImage(Long operatorMemberId, Long eventId, MultipartFile file) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        boolean isAdmin = memberRepository.findById(operatorMemberId)
                .map(m -> m.getRole() == Role.ADMIN)
                .orElse(false);
        boolean isOrganizer = eventRoleService.hasOrganizerRole(operatorMemberId, eventId);
        if (!isAdmin && !isOrganizer) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }

        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미지 파일이 필요합니다.");
        }

        String prefix = LAYOUT_IMAGE_PREFIX + "/" + eventId;
        return s3UploadUtil.uploadSync(file, prefix, "");
    }
}
