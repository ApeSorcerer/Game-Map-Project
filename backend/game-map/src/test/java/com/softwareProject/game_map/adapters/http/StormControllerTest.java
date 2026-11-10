package com.softwareProject.game_map.adapters.http;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StormControllerTest {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new StormController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    private static final String CIRCLE_500 = "{\"type\":\"CIRCLE\",\"center\":{\"lat\":52.09,\"lng\":5.12},\"radiusMeters\":500}";

    private ResultActions preview(String body) throws Exception {
        return mvc.perform(post("/storm/preview").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void previewsEveryPaceInOrder() throws Exception {
        preview("{\"boundary\":" + CIRCLE_500 + ",\"phases\":1,\"finalRadiusMeters\":75}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finalRadiusMin").value(30))
                .andExpect(jsonPath("$.finalRadiusMax").value(450))
                .andExpect(jsonPath("$.paces.length()").value(4))
                .andExpect(jsonPath("$.paces[*].pace").value(org.hamcrest.Matchers.contains("RELAXED", "NORMAL", "FAST", "TEST")))
                .andExpect(jsonPath("$.paces[1].firstShrinkSeconds").value(300))
                .andExpect(jsonPath("$.paces[1].finalSizeFastestSeconds").value(725))
                .andExpect(jsonPath("$.paces[1].finalSizeSlowestSeconds").value(1151));
    }

    @Test
    void polygonAndMissingFinalRadius() throws Exception {
        String square = "{\"type\":\"POLYGON\",\"points\":[{\"lat\":52.09,\"lng\":5.12},{\"lat\":52.09,\"lng\":5.13},"
                + "{\"lat\":52.1,\"lng\":5.13},{\"lat\":52.1,\"lng\":5.12}]}";
        preview("{\"boundary\":" + square + ",\"phases\":4}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paces[3].pace").value("TEST"));
    }

    @Test
    void badInputIsA400WithAMessage() throws Exception {
        preview("{\"boundary\":{\"type\":\"CIRCLE\",\"center\":{\"lat\":52.09,\"lng\":5.12},\"radiusMeters\":10},\"phases\":4}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Radius must be between 50 and 5000 metres."));
        preview("{\"boundary\":" + CIRCLE_500 + ",\"phases\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The storm must shrink from 1 to 8 times"));
        preview("{\"boundary\":" + CIRCLE_500 + ",\"phases\":9}")
                .andExpect(status().isBadRequest());
        preview("{\"boundary\":" + CIRCLE_500 + "}")
                .andExpect(status().isBadRequest());
        preview("{\"phases\":4}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Draw a play area first."));
    }
}
