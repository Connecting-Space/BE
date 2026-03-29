package CS.back.domain.schedule.service;


import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.schedule.dto.EventScheduleRequestDto;
import CS.back.domain.schedule.dto.EventScheduleResponseDto;
import CS.back.domain.schedule.dto.ScheduleOrderGroupDto;
import CS.back.domain.schedule.dto.ScheduleOrderUpdateRequestDto;
import CS.back.domain.schedule.entity.EventSchedule;
import CS.back.domain.schedule.mapper.EventScheduleMapper;
import CS.back.domain.schedule.repository.EventScheduleRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EventScheduleServiceImpl implements EventScheduleService {

    private final EventScheduleRepository eventScheduleRepository;
    private final EventRepository eventRepository;

    @Transactional
    @Override
    public EventScheduleResponseDto createEventSchedule(Long eventId, EventScheduleRequestDto requestDto) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        validateScheduleRequest(event, requestDto);

        int nextDisplayOrder = getNextDisplayOrder(eventId, requestDto.getStartTime());

        EventSchedule eventSchedule = EventScheduleMapper.toEntity(event, requestDto, nextDisplayOrder);
        EventSchedule savedEventSchedule = eventScheduleRepository.save(eventSchedule);
        return EventScheduleMapper.toResponseDto(eventId, savedEventSchedule);
    }

    @Transactional
    @Override
    public EventScheduleResponseDto updateEventSchedule(Long eventId, Long scheduleId, EventScheduleRequestDto requestDto) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        EventSchedule eventSchedule = eventScheduleRepository.findByIdAndEvent_Id(scheduleId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.SCHEDULE_NOT_FOUND));

        validateScheduleRequest(event, requestDto);

        LocalDateTime oldStartTime = eventSchedule.getStartTime();
        LocalDateTime newStartTime = requestDto.getStartTime();

        boolean isStartTimeChanged = !oldStartTime.equals(newStartTime);

        if(isStartTimeChanged) {
            reindexDisplayOrderAfterRemoval(eventId, oldStartTime, eventSchedule.getId());
            int nextDisplayOrder = getNextDisplayOrder(eventId, newStartTime);
            eventSchedule.updateDisplayOrder(nextDisplayOrder);
        }

        eventSchedule.updateEventSchedule(requestDto);
        return EventScheduleMapper.toResponseDto(event.getId(), eventSchedule);
    }

    @Transactional
    @Override
    public void deleteEventSchedule(Long eventId, Long scheduleId) {
        if(!eventRepository.existsById(eventId)){
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        EventSchedule eventSchedule = eventScheduleRepository.findByIdAndEvent_Id(scheduleId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.SCHEDULE_NOT_FOUND));

        LocalDateTime oldStartTime = eventSchedule.getStartTime();
        Long deletedScheduleId = eventSchedule.getId();

        eventScheduleRepository.delete(eventSchedule);
        eventScheduleRepository.flush();

        reindexDisplayOrderAfterRemoval(eventId, oldStartTime, deletedScheduleId);
    }

    @Override
    public List<EventScheduleResponseDto> getEventSchedulesByEventId(Long eventId) {
        if(!eventRepository.existsById(eventId)){
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        List<EventSchedule> schedules = eventScheduleRepository.findByEvent_IdOrderByStartTimeAscDisplayOrderAsc(eventId);

        return schedules.stream()
                .map(schedule -> EventScheduleMapper.toResponseDto(eventId, schedule))
                .toList();
    }

    @Override
    @Transactional
    public void updateScheduleOrders(Long eventId, ScheduleOrderUpdateRequestDto requestDto){
        if(!eventRepository.existsById(eventId)){
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        List<Long> allScheduleIds = requestDto.getGroups().stream()
                .flatMap(group -> group.getScheduleIdsInOrder().stream())
                .toList();

        validateDuplicateScheduleIds(allScheduleIds);

        List<EventSchedule> schedules =
                eventScheduleRepository.findAllByEvent_IdAndIdIn(eventId, allScheduleIds);

        if(schedules.size() != allScheduleIds.size()){
            throw new ApiException(ErrorCode.SCHEDULE_NOT_FOUND);
        }

        Map<Long, EventSchedule> scheduleMap = schedules.stream()
                .collect(Collectors.toMap(EventSchedule::getId, Function.identity()));

        validateOrderGroups(requestDto.getGroups(), scheduleMap);
        applyDisplayOrders(requestDto.getGroups(),scheduleMap);
    }

    private void validateScheduleRequest(Event event, EventScheduleRequestDto requestDto) {
        if(requestDto.getStartTime().isAfter(requestDto.getEndTime())){
            throw new ApiException(ErrorCode.INVALID_SCHEDULE_TIME);
        }

        if (requestDto.getStartTime().isBefore(event.getStartDate()) ||
                requestDto.getEndTime().isAfter(event.getEndDate())) {
            throw new ApiException(ErrorCode.INVALID_SCHEDULE_RANGE);
        }

        if(Boolean.TRUE.equals(requestDto.getNotificationEnabled()) && (requestDto.getNotificationMinutesBefore() == null || requestDto.getNotificationMinutesBefore() <= 0)){
            throw new ApiException(ErrorCode.INVALID_NOTIFICATION_SETTING_1);
        }

        if(Boolean.FALSE.equals(requestDto.getNotificationEnabled()) && requestDto.getNotificationMinutesBefore() != null){
            throw new ApiException(ErrorCode.INVALID_NOTIFICATION_SETTING_2);
        }
    }

    private int getNextDisplayOrder(Long eventId, LocalDateTime startTime) {
        Integer maxDisplayOrder =
                eventScheduleRepository.findMaxDisplayOrderByEventIdAndStartTime(eventId, startTime);
        return maxDisplayOrder + 1;
    }

    private void reindexDisplayOrderAfterRemoval(Long eventId, LocalDateTime startTime, Long excludedScheduleId) {
        List<EventSchedule> schedules =
                eventScheduleRepository.findByEvent_IdAndStartTimeOrderByDisplayOrderAsc(eventId, startTime);

        int order = 1;
        for(EventSchedule schedule : schedules){
            if(schedule.getId().equals(excludedScheduleId)){
                continue;
            }

            if(!Objects.equals(schedule.getDisplayOrder(), order)){
                schedule.updateDisplayOrder(order);
            }
            order++;
        }
    }

    private void validateDuplicateScheduleIds(List<Long> allScheduleIds){
        Set<Long> uniqueIds = new HashSet<>(allScheduleIds);
        if (uniqueIds.size() != allScheduleIds.size()) {
            throw new ApiException(ErrorCode.INVALID_SCHEDULE_ORDER_REQUEST);
        }
    }

    private void validateOrderGroups(List<ScheduleOrderGroupDto> groups, Map<Long, EventSchedule> scheduleMap){
        for(ScheduleOrderGroupDto group : groups){
            for (Long scheduleId : group.getScheduleIdsInOrder()) {
                EventSchedule schedule = scheduleMap.get(scheduleId);

                if(schedule == null) {
                    throw new ApiException(ErrorCode.SCHEDULE_NOT_FOUND);
                }

                if(!schedule.getStartTime().equals(group.getStartTime())){
                    throw new ApiException(ErrorCode.INVALID_SCHEDULE_ORDER_GROUP);
                }
            }
        }
    }

    private void applyDisplayOrders(List<ScheduleOrderGroupDto> groups, Map<Long, EventSchedule> scheduleMap){
        for(ScheduleOrderGroupDto group : groups){
            List<Long> orderIds = group.getScheduleIdsInOrder();

            for(int i = 0; i < orderIds.size(); i++){
                Long scheduleId = orderIds.get(i);
                int newDisplayOrder = i + 1;

                EventSchedule schedule = scheduleMap.get(scheduleId);

                if (!Objects.equals(schedule.getDisplayOrder(), newDisplayOrder)){
                    schedule.updateDisplayOrder(newDisplayOrder);
                }
            }
        }
    }


}
