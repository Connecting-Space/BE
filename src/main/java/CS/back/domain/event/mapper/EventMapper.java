package CS.back.domain.event.mapper;

import CS.back.domain.event.dto.EventCreateRequestDto;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EventMapper {

    public static Event toEntity(EventCreateRequestDto requestDto, String eventImageUrl) {
        Event event = new Event();
        event.setTitle(requestDto.getTitle());
        event.setDescription(requestDto.getDescription());
        event.setStartDate(requestDto.getStartDate());
        event.setEndDate(requestDto.getEndDate());
        event.setLocation(requestDto.getLocation());
        event.setStatus(requestDto.getStatus());
        event.setTitleImage(eventImageUrl);
        return event;
    }

    public static EventResponseDto toResponseDto(Event event) {
        EventResponseDto dto = new EventResponseDto();
        dto.setId(event.getId());
        dto.setTitle(event.getTitle());
        dto.setDescription(event.getDescription());
        dto.setStartDate(event.getStartDate());
        dto.setEndDate(event.getEndDate());
        dto.setStatus(event.getStatus());
        dto.setLocation(event.getLocation());
        dto.setMapLayout(event.getMapLayout());
        dto.setViewCount(event.getViewCount());
        dto.setLikesCount(event.getLikesCount());
        dto.setSharesCount(event.getSharesCount());
        dto.setVisitorsCount(event.getVisitorsCount());
        dto.setCommentsCount(event.getCommentsCount());
        dto.setTitleImage(event.getTitleImage());
        dto.setImageUrls(event.getImageUrls());

        if (event.getEventRoles() != null) {
            for (CS.back.domain.event.entity.EventRole role : event.getEventRoles()) {
                if (role.getRole() == CS.back.domain.event.entity.EventRoleType.ORGANIZER) {
                    var host = role.getMember();
                    dto.setHostId(host.getId());
                    dto.setHostName(host.getName());
                    dto.setHostProfileImageUrl(host.getProfileImageUrl());
                    break;
                }
            }
        }

        return dto;
    }
}
