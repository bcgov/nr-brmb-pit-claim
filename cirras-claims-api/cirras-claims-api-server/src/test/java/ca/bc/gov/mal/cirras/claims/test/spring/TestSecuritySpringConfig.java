package ca.bc.gov.mal.cirras.claims.test.spring;


import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import ca.bc.gov.mal.cirras.claims.data.assemblers.ClaimCalculationRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.assemblers.ClaimCalculationSimpleRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.assemblers.ClaimRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.assemblers.OutboxFactory;
import ca.bc.gov.mal.pit.common.model.PitUser;
import ca.bc.gov.mal.cirras.claims.controllers.scopes.Scopes;
import ca.bc.gov.mal.cirras.claims.data.assemblers.CirrasDataSyncRsrcFactory;


@Configuration
@Profile("unitTest")
@EnableWebSecurity(debug = false)
public class TestSecuritySpringConfig {

	private static final Logger logger = LoggerFactory.getLogger(TestSecuritySpringConfig.class);

	// TODO: Configure externally.
	private String stubAccessToken = "THISISAFAKETOKEN";
	
	public TestSecuritySpringConfig() {
		logger.info("<TestSecuritySpringConfig");
		
		logger.info(">TestSecuritySpringConfig");
	}

	public String getStubAccessToken() {
		return stubAccessToken;
	}
	
	public void setStubAccessToken(String stubAccessToken) {
		this.stubAccessToken = stubAccessToken;
	}

	@Bean
	public PitUser stubPitUser() {
		// TODO: Configure externally.
		Set<String> authorities = new HashSet<String>();
		authorities.add(Scopes.CREATE_CALCULATION);
		authorities.add(Scopes.CREATE_SYNC_CLAIM);
		authorities.add(Scopes.DELETE_CLAIM);
		authorities.add(Scopes.DELETE_SYNC_CLAIM);
		authorities.add(Scopes.GET_CALCULATION);
		authorities.add(Scopes.GET_CODE_TABLES);
		authorities.add(Scopes.GET_SYNC_CLAIM);
		authorities.add(Scopes.GET_TOP_LEVEL);
		authorities.add(Scopes.PRINT_CALCULATION);
		authorities.add(Scopes.REFRESH_DATA);
		authorities.add(Scopes.SEARCH_CALCULATIONS);
		authorities.add(Scopes.SEARCH_CLAIMS);
		authorities.add(Scopes.UPDATE_CALCULATION);
		authorities.add(Scopes.UPDATE_SYNC_CLAIM);
		
		return new PitUser(null, null, "JSMITH", "GOV", "JOHNSMITH00000000000000000000000", "John", "Smith", null, null, null, null, null, null, authorities);
	}
	
	@Bean
	public JwtDecoder testJwtDecoder() {

		return new JwtDecoder() {
			@Override
			public Jwt decode(String token) throws JwtException {

				logger.debug("Received JWT: " + token);
				
				if ( getStubAccessToken().equals(token) ) {
					
					Jwt stubJwt = Jwt.withTokenValue(token)
							         .audience(Arrays.asList("local_unit_test"))
							         .expiresAt(Instant.now().plusMillis(5 * 60 * 10000)) // 5 mins
							         .issuedAt(Instant.now().minusMillis(5 * 1000)) // 5 secs
							         .issuer("http://localhost:8889/cirras-claims-api/v1/")
							         .jti("12345")
							         .subject(null) // TODO
							         .header("TODO", null)
							         .claim("TODO", null)
							         .build();
					
					return stubJwt;
				} else {
					throw new BadJwtException("Provided Access Token does not match stub");
				}
			}
		};
	}

	@Bean
	  public WebSecurityCustomizer testWebSecurityCustomizer() {
		return (web)-> web.ignoring().requestMatchers(
	        new AntPathRequestMatcher("/openapi.*", HttpMethod.OPTIONS.name()),
	        new AntPathRequestMatcher("/openapi.*", HttpMethod.GET.name()),
	        new AntPathRequestMatcher("/checkHealth", HttpMethod.OPTIONS.name()),
	        new AntPathRequestMatcher("/checkHealth", HttpMethod.GET.name())
	        );		
	  }
	
	  @Bean
	  public SecurityFilterChain testFilterChain(HttpSecurity http) throws Exception {
		  logger.debug("<testFilterChain");
		  
		  http.csrf(csrf -> csrf.disable())
		  .cors(cors -> cors.disable())
	      .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt
	    		  .decoder(testJwtDecoder())))
	      .authorizeHttpRequests(authorize -> authorize
	              .requestMatchers(HttpMethod.OPTIONS, "/openapi.*", "/checkHealth").permitAll()
	              .requestMatchers(HttpMethod.GET, "/openapi.*", "/checkHealth").permitAll()
	              .requestMatchers("/**").hasAuthority("CIRRAS_CLAIMS.GET_TOP_LEVEL")
	              .anyRequest().denyAll());

		  logger.debug(">testFilterChain");
		  
		  return http.build();
	  }
}
