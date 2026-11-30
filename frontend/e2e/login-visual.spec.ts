import { expect, test } from '@playwright/test';

test.describe('Login y planes del sistema', () => {
  test('muestra el login y el botón animado de planes', async ({ page }) => {
    await page.emulateMedia({ reducedMotion: 'no-preference' });
    await page.goto('/acceso');

    await expect(page.getByRole('heading', { name: 'Iniciar Sesión' })).toBeVisible();
    const boton = page.getByRole('button', { name: 'Ver planes del sistema' });
    await expect(boton).toBeVisible();

    const animacion = await boton.evaluate((element) => getComputedStyle(element).animationName);
    expect(animacion).toContain('planes-float');
  });

  test('abre el modal con los dos planes y el formulario de demo', async ({ page }) => {
    await page.goto('/acceso');
    await page.getByRole('button', { name: 'Ver planes del sistema' }).click();

    const dialogo = page.getByRole('dialog', { name: 'Planes del sistema' });
    await expect(dialogo).toBeVisible();
    await expect(dialogo.getByRole('heading', { name: 'Plan Taller Pro' })).toBeVisible();
    await expect(dialogo.getByText('S/ 250', { exact: true })).toBeVisible();
    await expect(dialogo.getByRole('heading', { name: 'Plan Taller Empresa' })).toBeVisible();
    await expect(dialogo.getByText('S/ 500', { exact: true })).toBeVisible();
    await expect(dialogo.getByRole('heading', { name: 'Solicita una Demo Gratuita' })).toBeVisible();
    await expect(dialogo.getByLabel('Nombre del Dueño/Encargado')).toBeVisible();
    await expect(dialogo.getByLabel('Número de WhatsApp')).toBeVisible();
    await expect(dialogo.getByLabel('Correo Electrónico')).toBeVisible();
  });

  test('el modal de planes no desborda el viewport', async ({ page }) => {
    await page.goto('/acceso');
    await page.getByRole('button', { name: 'Ver planes del sistema' }).click();

    const dialogo = page.getByRole('dialog', { name: 'Planes del sistema' });
    const caja = await dialogo.boundingBox();
    const viewport = page.viewportSize();
    expect(caja).not.toBeNull();
    expect(viewport).not.toBeNull();
    if (caja && viewport) {
      expect(caja.width).toBeLessThanOrEqual(viewport.width + 1);
      expect(caja.x).toBeGreaterThanOrEqual(-1);
    }
  });

  test('el botón de planes es accesible por teclado', async ({ page }) => {
    await page.goto('/acceso');
    const boton = page.getByRole('button', { name: 'Ver planes del sistema' });
    await boton.focus();
    await page.keyboard.press('Enter');
    await expect(page.getByRole('dialog', { name: 'Planes del sistema' })).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(page.getByRole('dialog', { name: 'Planes del sistema' })).toBeHidden();
  });

  test('tras la demo muestra WhatsApp con mensaje precargado', async ({ page }) => {
    await page.route('**/api/publico/solicitudes-demo', (route) =>
      route.fulfill({
        status: 201,
        contentType: 'application/json',
        body: JSON.stringify({ id: 1, message: 'Solicitud recibida.' }),
      })
    );

    await page.goto('/acceso');
    await page.getByRole('button', { name: 'Ver planes del sistema' }).click();
    const dialogo = page.getByRole('dialog', { name: 'Planes del sistema' });

    await dialogo.getByLabel('Nombre del Dueño/Encargado').fill('Juan Pérez');
    await dialogo.getByLabel('Nombre del Taller').fill('Taller Los Mecánicos');
    await dialogo.getByLabel('Número de WhatsApp').fill('999888777');
    await dialogo.getByLabel('Correo Electrónico').fill('juan@example.com');
    await dialogo.getByRole('button', { name: 'Solicitar Demostración' }).click();

    const enlace = dialogo.getByRole('link', { name: 'Abrir WhatsApp' });
    await expect(enlace).toBeVisible();
    const href = await enlace.getAttribute('href');
    expect(href).toContain('https://wa.me/51947310432');
    const mensaje = decodeURIComponent(href || '');
    expect(mensaje).toContain('Hola Juan Pérez');
    expect(mensaje).toContain('Taller Los Mecánicos');
    expect(mensaje).toContain('demo de 15 minutos');
  });
});
