import {Injectable, Injector} from "@angular/core";
import { HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from "@angular/common/http";
import {from, Observable} from "rxjs";
import {UUID} from "angular2-uuid";
import {catchError, mergeMap} from "rxjs/operators";
import {Router} from "@angular/router";
import {RouterExtService} from "../services/router-ext.service";
import {MatSnackBar} from "@angular/material/snack-bar";
import {PitSnackbarComponent} from "../components/common/snackbars/pit-snackbar.component";
import {displayErrorMessage, ErrorHandlingInstructions, getSnackbarConfig} from "../utils/user-feedback-utils";
import {PIT_SNACKBAR_TYPES, restoreRoute} from "../utils";
// import { AppConfigService, AuthenticationInterceptor, TokenService } from "@bcgov/pit-common-core-lib";
import { AppConfigService } from "src/lib/services/app-config.service";
import { TokenService } from "src/lib/services/token.service";
import { AuthenticationInterceptor } from "src/lib/interceptors/authentication-interceptor";


@Injectable()
export class ResourcesInterceptor extends AuthenticationInterceptor implements HttpInterceptor {
    private tokenService;
    private refreshSnackbar;

    constructor(protected appConfig: AppConfigService, private snackbarService: MatSnackBar, protected injector: Injector,
                private router: Router, private routerExtService: RouterExtService) {
        super(injector);
    }

    intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
        
        let processedRequest = req;

        if (this.isUrlSecured(req.url)) {

            if (!this.tokenService) {
                this.tokenService = this.injector.get(TokenService);
            }

            let headers = this.getProcessedRequestHeaders(req);
            let requestId = headers.get("RequestId");
            if (!this.tokenService.isAuthenticated() || !this.tokenService.isTokenValid()) { 
                // store the current route in session storage 
                const currentPath = window.location.pathname + window.location.search;
                if (currentPath && currentPath !== '/' && !sessionStorage.getItem('kc_return_url')) {
                    // Store the current path in sessionStorage
                    sessionStorage.setItem('kc_return_url', currentPath); // TODO: 'kc_return_url' should be kept as constant
                }
                this.tokenService.getNewToken().then((result) => {
                    if (result) {
                        restoreRoute(this.router);
                        const authToken = this.tokenService.getOauthToken();
                        headers = headers.set('Authorization', 'Bearer ' + authToken);
                        processedRequest = req.clone({headers});
                        return this.handleRequest(requestId, next, processedRequest);
                    } else {
                        this.displayErrorMessage("Session expired. Please log in again.");
                        return null;
                        //throw new Error("Get new token failed");
                    }
                });
            } else if ( this.tokenService.isTokenAboutToExpire() ) {
                // refresh 
                return from(this.tokenService.refreshToken()).pipe(
                    mergeMap((isTokenRefreshed) => {
                        if (isTokenRefreshed) {
                            const authToken = this.tokenService.getOauthToken();
                            headers = headers.set('Authorization', 'Bearer ' + authToken);
                            processedRequest = req.clone({headers});
                            return this.handleRequest(requestId, next, processedRequest);
                        }

                        this.displayErrorMessage("Session expired. Please log in again.");
                        return null;
                        // throw new Error("Token refresh failed");
                    })
                );
                
            } else {
                processedRequest = req.clone({
                    headers: headers
                });
                return this.handleRequest(requestId, next, processedRequest);
            }

        } else {
            let requestId = `CIRRAS-CLAIMS${UUID.UUID().toUpperCase()}`.replace(/-/g, "");
            return this.handleRequest(requestId, next, processedRequest);
        }
    }

    getProcessedRequestHeaders(req: HttpRequest<any>) {
      let headers = req.headers;
      let headerRequestId = headers.get("RequestId");

      if (!headerRequestId) { //if the requestId is not already set (via the ng client endpoint params), then set it manually - typically needed for older apis like incidents api
          let requestId = `CIRRAS-CLAIMS${UUID.UUID().toUpperCase()}`.replace(/-/g, "");
          headers = req.headers.set("RequestId", requestId);
          let authToken = this.tokenService.getOauthToken();
          headers = headers.set('Authorization', 'Bearer ' + authToken);

          // Need to explicitly disable caching, as IE11 caches by default
          if (req.method === "GET"
              && req.url.indexOf("/cirras-claims-api/") == -1) {
              headers = headers
                  .set("Cache-Control", "no-cache")
                  .set("Pragma", "no-cache");
          }
      }
      return headers;
  }    

    handleRequest(requestId, next, processedRequest): Observable<any> {
        return next.handle(processedRequest).pipe(
            catchError((response: HttpErrorResponse) => {
                const errorHandlingInstructions = this.retrieveErrorHandlingInstructions(response, processedRequest, requestId);
                this.handleError(errorHandlingInstructions);
                throw response;
            }));
    }

    retrieveErrorHandlingInstructions(response, processedRequest, requestId): ErrorHandlingInstructions {
        if (response.url && response.url.endsWith("codeTables")) {
            return this.createErrorHandlingInstructions(null, null, `Unable to initialize application (${response.status}). ${response.url}`);
        } else if (response.status === 0) {
            if (window.navigator.onLine) {
                return this.createErrorHandlingInstructions(null, null, "An unexpected error has occurred.");
            } else {
                return this.createErrorHandlingInstructions(null, null, "No Connectivity. Please try again when you have reconnected.");
            }
        } else if (response.status === 504) {
            return this.createErrorHandlingInstructions(null, null, "No Connectivity. Please try again when you have reconnected.");
        } else if (response.status === 500) {
            //return this.createErrorHandlingInstructions(null, null, requestId ? `Server Error (500). RequestId: ${requestId}` : "Server Error (500)");
            //Show a different message if the error is No verfied yield found
            if(response.error.messages && response.error.messages[0].message.indexOf('No verified yield found') >= 0){
                return null;
            }

            if (response.error && response.error.messages && response.error.messages.length > 0) {
                return this.createErrorHandlingInstructions(null, null,  `Server Error(500): ${response.error.messages[0].message}`);
            } else {
                return this.createErrorHandlingInstructions(null, null, `Server Error (500): : ${response.error}`);
            }
        } else if (response.status >= 501) {
            return this.createErrorHandlingInstructions(null, null, `Server Error (${response.status}).`);
        } else if (response.status == 401) {
            return this.createErrorHandlingInstructions(null, null, `Insufficient Permissions (${response.status}). ${response.url}`);
        } else if (response.status == 403) {
            return this.createErrorHandlingInstructions(null, null, `Insufficient Permissions (${response.status}). ${response.url}`);
        } else if (response.status == 400  ) {
            return this.createErrorHandlingInstructions(null, null, `Validation Error: ${this.getAllErrorMessages(response.error)}`);
        } else if (response.status == 412  ) {
            return this.createErrorHandlingInstructions(null, null, `Calculation has changed since the last retrieve and it can't be saved. Press the Discard Changes / Reload button to get the latest changes.`);
        }
        return null;
    }

    handleError(errorHandlingInstructions: ErrorHandlingInstructions) {
        if (!errorHandlingInstructions) {
            // console.log("no error handling instructions");
            return;
        }

        if (errorHandlingInstructions.snackBarErrorMsg) {
            this.displayErrorMessage(errorHandlingInstructions.snackBarErrorMsg);
        }

        if (errorHandlingInstructions.redirectToRoute) {
            this.router.navigate([errorHandlingInstructions.redirectToRoute], {queryParams: {message: errorHandlingInstructions.redirectToRouteData}});
        }
    }


    createErrorHandlingInstructions(redirectToRoute, redirectToRouteData, snackBarErrorMsg): ErrorHandlingInstructions {
        return {
            redirectToRoute: redirectToRoute,
            redirectToRouteData: redirectToRouteData,
            snackBarErrorMsg: snackBarErrorMsg
        };

    }

    updateErrorPageRouteData(routeName, data) {
        // console.log("routeName: " + routeName);
        // console.log("data: " + data);
        let route = this.router.config.find(r => r.path === routeName);
        if (data) {
            route.data = {errorMsg: data};
        }
    }

    isUrlSecured(url: string): boolean {
        let isSecured = false;
        const config = this.appConfig.getConfig();

        if (config && config.rest) {
            for (let endpoint in config.rest) {
                if (url.startsWith(config.rest[endpoint])) {
                    isSecured = true;
                    break;
                }
            }
        }
        return isSecured;
    }

    displayErrorMessage(message: string) {
        setTimeout(() => {
            displayErrorMessage(this.snackbarService, message);
        });
    }

    displayRefreshErrorMessage(message: string) {
        if (!this.refreshSnackbar) {
            this.refreshSnackbar = this.snackbarService.openFromComponent(PitSnackbarComponent, getSnackbarConfig(message, PIT_SNACKBAR_TYPES.ERROR));

            this.refreshSnackbar.onAction().subscribe(() => {
                this.refreshSnackbar = undefined;
            });
        }
    }



    getAllErrorMessages(responseError: any) {

        let tempMessage = ""

        if (responseError && responseError.messages) {

            for (let i = 0; i <  responseError.messages.length; i++ ) {
                tempMessage = tempMessage + " " + responseError.messages[i].message
            }
        }

        return tempMessage

    }
}
