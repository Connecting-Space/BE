package CS.back.domain.schedule.mapper;

import CS.back.domain.event.entity.Event;
import CS.back.domain.schedule.dto.EventScheduleRequestDto;
import CS.back.domain.schedule.dto.EventScheduleResponseDto;
import CS.back.domain.schedule.entity.EventSchedule;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EventScheduleMapper {

    public static EventSchedule toEntity(Event event, EventScheduleRequestDto requestDto, int displayOrder) {
        return new EventSchedule(
            event,
            requestDto.getCategory(),
            requestDto.getTitle(),
            requestDto.getStartTime(),
            requestDto.getEndTime(),
            requestDto.getLocation(),
            requestDto.getCardBackgroundColor(),
            displayOrder,
            requestDto.getNotificationEnabled(),
            requestDto.getNotificationMinutesBefore()
        );
    }

    public static EventScheduleResponseDto toResponseDto(Long eventId, EventSchedule eventSchedule) {
        return new EventScheduleResponseDto(
            eventSchedule.getId(),
            eventId,
            eventSchedule.getCategory(),
            eventSchedule.getTitle(),
            eventSchedule.getStartTime(),
            eventSchedule.getEndTime(),
            eventSchedule.getLocation(),
            eventSchedule.getCardBackgroundColor(),
            eventSchedule.getDisplayOrder(),
            eventSchedule.isNotificationEnabled(),
            eventSchedule.getNotificationMinutesBefore()
        );
    }
}
