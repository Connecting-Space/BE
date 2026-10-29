package CS.back.domain.booth.controller;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import java.util.List;
import java.lang.reflect.Method;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(BoothManagementAccessPolicyTest.SecuritySlice.class)
class BoothManagementAccessPolicyTest {

    @org.springframework.beans.factory.annotation.Autowired
    private BoothController boothController;

    @org.springframework.beans.factory.annotation.Autowired
    private BoothService boothService;

    @BeforeEach
    void resetState() {
        org.mockito.Mockito.reset(boothService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void ownBoothListUsesTheAuthenticatedPrincipal() {
        authenticate(101L);
        when(boothService.getByMemberId(101L)).thenReturn(List.of());

        boothController.getMyBooths(101L);

        verify(boothService).getByMemberId(101L);
    }

    @Test
    void anonymousCallerCannotUseOwnBoothList() {
        assertThrows(AccessDeniedException.class, () -> boothController.getMyBooths(101L));
        verifyNoInteractions(boothService);
    }

    @Test
    void mismatchedPrincipalCannotSelectAnotherMembersBoothList() {
        authenticate(101L);

        assertThrows(AccessDeniedException.class, () -> boothController.getMyBooths(202L));
        verifyNoMoreInteractions(boothService);
    }

    @Test
    void controllerDeclaresSelfOnlyPolicyForOwnBoothList() throws Exception {
        Method method = BoothController.class.getMethod("getMyBooths", Long.class);

        org.assertj.core.api.Assertions.assertThat(method.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("@auth.isAuthenticatedSelf(#memberId)");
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
        BoothService boothService() {
            return mock(BoothService.class);
        }

        @Bean
        AnalyticsLogService analyticsLogService() {
            return mock(AnalyticsLogService.class);
        }

        @Bean
        BoothController boothController(BoothService boothService, AnalyticsLogService analyticsLogService) {
            return new BoothController(boothService, analyticsLogService);
        }
    }
}
