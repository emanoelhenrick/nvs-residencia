package com.nvs.ams.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	@Autowired
	private SecurityFilter securityFilter;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) {
		return httpSecurity
		.cors(Customizer.withDefaults())
		.csrf(AbstractHttpConfigurer::disable)
		.formLogin(AbstractHttpConfigurer::disable)
		.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
		.authorizeHttpRequests(auth -> auth
//		.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
		.requestMatchers(HttpMethod.GET, "/health").permitAll()
		.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
		.requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
		.requestMatchers(HttpMethod.POST, "/api/v1/auth/forgot-password").permitAll()
		.requestMatchers(HttpMethod.POST, "/api/v1/auth/reset-password").permitAll()
		.requestMatchers(HttpMethod.GET, "/api/v1/units").permitAll()
		.anyRequest().authenticated()
		)
		.exceptionHandling(ex -> ex
		.authenticationEntryPoint((request, response, authException) ->
		JsonErrors.write(response, 401, "Autenticação necessária."))
		.accessDeniedHandler((request, response, accessDeniedException) ->
		JsonErrors.write(response, 403, "Seu perfil não permite esta ação.")))
		.addFilterBefore(securityFilter, UsernamePasswordAuthenticationFilter.class)
		.build();
	}

	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) {
		return authConfig.getAuthenticationManager();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}