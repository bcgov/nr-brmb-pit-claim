package ca.bc.gov.mal.cirras.claims.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Properties;
import java.util.Random;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.target.HotSwappableTargetSource;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import ca.bc.gov.mal.pit.common.model.Message;
import ca.bc.gov.mal.pit.common.utils.ApplicationContextProvider;
import ca.bc.gov.mal.pit.common.webade.oauth2.token.client.Oauth2ClientException;
import ca.bc.gov.mal.pit.common.webade.oauth2.token.client.resource.AccessToken;
import ca.bc.gov.mal.pit.common.webade.oauth2.token.client.stub.TokenServiceStub;
import ca.bc.gov.mal.cirras.claims.clients.CirrasClaimService;
import ca.bc.gov.mal.cirras.claims.clients.ValidationException;
import ca.bc.gov.mal.cirras.claims.controllers.async.AsynchronousProcessesService;
import ca.bc.gov.mal.cirras.claims.jetty.EmbeddedServer;
import ca.bc.gov.mal.cirras.claims.test.spring.TestSecuritySpringConfig.PitAuthenticationStub;

public abstract class EndpointsTest {
	
	private static final Logger logger = LoggerFactory.getLogger(EndpointsTest.class);
	
	protected static boolean skipTests = false;
	
	// Set to true to enable Asynchronous Processes that process outboxes and publish events.
	protected static boolean enableAsyncProcs = false;

	// Set to false to use KeyCloak for authentication. Normally set to true in order to bypass KeyCloak 
	// and use a fake user.
	protected static boolean useAuthenticationStub = true;
	
	protected static final int port = 8889;
	protected static final String contextPath = "/cirras-claims-api/v1";
	protected static final String topLevelRestURL = "http://localhost:" + port + contextPath + "/";

	protected static ApplicationContext testApplicationContext;
	protected static ApplicationContext webApplicationContext;

	// TODO: Remove.
	protected static final String WebadeOauth2ClientGuid = "9374JD83HD94JSLE893H3N58DJE74999";
	protected static final String WebadeOauth2ClientId = "TEST_SERVICE_CLIENT";
	protected static final String WebadeOauth2ClientSecret = "password";

	protected static final String clientAppCode = "CIRRAS_CLAIMS_REST";
	protected static final String issuer = "http://www.webade-oauth2-stub.com/webade-oauth2";

	protected static TokenServiceStub tokenService;
	
	// For testing a manually generated access token.
	protected static String keyCloakAccessToken = null;

	// For testing with a Service Account
	protected static String keyCloakClientId = null;
	protected static String keyCloakClientSecret = null;
	protected static String keyCloakTokenUrl = null;
	
	
	@BeforeClass
	public static void startServer() throws Exception {
		logger.debug("<startServer");
		
		if(skipTests) {
			logger.warn("Skipping tests");
			return;
		}

		System.setProperty("webade-bootstrap-override-directory-location", "src/test/resources");
		System.setProperty("user-info-file-location", "src/test/resources/webade-xml-user-info.xml");

		if ( useAuthenticationStub ) {
			// Enabling this profile disables the normal SecuritySpringConfig and replaces it with 
			// TestSecuritySpringConfig so that unit tests don't try to authentication with KeyCloak.
			System.setProperty("spring.profiles.active", "ClaimsUnitTest");
		}
		
		testApplicationContext = new ClassPathXmlApplicationContext(new String[] { "classpath:/test-spring-config.xml" });
		
		Map<String, DataSource> dataSources = new HashMap<String, DataSource>();
		{
			DataSource dataSource = testApplicationContext.getBean("cirrasClaimsDataSource", DataSource.class);
			dataSources.put("jdbc/cirras_claims_rest", dataSource);
		}
//		{
//			DataSource dataSource = testApplicationContext.getBean("bootstrapDataSource", DataSource.class);
//			dataSources.put("jdbc/webade_bootstrap", dataSource);
//		}

		EmbeddedServer.startIfRequired(port, contextPath, dataSources);

		// Replace the OAUTH2 token client with the stub
		webApplicationContext = ApplicationContextProvider.getApplicationContext();
		Assert.assertNotNull(webApplicationContext);
		
		//TODO: Remove
//		{
//			HotSwappableTargetSource swappableTokenService = webApplicationContext.getBean("swappableTokenService", HotSwappableTargetSource.class);
//			Assert.assertNotNull(swappableTokenService);
	
//			tokenService = new TokenServiceStub(clientAppCode, issuer);
	
//			swappableTokenService.swap(tokenService);
//		}

		Properties appProps = webApplicationContext.getBean("applicationProperties", Properties.class);
		keyCloakAccessToken = appProps.getProperty("KEYCLOAK_TEST_ACCESS_TOKEN");
		keyCloakClientId = appProps.getProperty("KEYCLOAK_CLIENT_ID");
		keyCloakClientSecret = appProps.getProperty("KEYCLOAK_CLIENT_SECRET");
		keyCloakTokenUrl = appProps.getProperty("KEYCLOAK_TOKEN_URL");

		if ( enableAsyncProcs )
		{
			logger.warn("Asynchronous Processes are enabled.");
		} 
		else 
		{
			// Turn Off the AsynchronousProcesses by default.
			AsynchronousProcessesService asynchronousProcessesService = webApplicationContext.getBean("asynchronousProcessesService", AsynchronousProcessesService.class);
			asynchronousProcessesService.stop();

			logger.warn("Asynchronous Processes are disabled.");
		}

		String[] activeProfiles = webApplicationContext.getEnvironment().getActiveProfiles();
		String[] defaultProfiles = webApplicationContext.getEnvironment().getDefaultProfiles();
		
		logger.debug("Active Profiles: ");
		for ( String activeProfileStr : activeProfiles ) {
			logger.debug("|" + activeProfileStr + "|");			
		}
		
		logger.debug("Default Profiles: ");
		for ( String defaultProfileStr : defaultProfiles ) {
			logger.debug("|" + defaultProfileStr + "|");			
		}
		
		logger.debug(">startServer");
	}

