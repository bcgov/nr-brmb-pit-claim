import {ChangeDetectionStrategy, ChangeDetectorRef, Component, HostListener, OnInit, inject } from "@angular/core";
import {UpdateService} from "../../services/update.service";
import { Router, RouterOutlet } from "@angular/router";
import {Store} from "@ngrx/store";
import {RootState} from "../../store";
import {DomSanitizer} from "@angular/platform-browser";
import {MatIconRegistry} from "@angular/material/icon";
import {ApplicationStateService} from "../../services/application-state.service";
import {addRemoveCdkOverlayClass, ResourcesRoutes, restoreRoute} from "../../utils";
import {Subscription} from "rxjs";
import { ROUTE_SCOPES } from "../../../../src/app/utils/scopes";
import { MatDialog } from "@angular/material/dialog";
import { SecurityUtilService } from "../../../../src/app/services/security-util.service";
import { NgTemplateOutlet } from "@angular/common";
// import { AppConfigService, TokenService } from "@bcgov/pit-common-core-lib";
import { PitApplicationConfiguration, PitApplicationModule, PitApplicationState, PitDevice, RouterLink } from "@bcgov/pit-common-application-lib"; 
import { AppConfigService } from "src/lib/services/app-config.service";
import { TokenService } from "src/lib/services/token.service";
import { ResourcesAuthGuard } from "src/app/services/util/ResourcesAuthGuard";

const DEVICE: PitDevice = 'desktop';

@Component({
    selector: "cirras-claims-root",
    templateUrl: "./app.component.html",
    styleUrls: ["./app.component.scss"],
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [PitApplicationModule, RouterOutlet, NgTemplateOutlet]
})
export class AppComponent implements OnInit {

    applicationState: PitApplicationState = {
        menu: 'expanded'
    };

    appMenu: RouterLink[] = [];

    applicationConfig: PitApplicationConfiguration = {
        title: "CLAIMS CALCULATOR",
        device: DEVICE,
        userName: "",
        version: {
            long: "",
            short: ""
        },
        environment: ""
    };

    appConfigSubscription: Subscription;
    tokenSubscription: Subscription;

    private authService = inject(ResourcesAuthGuard);

    constructor(private updateService: UpdateService,
        private router: Router, private store: Store<RootState>,
        protected cdr: ChangeDetectorRef,
        protected dialog: MatDialog,
        protected tokenService: TokenService,
        protected securityUtilService: SecurityUtilService,
        protected appConfigService: AppConfigService,
        protected applicationStateService: ApplicationStateService,
        private matIconRegistry: MatIconRegistry,
        private domSanitizer: DomSanitizer) {

        this.updateService.checkForUpdates();

        this.setAppProperties();

        this.matIconRegistry.addSvgIcon(
            "filter-cancel",
            this.domSanitizer.bypassSecurityTrustResourceUrl("assets/icons/filter-cancel.svg")
        );

        this.matIconRegistry.addSvgIcon(
            "calculate",
            this.domSanitizer.bypassSecurityTrustResourceUrl("assets/icons/calculate.svg")
        );
    }

    setAppProperties() {
        let vh = window.innerHeight * 0.01;
        document.documentElement.style.setProperty("--vh", `${vh}px`);

        let vw = window.innerWidth * 0.01;
        document.documentElement.style.setProperty("--vw", `${vw}px`);

        document.documentElement.style.setProperty("--cirras-claims-gutter-space", this.applicationStateService.getIsMobileResolution() ? "8px" : "16px");
        addRemoveCdkOverlayClass(this.applicationStateService.getIsMobileResolution());

        this.initMainNavItems();

    }

    @HostListener("window:orientationchange", ["$event"])
    onOrientationChange(event) {
        setTimeout(() => {
            let vh = window.innerHeight * 0.01;
            document.documentElement.style.setProperty("--vh", `${vh}px`);

            let vw = window.innerWidth * 0.01;
            document.documentElement.style.setProperty("--vw", `${vw}px`);

            addRemoveCdkOverlayClass(this.applicationStateService.getIsMobileResolution());
            document.documentElement.style.setProperty("--cirras-claims-gutter-space", this.applicationStateService.getIsMobileResolution() ? "8px" : "16px");
        }, 250);
    }

    @HostListener("window:resize", ["$event"])
    onResize(event) {
        setTimeout(() => {
            let vh = window.innerHeight * 0.01;
            document.documentElement.style.setProperty("--vh", `${vh}px`);

            let vw = window.innerWidth * 0.01;
            document.documentElement.style.setProperty("--vw", `${vw}px`);

            addRemoveCdkOverlayClass(this.applicationStateService.getIsMobileResolution());
            document.documentElement.style.setProperty("--cirras-claims-gutter-space", this.applicationStateService.getIsMobileResolution() ? "8px" : "16px");

        }, 250);
    }

    ngOnInit(): void {
        this.appConfigSubscription = this.appConfigService.configEmitter.subscribe((config) => {

            this.applicationConfig.version.short = config.application.version.replace(/-SNAPSHOT/i, '');
            this.applicationConfig.version.long = config.application.version.replace(/-SNAPSHOT/i, '');
            this.applicationConfig.environment = config.application.environment.replace(/^.*prod.*$/i, '');

            this.applicationConfig.device =  'desktop'; // this.applicationStateService.getIsMobileResolution() ? 'mobile' : 'desktop';
        });
        this.tokenSubscription = this.tokenService.credentialsEmitter.subscribe( (creds) => {
            let first = creds.given_name || creds.givenName;
            let last = creds.family_name || creds.familyName;

            this.applicationConfig.userName = `${ first } ${ last }`;
            this.initMainNavItems();
        } );

        restoreRoute(this.router);
        //window[ 'SPLASH_SCREEN' ].remove();
    }

    ngOnDestroy() {
        if (this.appConfigSubscription) {
            this.appConfigSubscription.unsubscribe();
        }
        if (this.tokenSubscription) {
            this.tokenSubscription.unsubscribe();
        }
    }

    initMainNavItems(): RouterLink[] {
        let items: RouterLink[] = [];

        if (this.securityUtilService.hasScopes(ROUTE_SCOPES.CLAIM)) {
            items.push(new RouterLink("Claims",
                "/" + ResourcesRoutes.CLAIM_LIST,
                "list_alt",
                this.applicationConfig.device == 'desktop' ? null : 'hidden',
                this.router,
                true));
        }
        if (this.securityUtilService.hasScopes(ROUTE_SCOPES.CALCULATION)) {
            items.push(new RouterLink("Calculations",
                "/" + ResourcesRoutes.CALCULATION_LIST,
                "calculate",
                this.applicationConfig.device == 'desktop' ? null : 'hidden',
                this.router,
                true));
        }
    
        this.appMenu = items;
        return items;
    }


}
