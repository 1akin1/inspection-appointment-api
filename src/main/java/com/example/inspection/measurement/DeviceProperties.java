package com.example.inspection.measurement;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Where the measuring services are, and how long to wait for an answer. */
@ConfigurationProperties("app.devices")
public record DeviceProperties(String brakeBenchUrl, String damageDetectorUrl, Duration connectTimeout,
        Duration readTimeout) {

    /** Without timeouts, one hanging device would slowly use up every request thread. */
    RestClient clientFor(String baseUrl) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1) // the Python services do not speak HTTP/2
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(readTimeout);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
