import { vmCalculation } from './../conversion/models';
import {APP_BOOTSTRAP_LISTENER, Inject, InjectionToken, Renderer2, Type} from "@angular/core";
import {EffectSources} from "@ngrx/effects";
import {PagingInfoRequest} from "../store/application/application.state";
import moment, { Moment } from "moment";
import {Validators} from "@angular/forms";
import {Router} from "@angular/router";
import { UUID } from 'angular2-uuid';
import { HttpHeaders } from '@angular/common/http';
// import { SortDirection } from '@bcgov/pit-common-core-lib';
import { SortDirection } from "src/lib/search/models/sort/sort-direction";

export const CODE_TABLE_CACHE = {};

export function getCodeTableCache() {
    return CODE_TABLE_CACHE;
}

export const CONSTANTS = {
    NO_RECORDS_MESSAGE: "No records to display.",
    PHONE_MASK: '000-000-0000',
    DATE_MASK: [ /\d/, /\d/, /\d/, /\d/, '-', /\d/, /\d/, '-', /\d/, /\d/ ],
    DATE_RANGE_MASK: [ /\d/, /\d/, /\d/, /\d/, '-', /\d/, /\d/, '-', /\d/, /\d/ ].concat([' - ']).concat([ /\d/, /\d/, /\d/, /\d/, '-', /\d/, /\d/, '-', /\d/, /\d/ ]),
    DATE_TIME_MASK: [ /\d/, /\d/, /\d/, /\d/, '-', /\d/, /\d/, '-', /\d/, /\d/, ' ', /\d/, /\d/, ':', /\d/, /\d/  ],
    EMAIL_PATTERN: "^(([^<>()\\[\\]\\\\.,;:\\s@\"]+(\\.[^<>()\\[\\]\\\\.,;:\\s@\"]+)*)|(\".+\"))@((\\[[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}\\])|(([a-zA-Z\\-0-9]+\\.)+[a-zA-Z]{2,}))$"
};

export const REST_VERSION = 1;

export enum ResourcesRoutes {
    LANDING = "",
    CLAIM_LIST = "claim-list",
    CALCULATION_LIST = "calculation-list",    
    // CALCULATION_DETAIL = "calculation-detail", // deprecate
    CALCULATION_DETAIL_GRAPES = "calculation-detail/grapes",
    CALCULATION_DETAIL_BERRIES_QTY = "calculation-detail/berries/quantity",
    CALCULATION_DETAIL_BERRIES_PLANT_UNITS = "calculation-detail/berries/plant/units",
    CALCULATION_DETAIL_BERRIES_PLANT_ACRES = "calculation-detail/berries/plant/acres",
    CALCULATION_DETAIL_GRAIN_BASKET = "calculation-detail/grain/basket",
    CALCULATION_DETAIL_GRAIN_QTY = "calculation-detail/grain/quantity",
    CALCULATION_DETAIL_GRAIN_SPOT_LOSS = "calculation-detail/grain/spot-loss",
    CALCULATION_DETAIL_GRAIN_UNSEEDED = "calculation-detail/grain/unseeded",
    UNAUTHORIZED = "unauthorized",
    ERROR_PAGE = "error",
    SIGN_UP = "sign-up",
    SIGN_OUT = "sign-out-page"
}

export const INSURANCE_PLAN = {
    "GRAPES"        : 1,  
    "TREEFRUITS"    : 2,  
    "BERRIES"       : 3,   
    "GRAIN"         : 4, 
    "FORAGE"        : 5,
    "VEGETABLES"    : 6,
    "FLOWERS"       : 8
}

export const INSURANCE_NAME = {
    "GRAPES"        : "GRAPES",  
    "TREEFRUITS"    : "TREEFRUITS",  
    "BERRIES"       : "BERRIES",   
    "GRAIN"         : "GRAIN", 
    "FORAGE"        : "FORAGE",
    "VEGETABLES"    : "VEGETABLES",
    "FLOWERS"       : "FLOWERS"
}

