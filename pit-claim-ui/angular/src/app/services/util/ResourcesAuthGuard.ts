import {ActivatedRouteSnapshot, Router, RouterStateSnapshot} from "@angular/router";
import {Injectable} from "@angular/core";
import {AsyncSubject, Observable, of} from "rxjs";
import {mergeMap} from "rxjs/operators";
import {MatSnackBar} from "@angular/material/snack-bar";
import {displayErrorMessage} from "../../utils/user-feedback-utils";
import {ResourcesRoutes} from "../../utils";
// import { AppConfigService, AuthGuard, TokenService } from "@bcgov/pit-common-core-lib";
import { AppConfigService } from "src/lib/services/app-config.service";
import { TokenService } from "src/lib/services/token.service";
import { AuthGuard } from "src/lib/utils/auth-guard";


@Injectable({
    providedIn: "root",
})
export class ResourcesAuthGuard extends AuthGuard {
    private asyncCheckingToken;

    constructor(tokenService: TokenService, router: Router, private appConfigService: AppConfigService, protected snackbarService: MatSnackBar) {
        super(tokenService, router);
        this.baseScopes = [];
    }

    canActivate(route: ActivatedRouteSnapshot,
                state: RouterStateSnapshot): Observable<boolean> {

        if (!window.navigator.onLine) {
            displayErrorMessage(this.snackbarService, "No connectivity. Unable to navigate to another page.");
            return of(false);
        }
        if (route.data && route.data.scopes && route.data.scopes.length > 0) {
            return this.getTokenInfo(route);
        } else {
            return of(true);
        }
    }

    getTokenInfo(route) {
        // if (!this.tokenService.getTokenDetails()) {
        //     if (this.asyncCheckingToken) {
        //         return this.asyncCheckingToken;
        //     }
        //     let redirectUri = this.appConfigService.getConfig().application.baseUrl;
        //     let path = route.routeConfig.path;
        //     let pathWithParamSubs = path;
        //     let queryParamStr = "?";
        //     if (route.params) {
        //         Object.keys(route.params).forEach(paramKey => {
        //             pathWithParamSubs = pathWithParamSubs.replace(":" + paramKey, route.params[paramKey]);
        //         });
        //     }
        //     redirectUri = redirectUri.concat(pathWithParamSubs);
        //     if (route.queryParams) {
        //         Object.keys(route.queryParams).forEach(paramKey => {
        //             queryParamStr += paramKey + "=" + route.queryParams[paramKey] + "&";
        //         });
        //         queryParamStr = queryParamStr.substr(0, queryParamStr.length - 1);
        //         redirectUri = redirectUri.concat(queryParamStr);
        //     }
        //     return this.checkForToken(redirectUri, route).pipe(mergeMap((result) => {
        //         this.asyncCheckingToken = undefined;
        //         if (!result) {
        //             this.redirectToErrorPage();
        //             return of(result);
        //         } else {
        //             return of(result);
        //         }
        //     }));
        // } else 

        if (!this.tokenService.isAuthenticated() || !this.tokenService.isTokenValid()){ 
            // save the redirect url in session storage so that we can redirect to the same page after login

            // const currentPath = window.location.pathname + window.location.search;
            // if (currentPath && currentPath !== '/' && !sessionStorage.getItem('kc_return_url')) {
            //     // Store the current path in sessionStorage
            //     sessionStorage.setItem('kc_return_url', currentPath); // TODO: 'kc_return_url' should be kept as constant
            // }

            this.tokenService.ensureAuthenticated().then((authenticated) => {
                if (authenticated) {
                    // this.restoreRoute();
                    return of(true);
                }else {
                    return of(false);
                }
            });

            // retreive the redirect url from session storage and redirect to that page after login
        } else if (this.canAccessRoute(route.data.scopes)) {
            return of(true);
        } else {
            this.redirectToErrorPage();
        }
    }


    canAccessRoute(scopes: string[]): boolean {
        if (this.tokenService.getToken()) {
            if (this.tokenService.doesUserHaveApplicationPermissions(scopes)) {
                return true;
            }
        }
        return false;
    }

    redirectToErrorPage() {
        this.router.navigate(["/" + ResourcesRoutes.UNAUTHORIZED]);
    }

    reloadPage() {
        document.location.reload();
    }

    checkForToken(redirectUri: string, route: ActivatedRouteSnapshot): Observable<boolean> {
        if (this.asyncCheckingToken) {
            return this.asyncCheckingToken;
        }

        this.asyncCheckingToken = new AsyncSubject();
        this.tokenService.checkForToken(redirectUri);

        this.tokenService.authTokenEmitter.subscribe(() => {
            if (!this.canAccessRoute(route.data.scopes)) { //, this.tokenService
                this.asyncCheckingToken.next(false);
                this.asyncCheckingToken.complete();
            } else {
                this.asyncCheckingToken.next(true);
                this.asyncCheckingToken.complete();
            }
        });
        return this.asyncCheckingToken;
    }

    restoreRoute(): void {
        const returnUrl = sessionStorage.getItem('kc_return_url');
        if (returnUrl) {
            sessionStorage.removeItem('kc_return_url'); // TODO: 'kc_return_url' should be kept as constant
            this.router.navigateByUrl(returnUrl);
        }
    }



}
