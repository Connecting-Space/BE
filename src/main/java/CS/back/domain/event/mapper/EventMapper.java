package CS.back.domain.event.mapper;

import CS.back.domain.event.dto.EventCategoryDto;
import CS.back.domain.event.dto.EventCreateRequestDto;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.BoothCategoryDefinition;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.entity.Status;
import CS.back.domain.member.entity.Member;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EventMapper {

    public static String normalizeColorHex(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.isEmpty() || !t.startsWith("#")) {
            return null;
        }
        if (!t.matches("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")) {
            return null;
        }
        return t.toLowerCase();
    }

    public static List<BoothCategoryDefinition> normalizeCategoryDefinitions(List<EventCategoryDto> raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        Map<String, BoothCategoryDefinition> byLabel = new LinkedHashMap<>();
        for (EventCategoryDto dto : raw) {
            if (dto == null || dto.getLabel() == null) {
                continue;
            }
            String t = dto.getLabel().trim();
            if (t.isEmpty() || t.length() > 120) {
                continue;
            }
            if (byLabel.containsKey(t)) {
                continue;
            }
            String color = normalizeColorHex(dto.getColor());
            byLabel.put(t, new BoothCategoryDefinition(t, color));
            if (byLabel.size() >= 100) {
                break;
            }
        }
        return new ArrayList<>(byLabel.values());
    }

    public static Event toEntity(EventCreateRequestDto requestDto, String eventImageUrl) {
        Event event = new Event();
        event.setTitle(requestDto.getTitle());
        event.setDescription(requestDto.getDescription());
        event.setStartDate(requestDto.getStartDate());
        event.setEndDate(requestDto.getEndDate());
        event.setLocation(requestDto.getLocation());
        event.setStatus(resolveStatusBySchedule(requestDto.getStartDate(), requestDto.getEndDate(), LocalDateTime.now()));
        event.setTitleImage(eventImageUrl);
        event.setBoothCategories(normalizeCategoryDefinitions(requestDto.getCategories()));
        event.setAwardTeams(normalizeCategoryDefinitions(requestDto.getAwardTeams()));
        event.setInviteOnly(Boolean.TRUE.equals(requestDto.getInviteOnly()));
        event.setIsPublic(true);
        return event;
    }

    public static EventResponseDto toResponseDto(Event event) {
        EventResponseDto dto = new EventResponseDto();
        dto.setId(event.getId());
        dto.setTitle(event.getTitle());
        dto.setDescription(event.getDescription());
        dto.setStartDate(event.getStartDate());
        dto.setEndDate(event.getEndDate());
        dto.setStatus(resolveStatusBySchedule(event.getStartDate(), event.getEndDate(), LocalDateTime.now()));
        dto.setLocation(event.getLocation());
        dto.setMapLayout(event.getMapLayout());
        dto.setViewCount(event.getViewCount());
        dto.setLikesCount(event.getLikesCount());
        dto.setSharesCount(event.getSharesCount());
        dto.setVisitorsCount(event.getVisitorsCount());
        dto.setCooldownViewCount(
                event.getCooldownViewCount() != null ? event.getCooldownViewCount() : 0L);
        dto.setCommentsCount(event.getCommentsCount());
        dto.setTitleImage(event.getTitleImage());
        dto.setImageUrls(event.getImageUrls());
        List<EventCategoryDto> categoryDtos = new ArrayList<>();
        if (event.getBoothCategories() != null) {
            for (BoothCategoryDefinition d : event.getBoothCategories()) {
                if (d.getLabel() == null || d.getLabel().isBlank()) {
                    continue;
                }
                categoryDtos.add(new EventCategoryDto(d.getLabel(), d.getColorHex()));
            }
        }
        dto.setCategories(categoryDtos);
        List<EventCategoryDto> awardTeamDtos = new ArrayList<>();
        if (event.getAwardTeams() != null) {
            for (BoothCategoryDefinition d : event.getAwardTeams()) {
                if (d.getLabel() == null || d.getLabel().isBlank()) {
                    continue;
                }
                awardTeamDtos.add(new EventCategoryDto(d.getLabel(), d.getColorHex()));
            }
        }
        dto.setAwardTeams(awardTeamDtos);
        dto.setInviteOnly(Boolean.TRUE.equals(event.getInviteOnly()));
        dto.setIsPublic(!Boolean.FALSE.equals(event.getIsPublic()));

        if (event.getEventRoles() != null) {
            for (EventRole role : event.getEventRoles()) {
                if (role.getRole() == EventRoleType.ORGANIZER) {
                    applyOrganizerHost(dto, role.getMember());
                    break;
                }
            }
        }

        return dto;
    }

    public static void applyOrganizerHost(EventResponseDto dto, Member host) {
        if (dto == null || host == null) {
            return;
        }
        dto.setHostId(host.getId());
        dto.setHostName(host.getName());
        dto.setHostProfileImageUrl(host.getProfileImageUrl());
    }

    public static Map<Long, EventRole> indexOrganizersByEventId(Collection<EventRole> organizers) {
        if (organizers == null || organizers.isEmpty()) {
            return Map.of();
        }
        return organizers.stream()
                .filter(er -> er.getEvent() != null && er.getEvent().getId() != null)
                .collect(Collectors.toMap(er -> er.getEvent().getId(), Function.identity(), (a, b) -> a));
    }

    public static Status resolveStatusBySchedule(LocalDateTime startDate, LocalDateTime endDate, LocalDateTime now) {
        if (startDate == null || endDate == null) {
            return Status.UPCOMING;
        }
        if (now.isBefore(startDate)) {
            return Status.UPCOMING;
        }
        if (now.isAfter(endDate)) {
            return Status.COMPLETED;
        }
        return Status.ONGOING;
    }
}
