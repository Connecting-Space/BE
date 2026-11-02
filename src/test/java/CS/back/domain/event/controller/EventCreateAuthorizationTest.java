package CS.back.domain.event.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.service.EventService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(EventCreateAuthorizationTest.SecuritySlice.class)
class EventCreateAuthorizationTest {

    private static final String EVENT_DATA = "{\"title\":\"QA Event\",\"role\":\"ADMIN\"}";

    @Autowired
    private EventController eventController;

    @Autowired
    private AuthHelper authHelper;

    @Autowired
    private MemberService memberService;

    @Autowired
    private EventService eventService;

    @BeforeEach
    void resetCollaborators() {
        org.mockito.Mockito.reset(memberService, eventService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedUserCanCreateAnEventAsSelf() throws Exception {
        authenticate(1L, "ROLE_USER");
        when(eventService.createEvent(eq(1L), eq(EVENT_DATA), any()))
                .thenReturn(CompletableFuture.completedFuture(new EventResponseDto()));

        eventController.createEvent(1L, EVENT_DATA, List.of());

        verify(eventService).createEvent(eq(1L), eq(EVENT_DATA), any());
        verify(memberService, never()).isAdmin(any());
    }

    @Test
    void authenticatedUserCannotCreateAnEventForAnotherMember() {
        authenticate(1L, "ROLE_USER");

        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(2L, EVENT_DATA, List.of()));

        verifyNoInteractions(eventService);
    }

    @Test
    void unauthenticatedRequestIsRejectedBeforeCreate() {
        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(1L, EVENT_DATA, List.of()));

        verifyNoInteractions(eventService);
    }

    @Test
    void anonymousAuthenticationIsRejectedBeforeCreate() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "anonymous",
                "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(1L, EVENT_DATA, List.of()));

        verifyNoInteractions(eventService);
    }

    @Test
    void requestBodyRoleDoesNotEscalateCreatePermission() {
        authenticate(1L, "ROLE_ADMIN");

        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(2L, EVENT_DATA, List.of()));

        verify(memberService, never()).isAdmin(any());
        verifyNoInteractions(eventService);
    }

    @Test
    void adminCanCreateAnEventAsSelfButNotForAnotherMember() throws Exception {
        when(memberService.isAdmin(9L)).thenReturn(true);
        when(memberService.isAdmin(1L)).thenReturn(false);
        assertThat(authHelper.isAdmin(9L)).isTrue();
        assertThat(authHelper.isAdmin(1L)).isFalse();

        authenticate(9L, "ROLE_ADMIN");
        when(eventService.createEvent(eq(9L), eq(EVENT_DATA), any()))
                .thenReturn(CompletableFuture.completedFuture(new EventResponseDto()));
        eventController.createEvent(9L, EVENT_DATA, List.of());
        verify(eventService).createEvent(eq(9L), eq(EVENT_DATA), any());

        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(1L, EVENT_DATA, List.of()));
        verify(eventService, never()).createEvent(eq(1L), any(), any());
    }

    @Test
    void selfCreateDoesNotGrantPlatformAdmin() {
        when(memberService.isAdmin(1L)).thenReturn(false);
        authenticate(1L, "ROLE_USER");

        assertThat(authHelper.isAuthenticatedSelf(1L)).isTrue();
        assertThat(authHelper.isAdmin(1L)).isFalse();
    }

    @Test
    void organizerRoleOnAnotherEventDoesNotAuthorizeCreate() throws Exception {
        Method create = EventController.class.getMethod("createEvent", Long.class, String.class, List.class);
        assertThat(create.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("@auth.isAuthenticatedSelf(#memberId)")
                .doesNotContain("hasOrganizerRole");

        authenticate(1L, "ROLE_USER");
        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(2L, EVENT_DATA, List.of()));
        verifyNoInteractions(eventService);
    }

    @Test
    void updateAndDeleteKeepAdminOrOrganizerChecks() throws Exception {
        Method update = EventController.class.getMethod(
                "updateEvent", Long.class, Long.class, String.class, List.class);
        Method delete = EventController.class.getMethod("deleteEvent", Long.class, Long.class);
        assertThat(update.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)");
        assertThat(delete.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)");
    }

    @Test
    void nonLongPrincipalIsNotTrusted() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("1", null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));

        assertThat(authHelper.isAuthenticatedSelf(1L)).isFalse();
        assertThrows(AccessDeniedException.class, () -> eventController.createEvent(1L, EVENT_DATA, List.of()));
        verifyNoInteractions(eventService);
    }

    @Test
    void policyIsNotProfileSpecific() {
        assertThat(EventController.class.getAnnotations())
                .noneMatch(annotation -> annotation.annotationType().getSimpleName().equals("Profile"));
        assertThat(AuthHelper.class.getAnnotations())
                .noneMatch(annotation -> annotation.annotationType().getSimpleName().equals("Profile"));
        assertThat(authHelper.isAuthenticatedSelf(1L)).isFalse();
    }

    private void authenticate(Long memberId, String authority) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                memberId,
                null,
                List.of(new SimpleGrantedAuthority(authority))));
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
