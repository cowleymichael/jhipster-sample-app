/// <reference types="cypress" />

// ***********************************************
// This commands.ts shows you how to
// create various custom commands and overwrite
// existing commands.
//
// For more comprehensive examples of custom
// commands please read more here:
// https://on.cypress.io/custom-commands
// ***********************************************

// ***********************************************
// Begin Specific Selector Attributes for Cypress
// ***********************************************

// Navbar
export const navbarSelector = '[data-cy="navbar"]';
export const adminMenuSelector = '[data-cy="adminMenu"]';
export const accountMenuSelector = '[data-cy="accountMenu"]';
export const registerItemSelector = '[data-cy="register"]';
export const settingsItemSelector = '[data-cy="settings"]';
export const passwordItemSelector = '[data-cy="passwordItem"]';
export const loginItemSelector = '[data-cy="login"]';
export const logoutItemSelector = '[data-cy="logout"]';
export const entityItemSelector = '[data-cy="entity"]';

// Login
export const titleLoginSelector = '[data-cy="loginTitle"]';
export const errorLoginSelector = '[data-cy="loginError"]';
export const usernameLoginSelector = '[data-cy="username"]';
export const passwordLoginSelector = '[data-cy="password"]';
export const forgetYourPasswordSelector = '[data-cy="forgetYourPasswordSelector"]';
export const submitLoginSelector = '[data-cy="submit"]';

// Register
export const titleRegisterSelector = '[data-cy="registerTitle"]';
export const usernameRegisterSelector = '[data-cy="username"]';
export const emailRegisterSelector = '[data-cy="email"]';
export const firstPasswordRegisterSelector = '[data-cy="firstPassword"]';
export const secondPasswordRegisterSelector = '[data-cy="secondPassword"]';
export const submitRegisterSelector = '[data-cy="submit"]';

// Settings
export const firstNameSettingsSelector = '[data-cy="firstname"]';
export const lastNameSettingsSelector = '[data-cy="lastname"]';
export const emailSettingsSelector = '[data-cy="email"]';
export const languageSettingsSelector = '[data-cy="langKey"]';
export const submitSettingsSelector = '[data-cy="submit"]';

// Password
export const currentPasswordSelector = '[data-cy="currentPassword"]';
export const newPasswordSelector = '[data-cy="newPassword"]';
export const confirmPasswordSelector = '[data-cy="confirmPassword"]';
export const submitPasswordSelector = '[data-cy="submit"]';

// Reset Password
export const emailResetPasswordSelector = '[data-cy="emailResetPassword"]';
export const submitInitResetPasswordSelector = '[data-cy="submit"]';

// Administration
export const userManagementPageHeadingSelector = '[data-cy="userManagementPageHeading"]';
export const swaggerFrameSelector = 'iframe[data-cy="swagger-frame"]';
export const swaggerPageSelector = '[id="swagger-ui"]';
export const metricsPageHeadingSelector = '[data-cy="metricsPageHeading"]';
export const healthPageHeadingSelector = '[data-cy="healthPageHeading"]';
export const logsPageHeadingSelector = '[data-cy="logsPageHeading"]';
export const configurationPageHeadingSelector = '[data-cy="configurationPageHeading"]';

// ***********************************************
// End Specific Selector Attributes for Cypress
// ***********************************************

export const classInvalid = 'ng-invalid';

export const classValid = 'ng-valid';

interface TestAccount {
  username: string;
  password: string;
}

Cypress.Commands.add('testAccount', (role: 'admin' | 'user') =>
  cy
    .env<{ E2E_USERNAME?: string; E2E_PASSWORD?: string }>(['E2E_USERNAME', 'E2E_PASSWORD'], { log: false })
    .then(({ E2E_USERNAME, E2E_PASSWORD }) => ({ username: E2E_USERNAME ?? role, password: E2E_PASSWORD ?? role }))
);

Cypress.Commands.add('loginAs', (role: 'admin' | 'user') =>
  cy.testAccount(role).then(({ username, password }) => cy.login(username, password))
);

Cypress.Commands.add('authenticatedRequest', data => {
  const origin = new URL(Cypress.config('baseUrl')!).origin;
  return cy.getAllSessionStorage({ log: false }).then(storage => {
    const token = storage[origin]?.[Cypress.expose('jwtStorageName')];
    if (typeof token !== 'string') {
      throw new Error('The application session has no login token.');
    }
    return cy.request({ ...data, auth: { bearer: JSON.parse(token) }, log: false });
  });
});

Cypress.Commands.add('login', (username: string, password: string) => {
  cy.session(
    username,
    () => {
      cy.request({
        method: 'GET',
        url: '/api/account',
        failOnStatusCode: false,
      });
      cy.request({
        method: 'POST',
        body: { username, password },
        url: Cypress.expose('authenticationUrl'),
        log: false,
      }).then(({ body }) => {
        cy.visit('/', {
          onBeforeLoad(win) {
            win.sessionStorage.setItem(Cypress.expose('jwtStorageName'), JSON.stringify(body.id_token));
          },
        });
      });
    },
    {
      validate() {
        cy.authenticatedRequest({ url: '/api/account' }).its('status').should('eq', 200);
      },
    }
  );
});

Cypress.Commands.add('lighthouse', (thresholds, config = {}) =>
  cy.url().then(url => cy.task('lighthouse', { url, thresholds, config }, { timeout: 120000 }))
);

Cypress.Commands.add('pa11y', (options = {}) => cy.url().then(url => cy.task('pa11y', { url, options }, { timeout: 120000 })));

declare global {
  namespace Cypress {
    interface Chainable {
      testAccount(role: 'admin' | 'user'): Cypress.Chainable<TestAccount>;
      loginAs(role: 'admin' | 'user'): Cypress.Chainable;
      authenticatedRequest<T = unknown>(data: Partial<Cypress.RequestOptions>): Cypress.Chainable<Cypress.Response<T>>;
      login(username: string, password: string): Cypress.Chainable;
      lighthouse(thresholds: Record<string, number>, config?: Record<string, unknown>): Cypress.Chainable;
      pa11y(options?: Record<string, unknown>): Cypress.Chainable;
    }
  }
}
