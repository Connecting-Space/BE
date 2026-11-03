package CS.back.domain.auth.dto;

public record CsrfTokenResponse(String headerName, String token) {
}