export const COVERAGE_TYPE = {
    "BERRIES_QUANTITY"  : "CQNT",  
    "BERRIES_PLANT"     : "CPLANT",  
    "GRAIN_SPOT_LOSS"   : "CSL",   
    "GRAIN_QUANTITY"    : "CQG",  
    "GRAIN_BASKET"      : "GB", 
    "GRAIN_UNSEEDED"    : "CUNS"
}

// insuredByMeasurementType
export const MEASUREMENT_TYPE = {
    "ACRES"      : "ACRES",  
    "UNITS"      : "UNITS"
}

export const DATE_FORMATS = {
    fullPickerInput: "Y-MM-DD HH:mm",
    datePickerInput: "Y-MM-DD",
    timePickerInput: "HH:mm",
    monthYearLabel: "Y-MM",
    dateA11yLabel: "Y-MMM-DD",
    monthYearA11yLabel: "YYYY-MMM",
    simplifiedDate: "MMM DD",
    API_DATE: "Y-MM-DD",
    API_TIMESTAMP: 'Y-MM-DD HH:mm:ss',
    API_TIMESTAMP_WITH_SEP: 'Y-MM-DDTHH:mm:ss'
};

export const CALCULATION_STATUS_CODE = {
    APPROVED: "APPROVED",
    ARCHIVED: "ARCHIVED",
    DRAFT: "DRAFT",
    RECOMMENDED: "RECOMMENDED",
    SUBMITTED: "SUBMITTED"
};

export const CALCULATION_UPDATE_TYPE = {
    SUBMIT: "SUBMIT",
    REPLACE_COPY: "REPLACE_COPY",
    REPLACE_NEW: "REPLACE_NEW"
};

export const CLAIM_STATUS_CODE = {
    OPEN: "OPEN",
    PENDING: "PENDING",
    APPROVED: "APPROVED",
    IN_PROGRESS: "IN PROGRESS"
}

export const BOOTSTRAP_EFFECTS = new InjectionToken("Bootstrap Effects");

export function bootstrapEffects(effects: Type<any>[], sources: EffectSources) {
    return () => {
        effects.forEach(effect =>  sources.addEffects(effect));
    };
}

export function createInstances(...instances: any[]) {
    return instances;
}

export function provideBootstrapEffects(effects: Type<any>[]): any {
    return [
        effects,
        {
            provide: BOOTSTRAP_EFFECTS, deps: effects, useFactory: createInstances
        },
        {
            provide: APP_BOOTSTRAP_LISTENER,
            multi: true,
            useFactory: bootstrapEffects,
            deps: [[new Inject(BOOTSTRAP_EFFECTS)], EffectSources]
        }
    ];
}

export function getPageInfoRequestForSearchState(searchState: any): PagingInfoRequest {
    return {
        pageRowCount: searchState.pageSize,
        pageNumber: searchState.pageIndex,
        sortColumn: searchState.sortParam,
        sortDirection: searchState.sortDirection,
        query: searchState.query
    };
}

export const formatSort = (param: string, direction: SortDirection) => param && direction ? `${param} ${direction}` : undefined;

export function addRemoveCdkOverlayClass(isMobileResolution) {
    let cdkOverlayContainer = <HTMLElement>document.getElementsByClassName("cdk-overlay-container")[0];
    if (cdkOverlayContainer) {
        cdkOverlayContainer.classList.remove("desktop");
        cdkOverlayContainer.classList.remove("mobile");

        cdkOverlayContainer.classList.add(isMobileResolution ? "mobile" : "desktop");
    }
}

export interface DayOfPeriod {
    dayName: string;
    date: number;
    moment: Moment;
}

export function getDaysArray (year, month): DayOfPeriod[] {
    let monthIndex = month;
    let names = [ 'SU', 'MO', 'TU', 'WE', 'TH', 'FR', 'SA' ];
    let date = new Date(year, monthIndex, 1);
    let result = [];
    while (date.getMonth() == monthIndex) {
        result.push({
            date: date.getDate(),
            dayName: names[date.getDay()],
            moment: moment(date)
        });
        date.setDate(date.getDate() + 1);
    }
    return result;
}

