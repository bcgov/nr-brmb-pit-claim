package ca.bc.gov.mal.cirras.claims.controllers;

import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.GenericEntity;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import ca.bc.gov.mal.cirras.claims.controllers.scopes.Scopes;
import ca.bc.gov.mal.cirras.claims.data.resources.EndpointsRsrc;
import ca.bc.gov.mal.cirras.claims.data.assemblers.ClaimRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.assemblers.CirrasDataSyncRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.assemblers.ClaimCalculationRsrcFactory;
import ca.bc.gov.mal.cirras.claims.data.resources.types.ResourceTypes;
import ca.bc.gov.mal.pit.common.rest.resource.HeaderConstants;
import ca.bc.gov.mal.pit.common.rest.resource.MessageListRsrc;
import ca.bc.gov.mal.pit.common.rest.resource.RelLink;
import ca.bc.gov.mal.pit.common.api.rest.code.resource.factory.CodeTableResourceFactory;
import ca.bc.gov.mal.pit.common.model.PitUser;
import ca.bc.gov.mal.pit.common.rest.endpoints.BaseEndpointsImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.ws.rs.core.UriBuilder;

@Path("/")
public class TopLevelEndpoints extends BaseEndpointsImpl {
	/** Logger. */
	private static final Logger logger = LoggerFactory.getLogger(TopLevelEndpoints.class);
	
