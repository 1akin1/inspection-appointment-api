package com.example.inspection.measurement;

import java.util.List;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.inspection.common.BusinessRuleException;

/** Client of the vehicle-damage-detection service (YOLO behind FastAPI). */
@Component
public class HttpDamageDetector implements DamageDetector {

    private final RestClient client;

    public HttpDamageDetector(DeviceProperties properties) {
        this.client = properties.clientFor(properties.damageDetectorUrl());
    }

    /** Two calls, so the model runs twice: the service has no endpoint that returns JSON and image. */
    @Override
    public Analysis analyse(byte[] photo) {
        try {
            DetectResponse response = upload("/detect", photo, DetectResponse.class);
            byte[] annotated = upload("/detect/image", photo, byte[].class);
            if (response == null || response.detections() == null || annotated == null) {
                throw new DeviceUnavailableException("The damage detector sent an incomplete answer", null);
            }
            return new Analysis(response.detections(), annotated);
        } catch (RestClientResponseException e) {
            // 4xx: the detector is fine, the photo is not (unreadable, wrong format, too large).
            if (e.getStatusCode().is4xxClientError()) {
                throw new BusinessRuleException("The photo was rejected: use a readable JPEG, PNG or WEBP up to 10 MB");
            }
            throw new DeviceUnavailableException("The damage detector is not available", e);
        } catch (RestClientException e) {
            throw new DeviceUnavailableException("The damage detector is not available", e);
        }
    }

    private <T> T upload(String path, byte[] photo, Class<T> responseType) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(photo) {
            @Override
            public String getFilename() {
                return "photo"; // a part without a file name is not treated as a file upload
            }
        });
        return client.post().uri(path).contentType(MediaType.MULTIPART_FORM_DATA).body(form)
                .retrieve().body(responseType);
    }

    private record DetectResponse(List<DamageFinding> detections) {
    }
}
