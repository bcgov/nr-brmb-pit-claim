package ca.bc.gov.mal.cirras.claims.spring;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactoryBean;
import org.springframework.aop.target.HotSwappableTargetSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ca.bc.gov.mal.cirras.underwriting.clients.CirrasUnderwritingService;


@Configuration
public class CirrasUnderwritingServiceSpringConfig  {

	private static final Logger logger = LoggerFactory.getLogger(CirrasUnderwritingServiceSpringConfig.class);
	
	public CirrasUnderwritingServiceSpringConfig() {
		logger.info("<CirrasUnderwritingServiceSpringConfig");
		
		logger.info(">CirrasUnderwritingServiceSpringConfig");
	}

	@Value("${KEYCLOAK_CLIENT_ID}")
	private String keyCloakClientId;

	@Value("${KEYCLOAK_CLIENT_SECRET}")
	private String keyCloakClientSecret;

	@Value("${KEYCLOAK_TOKEN_URL}")
	private String keyCloakTokenUrl;
	
	@Value("${CIRRAS_UNDERWRITING_API_URL}")
	private String cirrasUnderwritingServiceTopLevelRestURL;
		
	
	@Bean
	public CirrasUnderwritingService cirrasUnderwritingServiceImpl() {

		logger.debug("Creating service with token url: " + keyCloakTokenUrl);
		logger.debug("Creating service with client id: " + keyCloakClientId);
		
		if ( keyCloakClientSecret != null && keyCloakClientSecret.trim().length() > 0 ) {
			logger.debug("Creating service with client secret: *******");
		} else {
			logger.debug("Creating service with no client secret");
		}
		
		CirrasUnderwritingService serviceImpl = new CirrasUnderwritingService(keyCloakClientId, keyCloakClientSecret, keyCloakTokenUrl, null);
		
		serviceImpl.setTopLevelRestURL(cirrasUnderwritingServiceTopLevelRestURL);

		return serviceImpl;
	}
	

	
	@Bean
	public HotSwappableTargetSource swappableCirrasUnderwritingService() {
		HotSwappableTargetSource result = new HotSwappableTargetSource(cirrasUnderwritingServiceImpl());
		
		return result;
	}

	
	@Bean
	public ProxyFactoryBean cirrasUnderwritingService() {
		ProxyFactoryBean result = new ProxyFactoryBean();
		
		result.setTargetSource(swappableCirrasUnderwritingService());
		
		return result;
	}
}
