package com.example.inspection.measurement;

import java.util.List;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.inspection.common.BusinessRuleException;

/** Talks to the bench gateway, which runs the firmware and turns its serial output into JSON. */
@Component
public class HttpBrakeBench implements BrakeBench {

    private final RestClient client;

    public HttpBrakeBench(DeviceProperties properties) {
        this.client = properties.clientFor(properties.brakeBenchUrl());
    }

    @Override
    public List<Scenario> scenarios() {
        try {
            return requireBody(client.get().uri("/scenarios").retrieve()
                    .body(new ParameterizedTypeReference<List<Scenario>>() {
                    }));
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    @Override
    public Reading run(int scenario) {
        try {
            Reading reading = requireBody(client.post().uri("/scenarios/{id}/run", scenario).retrieve()
                    .body(Reading.class));
            if (reading.verdict() == null || reading.flags() == null) {
                throw new DeviceUnavailableException("The brake bench sent an incomplete result", null);
            }
            BrakeBench.Curve curve = reading.curve();
            if (curve != null && (curve.leftN() == null || curve.rightN() == null || curve.stepMs() <= 0)) {
                throw new DeviceUnavailableException("The brake bench sent an incomplete curve", null);
            }
            return reading;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new BusinessRuleException("The brake bench has no scenario " + scenario);
            }
            throw unavailable(e);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private static <T> T requireBody(T body) {
        if (body == null) {
            throw new DeviceUnavailableException("The brake bench sent an empty answer", null);
        }
        return body;
    }

    private static DeviceUnavailableException unavailable(RestClientException e) {
        return new DeviceUnavailableException("The brake bench is not available", e);
    }
}
