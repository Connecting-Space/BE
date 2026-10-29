package CS.back.domain.booth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.service.BoothService;
import CS.back.global.exception.ApiException;
import CS.back.global.exception.GlobalExceptionHandler;
import CS.back.global.response.ErrorCode;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class BoothPublicAccessControllerTest {

    private final BoothService boothService = mock(BoothService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BoothController(boothService, mock(AnalyticsLogService.class)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void privateOnlyBoothUsesExistingBoothNotFoundHttpContract() throws Exception {
        when(boothService.getBooth(null, 71L, false))
                .thenThrow(new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: 71"));

        mockMvc.perform(get("/api/booths/71"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.BOOTH_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.data").value("Booth not found with id: 71"));
    }

    @Test
    void publicLinkedBoothKeepsTheExistingSuccessEnvelope() throws Exception {
        BoothResponseDto booth = BoothResponseDto.builder().id(72L).title("Public booth").build();
        when(boothService.getBooth(null, 72L, false)).thenReturn(booth);

        mockMvc.perform(get("/api/booths/72"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data.id").value(72))
                .andExpect(jsonPath("$.data.title").value("Public booth"));
    }

    @Test
    void privateLegacyEventListKeepsItsExistingEmptySuccessContract() throws Exception {
        when(boothService.getByEventId(18L)).thenReturn(Optional.of(List.of()));

        mockMvc.perform(get("/api/booths/18/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void privateOnlyBoothCoOwnersUseTheExistingBoothNotFoundHttpContract() throws Exception {
        when(boothService.listCoOwners(null, 71L))
                .thenThrow(new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: 71"));

        mockMvc.perform(get("/api/booths/71/co-owners"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.BOOTH_NOT_FOUND.getCode()));
    }
}
