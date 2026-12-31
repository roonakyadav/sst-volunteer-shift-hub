package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.exception.GlobalExceptionHandler;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {
    @Test
    void unexpectedServiceFailureIsLoggedAndSafeOverHttp(CapturedOutput output) throws Exception {
        var service = mock(OrganizerProfileService.class);
        when(service.findById(1L)).thenThrow(new IllegalStateException("test-only failure detail"));
        var mvc = MockMvcBuilders.standaloneSetup(new OrganizerProfileController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(get("/api/profiles/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"status":500,"message":"Internal server error","path":"/api/profiles/1","errors":{}}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
        assertThat(output.getOut() + output.getErr()).contains("IllegalStateException: test-only failure detail");
    }
}
