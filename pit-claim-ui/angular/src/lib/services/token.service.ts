import { HttpClient, HttpHandler, HttpHeaders } from "@angular/common/http";
import { Injectable, Injector } from "@angular/core";
import { OAuthService } from "angular-oauth2-oidc";
import { AsyncSubject, Observable } from "rxjs";
import { catchError } from "rxjs/operators";
import { AppConfigService } from "./app-config.service";
import Keycloak from 'keycloak-js';

@Injectable({
    providedIn: 'root',
})
export class TokenService {

    private oauth: any;
    private tokenDetails: any;

    private credentials = new AsyncSubject<any>();
    private authToken = new AsyncSubject<string>();
    public credentialsEmitter: Observable<any> = this.credentials.asObservable();
    public authTokenEmitter: Observable<string> = this.authToken.asObservable();

    private keycloak = new Keycloak({
        url: 'https://dev.loginproxy.gov.bc.ca/auth',
        realm: 'standard',
        clientId: 'nr-brmb-pit-claim-ui-dev-prototype-6816'
    });
	
  async init(): Promise<boolean> {
    return await this.keycloak.init({
      onLoad: 'login-required',
      flow: 'standard',
      pkceMethod: 'S256',
      checkLoginIframe: false,
      redirectUri: window.location.origin + '/' 
    });
  }

    public getOauthToken(): string | undefined {
        return (this.keycloak) ? this.keycloak.token : undefined;
    }

    public getParsedToken(): any | undefined {
        return (this.keycloak) ? this.keycloak.tokenParsed : undefined;
    }

    public isTokenValid(): boolean {
        const accessToken = this.keycloak.token;
        const parsedToken = this.keycloak.tokenParsed;
        const clockSkewSeconds = 5;

        if (!accessToken || !parsedToken) {
            return false;
        }

        // TODO: replace strings with env variables
        const audience = parsedToken.aud;
        const hasExpectedAudience = Array.isArray(audience)
            ? audience.includes('nr-brmb-pit-claim-ui-dev-prototype-6816')
            : audience === 'nr-brmb-pit-claim-ui-dev-prototype-6816';
        const now = Date.now() / 1000;

        
        return parsedToken.iss === 'https://dev.loginproxy.gov.bc.ca/auth/realms/standard'
            && hasExpectedAudience
            && parsedToken.typ === 'Bearer'
            && typeof parsedToken.exp === 'number'
            && Number.isFinite(parsedToken.exp)
            && parsedToken.exp > now - clockSkewSeconds
            && (parsedToken.nbf === undefined
                || (typeof parsedToken.nbf === 'number'
                    && Number.isFinite(parsedToken.nbf)
                    && parsedToken.nbf <= now + clockSkewSeconds));
    }

    public isTokenExpired(): boolean {
        let currentTime = Math.floor(Date.now() / 1000)
        const clockSkewSeconds = 5;

        if (this.keycloak.tokenParsed?.exp && this.keycloak.tokenParsed?.exp < currentTime - clockSkewSeconds) {
            return true;
        }
        return false;
    }

    public isTokenAboutToExpire(): boolean {
        const exp = this.keycloak.tokenParsed?.exp; 

        const now = Math.floor(Date.now() / 1000);
        const remainingSeconds = exp - now;

        if (remainingSeconds < 120) {
            return true; // Token is about to expire in less than 2 minutes
        }
        return false; // Token is still valid for more than 2 minutes
    }

    public async getNewToken(): Promise<boolean> {
        try {
            if (!this.keycloak.didInitialize) {
                await this.init();
            }

            if (!this.keycloak.authenticated || this.isTokenExpired()) {
                await this.keycloak.login();
            }

            return true;
        } catch (error) {
            console.log('Error during token refresh or login:', error);
            await this.logout();
            return false;
        }
    }


    public isAuthenticated(): boolean {
        return this.keycloak.authenticated ?? false;
    }

    async login(): Promise<void> {
        await this.keycloak.login(); 
    }

    public setCredentials() {
        if (this.keycloak.authenticated) {
            this.credentials.next(this.getTokenDetails());
            this.credentials.complete();
        }
    }

    async logout(): Promise<void> {
        await this.keycloak.logout({
            redirectUri: window.location.origin + '/' // Redirect to the application's root after logout
        });
    }

    async refreshToken(): Promise<boolean> {
        try {
            await this.keycloak.updateToken(120); // Refresh the token if it will expire in the next 120 seconds
            return this.keycloak.authenticated ?? false;
        } catch (error) {
            console.error('Keycloak token refresh failed', error);
            await this.logout();
            return false;
        }
    }

    public getTokenDetails() {
        return (this.keycloak.tokenParsed) ? this.keycloak.tokenParsed : null;
    }

    // every scope should be present in the client roles of the parsed token for the user to have application permissions
    public doesUserHaveApplicationPermissions(scopes?: string[]): boolean {
        const parsedToken = this.keycloak.tokenParsed;
        const clientRoles = parsedToken?.client_roles;

        return !!scopes && !!clientRoles 
            && Array.isArray(clientRoles)
            && scopes.every(scope => clientRoles.includes(scope));
    }


    private handleError(err: any, message?: any) {
        console.error('Unexpected error', err);
        alert(message ? message + ' ' + err : '' + err);
        throw err;
    }

}