
package com.gobito.config;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.gobito.auth.filter.JwtAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)
                )
            )

            .authorizeHttpRequests(auth -> auth
            	    .requestMatchers("/api/auth/**", "/api/health").permitAll()

            	    .requestMatchers(HttpMethod.POST, "/api/stores")
            	        .hasRole("STORE_OWNER")

            	    .requestMatchers(HttpMethod.POST, "/api/stores/*/products")
            	        .hasRole("STORE_OWNER")
            	        
            	        .requestMatchers(
            	        	    HttpMethod.POST,
            	        	    "/api/stores/*/products/*/inventory"
            	        	).hasRole("STORE_OWNER")
            	        
            	        .requestMatchers(HttpMethod.GET, "/api/catalogue").permitAll()
            	        .requestMatchers(HttpMethod.POST, "/api/orders").hasRole("CUSTOMER")
            	        .requestMatchers(
            	        	    HttpMethod.GET,
            	        	    "/api/orders/store/*/incoming"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/store/*/*/accept"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/store/*/*/reject"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/store/*/*/schedule"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/store/*/*/start-fulfillment"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/store/*/*/complete"
            	        	).hasRole("STORE_OWNER")
            	        .requestMatchers(
            	        	    HttpMethod.PATCH,
            	        	    "/api/orders/*/cancel"
            	        	).hasRole("CUSTOMER")

            	    .anyRequest().authenticated()
            	)

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
