package CS.back.domain.event.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.event.service.EventService;
import CS.back.global.exception.ApiException;
import CS.back.global.exception.GlobalExceptionHandler;
import CS.back.global.response.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** HTTP contract for the anonymous public booth-list endpoint only. */
class EventPublicBoothAccessControllerTest {

    private final EventService eventService = mock(EventService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new EventController(eventService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void publicEventBoothsKeepTheExistingSuccessEnvelopeAndDtoFields() throws Exception {
        BoothPublicListItemDto booth = new BoothPublicListItemDto();
        booth.setId(81L);
        booth.setName("Public QA booth");
        booth.setTitle("Public title");
        when(eventService.getBoothsByEventId(13L)).thenReturn(List.of(booth));

        mockMvc.perform(get("/api/events/13/booths"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data[0].id").value(81))
                .andExpect(jsonPath("$.data[0].name").value("Public QA booth"))
                .andExpect(jsonPath("$.data[0].title").value("Public title"));
    }

    @Test
    void privateEventBoothsUseTheExistingNotFoundHttpContract() throws Exception {
        when(eventService.getBoothsByEventId(14L))
                .thenThrow(new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: 14"));

        mockMvc.perform(get("/api/events/14/booths"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVENT_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.data").value("Event not found with id: 14"));
    }

    @Test
    void missingEventBoothsKeepTheSameNotFoundHttpContract() throws Exception {
        when(eventService.getBoothsByEventId(404L))
                .thenThrow(new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: 404"));

        mockMvc.perform(get("/api/events/404/booths"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVENT_NOT_FOUND.getCode()));
    }
}