	@Operation(operationId = "Get Top Level Resources.", summary = "Get Top Level Resources", extensions = {@Extension(properties = {@ExtensionProperty(name = "auth-type", value = "#{wso2.x-auth-type.none}"), @ExtensionProperty(name = "throttling-tier", value = "Unlimited") })})
	@Parameters({
		@Parameter(name = HeaderConstants.REQUEST_ID_HEADER, description = HeaderConstants.REQUEST_ID_HEADER_DESCRIPTION, required = false, schema = @Schema(implementation = String.class), in = ParameterIn.HEADER),
		@Parameter(name = HeaderConstants.VERSION_HEADER, description = HeaderConstants.VERSION_HEADER_DESCRIPTION, required = false, schema = @Schema(implementation = Integer.class), in = ParameterIn.HEADER),
		@Parameter(name = HeaderConstants.CACHE_CONTROL_HEADER, description = HeaderConstants.CACHE_CONTROL_DESCRIPTION, required = false, schema = @Schema(implementation = String.class), in = ParameterIn.HEADER),
		@Parameter(name = HeaderConstants.PRAGMA_HEADER, description = HeaderConstants.PRAGMA_HEADER_DESCRIPTION, required = false, schema = @Schema(implementation = String.class), in = ParameterIn.HEADER),
		@Parameter(name = HeaderConstants.AUTHORIZATION_HEADER, description = HeaderConstants.AUTHORIZATION_HEADER_DESCRIPTION, required = false, schema = @Schema(implementation = String.class), in = ParameterIn.HEADER) 
	})
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = EndpointsRsrc.class)), headers = @Header(name = HeaderConstants.ETAG_HEADER, schema = @Schema(implementation = String.class), description = HeaderConstants.ETAG_DESCRIPTION)),
			@ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = MessageListRsrc.class))) })
	@GET
	@Produces({ MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML })
	public Response getTopLevel() {
		Response response = null;

		//TODO
		JwtAuthenticationToken jwtAuth = (JwtAuthenticationToken)getAuthentication();

		Collection<GrantedAuthority> grantedAuths = jwtAuth.getAuthorities();
		StringBuilder grantedAuthsStr = new StringBuilder();
		if ( !grantedAuths.isEmpty() ) {
			for ( GrantedAuthority ga : grantedAuths ) {
				grantedAuthsStr.append(ga.getAuthority())
				               .append("|");				
			}
			grantedAuthsStr.deleteCharAt(grantedAuthsStr.length()-1);
		}

		//Docs suggest this should be empty, but it isn't.
		Jwt creds = (Jwt)jwtAuth.getCredentials();

		WebAuthenticationDetails authDetails = (WebAuthenticationDetails)jwtAuth.getDetails();
		
		Jwt jwt = (Jwt)jwtAuth.getPrincipal();

		List<String> audList = jwt.getAudience();
		StringBuilder audStr = new StringBuilder();
		if ( !audList.isEmpty() ) {
			for ( String aud : audList ) {
				audStr.append(aud)
				       .append(",");				
			}
			audStr.deleteCharAt(audStr.length()-1);
		}

		Map<String, Object> claimsMap = jwt.getClaims();
		StringBuilder claimsStr = new StringBuilder();
		if ( !claimsMap.isEmpty() ) {
			for ( Map.Entry<String, Object> claimEntry : claimsMap.entrySet() ) {
				claimsStr.append("Key: " + claimEntry.getKey())
				         .append("Value: " + claimEntry.getValue())
				         .append(",");				
			}
			claimsStr.deleteCharAt(claimsStr.length()-1);
		}

		Map<String, Object> headersMap = jwt.getHeaders();
		StringBuilder headersStr = new StringBuilder();
		if ( !headersMap.isEmpty() ) {
			for ( Map.Entry<String, Object> headerEntry : headersMap.entrySet() ) {
				headersStr.append("Key: " + headerEntry.getKey())
				         .append("Value: " + headerEntry.getValue())
				         .append(",");				
			}
			headersStr.deleteCharAt(headersStr.length()-1);
		}
		
		StringBuilder jwtStr = new StringBuilder();
		jwtStr.append("jti: ")
		      .append(jwt.getId())
			  .append("\n")
			  .append("sub: ")
			  .append(jwt.getSubject())
			  .append("\n")
			  .append("exp: ")
			  .append(jwt.getExpiresAt())
			  .append("\n")
			  .append("iat: ")
			  .append(jwt.getIssuedAt())
			  .append("\n")
			  .append("iss: ")
			  .append(jwt.getIssuer())
			  .append("\n")
			  .append("nbf: ")
			  .append(jwt.getNotBefore())
			  .append("\n")
			  .append("aud: ")
			  .append(audStr)
			  .append("\n")
			  .append("all claims: ")
			  .append(claimsStr)
			  .append("\n")
			  .append("headers: ")
			  .append(headersStr)
			  .append("\n")
			  .append("client_roles type: ")
			  .append(jwt.getClaim("client_roles").getClass().toString())
		;

		boolean isCredsSameAsPrincipal = (jwtAuth.getCredentials() == jwtAuth.getPrincipal());
		boolean isTokenSameAsPrincipal = (jwtAuth.getPrincipal() == jwtAuth.getToken());

		Map<String, Object> attrMap = jwtAuth.getTokenAttributes();
		StringBuilder attrStr = new StringBuilder();
		if ( !attrMap.isEmpty() ) {
			for ( Map.Entry<String, Object> attrEntry : attrMap.entrySet() ) {
				attrStr.append("Key: " + attrEntry.getKey())
				         .append("Value: " + attrEntry.getValue())
				         .append(",");				
			}
			attrStr.deleteCharAt(attrStr.length()-1);
		}

		PitUser pitUser = getPitUser();
		
		StringBuilder authDetailsStr = new StringBuilder();
		authDetailsStr.append("Authentication dump: \n")
		              .append("ToString: ")
		              .append(jwtAuth.toString())
					  .append("\n")
		              .append("Name: ")
		              .append(jwtAuth.getName())
					  .append("\n")
		              .append("IsAuthenticated: ")
		              .append(jwtAuth.isAuthenticated())
					  .append("\n")
		              .append("Authorities: ")
		              .append(grantedAuthsStr)
					  .append("\n")
		              .append("Is Credentials same as Principal: ")
		              .append(isCredsSameAsPrincipal)
					  .append("\n")
		              .append("Details: ")
		              .append(authDetails == null ? "empty" : authDetails)
					  .append("\n")
		              .append("Principal: ")
		              .append(jwtStr)
					  .append("\n")
		              .append("Is Token same as Principal: ")
		              .append(isTokenSameAsPrincipal)
					  .append("\n")
		              .append("Token Attributes: ")
		              .append(attrStr)
					  .append("\n")
		              .append("PitUser: ")
		              .append("BusinessGuid: ")
		              .append(pitUser.getBusinessGuid())
					  .append("\n")
		              .append("BusinessNumber: ")
		              .append(pitUser.getBusinessNumber())
					  .append("\n")
		              .append("ClientAppCode: ")
		              .append(pitUser.getClientAppCode())
					  .append("\n")
		              .append("ClientId: ")
		              .append(pitUser.getClientId())
					  .append("\n")
		              .append("FamilyName: ")
		              .append(pitUser.getFamilyName())
					  .append("\n")
		              .append("GivenName: ")
		              .append(pitUser.getGivenName())
					  .append("\n")
		              .append("OnBehalfOfOrganizationCode: ")
		              .append(pitUser.getOnBehalfOfOrganizationCode())
					  .append("\n")
		              .append("OnBehalfOfOrganizationId: ")
		              .append(pitUser.getOnBehalfOfOrganizationId())
					  .append("\n")
		              .append("OnBehalfOfOrganizationName: ")
		              .append(pitUser.getOnBehalfOfOrganizationName())
					  .append("\n")
		              .append("OnBehalfOfOrganizationAdditionalInfo: ")
		              .append(pitUser.getOnBehalfOfOrganizationAdditionalInfo())
					  .append("\n")
		              .append("UserGuid: ")
		              .append(pitUser.getUserGuid())
					  .append("\n")
		              .append("UserId: ")
		              .append(pitUser.getUserId())
					  .append("\n")
		              .append("UserTypeCode: ")
		              .append(pitUser.getUserTypeCode())
					  .append("\n")
		              .append("AuthenticatedUser: ")
		              .append(pitUser.isAuthenticatedUser(pitUser.getUserTypeCode(), pitUser.getUserGuid()))
					  .append("\n")
		              .append("Has Authority: Admin")
		              .append(pitUser.hasAuthority("Admin"))
					  .append("\n")
		              .append("Has Authority: CIRRAS_CLAIMS_REST")
		              .append(pitUser.hasAuthority("CIRRAS_CLAIMS_REST"))
					  .append("\n")
		              .append("Has Authority: CIRRAS_CLAIMS.GET_TOP_LEVEL")
		              .append(pitUser.hasAuthority("CIRRAS_CLAIMS.GET_TOP_LEVEL"))
					  .append("\n")
		              .append("Has Authority: CIRRAS_CLAIMS.GET_CODE_TABLES")
		              .append(pitUser.hasAuthority("CIRRAS_CLAIMS.GET_CODE_TABLES"))
					  .append("\n")
		              .append("Has Authority: CIRRAS_CLAIMS.SEARCH_CALCULATIONS")
		              .append(pitUser.hasAuthority("CIRRAS_CLAIMS.SEARCH_CALCULATIONS"))
					  .append("\n")
		              .append("Has Authority: CIRRAS_CLAIMS.GET_SYNC_CLAIM")
		              .append(pitUser.hasAuthority("CIRRAS_CLAIMS.GET_SYNC_CLAIM"))
		;

		logger.debug(authDetailsStr.toString());

		
		URI baseUri = this.getBaseUri();
		
		EndpointsRsrc result = new EndpointsRsrc();

		result.setReleaseVersion(this.getApplicationProperties().getProperty("application.version"));

		try {
			
			String selfURI = CodeTableResourceFactory.getCodeTablesSelfUri(null, baseUri);
			result.getLinks().add(new RelLink(ResourceTypes.CODE_TABLE_LIST, selfURI, HttpMethod.GET));
			
			// for the checktoken ui 
			selfURI = UriBuilder.fromUri(baseUri)
					.path(CheckTokenController.class)
					.build()
					.toString();
			
			result.getLinks().add(new RelLink(ResourceTypes.CHECK_TOKEN, selfURI, HttpMethod.GET));

			
			if (hasAuthority(Scopes.SEARCH_CLAIMS)) {
				selfURI = ClaimRsrcFactory.getClaimListSelfUri(null, null, null, null, null, null, null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.CLAIM_LIST, selfURI, HttpMethod.GET));
			}
			
			if (hasAuthority(Scopes.SEARCH_CALCULATIONS)) {
				selfURI = ClaimCalculationRsrcFactory.getClaimCalculationListSelfUri(null, null, null, null, null, null, null, null, null, null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.CLAIM_CALCULATION_LIST, selfURI, HttpMethod.GET));
			}

			if (hasAuthority(Scopes.CREATE_CALCULATION)) {
				selfURI = ClaimCalculationRsrcFactory.getClaimCalculationListSelfUri(null, null, null, null, null, null, null, null, null, null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.CREATE_CLAIM_CALCULATION, selfURI, HttpMethod.POST));
			}
			
			//DATA SYNC ENDPOINTS
			if (hasAuthority(Scopes.GET_SYNC_CLAIM)) {
				selfURI = CirrasDataSyncRsrcFactory.getSyncClaimSelfUri(null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.SYNC_CLAIM, selfURI, HttpMethod.GET));

				selfURI = CirrasDataSyncRsrcFactory.getSyncDopYieldContractSimpleSelfUri(baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.SYNC_DOP_YIELD_CONTRACT_SIMPLE, selfURI, HttpMethod.GET));
			}
			if (hasAuthority(Scopes.CREATE_SYNC_CLAIM)) {
				selfURI = CirrasDataSyncRsrcFactory.getSyncClaimSelfUri(null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.CREATE_SYNC_CLAIM, selfURI, HttpMethod.POST));
			}
				
			if (hasAuthority(Scopes.UPDATE_SYNC_CLAIM)) {
				//grower and policy updates
				selfURI = CirrasDataSyncRsrcFactory.getSyncClaimRelatedDataSelfUri(null, baseUri);
				result.getLinks().add(new RelLink(ResourceTypes.UPDATE_SYNC_CLAIM_RELATED_DATA, selfURI, HttpMethod.PUT));
				
				//COMMODITY/VARIETY SYNC
				selfURI = CirrasDataSyncRsrcFactory.getSyncCommodityVarietySelfUri(baseUri);
				//create/update
				result.getLinks().add(new RelLink(ResourceTypes.SYNCHRONIZE_COMMODITY_VARIETY, selfURI, HttpMethod.POST));
				//delete
				result.getLinks().add(new RelLink(ResourceTypes.DELETE_SYNC_COMMODITY_VARIETY, selfURI, HttpMethod.DELETE));
				
				//CODE SYNC
				selfURI = CirrasDataSyncRsrcFactory.getSyncCodeSelfUri(baseUri);
				//create/update
				result.getLinks().add(new RelLink(ResourceTypes.SYNCHRONIZE_CODE, selfURI, HttpMethod.POST));
				//delete
				result.getLinks().add(new RelLink(ResourceTypes.DELETE_SYNC_CODE, selfURI, HttpMethod.DELETE));
				
				//COVERAGE PERIL SYNC
				selfURI = CirrasDataSyncRsrcFactory.getSyncCoveragePerilSelfUri(baseUri);
				//create/update
				result.getLinks().add(new RelLink(ResourceTypes.SYNCHRONIZE_COVERAGE_PERIL, selfURI, HttpMethod.POST));
				//delete
				result.getLinks().add(new RelLink(ResourceTypes.DELETE_SYNC_COVERAGE_PERIL, selfURI, HttpMethod.DELETE));

				//DOP SYNC
				selfURI = CirrasDataSyncRsrcFactory.getSyncDopYieldContractSimpleSelfUri(baseUri);
				//create/update
				result.getLinks().add(new RelLink(ResourceTypes.SYNCHRONIZE_DOP_YIELD_CONTRACT_SIMPLE, selfURI, HttpMethod.POST));
				//delete
				result.getLinks().add(new RelLink(ResourceTypes.DELETE_SYNC_DOP_YIELD_CONTRACT_SIMPLE, selfURI, HttpMethod.DELETE));
			}

			result.setETag(getEtag(result));

			GenericEntity<EndpointsRsrc> entity = new GenericEntity<EndpointsRsrc>(result) {
				/* do nothing */
			};

			response = Response.ok(entity).tag(result.getUnquotedETag()).build();
			
		} catch (Throwable t) {
			response = getInternalServerErrorResponse(t);
		}

		if (logger.isDebugEnabled()) {
			logger.debug("getTopLevel=" + response);
		}
		
		return response;
	}
}
