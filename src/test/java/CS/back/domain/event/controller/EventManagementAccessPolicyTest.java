package CS.back.domain.event.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.Query;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(EventManagementAccessPolicyTest.SecuritySlice.class)
class EventManagementAccessPolicyTest {

    @org.springframework.beans.factory.annotation.Autowired
    private EventController eventController;

    @org.springframework.beans.factory.annotation.Autowired
    private EventService eventService;

    @BeforeEach
    void resetState() {
        org.mockito.Mockito.reset(eventService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void managementListUsesTheAuthenticatedPrincipalAndRejectsMemberIdTampering() {
        authenticate(101L);
        when(eventService.getEventsByMemberId(101L)).thenReturn(List.of());

        eventController.getMyEvents(101L);

        verify(eventService).getEventsByMemberId(101L);
        assertThrows(AccessDeniedException.class, () -> eventController.getMyEvents(202L));
        verifyNoMoreInteractions(eventService);
    }

    @Test
    void anonymousCallerCannotUseManagementList() {
        assertThrows(AccessDeniedException.class, () -> eventController.getMyEvents(101L));
        verifyNoInteractions(eventService);
    }

    @Test
    void controllerDeclaresSelfOnlyPolicyForTheManagementList() throws Exception {
        Method method = EventController.class.getMethod("getMyEvents", Long.class);
        assertThat(method.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("@auth.isAuthenticatedSelf(#memberId)");
    }

    @Test
    void managementRepositoryQueryDoesNotFilterRoleHoldersToPublicEvents() throws Exception {
        Method method = EventRepository.class.getMethod(
                "findAllWithRolesByMemberIdAndRoleIn", Long.class, List.class);
        String query = method.getAnnotation(Query.class).value();

        assertThat(query).contains("m.id = :memberId", "r.role in :roles")
                .doesNotContain("e.isPublic = true");
    }

    private void authenticate(Long memberId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                memberId, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @Configuration
    @EnableMethodSecurity
    static class SecuritySlice {
        @Bean
        MemberService memberService() {
            return mock(MemberService.class);
        }

        @Bean(name = "auth")
        AuthHelper authHelper(MemberService memberService) {
            return new AuthHelper(memberService);
        }

        @Bean
        EventService eventService() {
            return mock(EventService.class);
        }

        @Bean
        EventController eventController(EventService eventService) {
            return new EventController(eventService);
        }
    }
}
