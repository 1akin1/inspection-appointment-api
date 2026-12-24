package com.example.inspection.measurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.inspection.common.BusinessRuleException;
import com.sun.net.httpserver.HttpServer;

/** The real HTTP clients against a local stub server: JSON mapping, upload format, errors, timeout. */
class HttpDevicesTest {

    private HttpServer server;
    private DeviceProperties properties;
    private volatile String lastBody;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        String url = "http://localhost:" + server.getAddress().getPort();
        properties = new DeviceProperties(url, url, Duration.ofSeconds(2), Duration.ofMillis(500));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void answer(String path, int status, String contentType, byte[] body) {
        server.createContext(path, exchange -> {
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }

    private void answerJson(String path, int status, String json) {
        answer(path, status, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void readsABrakeResult() {
        answerJson("/scenarios/1/run", 200, """
                {"scenario":"imbalance","verdict":"FAIL","leftForceN":3022.1,"rightForceN":1814.8,
                 "imbalancePct":40.0,"flags":["IMBALANCE"],"somethingNew":1,
                 "curve":{"stepMs":50,"leftN":[0,3022.1],"rightN":[0,1814.8]}}""");

        BrakeBench.Reading reading = new HttpBrakeBench(properties).run(1);

        assertThat(reading.verdict()).isEqualTo(BrakeVerdict.FAIL);
        assertThat(reading.rightForceN()).isEqualTo(1814.8);
        assertThat(reading.flags()).containsExactly("IMBALANCE");
        assertThat(reading.curve().leftN()).containsExactly(0, 3022.1);
    }

    @Test
    void unknownScenarioIsTheCallersMistake() {
        answerJson("/scenarios/99/run", 404, "{}");
        assertThatThrownBy(() -> new HttpBrakeBench(properties).run(99)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void brokenOrMissingBenchIsUnavailable() {
        answerJson("/scenarios/1/run", 502, "{}");
        answerJson("/scenarios/2/run", 200, "{}");
        HttpBrakeBench bench = new HttpBrakeBench(properties);
        assertThatThrownBy(() -> bench.run(1)).isInstanceOf(DeviceUnavailableException.class);
        assertThatThrownBy(() -> bench.run(2)).isInstanceOf(DeviceUnavailableException.class);

        server.stop(0);
        assertThatThrownBy(() -> bench.run(1)).isInstanceOf(DeviceUnavailableException.class);
    }

    @Test
    void hangingBenchTimesOut() {
        server.createContext("/scenarios/1/run", exchange -> {
            // never answers
        });
        assertThatThrownBy(() -> new HttpBrakeBench(properties).run(1))
                .isInstanceOf(DeviceUnavailableException.class);
    }

    @Test
    void uploadsThePhotoAsAFormFile() {
        answerJson("/detect", 200, """
                {"image":{"width":1},"detections":[{"label":"dent","confidence":0.7,"box":[1,2,3,4]}]}""");
        answer("/detect/image", 200, "image/jpeg", new byte[] {9, 8});

        DamageDetector.Analysis analysis = new HttpDamageDetector(properties).analyse("PHOTO".getBytes());

        assertThat(analysis.findings()).containsExactly(new DamageFinding("dent", 0.7));
        assertThat(analysis.annotatedJpeg()).containsExactly(9, 8);
        assertThat(lastBody).contains("name=\"file\"").contains("filename=\"photo\"").contains("PHOTO");
    }

    @Test
    void unreadablePhotoAndMissingModelAreDifferentErrors() {
        answerJson("/detect", 415, "{}");
        assertThatThrownBy(() -> new HttpDamageDetector(properties).analyse(new byte[1]))
                .isInstanceOf(BusinessRuleException.class);

        server.removeContext("/detect");
        answerJson("/detect", 503, "{}");
        assertThatThrownBy(() -> new HttpDamageDetector(properties).analyse(new byte[1]))
                .isInstanceOf(DeviceUnavailableException.class);
    }
}
