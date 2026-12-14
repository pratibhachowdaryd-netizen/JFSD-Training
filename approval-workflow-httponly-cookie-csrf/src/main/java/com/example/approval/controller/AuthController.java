package com.example.approval.controller;

import com.example.approval.dto.auth.LoginRequestDto;
import com.example.approval.dto.auth.LoginResponseDto;
import com.example.approval.dto.auth.RegisterRequestDto;
import com.example.approval.dto.common.ApiErrorResponse;
import com.example.approval.dto.common.ApiResponse;
import com.example.approval.dto.user.UserResponseDto;
import com.example.approval.mapper.DtoMapper;
import com.example.approval.model.User;
import com.example.approval.security.JwtAuthenticationFilter;
import com.example.approval.security.JwtService;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "CSRF token issuance, user registration, login, and logout")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final boolean secureCookie;

    public AuthController(AuthService authService, JwtService jwtService,
                          @Value("${app.cookie.secure:false}") boolean secureCookie) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.secureCookie = secureCookie;
    }

    /**
     * Step 1 for any client: call this once. It sets the readable XSRF-TOKEN cookie and also
     * returns the same value, which must be sent as X-XSRF-TOKEN on POST/PUT/PATCH/DELETE.
     */
    @GetMapping("/csrf")
    @Operation(summary = "Issue CSRF token",
            description = "Sets the readable XSRF-TOKEN cookie and returns the header name and token value.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "CSRF token issued", useReturnTypeSchema = true)
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of(
                "headerName", token.getHeaderName(),
                "token", token.getToken());
    }

    @PostMapping("/register")
    @SecurityRequirement(name = "csrfToken")
    @Operation(summary = "Register a new user",
            description = "Creates an active USER account with BCrypt-hashed password. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "User registered", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation failed or email already registered",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Missing or invalid X-XSRF-TOKEN header",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ApiResponse<UserResponseDto>> register(@Valid @RequestBody RegisterRequestDto dto) {
        User user = authService.register(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful", DtoMapper.user(user)));
    }

    /** Puts the JWT in an HttpOnly cookie. The JSON body contains only the safe user profile. */
    @PostMapping("/login")
    @SecurityRequirement(name = "csrfToken")
    @Operation(summary = "Log in with email and password",
            description = "Authenticates user credentials, sets the HttpOnly accessToken cookie, and returns the user profile without exposing the JWT in the JSON body. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Login successful; accessToken cookie set", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Invalid credentials or inactive account",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Missing or invalid X-XSRF-TOKEN header",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ApiResponse<LoginResponseDto>> login(@Valid @RequestBody LoginRequestDto dto) {
        UserPrincipal principal = authService.login(dto);
        String token = jwtService.generateToken(principal);

        ResponseCookie cookie = accessTokenCookie(token, Duration.ofMillis(jwtService.getExpirationMs()));
        LoginResponseDto body = new LoginResponseDto(DtoMapper.user(principal.getUser()));

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Login successful", body));
    }

    /** Clears the cookie by sending the same cookie with Max-Age=0. */
    @PostMapping("/logout")
    @SecurityRequirement(name = "csrfToken")
    @Operation(summary = "Log out current user",
            description = "Clears the HttpOnly accessToken cookie (Max-Age=0). Requires valid session cookie and X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Access cookie cleared", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Missing or invalid X-XSRF-TOKEN header",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ApiResponse<String>> logout() {
        ResponseCookie cookie = accessTokenCookie("", Duration.ZERO);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Logged out", "Access cookie cleared"));
    }

    private ResponseCookie accessTokenCookie(String value, Duration maxAge) {
        return ResponseCookie.from(JwtAuthenticationFilter.ACCESS_TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
