import { classInvalid, classValid, submitRegisterSelector, titleRegisterSelector, usernameRegisterSelector } from '../support/commands';

describe('Public web application', () => {
  it('loads the combined translations and renders the account menu and registration form', () => {
    cy.visit('/');
    cy.window()
      .its('I18N_HASH')
      .should('match', /^[a-f0-9]+$/)
      .then(hash => {
        // A previous spec may have filled the browser's HTTP cache.
        cy.request(`/i18n/en.json?_=${hash}`).then(({ body }) => {
          expect(body.home.title).to.equal('Welcome, Java Hipster!');
          expect(body.register.title).to.equal('Registration');
        });
      });
    cy.get('h1').should('contain.text', 'Welcome, Java Hipster!');
    cy.get('[data-cy="navbar"] fa-icon svg').should('exist');
    cy.clickOnRegisterItem();
    cy.get(titleRegisterSelector).should('have.text', 'Registration');
    cy.get(usernameRegisterSelector).should('have.class', classInvalid).type('websample');
    cy.get(usernameRegisterSelector).should('have.class', classValid);
    cy.get(submitRegisterSelector).should('be.disabled');
  });
});