export function getWeekRange(date: Moment, numWeeks: number): Moment[] {
    let weekRange: Moment[] = [];
    let includingDate = date.startOf('day');
    let startOfWeek: Moment = includingDate.clone().isoWeekday(4); // week must start on Thurs for Roster business logic
    if (includingDate.isBefore(startOfWeek)) { // if selected date was Sun-Wed, we need to shift back one week due to the Thursday week start logic
        startOfWeek = startOfWeek.subtract(1, 'week');
    }
    for (let day = 0; day < 7 * numWeeks; day++) {
        let dateToAdd = startOfWeek.clone().add(day, "day");
        weekRange.push(dateToAdd);
    }

    return weekRange;
}

export interface PitSnackbarData {
    message: string;
    type: string;
}

// export function convertToAPITime(dateTimeLocalMoment: Moment): string {
//     return momenttz(dateTimeLocalMoment).local().tz("America/Vancouver").format(DATE_FORMATS.API_TIMESTAMP);
// }

// export function convertToAPITimeWithTZFormat(dateTimeLocalMoment: Moment): string {
//     return momenttz(dateTimeLocalMoment).local().tz("America/Vancouver").format(DATE_FORMATS.API_TIMESTAMP_WITH_SEP);
// }

export const PIT_SNACKBAR_TYPES = {SUCCESS: "success", ERROR: "error", WARNING: "warning", UPDATE: "update"};

export  const hasValues = (obj) => Object.values(obj).some(v => v !== null && typeof v !== "undefined");

export function compare(a: number | string, b: number | string, isAsc: boolean): number {
    return (a < b ? -1 : 1) * (isAsc ? 1 : -1);
}

export function compareMoment(a: Moment, b: Moment, isAsc: boolean): number {
    return (a.isBefore(b) ? -1 : 1) * (isAsc ? 1 : -1);
}

export function makeFormFieldReadonly(renderer: Renderer2, formFieldEl: HTMLElement) {
    renderer.addClass(formFieldEl, "readonly");
    let editableElements;
    //make input element readonly
    let inputHtmlElement: HTMLInputElement;
    editableElements = formFieldEl.getElementsByTagName('input');
    if (editableElements && editableElements.length) {
        inputHtmlElement = editableElements[0];
        setTimeout(() => {
            renderer.setAttribute(inputHtmlElement, "readonly", "readonly");
        });
    }

    //make textarea element readonly
    let textareaHtmlElement: HTMLTextAreaElement;
    editableElements = formFieldEl.getElementsByTagName('textarea');
    if (editableElements && editableElements.length) {
        textareaHtmlElement = editableElements[0];
        setTimeout(() => {
            renderer.setAttribute(textareaHtmlElement, "readonly", "readonly");
        });
    }

    //make select element readonly
    let selectHtmlElement: HTMLSelectElement;
    editableElements = formFieldEl.getElementsByTagName('select');
    if (editableElements && editableElements.length) {
        selectHtmlElement = editableElements[0];
        setTimeout(() => {
            renderer.addClass(selectHtmlElement, "select-read-only-cursor");
            renderer.setAttribute(selectHtmlElement, "readonly", "readonly");
            for (let i = 0; i < selectHtmlElement.options.length; i++) {
                selectHtmlElement.options[i].disabled = true;
            }
        });
    }

    //make radio element readonly
    // let radioHtmlElement: MatRadioButton;
    // editableElements = formFieldEl.getElementsByTagName('mat-radio-button');
    // if (editableElements && editableElements.length) {
    //     radioHtmlElement = editableElements[0];
    //     renderer.setAttribute(radioHtmlElement, "disabled", "true");
    // }
    // -- dont need to do this here as radio group will be disabled separately via form config

    //make datepicker buttons disabled
    let buttonHtmlElement: HTMLButtonElement;
    editableElements = formFieldEl.getElementsByTagName('button');
    if (editableElements && editableElements.length) {
        buttonHtmlElement = editableElements[0];
        renderer.setAttribute(buttonHtmlElement, "disabled", "true");
    }
}

export function getElementInnerText(el: HTMLElement): string {
    return el.innerText;
}