	@AfterClass
	public static void stopServer() throws Exception {
		EmbeddedServer.stop();
		logger.debug("stopServer");
	}

	// TODO: Update based on getServiceUsingStub().
	protected CirrasClaimService getService(String[] scopesArray) throws Oauth2ClientException {

		throw new RuntimeException("Cannot use WebADE anymore");
/*		
		String scopes = "";
		
		for(String s: scopesArray) {
			scopes += s + " ";
		}
		scopes = scopes.trim();
		
		tokenService.selectServiceClient(WebadeOauth2ClientId, WebadeOauth2ClientGuid, scopes);
		AccessToken token = tokenService.getToken(WebadeOauth2ClientId, WebadeOauth2ClientSecret, scopes);

		CirrasClaimService service = new CirrasClaimService("Bearer "+token.getAccessToken());
		((CirrasClaimService) service).setTopLevelRestURL(topLevelRestURL);
		return service;
*/
	}

	// Must set useAuthenticationStub=true (the default) in order to run tests without authenticating with KeyCloak.
	protected CirrasClaimService getServiceUsingStub(boolean asUser, String[] scopesArray) throws Oauth2ClientException {

		Assert.assertTrue(useAuthenticationStub);
				
		PitAuthenticationStub pas = webApplicationContext.getBean("testPitAuthenticationStub", PitAuthenticationStub.class);
		Assert.assertNotNull(pas);
		
		if ( asUser ) {
			setupUserPitAuthenticationStub(pas);
		} else {
			setupServicePitAuthenticationStub(pas);
		}

		ArrayList<String> scopesList = new ArrayList<String>();
		if ( scopesArray != null ) {
			for ( String scope : scopesArray ) {
				scopesList.add(scope);
			}
		}
		
		pas.setAuthorities(scopesList);

		CirrasClaimService service = new CirrasClaimService("Bearer " + pas.getAccessToken());
		((CirrasClaimService) service).setTopLevelRestURL(topLevelRestURL);
		return service;
	}

	private void setupUserPitAuthenticationStub(PitAuthenticationStub pas) {
		pas.setAccessToken("THISISAFAKETOKEN");
		pas.setAudience("claims-local-unit-test-1234");
		pas.setFamilyName("Smith");
		pas.setGivenName("John");
		pas.setIssuer(topLevelRestURL);
		pas.setUserGuid("JOHNSMITH00000000000000000000000");
		pas.setUserId("JSMITH");
		pas.setUserTypeCode("GOV");
	}

	private void setupServicePitAuthenticationStub(PitAuthenticationStub pas) {
		pas.setAccessToken("THISISAFAKETOKEN");
		pas.setAudience("claims-local-unit-test-1234");
		pas.setFamilyName(null);
		pas.setGivenName(null);
		pas.setIssuer(topLevelRestURL);
		pas.setUserGuid(null);
		pas.setUserId("service-account-claims-local-unit-test-1234");
		pas.setUserTypeCode("SCL");		
	}
	
	// Must manually set useAuthenticationStub=false in order to run tests against KeyCloak.
	protected CirrasClaimService getServiceUsingKeyCloakServiceAccount() throws Oauth2ClientException {

		Assert.assertFalse(useAuthenticationStub);
		Assert.assertNotNull(keyCloakTokenUrl);
		Assert.assertNotNull(keyCloakClientId);
		
		logger.debug("Creating service with token url: " + keyCloakTokenUrl);
		logger.debug("Creating service with client id: " + keyCloakClientId);
		
		if ( keyCloakClientSecret != null && keyCloakClientSecret.trim().length() > 0 ) {
			logger.debug("Creating service with client secret: *******");
		} else {
			logger.debug("Creating service with no client secret");
		}
				
		CirrasClaimService service = new CirrasClaimService(keyCloakClientId, keyCloakClientSecret, keyCloakTokenUrl, null);
		((CirrasClaimService) service).setTopLevelRestURL(topLevelRestURL);
		return service;
	}
	
	
	// Must manually set useAuthenticationStub=false in order to run tests against KeyCloak.
	protected CirrasClaimService getServiceUsingKeyCloakAccessToken() throws Oauth2ClientException {
		logger.debug("Creating service with test access token: " + keyCloakAccessToken);

		Assert.assertFalse(useAuthenticationStub);
		
		CirrasClaimService service = new CirrasClaimService("Bearer " + keyCloakAccessToken);
		((CirrasClaimService) service).setTopLevelRestURL(topLevelRestURL);
		return service;
	}
	
