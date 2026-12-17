package ca.bc.gov.mal.cirras.claims.spring;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactoryBean;
import org.springframework.aop.target.HotSwappableTargetSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ca.bc.gov.mal.cirras.policies.api.rest.client.v1.CirrasPolicyService;
import ca.bc.gov.mal.cirras.policies.api.rest.client.v1.impl.CirrasPolicyServiceImpl;


@Configuration
public class CirrasPolicyServiceSpringConfig  {

	private static final Logger logger = LoggerFactory.getLogger(CirrasPolicyServiceSpringConfig.class);
	
	public CirrasPolicyServiceSpringConfig() {
		logger.info("<CirrasPolicyServiceSpringConfig");
		
		logger.info(">CirrasPolicyServiceSpringConfig");
	}

	@Value("${KEYCLOAK_CLIENT_ID}")
	private String keyCloakClientId;

	@Value("${KEYCLOAK_CLIENT_SECRET}")
	private String keyCloakClientSecret;

	@Value("${KEYCLOAK_TOKEN_URL}")
	private String keyCloakTokenUrl;
	
	@Value("${CIRRAS_POLICIES_API_URL}")
	private String cirrasPolicyServiceTopLevelRestURL;
		
	
	@Bean
	public CirrasPolicyService cirrasPolicyServiceImpl() {

		logger.debug("Creating service with token url: " + keyCloakTokenUrl);
		logger.debug("Creating service with client id: " + keyCloakClientId);
		
		if ( keyCloakClientSecret != null && keyCloakClientSecret.trim().length() > 0 ) {
			logger.debug("Creating service with client secret: *******");
		} else {
			logger.debug("Creating service with no client secret");
		}
		
		CirrasPolicyServiceImpl serviceImpl = new CirrasPolicyServiceImpl(keyCloakClientId, keyCloakClientSecret, keyCloakTokenUrl, null);
		
		serviceImpl.setTopLevelRestURL(cirrasPolicyServiceTopLevelRestURL);

		return serviceImpl;
	}
	

	
	@Bean
	public HotSwappableTargetSource swappableCirrasPolicyService() {
		HotSwappableTargetSource result = new HotSwappableTargetSource(cirrasPolicyServiceImpl());
		
		return result;
	}

	
	@Bean
	public ProxyFactoryBean cirrasPolicyService() {
		ProxyFactoryBean result = new ProxyFactoryBean();
		
		result.setTargetSource(swappableCirrasPolicyService());
		
		return result;
	}
}
