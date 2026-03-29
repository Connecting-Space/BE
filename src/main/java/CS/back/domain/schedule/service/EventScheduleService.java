package CS.back.domain.schedule.service;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.schedule.dto.EventScheduleRequestDto;
import CS.back.domain.schedule.dto.EventScheduleResponseDto;
import CS.back.domain.schedule.dto.ScheduleOrderUpdateRequestDto;
import java.util.List;

public interface EventScheduleService {

    EventScheduleResponseDto createEventSchedule(Long eventId, EventScheduleRequestDto requestDto);

    EventScheduleResponseDto updateEventSchedule(Long eventId, Long scheduleId, EventScheduleRequestDto requestDto);

    void deleteEventSchedule(Long eventId, Long scheduleId);

    List<EventScheduleResponseDto> getEventSchedulesByEventId(Long eventId);

    void updateScheduleOrders(Long eventId, ScheduleOrderUpdateRequestDto requestDto);
}