export function isElementTruncated(el: HTMLElement): boolean {
    return el.offsetWidth < el.scrollWidth;
}

export function arrayEquals(a, b) {
    return Array.isArray(a) &&
        Array.isArray(b) &&
        a.length === b.length &&
        a.every((val, index) => val === b[index]);
}

export function requiredIfValidator(predicate) {
    return (formControl => {
        if (!formControl.parent) {
            return null;
        }
        if (predicate()) {
            return Validators.required(formControl);
        }
        return null;
    });
}

export function getRouterLink(item: vmCalculation) {
    let res = ""

    switch (item.insurancePlanId){
        case INSURANCE_PLAN.GRAPES:
            res = ResourcesRoutes.CALCULATION_DETAIL_GRAPES;
            break;
        case INSURANCE_PLAN.BERRIES:
            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.BERRIES_QUANTITY) {
                res = ResourcesRoutes.CALCULATION_DETAIL_BERRIES_QTY;
                break;
            }
            
            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.BERRIES_PLANT && 
                item.insuredByMeasurementType && item.insuredByMeasurementType.toUpperCase() === MEASUREMENT_TYPE.UNITS) {

                res = ResourcesRoutes.CALCULATION_DETAIL_BERRIES_PLANT_UNITS;
                break;
            }

            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.BERRIES_PLANT && 
                item.insuredByMeasurementType && item.insuredByMeasurementType.toUpperCase() === MEASUREMENT_TYPE.ACRES ) {

                res = ResourcesRoutes.CALCULATION_DETAIL_BERRIES_PLANT_ACRES;
                break;
            }
        case INSURANCE_PLAN.GRAIN:
            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.GRAIN_BASKET) {
                res = ResourcesRoutes.CALCULATION_DETAIL_GRAIN_BASKET;
                break;
            }

            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.GRAIN_QUANTITY) {
                res = ResourcesRoutes.CALCULATION_DETAIL_GRAIN_QTY;
                break;
            }

            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.GRAIN_SPOT_LOSS) {
                res = ResourcesRoutes.CALCULATION_DETAIL_GRAIN_SPOT_LOSS;
                break;
            }

            if (item.commodityCoverageCode.toUpperCase() === COVERAGE_TYPE.GRAIN_UNSEEDED) {
                res = ResourcesRoutes.CALCULATION_DETAIL_GRAIN_UNSEEDED;
                break;
            }

        default:
            res = "/" 
    }

    return res;
}

export function navigateToCalculation(item: vmCalculation, router: Router) {
    
    let routerLink = getRouterLink(item)

    if (item.claimCalculationGuid) {
        router.navigate([routerLink, item.policyNumber, item.claimNumber, item.claimCalculationGuid]);
    } else {
        router.navigate([routerLink, item.policyNumber, item.claimNumber]);
    }
    
}

export function dollars( val ) {

    if ( val == null ) return null

    if (isNaN(val)) {
        // if the val is not a number 
        return null
    }

    var rounded = parseFloat( val )

    return rounded.toLocaleString('en-CA', {
        style: 'currency',
        currency: 'CAD',
      }) 
}

export function roundedDollars( val ) {

    if ( val == null ) return null

    if (isNaN(val)) {
        // if the val is not a number 
        return null
    }

    var rounded = Math.round( parseFloat( val ) )

    return rounded.toLocaleString('en-CA', {
        style: 'currency',
        currency: 'CAD',
      }) 
  }

export function dollarsToNumber( val ) {

    if ( val == null ) return 0;        

    let strVal = val.toLocaleString();

    if (strVal.indexOf("$") > -1) {
        strVal = strVal.substring(1);
    }

    if (strVal.indexOf(",") > -1) {             
        strVal = strVal.replace(",", "");
    } 
    
    if (isNaN(strVal)) return 0;
    var rounded = parseFloat( strVal );     
    return rounded;
}


export function makeTitleCase(str) {
    if (str) {
        return str
        .split(' ')
        .map((word) => word[0].toUpperCase() + word.slice(1).toLowerCase())
        .join(' ');
    } else {
        return '';
    }
    
}

