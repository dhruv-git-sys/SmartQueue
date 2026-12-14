package com.smartqueue.gateway.config;

import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Mono;

@Configuration
public class SecurityConfig {
    @Bean public ReactiveJwtDecoder jwtDecoder(@Value("${smartqueue.security.secret}") String secret,
                                         @Value("${smartqueue.security.issuer}") String issuer,
                                         @Value("${smartqueue.security.audience}") String audience) {
        var decoder = NimbusReactiveJwtDecoder.withSecretKey(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();
        OAuth2TokenValidator<Jwt> base = JwtValidators.createDefaultWithIssuer(issuer);
        decoder.setJwtValidator(jwt -> {
            var result = base.validate(jwt);
            if (result.hasErrors()) return result;
            return jwt.getAudience().contains(audience) ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token", "Invalid audience", null));
        });
        return decoder;
    }
    @Bean Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles"); roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter(); converter.setJwtGrantedAuthoritiesConverter(roles);
        converter.setPrincipalClaimName("sub"); return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${smartqueue.security.dashboard-origin:http://localhost:3001}") String origin) { CorsConfiguration config=new CorsConfiguration(); config.setAllowedOrigins(java.util.List.of(origin)); config.setAllowedMethods(java.util.List.of("GET","POST","PUT","OPTIONS")); config.setAllowedHeaders(java.util.List.of("Authorization","Content-Type","X-Correlation-ID","X-Dev-Token")); config.setExposedHeaders(java.util.List.of("X-Correlation-ID","X-RateLimit-Limit","X-RateLimit-Remaining","X-RouteLimit-Limit","X-RouteLimit-Remaining","Retry-After")); config.setAllowCredentials(false); UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/api/**",config); return source; }
    @Bean SecurityWebFilterChain security(ServerHttpSecurity http, Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthConverter) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> {})
                .authorizeExchange(ex -> ex.pathMatchers("/actuator/health/**", "/actuator/prometheus", "/api/status", "/api/metrics/**", "/api/health/services").permitAll()
                        .pathMatchers("/api/admin/**").hasRole("ADMIN").pathMatchers("/api/**").authenticated().anyExchange().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint((exchange, error) -> { exchange.getResponse().setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED); exchange.getResponse().getHeaders().setContentType(org.springframework.http.MediaType.APPLICATION_JSON); byte[] b="{\"error\":\"unauthorized\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8); return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(b))); }).accessDeniedHandler((exchange,error) -> { exchange.getResponse().setStatusCode(org.springframework.http.HttpStatus.FORBIDDEN); exchange.getResponse().getHeaders().setContentType(org.springframework.http.MediaType.APPLICATION_JSON); byte[] b="{\"error\":\"forbidden\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8); return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(b))); }))
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter)))
                .build();
    }
}