	/**
	 * Reviews list of messages and determines if the expected set exists.
	 * @param ve
	 * @param messageKeys
	 */
	protected static void checkMessages(ValidationException ve, String... messageKeys) {
		List<Message> messages = ve.getMessages();
		
		checkMessages(messages, messageKeys);
	}

	protected static void checkMessages(List<Message> messages, String... messageKeys) {
		//create list of expected errors
		Map<String, Integer> results = new HashMap<String, Integer>();
		for (String key : messageKeys) {
			results.put(key, Integer.valueOf(0));
		}
		
		//iterate over errors and add matches=true, add unknowns=false
		for (Message message : messages) {
			String key = message.getMessage();
			
			if (! results.containsKey(key)) {
				
				results.put(key, Integer.valueOf(-1));
				
			} else if(results.get(key).intValue()>=0) {
				
				results.put(key, Integer.valueOf(results.get(key).intValue()+1));
			}
		}
		
		boolean passTest = true;
		StringBuilder sb = new StringBuilder();
		
		//iterate over list and values with false are failures or unexpected errors
		for (Entry<String, Integer> entry : results.entrySet()) {
			
			if(entry.getValue().intValue()>0) {
				
				logger.debug("checkMessages: FOUND  " + entry.getKey());
			} else if(entry.getValue().intValue()==0) {
				
				logger.debug("checkMessages: EXPECTING " + entry.getKey());
				sb.append("Expecting "+entry.getKey() + ", ");
				passTest = false;
			} else if(entry.getValue().intValue()<0) {
				
				logger.debug("checkMessages: NOT EXPECTING " + entry.getKey());
				sb.append("Not expecting "+entry.getKey() + ", ");
				passTest = false;
			}
		}
		
		Assert.assertTrue("unexpected error message OR expected message: " + sb.toString(), passTest);
	}
	
	/**
	 * 
	 * @param length
	 * @return
	 */
	public static String getRandomString(int length) {
		String characters = "abcdefghijklomnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ01234567890 ";
		
		StringBuilder sb = new StringBuilder();
		
		if (length > 0) {
			for (int i=0; i < length; i++) {
				sb.append(characters.charAt((int) (Math.random() * characters.length())));
			}
		}
		
		return sb.toString();
	}
	
	protected static String getScopeString(String... scopes) {
		String result = "";
		
		for(int i=0;i<scopes.length;++i) {
			result = result + scopes[i];
			if(i<scopes.length-1) {
				result = result + " ";
			}
		}
		
		return result;
	}
	
	protected static String getScopeString(List<String> scopes) {
		String result = "";
			
		for(Iterator<String> iter = scopes.iterator();iter.hasNext();) {
			
			String scope = iter.next();
			
			result = result + scope;
			if(iter.hasNext()) {
				
				result = result + " ";
			}
		}
		
		return result;
	}
	
	protected static List<String> getScopes(String... scopes) {
		List<String> result = new ArrayList<>();
		
		for(int i=0;i<scopes.length;++i) {
			result.add(scopes[i]);
		}
		
		return result;
	}
	
	protected static String randomString(int length) {
		String result = "";
		
		while(result.length()<length) {
			
			result += UUID.randomUUID().toString().replace("-", "")+" ";
		}
		
		result = result.substring(0, length);
		
		return result;
	}
	
	protected static String[] randomStrings(int count, int length) {
		String[] result = new String[count];
		
		for(int i=0;i<count;++i) {
			result[i] = randomString(length);
		}
		
		return result;
	}
	
	protected static Random rnd = new Random();
	
	protected static Double randomDouble(double rangeMin, double rangeMax) {

		Double result = Double.valueOf(rangeMin + (rangeMax - rangeMin) * rnd.nextDouble());
		
		return result;
	}
	
	protected static Integer randomInteger(int rangeMin, int rangeMax) {

		Integer result = Integer.valueOf(rnd.nextInt(rangeMax-rangeMin)+rangeMin);
		
		return result;
	}
	
	protected static Long randomLong(int rangeMin, int rangeMax) {

		Long result = Long.valueOf(rnd.nextInt(rangeMax-rangeMin)+rangeMin);
		
		return result;
	}
}
