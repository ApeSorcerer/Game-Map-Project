package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.domain.model.storm.StormPreview;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin
@RequestMapping("/storm")
public class StormController {

    // finalRadiusMeters missing, non-finite or <= 0: the largest allowed
    public record PreviewRequest(BoundaryRequest boundary, Integer phases, Double finalRadiusMeters) {}

    // Lobby estimates for the storm settings; bad input is a 400 {"message": ...} via ApiExceptionHandler.
    @PostMapping("/preview")
    public StormPreview preview(@RequestBody PreviewRequest request) {
        return StormPreview.of(request.boundary() == null ? null : request.boundary().toDomain(),
                request.phases() == null ? 0 : request.phases(),
                request.finalRadiusMeters() == null ? Double.NaN : request.finalRadiusMeters());
    }
}
