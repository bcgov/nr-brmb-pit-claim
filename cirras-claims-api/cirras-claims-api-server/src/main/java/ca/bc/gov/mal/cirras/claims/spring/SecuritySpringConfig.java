package ca.bc.gov.mal.cirras.claims.spring;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.builders.WebSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import ca.bc.gov.mal.pit.common.webade.oauth2.authentication.WebadeOauth2AuthenticationProvider;
import ca.bc.gov.mal.pit.common.webade.oauth2.token.client.TokenService;

@Configuration
@EnableWebSecurity(debug = false)
@Import({
	TokenServiceSpringConfig.class   // TODO: Remove.
})
public class SecuritySpringConfig  {

	private static final Logger logger = LoggerFactory.getLogger(SecuritySpringConfig.class);
	
//	private static final String DefaultScopes = "CIRRAS_CLAIMS.*";

	// TODO: Might not need the TokenService anymore.
	// Beans provided by TokenServiceSpringConfig
	// This allows Spring to use the proxied service
//	@Autowired 
//	@Qualifier("tokenService")
//	TokenService tokenService;

	
	@Value("${KEYCLOAK_ISSUER_URL}")
	private String keycloakIssuerUrl;

	@Value("${KEYCLOAK_AUDIENCE_LIST}")
	private String keycloakAudList;	
	
	public SecuritySpringConfig() {
		logger.info("<SecuritySpringConfig");

		logger.info(">SecuritySpringConfig");
	}

	// TODO: Remove.
//    @Bean
//    public AuthenticationProvider authenticationProvider() {
//  	WebadeOauth2AuthenticationProvider result;
//    	
//    	result = new WebadeOauth2AuthenticationProvider(tokenService, DefaultScopes);
//    	
//    	return result;
//    }

    // TODO: Possibly remove. Seems to just be specifying basic auth, except with a custom realm name. Does that matter?
//	@Bean
//	AuthenticationEntryPoint authenticationEntryPoint() {
//		BasicAuthenticationEntryPoint result;
		
//		result = new BasicAuthenticationEntryPoint();
//		result.setRealmName("cirras-claims-api");
		
//		return result;
//	}


	// TODO: Remove. This is used to specify WebADE as the auth provider.
//	@Bean
//	public AuthenticationManagerResolver<HttpServletRequest> authenticationManagerResolver() {
//		AuthenticationManagerResolver<HttpServletRequest> result;
//		
//		result = new AuthenticationManagerResolver<HttpServletRequest>() {
//
//			@Override
//			public AuthenticationManager resolve(HttpServletRequest httpServletRequest) {
//
//				return new AuthenticationManager() {
//
//					@Override
//					public Authentication authenticate(Authentication authentication) throws AuthenticationException {
//						
//						return authenticationProvider().authenticate(authentication);
//					}};
//			}};
//		
//		return result;
//	}

	@Bean
	public JwtDecoder jwtDecoder() {

		// Check properties.
		if (keycloakIssuerUrl == null || keycloakIssuerUrl.trim().length() == 0) {
			throw new IllegalArgumentException("KEYCLOAK_ISSUER_URL is not set");
		}

		if (keycloakAudList == null || keycloakAudList.trim().length() == 0) {
			throw new IllegalArgumentException("KEYCLOAK_AUDIENCE_LIST is not set");
		}

		// Multiple integrations as CSV.
		final List<String> allowedAudList = Arrays.asList(keycloakAudList.split(","));

		// Uses issuer URL to get OpenID Provider Configuration endpoint which lists KeyCloak's endpoints. 
		// This includes the JKWS endpoint, which returns the public keys which are used to validate 
		// JWT token signature to confirm it was issued by KeyCloak.
		NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withIssuerLocation(keycloakIssuerUrl).build();
		
		// Default JWT validator checks the following required claims: iss, exp.
		// It also checks the following optional claims: nbf, cnf.
		OAuth2TokenValidator<Jwt> jwtDefaultValidator = JwtValidators.createDefaultWithIssuer(keycloakIssuerUrl);

		// Check the aud claim, to confirm the token was issued for this API.
		OAuth2TokenValidator<Jwt> jwtAudValidator = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, 
				audList -> audList.size() == 1 && allowedAudList.contains(audList.get(0)));
		
