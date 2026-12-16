import {ActivatedRouteSnapshot, Router, RouterStateSnapshot} from "@angular/router";
import {Injectable} from "@angular/core";
import {AsyncSubject, from, Observable, of} from "rxjs";
import {mergeMap} from "rxjs/operators";
import {MatSnackBar} from "@angular/material/snack-bar";
import {displayErrorMessage} from "../../utils/user-feedback-utils";
import {ResourcesRoutes, restoreRoute} from "../../utils";
// import { AppConfigService, AuthGuard, TokenService } from "@bcgov/pit-common-core-lib";
import { AppConfigService } from "src/lib/services/app-config.service";
import { TokenService } from "src/lib/services/token.service";
import { AuthGuard } from "src/lib/utils/auth-guard";


@Injectable({
    providedIn: "root",
})
export class ResourcesAuthGuard extends AuthGuard {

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
            
            if (this.tokenService.isAuthenticated() && this.tokenService.isTokenValid()) { 
                return of( this.tokenService.doesUserHaveApplicationPermissions(route.data.scopes));
            } else {
                // store the current route in session storage 
                const currentPath = window.location.pathname + window.location.search;
                if (currentPath && currentPath !== '/' && !sessionStorage.getItem('kc_return_url')) {
                    // Store the current path in sessionStorage
                    sessionStorage.setItem('kc_return_url', currentPath); // TODO: 'kc_return_url' should be kept as constant
                }
                return from(this.tokenService.getNewToken().then((result) => {
                    if (result) {             
                        restoreRoute(this.router);           
                        return this.tokenService.doesUserHaveApplicationPermissions(route.data.scopes);
                    } else {
                        this.redirectToErrorPage();
                        return false;
                    }       
                }));
            }
        } else {
            return of(true);
        }
    }

    redirectToErrorPage() {
        this.router.navigate(["/" + ResourcesRoutes.UNAUTHORIZED]);
    }

    reloadPage() {
        document.location.reload();
    }

}
