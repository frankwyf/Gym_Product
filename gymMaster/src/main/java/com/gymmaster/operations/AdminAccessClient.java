package com.gymmaster.operations;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Checks an admin session with the admin service. No member token grants operations access. */
@Component
public class AdminAccessClient {
    public record Access(long userId, Set<String> permissions) {}

    private final URI endpoint;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();

    public AdminAccessClient(@Value("${GYM_OPERATIONS_ADMIN_ACCESS_URL:}") String url, ObjectMapper json) {
        this.json = json;
        if (url.isBlank()) {
            endpoint = null;
            return;
        }
        URI candidate = URI.create(url);
        boolean local = "localhost".equalsIgnoreCase(candidate.getHost()) || "127.0.0.1".equals(candidate.getHost())
                || "[::1]".equals(candidate.getHost()) || "::1".equals(candidate.getHost());
        if (candidate.getHost() == null || candidate.getUserInfo() != null || candidate.getQuery() != null
                || candidate.getFragment() != null || !"/gym/operations/access".equals(candidate.getPath())
                || !("https".equalsIgnoreCase(candidate.getScheme()) || (local && "http".equalsIgnoreCase(candidate.getScheme())))) {
            throw new IllegalArgumentException("Invalid operations admin access URL");
        }
        endpoint = candidate;
    }

    public Access verify(String bearer) {
        if (bearer == null || !bearer.startsWith("Bearer ") || bearer.length() > 8192
                || bearer.length() <= 7 || bearer.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (endpoint == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        try {
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5))
                    .header("Authorization", bearer).GET().build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() == 401 || response.statusCode() == 403) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
                }
                if (response.statusCode() != 200) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
                byte[] bytes = body.readNBytes(65537);
                if (bytes.length > 65536) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
                var tree = json.readTree(bytes);
                // The admin application also uses a JSON error envelope on HTTP 200.
                if (tree.path("code").asInt() == 401 || tree.path("code").asInt() == 403) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
                }
                Access access = json.treeToValue(tree, Access.class);
                if (access.userId() <= 0 || access.permissions() == null) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
                }
                Set<String> allowed = access.permissions().stream().filter(p -> p != null && Set.of(
                        "*:*:*", "gym:venue:read:all", "gym:venue:edit:all", "gym:course:read:all",
                        "gym:course:edit:all", "gym:reservation:read:all", "gym:reservation:edit:all").contains(p)).collect(Collectors.toSet());
                return new Access(access.userId(), allowed);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
}
