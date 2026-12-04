package ca.bc.gov.mal.cirras.claims.spring;

import jakarta.servlet.http.HttpServletRequest;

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
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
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

	// TODO: This seems to validate the following claims: iss, cnf, exp, nbf. Need to add (at least) aud.
	@Bean
	public JwtDecoder jwtDecoder() {
	    return JwtDecoders.fromIssuerLocation(keycloakIssuerUrl);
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
		  
		  http.csrf(csrf -> csrf.disable())   // TODO: Why is this disabled? Should we re-enable it?
		  .cors(cors -> cors.disable())     // TODO: Why is this disabled? Should we re-enable it?
	      .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(jwtDecoder())))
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
