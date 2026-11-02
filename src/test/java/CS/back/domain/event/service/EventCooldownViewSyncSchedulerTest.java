package CS.back.domain.event.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.repository.EventRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Profile;

class EventCooldownViewSyncSchedulerTest {
    @Test void qaMutationDoesNotRegisterStartupSync() {
        assertTrue(EventCooldownViewSyncScheduler.class.isAnnotationPresent(Profile.class));
        assertNull(listener().getAnnotation(Profile.class));
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("qa-mutation");
            context.register(EventCooldownViewSyncScheduler.class);
            context.refresh();
            assertFalse(context.containsBean("eventCooldownViewSyncScheduler"));
        }
    }

    @Test void qaE2eAndDefaultProfilesStillRegisterStartupSync() {
        for (String profile : new String[] {"qa-e2e", "local"}) {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().setActiveProfiles(profile);
                registerDependencies(context);
                context.register(EventCooldownViewSyncScheduler.class);
                context.refresh();
                assertTrue(context.containsBean("eventCooldownViewSyncScheduler"));
            }
        }
    }

    @Test void startupSyncStillUpdatesCooldownViewCountOutsideQaMutation() {
        EventRepository events = mock(EventRepository.class);
        DashboardService dashboard = mock(DashboardService.class);
        EventCooldownViewCountWriter writer = mock(EventCooldownViewCountWriter.class);
        when(events.findEventIdsNeedingCooldownViewSync(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(List.of(7L));
        when(dashboard.countCooldownAppliedEventViewsByEventIds(List.of(7L))).thenReturn(Map.of(7L, 3L));

        new EventCooldownViewSyncScheduler(events, dashboard, writer).syncOnStartup();

        verify(writer).persistCountsSafely(Map.of(7L, 3L));
    }

    @Test void emptyStartupSyncDoesNotUpdateCooldownViewCount() {
        EventRepository events = mock(EventRepository.class);
        DashboardService dashboard = mock(DashboardService.class);
        EventCooldownViewCountWriter writer = mock(EventCooldownViewCountWriter.class);
        when(events.findEventIdsNeedingCooldownViewSync(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(List.of());

        new EventCooldownViewSyncScheduler(events, dashboard, writer).syncOnStartup();

        verifyNoInteractions(writer);
    }

    private static void registerDependencies(AnnotationConfigApplicationContext context) {
        context.registerBean(EventRepository.class, () -> mock(EventRepository.class));
        context.registerBean(DashboardService.class, () -> mock(DashboardService.class));
        context.registerBean(EventCooldownViewCountWriter.class, () -> mock(EventCooldownViewCountWriter.class));
    }

    private static java.lang.reflect.Method listener() {
        try {
            return EventCooldownViewSyncScheduler.class.getDeclaredMethod("syncOnStartup");
        } catch (NoSuchMethodException exception) {
            throw new AssertionError(exception);
        }
    }
}
