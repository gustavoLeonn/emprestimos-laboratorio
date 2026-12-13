function newCode() {
  return 'E2E-' + Date.now();
}

describe('Empréstimos no Lab Aberto', () => {
  it('cadastra, empresta e devolve um equipamento pela interface', () => {
    const code = newCode();
    const row = '[data-code="' + code + '"]';

    cy.visit('/');
    cy.contains('button', 'Cadastrar equipamento').click();
    cy.get('#name').type('Kit de prototipagem');
    cy.get('#code').type(code);
    cy.contains('button', 'Salvar equipamento').click();
    cy.get('#notice').should('contain.text', 'Equipamento cadastrado');
    cy.get('#search').type(code);
    cy.get(row).should('contain.text', 'Disponível');

    cy.get(row).contains('button', 'Emprestar').click();
    cy.get('#borrower').type('Equipe Aurora');
    cy.contains('button', 'Confirmar empréstimo').click();
    cy.get(row).should('contain.text', 'Emprestado').and('contain.text', 'Equipe Aurora');

    cy.get(row).contains('button', 'Devolver').click();
    cy.contains('button', 'Confirmar devolução').click();
    cy.get(row).should('contain.text', 'Disponível');
    cy.get('#history-list').should('contain.text', 'Devolução').and('contain.text', 'Equipe Aurora');

    cy.reload();
    cy.get('#search').type(code);
    cy.get(row).should('contain.text', 'Disponível');
  });

  it('avisa quando outra pessoa já emprestou o equipamento', () => {
    const code = newCode();
    cy.request('POST', '/api/equipamentos', { code, name: 'Osciloscópio didático' }).then(({ body }) => {
      cy.visit('/');
      cy.get('[data-code="' + code + '"]').contains('button', 'Emprestar').click();
      cy.request('POST', '/api/emprestimos', { equipmentId: body.id, borrower: 'Equipe Norte' });

      cy.get('#borrower').type('Equipe Sul');
      cy.contains('button', 'Confirmar empréstimo').click();
      cy.get('#loan-dialog').should('be.visible').find('[role="alert"]')
        .should('contain.text', 'Este equipamento já está emprestado.');
      cy.get('#loan-dialog').contains('button', 'Cancelar').click();
      cy.get('[data-code="' + code + '"]').should('contain.text', 'Equipe Norte');
    });
  });
});
