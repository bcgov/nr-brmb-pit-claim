package ca.bc.gov.mal.cirras.claims.test.spring;


import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;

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
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import ca.bc.gov.mal.pit.common.model.PitUser;
import ca.bc.gov.mal.cirras.claims.controllers.scopes.Scopes;


@Configuration
@Profile("ClaimsUnitTest")
@EnableWebSecurity(debug = false)
public class TestSecuritySpringConfig {

	private static final Logger logger = LoggerFactory.getLogger(TestSecuritySpringConfig.class);
	
	public TestSecuritySpringConfig() {
		logger.info("<TestSecuritySpringConfig");
		
		logger.info(">TestSecuritySpringConfig");
	}


	// Use this bean to tell testJwtDecoder() what values to put in the fake Jwt that it returns.
	// This can be called multiple times in order to simulate multiple users. It's a Singleton, so there will only ever be one instance.
	@Bean
	public PitAuthenticationStub testPitAuthenticationStub() {
		return new PitAuthenticationStub();
	}

	// Creates a fake Jwt using values from testPitAuthenticationStub(). The end result is that the endpoints will get a PitUser instance 
	// that corresponds to these inputs.
	@Bean
	public JwtDecoder testJwtDecoder() {

		return new JwtDecoder() {
			@Override
			public Jwt decode(String token) throws JwtException {

				logger.debug("Received JWT: " + token);

				PitAuthenticationStub pas = testPitAuthenticationStub();
				if ( pas.getAccessToken().equals(token) ) {
					
					Jwt stubJwt = null;

					if ( pas.getUserTypeCode().equals("GOV") ) {
						stubJwt = Jwt.withTokenValue(token)
							         .audience(Arrays.asList(pas.getAudience()))
							         .expiresAt(Instant.now().plusMillis(5 * 60 * 1000)) // 5 mins
							         .issuedAt(Instant.now().minusMillis(5 * 1000)) // 5 secs
							         .issuer(pas.getIssuer())
							         .subject(pas.getUserGuid())
							         .header("typ", "JWT")
							         .claim("idir_username", pas.getUserId())
							         .claim("idir_user_guid", pas.getUserGuid())
							         .claim("given_name", pas.getGivenName())
							         .claim("family_name", pas.getFamilyName())
							         .claim("client_roles", pas.getAuthorities())
							         .claim("typ", "Bearer")
							         .build();
					} else if ( pas.getUserTypeCode().equals("SCL") ) { 

						stubJwt = Jwt.withTokenValue(token)
							         .audience(Arrays.asList(pas.getAudience()))
							         .expiresAt(Instant.now().plusMillis(5 * 60 * 1000)) // 5 mins
							         .issuedAt(Instant.now().minusMillis(5 * 1000)) // 5 secs
							         .issuer(pas.getIssuer())
							         .subject(pas.getUserId())
							         .header("typ", "JWT")
							         .claim("preferred_username", pas.getUserId())
							         .claim("client_roles", pas.getAuthorities())
							         .claim("typ", "Bearer")
							         .build();
					} else {
						throw new BadJwtException("Unexpected user type");
					}
					
					return stubJwt;
				} else {
					throw new BadJwtException("Provided Access Token does not match stub");
				}

			}
		};
	}

	@Bean
	public JwtAuthenticationConverter testJwtAuthenticationConverter() {

		// By default, this tries to load GrantedAuthorities from scope or scp claims. However, 
		// KeyCloak uses client_roles, which contains both roles, and scopes.
		// The latter are in the form CIRRAS_CLAIMS.scope_name, whereas the former have no prefix, 
		// like Admin.
		JwtGrantedAuthoritiesConverter jgac = new JwtGrantedAuthoritiesConverter();
		jgac.setAuthoritiesClaimName("client_roles");
		jgac.setAuthorityPrefix("");
		
		JwtAuthenticationConverter jac = new JwtAuthenticationConverter();
		jac.setJwtGrantedAuthoritiesConverter(jgac);
		
		return jac;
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
	    		  .decoder(testJwtDecoder())
	    		  .jwtAuthenticationConverter(testJwtAuthenticationConverter())))
	      .authorizeHttpRequests(authorize -> authorize
	              .requestMatchers(HttpMethod.OPTIONS, "/openapi.*", "/checkHealth").permitAll()
	              .requestMatchers(HttpMethod.GET, "/openapi.*", "/checkHealth").permitAll()
	              .requestMatchers("/**").hasAuthority("CIRRAS_CLAIMS.GET_TOP_LEVEL")
	              .anyRequest().denyAll());

		  logger.debug(">testFilterChain");
		  
		  return http.build();
	  }
	  
	  public static class PitAuthenticationStub {
			private String accessToken = null;

			private String audience = null;
			private String issuer = null;
			
			private String userId = null;
			private String userTypeCode = null;
			private String userGuid = null;
			private String givenName = null;
			private String familyName = null;
			private ArrayList<String> authorities = null;

			public String getAccessToken() {
				return accessToken;
			}	
			public void setAccessToken(String accessToken) {
				this.accessToken = accessToken;
			}

			public String getAudience() {
				return audience;
			}	
			public void setAudience(String audience) {
				this.audience = audience;
			}

			public String getIssuer() {
				return issuer;
			}	
			public void setIssuer(String issuer) {
				this.issuer = issuer;
			}
			
			public String getUserId() {
				return userId;
			}
			public void setUserId(String userId) {
				this.userId = userId;
			}

			public String getUserTypeCode() {
				return userTypeCode;
			}
			public void setUserTypeCode(String userTypeCode) {
				this.userTypeCode = userTypeCode;
			}

			public String getUserGuid() {
				return userGuid;
			}
			public void setUserGuid(String userGuid) {
				this.userGuid = userGuid;
			}

			public String getGivenName() {
				return givenName;
			}
			public void setGivenName(String givenName) {
				this.givenName = givenName;
			}

			public String getFamilyName() {
				return familyName;
			}
			public void setFamilyName(String familyName) {
				this.familyName = familyName;
			}

			public ArrayList<String> getAuthorities() {
				return authorities;
			}
			public void setAuthorities(ArrayList<String> authorities) {
				this.authorities = authorities;
			}
	  
	  }
}