export function removeDuplicateWords(str) {

    if (str) {
        return str.split(' ').filter(function(item, i, allItems){
            return i==allItems.indexOf(item);
        }).join(' ');
    }    
}


export function makeNumberOnly(event): boolean {
    const charCode = (event.which) ? event.which : event.keyCode;
    if ( (charCode > 31 && ( charCode < 46 || charCode > 57)) || charCode == 47) {
      return false;
    }
    return true;
}


export function getPrintTitle (commodityName, coverageName, claimNumber, policyNumber, growerNumber): string {
 
    let title = removeDuplicateWords( makeTitleCase(commodityName + ' ' + coverageName)) + ' Loss Claim '
    title = title + claimNumber + '_Policy ' + policyNumber
    title = title + '_Grower ' + growerNumber

    return title
}


export function setHttpHeaders(authToken) {

    let requestId = `cirras-claims${UUID.UUID().toUpperCase()}`.replace(/-/g, "");

    return {
      headers: new HttpHeaders({
        'Accept': 'application/json',
        'RequestId': requestId,
        'Rest-Version': REST_VERSION.toString(),
        'Cache-Control': 'no-cache',
        'Pragma': 'no-cache',
        'Authorization': `Bearer ${authToken}`,
      })
    };

}

export function roundUpDecimals(number, precision) {
  if (!number || isNaN(parseFloat(number))) {
    return ""
  }

  if ( isNaN(parseFloat(precision)) || parseFloat(precision) % 1 !== 0 || precision < 0 ) {
    return number
  }

  if (parseFloat(number) % 1 == 0 ) {
    // return integer if it's an integer, no zeros after the decimal point
    return parseInt(number)
  }

  return parseFloat(number).toFixed(precision)
  
}

  // these functions are used to compare whether the values in a form input are equal to the original value from the database 
  export function areNotEqual(a, b) { 
    // a, b -> string, boolean, or numeric values; it also handles null and empty strings

    if ( (a && !b) || (!a && b) || ( a && b && a != b ) ) {
        return true
    }

    return false
  }
  

// sessionStorage key for the route to restore after Keycloak authentication.
export const KC_RETURN_URL_KEY = 'kc_return_url';

// A stored return URL older than this is treated as stale (for example, left
// behind by an abandoned or failed login) and is ignored.
export const KC_RETURN_URL_TTL_MS = 10 * 60 * 1000; // 10 minutes but can be adjusted if needed.
// An IDIR login, including multi-factor authentication, can take a few minutes. 
// A shorter limit could expire during a slow but real login, 
// and the user would then land on the home page instead of their selected link.

interface StoredRedirectUrl {
    url: string;
    savedAt: number;
}

// Returns the stored return URL if it exists and has not expired.
// A stale or unreadable entry is removed.
function readRedirectUrl(): string | null {
    const raw = sessionStorage.getItem(KC_RETURN_URL_KEY);
    if (!raw) {
        return null;
    }

    try {
        const stored: StoredRedirectUrl = JSON.parse(raw);
        if (stored && typeof stored.url === 'string' && typeof stored.savedAt === 'number'
            && Date.now() - stored.savedAt <= KC_RETURN_URL_TTL_MS) {
            return stored.url;
        }
    } catch {
        // Not valid JSON (for example, a value in the old plain-string format).
    }

    sessionStorage.removeItem(KC_RETURN_URL_KEY);
    return null;
}

// Saves the current route so it can be restored after Keycloak authentication.
// The first path saved wins until it is consumed by restoreRoute or expires.
export function saveRedirectUrl(): void {
    const currentPath = window.location.pathname + window.location.search;
    if (!currentPath || currentPath === '/' || readRedirectUrl()) {
        return;
    }

    const stored: StoredRedirectUrl = { url: currentPath, savedAt: Date.now() };
    sessionStorage.setItem(KC_RETURN_URL_KEY, JSON.stringify(stored));
}

export function restoreRoute(router: Router): void {
    const RedirectUrl = readRedirectUrl();
    sessionStorage.removeItem(KC_RETURN_URL_KEY);
    if (RedirectUrl) {
        router.navigateByUrl(RedirectUrl);
    }
}
