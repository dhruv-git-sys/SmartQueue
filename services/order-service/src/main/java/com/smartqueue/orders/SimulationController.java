package com.smartqueue.orders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController @Profile("dev")
public class SimulationController {
    private final SimulationSettings settings;private final String token;
    public SimulationController(SimulationSettings settings,@Value("${SIMULATION_TOKEN:}") String token){this.settings=settings;this.token=token;}
    @PutMapping("/dev/simulation") public SimulationSettings.MapView update(@RequestHeader(value="X-Dev-Token",defaultValue="") String supplied,@RequestBody Map<String,Number> values){
        if(token.isBlank()||!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),supplied.getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"development token required");
        long latency=values.getOrDefault("latencyMs",0).longValue();double failure=values.getOrDefault("failureRate",0).doubleValue();settings.configure(latency,failure);return settings.view();
    }
}