		// Check the typ claim.
		// TODO: Not entirely certain this is necessary, so remove it if it causes issues.
		OAuth2TokenValidator<Jwt> jwtTypeValidator = new JwtClaimValidator<Object>("typ", 
				typ -> "Bearer".equals(typ));
		
		List<OAuth2TokenValidator<Jwt>> tokenValidators = new ArrayList<>();
		tokenValidators.add(jwtDefaultValidator);
		tokenValidators.add(jwtAudValidator);
		tokenValidators.add(jwtTypeValidator);
		DelegatingOAuth2TokenValidator<Jwt> validatorList = new DelegatingOAuth2TokenValidator<>(tokenValidators);
		
		jwtDecoder.setJwtValidator(validatorList);
		
		return jwtDecoder;	
	}

	@Bean
	public JwtAuthenticationConverter jwtAuthenticationConverter() {

		// By default, this tries to load GrantedAuthorities from scope or scp claims. However, 
		// KeyCloak uses client_roles, which contains both roles, and scopes.
		// The latter are in the form CIRRAS_CLAIMS.scope_name, whereas the former have no prefix, 
		// like Admin.

		// TODO: Are we ok with dumping everything together in one list? There is no ambiguity between 
		// roles and scopes due to naming conventions, so seems like it should be fine.
		JwtGrantedAuthoritiesConverter jgac = new JwtGrantedAuthoritiesConverter();
		jgac.setAuthoritiesClaimName("client_roles");
		jgac.setAuthorityPrefix("");
		
		JwtAuthenticationConverter jac = new JwtAuthenticationConverter();
		jac.setJwtGrantedAuthoritiesConverter(jgac);
		
		return jac;
	}
	
	// TODO: I'm not sure what this is needed for? The same url patterns are excluded in filterChain()?
	@Bean
	  public WebSecurityCustomizer webSecurityCustomizer() {
		return (web)-> web.ignoring().requestMatchers(
	        new AntPathRequestMatcher("/openapi.*", HttpMethod.OPTIONS.name()),
	        new AntPathRequestMatcher("/openapi.*", HttpMethod.GET.name()),
	        new AntPathRequestMatcher("/checkHealth", HttpMethod.OPTIONS.name()),
	        new AntPathRequestMatcher("/checkHealth", HttpMethod.GET.name()),

	        // TODO: Possibly remove.
	        new AntPathRequestMatcher("/checkToken", HttpMethod.OPTIONS.name()),
	        new AntPathRequestMatcher("/checkToken", HttpMethod.GET.name())
	        );		
	  }
	
	  @Bean
	  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		  logger.debug("<filterChain");

		  logger.debug("Issuer: " + keycloakIssuerUrl);
		  logger.debug("Aud List: " + keycloakAudList);
		  
		  http.csrf(csrf -> csrf.disable())   // TODO: Why is this disabled? Should we re-enable it?
		  .cors(cors -> cors.disable())     // TODO: Why is this disabled? Should we re-enable it?
	      .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt
	    		  .decoder(jwtDecoder())
	    		  .jwtAuthenticationConverter(jwtAuthenticationConverter())))
//	      .httpBasic(Customizer.withDefaults())  // TODO: Is this needed? The realm name can be specified here if needed.
	      .authorizeHttpRequests(authorize -> authorize
	              .requestMatchers(HttpMethod.OPTIONS, "/openapi.*", "/checkHealth").permitAll()
	              .requestMatchers(HttpMethod.GET, "/openapi.*", "/checkHealth").permitAll()
//	              .requestMatchers(HttpMethod.GET, "/checkToken").permitAll()   // TODO: Remove?
	              .requestMatchers("/**").authenticated()  // TODO: Temporary until roles are implemented.
//	              .requestMatchers("/**").hasAuthority("CIRRAS_CLAIMS.GET_TOP_LEVEL")   // TODO: Add back once roles are implemented.
	              .anyRequest().denyAll());
//	      ).exceptionHandling(exception -> exception.authenticationEntryPoint(authenticationEntryPoint()) );	// TODO: Might not need this anymore.

		  logger.debug(">filterChain");
		  
		  return http.build();

	  }	

}
