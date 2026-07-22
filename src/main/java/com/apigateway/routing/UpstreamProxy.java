package com.apigateway.routing;

import com.apigateway.config.GatewayProperties;
import com.apigateway.exception.UpstreamException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Enumeration;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class UpstreamProxy {

    private static final Set<String> HOP_BY_HOP = Set.of(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailers", "transfer-encoding", "upgrade", "host", "content-length"
    );

    private final RestClient restClient;

    public UpstreamProxy(RestClient.Builder builder, GatewayProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getProxy().getConnectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(properties.getProxy().getReadTimeoutMs()));
        this.restClient = builder.requestFactory(factory).build();
    }

    public ResponseEntity<byte[]> forward(HttpServletRequest request, String upstreamUrl, byte[] body) {
        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        HttpHeaders headers = copyRequestHeaders(request);

        try {
            RestClient.RequestBodySpec spec = restClient.method(method)
                    .uri(upstreamUrl)
                    .headers(h -> h.addAll(headers));

            ResponseEntity<byte[]> response;
            if (body != null && body.length > 0 && supportsBody(method)) {
                response = spec.body(body).retrieve().toEntity(byte[].class);
            } else {
                response = spec.retrieve().toEntity(byte[].class);
            }
            return ResponseEntity.status(response.getStatusCode())
                    .headers(filterResponseHeaders(response.getHeaders()))
                    .body(response.getBody());
        } catch (RestClientResponseException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .headers(filterResponseHeaders(ex.getResponseHeaders() == null ? new HttpHeaders() : ex.getResponseHeaders()))
                    .body(ex.getResponseBodyAsByteArray());
        } catch (Exception ex) {
            throw new UpstreamException("Upstream call failed: " + upstreamUrl, ex);
        }
    }

    private static boolean supportsBody(HttpMethod method) {
        return method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH;
    }

    private static HttpHeaders copyRequestHeaders(HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        Enumeration<String> names = request.getHeaderNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (HOP_BY_HOP.contains(name.toLowerCase())) {
                continue;
            }
            Enumeration<String> values = request.getHeaders(name);
            while (values.hasMoreElements()) {
                headers.add(name, values.nextElement());
            }
        }
        return headers;
    }

    private static HttpHeaders filterResponseHeaders(HttpHeaders source) {
        HttpHeaders headers = new HttpHeaders();
        source.forEach((name, values) -> {
            if (!HOP_BY_HOP.contains(name.toLowerCase())) {
                headers.put(name, values);
            }
        });
        return headers;
    }
}
