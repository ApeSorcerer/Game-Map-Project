package com.softwareProject.game_map.adapters.http;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// The play-area endpoints over HTTP, without a Spring context or a database.
class PlayAreaControllerTest {
    static final double LAT0 = 53.2745;
    static final double LNG0 = -9.049;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PlayAreaController())
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // "{lat, lng}" x metres east and y metres north of the test origin, `turns` world copies over
    static String point(double x, double y, int turns) {
        double lat = LAT0 + y / 111320;
        double lng = LNG0 + x / (111320 * Math.cos(Math.toRadians(LAT0))) + 360 * turns;
        return String.format(Locale.ROOT, "{\"lat\":%.9f,\"lng\":%.9f}", lat, lng);
    }

    static String stroke(List<String> points) {
        return "{\"points\":[" + String.join(",", points) + "]}";
    }

    // a round loop of `radius` metres, one point every few metres, a little past its start
    static List<String> loop(double radius, int turns) {
        List<String> points = new ArrayList<>();
        for (double t = 0; t < 2 * Math.PI + 0.3; t += 0.04) points.add(point(radius * Math.cos(t), radius * Math.sin(t), turns));
        return points;
    }

    @Test
    void checkPassesTheValidatorsVerdictThrough() throws Exception {
        String circle = "{\"type\":\"CIRCLE\",\"center\":" + point(0, 0, 0) + ",\"radiusMeters\":%s}";
        postJson("/play-area/check", circle.formatted("300"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"problem\":null}"));
        postJson("/play-area/check", circle.formatted("10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problem").value("Radius must be between 50 and 5000 metres."));
        // a bow tie: its edges cross
        String bowTie = "{\"type\":\"POLYGON\",\"points\":[" + point(0, 0, 0) + "," + point(200, 200, 0) + ","
                + point(200, 0, 0) + "," + point(0, 200, 0) + "]}";
        postJson("/play-area/check", bowTie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problem").value("The edges of the play area cross eachother."));
    }

    @Test
    void checkRejectsWhatIsNotAPlayArea() throws Exception {
        postJson("/play-area/check", "{\"type\":\"CIRCLE\",").andExpect(status().isBadRequest());
        postJson("/play-area/check", "{\"type\":\"HEXAGON\",\"points\":[]}").andExpect(status().isBadRequest());
        postJson("/play-area/check", "").andExpect(status().isBadRequest());
    }

    @Test
    void aDrawnLoopBecomesAValidPolygon() throws Exception {
        postJson("/play-area/from-stroke", stroke(loop(250, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boundary.type").value("POLYGON"))
                .andExpect(jsonPath("$.boundary.points.length()").value(both(greaterThanOrEqualTo(3)).and(lessThanOrEqualTo(30))))
                .andExpect(jsonPath("$.boundary.points[0].lat").isNumber())
                .andExpect(content().json("{\"problem\":null}"));
    }

    @Test
    void aStrokeOnAWorldCopyKeepsItsLongitudesAndIsJudgedOnTheMainCopy() throws Exception {
        postJson("/play-area/from-stroke", stroke(loop(250, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boundary.points[*].lng", everyItem(greaterThan(300.0))))
                .andExpect(content().json("{\"problem\":null}"));
    }

    @Test
    void aStrokeThatCrossesItselfComesBackWithTheProblem() throws Exception {
        // a figure of eight with one lobe bigger than the other
        List<String> points = new ArrayList<>();
        for (double t = 0; t < 2 * Math.PI; t += 0.03) {
            double scale = Math.sin(t) >= 0 ? 300 : 150;
            points.add(point(scale * Math.sin(t), scale * Math.sin(t) * Math.cos(t), 0));
        }
        postJson("/play-area/from-stroke", stroke(points))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boundary.type").value("POLYGON"))
                .andExpect(jsonPath("$.problem").value("The edges of the play area cross eachother."));
    }

    @Test
    void aTapIsNoShape() throws Exception {
        postJson("/play-area/from-stroke", stroke(List.of(point(0, 0, 0), point(3, 2, 0), point(5, 1, 0))))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"boundary\":null,\"problem\":\"Draw a loop all the way around the play area.\"}"));
    }

    @Test
    void fromStrokeRejectsBadInput() throws Exception {
        postJson("/play-area/from-stroke", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isString());
        List<String> tooMany = new ArrayList<>();
        for (int i = 0; i < 5001; i++) tooMany.add(point(i * 0.01, 0, 0));
        postJson("/play-area/from-stroke", stroke(tooMany))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("5000")));
        List<String> offTheMap = new ArrayList<>(loop(250, 0));
        offTheMap.set(5, "{\"lat\":91,\"lng\":0}");
        postJson("/play-area/from-stroke", stroke(offTheMap))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Point 5")));
        postJson("/play-area/from-stroke", stroke(List.of(point(0, 0, 0), "{\"lat\":53.2}", point(100, 100, 0))))
                .andExpect(status().isBadRequest());
        postJson("/play-area/from-stroke", stroke(List.of(point(0, 0, 0), "null", point(100, 100, 0))))
                .andExpect(status().isBadRequest());
        postJson("/play-area/from-stroke", "{\"points\":[").andExpect(status().isBadRequest());
    }
}
